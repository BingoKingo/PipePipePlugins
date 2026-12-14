package org.pipepipe.plugins.mixcloud;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.MediaFormat;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.linkhandler.LinkHandler;
import org.schabi.newpipe.extractor.localization.DateWrapper;
import org.schabi.newpipe.extractor.stream.AudioStream;
import org.schabi.newpipe.extractor.stream.DeliveryMethod;
import org.schabi.newpipe.extractor.stream.Description;
import org.schabi.newpipe.extractor.stream.Stream;
import org.schabi.newpipe.extractor.stream.StreamExtractor;
import org.schabi.newpipe.extractor.stream.StreamType;
import org.schabi.newpipe.extractor.stream.VideoStream;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MixcloudStreamExtractor extends StreamExtractor {
    private static final Pattern CONTENT_DETAILS_URL = Pattern.compile(
            "^https://www\\.mixcloud\\.com/([^/]+)/([^/?#]+)/?(\\?.*)?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern LIVE_STREAM_URL = Pattern.compile(
            "^https://www\\.mixcloud\\.com/live/([a-zA-Z0-9_-]+)/?$", Pattern.CASE_INSENSITIVE);

    @Nullable
    private JsonObject cloudcast;
    @Nullable
    private JsonObject liveStream;
    private boolean live;
    @Nullable
    private String audioUrl;
    private boolean audioUrlHls;
    @Nullable
    private String hlsUrl;

    public MixcloudStreamExtractor(final StreamingService service, final LinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String url = getOriginalUrl() == null ? "" : getOriginalUrl();

        final Matcher liveMatcher = LIVE_STREAM_URL.matcher(url);
        if (liveMatcher.matches()) {
            live = true;
            fetchLiveStream(downloader, liveMatcher.group(1));
            return;
        }

        final Matcher matcher = CONTENT_DETAILS_URL.matcher(url);
        if (!matcher.matches()) {
            throw new ContentNotAvailableException("Not able to access cloudcast information");
        }
        final String username = matcher.group(1);
        final String slug = matcher.group(2);

        final JsonObject lookup = new JsonObject();
        lookup.put("username", username);
        lookup.put("slug", slug);
        final JsonObject variables = new JsonObject();
        variables.put("lookup", lookup);
        final JsonObject response = MixcloudUtils.graphql(downloader, "CloudcastLookup", variables,
                "CloudcastLookup", CLOUDCAST_LOOKUP_QUERY);
        cloudcast = MixcloudUtils.objectOrNull(response.getObject("data"), "cloudcast");
        if (cloudcast == null) {
            throw new ContentNotAvailableException("Cloudcast not found");
        }

        extractSources();
    }

    private void fetchLiveStream(final Downloader downloader, final String username)
            throws IOException, ExtractionException {
        final JsonObject lookup = new JsonObject();
        lookup.put("username", username);
        final JsonObject variables = new JsonObject();
        variables.put("lookup", lookup);
        final JsonObject response = MixcloudUtils.graphql(downloader, "ChannelInfoByUsername",
                variables, "ChannelInfoByUsername", CHANNEL_INFO_QUERY);
        final JsonObject user = response.getObject("data") == null ? null
                : response.getObject("data").getObject("user");
        liveStream = user == null ? null : MixcloudUtils.objectOrNull(user, "liveStream");
        if (liveStream == null) {
            throw new ContentNotAvailableException("Not able to access live stream");
        }
        hlsUrl = MixcloudUtils.stringOrEmpty(liveStream, "hlsUrl");
        if (hlsUrl.isEmpty() || !MixcloudUtils.isHttpUrl(hlsUrl)) {
            throw new ContentNotAvailableException("No sources available for live stream");
        }
    }

    private void extractSources() {
        if (cloudcast == null) {
            return;
        }
        final JsonObject streamInfo = MixcloudUtils.objectOrNull(cloudcast, "streamInfo");
        final String hlsEncryptedOrPlain = MixcloudUtils.stringOrEmpty(streamInfo, "hlsUrl");
        if (!hlsEncryptedOrPlain.isEmpty()) {
            String resolved = hlsEncryptedOrPlain;
            if (!MixcloudUtils.isValidHttpsUrl(resolved)) {
                final String decrypted = MixcloudUtils.decryptMixcloudUrl(resolved);
                if (decrypted != null && MixcloudUtils.isHttpUrl(decrypted)) {
                    resolved = decrypted;
                }
            }
            if (MixcloudUtils.isHttpUrl(resolved)) {
                hlsUrl = resolved;
                return;
            }
        }

        final String encryptedUrl = MixcloudUtils.stringOrEmpty(streamInfo, "url");
        if (!encryptedUrl.isEmpty()) {
            final String decrypted = MixcloudUtils.decryptMixcloudUrl(encryptedUrl);
            if (decrypted != null && MixcloudUtils.isHttpUrl(decrypted)) {
                audioUrl = decrypted;
                final String lower = decrypted.toLowerCase(java.util.Locale.ROOT);
                audioUrlHls = lower.contains(".m3u8");
                return;
            }
        }

        final String hlsDrmUrl = MixcloudUtils.stringOrEmpty(streamInfo, "hlsDrmUrl");
        if (!hlsDrmUrl.isEmpty()) {
            final String playlistUrl = hlsDrmUrl.replace("hls_drm/", "hls/");
            if (MixcloudUtils.isHttpUrl(playlistUrl)) {
                hlsUrl = playlistUrl;
                return;
            }
        }

        if (MixcloudUtils.booleanOrDefault(cloudcast, "isExclusive", false)) {
            final String previewUrl = MixcloudUtils.stringOrEmpty(cloudcast, "previewUrl");
            if (MixcloudUtils.isHttpUrl(previewUrl)) {
                audioUrl = previewUrl;
                audioUrlHls = false;
                return;
            }
        }
    }

    @Nonnull
    @Override
    public String getName() {
        if (live) {
            return MixcloudUtils.stringOrEmpty(liveStream, "name").isEmpty()
                    ? MixcloudUtils.stringOrEmpty(liveStream, "slug") : MixcloudUtils.stringOrEmpty(
                    liveStream, "name");
        }
        return MixcloudUtils.stringOrEmpty(cloudcast, "name");
    }

    @Nonnull
    @Override
    public String getThumbnailUrl() {
        if (live) {
            final String thumbnail = MixcloudUtils.stringOrEmpty(liveStream, "thumbnailUrl");
            return thumbnail.isEmpty() ? "" : MixcloudUtils.createThumbnailUrl(thumbnail, 600, 355);
        }
        return MixcloudUtils.createThumbnailUrl(MixcloudUtils.stringOrEmpty(
                MixcloudUtils.objectOrNull(cloudcast, "picture"), "urlRoot"), 600, 600);
    }

    @Nonnull
    @Override
    public Description getDescription() {
        if (live) {
            final String description = MixcloudUtils.stringOrEmpty(liveStream, "description");
            return description.isEmpty() ? Description.EMPTY_DESCRIPTION
                    : new Description(description, Description.PLAIN_TEXT);
        }
        String description = MixcloudUtils.stringOrEmpty(cloudcast, "description");
        final JsonObject owner = MixcloudUtils.objectOrNull(cloudcast, "owner");
        final String ownerUrl = MixcloudUtils.stringOrEmpty(owner, "url");
        final String ownerName = MixcloudUtils.stringOrEmpty(owner, "displayName");
        if (!ownerUrl.isEmpty() && !ownerName.isEmpty()) {
            description += "\n\n<a href=\"" + ownerUrl + "\">" + ownerName + "</a>";
        }
        return description.isEmpty() ? Description.EMPTY_DESCRIPTION
                : new Description(description, Description.HTML);
    }

    @Override
    public long getLength() {
        return live ? 0 : MixcloudUtils.longOrDefault(cloudcast, "audioLength", 0);
    }

    @Override
    public long getViewCount() {
        return live ? MixcloudUtils.longOrDefault(liveStream, "plays", -1)
                : MixcloudUtils.longOrDefault(cloudcast, "plays", -1);
    }

    @Nullable
    @Override
    public String getTextualUploadDate() {
        if (live) {
            return null;
        }
        final String value = MixcloudUtils.stringOrEmpty(cloudcast, "publishDate");
        return value.isEmpty() ? null : value;
    }

    @Nullable
    @Override
    public DateWrapper getUploadDate() {
        final OffsetDateTime parsed = MixcloudUtils.parseDate(getTextualUploadDateSafe());
        return parsed == null ? null : new DateWrapper(parsed);
    }

    private String getTextualUploadDateSafe() {
        return live ? "" : MixcloudUtils.stringOrEmpty(cloudcast, "publishDate");
    }

    @Nonnull
    @Override
    public String getUploaderUrl() {
        if (live) {
            final String username = extractLiveUsername();
            return username.isEmpty() ? "" : MixcloudUtils.createMixcloudUrl(username);
        }
        final JsonObject owner = MixcloudUtils.objectOrNull(cloudcast, "owner");
        final String username = MixcloudUtils.stringOrEmpty(owner, "username");
        return username.isEmpty() ? MixcloudUtils.stringOrEmpty(owner, "url")
                : MixcloudUtils.createMixcloudUrl(username);
    }

    @Nonnull
    @Override
    public String getUploaderName() {
        if (live) {
            final JsonObject owner = MixcloudUtils.objectOrNull(liveStream, "owner");
            return MixcloudUtils.stringOrEmpty(owner, "displayName");
        }
        return MixcloudUtils.stringOrEmpty(MixcloudUtils.objectOrNull(cloudcast, "owner"),
                "displayName");
    }

    @Nonnull
    @Override
    public String getUploaderAvatarUrl() {
        final JsonObject owner = live ? MixcloudUtils.objectOrNull(liveStream, "owner")
                : MixcloudUtils.objectOrNull(cloudcast, "owner");
        final String pictureRoot = MixcloudUtils.stringOrEmpty(
                MixcloudUtils.objectOrNull(owner, "picture"), "urlRoot");
        return pictureRoot.isEmpty() ? "" : MixcloudUtils.createThumbnailUrl(pictureRoot, 272, 272);
    }

    private String extractLiveUsername() {
        final String url;
        try {
            final String originalUrl = getOriginalUrl();
            url = originalUrl == null ? "" : originalUrl;
        } catch (final org.schabi.newpipe.extractor.exceptions.ParsingException e) {
            return "";
        }
        final Matcher matcher = LIVE_STREAM_URL.matcher(url);
        return matcher.find() ? matcher.group(1) : "";
    }

    @Override
    public List<AudioStream> getAudioStreams() {
        if (hlsUrl != null && MixcloudUtils.isHttpUrl(hlsUrl)) {
            return List.of(new AudioStream.Builder()
                    .setId(Stream.ID_UNKNOWN)
                    .setContent(hlsUrl, true)
                    .setMediaFormat(MediaFormat.M4A)
                    .setDeliveryMethod(DeliveryMethod.HLS)
                    .setAverageBitrate(128_000)
                    .setAudioLocale("Unknown")
                    .build());
        }
        if (audioUrl != null && MixcloudUtils.isHttpUrl(audioUrl)) {
            MediaFormat format = MediaFormat.M4A;
            final String lower = audioUrl.toLowerCase(java.util.Locale.ROOT);
            if (lower.contains(".mp3")) {
                format = MediaFormat.MP3;
            } else if (lower.contains(".ogg")) {
                format = MediaFormat.OGG;
            }
            return List.of(new AudioStream.Builder()
                    .setId(Stream.ID_UNKNOWN)
                    .setContent(audioUrl, true)
                    .setMediaFormat(format)
                    .setDeliveryMethod(audioUrlHls ? DeliveryMethod.HLS : DeliveryMethod.PROGRESSIVE_HTTP)
                    .setAverageBitrate(128_000)
                    .setAudioLocale("Unknown")
                    .build());
        }
        return List.of();
    }

    @Override
    public List<VideoStream> getVideoStreams() {
        return List.of();
    }

    @Override
    public List<VideoStream> getVideoOnlyStreams() {
        return List.of();
    }

    @Override
    public StreamType getStreamType() {
        return live ? StreamType.AUDIO_LIVE_STREAM : StreamType.AUDIO_STREAM;
    }

    @Override
    public boolean isSupportComments() {
        return false;
    }

    @Override
    public boolean isSupportBulletComments() {
        return false;
    }


    @Nonnull
    @Override
    public String getHlsUrl() {
        return hlsUrl == null ? "" : hlsUrl;
    }



    private static final String CLOUDCAST_LOOKUP_QUERY = "query CloudcastLookup($lookup: "
            + "CloudcastLookup!) { cloudcast: cloudcastLookup(lookup: $lookup) { id name slug "
            + "isUnlisted isShortLength isExclusive audioType audioLength description url previewUrl "
            + "plays publishDate streamInfo(timestamper: false) { url hlsUrl dashDrmUrl hlsDrmUrl } "
            + "owner { isSubscribedTo hasProFeatures username isBranded displayName isViewer id url "
            + "picture { urlRoot } } picture { urlRoot } viewerAttribution { id } } }";

    private static final String CHANNEL_INFO_QUERY = "query ChannelInfoByUsername($lookup: "
            + "UserLookup!) { user: userLookup(lookup: $lookup) { id displayName biog isViewer city "
            + "country hasCoverPicture hasPicture url liveStream { id name streamStatus hlsUrl "
            + "thumbnailUrl slug description owner { isViewer id username displayName picture { "
            + "urlRoot } } } picture { urlRoot } coverPicture { urlRoot } followers { totalCount } } }";
}
