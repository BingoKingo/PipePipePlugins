package io.github.bingokingo.rumble;

import com.grack.nanojson.JsonObject;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.parser.Parser;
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
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RumbleStreamExtractor extends StreamExtractor {
    private static final Pattern EMBED_PATTERN = Pattern.compile(
            "(?:<(?:script|iframe)[^>]+\\bsrc=|[\"']embedUrl[\"']\\s*:\\s*)[\"']"
                    + "https?://(?:www\\.)?rumble\\.com/embed/(?:[0-9a-z]+\\.)?([0-9a-z]+)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern EMBED_URL_PATTERN = Pattern.compile(
            "https?://(?:www\\.)?rumble\\.com/embed/(?:[0-9a-z]+\\.)?([0-9a-z]+)",
            Pattern.CASE_INSENSITIVE);

    private Document doc = new Document("");
    private JsonObject embedJson = new JsonObject();
    private List<VideoStream> videoStreams = List.of();

    public RumbleStreamExtractor(final StreamingService service, final LinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final Response pageResponse = downloader.get(
                getUrl(), Map.of(), getExtractorLocalization());
        checkSuccessfulResponse(pageResponse, getUrl());
        final String pageBody = pageResponse.responseBody();
        if (isAntiBotChallenge(pageBody)) {
            throw new AntiBotException(getServiceId(), "Rumble returned an anti-bot challenge");
        }
        doc = Jsoup.parse(pageBody, getUrl());

        final String embedId = findEmbedVideoId(pageBody);
        if (embedId.isEmpty()) {
            throw new ContentNotAvailableException("Could not find Rumble embed id for " + getUrl());
        }
        final String queryUrl = RumbleUtils.BASE_URL + "/embedJS/u4/?request=video&ver=2&v=v"
                + stripLeadingV(embedId);
        final Response embedResponse = downloader.get(queryUrl, Map.of(), getExtractorLocalization());
        checkSuccessfulResponse(embedResponse, queryUrl);
        final String embedBody = embedResponse.responseBody();
        if (isAntiBotChallenge(embedBody)) {
            throw new AntiBotException(getServiceId(), "Rumble returned an anti-bot challenge");
        }
        embedJson = JsonUtils.toJsonObject(embedBody);
        videoStreams = extractProgressiveStreams(embedJson);
    }

    @Nonnull
    @Override
    public String getName() throws ParsingException {
        assertPageFetched();
        return Parser.unescapeEntities(RumbleUtils.stringOrEmpty(embedJson, "title"), true);
    }

    @Nonnull
    @Override
    public List<Image> getThumbnails() throws ParsingException {
        assertPageFetched();
        final String thumbnail = getThumbnailUrl();
        if (thumbnail.isEmpty()) {
            return List.of();
        }
        return List.of(new Image(thumbnail, Image.HEIGHT_UNKNOWN, Image.WIDTH_UNKNOWN,
                Image.ResolutionLevel.UNKNOWN));
    }

    @Nonnull
    @Override
    public String getThumbnailUrl() throws ParsingException {
        assertPageFetched();
        final String value = RumbleUtils.stringOrEmpty(embedJson, "i").trim();
        final String resolved = RumbleUtils.resolveUrl(value, getUrl());
        return resolved == null ? "" : resolved;
    }

    @Nonnull
    @Override
    public Description getDescription() throws ParsingException {
        assertPageFetched();
        final Element element = doc.selectFirst("p.media-description");
        if (element == null || element.text().isBlank()) {
            return Description.EMPTY_DESCRIPTION;
        }
        return new Description(Parser.unescapeEntities(element.text(), false), Description.PLAIN_TEXT);
    }

    @Override
    public long getLength() throws ParsingException {
        assertPageFetched();
        return RumbleUtils.longOrDefault(embedJson, "duration", -1L);
    }

    @Override
    public long getViewCount() throws ParsingException {
        assertPageFetched();
        final Element views = doc.selectFirst(".media-description-info-views");
        return views == null ? -1L : RumbleUtils.parseCount(views.text());
    }

    @Override
    public long getLikeCount() throws ParsingException {
        assertPageFetched();
        return countFromSelector("span[data-js=\"rumbles_up_votes\"]");
    }

    @Override
    public long getDislikeCount() throws ParsingException {
        assertPageFetched();
        return countFromSelector("span[data-js=\"rumbles_down_votes\"]");
    }

    @Nullable
    @Override
    public String getTextualUploadDate() throws ParsingException {
        assertPageFetched();
        final String value = RumbleUtils.stringOrEmpty(embedJson, "pubDate").trim();
        return value.isEmpty() ? null : value;
    }

    @Nullable
    @Override
    public DateWrapper getUploadDate() throws ParsingException {
        return RumbleUtils.parseDate(getTextualUploadDate());
    }

    @Nonnull
    @Override
    public String getUploaderName() throws ParsingException {
        assertPageFetched();
        final JsonObject author = RumbleUtils.objectOrNull(embedJson, "author");
        return RumbleUtils.stringOrEmpty(author, "name").trim();
    }

    @Nonnull
    @Override
    public String getUploaderUrl() throws ParsingException {
        assertPageFetched();
        final JsonObject author = RumbleUtils.objectOrNull(embedJson, "author");
        final String value = RumbleUtils.stringOrEmpty(author, "url").trim();
        final String resolved = RumbleUtils.resolveUrl(value, RumbleUtils.BASE_URL);
        return resolved == null ? "" : resolved;
    }

    @Nonnull
    @Override
    public String getUploaderAvatarUrl() throws ParsingException {
        assertPageFetched();
        final Element image = doc.selectFirst(".media-by--a img");
        if (image == null) {
            return "";
        }
        final String src = image.absUrl("src");
        return src.isEmpty() ? image.absUrl("data-src") : src;
    }

    @Override
    public List<AudioStream> getAudioStreams() {
        return List.of();
    }

    @Override
    public List<VideoStream> getVideoStreams() {
        return videoStreams;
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

    static List<VideoStream> extractProgressiveStreams(final JsonObject embedJson) {
        final List<VideoStream> result = new ArrayList<>();
        final JsonObject ua = RumbleUtils.objectOrNull(embedJson, "ua");
        if (ua == null) {
            return result;
        }
        final Set<String> urls = new LinkedHashSet<>();
        extractRenditions(ua, "mp4", MediaFormat.MPEG_4, result, urls);
        extractRenditions(ua, "webm", MediaFormat.WEBM, result, urls);
        return result;
    }

    private static void extractRenditions(final JsonObject ua,
                                         final String formatKey,
                                         final MediaFormat mediaFormat,
                                         final List<VideoStream> output,
                                         final Set<String> urls) {
        final JsonObject renditions = RumbleUtils.objectOrNull(ua, formatKey);
        if (renditions == null) {
            return;
        }
        for (final Map.Entry<String, Object> renditionEntry : renditions.entrySet()) {
            if (!(renditionEntry.getValue() instanceof JsonObject)) {
                continue;
            }
            final JsonObject rendition = (JsonObject) renditionEntry.getValue();
            final String url = RumbleUtils.stringOrEmpty(rendition, "url").trim();
            if (!RumbleUtils.isHttpUrl(url) || !urls.add(url)) {
                continue;
            }

            final JsonObject meta = RumbleUtils.objectOrNull(rendition, "meta");
            final String renditionName = renditionEntry.getKey();
            int width = RumbleUtils.intOrDefault(meta, "w", 0);
            int height = RumbleUtils.intOrDefault(meta, "h", 0);
            if (width <= 0) {
                width = RumbleUtils.intOrDefault(meta, "width", 0);
            }
            if (height <= 0) {
                height = RumbleUtils.intOrDefault(meta, "height", 0);
            }
            if (height <= 0 && renditionName.matches("\\d+")) {
                try {
                    height = Integer.parseInt(renditionName);
                } catch (final NumberFormatException e) {
                    height = 0;
                }
            }
            String resolution = VideoStream.RESOLUTION_UNKNOWN;
            if (height > 0) {
                resolution = height + "p";
            } else if (renditionName.matches("\\d+")) {
                resolution = renditionName + "p";
            }

            final VideoStream.Builder builder = new VideoStream.Builder()
                    .setId(Stream.ID_UNKNOWN)
                    .setContent(url, true)
                    .setMediaFormat(mediaFormat)
                    .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
                    .setIsVideoOnly(false)
                    .setResolution(resolution);
            if (width > 0) {
                builder.setWidth(width);
            }
            if (height > 0) {
                builder.setHeight(height);
            }
            output.add(builder.build());
        }
    }

    private long countFromSelector(final String selector) throws ParsingException {
        final Element element = doc.selectFirst(selector);
        return element == null ? -1L : RumbleUtils.parseCount(element.text());
    }

    @Nonnull
    static String findEmbedVideoId(@Nullable final String pageBody) {
        if (pageBody == null || pageBody.isBlank()) {
            return "";
        }
        Matcher matcher = EMBED_PATTERN.matcher(pageBody);
        if (matcher.find()) {
            return stripLeadingV(matcher.group(1));
        }
        matcher = EMBED_URL_PATTERN.matcher(pageBody);
        if (matcher.find()) {
            return stripLeadingV(matcher.group(1));
        }
        return "";
    }

    @Nonnull
    private static String stripLeadingV(final String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        return value.startsWith("v") || value.startsWith("V") ? value.substring(1) : value;
    }

    private static boolean isAntiBotChallenge(@Nullable final String body) {
        return body != null && (body.contains("Just a moment...")
                || body.contains("challenge-error-text") || body.contains("cf-challenge"));
    }

    private static void checkSuccessfulResponse(@Nullable final Response response,
                                                final String url) throws ExtractionException {
        if (response == null) {
            throw new ContentNotAvailableException("Rumble at " + url + ": empty HTTP response");
        }
        if (response.responseCode() < 200 || response.responseCode() >= 300) {
            throw new ContentNotAvailableException("Rumble at " + url + ": HTTP "
                    + response.responseCode());
        }
    }
}
