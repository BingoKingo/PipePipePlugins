package org.pipepipe.plugins.redbulltv;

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

final class RedBullTvUtils {
    static final String BASE_URL = "https://www.redbull.com";
    static final String API_BASE_URL = BASE_URL + "/v3/api/graphql/v1/v3";
    static final String PLAYER_API_URL = "https://api-player.redbull.com/rbcom/videoresource";
    static final String PODCAST_PLAYER_API_URL = "https://api-player.redbull.com/rbcom/podcast";
    static final String DEFAULT_THUMBNAIL_URL = BASE_URL + "/favicon.ico";
    static final String PREFERRED_LOCALE = "en-INT";
    static volatile String LOCALE = PREFERRED_LOCALE;

    static String locale() {
        return LOCALE;
    }

    static void setLocale(final String locale) {
        if (locale != null && !locale.isBlank()) {
            LOCALE = locale.trim();
        }
    }
    static final String USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/120.0.0.0 Safari/537.36";

    private RedBullTvUtils() {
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

    static String extractImage(@Nullable final JsonObject item) {
        if (item == null) {
            return DEFAULT_THUMBNAIL_URL;
        }
        final JsonObject media = objectOrNull(item, "media");
        final JsonObject mainImage = objectOrNull(media, "mainImage");
        if (mainImage != null) {
            final String imageUrl = stringOrEmpty(mainImage, "imageURL");
            if (!imageUrl.isEmpty()) {
                return imageUrl;
            }
            final JsonObject imageEssence = objectOrNull(mainImage, "imageEssence");
            final String essenceUrl = stringOrEmpty(imageEssence, "imageURL");
            if (!essenceUrl.isEmpty()) {
                return essenceUrl;
            }
        }
        final JsonObject image = objectOrNull(item, "image");
        if (image != null) {
            final JsonObject imageEssence = objectOrNull(image, "imageEssence");
            final String essenceUrl = stringOrEmpty(imageEssence, "imageURL");
            if (!essenceUrl.isEmpty()) {
                return essenceUrl;
            }
            final String imageUrl = stringOrEmpty(image, "imageURL");
            if (!imageUrl.isEmpty()) {
                return imageUrl;
            }
        }
        final JsonObject featuredImage = objectOrNull(item, "featuredImage");
        final JsonObject featuredEssence = objectOrNull(featuredImage, "imageEssence");
        final String featuredUrl = stringOrEmpty(featuredEssence, "imageURL");
        if (!featuredUrl.isEmpty()) {
            return featuredUrl;
        }
        final JsonObject itemMainImage = objectOrNull(item, "mainImage");
        final JsonObject itemMainEssence = objectOrNull(itemMainImage, "imageEssence");
        final String mainUrl = stringOrEmpty(itemMainEssence, "imageURL");
        if (!mainUrl.isEmpty()) {
            return mainUrl;
        }
        return DEFAULT_THUMBNAIL_URL;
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
        return java.net.URLEncoder.encode(value == null ? "" : value, java.nio.charset.StandardCharsets.UTF_8);
    }

    static JsonObject parseJson(final String body, final String what) throws ParsingException {
        try {
            return JsonParser.object().from(body == null ? "" : body);
        } catch (final JsonParserException e) {
            throw new ParsingException("Invalid JSON in Red Bull TV " + what, e);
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
