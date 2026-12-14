package org.pipepipe.plugins.nasaplus;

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
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

final class NasaPlusUtils {
    static final String BASE_URL = "https://plus.nasa.gov";
    static final String API_BASE_URL = BASE_URL + "/wp-json/wp/v2";
    static final String CUSTOM_API_BASE_URL = BASE_URL + "/wp-json/nasaplus/v1";
    static final String CHANNEL_DESCRIPTION =
            "NASA+ is NASA's on-demand streaming service. Watch original series, live coverage, "
                    + "and explore NASA's missions across air and space.";
    static final int ITEMS_PER_PAGE = 20;
    static final int MAX_PER_PAGE = 100;
    static final String USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/131.0.6778.200 Mobile Safari/537.36";

    private NasaPlusUtils() {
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

    static String rendered(@Nullable final JsonObject object, final String key) {
        if (object == null) {
            return "";
        }
        final Object value = object.get(key);
        if (value instanceof JsonObject) {
            return stringOrEmpty((JsonObject) value, "rendered");
        }
        return value instanceof String ? ((String) value).trim() : "";
    }

    static String metaString(@Nullable final JsonObject item, final String key) {
        final JsonObject meta = objectOrNull(item, "meta");
        if (meta == null || !meta.containsKey(key) || meta.get(key) == null) {
            return "";
        }
        final Object value = meta.get(key);
        return value instanceof String ? (String) value : String.valueOf(value);
    }

    static long metaNumber(@Nullable final JsonObject item, final String key) {
        final String raw = metaString(item, key);
        if (raw.isEmpty()) {
            return 0;
        }
        try {
            return Long.parseLong(raw.trim());
        } catch (final NumberFormatException e) {
            try {
                return (long) Double.parseDouble(raw.trim());
            } catch (final NumberFormatException e2) {
                return 0;
            }
        }
    }

    static String title(@Nullable final JsonObject item) {
        return decodeHtmlEntities(rendered(item, "title"));
    }

    static String extractContent(@Nullable final JsonObject item) {
        if (item == null) {
            return "";
        }
        String rawContent = rendered(item, "content");
        rawContent = decodeHtmlEntities(rawContent)
                .replaceAll("(?i)</p\\s*>|<br\\s*/?>", "\n")
                .replaceAll("<[^>]*>", "")
                .replaceAll("\n{3,}", "\n\n")
                .trim();
        return rawContent;
    }

    static String decodeHtmlEntities(@Nullable final String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }

        return text.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&#039;", "'").replace("&apos;", "'")
                .replace("&nbsp;", " ").replace("&mdash;", "—").replace("&ndash;", "–")
                .replace("&hellip;", "…");
    }

    static String videoPageUrl(@Nullable final JsonObject item) {
        final String link = stringOrEmpty(item, "link");
        if (!link.isEmpty()) {
            return link;
        }
        return BASE_URL + "/video/" + stringOrEmpty(item, "slug") + "/";
    }

    static String scheduledVideoPageUrl(@Nullable final JsonObject item) {
        final String link = stringOrEmpty(item, "link");
        if (!link.isEmpty()) {
            return link;
        }
        return BASE_URL + "/scheduled-video/" + stringOrEmpty(item, "slug") + "/";
    }

    static String thumbnail(@Nullable final JsonObject item) {
        return stringOrEmpty(item, "featured_image");
    }

    static String scheduledThumbnail(@Nullable final JsonObject item) {

        final String featured = stringOrEmpty(item, "featured_image");
        if (!featured.isEmpty()) {
            return featured;
        }
        final JsonObject embedded = objectOrNull(item, "_embedded");
        if (embedded != null) {
            final JsonArray media = embedded.getArray("wp:featuredmedia");
            if (media != null && !media.isEmpty() && media.get(0) instanceof JsonObject) {
                final JsonObject m = (JsonObject) media.get(0);
                final String sourceUrl = stringOrEmpty(m, "source_url");
                if (!sourceUrl.isEmpty()) {
                    return sourceUrl;
                }
                final JsonObject renderedMedia = objectOrNull(m, "media_details");
                if (renderedMedia != null) {
                    return stringOrEmpty(renderedMedia, "file");
                }
            }
        }
        return "";
    }

    @Nullable
    static OffsetDateTime parseDate(@Nullable final String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim().replace(' ', 'T');
        final boolean hasTimezone = normalized.endsWith("Z") || normalized.endsWith("z")
                || normalized.matches(".*[+-]\\d{2}:?\\d{2}$");
        if (!hasTimezone) {
            normalized += "Z";
        }
        try {
            return OffsetDateTime.parse(normalized.replace("Z", "Z"));
        } catch (final RuntimeException e) {
            try {
                return OffsetDateTime.ofInstant(java.time.Instant.parse(normalized), ZoneOffset.UTC);
            } catch (final RuntimeException e2) {
                return null;
            }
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
            return uri.getScheme() != null && uri.getHost() != null;
        } catch (final IllegalArgumentException e) {
            return false;
        }
    }

    static JsonObject parseJson(final String body, final String what) throws ParsingException {
        try {
            return JsonParser.object().from(body == null ? "" : body);
        } catch (final JsonParserException e) {
            throw new ParsingException("Invalid JSON in NASA+ " + what, e);
        }
    }

    static Response checkedGet(final Downloader downloader, final String url)
            throws IOException, ExtractionException {
        final Response response = downloader.get(url, Map.of(
                "Accept", List.of("application/json"),
                "User-Agent", List.of(USER_AGENT)));
        if (response == null) {
            throw new ExtractionException("Empty HTTP response for " + url);
        }
        return response;
    }

    static JsonArray getJsonArray(final Downloader downloader, final String url)
            throws IOException, ExtractionException {
        final Response response = checkedGet(downloader, url);
        if (response.responseCode() < 200 || response.responseCode() >= 300) {
            throw new ExtractionException("HTTP " + response.responseCode() + " for " + url);
        }
        try {
            return JsonParser.array().from(response.responseBody());
        } catch (final JsonParserException e) {
            throw new ParsingException("Invalid JSON array in NASA+ " + url, e);
        }
    }

    static JsonObject getJson(final Downloader downloader, final String url)
            throws IOException, ExtractionException {
        final Response response = checkedGet(downloader, url);
        if (response.responseCode() < 200 || response.responseCode() >= 300) {
            throw new ExtractionException("HTTP " + response.responseCode() + " for " + url);
        }
        return parseJson(response.responseBody(), url);
    }

    static JsonObject envelopeBody(@Nullable final JsonObject envelope) {
        return objectOrNull(envelope, "body");
    }
}
