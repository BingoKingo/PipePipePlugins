package org.pipepipe.plugins.tedtalks;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.MediaFormat;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.downloader.Downloader;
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
import org.schabi.newpipe.extractor.stream.SubtitlesStream;
import org.schabi.newpipe.extractor.stream.VideoStream;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TedTalksStreamExtractor extends StreamExtractor {
    private static final Pattern TALK_SLUG = Pattern.compile(
            "ted\\.com/talks/([^?#]+)", Pattern.CASE_INSENSITIVE);

    private static final String VIDEO_DETAILS_QUERY = "query shareLinks($slug: String!, "
            + "$language: String) { videos(slug: [$slug] language: $language first: 1 "
            + "isPublished: [true, false] channel: ALL) { nodes { id viewedCount playerData "
            + "publishedAt hlsUrl canonicalUrl title description topics { nodes { id name slug } } "
            + "relatedVideos { title slug id } duration speakers { nodes { id firstname lastname "
            + "slug photoUrl } } nativeDownloads { low medium high } } } }";

    @Nullable
    private JsonObject video;
    @Nullable
    private Downloader downloader;

    public TedTalksStreamExtractor(final StreamingService service, final LinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        this.downloader = downloader;
        final String slug = extractTedSlug(getOriginalUrl());
        if (slug == null || slug.isEmpty()) {
            throw new ContentNotAvailableException("This does not look like a TED talk link.");
        }

        final JsonObject variables = new JsonObject();
        variables.put("slug", slug);
        variables.put("language", ((TedTalksService) getService()).prefString("language", "en"));
        final JsonObject responseBody = TedTalksUtils.graphql(downloader, "VIDEO_DETAILS",
                variables, "shareLinks", VIDEO_DETAILS_QUERY);
        if (responseBody == null) {
            throw new ExtractionException("Could not reach TED to load this talk.");
        }

        final JsonArray graphqlErrors = TedTalksUtils.arrayOrEmpty(responseBody, "errors");
        if (!graphqlErrors.isEmpty()) {
            final Object first = graphqlErrors.get(0);
            final String message = first instanceof JsonObject
                    ? TedTalksUtils.stringOrEmpty((JsonObject) first, "message") : "";
            if (isNotFoundGraphQLError(graphqlErrors)) {
                throw new ContentNotAvailableException(
                        "This talk could not be found. It may have been removed.");
            }
            throw new ExtractionException("TED could not load this talk: "
                    + (message.isEmpty() ? "unknown error" : message));
        }

        final JsonObject data = TedTalksUtils.objectOrNull(responseBody, "data");
        final JsonObject videos = TedTalksUtils.objectOrNull(data, "videos");
        final JsonArray nodes = videos == null ? null : videos.getArray("nodes");
        if (nodes == null) {
            throw new ExtractionException("Unexpected response from TED while loading this talk.");
        }
        if (nodes.isEmpty()) {
            throw new ContentNotAvailableException(
                    "This talk could not be found. It may have been removed.");
        }
        if (!(nodes.get(0) instanceof JsonObject)) {
            throw new ExtractionException("Unexpected response from TED while loading this talk.");
        }
        video = (JsonObject) nodes.get(0);

        final String hlsUrl = TedTalksUtils.stringOrEmpty(video, "hlsUrl");
        final JsonObject nativeDownloads = TedTalksUtils.objectOrNull(video, "nativeDownloads");
        final boolean hasNative = nativeDownloads != null
                && (!TedTalksUtils.stringOrEmpty(nativeDownloads, "low").isEmpty()
                || !TedTalksUtils.stringOrEmpty(nativeDownloads, "medium").isEmpty()
                || !TedTalksUtils.stringOrEmpty(nativeDownloads, "high").isEmpty());
        if (hlsUrl.isEmpty() && !hasNative && !hasPlayerDataSources(video)) {
            throw new ContentNotAvailableException("This content is unavailable.");
        }
    }

    private static boolean hasPlayerDataSources(@Nullable final JsonObject video) {
        if (video == null) {
            return false;
        }
        final JsonObject playerData = TedTalksUtils.safeJsonParse(
                TedTalksUtils.stringOrEmpty(video, "playerData"));
        return TedTalksUtils.objectOrNull(playerData, "resources") != null;
    }

    private static boolean isNotFoundGraphQLError(final JsonArray errors) {
        for (final Object value : errors) {
            if (!(value instanceof JsonObject)) {
                continue;
            }
            final JsonObject error = (JsonObject) value;
            final String message = TedTalksUtils.stringOrEmpty(error, "message");
            if (message.startsWith("404")) {
                return true;
            }
            final JsonObject extensions = TedTalksUtils.objectOrNull(error, "extensions");
            final JsonObject response = TedTalksUtils.objectOrNull(extensions, "response");
            if (TedTalksUtils.longOrDefault(response, "status", -1) == 404) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    static String extractTedSlug(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        final Matcher matcher = TALK_SLUG.matcher(url);
        return matcher.find() ? matcher.group(1) : null;
    }

    @Nonnull
    @Override
    public String getName() {
        final String title = TedTalksUtils.stringOrEmpty(video, "title");
        return title.isEmpty() ? "Unknown TED Talk" : title;
    }

    @Nonnull
    @Override
    public String getThumbnailUrl() {
        return TedTalksInfoItems.extractThumbnailUrl(video, null);
    }

    @Nonnull
    @Override
    public Description getDescription() {
        String description = TedTalksUtils.stringOrEmpty(video, "description");
        final JsonObject topics = TedTalksUtils.objectOrNull(video, "topics");
        if (topics != null) {
            final JsonArray nodes = TedTalksUtils.arrayOrEmpty(topics, "nodes");
            if (!nodes.isEmpty()) {
                final StringBuilder topicNames = new StringBuilder();
                for (final Object value : nodes) {
                    if (value instanceof JsonObject) {
                        final String name = TedTalksUtils.stringOrEmpty((JsonObject) value, "name");
                        if (!name.isEmpty()) {
                            if (topicNames.length() > 0) {
                                topicNames.append(", ");
                            }
                            topicNames.append(name);
                        }
                    }
                }
                if (topicNames.length() > 0) {
                    description += (description.isEmpty() ? "" : "\n\n") + "Topics: " + topicNames;
                }
            }
        }
        return description.isEmpty() ? Description.EMPTY_DESCRIPTION
                : new Description(description, Description.HTML);
    }

    @Override
    public long getLength() {
        return TedTalksUtils.longOrDefault(video, "duration", 0);
    }

    @Override
    public long getViewCount() {
        return TedTalksUtils.longOrDefault(video, "viewedCount", -1);
    }

    @Nullable
    @Override
    public String getTextualUploadDate() {
        final String value = TedTalksUtils.stringOrEmpty(video, "publishedAt");
        return value.isEmpty() ? null : value;
    }

    @Nullable
    @Override
    public DateWrapper getUploadDate() throws ParsingException {
        final OffsetDateTime parsed = TedTalksUtils.parseDate(getTextualUploadDate());
        return parsed == null ? null : new DateWrapper(parsed);
    }

    @Nonnull
    @Override
    public String getUploaderUrl() {
        final JsonObject speaker = TedTalksInfoItems.firstSpeaker(video, null);
        return speaker == null ? "" : TedTalksUtils.speakerUrl(speaker);
    }

    @Nonnull
    @Override
    public String getUploaderName() {
        final JsonObject speaker = TedTalksInfoItems.firstSpeaker(video, null);
        if (speaker == null) {
            return "";
        }
        final String name = TedTalksUtils.formatName(
                TedTalksUtils.stringOrEmpty(speaker, "firstname"),
                TedTalksUtils.stringOrEmpty(speaker, "lastname"));
        return name.isEmpty() ? TedTalksUtils.stringOrEmpty(speaker, "slug") : name;
    }

    @Nonnull
    @Override
    public String getUploaderAvatarUrl() {
        final JsonObject speaker = TedTalksInfoItems.firstSpeaker(video, null);
        if (speaker == null) {
            return "";
        }
        final String photo = TedTalksUtils.stringOrEmpty(speaker, "photoUrl");
        return photo.isEmpty() ? TedTalksUtils.FALLBACK_AVATAR : photo;
    }

    @Override
    public List<AudioStream> getAudioStreams() {
        return List.of();
    }

    @Override
    public List<VideoStream> getVideoStreams() {
        final List<VideoStream> streams = new ArrayList<>();
        if (video == null) {
            return streams;
        }

        final String hlsUrl = TedTalksUtils.stringOrEmpty(video, "hlsUrl");
        if (TedTalksUtils.isHttpUrl(hlsUrl)) {
            streams.add(new VideoStream.Builder()
                    .setId(Stream.ID_UNKNOWN)
                    .setContent(hlsUrl, true)
                    .setMediaFormat(MediaFormat.MPEG_4)
                    .setDeliveryMethod(DeliveryMethod.HLS)
                    .setIsVideoOnly(false)
                    .setResolution(VideoStream.RESOLUTION_UNKNOWN)
                    .build());
        }

        final JsonObject nativeDownloads = TedTalksUtils.objectOrNull(video, "nativeDownloads");
        if (nativeDownloads != null) {
            addProgressive(streams, TedTalksUtils.stringOrEmpty(nativeDownloads, "low"), "320x180");
            addProgressive(streams, TedTalksUtils.stringOrEmpty(nativeDownloads, "medium"), "854x480");
            addProgressive(streams, TedTalksUtils.stringOrEmpty(nativeDownloads, "high"), "1920x1080");
        }
        return streams;
    }

    private static void addProgressive(final List<VideoStream> streams, final String url,
                                       final String resolution) {
        if (!TedTalksUtils.isHttpUrl(url)) {
            return;
        }
        streams.add(new VideoStream.Builder()
                .setId(Stream.ID_UNKNOWN)
                .setContent(url, true)
                .setMediaFormat(MediaFormat.MPEG_4)
                .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
                .setIsVideoOnly(false)
                .setResolution(resolution)
                .setWidth(resolution.contains("x")
                        ? Integer.parseInt(resolution.split("x")[0]) : 0)
                .setHeight(resolution.contains("x")
                        ? Integer.parseInt(resolution.split("x")[1]) : 0)
                .build());
    }

    @Override
    public List<VideoStream> getVideoOnlyStreams() {
        return List.of();
    }

    @Nonnull
    @Override
    public List<SubtitlesStream> getSubtitlesDefault() {
        final List<SubtitlesStream> subtitles = new ArrayList<>();
        if (video == null) {
            return subtitles;
        }
        final JsonObject playerData = TedTalksUtils.safeJsonParse(
                TedTalksUtils.stringOrEmpty(video, "playerData"));
        final JsonObject resources = TedTalksUtils.objectOrNull(playerData, "resources");
        final JsonObject hls = TedTalksUtils.objectOrNull(resources, "hls");
        final String metadataUrl = TedTalksUtils.stringOrEmpty(hls, "metadata");
        if (metadataUrl.isEmpty() || !TedTalksUtils.isHttpUrl(metadataUrl)) {
            return subtitles;
        }
        try {
            if (downloader == null) {
                return subtitles;
            }
            final JsonObject metadata = TedTalksUtils.getJson(downloader, metadataUrl);
            for (final Object value : TedTalksUtils.arrayOrEmpty(metadata, "subtitles")) {
                if (!(value instanceof JsonObject)) {
                    continue;
                }
                final JsonObject sub = (JsonObject) value;
                final String vttUrl = TedTalksUtils.stringOrEmpty(sub, "webvtt");
                if (!TedTalksUtils.isHttpUrl(vttUrl)) {
                    continue;
                }
                String language = TedTalksUtils.stringOrEmpty(sub, "name");
                if (language.isEmpty()) {
                    language = "en";
                }
                subtitles.add(new SubtitlesStream.Builder()
                        .setId(vttUrl)
                        .setContent(vttUrl, true)
                        .setMediaFormat(MediaFormat.VTT)
                        .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
                        .setLanguageCode(language)
                        .setAutoGenerated(false)
                        .build());
            }
        } catch (final IOException | ExtractionException e) {

        }
        return subtitles;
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
