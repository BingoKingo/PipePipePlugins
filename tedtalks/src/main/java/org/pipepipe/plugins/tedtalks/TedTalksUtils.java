package org.pipepipe.plugins.tedtalks;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;
import com.grack.nanojson.JsonParser;
import com.grack.nanojson.JsonParserException;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.ParsingException;

import javax.annotation.Nullable;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class TedTalksUtils {
    static final String BASE_URL = "https://www.ted.com";
    static final String TALKS_URL = BASE_URL + "/talks";
    static final String GRAPHQL_URL = BASE_URL + "/graphql";
    static final String SEARCH_URL = "https://zenith-prod-alt.ted.com/api/search";
    static final String SPEAKER_URL = BASE_URL + "/speakers";
    static final String PLAYLIST_URL = BASE_URL + "/playlists";
    static final String FALLBACK_AVATAR = BASE_URL + "/favicon.ico";
    static final String USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:136.0) Gecko/20100101 Firefox/136.0";

    private TedTalksUtils() {
    }

    static String stringOrEmpty(@Nullable final JsonObject object, final String key) {
        if (object == null) {
            return "";
        }
        final Object value = object.get(key);
        return value instanceof String ? ((String) value).trim() : "";
    }

    static long longOrDefault(@Nullable final JsonObject object, final String key,
                              final long defaultValue) {
        if (object == null) {
            return defaultValue;
        }
        final Object value = object.get(key);
        return value instanceof Number ? ((Number) value).longValue() : defaultValue;
    }

    @Nullable
    static JsonObject objectOrNull(@Nullable final JsonObject object, final String key) {
        if (object == null) {
            return null;
        }
        final Object value = object.get(key);
        return value instanceof JsonObject ? (JsonObject) value : null;
    }

    static JsonArray arrayOrEmpty(@Nullable final JsonObject object, final String key) {
        if (object == null) {
            return new JsonArray();
        }
        final Object value = object.get(key);
        return value instanceof JsonArray ? (JsonArray) value : new JsonArray();
    }

    @Nullable
    static OffsetDateTime parseDate(@Nullable final String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return OffsetDateTime.parse(value.trim());
        } catch (final DateTimeParseException e) {
            return null;
        }
    }

    static String urlEncode(final String value) {
        return java.net.URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }

    static boolean isHttpUrl(@Nullable final String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        try {
            final URI uri = URI.create(value.trim());
            final String scheme = uri.getScheme();
            return scheme != null
                    && ("http".equals(scheme.toLowerCase(Locale.ROOT))
                    || "https".equals(scheme.toLowerCase(Locale.ROOT)))
                    && uri.getHost() != null;
        } catch (final IllegalArgumentException e) {
            return false;
        }
    }

    @Nullable
    static JsonObject safeJsonParse(@Nullable final String body) {
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            return JsonParser.object().from(body);
        } catch (final JsonParserException e) {
            return null;
        }
    }

    static JsonObject parseJson(final String body, final String what) throws ParsingException {
        try {
            return JsonParser.object().from(body == null ? "" : body);
        } catch (final JsonParserException e) {
            throw new ParsingException("Invalid JSON in TED " + what, e);
        }
    }

    static Response checkedGet(final Downloader downloader, final String url)
            throws IOException, ExtractionException {
        final Response response = downloader.get(url, Map.of(
                "User-Agent", List.of(USER_AGENT),
                "Accept", List.of("application/json, text/plain, */*")));
        if (response == null) {
            throw new ExtractionException("Empty HTTP response for " + url);
        }
        return response;
    }

    static JsonObject getJson(final Downloader downloader, final String url)
            throws IOException, ExtractionException {
        final Response response = checkedGet(downloader, url);
        if (response.responseCode() < 200 || response.responseCode() >= 300) {
            throw new ExtractionException("HTTP " + response.responseCode() + " for " + url);
        }
        return parseJson(response.responseBody(), url);
    }

    static String getString(final Downloader downloader, final String url)
            throws IOException, ExtractionException {
        final Response response = checkedGet(downloader, url);
        if (response.responseCode() < 200 || response.responseCode() >= 300) {
            throw new ExtractionException("HTTP " + response.responseCode() + " for " + url);
        }
        return response.responseBody();
    }

    @Nullable
    static JsonObject graphql(final Downloader downloader, final String queryName,
                              final JsonObject variables, final String operationName,
                              final String query) throws IOException, ExtractionException {
        final JsonObject queryInfo = new JsonObject();
        queryInfo.put("query", query);
        queryInfo.put("operationName", operationName);
        queryInfo.put("variables", variables);
        final byte[] data = queryInfo.toString().getBytes(StandardCharsets.UTF_8);
        final Response response = downloader.post(GRAPHQL_URL, Map.of(
                "Content-Type", List.of("application/json"),
                "Origin", List.of(BASE_URL),
                "User-Agent", List.of(USER_AGENT)), data);
        if (response == null) {
            throw new ExtractionException("Empty HTTP response for TED GraphQL " + queryName);
        }
        if (response.responseCode() < 200 || response.responseCode() >= 300) {
            return null;
        }
        return safeJsonParse(response.responseBody());
    }

    @Nullable
    static JsonObject searchRequest(final Downloader downloader, final String query,
                                    final int page, @Nullable final String filters)
            throws IOException, ExtractionException {
        final JsonObject searchParams = new JsonObject();
        searchParams.put("attributeForDistinct", "objectID");
        searchParams.put("distinct", 1);
        searchParams.put("hitsPerPage", 24);
        searchParams.put("maxValuesPerFacet", 500);
        searchParams.put("page", page);
        searchParams.put("query", query == null ? "" : query);
        if (filters != null && !filters.isEmpty()) {
            searchParams.put("filters", filters);
        }
        final JsonObject request = new JsonObject();
        request.put("indexName", "newest");
        request.put("params", searchParams);
        final JsonArray payload = new JsonArray();
        payload.add(request);
        final byte[] data = payload.toString().getBytes(StandardCharsets.UTF_8);
        final Response response = downloader.post(SEARCH_URL, Map.of(
                "Content-Type", List.of("application/json"),
                "Origin", List.of(BASE_URL),
                "User-Agent", List.of(USER_AGENT)), data);
        if (response == null || response.responseCode() < 200 || response.responseCode() >= 300) {
            return null;
        }
        return safeJsonParse(response.responseBody());
    }

    @Nullable
    static JsonObject searchResults(@Nullable final JsonObject response) {
        final JsonArray results = arrayOrEmpty(response, "results");
        if (results.isEmpty() || !(results.get(0) instanceof JsonObject)) {
            return null;
        }
        return (JsonObject) results.get(0);
    }

    @Nullable
    static JsonObject extractNextDataFromHtml(final String html, final String propName) {
        try {
            final Document doc = Jsoup.parse(html == null ? "" : html);
            final Element scriptElement = doc.select("script#__NEXT_DATA__").first();
            if (scriptElement == null) {
                return null;
            }
            final JsonObject jsonData = safeJsonParse(scriptElement.html());
            if (jsonData == null) {
                return null;
            }
            final JsonObject props = objectOrNull(jsonData, "props");
            final JsonObject pageProps = objectOrNull(props, "pageProps");
            final Object value = pageProps == null ? null : pageProps.get(propName);
            return value instanceof JsonObject ? (JsonObject) value : null;
        } catch (final RuntimeException e) {
            return null;
        }
    }

    static String formatName(@Nullable final String first, @Nullable final String last) {
        final StringBuilder name = new StringBuilder();
        if (first != null && !first.trim().isEmpty()) {
            name.append(first.trim());
        }
        if (last != null && !last.trim().isEmpty()) {
            if (name.length() > 0) {
                name.append(' ');
            }
            name.append(last.trim());
        }
        return name.toString();
    }

    static String speakerUrl(final JsonObject speaker) {
        final String slug = stringOrEmpty(speaker, "slug");
        final String id = stringOrEmpty(speaker, "id");
        return SPEAKER_URL + "/" + slug + (id.isEmpty() ? "" : "?speakerId=" + id);
    }
}
