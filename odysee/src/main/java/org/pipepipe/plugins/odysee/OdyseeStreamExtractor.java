package org.pipepipe.plugins.odysee;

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
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class OdyseeStreamExtractor extends StreamExtractor {
    private static final Pattern REGEX_DETAILS_URL = Pattern.compile(
            "^(https://(?:odysee\\.com|open\\.lbry\\.com)/|lbry://)"
                    + "((@[^/@]+)(:|#)([a-fA-F0-9]+)/)?"
                    + "([^/@]+)(:|#)([a-fA-F0-9]+)(\\?|$)", Pattern.CASE_INSENSITIVE);
    private static final Pattern REGEX_LBRY_EMBED_URL = Pattern.compile(
            "^https://lbry\\.tv/\\$/embed/([^/]+)/([a-fA-F0-9]+)(\\?|$)");
    private static final Pattern REGEX_ODYSEE_EMBED_URL = Pattern.compile(
            "^https://odysee\\.com/\\$/embed/([^/]+)/([a-fA-F0-9]+)(\\?|$)");

    @Nullable
    private JsonObject claim;

    public OdyseeStreamExtractor(final StreamingService service, final LinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String originalUrl = getOriginalUrl() == null ? "" : getOriginalUrl();
        final String claimShortUrl = claimShortUrl(originalUrl);
        if (claimShortUrl == null || claimShortUrl.isEmpty()) {
            throw new ContentNotAvailableException("Invalid Odysee content URL: " + originalUrl);
        }

        claim = OdyseeUtils.resolveClaim(downloader, claimShortUrl);
        if (claim == null) {
            throw new ContentNotAvailableException("Failed to resolve content: " + claimShortUrl);
        }

    }

    @Nullable
    static String claimShortUrl(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        final String decoded;
        try {
            decoded = java.net.URLDecoder.decode(url, java.nio.charset.StandardCharsets.UTF_8);
        } catch (final IllegalArgumentException e) {

            final String fallback = url;
            return claimShortUrlNoDecode(fallback);
        }
        return claimShortUrlNoDecode(decoded);
    }

    @Nullable
    private static String claimShortUrlNoDecode(final String url) {
        Matcher matcher = REGEX_DETAILS_URL.matcher(url);
        if (matcher.matches()) {
            final String videoSlug = matcher.group(6);
            final String videoId = matcher.group(8);
            return "lbry://" + videoSlug + "#" + videoId;
        }
        matcher = REGEX_LBRY_EMBED_URL.matcher(url);
        if (matcher.matches()) {
            return "lbry://" + matcher.group(1) + "#" + matcher.group(2);
        }
        matcher = REGEX_ODYSEE_EMBED_URL.matcher(url);
        if (matcher.matches()) {
            return "lbry://" + matcher.group(1) + "#" + matcher.group(2);
        }
        return null;
    }

    @Nonnull
    @Override
    public String getName() {
        final JsonObject value = OdyseeUtils.objectOrNull(claim, "value");
        return OdyseeUtils.stringOrEmpty(value, "title");
    }

    @Nonnull
    @Override
    public String getThumbnailUrl() {
        final JsonObject value = OdyseeUtils.objectOrNull(claim, "value");
        return OdyseeUtils.stringOrEmpty(OdyseeUtils.objectOrNull(value, "thumbnail"), "url");
    }

    @Nonnull
    @Override
    public Description getDescription() {
        final JsonObject value = OdyseeUtils.objectOrNull(claim, "value");
        final String description = OdyseeUtils.stringOrEmpty(value, "description");
        return description.isEmpty() ? Description.EMPTY_DESCRIPTION
                : new Description(description, Description.HTML);
    }

    @Override
    public long getLength() {
        return OdyseeInfoItems.duration(claim);
    }

    @Override
    public long getViewCount() {
        return -1;
    }

    @Override
    public long getLikeCount() {
        return -1;
    }

    @Override
    public long getDislikeCount() {
        return -1;
    }

    @Nullable
    @Override
    public String getTextualUploadDate() {
        final long releaseTime = OdyseeInfoItems.releaseTime(claim);
        return releaseTime <= 0 ? null : OffsetDateTime.ofInstant(Instant.ofEpochSecond(releaseTime),
                ZoneOffset.UTC).toString();
    }

    @Nullable
    @Override
    public DateWrapper getUploadDate() {
        final long releaseTime = OdyseeInfoItems.releaseTime(claim);
        return releaseTime <= 0 ? null : new DateWrapper(OffsetDateTime.ofInstant(
                Instant.ofEpochSecond(releaseTime), ZoneOffset.UTC));
    }

    @Nonnull
    @Override
    public String getUploaderUrl() {
        final JsonObject signingChannel = OdyseeUtils.objectOrNull(claim, "signing_channel");
        return OdyseeUtils.stringOrEmpty(signingChannel, "permanent_url");
    }

    @Nonnull
    @Override
    public String getUploaderName() {
        final JsonObject signingChannel = OdyseeUtils.objectOrNull(claim, "signing_channel");
        final JsonObject channelValue = OdyseeUtils.objectOrNull(signingChannel, "value");
        final String title = OdyseeUtils.stringOrEmpty(channelValue, "title");
        if (!title.isEmpty()) {
            return title;
        }
        final String name = OdyseeUtils.stringOrEmpty(signingChannel, "name");
        return name.isEmpty() ? "Anonymous" : name;
    }

    @Nonnull
    @Override
    public String getUploaderAvatarUrl() {
        final JsonObject signingChannel = OdyseeUtils.objectOrNull(claim, "signing_channel");
        final JsonObject channelValue = OdyseeUtils.objectOrNull(signingChannel, "value");
        return OdyseeUtils.stringOrEmpty(OdyseeUtils.objectOrNull(channelValue, "thumbnail"), "url");
    }

    @Override
    public List<AudioStream> getAudioStreams() {
        if (claim == null) {
            return List.of();
        }
        final JsonObject value = OdyseeUtils.objectOrNull(claim, "value");
        if (!"audio".equals(OdyseeUtils.stringOrEmpty(value, "stream_type"))) {
            return List.of();
        }
        final String claimId = OdyseeUtils.stringOrEmpty(claim, "claim_id");
        final JsonObject source = OdyseeUtils.objectOrNull(value, "source");
        final String sdHash = OdyseeUtils.stringOrEmpty(source, "sd_hash");
        if (claimId.isEmpty() || sdHash.isEmpty()) {
            return List.of();
        }
        final String mediaType = OdyseeUtils.stringOrEmpty(source, "media_type");
        final String audioUrl = "https://player.odycdn.com/v6/streams/" + claimId + "/" + sdHash
                + ".mp4";
        return List.of(new AudioStream.Builder()
                .setId(Stream.ID_UNKNOWN)
                .setContent(audioUrl, true)
                .setMediaFormat(MediaFormat.M4A)
                .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
                .setAverageBitrate(AudioStream.UNKNOWN_BITRATE)
                .setRequestHeaders(OdyseeUtils.REQUEST_HEADERS)
                .build());
    }

    @Override
    public List<VideoStream> getVideoStreams() {
        final List<VideoStream> streams = new ArrayList<>();
        if (claim == null) {
            return streams;
        }
        final JsonObject value = OdyseeUtils.objectOrNull(claim, "value");
        final String streamType = OdyseeUtils.stringOrEmpty(value, "stream_type");
        if ("audio".equals(streamType)) {
            return streams;
        }

        final String claimId = OdyseeUtils.stringOrEmpty(claim, "claim_id");
        final String name = OdyseeUtils.stringOrEmpty(claim, "name");
        final JsonObject source = OdyseeUtils.objectOrNull(value, "source");
        final String sdHash = OdyseeUtils.stringOrEmpty(source, "sd_hash");
        final JsonObject videoInfo = OdyseeUtils.objectOrNull(value, "video");
        final int videoHeight = (int) OdyseeUtils.longOrDefault(videoInfo, "height", 0);
        final int videoWidth = (int) OdyseeUtils.longOrDefault(videoInfo, "width", 0);
        final String mediaType = OdyseeUtils.stringOrEmpty(source, "media_type");

        if (sdHash.isEmpty()) {
            if ("video".equals(streamType)) {
                streams.add(progressive(
                        "https://cdn.lbryplayer.xyz/content/claims/" + name + "/" + claimId
                                + "/stream", videoWidth, videoHeight, MediaFormat.MPEG_4));
            }
            return streams;
        }


        streams.add(new VideoStream.Builder()
                .setId(Stream.ID_UNKNOWN)
                .setContent("https://player.odycdn.com/v6/streams/" + claimId + "/" + sdHash
                        + "/master.m3u8", true)
                .setMediaFormat(MediaFormat.MPEG_4)
                .setDeliveryMethod(DeliveryMethod.HLS)
                .setIsVideoOnly(false)
                .setResolution(resolution(videoWidth, videoHeight))
                .setWidth(videoWidth)
                .setHeight(videoHeight)
                .setRequestHeaders(OdyseeUtils.REQUEST_HEADERS)
                .build());


        final String sdHashPrefix = sdHash.length() >= 6 ? sdHash.substring(0, 6) : sdHash;
        streams.add(progressive("https://player.odycdn.com/v6/streams/" + claimId + "/"
                + sdHashPrefix + ".mp4", videoWidth, videoHeight, MediaFormat.MPEG_4));
        return streams;
    }

    private static VideoStream progressive(final String url, final int width, final int height,
                                           final MediaFormat format) {
        return new VideoStream.Builder()
                .setId(Stream.ID_UNKNOWN)
                .setContent(url, true)
                .setMediaFormat(format)
                .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
                .setIsVideoOnly(false)
                .setResolution(resolution(width, height))
                .setWidth(width)
                .setHeight(height)
                .setRequestHeaders(OdyseeUtils.REQUEST_HEADERS)
                .build();
    }

    private static String resolution(final int width, final int height) {
        return width > 0 && height > 0 ? width + "x" + height : VideoStream.RESOLUTION_UNKNOWN;
    }

    @Override
    public List<VideoStream> getVideoOnlyStreams() {
        return List.of();
    }

    @Override
    public StreamType getStreamType() {
        return StreamType.VIDEO_STREAM;
    }

    @Override
    public boolean isSupportComments() {
        return false;
    }

    @Override
    public boolean isSupportBulletComments() {
        return false;
    }
}
