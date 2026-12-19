package io.github.bingokingo.streetvoice;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;

import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler;
import org.schabi.newpipe.extractor.playlist.PlaylistExtractor;
import org.schabi.newpipe.extractor.playlist.PlaylistInfo;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.utils.JsonUtils;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class StreetVoicePlaylistExtractor extends PlaylistExtractor {
    private static final int PAGE_SIZE = 30;

    private JsonObject playlist = new JsonObject();
    private final boolean album;
    private final String albumId;
    private final boolean browse;
    private final int browseCategory;
    private final String browseScope;
    private final String browseSort;
    private final boolean chart;
    private final String chartSlug;
    private final int chartYear;
    private final int chartWeek;
    private final boolean chartRealtime;
    private Document htmlDocument;
    private List<StreamInfoItem> htmlSongs = List.of();

    public StreetVoicePlaylistExtractor(final StreamingService service,
                                        final ListLinkHandler linkHandler) {
        super(service, linkHandler);
        String id = "";
        try {
            id = getId();
        } catch (final ParsingException ignored) {
            id = "";
        }
        album = id != null && id.startsWith("album/");
        albumId = album ? id.substring("album/".length()) : "";
        browse = id != null && id.startsWith("browse/");
        int category = 0;
        String scope = "recommend";
        String sort = "latest";
        if (browse) {
            final String[] parts = id.split("/");
            if (parts.length == 4) {
                try {
                    category = Integer.parseInt(parts[1]);
                } catch (final NumberFormatException ignored) {
                    category = 0;
                }
                scope = parts[2];
                sort = parts[3];
            }
        }
        browseCategory = category;
        browseScope = scope;
        browseSort = sort;
        chart = id != null && id.startsWith("chart/");
        String slug = "";
        int year = 0;
        int week = 0;
        boolean realtime = false;
        if (chart) {
            final String[] parts = id.split("/");
            if (parts.length == 4) {
                slug = parts[1];
                try {
                    year = Integer.parseInt(parts[2]);
                    week = Integer.parseInt(parts[3]);
                } catch (final NumberFormatException ignored) {
                    year = 0;
                    week = 0;
                }
            } else if (parts.length == 3 && "realtime".equals(parts[2])) {
                slug = parts[1];
                realtime = true;
            }
        }
        chartSlug = slug;
        chartYear = year;
        chartWeek = week;
        chartRealtime = realtime;
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        if (isHtml()) {
            final String url = browse ? browseUrl(1) : chartUrl();
            final Response response = downloader.get(url, Map.of(), getExtractorLocalization());
            checkSuccessfulResponse(response, "playlist");
            htmlDocument = Jsoup.parse(response.responseBody());
            htmlSongs = StreetVoiceBrowseParser.parseSongs(htmlDocument, getServiceId());
            return;
        }
        final Response response = downloader.get(playlistApiUrl(), Map.of(), getExtractorLocalization());
        checkSuccessfulResponse(response, "playlist");
        final JsonObject body = JsonUtils.toJsonObject(response.responseBody());
        final String bodyError = StreetVoiceUtils.bodyErrorMessage(body);
        if (bodyError != null) {
            throw new ContentNotAvailableException("StreetVoice playlist failed: " + bodyError);
        }
        playlist = body;
    }

    @Nonnull
    @Override
    public String getName() throws ParsingException {
        if (browse) {
            return StreetVoiceCategories.name(browseCategory);
        }
        if (chart) {
            return chartRealtime
                    ? StreetVoiceCharts.nameForSlug(chartSlug) + " 即時排行"
                    : StreetVoiceCharts.nameForSlug(chartSlug) + " "
                            + StreetVoiceCharts.weekLabel(chartYear, chartWeek);
        }
        final String name = StreetVoiceUtils.stringOrEmpty(playlist, "name").trim();
        return name.isEmpty() ? getId() : name;
    }

    @Nonnull
    @Override
    public String getThumbnailUrl() {
        if (isHtml()) {
            return htmlSongs.isEmpty() ? "" : emptyIfNull(htmlSongs.get(0).getThumbnailUrl());
        }
        return StreetVoiceUtils.stringOrEmpty(playlist, "image").trim();
    }

    @Nonnull
    @Override
    public String getUploaderUrl() {
        if (isHtml()) {
            return StreetVoiceUtils.BASE_URL + "/";
        }
        return StreetVoiceUtils.uploaderUrl(playlist);
    }

    @Nonnull
    @Override
    public String getUploaderName() {
        if (isHtml()) {
            return "StreetVoice";
        }
        return StreetVoiceUtils.uploaderName(playlist);
    }

    @Nonnull
    @Override
    public String getUploaderAvatarUrl() {
        if (isHtml()) {
            return "";
        }
        return StreetVoiceUtils.uploaderAvatarUrl(playlist);
    }

    @Override
    public boolean isUploaderVerified() {
        if (isHtml()) {
            return false;
        }
        final JsonObject user = StreetVoiceUtils.objectOrNull(playlist, "user");
        return StreetVoiceUtils.booleanOrDefault(user, "is_accredited", false);
    }

    @Override
    public long getStreamCount() {
        if (browse) {
            return -1;
        }
        if (chart) {
            return htmlSongs.size();
        }
        final long songsCount = StreetVoiceUtils.longOrDefault(playlist, "songs_count", -1L);
        if (songsCount >= 0) {
            return songsCount;
        }
        return StreetVoiceUtils.longOrDefault(playlist, "count", -1L);
    }

    @Nonnull
    @Override
    public PlaylistInfo.PlaylistType getPlaylistType() {
        return PlaylistInfo.PlaylistType.NORMAL;
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getInitialPage()
            throws IOException, ExtractionException {
        if (browse) {
            return getPage(new Page(browseUrl(1), "1"));
        }
        if (chart) {
            return getPage(new Page(chartUrl(), "1"));
        }
        return getPage(new Page(playlistSongsUrl()));
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getPage(@Nonnull final Page page)
            throws IOException, ExtractionException {
        final String pageUrl = page.getUrl();
        if (pageUrl == null || pageUrl.isBlank()) {
            throw new ParsingException("Playlist page does not contain a URL");
        }
        if (isHtml()) {
            return htmlPage(page);
        }
        final Response response = getDownloader().get(pageUrl, Map.of(), getExtractorLocalization());
        checkSuccessfulResponse(response, "playlist songs");
        final JsonObject body = JsonUtils.toJsonObject(response.responseBody());
        final String bodyError = StreetVoiceUtils.bodyErrorMessage(body);
        if (bodyError != null) {
            throw new ContentNotAvailableException("StreetVoice playlist songs failed: " + bodyError);
        }

        final List<StreamInfoItem> items = new ArrayList<>();
        final JsonArray results = body.getArray("results");
        if (results != null) {
            for (final Object resultValue : results) {
                if (resultValue instanceof JsonObject) {
                    final JsonObject result = (JsonObject) resultValue;
                    JsonObject song = StreetVoiceUtils.objectOrNull(result, "song");
                    if (song == null) {
                        song = result;
                    }
                    final StreamInfoItem item = StreetVoiceSongInfoItems.fromJson(song,
                            getServiceId());
                    if (item != null) {
                        items.add(item);
                    }
                }
            }
        }

        final String nextPage = safeNextPageUrl(body.getString("next", ""));
        return new InfoItemsPage<>(items, nextPage == null ? null : new Page(nextPage), List.of());
    }

    private InfoItemsPage<StreamInfoItem> htmlPage(final Page page)
            throws IOException, ExtractionException {
        final int pageNumber = parsePageNumber(page.getId());
        final List<StreamInfoItem> items;
        if (pageNumber == 1 && htmlDocument != null) {
            items = htmlSongs;
        } else {
            final String pageUrl = page.getUrl();
            final Response response = getDownloader().get(pageUrl, Map.of(),
                    getExtractorLocalization());
            checkSuccessfulResponse(response, "playlist songs");
            final Document document = Jsoup.parse(response.responseBody());
            items = StreetVoiceBrowseParser.parseSongs(document, getServiceId());
        }
        Page nextPage = null;
        if (browse && !items.isEmpty()) {
            nextPage = new Page(browseUrl(pageNumber + 1), String.valueOf(pageNumber + 1));
        }
        return new InfoItemsPage<>(items, nextPage, List.of());
    }

    private boolean isHtml() {
        return browse || chart;
    }

    private String browseUrl(final int pageNumber) {
        final String baseUrl = StreetVoiceUtils.BASE_URL + "/music/browse/" + browseCategory
                + "/" + browseScope + "/" + browseSort + "/";
        return pageNumber <= 1 ? baseUrl : baseUrl + "?page=" + pageNumber;
    }

    private String chartUrl() {
        return chartRealtime
                ? StreetVoiceCharts.realtimeUrl(chartSlug)
                : StreetVoiceCharts.weeklyUrl(chartSlug, chartYear, chartWeek);
    }

    private String playlistApiUrl() throws ParsingException {
        if (album) {
            return StreetVoiceUtils.API_URL + "/album/" + albumId + "/";
        }
        return StreetVoiceUtils.API_URL + "/playlist/" + getId() + "/";
    }

    private String playlistSongsUrl() throws ParsingException {
        return playlistApiUrl() + "songs/?limit=" + PAGE_SIZE;
    }

    private static int parsePageNumber(@Nullable final String value) {
        if (value == null || value.isBlank()) {
            return 1;
        }
        try {
            return Math.max(1, Integer.parseInt(value.trim()));
        } catch (final NumberFormatException e) {
            return 1;
        }
    }

    private static String emptyIfNull(@Nullable final String value) {
        return value == null ? "" : value;
    }

    private static void checkSuccessfulResponse(@Nullable final Response response,
                                                final String context) throws ExtractionException {
        if (response == null || response.responseCode() < 200 || response.responseCode() >= 300) {
            final int responseCode = response == null ? -1 : response.responseCode();
            throw new ContentNotAvailableException("StreetVoice " + context + " failed: HTTP "
                    + responseCode + responseErrorSuffix(response == null ? "" : response.responseBody()));
        }
    }

    private static String responseErrorSuffix(@Nullable final String body) {
        if (body == null || body.isBlank()) {
            return "";
        }
        try {
            final String message = StreetVoiceUtils.bodyErrorMessage(JsonUtils.toJsonObject(body));
            return message == null ? "" : ": " + message;
        } catch (final ParsingException e) {
            return "";
        }
    }

    @Nullable
    private static String safeNextPageUrl(@Nullable final String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            final URI uri = URI.create(value.trim());
            final String scheme = uri.getScheme();
            final String host = uri.getHost();
            final String path = uri.getPath();
            if (scheme == null || host == null || path == null
                    || !"https".equals(scheme.toLowerCase(Locale.ROOT))) {
                return null;
            }
            final String lowerHost = host.toLowerCase(Locale.ROOT);
            if (!"streetvoice.com".equals(lowerHost)
                    && !lowerHost.endsWith(".streetvoice.com")) {
                return null;
            }
            final boolean playlistPath = path.startsWith("/api/v4/playlist/")
                    && path.endsWith("/songs/");
            final boolean albumPath = path.startsWith("/api/v4/album/")
                    && path.endsWith("/songs/");
            if (!playlistPath && !albumPath) {
                return null;
            }
            return value.trim();
        } catch (final IllegalArgumentException e) {
            return null;
        }
    }
}
