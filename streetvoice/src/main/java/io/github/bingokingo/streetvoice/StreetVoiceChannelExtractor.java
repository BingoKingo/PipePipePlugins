package io.github.bingokingo.streetvoice;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.channel.ChannelExtractor;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler;
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class StreetVoiceChannelExtractor extends ChannelExtractor {
    private static final int PAGE_SIZE = 30;

    private JsonObject user = new JsonObject();
    private final boolean category;
    private final int categoryId;
    private final String categoryScope;
    private final boolean chart;
    private final String chartSlug;
    private final int chartYear;
    private final int chartWeek;
    private final boolean chartRealtime;
    private final boolean playlistSection;
    private final String playlistSectionId;
    private final boolean albumsLatest;
    private final boolean discoverGenres;
    private final boolean chartIndex;
    private final String chartIndexSlug;
    private Document sectionDocument;
    private Document headerDocument;
    private String bannerUrl = "";
    private JsonObject albumsBody = new JsonObject();

    public StreetVoiceChannelExtractor(final StreamingService service,
                                       final ListLinkHandler linkHandler) {
        super(service, linkHandler);
        String id = "";
        try {
            id = getId();
        } catch (final ParsingException ignored) {
            id = "";
        }
        category = id != null && id.startsWith("category/");
        categoryId = category ? StreetVoiceCategories.parseChannelId(id) : 0;
        categoryScope = category ? StreetVoiceCategories.parseScope(id) : "recommend";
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
        playlistSection = id != null && id.startsWith("playlist-section/");
        playlistSectionId = playlistSection
                ? StreetVoicePlaylistSections.parseChannelId(id) : "";
        albumsLatest = "albums/latest".equals(id);
        discoverGenres = "discover/genres".equals(id);
        chartIndex = id != null && id.startsWith("chart-index/");
        chartIndexSlug = chartIndex ? id.substring("chart-index/".length()) : "";
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        if (isPlaylistSection()) {
            final Response sectionResponse = downloader.get(sectionPageUrl(1), Map.of(),
                    getExtractorLocalization());
            checkSuccessfulResponse(sectionResponse, "playlist section");
            sectionDocument = Jsoup.parse(sectionResponse.responseBody());
            return;
        }
        if (isAlbumsLatest()) {
            final Response albumsResponse = downloader.get(albumsApiUrl(0), Map.of(),
                    getExtractorLocalization());
            checkSuccessfulResponse(albumsResponse, "albums");
            albumsBody = JsonUtils.toJsonObject(albumsResponse.responseBody());
            return;
        }
        if (isDiscoverGenres()) {
            final PlaylistInfoItem first = genrePlaylistItem(
                    StreetVoiceDiscover.GENRE_PLAYLISTS.get(0));
            bannerUrl = first == null ? "" : emptyIfNull(first.getThumbnailUrl());
            return;
        }
        if (isChartIndex()) {
            final String firstUrl = "ai_generated".equals(chartIndexSlug)
                    ? StreetVoiceCharts.realtimeUrl(chartIndexSlug)
                    : StreetVoiceCharts.latestWeeklyUrl(chartIndexSlug);
            final Response headerResponse = downloader.get(firstUrl, Map.of(),
                    getExtractorLocalization());
            checkSuccessfulResponse(headerResponse, "chart");
            headerDocument = Jsoup.parse(headerResponse.responseBody());
            final List<StreamInfoItem> songs = StreetVoiceBrowseParser.parseSongs(headerDocument,
                    getServiceId());
            bannerUrl = songs.isEmpty() ? "" : emptyIfNull(songs.get(0).getThumbnailUrl());
            return;
        }
        if (isCategory() || isChart()) {
            final String firstUrl = isCategory() ? categoryPageUrl(1) : chartUrl();
            final Response headerResponse = downloader.get(firstUrl, Map.of(),
                    getExtractorLocalization());
            checkSuccessfulResponse(headerResponse, "channel");
            headerDocument = Jsoup.parse(headerResponse.responseBody());
            final List<StreamInfoItem> songs = StreetVoiceBrowseParser.parseSongs(headerDocument,
                    getServiceId());
            bannerUrl = songs.isEmpty() ? "" : emptyIfNull(songs.get(0).getThumbnailUrl());
            return;
        }
        final Response response = downloader.get(userApiUrl(), Map.of(), getExtractorLocalization());
        checkSuccessfulResponse(response, "channel");
        final JsonObject body = JsonUtils.toJsonObject(response.responseBody());
        final String bodyError = StreetVoiceUtils.bodyErrorMessage(body);
        if (bodyError != null) {
            throw new ContentNotAvailableException("StreetVoice channel failed: " + bodyError);
        }
        user = body;
    }

    @Nonnull
    @Override
    public String getName() throws ParsingException {
        if (isDiscoverGenres()) {
            return "推薦歌單";
        }
        if (isAlbumsLatest()) {
            return "推薦專輯";
        }
        if (isChartIndex()) {
            return StreetVoiceCharts.nameForSlug(chartIndexSlug);
        }
        if (isPlaylistSection()) {
            return StreetVoicePlaylistSections.name(playlistSectionId);
        }
        if (isCategory()) {
            return StreetVoiceCategories.name(categoryId);
        }
        if (isChart()) {
            return chartRealtime
                    ? StreetVoiceCharts.nameForSlug(chartSlug) + " 即時排行"
                    : StreetVoiceCharts.nameForSlug(chartSlug) + " "
                            + StreetVoiceCharts.weekLabel(chartYear, chartWeek);
        }
        final JsonObject profile = profile();
        final String nickname = StreetVoiceUtils.stringOrEmpty(profile, "nickname").trim();
        if (!nickname.isEmpty()) {
            return nickname;
        }
        final String username = StreetVoiceUtils.stringOrEmpty(user, "username").trim();
        if (!username.isEmpty()) {
            return username;
        }
        return getId();
    }

    @Nonnull
    @Override
    public String getAvatarUrl() {
        if (isDiscoverGenres()) {
            return bannerUrl;
        }
        if (isAlbumsLatest()) {
            return firstAlbumImage();
        }
        if (isPlaylistSection()) {
            return sectionCoverUrl();
        }
        if (isCategory() || isChart() || isChartIndex()) {
            return bannerUrl;
        }
        return StreetVoiceUtils.stringOrEmpty(profile(), "image").trim();
    }

    @Nonnull
    @Override
    public String getBannerUrl() {
        if (isDiscoverGenres()) {
            return bannerUrl;
        }
        if (isAlbumsLatest()) {
            return firstAlbumImage();
        }
        if (isPlaylistSection()) {
            return sectionCoverUrl();
        }
        if (isCategory() || isChart() || isChartIndex()) {
            return bannerUrl;
        }
        return StreetVoiceUtils.stringOrEmpty(profile(), "cover_image").trim();
    }

    @Override
    public long getSubscriberCount() {
        if (isCategory() || isChart() || isPlaylistSection() || isAlbumsLatest()
                || isChartIndex() || isDiscoverGenres()) {
            return UNKNOWN_SUBSCRIBER_COUNT;
        }
        return StreetVoiceUtils.longOrDefault(
                profile(), "follower_count", UNKNOWN_SUBSCRIBER_COUNT);
    }

    @Nonnull
    @Override
    public String getDescription() {
        if (isPlaylistSection()) {
            return StreetVoicePlaylistSections.description(playlistSectionId);
        }
        if (isCategory() || isChart() || isAlbumsLatest() || isChartIndex()
                || isDiscoverGenres()) {
            return "";
        }
        return StreetVoiceUtils.stringOrEmpty(profile(), "introduction");
    }

    @Override
    public boolean isVerified() {
        if (isCategory() || isChart() || isPlaylistSection() || isAlbumsLatest()
                || isChartIndex() || isDiscoverGenres()) {
            return false;
        }
        return StreetVoiceUtils.booleanOrDefault(user, "is_accredited", false);
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getInitialPage()
            throws IOException, ExtractionException {
        if (isAlbumsLatest()) {
            return getPage(new Page(albumsApiUrl(0), "0"));
        }
        if (isDiscoverGenres()) {
            return discoverGenresPage();
        }
        if (isChartIndex()) {
            return chartIndexWeeksPage(0);
        }
        if (isPlaylistSection()) {
            return getPage(new Page(sectionPageUrl(1), "1"));
        }
        if (isCategory()) {
            return getPage(new Page(categoryPageUrl(1), "1"));
        }
        if (isChart()) {
            return getPage(new Page(chartUrl(), "1"));
        }
        final InfoItemsPage<StreamInfoItem> songsPage = getPage(new Page(userSongsUrl()));
        final List<PlaylistInfoItem> albums = fetchUserAlbums();
        if (albums.isEmpty()) {
            return songsPage;
        }
        final List<InfoItem> combined = new ArrayList<>();
        combined.addAll(albums);
        combined.addAll(songsPage.getItems());
        return (InfoItemsPage<StreamInfoItem>) (InfoItemsPage<?>) new InfoItemsPage<>(
                combined, songsPage.getNextPage(), songsPage.getErrors());
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getPage(@Nonnull final Page page)
            throws IOException, ExtractionException {
        final String pageUrl = page.getUrl();
        if (pageUrl == null || pageUrl.isBlank()) {
            throw new ParsingException("Channel page does not contain a URL");
        }
        if (isAlbumsLatest()) {
            return albumsPage(page);
        }
        if (isDiscoverGenres()) {
            return discoverGenresPage();
        }
        if (isChartIndex()) {
            return chartIndexWeeksPage(parseOffset(page.getId()));
        }
        if (isPlaylistSection()) {
            return playlistSectionPage(page);
        }
        if (isCategory()) {
            return categoryPage(page);
        }
        if (isChart()) {
            return chartPage(page);
        }
        final Response response = getDownloader().get(pageUrl, Map.of(), getExtractorLocalization());
        checkSuccessfulResponse(response, "channel songs");
        final JsonObject body = JsonUtils.toJsonObject(response.responseBody());
        final String bodyError = StreetVoiceUtils.bodyErrorMessage(body);
        if (bodyError != null) {
            throw new ContentNotAvailableException("StreetVoice channel songs failed: " + bodyError);
        }

        final List<StreamInfoItem> items = new ArrayList<>();
        final JsonArray results = body.getArray("results");
        if (results != null) {
            for (final Object result : results) {
                if (result instanceof JsonObject) {
                    final JsonObject song = (JsonObject) result;
                    if ("song".equals(StreetVoiceUtils.stringOrEmpty(song, "type"))
                            || !song.has("type")) {
                        final StreamInfoItem item = StreetVoiceSongInfoItems.fromJson(song,
                                getServiceId());
                        if (item != null) {
                            items.add(item);
                        }
                    }
                }
            }
        }

        final String nextPage = safeNextPageUrl(body.getString("next", ""));
        return new InfoItemsPage<>(items, nextPage == null ? null : new Page(nextPage), List.of());
    }

    private static final Pattern PLAYLIST_LINK_PATTERN = Pattern.compile("/playlists/(\\d+)/?");
    private static final Pattern STREAM_COUNT_PATTERN = Pattern.compile("(\\d+)\\s*首歌曲");

    private boolean isPlaylistSection() {
        return playlistSection;
    }

    private String sectionPageUrl(final int pageNumber) {
        final String baseUrl = StreetVoicePlaylistSections.url(playlistSectionId);
        return pageNumber <= 1 ? baseUrl : baseUrl + "?page=" + pageNumber;
    }

    private String sectionCoverUrl() {
        if (sectionDocument == null) {
            return "";
        }
        final Element cover = sectionDocument.selectFirst("img.blur-cover");
        if (cover == null) {
            return "";
        }
        final String src = cover.hasAttr("src") ? cover.attr("src") : cover.absUrl("src");
        return src == null ? "" : src.trim();
    }

    @SuppressWarnings("unchecked")
    private InfoItemsPage<StreamInfoItem> playlistSectionPage(@Nonnull final Page page)
            throws IOException, ExtractionException {
        final int pageNumber = parsePageNumber(page.getId());
        Document document = sectionDocument;
        if (pageNumber != 1 || document == null) {
            final String pageUrl = page.getUrl();
            final Response response = getDownloader().get(pageUrl, Map.of(),
                    getExtractorLocalization());
            checkSuccessfulResponse(response, "playlist section");
            document = Jsoup.parse(response.responseBody());
        }
        final List<PlaylistInfoItem> playlists = parsePlaylistCards(document);
        final Page nextPage = playlists.isEmpty() ? null
                : new Page(sectionPageUrl(pageNumber + 1), String.valueOf(pageNumber + 1));
        return (InfoItemsPage<StreamInfoItem>) (InfoItemsPage<?>) new InfoItemsPage<>(
                playlists, nextPage, List.of());
    }

    private List<PlaylistInfoItem> parsePlaylistCards(@Nullable final Document document) {
        final List<PlaylistInfoItem> items = new ArrayList<>();
        if (document == null) {
            return items;
        }
        for (final Element card : document.select(".item_box .work-item")) {
            final Element link = findPlaylistLink(card);
            if (link == null) {
                continue;
            }
            final String href = resolveUrl(link.hasAttr("href") ? link.attr("href")
                    : link.absUrl("href"));
            final Element titleElement = card.selectFirst("h3 a");
            String name = titleElement == null ? "" : collapseWhitespace(titleElement.text());
            if (name.isEmpty()) {
                final Element img = card.selectFirst("img");
                name = img == null ? "" : collapseWhitespace(img.attr("alt"));
            }
            if (href.isEmpty() || name.isEmpty()) {
                continue;
            }
            final PlaylistInfoItem item = new PlaylistInfoItem(getServiceId(), href, name);
            final Element image = card.selectFirst("img");
            String thumb = "";
            if (image != null) {
                thumb = resolveUrl(image.hasAttr("src") ? image.attr("src")
                        : image.absUrl("src"));
            }
            item.setThumbnailUrl(thumb);
            final Element uploader = card.selectFirst("h4 a");
            if (uploader != null) {
                item.setUploaderName(collapseWhitespace(uploader.text()));
                final String uploaderUrl = resolveUrl(uploader.hasAttr("href")
                        ? uploader.attr("href") : uploader.absUrl("href"));
                if (!uploaderUrl.isEmpty()) {
                    item.setUploaderUrl(uploaderUrl);
                }
            }
            final Matcher countMatcher = STREAM_COUNT_PATTERN.matcher(card.text());
            if (countMatcher.find()) {
                try {
                    item.setStreamCount(Long.parseLong(countMatcher.group(1)));
                } catch (final NumberFormatException ignored) {
                    item.setStreamCount(-1);
                }
            }
            items.add(item);
        }
        return items;
    }

    @Nullable
    private static Element findPlaylistLink(@Nonnull final Element card) {
        for (final Element link : card.select("a[href*=\"/playlists/\"]")) {
            if (PLAYLIST_LINK_PATTERN.matcher(link.attr("href")).find()) {
                return link;
            }
        }
        return null;
    }

    private static String resolveUrl(@Nullable final String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        final String trimmed = value.trim();
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            return trimmed;
        }
        return StreetVoiceUtils.BASE_URL + (trimmed.startsWith("/") ? trimmed : "/" + trimmed);
    }

    private static String collapseWhitespace(@Nullable final String value) {
        if (value == null) {
            return "";
        }
        return value.replaceAll("\\s+", " ").trim();
    }

    private boolean isAlbumsLatest() {
        return albumsLatest;
    }

    private String albumsApiUrl(final int offset) {
        return StreetVoiceUtils.API_URL + "/album/?limit=20&offset=" + Math.max(0, offset);
    }

    private String firstAlbumImage() {
        final JsonArray results = albumsBody.getArray("results");
        if (results == null || results.isEmpty()) {
            return "";
        }
        final Object first = results.getObject(0);
        if (!(first instanceof JsonObject)) {
            return "";
        }
        return StreetVoiceUtils.stringOrEmpty((JsonObject) first, "image").trim();
    }

    @SuppressWarnings("unchecked")
    private InfoItemsPage<StreamInfoItem> albumsPage(@Nonnull final Page page)
            throws IOException, ExtractionException {
        final int offset = parseOffset(page.getId());
        final String pageUrl = page.getUrl();
        final Response response = getDownloader().get(pageUrl, Map.of(),
                getExtractorLocalization());
        checkSuccessfulResponse(response, "albums");
        final JsonObject body = JsonUtils.toJsonObject(response.responseBody());
        albumsBody = body;
        final List<PlaylistInfoItem> items = new ArrayList<>();
        final JsonArray results = body.getArray("results");
        if (results != null) {
            for (final Object value : results) {
                if (value instanceof JsonObject) {
                    final PlaylistInfoItem item = albumPlaylistItem((JsonObject) value);
                    if (item != null) {
                        items.add(item);
                    }
                }
            }
        }
        final String nextUrl = safeAlbumListNextUrl(body.getString("next", ""));
        final Page nextPage = nextUrl == null ? null
                : new Page(nextUrl, String.valueOf(offset + 20));
        return (InfoItemsPage<StreamInfoItem>) (InfoItemsPage<?>) new InfoItemsPage<>(
                new ArrayList<InfoItem>(items), nextPage, List.of());
    }

    private List<PlaylistInfoItem> fetchUserAlbums() {
        final List<PlaylistInfoItem> albums = new ArrayList<>();
        try {
            final String url = StreetVoiceUtils.API_URL + "/user/"
                    + StreetVoiceUtils.encodePathSegment(getId()) + "/albums/?limit=10";
            final Response response = getDownloader().get(url, Map.of(),
                    getExtractorLocalization());
            if (response == null || response.responseCode() < 200
                    || response.responseCode() >= 300) {
                return albums;
            }
            final JsonObject body = JsonUtils.toJsonObject(response.responseBody());
            final JsonArray results = body.getArray("results");
            if (results == null) {
                return albums;
            }
            for (final Object value : results) {
                if (value instanceof JsonObject) {
                    final PlaylistInfoItem item = albumPlaylistItem((JsonObject) value);
                    if (item != null) {
                        albums.add(item);
                    }
                }
            }
        } catch (final Exception ignored) {
            return albums;
        }
        return albums;
    }

    @Nullable
    private PlaylistInfoItem albumPlaylistItem(@Nonnull final JsonObject album) {
        final long albumId = StreetVoiceUtils.longOrDefault(album, "id", -1L);
        final String name = StreetVoiceUtils.stringOrEmpty(album, "name").trim();
        final JsonObject user = StreetVoiceUtils.objectOrNull(album, "user");
        final String username = StreetVoiceUtils.stringOrEmpty(user, "username").trim();
        if (albumId < 0 || name.isEmpty() || username.isEmpty()) {
            return null;
        }
        final String url = StreetVoiceUtils.BASE_URL + "/"
                + StreetVoiceUtils.encodePathSegment(username) + "/songs/album/" + albumId + "/";
        final PlaylistInfoItem item = new PlaylistInfoItem(getServiceId(), url, name);
        final String thumb = StreetVoiceUtils.stringOrEmpty(album, "image").trim();
        if (!thumb.isEmpty()) {
            item.setThumbnailUrl(thumb);
        }
        item.setUploaderName(StreetVoiceUtils.uploaderName(album));
        final String uploaderUrl = StreetVoiceUtils.uploaderUrl(album);
        if (!uploaderUrl.isEmpty()) {
            item.setUploaderUrl(uploaderUrl);
        }
        item.setStreamCount(StreetVoiceUtils.longOrDefault(album, "songs_count", -1L));
        return item;
    }

    private static int parseOffset(@Nullable final String value) {
        if (value == null || value.isBlank()) {
            return 0;
        }
        try {
            return Math.max(0, Integer.parseInt(value.trim()));
        } catch (final NumberFormatException e) {
            return 0;
        }
    }

    private static String emptyIfNull(@Nullable final String value) {
        return value == null ? "" : value;
    }

    @Nullable
    private static String safeAlbumListNextUrl(@Nullable final String value) {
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
            if (!path.startsWith("/api/v4/album")) {
                return null;
            }
            return value.trim();
        } catch (final IllegalArgumentException e) {
            return null;
        }
    }

    private boolean isDiscoverGenres() {
        return discoverGenres;
    }

    @SuppressWarnings("unchecked")
    private InfoItemsPage<StreamInfoItem> discoverGenresPage() {
        final List<PlaylistInfoItem> playlists = new ArrayList<>();
        for (final StreetVoiceDiscover.GenrePlaylist genre
                : StreetVoiceDiscover.GENRE_PLAYLISTS) {
            final PlaylistInfoItem item = genrePlaylistItem(genre);
            if (item != null) {
                playlists.add(item);
            }
        }
        return (InfoItemsPage<StreamInfoItem>) (InfoItemsPage<?>) new InfoItemsPage<>(
                new ArrayList<InfoItem>(playlists), null, List.of());
    }

    @Nullable
    private PlaylistInfoItem genrePlaylistItem(
            @Nonnull final StreetVoiceDiscover.GenrePlaylist genre) {
        final PlaylistInfoItem item = new PlaylistInfoItem(getServiceId(), genre.url, genre.name);
        item.setUploaderName("SV 音樂");
        item.setStreamCount(-1);
        try {
            final String apiUrl = StreetVoiceUtils.API_URL + "/playlist/" + genre.id + "/";
            final Response response = getDownloader().get(apiUrl, Map.of(),
                    getExtractorLocalization());
            if (response == null || response.responseCode() < 200
                    || response.responseCode() >= 300) {
                return item;
            }
            final JsonObject body = JsonUtils.toJsonObject(response.responseBody());
            final String thumb = StreetVoiceUtils.stringOrEmpty(body, "image").trim();
            if (!thumb.isEmpty()) {
                item.setThumbnailUrl(thumb);
            }
            final String uploader = StreetVoiceUtils.uploaderName(body);
            if (!uploader.isEmpty()) {
                item.setUploaderName(uploader);
            }
            final String uploaderUrl = StreetVoiceUtils.uploaderUrl(body);
            if (!uploaderUrl.isEmpty()) {
                item.setUploaderUrl(uploaderUrl);
            }
            item.setStreamCount(StreetVoiceUtils.longOrDefault(body, "songs_count", -1L));
        } catch (final Exception ignored) {
            return item;
        }
        return item;
    }

    private boolean isChartIndex() {
        return chartIndex;
    }

    @SuppressWarnings("unchecked")
    private InfoItemsPage<StreamInfoItem> chartIndexWeeksPage(final int offset)
            throws ExtractionException {
        final List<InfoItem> items = new ArrayList<>();
        Page nextPage = null;
        if ("ai_generated".equals(chartIndexSlug)) {
            final String url = StreetVoiceCharts.realtimeUrl(chartIndexSlug);
            final List<StreamInfoItem> songs = fetchSongs(url);
            final PlaylistInfoItem item = new PlaylistInfoItem(getServiceId(), url,
                    "AI生成 即時排行");
            if (!songs.isEmpty() && songs.get(0).getThumbnailUrl() != null) {
                item.setThumbnailUrl(songs.get(0).getThumbnailUrl());
            }
            item.setUploaderName("StreetVoice");
            item.setStreamCount(songs.size());
            items.add(item);
        } else {
            for (final StreetVoiceCharts.WeekEntry entry
                    : StreetVoiceCharts.weeks(chartIndexSlug, offset)) {
                final List<StreamInfoItem> songs = fetchSongs(entry.url);
                final PlaylistInfoItem item = new PlaylistInfoItem(getServiceId(), entry.url,
                        StreetVoiceCharts.nameForSlug(chartIndexSlug) + " " + entry.label);
                if (!songs.isEmpty() && songs.get(0).getThumbnailUrl() != null) {
                    item.setThumbnailUrl(songs.get(0).getThumbnailUrl());
                }
                item.setUploaderName("StreetVoice");
                item.setStreamCount(songs.size());
                items.add(item);
            }
            if (StreetVoiceCharts.hasMoreWeeks(offset)) {
                try {
                    nextPage = new Page(getUrl(),
                            String.valueOf(offset + StreetVoiceCharts.PAGE_SIZE));
                } catch (final ParsingException ignored) {
                    nextPage = null;
                }
            }
        }
        return (InfoItemsPage<StreamInfoItem>) (InfoItemsPage<?>) new InfoItemsPage<>(
                items, nextPage, List.of());
    }

    private List<StreamInfoItem> fetchSongs(final String url) {
        try {
            final Response response = getDownloader().get(url, Map.of(),
                    getExtractorLocalization());
            if (response == null || response.responseCode() < 200
                    || response.responseCode() >= 300) {
                return List.of();
            }
            final Document document = Jsoup.parse(response.responseBody());
            return StreetVoiceBrowseParser.parseSongs(document, getServiceId());
        } catch (final Exception ignored) {
            return List.of();
        }
    }

    private boolean isChart() {
        return chart;
    }

    private String chartUrl() {
        return chartRealtime
                ? StreetVoiceCharts.realtimeUrl(chartSlug)
                : StreetVoiceCharts.weeklyUrl(chartSlug, chartYear, chartWeek);
    }

    private InfoItemsPage<StreamInfoItem> chartPage(@Nonnull final Page page)
            throws IOException, ExtractionException {
        final Document document;
        if (parsePageNumber(page.getId()) == 1 && headerDocument != null) {
            document = headerDocument;
        } else {
            final String pageUrl = page.getUrl();
            final Response response = getDownloader().get(pageUrl, Map.of(),
                    getExtractorLocalization());
            checkSuccessfulResponse(response, "chart songs");
            document = Jsoup.parse(response.responseBody());
        }
        final List<StreamInfoItem> items = StreetVoiceBrowseParser.parseSongs(document,
                getServiceId());
        return new InfoItemsPage<>(items, null, List.of());
    }

    private boolean isCategory() {
        return category;
    }

    private String categoryPageUrl(final int pageNumber) {
        final String baseUrl = StreetVoiceCategories.url(categoryId, categoryScope);
        return pageNumber <= 1 ? baseUrl : baseUrl + "?page=" + pageNumber;
    }

    private InfoItemsPage<StreamInfoItem> categoryPage(@Nonnull final Page page)
            throws IOException, ExtractionException {
        final Document document;
        if (parsePageNumber(page.getId()) == 1 && headerDocument != null) {
            document = headerDocument;
        } else {
            final String pageUrl = page.getUrl();
            final Response response = getDownloader().get(pageUrl, Map.of(),
                    getExtractorLocalization());
            checkSuccessfulResponse(response, "category songs");
            document = Jsoup.parse(response.responseBody());
        }
        final List<StreamInfoItem> items = StreetVoiceBrowseParser.parseSongs(document,
                getServiceId());
        final int pageNumber = parsePageNumber(page.getId());
        final Page nextPage = items.isEmpty() ? null
                : new Page(categoryPageUrl(pageNumber + 1), String.valueOf(pageNumber + 1));
        return new InfoItemsPage<>(items, nextPage, List.of());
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

    private JsonObject profile() {
        final Object value = user.get("profile");
        if (value instanceof JsonObject) {
            return (JsonObject) value;
        }
        return new JsonObject();
    }

    private String userApiUrl() throws ParsingException {
        return StreetVoiceUtils.API_URL + "/user/" + StreetVoiceUtils.encodePathSegment(getId())
                + "/";
    }

    private String userSongsUrl() throws ParsingException {
        return userApiUrl() + "songs/?limit=" + PAGE_SIZE;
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
            if (!path.startsWith("/api/v4/user/") || !path.endsWith("/songs/")) {
                return null;
            }
            return value.trim();
        } catch (final IllegalArgumentException e) {
            return null;
        }
    }
}
