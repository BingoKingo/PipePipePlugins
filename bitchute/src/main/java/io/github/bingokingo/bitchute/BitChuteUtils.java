package io.github.bingokingo.bitchute;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.localization.DateWrapper;

import javax.annotation.Nullable;

import java.net.URI;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

final class BitChuteUtils {
    static final String BASE_URL = "https://www.bitchute.com";
    static final String API_URL = "https://api.bitchute.com/api";
    static final int UNKNOWN = -1;

    private static final Pattern OFFSET_MINUTES_PATTERN =
            Pattern.compile("(?<=[+-]\\d{2})(\\d{2})$");

    private BitChuteUtils() {
    }

    @Nullable
    static JsonObject objectOrNull(@Nullable final JsonObject object, final String key) {
        if (object == null) {
            return null;
        }
        final Object value = object.get(key);
        return value instanceof JsonObject ? (JsonObject) value : null;
    }

    static String stringOrEmpty(@Nullable final JsonObject object, final String key) {
        if (object == null) {
            return "";
        }
        final Object value = object.get(key);
        return value instanceof String ? (String) value : "";
    }

    static long longOrDefault(@Nullable final JsonObject object, final String key,
                              final long defaultValue) {
        if (object == null) {
            return defaultValue;
        }
        final Object value = object.get(key);
        return value instanceof Number ? ((Number) value).longValue() : defaultValue;
    }

    static int intOrDefault(@Nullable final JsonObject object, final String key,
                            final int defaultValue) {
        final long value = longOrDefault(object, key, defaultValue);
        return value < Integer.MIN_VALUE || value > Integer.MAX_VALUE
                ? defaultValue : (int) value;
    }

    static List<String> stringList(@Nullable final JsonObject object, final String key) {
        if (object == null) {
            return List.of();
        }
        final Object value = object.get(key);
        if (!(value instanceof JsonArray)) {
            return List.of();
        }
        final List<String> result = new ArrayList<>();
        for (final Object item : (JsonArray) value) {
            if (item instanceof String) {
                result.add((String) item);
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
            return scheme != null && uri.getHost() != null
                    && ("http".equals(scheme.toLowerCase(Locale.ROOT))
                    || "https".equals(scheme.toLowerCase(Locale.ROOT)));
        } catch (final IllegalArgumentException e) {
            return false;
        }
    }

    @Nullable
    static String resolveUrl(@Nullable final String value, final String baseUrl) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            final URI uri = URI.create(baseUrl).resolve(value.trim());
            if (!isHttpUrl(uri.toString())) {
                return null;
            }
            return uri.toString();
        } catch (final IllegalArgumentException e) {
            return null;
        }
    }

    @Nullable
    static DateWrapper parseDate(@Nullable final String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        final String trimmed = value.trim();
        final String normalized = OFFSET_MINUTES_PATTERN.matcher(trimmed).replaceFirst(":$1");
        try {
            return new DateWrapper(OffsetDateTime.parse(normalized));
        } catch (final DateTimeParseException e) {
            return null;
        }
    }

    static long parseDuration(@Nullable final String value) {
        if (value == null || value.isBlank()) {
            return UNKNOWN;
        }
        final String[] parts = value.trim().split(":");
        if (parts.length < 1 || parts.length > 4) {
            return UNKNOWN;
        }
        long seconds = 0;
        try {
            for (final String part : parts) {
                final String digits = part.replaceAll("[^0-9]", "");
                if (digits.isEmpty()) {
                    return UNKNOWN;
                }
                seconds = seconds * 60 + Long.parseLong(digits);
            }
            return seconds;
        } catch (final NumberFormatException e) {
            return UNKNOWN;
        }
    }

    static String canonicalVideoUrl(final String id) {
        return BASE_URL + "/video/" + id + "/";
    }

    @Nullable
    static String canonicalVideoUrl(@Nullable final JsonObject video) {
        final String id = stringOrEmpty(video, "video_id").trim();
        if (!id.isEmpty()) {
            return canonicalVideoUrl(id);
        }
        final String videoUrl = stringOrEmpty(video, "video_url").trim();
        if (videoUrl.isEmpty()) {
            return null;
        }
        return resolveUrl(videoUrl, BASE_URL);
    }
}
