package org.pipepipe.plugins.nasaplus;

import com.grack.nanojson.JsonArray;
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

public class NasaPlusStreamExtractor extends StreamExtractor {
    private static final Pattern VIDEO_URL_REGEX = Pattern.compile(
            "plus\\.nasa\\.gov/video/([^/?#]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern SCHEDULED_VIDEO_URL_REGEX = Pattern.compile(
            "plus\\.nasa\\.gov/scheduled-video/([^/?#]+)", Pattern.CASE_INSENSITIVE);

    @Nullable
    private JsonObject item;
    private boolean scheduled;
    @Nullable
    private NasaPlusInfoItems.ScheduledStatus scheduledStatus;

    public NasaPlusStreamExtractor(final StreamingService service, final LinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String url = getOriginalUrl() == null ? "" : getOriginalUrl();

        final Matcher scheduledMatch = SCHEDULED_VIDEO_URL_REGEX.matcher(url);
        if (scheduledMatch.find()) {
            scheduled = true;
            final String slug = scheduledMatch.group(1);
            final JsonArray results = NasaPlusUtils.getJsonArray(downloader,
                    NasaPlusUtils.API_BASE_URL + "/scheduled_video?slug="
                            + NasaPlusUtils.urlEncode(slug) + "&_embed=wp:featuredmedia");
            if (results.isEmpty() || !(results.get(0) instanceof JsonObject)) {
                throw new ContentNotAvailableException("Scheduled event not found: " + slug);
            }
            item = (JsonObject) results.get(0);
            scheduledStatus = NasaPlusInfoItems.scheduledStatus(item);
            return;
        }

        final Matcher matcher = VIDEO_URL_REGEX.matcher(url);
        if (!matcher.find()) {
            throw new ContentNotAvailableException("Invalid video URL: " + url);
        }
        final String slug = matcher.group(1);
        final JsonArray results = NasaPlusUtils.getJsonArray(downloader,
                NasaPlusUtils.API_BASE_URL + "/video?slug=" + NasaPlusUtils.urlEncode(slug));
        if (results.isEmpty() || !(results.get(0) instanceof JsonObject)) {
            throw new ContentNotAvailableException("Video not found: " + slug);
        }
        item = (JsonObject) results.get(0);
    }

    @Nonnull
    @Override
    public String getName() {
        return NasaPlusUtils.title(item);
    }

    @Nonnull
    @Override
    public String getThumbnailUrl() {
        return scheduled ? NasaPlusUtils.scheduledThumbnail(item) : NasaPlusUtils.thumbnail(item);
    }

    @Nonnull
    @Override
    public Description getDescription() {
        String description = NasaPlusUtils.extractContent(item);
        if (!scheduled) {
            description = append(description,
                    buildLabelValueLine("Rating", NasaPlusUtils.metaString(item, "rating")));
        }
        if (description.isEmpty()) {
            return Description.EMPTY_DESCRIPTION;
        }
        return new Description(description, Description.PLAIN_TEXT);
    }

    private static String append(final String current, final String line) {
        if (line == null || line.isEmpty()) {
            return current;
        }
        return current.isEmpty() ? line : current + "\n" + line;
    }

    private static String buildLabelValueLine(final String label, final String value) {
        return value == null || value.isEmpty() ? "" : label + ": " + value;
    }

    @Override
    public long getLength() {
        if (scheduled) {
            return NasaPlusInfoItems.scheduledDuration(item, scheduledStatus != null
                    && scheduledStatus.liveOrPlanned);
        }
        return NasaPlusUtils.metaNumber(item, "runtime");
    }

    @Override
    public long getViewCount() {
        return -1;
    }

    @Nullable
    @Override
    public String getTextualUploadDate() {
        if (scheduled) {
            final long startTime = NasaPlusUtils.metaNumber(item, "first_aired_date");
            if (startTime > 0) {
                return OffsetDateTime.ofInstant(java.time.Instant.ofEpochSecond(startTime),
                        java.time.ZoneOffset.UTC).toString();
            }
            return null;
        }
        String value = NasaPlusUtils.stringOrEmpty(item, "date_gmt");
        if (value.isEmpty()) {
            value = NasaPlusUtils.stringOrEmpty(item, "date");
        }
        return value.isEmpty() ? null : value;
    }

    @Nullable
    @Override
    public DateWrapper getUploadDate() {
        if (scheduled) {
            final long startTime = NasaPlusUtils.metaNumber(item, "first_aired_date");
            if (startTime <= 0) {
                return null;
            }
            return new DateWrapper(OffsetDateTime.ofInstant(java.time.Instant.ofEpochSecond(startTime),
                    java.time.ZoneOffset.UTC));
        }
        String value = NasaPlusUtils.stringOrEmpty(item, "date_gmt");
        if (value.isEmpty()) {
            value = NasaPlusUtils.stringOrEmpty(item, "date");
        }
        final OffsetDateTime parsed = NasaPlusUtils.parseDate(value);
        return parsed == null ? null : new DateWrapper(parsed);
    }

    @Nonnull
    @Override
    public String getUploaderUrl() {
        return NasaPlusUtils.BASE_URL;
    }

    @Nonnull
    @Override
    public String getUploaderName() {
        return "NASA+";
    }

    @Override
    public List<AudioStream> getAudioStreams() {
        return List.of();
    }

    @Override
    public List<VideoStream> getVideoStreams() {
        if (scheduled) {
            if (scheduledStatus == null) {
                return List.of();
            }
            final String videoUrl = NasaPlusUtils.metaString(item, "video-url");
            if (videoUrl.isEmpty() || !NasaPlusUtils.isHttpUrl(videoUrl)) {
                return List.of();
            }
            if (scheduledStatus.isLive) {
                return List.of(hls(videoUrl));
            }
            if (scheduledStatus.isUpcoming || scheduledStatus.isPast) {

                if (scheduledStatus.isPast) {
                    return List.of(hls(videoUrl));
                }
                return List.of();
            }
            return List.of(hls(videoUrl));
        }

        final String primaryUrl = NasaPlusUtils.metaString(item, "video-url");
        final String fallbackUrl = NasaPlusUtils.metaString(item, "preview-url");
        final String sourceUrl = !primaryUrl.isEmpty() ? primaryUrl : fallbackUrl;
        if (!NasaPlusUtils.isHttpUrl(sourceUrl)) {
            return List.of();
        }
        return List.of(hls(sourceUrl));
    }

    private static VideoStream hls(final String url) {
        return new VideoStream.Builder()
                .setId(Stream.ID_UNKNOWN)
                .setContent(url, true)
                .setMediaFormat(MediaFormat.MPEG_4)
                .setDeliveryMethod(DeliveryMethod.HLS)
                .setIsVideoOnly(false)
                .setResolution(VideoStream.RESOLUTION_UNKNOWN)
                .build();
    }

    @Override
    public List<VideoStream> getVideoOnlyStreams() {
        return List.of();
    }

    @Override
    public StreamType getStreamType() {
        if (scheduled && scheduledStatus != null && scheduledStatus.liveOrPlanned) {
            return StreamType.LIVE_STREAM;
        }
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
