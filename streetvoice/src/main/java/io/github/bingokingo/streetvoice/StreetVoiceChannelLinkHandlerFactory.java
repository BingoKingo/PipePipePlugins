package io.github.bingokingo.streetvoice;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class StreetVoiceChannelLinkHandlerFactory extends ListLinkHandlerFactory {
    private static final Pattern CHANNEL_URL_PATTERN = Pattern.compile(
            "^https?://(?:.+\\.)?streetvoice\\.com/([^/]+)/?(?:[?#].*)?$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern CATEGORY_URL_PATTERN = Pattern.compile(
            "^https?://(?:.+\\.)?streetvoice\\.com/music/browse/(\\d+)/(recommend|all)/latest/?(?:[?#].*)?$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern WEEKLY_CHART_URL_PATTERN = Pattern.compile(
            "^https?://(?:.+\\.)?streetvoice\\.com/music/charts/weekly/(\\d+)/(\\d+)/([a-z_]+)/?(?:[?#].*)?$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern REALTIME_CHART_URL_PATTERN = Pattern.compile(
            "^https?://(?:.+\\.)?streetvoice\\.com/music/charts/realtime/([a-z_]+)/?(?:[?#].*)?$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern CHART_INDEX_URL_PATTERN = Pattern.compile(
            "^https?://(?:.+\\.)?streetvoice\\.com/music/charts/weekly/([a-z_]+)/?(?:[?#].*)?$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern PLAYLIST_SECTION_URL_PATTERN = Pattern.compile(
            "^https?://(?:.+\\.)?streetvoice\\.com/music/playlist/section/([^/]+)/?(?:[?#].*)?$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern DISCOVER_GENRES_URL_PATTERN = Pattern.compile(
            "^https?://(?:.+\\.)?streetvoice\\.com/music/discover/genres/?(?:[?#].*)?$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern ALBUMS_LATEST_URL_PATTERN = Pattern.compile(
            "^https?://(?:.+\\.)?streetvoice\\.com/music/albums/latest/?(?:[?#].*)?$",
            Pattern.CASE_INSENSITIVE);
    private static final Set<String> RESERVED_FIRST_SEGMENTS = Set.of(
            "about", "accounts", "api", "comments", "djangojs", "feed", "gigs", "jsi18n",
            "legal", "merchandise", "music", "opportunities", "pages", "partnership",
            "search", "songs", "static", "streetvoice", "svapp", "user", "users");

    @Override
    public String getId(final String url) throws ParsingException {
        if (url != null) {
            final String value = url.trim();
            if (ALBUMS_LATEST_URL_PATTERN.matcher(value).matches()) {
                return "albums/latest";
            }
            if (DISCOVER_GENRES_URL_PATTERN.matcher(value).matches()) {
                return "discover/genres";
            }
            final Matcher chartIndexMatcher = CHART_INDEX_URL_PATTERN.matcher(value);
            if (chartIndexMatcher.matches()) {
                return "chart-index/" + chartIndexMatcher.group(1);
            }
            final Matcher weeklyMatcher = WEEKLY_CHART_URL_PATTERN.matcher(value);
            if (weeklyMatcher.matches()) {
                return StreetVoiceCharts.channelId(weeklyMatcher.group(3),
                        Integer.parseInt(weeklyMatcher.group(1)),
                        Integer.parseInt(weeklyMatcher.group(2)));
            }
            final Matcher realtimeMatcher = REALTIME_CHART_URL_PATTERN.matcher(value);
            if (realtimeMatcher.matches()) {
                return StreetVoiceCharts.realtimeChannelId(realtimeMatcher.group(1));
            }
            final Matcher sectionMatcher = PLAYLIST_SECTION_URL_PATTERN.matcher(value);
            if (sectionMatcher.matches()) {
                return StreetVoicePlaylistSections.channelId(sectionMatcher.group(1));
            }
            final Matcher categoryMatcher = CATEGORY_URL_PATTERN.matcher(value);
            if (categoryMatcher.matches()) {
                return StreetVoiceCategories.channelId(
                        Integer.parseInt(categoryMatcher.group(1)), categoryMatcher.group(2));
            }
        }
        final String username = findUsername(url);
        if (username == null) {
            throw new ParsingException("Invalid StreetVoice channel URL: " + url);
        }
        return username;
    }

    @Override
    public String getUrl(final String id,
                         final List<FilterItem> contentFilter,
                         final List<FilterItem> sortFilter) {
        if ("discover/genres".equals(id)) {
            return StreetVoiceUtils.BASE_URL + "/music/discover/genres/";
        }
        if ("albums/latest".equals(id)) {
            return StreetVoiceUtils.BASE_URL + "/music/albums/latest/";
        }
        if (id != null && id.startsWith("chart-index/")) {
            return StreetVoiceCharts.landingUrl(id.substring("chart-index/".length()));
        }
        if (id != null && id.startsWith("chart/")) {
            final String[] parts = id.split("/");
            if (parts.length == 4) {
                return StreetVoiceCharts.weeklyUrl(parts[1],
                        Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
            }
            if (parts.length == 3 && "realtime".equals(parts[2])) {
                return StreetVoiceCharts.realtimeUrl(parts[1]);
            }
        }
        if (id != null && id.startsWith("playlist-section/")) {
            return StreetVoicePlaylistSections.url(
                    StreetVoicePlaylistSections.parseChannelId(id));
        }
        if (id != null && id.startsWith("category/")) {
            return StreetVoiceCategories.url(StreetVoiceCategories.parseChannelId(id),
                    StreetVoiceCategories.parseScope(id));
        }
        return StreetVoiceUtils.BASE_URL + "/" + StreetVoiceUtils.encodePathSegment(id) + "/";
    }

    @Override
    public boolean onAcceptUrl(final String url) {
        if (url != null && (CATEGORY_URL_PATTERN.matcher(url.trim()).matches()
                || WEEKLY_CHART_URL_PATTERN.matcher(url.trim()).matches()
                || REALTIME_CHART_URL_PATTERN.matcher(url.trim()).matches()
                || PLAYLIST_SECTION_URL_PATTERN.matcher(url.trim()).matches()
                || CHART_INDEX_URL_PATTERN.matcher(url.trim()).matches()
                || DISCOVER_GENRES_URL_PATTERN.matcher(url.trim()).matches()
                || ALBUMS_LATEST_URL_PATTERN.matcher(url.trim()).matches())) {
            return true;
        }
        return findUsername(url) != null;
    }

    private static String findUsername(final String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        final Matcher matcher = CHANNEL_URL_PATTERN.matcher(url.trim());
        if (!matcher.matches()) {
            return null;
        }
        final String username = matcher.group(1).trim();
        if (username.isEmpty()
                || RESERVED_FIRST_SEGMENTS.contains(username.toLowerCase(Locale.ROOT))) {
            return null;
        }
        return username;
    }
}
