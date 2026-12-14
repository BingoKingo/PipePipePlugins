package org.pipepipe.plugins.curiositystream;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;
import com.grack.nanojson.JsonParser;
import com.grack.nanojson.JsonParserException;

import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.ParsingException;

import javax.annotation.Nullable;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class CuriosityStreamUtils {
    static final String BASE_URL = "https://curiositystream.com";
    static final String API = "https://api.curiositystream.com";
    static final String API_USE1 = "https://api-use1.curiositystream.com";
    static final String API_V1 = API_USE1 + "/v1";
    static final String API_V2 = API + "/v2";
    static final String MISSING_IMG = "https://cdn.curiositystream.com/missing.png";
    static final String USER_AGENT =
            "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/120.0.6099.230 Mobile Safari/537.36";

    private CuriosityStreamUtils() {
    }

    static String stringOrEmpty(@Nullable final JsonObject object, final String key) {
        if (object == null) {
            return "";
        }
        final Object value = object.get(key);
        if (value instanceof String) {
            return ((String) value).trim();
        }
        if (value instanceof Number) {
            return String.valueOf(value);
        }
        return "";
    }

    static long longOrDefault(@Nullable final JsonObject object, final String key,
                              final long defaultValue) {
        if (object == null) {
            return defaultValue;
        }
        final Object value = object.get(key);
        return value instanceof Number ? ((Number) value).longValue() : defaultValue;
    }

    static boolean booleanOrDefault(@Nullable final JsonObject object, final String key,
                                    final boolean defaultValue) {
        if (object == null) {
            return defaultValue;
        }
        final Object value = object.get(key);
        return value instanceof Boolean ? (Boolean) value : defaultValue;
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

    static String urlEncode(final String value) {
        return java.net.URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }

    static String videoUrl(@Nullable final JsonObject media, @Nullable final String id) {
        String videoId = id == null ? "" : id;
        if (videoId.isEmpty() && media != null) {
            videoId = stringOrEmpty(media, "title_id");
        }
        if (videoId.isEmpty() && media != null) {
            videoId = stringOrEmpty(media, "id");
        }
        return BASE_URL + "/video/" + videoId;
    }

    static String seriesUrl(final String id) {
        return BASE_URL + "/series/" + id;
    }

    static String categoryUrl(final String slug) {
        return BASE_URL + "/categories/" + slug;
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

    static JsonObject parseJson(final String body, final String what) throws ParsingException {
        try {
            return JsonParser.object().from(body == null ? "" : body);
        } catch (final JsonParserException e) {
            throw new ParsingException("Invalid JSON in CuriosityStream " + what, e);
        }
    }

    static Response checkedGet(final Downloader downloader, final String url)
            throws IOException, ExtractionException {
        final Response response = downloader.get(url, Map.of(
                "Content-Type", List.of("application/json"),
                "User-Agent", List.of(USER_AGENT)));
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

    static JsonObject postJson(final Downloader downloader, final String url,
                               final JsonObject body) throws IOException, ExtractionException {
        final byte[] data = body.toString().getBytes(StandardCharsets.UTF_8);
        final Response response = downloader.post(url, Map.of(
                "Content-Type", List.of("application/json"),
                "User-Agent", List.of(USER_AGENT)), data);
        if (response == null) {
            throw new ExtractionException("Empty HTTP response for " + url);
        }
        if (response.responseCode() < 200 || response.responseCode() >= 300) {
            throw new ExtractionException("HTTP " + response.responseCode() + " for " + url);
        }
        return parseJson(response.responseBody(), url);
    }
}
