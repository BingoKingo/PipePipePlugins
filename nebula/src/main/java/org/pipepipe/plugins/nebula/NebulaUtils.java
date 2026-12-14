package org.pipepipe.plugins.nebula;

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
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class NebulaUtils {
    static final String BASE_URL = "https://nebula.tv/";
    static final String CONTENT_API = "https://content.api.nebula.app";
    static final String USERS_API = "https://users.api.nebula.app";
    static final String APP_VERSION = "25.6.0";
    static final String USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/112.0.0.0 Safari/537.36";
    static final String ACCEPT_JSON = "application/json, text/plain, */*";

    private static final Object TOKEN_LOCK = new Object();
    @Nullable
    private static String cachedToken;

    private NebulaUtils() {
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

    static String channelUrl(final String slug) {
        return BASE_URL + (slug == null ? "" : slug);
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
            throw new ParsingException("Invalid JSON in Nebula " + what, e);
        }
    }

    static Map<String, List<String>> standardHeaders(final String url) {
        String host = "";
        try {
            final String h = URI.create(url).getHost();
            host = h == null ? "" : h;
        } catch (final IllegalArgumentException e) {

        }
        return Map.of(
                "User-Agent", List.of(USER_AGENT),
                "Accept", List.of(ACCEPT_JSON),
                "DNT", List.of("1"),
                "Origin", List.of("https://nebula.tv"),
                "Host", List.of(host));
    }

    static synchronized String accessToken(final Downloader downloader)
            throws IOException, ExtractionException {
        synchronized (TOKEN_LOCK) {
            if (cachedToken != null && !cachedToken.isEmpty()) {
                return cachedToken;
            }
        }
        final String token = fetchToken(downloader);
        synchronized (TOKEN_LOCK) {
            cachedToken = token;
        }
        return token;
    }

    static synchronized void clearToken() {
        synchronized (TOKEN_LOCK) {
            cachedToken = null;
        }
    }

    private static String fetchToken(final Downloader downloader) throws IOException, ExtractionException {
        final Map<String, List<String>> headers = Map.of(
                "Accept", List.of("application/json"),
                "DNT", List.of("1"),
                "Host", List.of("users.api.nebula.app"),
                "Nebula-App-Version", List.of(APP_VERSION),
                "Nebula-Platform", List.of("web"),
                "Origin", List.of("https://nebula.tv"),
                "User-Agent", List.of(USER_AGENT));
        final Response response = downloader.post(USERS_API + "/api/v1/authorization/", headers,
                new byte[0]);
        if (response == null) {
            throw new ExtractionException("Empty Nebula authorization response");
        }
        if (response.responseCode() < 200 || response.responseCode() >= 300) {
            throw new ExtractionException("Nebula authorization failed: HTTP " + response.responseCode());
        }
        final JsonObject json = parseJson(response.responseBody(), "authorization");
        final String token = stringOrEmpty(json, "token");
        if (token.isEmpty()) {
            throw new ExtractionException("Nebula authorization response has no token");
        }
        return token;
    }

    static Map<String, List<String>> authHeaders(final String url) {

        final String token;
        synchronized (TOKEN_LOCK) {
            token = cachedToken == null ? "" : cachedToken;
        }
        final java.util.HashMap<String, List<String>> headers =
                new java.util.HashMap<>(standardHeaders(url));
        headers.put("Authorization", List.of("Bearer " + token));
        headers.put("Nebula-App-Version", List.of(APP_VERSION));
        headers.put("Nebula-Platform", List.of("web"));
        return headers;
    }

    static JsonObject getJson(final Downloader downloader, final String url, final boolean auth)
            throws IOException, ExtractionException {
        if (auth) {
            accessToken(downloader);
        }
        final Map<String, List<String>> headers = auth ? authHeaders(url) : standardHeaders(url);
        Response response = downloader.get(url, headers);
        if (auth && response != null && response.responseCode() == 403) {
            clearToken();
            accessToken(downloader);
            response = downloader.get(url, authHeaders(url));
        }
        if (response == null) {
            throw new ExtractionException("Empty HTTP response for " + url);
        }
        if (response.responseCode() == 401) {
            throw new ExtractionException("Video is only available to Nebula Subscribers");
        }
        if (response.responseCode() == 403) {
            throw new ExtractionException("Nebula login may have expired, please login again");
        }
        if (response.responseCode() < 200 || response.responseCode() >= 300) {
            throw new ExtractionException(response.responseMessage() + " (code: "
                    + response.responseCode() + ")");
        }
        final JsonObject json = parseJson(response.responseBody(), url);
        if (json.containsKey("errors")) {
            final JsonArray errors = json.getArray("errors");
            if (errors != null && !errors.isEmpty() && errors.get(0) instanceof JsonObject) {
                final String message = stringOrEmpty((JsonObject) errors.get(0), "message");
                throw new ExtractionException(message.isEmpty() ? "Nebula API error" : message);
            }
        }
        return json;
    }
}
