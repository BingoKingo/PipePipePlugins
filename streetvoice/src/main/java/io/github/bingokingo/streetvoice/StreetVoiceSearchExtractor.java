package io.github.bingokingo.streetvoice;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;

import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.channel.ChannelInfoItemExtractor;
import org.schabi.newpipe.extractor.channel.ChannelInfoItemsCollector;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandler;
import org.schabi.newpipe.extractor.search.SearchExtractor;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.utils.JsonUtils;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class StreetVoiceSearchExtractor extends SearchExtractor {
    public StreetVoiceSearchExtractor(final StreamingService service,
                                      final SearchQueryHandler queryHandler) {
        super(service, queryHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
    }

    @Nonnull
    @Override
    protected InfoItemsPage<InfoItem> getInitialPageInternal()
            throws IOException, ExtractionException {
        return getPageInternal(new Page(getUrl()));
    }

    @Nonnull
    @Override
    protected InfoItemsPage<InfoItem> getPageInternal(@Nonnull final Page page)
            throws IOException, ExtractionException {
        final String pageUrl = page.getUrl();
        if (pageUrl == null || pageUrl.isBlank()) {
            throw new ParsingException("Search page does not contain a URL");
        }
        if (pageUrl.contains("/music/browse/")) {
            return browsePage(pageUrl);
        }
        return apiPage(pageUrl);
    }

    private InfoItemsPage<InfoItem> browsePage(final String pageUrl)
            throws IOException, ExtractionException {
        final Response response = getDownloader().get(pageUrl, Map.of(), getExtractorLocalization());
        checkSuccessfulResponse(response);
        final Document document = Jsoup.parse(response.responseBody());
        final List<InfoItem> items = new ArrayList<>();
        items.addAll(StreetVoiceBrowseParser.parseSongs(document, getServiceId()));
        String nextUrl = null;
        if (!items.isEmpty()) {
            final int currentPage = pageNumber(pageUrl);
            nextUrl = stripQuery(pageUrl) + "?page=" + (currentPage + 1);
        }
        return new InfoItemsPage<>(items, nextUrl == null ? null : new Page(nextUrl), List.of());
    }

    private InfoItemsPage<InfoItem> apiPage(final String pageUrl)
            throws IOException, ExtractionException {
        final Response response = getDownloader().get(pageUrl, Map.of(), getExtractorLocalization());
        checkSuccessfulApiResponse(response);
        final JsonObject body = JsonUtils.toJsonObject(response.responseBody());
        final String bodyError = StreetVoiceUtils.bodyErrorMessage(body);
        if (bodyError != null) {
            throw new ContentNotAvailableException("StreetVoice search failed: " + bodyError);
        }

        final boolean musicians = StreetVoiceSearchQueryHandlerFactory.hasName(
                getLinkHandler().getContentFilters(),
                StreetVoiceSearchQueryHandlerFactory.TYPE_MUSICIANS);
        final JsonArray results = body.getArray("results");
        int fetched = 0;
        final List<InfoItem> items = new ArrayList<>();
        if (results != null) {
            fetched = results.size();
            if (musicians) {
                final ChannelInfoItemsCollector collector = new ChannelInfoItemsCollector(
                        getServiceId());
                for (final Object result : results) {
                    if (result instanceof JsonObject) {
                        final ChannelInfoItemExtractor user =
                                StreetVoiceUserInfoItemExtractor.fromJson((JsonObject) result);
                        if (user != null) {
                            collector.commit(user);
                        }
                    }
                }
                items.addAll(collector.getItems());
            } else {
                final List<JsonObject> songs = collectSongs(results);
                sortSongs(songs);
                final int categoryId = StreetVoiceSearchQueryHandlerFactory.categoryId(
                        getLinkHandler().getSortFilter());
                for (final JsonObject song : songs) {
                    if (categoryId != 0 && genreOf(song) != categoryId) {
                        continue;
                    }
                    final StreamInfoItem item = StreetVoiceSongInfoItems.fromJson(song,
                            getServiceId());
                    if (item != null) {
                        items.add(item);
                    }
                }
            }
        }

        final String nextPage = safeNextPageUrl(body.getString("next", ""));
        final int filteredCount = Math.max(0, fetched - items.size());
        return new InfoItemsPage<>(items, nextPage == null ? null : new Page(nextPage),
                List.of(), filteredCount);
    }

    private static List<JsonObject> collectSongs(final JsonArray results) {
        final List<JsonObject> songs = new ArrayList<>();
        for (final Object result : results) {
            if (result instanceof JsonObject) {
                final JsonObject song = (JsonObject) result;
                if ("song".equals(StreetVoiceUtils.stringOrEmpty(song, "type"))
                        || !song.has("type")) {
                    songs.add(song);
                }
            }
        }
        return songs;
    }

    private void sortSongs(final List<JsonObject> songs) {
        final String sort = StreetVoiceSearchQueryHandlerFactory.sortToken(
                getLinkHandler().getSortFilter());
        if ("most_liked".equals(sort) || "most_play".equals(sort)) {
            songs.sort(Comparator.comparingLong(
                    (final JsonObject song) -> StreetVoiceUtils.longOrDefault(song, "likes_count",
                            -1L)).reversed());
        } else {
            songs.sort(Comparator.comparing(
                    (final JsonObject song) -> uploadDateText(song)).reversed());
        }
    }

    private static int genreOf(final JsonObject song) {
        return (int) StreetVoiceUtils.longOrDefault(song, "genre", -1L);
    }

    private static String uploadDateText(final JsonObject song) {
        final String createdAt = StreetVoiceUtils.stringOrEmpty(song, "created_at").trim();
        if (!createdAt.isEmpty()) {
            return createdAt;
        }
        return StreetVoiceUtils.stringOrEmpty(song, "publish_at").trim();
    }

    private static void checkSuccessfulResponse(@Nullable final Response response)
            throws ExtractionException {
        if (response == null || response.responseCode() < 200 || response.responseCode() >= 300) {
            final int responseCode = response == null ? -1 : response.responseCode();
            throw new ContentNotAvailableException("StreetVoice search failed: HTTP "
                    + responseCode);
        }
    }

    private static void checkSuccessfulApiResponse(@Nullable final Response response)
            throws ExtractionException {
        if (response == null || response.responseCode() < 200 || response.responseCode() >= 300) {
            final int responseCode = response == null ? -1 : response.responseCode();
            final String body = response == null ? "" : response.responseBody();
            throw new ContentNotAvailableException("StreetVoice search failed: HTTP "
                    + responseCode + responseErrorSuffix(body));
        }
    }

    @Nullable
    private static String responseErrorSuffix(@Nullable final String body) {
        if (body == null || body.isBlank()) {
            return "";
        }
        try {
            final String message = StreetVoiceUtils.bodyErrorMessage(JsonUtils.toJsonObject(body));
            return message == null ? "" : ": " + message;
        } catch (final ParsingException e) {
            return "";
        }
    }

    private static int pageNumber(final String url) {
        final int idx = url.indexOf("page=");
        if (idx < 0) {
            return 1;
        }
        final String tail = url.substring(idx + "page=".length());
        final StringBuilder digits = new StringBuilder();
        for (int i = 0; i < tail.length(); i++) {
            final char c = tail.charAt(i);
            if (Character.isDigit(c)) {
                digits.append(c);
            } else {
                break;
            }
        }
        try {
            return Math.max(1, Integer.parseInt(digits.toString()));
        } catch (final NumberFormatException e) {
            return 1;
        }
    }

    private static String stripQuery(final String url) {
        final int idx = url.indexOf('?');
        return idx < 0 ? url : url.substring(0, idx);
    }

    @Nullable
    private static String safeNextPageUrl(@Nullable final String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            final URI uri = URI.create(value.trim());
            final String scheme = uri.getScheme();
            final String host = uri.getHost();
            final String path = uri.getPath();
            if (scheme == null || host == null || path == null
                    || !"https".equals(scheme.toLowerCase(Locale.ROOT))) {
                return null;
            }
            final String lowerHost = host.toLowerCase(Locale.ROOT);
            if (!"streetvoice.com".equals(lowerHost)
                    && !lowerHost.endsWith(".streetvoice.com")) {
                return null;
            }
            if (!path.startsWith("/api/v4/search/")) {
                return null;
            }
            return value.trim();
        } catch (final IllegalArgumentException e) {
            return null;
        }
    }
}
