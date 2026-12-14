package org.pipepipe.plugins.patreon;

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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class PatreonUtils {
    static final String BASE_URL = "https://www.patreon.com";
    static final String API = BASE_URL + "/api";
    static final String URL_SEARCH_CREATORS = API + "/search";
    static final String URL_SEARCH_POSTS = API + "/search_feed/v1/post";
    static final String USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/120.0.0.0 Safari/537.36";

    private static volatile String loginCookies = "";

    static void setLoginCookies(final String cookies) {
        loginCookies = cookies == null ? "" : cookies.trim();
    }

    private PatreonUtils() {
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

    static String attr(@Nullable final JsonObject object, final String key) {
        return stringOrEmpty(objectOrNull(object, "attributes"), key);
    }

    static boolean attrBoolean(@Nullable final JsonObject object, final String key,
                               final boolean defaultValue) {
        final JsonObject attributes = objectOrNull(object, "attributes");
        if (attributes == null) {
            return defaultValue;
        }
        final Object value = attributes.get(key);
        return value instanceof Boolean ? (Boolean) value : defaultValue;
    }

    @Nullable
    static JsonObject attrObject(@Nullable final JsonObject object, final String key) {
        return objectOrNull(objectOrNull(object, "attributes"), key);
    }

    @Nullable
    static JsonObject relationshipData(@Nullable final JsonObject object, final String key) {
        final JsonObject relationships = objectOrNull(object, "relationships");
        final JsonObject relationship = objectOrNull(relationships, key);
        return objectOrNull(relationship, "data");
    }

    @Nullable
    static String relationshipId(@Nullable final JsonObject object, final String key) {
        final JsonObject relationships = objectOrNull(object, "relationships");
        final JsonObject relationship = objectOrNull(relationships, key);
        final JsonObject data = objectOrNull(relationship, "data");
        if (data == null) {
            return null;
        }
        final String id = stringOrEmpty(data, "id");
        return id.isEmpty() ? null : id;
    }

    static Map<String, JsonObject> includedLookup(@Nullable final JsonObject response) {
        final Map<String, JsonObject> map = new HashMap<>();
        if (response == null) {
            return map;
        }
        final JsonArray included = arrayOrEmpty(response, "included");
        for (final Object value : included) {
            if (value instanceof JsonObject) {
                final JsonObject item = (JsonObject) value;
                final String type = stringOrEmpty(item, "type");
                final String id = stringOrEmpty(item, "id");
                if (!type.isEmpty() && !id.isEmpty()) {
                    map.put(type + ":" + id, item);
                }
            }
        }
        return map;
    }

    @Nullable
    static JsonObject findIncluded(@Nullable final JsonObject response, final String type) {
        if (response == null) {
            return null;
        }
        for (final Object value : arrayOrEmpty(response, "included")) {
            if (value instanceof JsonObject) {
                final JsonObject item = (JsonObject) value;
                if (type.equals(stringOrEmpty(item, "type"))) {
                    return item;
                }
            }
        }
        return null;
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

    static String query(final String key, final String value) {
        return urlEncode(key) + "=" + urlEncode(value);
    }

    static String channelUrl(final String vanity) {
        return BASE_URL + "/" + (vanity == null ? "" : vanity);
    }

    static String postUrl(final String id) {
        return BASE_URL + "/posts/" + id;
    }

    static String canonicalPostUrl(final JsonObject post) {
        final String url = attr(post, "url");
        if (!url.isEmpty()) {
            return url;
        }
        final String patreonUrl = stringOrEmpty(post, "patreon_url");
        if (!patreonUrl.isEmpty()) {
            return patreonUrl;
        }
        final String id = stringOrEmpty(post, "id");
        return id.isEmpty() ? "" : postUrl(id);
    }

    @Nullable
    static String postIdFromUrl(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        final Matcher matcher = Pattern.compile("/posts/(?:[\\w-]+-)?(\\d+)").matcher(url);
        return matcher.find() ? matcher.group(1) : null;
    }

    @Nullable
    static String vanityFromUrl(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        final Matcher matcher = Pattern.compile(
                "patreon\\.com/(?:(?:c|cw)/)?([^/?#]+)", Pattern.CASE_INSENSITIVE).matcher(url);
        if (!matcher.find()) {
            return null;
        }
        final String vanity = matcher.group(1);
        if (vanity == null || vanity.isEmpty()) {
            return null;
        }
        if (RESERVED_VANITY_SEGMENTS.contains(vanity.toLowerCase(Locale.ROOT))) {
            return null;
        }
        return vanity;
    }

    private static final List<String> RESERVED_VANITY_SEGMENTS = List.of(
            "posts", "post", "profile", "api", "login", "search", "home", "messages",
            "settings", "user");

    @Nullable
    static JsonObject findCampaignByUserId(final Downloader downloader, final String userId)
            throws IOException, ExtractionException {
        final String url = API + "/user/" + userId + "?include=campaign";
        final JsonObject response = getJson(downloader, url, true);
        final JsonObject campaignRef = objectOrNull(objectOrNull(response.getObject("data"),
                "relationships"), "campaign");
        final JsonObject campaignRefData = objectOrNull(campaignRef, "data");
        final String campaignId = stringOrEmpty(campaignRefData, "id");
        if (!campaignId.isEmpty()) {
            for (final Object value : arrayOrEmpty(response, "included")) {
                if (value instanceof JsonObject) {
                    final JsonObject item = (JsonObject) value;
                    if ("campaign".equals(stringOrEmpty(item, "type"))
                            && campaignId.equals(stringOrEmpty(item, "id"))) {
                        return item;
                    }
                }
            }
        }
        return null;
    }

    @Nullable
    static JsonObject findCampaignByVanity(final Downloader downloader, final String vanity)
            throws IOException, ExtractionException {
        final String url = API + "/campaigns?" + query("filter[vanity]", vanity)
                + "&json-api-version=1.0";
        final JsonObject response = getJson(downloader, url, true);
        for (final JsonObject campaign : dataObjects(response)) {
            return campaign;
        }
        return null;
    }

    static JsonObject parseJson(final String body, final String what) throws ParsingException {
        try {
            return JsonParser.object().from(body == null ? "" : body);
        } catch (final JsonParserException e) {
            throw new ParsingException("Invalid JSON in Patreon " + what, e);
        }
    }

    static JsonObject getJson(final Downloader downloader, final String url)
            throws IOException, ExtractionException {
        return getJson(downloader, url, false);
    }

    static JsonObject getJson(final Downloader downloader, final String url, final boolean auth)
            throws IOException, ExtractionException {
        final Map<String, List<String>> headers = new HashMap<>();
        headers.put("User-Agent", List.of(USER_AGENT));
        headers.put("Accept", List.of("application/json, text/plain, */*"));
        headers.put("Referer", List.of(BASE_URL + "/"));
        if (loginCookies != null && !loginCookies.isBlank()) {
            headers.put("Cookie", List.of(loginCookies));
        }
        final Response response = downloader.get(url, headers);
        if (response == null) {
            throw new ExtractionException("Empty HTTP response for " + url);
        }
        if (response.responseCode() < 200 || response.responseCode() >= 300) {
            throw new ExtractionException("Request [" + url + "] failed with code ["
                    + response.responseCode() + "]");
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

    static List<JsonObject> dataObjects(@Nullable final JsonObject response) {
        final List<JsonObject> out = new ArrayList<>();
        if (response == null) {
            return out;
        }
        final Object data = response.get("data");
        if (data instanceof JsonArray) {
            for (final Object value : (JsonArray) data) {
                if (value instanceof JsonObject) {
                    out.add((JsonObject) value);
                }
            }
        } else if (data instanceof JsonObject) {
            out.add((JsonObject) data);
        }
        return out;
    }
}
