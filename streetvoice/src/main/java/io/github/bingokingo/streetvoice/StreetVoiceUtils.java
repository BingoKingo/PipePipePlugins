package io.github.bingokingo.streetvoice;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.localization.DateWrapper;

import javax.annotation.Nullable;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.regex.Pattern;

final class StreetVoiceUtils {
    static final String BASE_URL = "https://streetvoice.com";
    static final String API_URL = BASE_URL + "/api/v4";

    private static final Pattern OFFSET_MINUTES_PATTERN =
            Pattern.compile("(?<=[+-]\\d{2})(\\d{2})$");

    private StreetVoiceUtils() {
    }

    @Nullable
    static JsonObject objectOrNull(@Nullable final JsonObject object, final String key) {
        if (object == null) {
            return null;
        }
        final Object value = object.get(key);
        if (value instanceof JsonObject) {
            return (JsonObject) value;
        }
        return null;
    }

    static String stringOrEmpty(@Nullable final JsonObject object, final String key) {
        if (object == null) {
            return "";
        }
        final Object value = object.get(key);
        if (value instanceof String) {
            return (String) value;
        }
        return "";
    }

    static long longOrDefault(@Nullable final JsonObject object, final String key,
                              final long defaultValue) {
        if (object == null) {
            return defaultValue;
        }
        final Object value = object.get(key);
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        return defaultValue;
    }

    static boolean booleanOrDefault(@Nullable final JsonObject object, final String key,
                                    final boolean defaultValue) {
        if (object == null) {
            return defaultValue;
        }
        final Object value = object.get(key);
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        return defaultValue;
    }

    static String songId(@Nullable final JsonObject song) {
        if (song == null) {
            return "";
        }
        final Object value = song.get("id");
        if (value == null) {
            return "";
        }
        if (value instanceof Number) {
            final long id = ((Number) value).longValue();
            return id >= 0 ? Long.toString(id) : "";
        }
        final String id = String.valueOf(value).trim();
        return id.matches("\\d+") ? id : "";
    }

    static String username(@Nullable final JsonObject song) {
        final JsonObject user = objectOrNull(song, "user");
        return stringOrEmpty(user, "username").trim();
    }

    static JsonObject profile(@Nullable final JsonObject song) {
        final JsonObject user = objectOrNull(song, "user");
        return objectOrNull(user, "profile");
    }

    static String uploaderName(@Nullable final JsonObject song) {
        final JsonObject profile = profile(song);
        final String nickname = stringOrEmpty(profile, "nickname").trim();
        if (!nickname.isEmpty()) {
            return nickname;
        }
        final String username = username(song);
        if (!username.isEmpty()) {
            return username;
        }
        return stringOrEmpty(song, "nickname").trim();
    }

    static String uploaderAvatarUrl(@Nullable final JsonObject song) {
        return stringOrEmpty(profile(song), "image").trim();
    }

    static String uploaderUrl(@Nullable final JsonObject song) {
        final String username = username(song);
        if (username.isEmpty()) {
            return "";
        }
        return BASE_URL + "/" + encodePathSegment(username) + "/";
    }

    static String uploaderId(@Nullable final JsonObject song) {
        final JsonObject user = objectOrNull(song, "user");
        if (user == null) {
            return "";
        }
        final Object value = user.get("id");
        return value == null ? "" : String.valueOf(value);
    }

    static String canonicalSongUrl(@Nullable final JsonObject song) {
        final String id = songId(song);
        if (id.isEmpty()) {
            return "";
        }
        final String username = username(song);
        final String usernameSegment = username.isEmpty() ? "-" : encodePathSegment(username);
        return BASE_URL + "/" + usernameSegment + "/songs/" + id + "/";
    }

    static String encodePathSegment(final String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    static String encodeQuery(final String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    static boolean isHttpUrl(@Nullable final String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        try {
            final URI uri = URI.create(value.trim());
            final String scheme = uri.getScheme();
            if (scheme == null || uri.getHost() == null) {
                return false;
            }
            final String lowerScheme = scheme.toLowerCase(Locale.ROOT);
            return "http".equals(lowerScheme) || "https".equals(lowerScheme);
        } catch (final IllegalArgumentException e) {
            return false;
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

    @Nullable
    static String errorMessage(@Nullable final JsonObject body) {
        final JsonObject error = objectOrNull(body, "error");
        if (error == null) {
            return null;
        }
        final String message = stringOrEmpty(error, "message").trim();
        if (!message.isEmpty()) {
            return message;
        }
        final String code = stringOrEmpty(error, "code").trim();
        return code.isEmpty() ? "StreetVoice returned an error" : "StreetVoice error " + code;
    }

    @Nullable
    static String bodyErrorMessage(@Nullable final JsonObject body) {
        if (body == null || body.get("error") == null) {
            return null;
        }
        final String message = errorMessage(body);
        return message == null ? "StreetVoice returned an error" : message;
    }
}
