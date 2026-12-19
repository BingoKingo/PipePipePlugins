package org.pipepipe.plugins.applepodcasts;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;
import com.grack.nanojson.JsonParser;
import com.grack.nanojson.JsonParserException;

import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.utils.JsonUtils;

import javax.annotation.Nullable;

import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class ApplePodcastsUtils {
    static final String BASE_URL = "https://podcasts.apple.com";
    static final String ITUNES_URL = "https://itunes.apple.com";
    static final String USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/120.0.0.0 Safari/537.36";
    static final int UNKNOWN = -1;

    private ApplePodcastsUtils() {
    }

    static final class Genre {
        final int id;
        final String name;

        private Genre(final int id, final String name) {
            this.id = id;
            this.name = name;
        }
    }

    static final List<Genre> GENRES = List.of(
            new Genre(1301, "Arts"),
            new Genre(1321, "Business"),
            new Genre(1303, "Comedy"),
            new Genre(1304, "Education"),
            new Genre(1333, "Fiction"),
            new Genre(1335, "Government & Organizations"),
            new Genre(1307, "Health & Fitness"),
            new Genre(1334, "History"),
            new Genre(1305, "Kids & Family"),
            new Genre(1502, "Leisure"),
            new Genre(1310, "Music"),
            new Genre(1489, "News"),
            new Genre(1314, "Religion & Spirituality"),
            new Genre(1533, "Science"),
            new Genre(1309, "Society & Culture"),
            new Genre(1545, "Sports"),
            new Genre(1318, "Technology"),
            new Genre(1488, "True Crime"),
            new Genre(1306, "TV & Film"));

    static String genreName(final int id) {
        for (final Genre genre : GENRES) {
            if (genre.id == id) {
                return genre.name;
            }
        }
        return "All Genres";
    }

    static String genreUrl(final int id) {
        return BASE_URL + "/music/genre/" + id + "/";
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

    static String firstArtwork(@Nullable final JsonObject object) {
        for (final String key : List.of("artworkUrl600", "artworkUrl512", "artworkUrl100",
                "artworkUrl160", "artworkUrl60", "artworkUrl30")) {
            final String value = stringOrEmpty(object, key);
            if (!value.isEmpty()) {
                return upgradeArtwork(value);
            }
        }
        return "";
    }

    static String upgradeArtwork(final String url) {
        if (url == null || url.isBlank()) {
            return "";
        }
        return url.replaceAll("/\\d+x\\d+bb\\.", "/600x600bb.")
                .replaceAll("/\\d+x\\d+-\\d+\\.", "/600x600-1.");
    }

    @Nullable
    static String resolveUrl(@Nullable final String value, final String baseUrl) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            final URI resolved = URI.create(baseUrl).resolve(value.trim());
            final String scheme = resolved.getScheme();
            if (scheme == null || resolved.getHost() == null) {
                return null;
            }
            if (!"http".equals(scheme.toLowerCase(Locale.ROOT))
                    && !"https".equals(scheme.toLowerCase(Locale.ROOT))) {
                return null;
            }
            return resolved.toString();
        } catch (final IllegalArgumentException e) {
            return null;
        }
    }

    @Nullable
    static OffsetDateTime parseDate(@Nullable final String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        final String trimmed = value.trim();
        try {
            return OffsetDateTime.parse(trimmed);
        } catch (final DateTimeParseException e) {
            try {
                return OffsetDateTime.ofInstant(Instant.parse(trimmed), java.time.ZoneOffset.UTC);
            } catch (final DateTimeParseException e2) {
                return null;
            }
        }
    }

    static String channelUrl(final String id) {
        return BASE_URL + "/podcast/id" + id;
    }

    static String canonicalStreamUrl(final String id) {
        return BASE_URL + "/podcast/episode?i=" + id;
    }

    static String urlEncode(final String value) {
        return java.net.URLEncoder.encode(value == null ? "" : value,
                java.nio.charset.StandardCharsets.UTF_8);
    }

    static String stripHtml(@Nullable final String html) {
        if (html == null || html.isEmpty()) {
            return "";
        }
        return html.replaceAll("(?s)<[^>]*>", "").replace("&amp;", "&").replace("&lt;", "<")
                .replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'")
                .replace("&nbsp;", " ").trim();
    }

    static Response checkedGet(final Downloader downloader, final String url)
            throws IOException, ExtractionException {
        final Response response = downloader.get(url, Map.of(
                "User-Agent", List.of(USER_AGENT),
                "Accept", List.of("application/json, text/plain, */*")));
        if (response == null) {
            throw new ExtractionException("Empty HTTP response for " + url);
        }
        if (response.responseCode() < 200 || response.responseCode() >= 300) {
            throw new ExtractionException("HTTP " + response.responseCode() + " for " + url);
        }
        return response;
    }

    static JsonObject getJson(final Downloader downloader, final String url)
            throws IOException, ExtractionException {
        final Response response = checkedGet(downloader, url);
        try {
            return JsonParser.object().from(response.responseBody());
        } catch (final JsonParserException e) {
            throw new ParsingException("Invalid JSON from " + url, e);
        }
    }

    static JsonObject getJsonObject(final Downloader downloader, final String url)
            throws IOException, ExtractionException {
        final Response response = checkedGet(downloader, url);
        return JsonUtils.toJsonObject(response.responseBody());
    }
}
