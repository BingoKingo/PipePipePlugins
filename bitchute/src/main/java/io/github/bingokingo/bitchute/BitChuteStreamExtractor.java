package io.github.bingokingo.bitchute;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.Image;
import org.schabi.newpipe.extractor.MediaFormat;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.AntiBotException;
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException;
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
import org.schabi.newpipe.extractor.utils.JsonUtils;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class BitChuteStreamExtractor extends StreamExtractor {
    private JsonObject video = new JsonObject();
    private JsonObject media = new JsonObject();
    private JsonObject counts = new JsonObject();

    public BitChuteStreamExtractor(final StreamingService service, final LinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String videoId = getId();
        video = postJson(downloader, BitChuteUtils.API_URL + "/beta9/video",
                request("video_id", videoId));
        try {
            media = postJson(downloader, BitChuteUtils.API_URL + "/beta/video/media",
                    request("video_id", videoId));
        } catch (final AntiBotException e) {
            throw e;
        } catch (final IOException | ExtractionException e) {
            media = new JsonObject();
        }
        try {
            counts = postJson(downloader, BitChuteUtils.API_URL + "/beta/video/counts",
                    request("video_id", videoId));
        } catch (final AntiBotException e) {
            throw e;
        } catch (final IOException | ExtractionException e) {
            counts = new JsonObject();
        }
    }

    @Nonnull
    @Override
    public String getName() throws ParsingException {
        final String name = BitChuteUtils.stringOrEmpty(video, "video_name").trim();
        if (!name.isEmpty()) {
            return name;
        }
        return getId();
    }

    @Nonnull
    @Override
    public String getThumbnailUrl() {
        return BitChuteUtils.stringOrEmpty(video, "thumbnail_url").trim();
    }

    @Nonnull
    @Override
    public List<Image> getThumbnails() throws ParsingException {
        final String thumbnail = getThumbnailUrl();
        if (thumbnail.isEmpty()) {
            return List.of();
        }
        return List.of(new Image(thumbnail, Image.HEIGHT_UNKNOWN, Image.WIDTH_UNKNOWN,
                Image.ResolutionLevel.UNKNOWN));
    }

    @Nonnull
    @Override
    public Description getDescription() {
        final String description = BitChuteUtils.stringOrEmpty(video, "description");
        return description.isEmpty() ? Description.EMPTY_DESCRIPTION
                : new Description(description, Description.HTML);
    }

    @Override
    public long getLength() {
        return BitChuteUtils.parseDuration(BitChuteUtils.stringOrEmpty(video, "duration"));
    }

    @Override
    public long getViewCount() {
        final long fallback = BitChuteUtils.longOrDefault(video, "view_count", -1L);
        return BitChuteUtils.longOrDefault(counts, "view_count", fallback);
    }

    @Override
    public long getLikeCount() {
        return BitChuteUtils.longOrDefault(counts, "like_count", -1L);
    }

    @Override
    public long getDislikeCount() {
        return BitChuteUtils.longOrDefault(counts, "dislike_count", -1L);
    }

    @Nullable
    @Override
    public String getTextualUploadDate() {
        final String value = BitChuteUtils.stringOrEmpty(video, "date_published").trim();
        return value.isEmpty() ? null : value;
    }

    @Nullable
    @Override
    public DateWrapper getUploadDate() {
        return BitChuteUtils.parseDate(getTextualUploadDate());
    }

    @Nonnull
    @Override
    public String getUploaderName() {
        final JsonObject channel = BitChuteUtils.objectOrNull(video, "channel");
        return BitChuteUtils.stringOrEmpty(channel, "channel_name").trim();
    }

    @Nonnull
    @Override
    public String getUploaderUrl() {
        final JsonObject channel = BitChuteUtils.objectOrNull(video, "channel");
        final String channelUrl = BitChuteUtils.stringOrEmpty(channel, "channel_url").trim();
        final String resolved = BitChuteUtils.resolveUrl(channelUrl, BitChuteUtils.BASE_URL);
        return resolved == null ? "" : resolved;
    }

    @Nonnull
    @Override
    public String getUploaderAvatarUrl() {
        final JsonObject channel = BitChuteUtils.objectOrNull(video, "channel");
        return BitChuteUtils.stringOrEmpty(channel, "thumbnail_url").trim();
    }

    @Override
    public boolean isUploaderVerified() {
        return false;
    }

    @Nonnull
    @Override
    public List<String> getTags() {
        return BitChuteUtils.stringList(video, "hashtags");
    }

    @Override
    public int getAgeLimit() {
        return ageLimit(BitChuteUtils.stringOrEmpty(video, "sensitivity_id").trim());
    }

    @Override
    public List<AudioStream> getAudioStreams() {
        return List.of();
    }

    @Override
    public List<VideoStream> getVideoStreams() throws ExtractionException {
        final String mediaUrl = BitChuteUtils.stringOrEmpty(media, "media_url").trim();
        if (mediaUrl.isEmpty() || !BitChuteUtils.isHttpUrl(mediaUrl)) {
            return List.of();
        }

        final String mediaType = BitChuteUtils.stringOrEmpty(media, "media_type").trim();
        final String lowerMediaUrl = mediaUrl.toLowerCase(Locale.ROOT);
        final boolean mp4 = "MPEG-4".equalsIgnoreCase(mediaType)
                || lowerMediaUrl.contains(".mp4") || lowerMediaUrl.endsWith(".mp4");
        if (!mp4) {
            return List.of();
        }

        return List.of(new VideoStream.Builder()
                .setId(Stream.ID_UNKNOWN)
                .setContent(mediaUrl, true)
                .setMediaFormat(MediaFormat.MPEG_4)
                .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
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

    @Override
    public boolean isSupportRelatedItems() {
        return false;
    }

    static JsonObject request(final String key, final String value) {
        final JsonObject body = new JsonObject();
        body.put(key, value);
        return body;
    }

    static JsonObject postJson(@Nonnull final Downloader downloader,
                               final String endpoint,
                               final JsonObject body) throws IOException, ExtractionException {
        final byte[] data = body.toString().getBytes(StandardCharsets.UTF_8);
        final Response response = downloader.post(endpoint, Map.of(
                "Content-Type", List.of("application/json"),
                "User-Agent", List.of("Mozilla/5.0 PipePipe")), data);
        checkSuccessfulResponse(response, endpoint);
        final JsonObject result = JsonUtils.toJsonObject(response.responseBody());
        if (result.get("error") != null) {
            throw new ContentNotAvailableException("BitChute API error at " + endpoint
                    + responseErrorSuffix(response.responseBody()));
        }
        return result;
    }

    private static void checkSuccessfulResponse(@Nullable final Response response,
                                                final String endpoint) throws ExtractionException {
        if (response == null) {
            throw new ContentNotAvailableException("BitChute API at " + endpoint
                    + ": empty HTTP response");
        }
        if (response.responseCode() < 200 || response.responseCode() >= 300) {
            throw new ContentNotAvailableException("BitChute API at " + endpoint + ": HTTP "
                    + response.responseCode() + responseErrorSuffix(response.responseBody()));
        }
    }

    private static String responseErrorSuffix(@Nullable final String body) {
        if (body == null || body.isBlank()) {
            return "";
        }
        try {
            final JsonObject errorBody = JsonUtils.toJsonObject(body);
            final JsonObject error = BitChuteUtils.objectOrNull(errorBody, "error");
            final String message = BitChuteUtils.stringOrEmpty(error, "message").trim();
            return message.isEmpty() ? "" : ": " + message;
        } catch (final ParsingException e) {
            return "";
        }
    }

    private static int ageLimit(@Nullable final String sensitivity) {
        if ("safe".equals(sensitivity)) {
            return NO_AGE_LIMIT;
        }
        if ("nsfw".equals(sensitivity)) {
            return 18;
        }
        if ("nsfl".equals(sensitivity)) {
            return 21;
        }
        return 16;
    }
}
