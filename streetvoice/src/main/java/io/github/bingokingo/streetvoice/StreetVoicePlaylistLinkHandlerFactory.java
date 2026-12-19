package io.github.bingokingo.streetvoice;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.LinkHandler;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;
import org.schabi.newpipe.extractor.utils.Utils;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class StreetVoicePlaylistLinkHandlerFactory extends ListLinkHandlerFactory {
    private static final Pattern PLAYLIST_URL_PATTERN = Pattern.compile(
            "^https?://(?:.+\\.)?streetvoice\\.com/[^/]+/playlists/(\\d+)(?:[/?#].*)?$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern ALBUM_URL_PATTERN = Pattern.compile(
            "^https?://(?:.+\\.)?streetvoice\\.com/[^/]+/songs/album/(\\d+)/?(?:[?#].*)?$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern BROWSE_URL_PATTERN = Pattern.compile(
            "^https?://(?:.+\\.)?streetvoice\\.com/music/browse/(\\d+)/(recommend|all)/(latest|most_play|most_liked)/?(?:[?#].*)?$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern WEEKLY_CHART_URL_PATTERN = Pattern.compile(
            "^https?://(?:.+\\.)?streetvoice\\.com/music/charts/weekly/(\\d+)/(\\d+)/([a-z_]+)/?(?:[?#].*)?$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern REALTIME_CHART_URL_PATTERN = Pattern.compile(
            "^https?://(?:.+\\.)?streetvoice\\.com/music/charts/realtime/([a-z_]+)/?(?:[?#].*)?$",
            Pattern.CASE_INSENSITIVE);

    @Override
    public String getId(final String url) throws ParsingException {
        if (url == null || url.isBlank()) {
            throw new ParsingException("Invalid StreetVoice playlist URL: " + url);
        }
        final String value = url.trim();
        final Matcher weekly = WEEKLY_CHART_URL_PATTERN.matcher(value);
        if (weekly.matches()) {
            return StreetVoiceCharts.channelId(weekly.group(3),
                    Integer.parseInt(weekly.group(1)), Integer.parseInt(weekly.group(2)));
        }
        final Matcher realtime = REALTIME_CHART_URL_PATTERN.matcher(value);
        if (realtime.matches()) {
            return StreetVoiceCharts.realtimeChannelId(realtime.group(1));
        }
        final Matcher browse = BROWSE_URL_PATTERN.matcher(value);
        if (browse.matches()) {
            return "browse/" + browse.group(1) + "/" + browse.group(2) + "/" + browse.group(3);
        }
        final Matcher album = ALBUM_URL_PATTERN.matcher(value);
        if (album.matches()) {
            return "album/" + album.group(1);
        }
        final Matcher playlist = PLAYLIST_URL_PATTERN.matcher(value);
        if (!playlist.matches()) {
            throw new ParsingException("Invalid StreetVoice playlist URL: " + url);
        }
        return playlist.group(1);
    }

    @Override
    public String getUrl(final String id,
                         final List<FilterItem> contentFilter,
                         final List<FilterItem> sortFilter) {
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
        if (id != null && id.startsWith("browse/")) {
            final String[] parts = id.split("/");
            if (parts.length == 4) {
                return StreetVoiceUtils.BASE_URL + "/music/browse/" + parts[1] + "/" + parts[2]
                        + "/" + parts[3] + "/";
            }
        }
        if (id != null && id.startsWith("album/")) {
            return StreetVoiceUtils.BASE_URL + "/-/albums/" + id.substring("album/".length())
                    + "/";
        }
        return StreetVoiceUtils.BASE_URL + "/-/playlists/" + id + "/";
    }

    @Override
    public boolean onAcceptUrl(final String url) {
        if (url == null || url.isBlank()) {
            return false;
        }
        final String value = url.trim();
        return PLAYLIST_URL_PATTERN.matcher(value).matches()
                || ALBUM_URL_PATTERN.matcher(value).matches()
                || BROWSE_URL_PATTERN.matcher(value).matches()
                || WEEKLY_CHART_URL_PATTERN.matcher(value).matches()
                || REALTIME_CHART_URL_PATTERN.matcher(value).matches();
    }

    @Override
    public ListLinkHandler fromUrl(final String url, final String baseUrl) throws ParsingException {
        if (url == null) {
            throw new IllegalArgumentException("URL cannot be null");
        }
        final String polishedUrl = Utils.followGoogleRedirectIfNeeded(url.trim());
        if (!acceptUrl(polishedUrl)) {
            throw new ParsingException("URL not accepted: " + url);
        }
        return new ListLinkHandler(new LinkHandler(polishedUrl, polishedUrl, getId(polishedUrl)));
    }
}
