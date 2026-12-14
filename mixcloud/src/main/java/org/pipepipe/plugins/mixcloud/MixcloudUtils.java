package org.pipepipe.plugins.mixcloud;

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
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class MixcloudUtils {
    static final String GRAPHQL_URL = "https://app.mixcloud.com/graphql";
    static final String BASE_URL = "https://www.mixcloud.com";
    static final String USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:138.0) Gecko/20100101 Firefox/138.0";
    static final String DECRYPT_KEY = "IFYOUWANTTHEARTISTSTOGETPAIDDONOTDOWNLOADFROMMIXCLOUD";

    private MixcloudUtils() {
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

    static String createMixcloudUrl(final String username) {
        return BASE_URL + "/" + (username == null ? "" : username);
    }

    static String createMixcloudUrl(final String username, @Nullable final String slug) {
        return createMixcloudUrl(username) + (slug == null || slug.isEmpty() ? "" : "/" + slug);
    }

    static String createLiveUrl(final String username) {
        return BASE_URL + "/live/" + (username == null ? "" : username);
    }

    static String createThumbnailUrl(@Nullable final String urlRoot, final int width,
                                     final int height) {
        if (urlRoot == null || urlRoot.isBlank()) {
            return "";
        }
        return "https://thumbnailer.mixcloud.com/unsafe/" + width + "x" + height + "/" + urlRoot;
    }

    static boolean isValidHttpsUrl(@Nullable final String value) {
        return value != null && value.startsWith("https://");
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
    static String decryptMixcloudUrl(@Nullable final String encryptedUrl) {
        if (encryptedUrl == null || encryptedUrl.isEmpty()) {
            return null;
        }
        try {
            final byte[] ciphertext = Base64.getDecoder().decode(encryptedUrl);
            final byte[] key = DECRYPT_KEY.getBytes(StandardCharsets.US_ASCII);
            for (int i = 0; i < ciphertext.length; i++) {
                ciphertext[i] = (byte) (ciphertext[i] ^ key[i % key.length]);
            }
            return new String(ciphertext, StandardCharsets.UTF_8);
        } catch (final IllegalArgumentException e) {
            return null;
        }
    }

    static JsonObject parseJson(final String body, final String what) throws ParsingException {
        try {
            return JsonParser.object().from(body == null ? "" : body);
        } catch (final JsonParserException e) {
            throw new ParsingException("Invalid JSON in Mixcloud " + what, e);
        }
    }

    static JsonObject graphql(final Downloader downloader, final String queryName,
                              final JsonObject variables, @Nullable final String operationName)
            throws IOException, ExtractionException {
        return graphql(downloader, queryName, variables, operationName, queryName);
    }

    static JsonObject graphql(final Downloader downloader, final String queryName,
                              final JsonObject variables, @Nullable final String operationName,
                              final String query) throws IOException, ExtractionException {
        final JsonObject queryInfo = new JsonObject();
        queryInfo.put("id", operationName == null ? queryName : operationName);
        queryInfo.put("query", query);
        queryInfo.put("operationName", operationName == null ? queryName : operationName);
        queryInfo.put("variables", variables);
        final byte[] data = queryInfo.toString().getBytes(StandardCharsets.UTF_8);
        final Response response = downloader.post(GRAPHQL_URL, Map.of(
                "Origin", List.of(BASE_URL),
                "User-Agent", List.of(USER_AGENT),
                "Content-Type", List.of("application/json")), data);
        if (response == null) {
            throw new ExtractionException("Empty HTTP response for Mixcloud " + queryName);
        }
        if (response.responseCode() < 200 || response.responseCode() >= 300) {
            throw new ExtractionException("GraphQL request failed. Query: " + queryName
                    + ", Status: " + response.responseCode());
        }
        final JsonObject json = parseJson(response.responseBody(), queryName);
        if (json.containsKey("errors")) {
            final JsonArray errors = json.getArray("errors");
            if (errors != null && !errors.isEmpty()) {
                throw new ExtractionException("Mixcloud API returned errors");
            }
        }
        return json;
    }
}
