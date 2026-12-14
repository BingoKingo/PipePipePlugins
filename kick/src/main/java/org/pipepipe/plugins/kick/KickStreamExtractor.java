package org.pipepipe.plugins.kick;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.MediaFormat;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.ParsingException;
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

public class KickStreamExtractor extends StreamExtractor {
    @Nullable
    private JsonObject channel;
    @Nullable
    private JsonObject stream;
    private boolean savedVideo;
    private String videoUrl = "";
    private String hlsUrl = "";
    private String title = "";
    private String thumbnail = "";
    private long duration;
    private long viewCount = -1;
    private String description = "";
    private OffsetDateTime uploadDate;
    private String originalLink = "";

    public KickStreamExtractor(final StreamingService service, final LinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        originalLink = getOriginalUrl();
        if (originalLink == null || originalLink.isBlank()) {
            originalLink = getUrl();
        }

        if (originalLink.contains("/videos/")) {
            fetchSavedVideo(downloader, originalLink);
        } else {
            fetchLiveVideo(downloader, originalLink);
        }
    }

    private void fetchLiveVideo(final Downloader downloader, final String url)
            throws IOException, ExtractionException {
        savedVideo = false;
        final String login = KickUtils.extractUsername(url);
        channel = KickUtils.getJson(downloader, KickUtils.BASE_URL + "api/v2/channels/" + login);
        final JsonObject livestream = KickUtils.objectOrNull(channel, "livestream");
        if (livestream == null) {
            throw new ExtractionException("Channel is not live");
        }
        stream = livestream;

        title = !KickUtils.stringOrEmpty(livestream, "session_title").isEmpty()
                ? KickUtils.stringOrEmpty(livestream, "session_title") : KickInfoItems.channelUsername(channel);
        hlsUrl = KickUtils.stringOrEmpty(channel, "playback_url");
        if (hlsUrl.isEmpty()) {
            hlsUrl = KickUtils.stringOrEmpty(livestream, "playback_url");
        }
        thumbnail = "https://web.kick.com/api/v1/channels/"
                + KickUtils.stringOrEmpty(channel, "id") + "/thumbnail.jpeg";
        final String streamThumbnail = KickInfoItems.thumbnailSrc(livestream);
        if (!streamThumbnail.isEmpty()) {
            thumbnail = streamThumbnail;
        }
        duration = KickUtils.longOrDefault(livestream, "duration", 0);
        viewCount = KickUtils.longOrDefault(livestream, "viewer_count", -1);
        uploadDate = KickUtils.parseDate(KickUtils.stringOrEmpty(livestream, "start_time"));
        description = KickUtils.stringOrEmpty(KickUtils.objectOrNull(channel, "user"), "bio");
    }

    private void fetchSavedVideo(final Downloader downloader, final String url)
            throws IOException, ExtractionException {
        savedVideo = true;
        final java.util.regex.Matcher idMatcher = java.util.regex.Pattern
                .compile("/videos/([a-zA-Z0-9-_]+)").matcher(url);
        if (!idMatcher.find()) {
            throw new ExtractionException("Invalid Kick VOD URL: " + url);
        }
        String id = idMatcher.group(1);
        final String login = KickUtils.extractUsername(url);


        if (!id.matches("(?i)^[0-9a-f]{8}-[0-9a-f]{4}-7.*")) {
            try {
                final JsonObject legacy = KickUtils.getJson(downloader,
                        KickUtils.BASE_URL + "api/v1/video/" + id);
                final JsonObject livestream = KickUtils.objectOrNull(legacy, "livestream");
                final String vodId = KickUtils.stringOrEmpty(livestream, "vod_id");
                if (!vodId.isEmpty()) {
                    id = vodId;
                }
            } catch (final IOException | ExtractionException e) {

            }
        }

        channel = KickUtils.getJson(downloader, KickUtils.BASE_URL + "api/v1/channels/" + login);
        final String channelId = KickUtils.stringOrEmpty(channel, "id");
        if (channelId.isEmpty()) {
            throw new ExtractionException("Kick channel not found: " + login);
        }
        final JsonObject response = KickUtils.getJson(downloader,
                "https://web.kick.com/api/v1/channels/" + channelId + "/videos/" + id);
        final JsonObject vod;
        final Object data = response.get("data");
        if (data instanceof JsonObject) {
            vod = (JsonObject) data;
        } else if (data instanceof JsonArray && !((JsonArray) data).isEmpty()
                && ((JsonArray) data).get(0) instanceof JsonObject) {
            vod = (JsonObject) ((JsonArray) data).get(0);
        } else {
            vod = response;
        }

        title = KickUtils.stringOrEmpty(vod, "title");
        hlsUrl = KickUtils.stringOrEmpty(vod, "recording_url");
        thumbnail = KickInfoItems.thumbnailSrc(vod);
        duration = KickUtils.longOrDefault(vod, "duration", 0);
        viewCount = KickUtils.longOrDefault(vod, "viewer_count", -1);
        uploadDate = KickUtils.parseDate(KickUtils.stringOrEmpty(vod, "start_time"));
        description = KickUtils.stringOrEmpty(KickUtils.objectOrNull(channel, "user"), "bio");
        videoUrl = KickUtils.BASE_URL + KickInfoItems.channelSlug(channel) + "/videos/" + id;
    }

    @Nonnull
    @Override
    public String getName() {
        return title.isEmpty() ? KickInfoItems.channelUsername(channel) : title;
    }

    @Nonnull
    @Override
    public String getThumbnailUrl() {
        return thumbnail;
    }

    @Nonnull
    @Override
    public Description getDescription() {
        return description.isEmpty() ? Description.EMPTY_DESCRIPTION
                : new Description(description, Description.PLAIN_TEXT);
    }

    @Override
    public long getLength() {
        return duration;
    }

    @Override
    public long getViewCount() {
        return viewCount;
    }

    @Nullable
    @Override
    public String getTextualUploadDate() {
        return uploadDate == null ? null : uploadDate.toString();
    }

    @Nullable
    @Override
    public DateWrapper getUploadDate() {
        return uploadDate == null ? null : new DateWrapper(uploadDate);
    }

    @Nonnull
    @Override
    public String getUploaderUrl() {
        final String slug = KickInfoItems.channelSlug(channel);
        return slug.isEmpty() ? "" : KickUtils.channelUrl(slug);
    }

    @Nonnull
    @Override
    public String getUploaderName() {
        return KickInfoItems.channelUsername(channel);
    }

    @Nonnull
    @Override
    public String getUploaderAvatarUrl() {
        return KickInfoItems.channelProfilePic(channel);
    }

    @Override
    public List<AudioStream> getAudioStreams() {
        return List.of();
    }

    @Override
    public List<VideoStream> getVideoStreams() {
        if (!KickUtils.isHttpUrl(hlsUrl)) {
            return List.of();
        }
        return List.of(new VideoStream.Builder()
                .setId(Stream.ID_UNKNOWN)
                .setContent(hlsUrl, true)
                .setMediaFormat(MediaFormat.MPEG_4)
                .setDeliveryMethod(DeliveryMethod.HLS)
                .setIsVideoOnly(false)
                .setResolution(VideoStream.RESOLUTION_UNKNOWN)
                .build());
    }

    @Override
    public List<VideoStream> getVideoOnlyStreams() {
        return List.of();
    }

    @Override
    public StreamType getStreamType() {
        return savedVideo ? StreamType.VIDEO_STREAM : StreamType.LIVE_STREAM;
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
