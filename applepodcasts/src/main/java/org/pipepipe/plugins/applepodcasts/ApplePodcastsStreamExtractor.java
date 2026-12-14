package org.pipepipe.plugins.applepodcasts;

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
import java.util.Locale;

public class ApplePodcastsStreamExtractor extends StreamExtractor {
    @Nullable
    private JsonObject episode;

    public ApplePodcastsStreamExtractor(final StreamingService service, final LinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String id = getId();
        final String url = ApplePodcastsUtils.ITUNES_URL + "/lookup?id=" + id;
        final JsonObject response = ApplePodcastsUtils.getJson(downloader, url);
        final JsonArray results = response.getArray("results");
        if (results != null) {
            for (final Object result : results) {
                if (!(result instanceof JsonObject)) {
                    continue;
                }
                final JsonObject candidate = (JsonObject) result;
                final String kind = ApplePodcastsUtils.stringOrEmpty(candidate, "kind");
                final String resultKind = ApplePodcastsUtils.stringOrEmpty(candidate, "resultKind");
                if (kind.isEmpty() || kind.contains("episode") || resultKind.contains("episode")
                        || candidate.has("episodeUrl")) {
                    if (candidate.has("episodeUrl") || kind.contains("episode")
                            || resultKind.contains("episode")) {
                        episode = candidate;
                        break;
                    }
                }
            }
            if (episode == null && !results.isEmpty() && results.get(0) instanceof JsonObject) {
                episode = (JsonObject) results.get(0);
            }
        }
        if (episode == null) {
            throw new ExtractionException("Apple Podcasts episode not found: " + id);
        }
    }

    @Nonnull
    @Override
    public String getName() throws ParsingException {
        final String name = ApplePodcastsUtils.stringOrEmpty(episode, "trackName");
        final String fallback = ApplePodcastsUtils.stringOrEmpty(episode, "title");
        if (!name.isEmpty()) {
            return name;
        }
        return fallback.isEmpty() ? getId() : fallback;
    }

    @Nonnull
    @Override
    public String getThumbnailUrl() {
        final String artwork = ApplePodcastsUtils.firstArtwork(episode);
        if (!artwork.isEmpty()) {
            return artwork;
        }
        return ApplePodcastsUtils.stringOrEmpty(episode, "artworkUrl600");
    }

    @Nonnull
    @Override
    public Description getDescription() {
        String description = ApplePodcastsUtils.stringOrEmpty(episode, "description");
        if (description.isEmpty()) {
            description = ApplePodcastsUtils.stringOrEmpty(episode, "shortDescription");
        }
        if (description.isEmpty()) {
            description = ApplePodcastsUtils.stringOrEmpty(episode, "summary");
        }
        if (description.isEmpty()) {
            return Description.EMPTY_DESCRIPTION;
        }
        final boolean html = description.contains("<") && description.contains(">");
        return new Description(description, html ? Description.HTML : Description.PLAIN_TEXT);
    }

    @Override
    public long getLength() {
        final long millis = ApplePodcastsUtils.longOrDefault(episode, "trackTimeMillis",
                ApplePodcastsUtils.longOrDefault(episode, "durationInMilliseconds", -1));
        return millis < 0 ? -1 : millis / 1000;
    }

    @Override
    public long getViewCount() {
        return -1;
    }

    @Nonnull
    @Override
    public String getUploaderUrl() {
        final long collectionId = ApplePodcastsUtils.longOrDefault(episode, "collectionId", -1);
        if (collectionId <= 0) {
            return "";
        }
        return ApplePodcastsUtils.channelUrl(String.valueOf(collectionId));
    }

    @Nonnull
    @Override
    public String getUploaderName() {
        final String artist = ApplePodcastsUtils.stringOrEmpty(episode, "artistName");
        if (!artist.isEmpty()) {
            return artist;
        }
        return ApplePodcastsUtils.stringOrEmpty(episode, "collectionName");
    }

    @Nullable
    @Override
    public String getTextualUploadDate() {
        final String value = ApplePodcastsUtils.stringOrEmpty(episode, "releaseDate");
        return value.isEmpty() ? null : value;
    }

    @Nullable
    @Override
    public DateWrapper getUploadDate() {
        final OffsetDateTime parsed = ApplePodcastsUtils.parseDate(getTextualUploadDateSafe());
        return parsed == null ? null : new DateWrapper(parsed);
    }

    private String getTextualUploadDateSafe() {
        final String value = ApplePodcastsUtils.stringOrEmpty(episode, "releaseDate");
        return value;
    }

    @Override
    public List<AudioStream> getAudioStreams() {
        if (episode == null) {
            return List.of();
        }
        String mediaUrl = ApplePodcastsUtils.stringOrEmpty(episode, "episodeUrl");
        if (mediaUrl.isEmpty()) {
            mediaUrl = ApplePodcastsUtils.stringOrEmpty(episode, "assetUrl");
        }
        if (mediaUrl.isEmpty()) {
            mediaUrl = ApplePodcastsUtils.stringOrEmpty(episode, "previewUrl");
        }
        if (mediaUrl.isBlank() || !(mediaUrl.startsWith("http://") || mediaUrl.startsWith("https://"))) {
            return List.of();
        }

        final String lower = mediaUrl.toLowerCase(Locale.ROOT);
        MediaFormat format = MediaFormat.MP3;
        if (lower.contains(".m4a") || lower.contains(".aac") || lower.contains(".mp4")
                || lower.contains(".m4b") || lower.contains(".m4p")) {
            format = MediaFormat.M4A;
        } else if (lower.contains(".ogg") || lower.contains(".oga")) {
            format = MediaFormat.OGG;
        } else if (lower.contains(".opus")) {
            format = MediaFormat.OPUS;
        }

        final String extension = ApplePodcastsUtils.stringOrEmpty(episode, "episodeFileExtension")
                .toLowerCase(Locale.ROOT);
        if ("m4a".equals(extension) || "aac".equals(extension) || "mp4".equals(extension)) {
            format = MediaFormat.M4A;
        } else if ("mp3".equals(extension)) {
            format = MediaFormat.MP3;
        }

        return List.of(new AudioStream.Builder()
                .setId(Stream.ID_UNKNOWN)
                .setContent(mediaUrl, true)
                .setMediaFormat(format)
                .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
                .setAverageBitrate(AudioStream.UNKNOWN_BITRATE)
                .build());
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
        return StreamType.AUDIO_STREAM;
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
}
