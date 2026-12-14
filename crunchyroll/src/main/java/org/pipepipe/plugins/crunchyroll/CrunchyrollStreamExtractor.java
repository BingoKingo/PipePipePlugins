package org.pipepipe.plugins.crunchyroll;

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
import org.schabi.newpipe.extractor.stream.SubtitlesStream;
import org.schabi.newpipe.extractor.stream.VideoStream;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class CrunchyrollStreamExtractor extends StreamExtractor {
    @Nullable
    private JsonObject episode;
    @Nullable
    private JsonObject metadata;
    @Nullable
    private JsonObject play;
    @Nonnull
    private Map<String, List<String>> manifestHeaders = Map.of();

    public CrunchyrollStreamExtractor(final StreamingService service, final LinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String videoId = getId();

        final JsonObject episodeResponse = CrunchyrollUtils.getJson(downloader,
                CrunchyrollUtils.objectUrl(videoId));
        episode = CrunchyrollUtils.firstObject(episodeResponse);
        if (episode == null) {
            throw new ExtractionException("This episode is not available");
        }
        metadata = CrunchyrollUtils.objectOrNull(episode, "episode_metadata");
        if (metadata == null) {
            metadata = episode;
        }

        manifestHeaders = CrunchyrollUtils.headers(downloader);

        try {

            final String playUrl = "https://cr-play-service.prd.crunchyrollsvc.com/v1/"
                    + videoId + "/web/firefox/play";
            final org.schabi.newpipe.extractor.downloader.Response response =
                    downloader.get(playUrl, manifestHeaders);
            if (response != null && response.responseCode() >= 200 && response.responseCode() < 300
                    && !response.responseBody().isBlank()) {
                play = CrunchyrollUtils.parseJson(response.responseBody(), "play response");
            }
        } catch (final IOException | ExtractionException e) {
            play = null;
        }
    }

    @Nonnull
    @Override
    public String getName() throws ParsingException {
        final String title = CrunchyrollUtils.stringOrEmpty(episode, "title");
        final long seasonNumber = CrunchyrollUtils.longOrDefault(metadata, "season_number", -1);
        final long episodeNumber = CrunchyrollUtils.longOrDefault(metadata, "episode_number", -1);
        final StringBuilder name = new StringBuilder();
        if (seasonNumber > 0) {
            name.append('S').append(seasonNumber);
            if (episodeNumber > 0) {
                name.append('E').append(episodeNumber);
            }
            name.append(" - ");
        }
        name.append(title.isEmpty() ? getId() : title);
        return name.toString();
    }

    @Nonnull
    @Override
    public String getThumbnailUrl() {
        return CrunchyrollUtils.imageUrl(CrunchyrollUtils.objectOrNull(episode, "images"),
                "thumbnail");
    }

    @Nonnull
    @Override
    public Description getDescription() {
        final String description = CrunchyrollUtils.stringOrEmpty(episode, "description");
        return description.isEmpty() ? Description.EMPTY_DESCRIPTION
                : new Description(description, Description.HTML);
    }

    @Override
    public long getLength() {
        final long durationMs = CrunchyrollUtils.longOrDefault(metadata, "duration_ms", -1);
        return durationMs > 0 ? durationMs / 1000 : 0;
    }

    @Override
    public long getViewCount() {
        return -1;
    }

    @Override
    public long getLikeCount() {
        final JsonObject rating = CrunchyrollUtils.objectOrNull(episode, "rating");
        if (rating == null) {
            return -1;
        }
        final JsonObject up = CrunchyrollUtils.objectOrNull(rating, "up");
        return up == null ? -1 : CrunchyrollUtils.longOrDefault(up, "count", -1);
    }

    @Override
    public long getDislikeCount() {
        final JsonObject rating = CrunchyrollUtils.objectOrNull(episode, "rating");
        if (rating == null) {
            return -1;
        }
        final JsonObject down = CrunchyrollUtils.objectOrNull(rating, "down");
        return down == null ? -1 : CrunchyrollUtils.longOrDefault(down, "count", -1);
    }

    @Nullable
    @Override
    public String getTextualUploadDate() {
        final String value = CrunchyrollUtils.stringOrEmpty(metadata, "upload_date");
        return value.isEmpty() ? null : value;
    }

    @Nullable
    @Override
    public DateWrapper getUploadDate() {
        final OffsetDateTime parsed = CrunchyrollUtils.parseDate(getTextualUploadDate());
        return parsed == null ? null : new DateWrapper(parsed);
    }

    @Nonnull
    @Override
    public String getUploaderUrl() {
        final String seriesId = CrunchyrollUtils.stringOrEmpty(metadata, "series_id");
        if (seriesId.isEmpty()) {
            return "";
        }
        return CrunchyrollUtils.seriesUrl(seriesId,
                CrunchyrollUtils.stringOrEmpty(metadata, "series_slug_title"));
    }

    @Nonnull
    @Override
    public String getUploaderName() {
        return CrunchyrollUtils.stringOrEmpty(metadata, "series_title");
    }

    @Override
    public boolean requiresMembership() {
        return CrunchyrollUtils.booleanOrDefault(metadata, "is_premium_only", false);
    }

    @Override
    public List<AudioStream> getAudioStreams() {
        return List.of();
    }

    @Nullable
    @Override
    public Map<String, String> getManifestRequestHeaders() {
        return toSingleMap(manifestHeaders);
    }

    @Override
    public List<VideoStream> getVideoStreams() {
        final List<VideoStream> streams = new ArrayList<>();
        if (play == null) {
            return streams;
        }

        final String dashUrl = CrunchyrollUtils.stringOrEmpty(play, "url");
        if (CrunchyrollUtils.isHttpUrl(dashUrl)) {
            streams.add(dashStream(dashUrl, Stream.ID_UNKNOWN));
        }

        final JsonObject hardSubs = CrunchyrollUtils.objectOrNull(play, "hardSubs");
        if (hardSubs != null) {
            for (final Map.Entry<String, Object> hardSub : hardSubs.entrySet()) {
                if (hardSub.getValue() instanceof JsonObject) {
                    final String url = CrunchyrollUtils.stringOrEmpty(
                            (JsonObject) hardSub.getValue(), "url");
                    if (CrunchyrollUtils.isHttpUrl(url)) {
                        streams.add(dashStream(url, hardSub.getKey()));
                    }
                }
            }
        }
        return streams;
    }

    private VideoStream dashStream(final String url, final String id) {
        return new VideoStream.Builder()
                .setId(id == null || id.isEmpty() ? Stream.ID_UNKNOWN : id)
                .setContent(url, true)
                .setMediaFormat(MediaFormat.MPEG_4)
                .setDeliveryMethod(DeliveryMethod.DASH)
                .setIsVideoOnly(false)
                .setResolution(VideoStream.RESOLUTION_UNKNOWN)
                .setRequestHeaders(toSingleMap(manifestHeaders))
                .build();
    }

    private static Map<String, String> toSingleMap(final Map<String, List<String>> headers) {
        final java.util.HashMap<String, String> result = new java.util.HashMap<>();
        for (final Map.Entry<String, List<String>> entry : headers.entrySet()) {
            if (entry.getValue() != null && !entry.getValue().isEmpty()) {
                result.put(entry.getKey(), entry.getValue().get(0));
            }
        }
        return result;
    }

    @Override
    public List<VideoStream> getVideoOnlyStreams() {
        return List.of();
    }

    @Override
    public StreamType getStreamType() {
        return StreamType.VIDEO_STREAM;
    }

    @Nonnull
    @Override
    public List<SubtitlesStream> getSubtitlesDefault() {
        final List<SubtitlesStream> subtitles = new ArrayList<>();
        if (play == null) {
            return subtitles;
        }
        addSubtitles(subtitles, CrunchyrollUtils.objectOrNull(play, "subtitles"), false);
        addSubtitles(subtitles, CrunchyrollUtils.objectOrNull(play, "captions"), true);
        return subtitles;
    }

    private static void addSubtitles(final List<SubtitlesStream> out, @Nullable final JsonObject source,
                                     final boolean captions) {
        if (source == null) {
            return;
        }
        for (final Map.Entry<String, Object> entry : source.entrySet()) {
            if (!(entry.getValue() instanceof JsonObject)) {
                continue;
            }
            final JsonObject subtitleInfo = (JsonObject) entry.getValue();
            String url = CrunchyrollUtils.stringOrEmpty(subtitleInfo, "url");
            if (!CrunchyrollUtils.isHttpUrl(url)) {
                continue;
            }
            String language = CrunchyrollUtils.stringOrEmpty(subtitleInfo, "language");
            if (language.isEmpty()) {
                language = CrunchyrollUtils.stringOrEmpty(subtitleInfo, "locale");
            }
            if (language.isEmpty()) {
                language = entry.getKey();
            }
            out.add(new SubtitlesStream.Builder()
                    .setId(entry.getKey() + (captions ? "-cc" : ""))
                    .setContent(url, true)
                    .setMediaFormat(MediaFormat.VTT)
                    .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
                    .setLanguageCode(language)
                    .setAutoGenerated(captions)
                    .build());
        }
    }

    @Override
    public boolean isSupportBulletComments() {
        return false;
    }

    @Override
    public boolean isSupportComments() {
        return false;
    }
}
