package org.pipepipe.plugins.curiositystream;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.MediaFormat;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.linkhandler.LinkHandler;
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
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CuriosityStreamStreamExtractor extends StreamExtractor {
    private static final Pattern CONTENT_URL = Pattern.compile(
            "curiositystream\\.com/(?:title|video|media|documentary|episode)/(\\d+)",
            Pattern.CASE_INSENSITIVE);

    @Nullable
    private JsonObject media;
    @Nullable
    private JsonObject collection;

    public CuriosityStreamStreamExtractor(final StreamingService service, final LinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String contentId = extractContentId(getOriginalUrl());
        if (contentId == null || contentId.isEmpty()) {
            throw new ExtractionException("Invalid Curiosity Stream URL");
        }


        JsonObject details = null;
        try {
            details = CuriosityStreamUtils.getJson(downloader, CuriosityStreamUtils.API_V1
                    + "/media/" + contentId + "?encodingsNew=true&encodingsFormat=m3u8");
        } catch (final IOException | ExtractionException e) {

        }
        if (details == null) {
            details = CuriosityStreamUtils.getJson(downloader, CuriosityStreamUtils.API_V1
                    + "/media/" + contentId + "?encodingsNew=true&encodingsFormat=mpd");
        }
        media = CuriosityStreamUtils.objectOrNull(details, "data");
        if (media == null) {
            throw new ContentNotAvailableException("Content not found");
        }

        final String collectionId = CuriosityStreamUtils.stringOrEmpty(media, "collection_id");
        if (!collectionId.isEmpty()) {
            try {
                final JsonObject collectionResponse = CuriosityStreamUtils.getJson(downloader,
                        CuriosityStreamUtils.API_V2 + "/series/" + collectionId);
                collection = CuriosityStreamUtils.objectOrNull(collectionResponse, "data");
            } catch (final IOException | ExtractionException e) {

            }
        }
    }

    @Nullable
    static String extractContentId(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        final Matcher matcher = CONTENT_URL.matcher(url);
        return matcher.find() ? matcher.group(1) : null;
    }

    @Nonnull
    @Override
    public String getName() {
        final String name = CuriosityStreamInfoItems.title(media);
        return name.isEmpty() ? getIdSafe() : name;
    }

    private String getIdSafe() {
        try {
            return getId();
        } catch (final Exception e) {
            return "";
        }
    }

    @Nonnull
    @Override
    public String getThumbnailUrl() {
        return CuriosityStreamInfoItems.thumbnail(media);
    }

    @Nonnull
    @Override
    public Description getDescription() {
        String description = CuriosityStreamInfoItems.description(media);
        if (media != null) {
            final String collectionId = CuriosityStreamUtils.stringOrEmpty(media, "collection_id");
            if (!collectionId.isEmpty()) {
                final String collectionTitle = collection == null ? "series"
                        : CuriosityStreamUtils.stringOrEmpty(collection, "title");
                description += "<p><a href=\"" + CuriosityStreamUtils.seriesUrl(collectionId)
                        + "\">View complete \"" + collectionTitle + "\" series</a></p>";
            }
        }
        return description.isEmpty() ? Description.EMPTY_DESCRIPTION
                : new Description(description, Description.HTML);
    }

    @Override
    public long getLength() {
        return CuriosityStreamUtils.longOrDefault(media, "duration", 0);
    }

    @Override
    public long getViewCount() {
        return CuriosityStreamUtils.longOrDefault(media, "num_views",
                CuriosityStreamUtils.longOrDefault(media, "view_count", -1));
    }

    @Override
    public long getLikeCount() {
        return -1;
    }

    @Nonnull
    @Override
    public String getUploaderUrl() {
        if (collection != null) {
            final String id = CuriosityStreamUtils.stringOrEmpty(collection, "id");
            if (!id.isEmpty()) {
                return CuriosityStreamUtils.seriesUrl(id);
            }
        }
        final String collectionId = CuriosityStreamUtils.stringOrEmpty(media, "collection_id");
        if (!collectionId.isEmpty()) {
            return CuriosityStreamUtils.seriesUrl(collectionId);
        }
        return CuriosityStreamUtils.BASE_URL;
    }

    @Nonnull
    @Override
    public String getUploaderName() {
        if (collection != null) {
            final String title = CuriosityStreamUtils.stringOrEmpty(collection, "title");
            if (!title.isEmpty()) {
                return title;
            }
        }
        final String primaryCategory = CuriosityStreamUtils.stringOrEmpty(media, "primary_category");
        return primaryCategory.isEmpty() ? "CuriosityStream" : primaryCategory;
    }

    @Override
    public List<AudioStream> getAudioStreams() {
        return List.of();
    }

    @Override
    public List<VideoStream> getVideoStreams() {
        final List<VideoStream> streams = new ArrayList<>();
        if (media == null) {
            return streams;
        }
        final JsonArray encodings = CuriosityStreamUtils.arrayOrEmpty(media, "encodings");
        for (final Object value : encodings) {
            if (!(value instanceof JsonObject)) {
                continue;
            }
            final String url = CuriosityStreamUtils.stringOrEmpty((JsonObject) value,
                    "master_playlist_url");
            if (!CuriosityStreamUtils.isHttpUrl(url)) {
                continue;
            }
            final String lower = url.toLowerCase(java.util.Locale.ROOT);
            if (lower.contains(".m3u8") || lower.contains("m3u8")) {
                streams.add(stream(url, DeliveryMethod.HLS));
            } else if (lower.contains(".mpd") || lower.contains("mpd")) {
                streams.add(stream(url, DeliveryMethod.DASH));
            }
        }
        return streams;
    }

    private VideoStream stream(final String url, final DeliveryMethod deliveryMethod) {
        return new VideoStream.Builder()
                .setId(Stream.ID_UNKNOWN)
                .setContent(url, true)
                .setMediaFormat(MediaFormat.MPEG_4)
                .setDeliveryMethod(deliveryMethod)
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
