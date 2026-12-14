package org.pipepipe.plugins.kick;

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
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class KickUtils {
    static final String BASE_URL = "https://kick.com/";
    static final String USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/120.0.0.0 Safari/537.36";
    static final int SEARCH_QUERY_MAX_LENGTH = 100;

    private KickUtils() {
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
        return java.net.URLEncoder.encode(value == null ? "" : value, java.nio.charset.StandardCharsets.UTF_8);
    }

    static String extractUsername(@Nullable final String url) throws ParsingException {
        if (url == null || url.isBlank()) {
            throw new ParsingException("Not a Kick URL: " + url);
        }
        final String match;
        try {
            final URI uri = URI.create(url.trim());
            String path = uri.getPath() == null ? "" : uri.getPath();
            if (path.startsWith("/")) {
                path = path.substring(1);
            }
            final int slash = path.indexOf('/');
            match = slash >= 0 ? path.substring(0, slash) : path;
        } catch (final IllegalArgumentException e) {
            throw new ParsingException("Not a Kick URL: " + url, e);
        }
        if (match.isEmpty() || !match.matches("[a-zA-Z0-9-_]+")) {

            final java.util.regex.Matcher matcher = java.util.regex.Pattern
                    .compile("kick\\.com/([a-zA-Z0-9-_]+)").matcher(url);
            if (matcher.find()) {
                return matcher.group(1);
            }
            throw new ParsingException("Not a Kick URL: " + url);
        }
        return match;
    }

    static String channelUrl(final String username) {
        return BASE_URL + (username == null ? "" : username);
    }

    @Nullable
    static OffsetDateTime parseDate(@Nullable final String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        try {
            return OffsetDateTime.parse(trimmed);
        } catch (final DateTimeParseException e) {

        }
        try {
            String iso = trimmed.replace(' ', 'T');
            if (!iso.endsWith("Z") && !iso.matches(".*[+-]\\d{2}:\\d{2}")) {
                iso += "Z";
            }
            return OffsetDateTime.parse(iso);
        } catch (final DateTimeParseException e) {
            return null;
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

    static JsonObject parseJson(final String body, final String what) throws ParsingException {
        try {
            return JsonParser.object().from(body == null ? "" : body);
        } catch (final JsonParserException e) {
            throw new ParsingException("Invalid JSON in Kick " + what, e);
        }
    }

    static JsonObject getJson(final Downloader downloader, final String url)
            throws IOException, ExtractionException {
        final Response response = downloader.get(url, Map.of(
                "User-Agent", List.of(USER_AGENT),
                "Accept", List.of("application/json"),
                "Referer", List.of(BASE_URL),
                "DNT", List.of("1")));
        if (response == null) {
            throw new ExtractionException("Empty HTTP response for " + url);
        }
        if (response.responseCode() < 200 || response.responseCode() >= 300) {
            throw new ExtractionException("Request [" + url + "] failed with code ["
                    + response.responseCode() + "]");
        }
        final JsonObject json = parseJson(response.responseBody(), url);
        if (json.containsKey("errors")) {
            final JsonArray errors = json.getArray("errors");
            if (errors != null && !errors.isEmpty() && errors.get(0) instanceof JsonObject) {
                final String message = stringOrEmpty((JsonObject) errors.get(0), "message");
                throw new ExtractionException(message.isEmpty() ? "Kick API error" : message);
            }
        }
        return json;
    }
}
