package io.github.bingokingo.rumble;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.localization.DateWrapper;

import javax.annotation.Nullable;

import java.net.URI;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.regex.Pattern;

final class RumbleUtils {
    static final String BASE_URL = "https://rumble.com";
    static final int UNKNOWN = -1;

    private static final Pattern NUMBER_PREFIX = Pattern.compile(
            "([0-9]+(?:\\.[0-9]+)?)\\s*([kKmMbB])?");

    private RumbleUtils() {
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

    static int intOrDefault(@Nullable final JsonObject object, final String key,
                            final int defaultValue) {
        if (object == null) {
            return defaultValue;
        }
        final Object value = object.get(key);
        return value instanceof Number ? ((Number) value).intValue() : defaultValue;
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
    static DateWrapper parseDate(@Nullable final String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return new DateWrapper(OffsetDateTime.parse(value.trim()));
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

    static long parseCount(@Nullable final String value) {
        if (value == null || value.isBlank()) {
            return UNKNOWN;
        }
        final String normalized = value.trim().replace(",", "").toLowerCase(Locale.ROOT);
        final java.util.regex.Matcher matcher = NUMBER_PREFIX.matcher(normalized);
        if (!matcher.find()) {
            return UNKNOWN;
        }
        try {
            double result = Double.parseDouble(matcher.group(1));
            final String suffix = matcher.group(2);
            if ("k".equals(suffix)) {
                result *= 1_000;
            } else if ("m".equals(suffix)) {
                result *= 1_000_000;
            } else if ("b".equals(suffix)) {
                result *= 1_000_000_000;
            }
            return result < 0 || result > Long.MAX_VALUE ? UNKNOWN : (long) result;
        } catch (final NumberFormatException e) {
            return UNKNOWN;
        }
    }
}
