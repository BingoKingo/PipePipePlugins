package org.pipepipe.plugins.internetarchive;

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

final class InternetArchiveUtils {
    static final String BASE_URL = "https://archive.org";
    static final String SEARCH_URL = BASE_URL + "/advancedsearch.php";
    static final String DETAILS_URL = BASE_URL + "/details";
    static final int FETCH_ROWS = 40;
    static final int ITEMS_PER_PAGE = 20;

    private InternetArchiveUtils() {
    }

    static String stringOrEmpty(@Nullable final JsonObject object, final String key) {
        if (object == null) {
            return "";
        }
        return valueString(object.get(key));
    }

    static String valueString(@Nullable final Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof String) {
            return ((String) value).trim();
        }
        if (value instanceof Number || value instanceof Boolean) {
            return String.valueOf(value);
        }
        if (value instanceof JsonArray) {
            final JsonArray array = (JsonArray) value;
            if (!array.isEmpty()) {
                return valueString(array.get(0));
            }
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

    static String metadataString(@Nullable final JsonObject itemInfo, final String key) {
        if (itemInfo == null) {
            return "";
        }
        final JsonObject metadata = objectOrNull(itemInfo, "metadata");
        if (metadata != null && metadata.containsKey(key)) {
            return valueString(metadata.get(key));
        }
        return valueString(itemInfo.get(key));
    }

    static String title(@Nullable final JsonObject itemInfo) {
        String title = metadataString(itemInfo, "title");
        if (title.isEmpty() && itemInfo != null) {
            title = valueString(itemInfo.get("title"));
        }
        return title;
    }

    static String creator(@Nullable final JsonObject itemInfo) {
        String creator = metadataString(itemInfo, "creator");
        if (creator.isEmpty()) {
            creator = metadataString(itemInfo, "uploader");
        }
        return creator;
    }

    static String description(@Nullable final JsonObject itemInfo) {
        String description = metadataString(itemInfo, "description");
        if (description.isEmpty() && itemInfo != null) {
            description = valueString(itemInfo.get("description"));
        }
        return description;
    }

    static String identifier(@Nullable final JsonObject itemInfo) {
        if (itemInfo == null) {
            return "";
        }
        String id = valueString(itemInfo.get("identifier"));
        if (id.isEmpty()) {
            id = valueString(itemInfo.get("name"));
        }
        return id;
    }

    @Nullable
    static String extractIdentifierFromUrl(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        final java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("archive\\.org/details/([^/?#]+)").matcher(url);
        if (matcher.find()) {
            return urlDecode(matcher.group(1));
        }
        return null;
    }

    private static String urlDecode(final String value) {
        try {
            return java.net.URLDecoder.decode(value, StandardCharsets.UTF_8);
        } catch (final IllegalArgumentException e) {
            return value;
        }
    }

    @Nullable
    static String extractSelectedFileFromUrl(@Nullable final String url) {
        if (url == null) {
            return null;
        }
        final java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("[?&]file=([^&]+)").matcher(url);
        if (!matcher.find()) {
            return null;
        }
        try {
            return java.net.URLDecoder.decode(matcher.group(1), StandardCharsets.UTF_8);
        } catch (final IllegalArgumentException e) {
            return matcher.group(1);
        }
    }

    static String urlEncode(final String value) {
        return java.net.URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8)
                .replace("+", "%20");
    }

    static String encodePath(final String value) {
        final StringBuilder encoded = new StringBuilder();
        final String[] segments = (value == null ? "" : value).split("/");
        for (int i = 0; i < segments.length; i++) {
            if (i > 0) {
                encoded.append('/');
            }
            encoded.append(urlEncode(segments[i]));
        }
        return encoded.toString();
    }

    static String downloadUrl(final String identifier, final String fileName) {
        return BASE_URL + "/download/" + urlEncode(identifier) + "/" + encodePath(fileName);
    }

    static String shareUrl(final String identifier, @Nullable final String trackKey) {
        return DETAILS_URL + "/" + urlEncode(identifier)
                + (trackKey == null || trackKey.isEmpty() ? "" : "?file=" + urlEncode(trackKey));
    }

    @Nullable
    static OffsetDateTime parseDate(@Nullable final String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.matches("^0{4}(\\D|$).*")) {
            return null;
        }
        try {
            return OffsetDateTime.parse(trimmed);
        } catch (final DateTimeParseException e) {

        }
        try {
            return OffsetDateTime.parse(trimmed + "Z");
        } catch (final DateTimeParseException e) {
            return null;
        }
    }

    static long parseDuration(@Nullable final String value) {
        if (value == null || value.isBlank()) {
            return -1;
        }
        final String trimmed = value.trim();
        try {

            if (trimmed.matches("^\\d+(\\.\\d+)?$")) {
                return (long) Double.parseDouble(trimmed);
            }
        } catch (final NumberFormatException e) {

        }
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("(\\d+):(\\d+):(\\d+)").matcher(trimmed);
        if (matcher.find()) {
            return Long.parseLong(matcher.group(1)) * 3600 + Long.parseLong(matcher.group(2)) * 60
                    + Long.parseLong(matcher.group(3));
        }
        matcher = java.util.regex.Pattern.compile("(\\d+):(\\d+)").matcher(trimmed);
        if (matcher.find()) {
            return Long.parseLong(matcher.group(1)) * 60 + Long.parseLong(matcher.group(2));
        }
        matcher = java.util.regex.Pattern.compile("(\\d+)\\s*min").matcher(trimmed);
        if (matcher.find()) {
            return Long.parseLong(matcher.group(1)) * 60;
        }
        return -1;
    }

    static JsonObject getJson(final Downloader downloader, final String url)
            throws IOException, ExtractionException {
        final Response response = downloader.get(url, Map.of(
                "User-Agent", List.of("PipePipe"),
                "Accept", List.of("application/json, text/plain, */*")));
        if (response == null) {
            throw new ExtractionException("Empty HTTP response for " + url);
        }
        if (response.responseCode() < 200 || response.responseCode() >= 300) {
            throw new ExtractionException("HTTP " + response.responseCode() + " for " + url);
        }
        return parseJson(response.responseBody(), url);
    }

    static JsonObject parseJson(final String body, final String what) throws ParsingException {
        try {
            return JsonParser.object().from(body == null ? "" : body);
        } catch (final JsonParserException e) {
            throw new ParsingException("Invalid JSON in Internet Archive " + what, e);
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

    static String fileExtension(@Nullable final String fileName) {
        if (fileName == null) {
            return "";
        }
        final String clean = fileName.split("[?#]", 2)[0];
        final int dot = clean.lastIndexOf('.');
        return dot < 0 ? "" : clean.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
