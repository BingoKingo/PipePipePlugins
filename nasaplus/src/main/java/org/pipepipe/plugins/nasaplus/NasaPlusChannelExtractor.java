package org.pipepipe.plugins.nasaplus;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.channel.ChannelExtractor;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class NasaPlusChannelExtractor extends ChannelExtractor {
    private static final Pattern CHANNEL_URL_REGEX = Pattern.compile(
            "^https?://plus\\.nasa\\.gov/?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern SERIES_URL_REGEX = Pattern.compile(
            "plus\\.nasa\\.gov/series/([^/?#]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern TOPIC_URL_REGEX = Pattern.compile(
            "plus\\.nasa\\.gov/topics/([^/?#]+)", Pattern.CASE_INSENSITIVE);

    @Nonnull
    private final List<StreamInfoItem> items = new ArrayList<>();
    @Nonnull
    private String name = "";
    @Nonnull
    private String description = "";
    @Nonnull
    private String originalUrl = "";

    public NasaPlusChannelExtractor(final StreamingService service, final ListLinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        originalUrl = getLinkHandler().getOriginalUrl() == null ? ""
                : getLinkHandler().getOriginalUrl();


        if (CHANNEL_URL_REGEX.matcher(originalUrl).matches()) {
            name = "NASA+";
            description = NasaPlusUtils.CHANNEL_DESCRIPTION;
            fetchMainChannel(downloader);
            return;
        }
        Matcher matcher = SERIES_URL_REGEX.matcher(originalUrl);
        if (matcher.find()) {
            final String slug = matcher.group(1);
            final JsonObject series = findSeriesBySlug(downloader, slug);
            name = NasaPlusUtils.stringOrEmpty(series, "name").isEmpty()
                    ? slug : NasaPlusUtils.stringOrEmpty(series, "name");
            description = NasaPlusUtils.stringOrEmpty(series, "description");
            final String seriesId = NasaPlusUtils.stringOrEmpty(series, "id");
            if (!seriesId.isEmpty()) {
                fetchVideosPage(downloader, 1, "series", seriesId);
            }
            return;
        }
        matcher = TOPIC_URL_REGEX.matcher(originalUrl);
        if (matcher.find()) {
            final String slug = matcher.group(1);
            final JsonObject topic = findTopicBySlug(downloader, slug);
            name = NasaPlusUtils.stringOrEmpty(topic, "name").isEmpty()
                    ? slug : NasaPlusUtils.stringOrEmpty(topic, "name");
            description = NasaPlusUtils.stringOrEmpty(topic, "description");
            final String topicId = NasaPlusUtils.stringOrEmpty(topic, "id");
            if (!topicId.isEmpty()) {
                fetchVideosPage(downloader, 1, "topic", topicId);
            }
            return;
        }
        throw new ExtractionException("Invalid Channel URL");
    }

    private void fetchMainChannel(final Downloader downloader) throws IOException, ExtractionException {

        try {
            final JsonArray scheduled = NasaPlusUtils.getJsonArray(downloader,
                    NasaPlusUtils.API_BASE_URL + "/scheduled_video?per_page=20&orderby=date&order=desc"
                            + "&_embed=wp:featuredmedia");
            for (final Object value : scheduled) {
                if (value instanceof JsonObject) {
                    final StreamInfoItem stream = NasaPlusInfoItems.videoToStreamInfoItem(
                            (JsonObject) value, getServiceId(), true);
                    if (stream != null) {
                        items.add(stream);
                    }
                }
            }
        } catch (final IOException | ExtractionException e) {

        }
        fetchVideosPage(downloader, 1, null, null);
    }

    private void fetchVideosPage(final Downloader downloader, final int page,
                                 @Nullable final String filterName, @Nullable final String filterValue)
            throws IOException, ExtractionException {
        final StringBuilder url = new StringBuilder(NasaPlusUtils.API_BASE_URL + "/video?per_page="
                + NasaPlusUtils.ITEMS_PER_PAGE + "&page=" + page + "&orderby=date&order=desc"
                + "&_envelope=1");
        if (filterName != null && filterValue != null && !filterValue.isEmpty()) {
            url.append('&').append(filterName).append('=').append(NasaPlusUtils.urlEncode(filterValue));
        }
        final JsonObject envelope = NasaPlusUtils.getJson(downloader, url.toString());
        final Object body = envelope.get("body");
        if (!(body instanceof JsonArray)) {
            return;
        }
        for (final Object value : (JsonArray) body) {
            if (value instanceof JsonObject) {
                final StreamInfoItem stream = NasaPlusInfoItems.videoToStreamInfoItem((JsonObject) value,
                        getServiceId());
                if (stream != null) {
                    items.add(stream);
                }
            }
        }
    }

    @Nullable
    static JsonObject findSeriesBySlug(final Downloader downloader, final String slug)
            throws IOException, ExtractionException {
        for (final JsonObject series : fetchAllSeries(downloader)) {
            if (slug.equals(NasaPlusUtils.stringOrEmpty(series, "slug"))) {
                return series;
            }
        }
        return null;
    }

    @Nullable
    static JsonObject findTopicBySlug(final Downloader downloader, final String slug)
            throws IOException, ExtractionException {
        for (final JsonObject topic : fetchAllTopics(downloader)) {
            if (slug.equals(NasaPlusUtils.stringOrEmpty(topic, "slug"))) {
                return topic;
            }
        }
        return null;
    }

    static List<JsonObject> fetchAllSeries(final Downloader downloader)
            throws IOException, ExtractionException {
        return fetchTaxonomy(downloader, "series");
    }

    static List<JsonObject> fetchAllTopics(final Downloader downloader)
            throws IOException, ExtractionException {
        return fetchTaxonomy(downloader, "topic");
    }

    private static List<JsonObject> fetchTaxonomy(final Downloader downloader, final String type)
            throws IOException, ExtractionException {
        final List<JsonObject> result = new ArrayList<>();
        final JsonArray array = NasaPlusUtils.getJsonArray(downloader, NasaPlusUtils.API_BASE_URL + "/"
                + type + "?per_page=" + NasaPlusUtils.MAX_PER_PAGE);
        for (final Object value : array) {
            if (value instanceof JsonObject) {
                result.add((JsonObject) value);
            }
        }
        return result;
    }

    @Nonnull
    @Override
    public String getName() throws ParsingException {
        return name.isEmpty() ? "NASA+" : name;
    }

    @Nonnull
    @Override
    public String getAvatarUrl() {
        return NasaPlusUtils.BASE_URL + "/favicon.ico";
    }

    @Nonnull
    @Override
    public String getBannerUrl() {
        return "";
    }

    @Override
    public long getSubscriberCount() {
        return -1;
    }

    @Nonnull
    @Override
    public String getDescription() {
        return description;
    }

    @Override
    public boolean isVerified() {
        return false;
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getInitialPage() {
        return new InfoItemsPage<>(items, null, List.of());
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getPage(@Nonnull final Page page) {
        return InfoItemsPage.emptyPage();
    }
}
