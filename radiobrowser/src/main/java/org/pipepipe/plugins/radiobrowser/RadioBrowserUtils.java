package org.pipepipe.plugins.radiobrowser;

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

final class RadioBrowserUtils {
    static final String BASE_URL = "https://radio-browser.info";
    static final String DEFAULT_API_BASE = "https://fi1.api.radio-browser.info/json";
    static final String API_SERVERS = "https://all.api.radio-browser.info/json/servers";
    static final String FLAGS_CDN = "https://flagcdn.com";
    static final String USER_AGENT = "PipePipe";
    static final int DEFAULT_LIMIT = 20;

    private static volatile String cachedApiBase;

    private RadioBrowserUtils() {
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

    static String stationUrl(final String uuid) {
        return "radiobrowser://station/" + uuid;
    }

    static String countryUrl(final String countryCode) {
        return "radiobrowser://country/" + countryCode;
    }

    static String webChannelUrl(final String countryCode) {
        return "https://www.radio-browser.info/search?page=1&order=clickcount&reverse=true"
                + "&hidebroken=true&countrycode=" + countryCode;
    }

    static String countryFlagUrl(@Nullable final String countryCode, final String size) {
        if (countryCode == null || countryCode.isEmpty()) {
            return "";
        }
        return FLAGS_CDN + "/" + size + "/" + countryCode.toLowerCase(Locale.ROOT) + ".png";
    }

    static String shareUrl(final String uuid) {
        return "https://www.radio-browser.info/history/" + uuid;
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

    static JsonObject parseJsonObject(final String body, final String what) throws ParsingException {
        try {
            return JsonParser.object().from(body == null ? "" : body);
        } catch (final JsonParserException e) {
            throw new ParsingException("Invalid JSON in Radio Browser " + what, e);
        }
    }

    static List<JsonObject> parseJsonArray(final String body, final String what)
            throws ParsingException {
        final List<JsonObject> result = new java.util.ArrayList<>();
        try {
            final JsonArray array = JsonParser.array().from(body == null ? "" : body);
            for (final Object value : array) {
                if (value instanceof JsonObject) {
                    result.add((JsonObject) value);
                }
            }
            return result;
        } catch (final JsonParserException e) {
            throw new ParsingException("Invalid JSON array in Radio Browser " + what, e);
        }
    }

    static String apiBaseUrl(final Downloader downloader) {
        final String cached = cachedApiBase;
        if (cached != null && !cached.isEmpty()) {
            return cached;
        }
        try {
            final List<JsonObject> servers = getJsonArray(downloader, API_SERVERS);
            if (!servers.isEmpty()) {

                final JsonObject first = servers.get(0);
                String host = stringOrEmpty(first, "name");
                if (host.isEmpty()) {
                    host = stringOrEmpty(first, "host");
                }
                if (host.isEmpty()) {
                    host = stringOrEmpty(first, "server");
                }
                if (!host.isEmpty()) {
                    final String base = "https://" + host + "/json";
                    cachedApiBase = base;
                    return base;
                }
            }
        } catch (final IOException | ExtractionException e) {

        }
        cachedApiBase = DEFAULT_API_BASE;
        return DEFAULT_API_BASE;
    }

    static List<JsonObject> getJsonArray(final Downloader downloader, final String url)
            throws IOException, ExtractionException {
        final Response response = downloader.get(url, Map.of(
                "Content-Type", List.of("application/json"),
                "User-Agent", List.of(USER_AGENT)));
        if (response == null) {
            throw new ExtractionException("Empty HTTP response for " + url);
        }
        if (response.responseCode() < 200 || response.responseCode() >= 300) {
            throw new ExtractionException("HTTP " + response.responseCode() + " for " + url);
        }
        return parseJsonArray(response.responseBody(), url);
    }

    static List<JsonObject> postJsonArray(final Downloader downloader, final String url,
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
        return parseJsonArray(response.responseBody(), url);
    }

    static String formatStationDescription(@Nullable final JsonObject station) {
        final StringBuilder description = new StringBuilder();
        final String country = stringOrEmpty(station, "country");
        if (!country.isEmpty()) {
            description.append("Country: ").append(country).append('\n');
        }
        final String language = stringOrEmpty(station, "language");
        if (!language.isEmpty()) {
            description.append("Language: ").append(language).append('\n');
        }
        final String tags = stringOrEmpty(station, "tags");
        if (!tags.isEmpty()) {
            description.append("Tags: ").append(tags).append('\n');
        }
        final String codec = stringOrEmpty(station, "codec");
        if (!codec.isEmpty()) {
            description.append("Format: ").append(codec);
            final long bitrate = longOrDefault(station, "bitrate", 0);
            if (bitrate > 0) {
                description.append(' ').append(bitrate).append(" kbps");
            }
            description.append('\n');
        }
        final String homepage = stringOrEmpty(station, "homepage");
        if (!homepage.isEmpty()) {
            description.append("Website: ").append(homepage).append('\n');
        }
        description.append("\nThis is a community-driven project. Contribute by adding new "
                + "stations: <a href=\"https://radio-browser.info/add\">"
                + "https://radio-browser.info/add</a>\n");
        return description.toString();
    }
}
