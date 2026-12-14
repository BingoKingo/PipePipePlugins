package org.pipepipe.plugins.crunchyroll;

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
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class CrunchyrollUtils {
    static final String BASE_URL = "https://www.crunchyroll.com";
    static final String USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/120.0.0.0 Safari/537.36";
    static final int UNKNOWN = -1;

    private static final Pattern AUTH_CLIENT_ID_PATTERN =
            Pattern.compile("\"accountAuthClientId\"\\s*:\\s*\"([_a-z0-9]+)\"");

    private static volatile String LOCALE = "en-US";

    static void setLocale(final String locale) {
        if (locale != null && !locale.isBlank()) {
            LOCALE = locale.trim();
        }
    }

    private static final Object TOKEN_LOCK = new Object();
    @Nullable
    private static String cachedToken;
    private static long cachedTokenExpiresAt;

    private CrunchyrollUtils() {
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

    @Nullable
    static String resolveUrl(@Nullable final String value, final String baseUrl) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return URI.create(baseUrl).resolve(value.trim()).toString();
        } catch (final IllegalArgumentException e) {
            return null;
        }
    }

    static String urlEncode(final String value) {
        return java.net.URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }

    static String seriesUrl(final String seriesId, final String slugTitle) {
        final String slug = slugTitle == null || slugTitle.isBlank() ? "" : "/" + slugTitle;
        return BASE_URL + "/series/" + seriesId + slug;
    }

    static String episodeUrl(final String episodeId, final String slugTitle) {
        final String slug = slugTitle == null || slugTitle.isBlank() ? "" : "/" + slugTitle;
        return BASE_URL + "/watch/" + episodeId + slug;
    }

    static String imageUrl(@Nullable final JsonObject images, final String key) {
        if (images == null) {
            return "";
        }
        final Object value = images.get(key);
        if (!(value instanceof JsonArray)) {
            return "";
        }
        final JsonArray first = (JsonArray) value;
        if (first.isEmpty()) {
            return "";
        }
        final Object inner = first.get(0);
        if (inner instanceof JsonArray) {
            final JsonArray list = (JsonArray) inner;
            if (list.isEmpty()) {
                return "";
            }

            for (int i = list.size() - 1; i >= 0; i--) {
                if (list.get(i) instanceof JsonObject) {
                    final String source = stringOrEmpty((JsonObject) list.get(i), "source");
                    if (!source.isEmpty()) {
                        return source;
                    }
                }
            }
        }
        return "";
    }

    static Map<String, List<String>> headers(final Downloader downloader)
            throws IOException, ExtractionException {
        return Map.of(
                "Authorization", List.of("Bearer " + accessToken(downloader)),
                "User-Agent", List.of(USER_AGENT));
    }

    static String accessToken(final Downloader downloader) throws IOException, ExtractionException {
        synchronized (TOKEN_LOCK) {
            if (cachedToken != null && cachedTokenExpiresAt > System.currentTimeMillis() + 30_000) {
                return cachedToken;
            }
        }

        final String accountAuthClientId = fetchAccountAuthClientId(downloader);
        final String basic = Base64.getEncoder().encodeToString(
                (accountAuthClientId + ":").getBytes(StandardCharsets.UTF_8));
        final String body = "grant_type=client_id";
        final byte[] data = body.getBytes(StandardCharsets.UTF_8);
        final Response response = downloader.post(BASE_URL + "/auth/v1/token", Map.of(
                "Authorization", List.of("Basic " + basic),
                "Content-Type", List.of("application/x-www-form-urlencoded"),
                "Etp-Anonymous-Id", List.of("6ba29c34-469b-4597-9d0d-9bbc672fb2d7"),
                "User-Agent", List.of(USER_AGENT)), data);
        if (response == null || response.responseCode() < 200 || response.responseCode() >= 300) {
            throw new ExtractionException("Crunchyroll auth token request failed: "
                    + (response == null ? "empty response" : response.responseCode()));
        }
        final JsonObject json = parseJson(response.responseBody(), "auth token");
        final String token = stringOrEmpty(json, "access_token");
        if (token.isEmpty()) {
            throw new ExtractionException("Crunchyroll auth response has no access token");
        }
        final long expiresInSeconds = longOrDefault(json, "expires_in", 3600);
        synchronized (TOKEN_LOCK) {
            cachedToken = token;
            cachedTokenExpiresAt = System.currentTimeMillis() + expiresInSeconds * 1000;
        }
        return token;
    }

    private static String fetchAccountAuthClientId(final Downloader downloader)
            throws IOException, ExtractionException {
        final Response response = downloader.get(BASE_URL, Map.of(
                "User-Agent", List.of(USER_AGENT)));
        if (response == null || response.responseBody().isBlank()) {
            throw new ExtractionException("Failed to fetch Crunchyroll home page");
        }
        final Matcher matcher = AUTH_CLIENT_ID_PATTERN.matcher(response.responseBody());
        if (!matcher.find() || matcher.group(1) == null || matcher.group(1).isBlank()) {
            throw new ExtractionException("Failed to extract accountAuthClientId");
        }
        return matcher.group(1);
    }

    static JsonObject parseJson(final String body, final String what) throws ParsingException {
        try {
            return JsonParser.object().from(body == null ? "" : body);
        } catch (final JsonParserException e) {
            throw new ParsingException("Invalid JSON in Crunchyroll " + what, e);
        }
    }

    static JsonObject getJson(final Downloader downloader, final String url)
            throws IOException, ExtractionException {
        final Response response = downloader.get(url, headers(downloader));
        if (response == null) {
            throw new ExtractionException("Empty HTTP response for " + url);
        }
        if (response.responseCode() < 200 || response.responseCode() >= 300) {
            throw new ExtractionException("HTTP " + response.responseCode() + " for " + url);
        }
        return parseJson(response.responseBody(), url);
    }

    static String localizationQuery() {
        return "locale=" + urlEncode(LOCALE) + "&preferred_audio_language=ja-JP&force_locale=ja-JP";
    }

    static String objectUrl(final String id) {
        return BASE_URL + "/content/v2/cms/objects/" + id + "?ratings=true&" + localizationQuery();
    }

    @Nullable
    static JsonObject firstObject(final JsonObject response) {
        final JsonArray data = response.getArray("data");
        if (data == null || data.isEmpty() || !(data.get(0) instanceof JsonObject)) {
            return null;
        }
        return (JsonObject) data.get(0);
    }

    static List<JsonObject> objectList(final JsonObject response) {
        final List<JsonObject> result = new ArrayList<>();
        final JsonArray data = response.getArray("data");
        if (data == null) {
            return result;
        }
        for (final Object item : data) {
            if (item instanceof JsonObject) {
                result.add((JsonObject) item);
            }
        }
        return result;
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
}
