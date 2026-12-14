package org.pipepipe.plugins.fosdem;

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
import org.schabi.newpipe.extractor.stream.SubtitlesStream;
import org.schabi.newpipe.extractor.stream.VideoStream;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class FosdemStreamExtractor extends StreamExtractor {
    private static final Pattern CONTENT_DETAILS_URL_REGEX = Pattern.compile(
            "^https?://(?:archive\\.)?fosdem\\.org/(\\d{4})/schedule/event/([^/?#]+)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern VIDEO_FILE_URL_REGEX = Pattern.compile(
            "^https?://video\\.fosdem\\.org/(\\d{4})/([^/?#]+)/([^/?#]+?)(?:\\.av1)?"
                    + "\\.(?:mp4|webm|vtt)(?:[?#].*)?$", Pattern.CASE_INSENSITIVE);

    @Nullable
    private JsonObject event;

    public FosdemStreamExtractor(final StreamingService service, final LinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String originalUrl = getOriginalUrl() == null ? "" : getOriginalUrl();
        final ParsedContent parsed = parseContentUrl(originalUrl);
        if (parsed == null) {
            throw new ContentNotAvailableException("Invalid content URL: " + originalUrl);
        }
        final String speakerSlug = queryParam(originalUrl, "speakerSlug");
        final java.util.Map<String, String> params = new java.util.HashMap<>();
        if (speakerSlug != null && !speakerSlug.isEmpty()) {
            params.put("speaker", speakerSlug);
        }
        final String url = FosdemUtils.apiUrl("/events/" + parsed.year + "/"
                + FosdemUtils.urlEncode(parsed.slug), params);
        final JsonObject fetched = FosdemUtils.getJsonOrNull(downloader, url);
        if (fetched == null) {
            throw new ContentNotAvailableException("Event not found: " + parsed.slug);
        }
        event = fetched;
    }

    @Nullable
    static ParsedContent parseContentUrl(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        Matcher matcher = CONTENT_DETAILS_URL_REGEX.matcher(url);
        if (matcher.find()) {
            return new ParsedContent(matcher.group(1),
                    FosdemUtils.urlDecode(matcher.group(2)));
        }
        matcher = VIDEO_FILE_URL_REGEX.matcher(url);
        if (matcher.find()) {
            return new ParsedContent(matcher.group(1),
                    FosdemUtils.urlDecode(matcher.group(3)));
        }
        return null;
    }

    @Nullable
    private static String queryParam(@Nullable final String url, final String name) {
        if (url == null) {
            return null;
        }
        final int question = url.indexOf('?');
        if (question < 0) {
            return null;
        }
        final String query = url.substring(question + 1);
        final int hash = query.indexOf('#');
        final String queryNoHash = hash >= 0 ? query.substring(0, hash) : query;
        for (final String pair : queryNoHash.split("&")) {
            final int equals = pair.indexOf('=');
            if (equals < 0) {
                continue;
            }
            if (name.equals(FosdemUtils.urlDecode(pair.substring(0, equals)))) {
                return FosdemUtils.urlDecode(pair.substring(equals + 1));
            }
        }
        return null;
    }

    @Nonnull
    @Override
    public String getName() {
        final String title = FosdemUtils.stringOrEmpty(event, "title");
        return (title.isEmpty() ? getIdSafe() : title) + FosdemInfoItems.speakerSuffix(event);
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
        return FosdemUtils.stringOrEmpty(event, "thumbnailUrl");
    }

    @Nonnull
    @Override
    public Description getDescription() {
        final String description = buildDescription(event);
        return description.isEmpty() ? Description.EMPTY_DESCRIPTION
                : new Description(description, Description.HTML);
    }

    @Override
    public long getLength() {
        return FosdemUtils.longOrDefault(event, "duration", -1);
    }

    @Override
    public long getViewCount() {
        return -1;
    }

    @Nullable
    @Override
    public String getTextualUploadDate() {
        final String value = FosdemUtils.stringOrEmpty(event, "date");
        return value.isEmpty() ? null : value;
    }

    @Nullable
    @Override
    public DateWrapper getUploadDate() {
        final OffsetDateTime parsed = FosdemUtils.parseDate(getTextualUploadDateSafe());
        return parsed == null ? null : new DateWrapper(parsed);
    }

    private String getTextualUploadDateSafe() {
        return FosdemUtils.stringOrEmpty(event, "date");
    }

    @Nonnull
    @Override
    public String getUploaderUrl() {

        final String speakerSlug = FosdemUtils.stringOrEmpty(event, "speakerSlug");
        if (!speakerSlug.isEmpty()) {
            return FosdemUtils.SCHEDULE_BASE_URL + "/schedule/speaker/"
                    + FosdemUtils.urlEncode(speakerSlug) + "/";
        }
        final long year = FosdemUtils.longOrDefault(event, "year", OffsetDateTime.now().getYear());
        return FosdemUtils.BASE_URL + "/" + year + "/?channel=1";
    }

    @Nonnull
    @Override
    public String getUploaderName() {
        final String speakerName = FosdemUtils.stringOrEmpty(event, "speakerName");
        if (!speakerName.isEmpty()) {
            return speakerName;
        }
        final long year = FosdemUtils.longOrDefault(event, "year", OffsetDateTime.now().getYear());
        return "FOSDEM " + year;
    }

    @Override
    public List<AudioStream> getAudioStreams() {
        return List.of();
    }

    @Override
    public List<VideoStream> getVideoStreams() {
        final List<VideoStream> streams = new ArrayList<>();
        if (event == null) {
            return streams;
        }
        final String mp4Url = FosdemUtils.stringOrEmpty(event, "mp4Url");
        if (FosdemUtils.isHttpUrl(mp4Url)) {
            streams.add(new VideoStream.Builder()
                    .setId(Stream.ID_UNKNOWN)
                    .setContent(mp4Url, true)
                    .setMediaFormat(MediaFormat.MPEG_4)
                    .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
                    .setIsVideoOnly(false)
                    .setResolution("1920x1080")
                    .setWidth(1920)
                    .setHeight(1080)
                    .setCodec("h264")
                    .build());
        }
        final String webmUrl = FosdemUtils.stringOrEmpty(event, "webmUrl");
        if (FosdemUtils.isHttpUrl(webmUrl)) {
            final boolean isAv1 = webmUrl.endsWith(".av1.webm");
            streams.add(new VideoStream.Builder()
                    .setId(Stream.ID_UNKNOWN)
                    .setContent(webmUrl, true)
                    .setMediaFormat(MediaFormat.WEBM)
                    .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
                    .setIsVideoOnly(false)
                    .setResolution("1920x1080")
                    .setWidth(1920)
                    .setHeight(1080)
                    .setCodec(isAv1 ? "av1" : "vp9")
                    .build());
        }
        return streams;
    }

    @Override
    public List<VideoStream> getVideoOnlyStreams() {
        return List.of();
    }

    @Nonnull
    @Override
    public List<SubtitlesStream> getSubtitlesDefault() {
        final List<SubtitlesStream> subtitles = new ArrayList<>();
        if (event == null) {
            return subtitles;
        }
        final List<JsonObject> sorted = new ArrayList<>();
        for (final Object value : FosdemUtils.arrayOrEmpty(event, "subtitles")) {
            if (value instanceof JsonObject) {
                sorted.add((JsonObject) value);
            }
        }
        sorted.sort(Comparator.comparingLong(
                (JsonObject s) -> FosdemUtils.longOrDefault(s, "priority", 0)).reversed());
        for (final JsonObject subtitle : sorted) {
            final String vttUrl = FosdemUtils.stringOrEmpty(subtitle, "url");
            if (!FosdemUtils.isHttpUrl(vttUrl)) {
                continue;
            }
            String language = FosdemUtils.stringOrEmpty(subtitle, "language");
            if (language.isEmpty()) {
                language = FosdemUtils.stringOrEmpty(subtitle, "label");
            }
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

    private static String buildDescription(@Nullable final JsonObject event) {
        if (event == null) {
            return "";
        }
        final StringBuilder parts = new StringBuilder();
        final String speakerSuffix = FosdemInfoItems.speakerSuffix(event);
        if (!speakerSuffix.isEmpty()) {
            parts.append("Speakers: ").append(speakerSuffix.substring(3));
        }
        appendField(parts, "Track", FosdemUtils.stringOrEmpty(event, "track"));
        appendField(parts, "Type", FosdemUtils.stringOrEmpty(event, "type"));
        appendField(parts, "Room", FosdemUtils.stringOrEmpty(event, "room"));
        final JsonArray links = FosdemUtils.arrayOrEmpty(event, "links");
        if (!links.isEmpty()) {
            final StringBuilder resourceLinks = new StringBuilder();
            for (final Object value : links) {
                if (!(value instanceof JsonObject)) {
                    continue;
                }
                final JsonObject link = (JsonObject) value;
                if ("feedback".equals(FosdemUtils.stringOrEmpty(link, "type"))) {
                    continue;
                }
                final String href = FosdemUtils.stringOrEmpty(link, "href");
                final String text = FosdemUtils.stringOrEmpty(link, "text").isEmpty()
                        ? FosdemUtils.stringOrEmpty(link, "type") : FosdemUtils.stringOrEmpty(
                        link, "text");
                if (href.isEmpty() && text.isEmpty()) {
                    continue;
                }
                if (resourceLinks.length() > 0) {
                    resourceLinks.append(" | ");
                }
                resourceLinks.append(text.isEmpty() ? href : text);
            }
            if (resourceLinks.length() > 0) {
                appendBlock(parts, "Links", resourceLinks.toString());
            }
        }
        final String abstractText = FosdemUtils.stringOrEmpty(event, "abstract");
        if (!abstractText.isEmpty()) {
            appendBlock(parts, null, abstractText);
        }
        final String description = FosdemUtils.stringOrEmpty(event, "description");
        if (!description.isEmpty() && !description.equals(abstractText)) {
            appendBlock(parts, null, description);
        }
        appendBlock(parts, null, FosdemUtils.LICENSE_NOTICE);
        return parts.toString();
    }

    private static void appendField(final StringBuilder parts, final String label,
                                    final String value) {
        if (value == null || value.isEmpty()) {
            return;
        }
        if (parts.length() > 0) {
            parts.append('\n');
        }
        parts.append(label).append(": ").append(value);
    }

    private static void appendBlock(final StringBuilder parts, @Nullable final String label,
                                    final String value) {
        if (value == null || value.isEmpty()) {
            return;
        }
        if (parts.length() > 0) {
            parts.append("\n\n");
        }
        if (label != null && !label.isEmpty()) {
            parts.append(label).append(": ");
        }
        parts.append(value);
    }

    private static final class ParsedContent {
        final String year;
        final String slug;

        ParsedContent(final String year, final String slug) {
            this.year = year;
            this.slug = slug;
        }
    }
}
