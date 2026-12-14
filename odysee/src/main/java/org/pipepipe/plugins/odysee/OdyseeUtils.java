package org.pipepipe.plugins.odysee;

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
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class OdyseeUtils {
    static final String BASE_URL = "https://odysee.com";
    static final String URL_CLAIM_SEARCH =
            "https://api.na-backend.odysee.com/api/v1/proxy?m=claim_search";
    static final String URL_RESOLVE = "https://api.na-backend.odysee.com/api/v1/proxy?m=resolve";
    static final int CLAIM_ID_LENGTH = 40;
    static final Map<String, String> REQUEST_HEADERS = Map.of(
            "origin", "https://odysee.com",
            "referer", "https://odysee.com/",
            "user-agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36 Edg/134.0.0.0");

    private OdyseeUtils() {
    }

    static String stringOrEmpty(@Nullable final JsonObject object, final String key) {
        if (object == null) {
            return "";
        }
        final Object value = object.get(key);
        if (value instanceof String) {
            return ((String) value).trim();
        }
        if (value instanceof Number || value instanceof Boolean) {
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

    static String urlDecode(@Nullable final String value) {
        try {
            return java.net.URLDecoder.decode(value == null ? "" : value, StandardCharsets.UTF_8);
        } catch (final IllegalArgumentException e) {
            return value == null ? "" : value;
        }
    }

    static JsonObject parseJson(final String body, final String what) throws ParsingException {
        try {
            return JsonParser.object().from(body == null ? "" : body);
        } catch (final JsonParserException e) {
            throw new ParsingException("Invalid JSON in Odysee " + what, e);
        }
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

    static JsonObject postProxy(final Downloader downloader, final String method,
                                final JsonObject params) throws IOException, ExtractionException {
        return postProxy(downloader, method, params, proxyUrl(method));
    }

    static JsonObject postProxy(final Downloader downloader, final String method,
                                final JsonObject params, final String url)
            throws IOException, ExtractionException {
        final JsonObject body = new JsonObject();
        body.put("jsonrpc", "2.0");
        body.put("method", method);
        body.put("params", params);
        body.put("id", System.currentTimeMillis());
        final byte[] data = body.toString().getBytes(StandardCharsets.UTF_8);
        final Map<String, List<String>> headers = Map.of(
                "Content-Type", List.of("application/json"),
                "origin", List.of("https://odysee.com"),
                "referer", List.of("https://odysee.com/"),
                "user-agent", List.of(REQUEST_HEADERS.get("user-agent")));
        final Response response = downloader.post(url, headers, data);
        if (response == null) {
            throw new ExtractionException("Empty HTTP response for Odysee " + method);
        }
        if (response.responseCode() >= 300) {
            throw new ExtractionException("Failed to call Odysee " + method + "\n"
                    + response.responseBody());
        }
        return parseJson(response.responseBody(), method);
    }

    private static String proxyUrl(final String method) {
        return "https://api.na-backend.odysee.com/api/v1/proxy?m=" + method;
    }

    @Nullable
    static JsonObject resolveClaim(final Downloader downloader, final String lbryUrl)
            throws IOException, ExtractionException {
        final JsonObject params = new JsonObject();
        final JsonArray urls = new JsonArray();
        urls.add(lbryUrl);
        params.put("urls", urls);
        final JsonObject response = postProxy(downloader, "resolve", params, URL_RESOLVE);
        final JsonObject result = objectOrNull(response, "result");
        if (result == null) {
            return null;
        }
        Object value = result.get(lbryUrl);
        if (value == null && lbryUrl.startsWith("lbry://")) {
            value = result.get(lbryUrl.replace("lbry://", ""));
        }
        return value instanceof JsonObject ? (JsonObject) value : null;
    }

    @Nullable
    static JsonObject claimSearchFirst(final Downloader downloader, final JsonObject params)
            throws IOException, ExtractionException {
        final JsonObject response = postProxy(downloader, "claim_search", params, URL_CLAIM_SEARCH);
        final JsonObject result = objectOrNull(response, "result");
        if (result == null) {
            return null;
        }
        final JsonArray items = arrayOrEmpty(result, "items");
        return items.isEmpty() || !(items.get(0) instanceof JsonObject) ? null
                : (JsonObject) items.get(0);
    }
}
