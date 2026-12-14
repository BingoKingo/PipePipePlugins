package org.pipepipe.plugins.fosdem;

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
import java.util.Map;

final class FosdemUtils {
    static final String BASE_URL = "https://video.fosdem.org";
    static final String SCHEDULE_BASE_URL = "https://fosdem.org";
    static final String SEARCH_API_BASE_URL = "https://api.opensource-tv.com";
    static final String CHANNEL_DESCRIPTION =
            "FOSDEM is a free event for software developers to meet, share ideas and collaborate. "
                    + "Every year, thousands of developers of free and open source software from "
                    + "all over the world gather at the event in Brussels.\n\n"
                    + "Content by FOSDEM (fosdem.org), licensed under CC-BY-2.0-BE.";
    static final String LICENSE_NOTICE = "Content by FOSDEM (fosdem.org), licensed under CC-BY-2.0-BE.";
    static final int ITEMS_PER_PAGE = 20;

    private FosdemUtils() {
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

    static String urlDecode(final String value) {
        try {
            return java.net.URLDecoder.decode(value == null ? "" : value, StandardCharsets.UTF_8);
        } catch (final IllegalArgumentException e) {
            return value == null ? "" : value;
        }
    }

    static String apiUrl(final String path, @Nullable final Map<String, String> params) {
        final StringBuilder url = new StringBuilder(SEARCH_API_BASE_URL + path);
        if (params != null && !params.isEmpty()) {
            final StringBuilder query = new StringBuilder();
            for (final Map.Entry<String, String> entry : params.entrySet()) {
                final String value = entry.getValue();
                if (value == null || value.isEmpty()) {
                    continue;
                }
                if (query.length() > 0) {
                    query.append('&');
                }
                query.append(urlEncode(entry.getKey())).append('=').append(urlEncode(value));
            }
            if (query.length() > 0) {
                url.append('?').append(query);
            }
        }
        return url.toString();
    }

    static JsonObject getJson(final Downloader downloader, final String url)
            throws IOException, ExtractionException {
        final Response response = downloader.get(url, Map.of("User-Agent", List.of("PipePipe")));
        if (response == null) {
            throw new ExtractionException("Empty HTTP response for " + url);
        }
        if (response.responseCode() == 404) {
            throw new ContentNotAvailableExceptionShim("Not found: " + url);
        }
        if (response.responseCode() < 200 || response.responseCode() >= 300) {
            throw new ExtractionException("HTTP " + response.responseCode() + " for " + url);
        }
        return parseJson(response.responseBody(), url);
    }

    @Nullable
    static JsonObject getJsonOrNull(final Downloader downloader, final String url)
            throws IOException, ExtractionException {
        try {
            return getJson(downloader, url);
        } catch (final ContentNotAvailableExceptionShim e) {
            return null;
        }
    }

    static JsonObject parseJson(final String body, final String what) throws ParsingException {
        try {
            return JsonParser.object().from(body == null ? "" : body);
        } catch (final JsonParserException e) {
            throw new ParsingException("Invalid JSON in FOSDEM " + what, e);
        }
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


    static final class ContentNotAvailableExceptionShim extends ExtractionException {
        ContentNotAvailableExceptionShim(final String message) {
            super(message);
        }
    }
}
