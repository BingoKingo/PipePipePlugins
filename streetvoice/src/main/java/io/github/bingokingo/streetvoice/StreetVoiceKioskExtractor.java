package io.github.bingokingo.streetvoice;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.channel.ChannelInfoItemExtractor;
import org.schabi.newpipe.extractor.channel.ChannelInfoItemsCollector;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.kiosk.KioskExtractor;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler;
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.utils.JsonUtils;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class StreetVoiceKioskExtractor extends KioskExtractor<InfoItem> {
    static final List<String> KIOSK_IDS = List.of("Song of the Day", "發現", "Trending", "聽歌單",
            "類型");
    private static final String SONG_OF_THE_DAY = "Song of the Day";
    private static final String DISCOVER = "發現";
    private static final String CATEGORIES = "類型";
    private static final String PLAYLISTS = "聽歌單";

    public StreetVoiceKioskExtractor(final StreamingService service,
                                     final ListLinkHandler linkHandler,
                                     final String kioskId) {
        super(service, linkHandler, kioskId);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader) {
    }

    @Nonnull
    @Override
    public String getName() {
        return getId();
    }

    @Nonnull
    @Override
    public InfoItemsPage<InfoItem> getInitialPage()
            throws IOException, ExtractionException {
        if (CATEGORIES.equals(getId())) {
            return categoriesPage();
        }
        if (SONG_OF_THE_DAY.equals(getId())) {
            return songOfTheDayPage(0);
        }
        if (DISCOVER.equals(getId())) {
            return discoverPage();
        }
        if (PLAYLISTS.equals(getId())) {
            return playlistSectionsPage();
        }
        return trendingPage();
    }

    @Nonnull
    @Override
    public InfoItemsPage<InfoItem> getPage(@Nonnull final Page page)
            throws IOException, ExtractionException {
        if (CATEGORIES.equals(getId())) {
            return categoriesPage();
        }
        if (SONG_OF_THE_DAY.equals(getId())) {
            return songOfTheDayPage(parseOffset(page.getId(), 1));
        }
        if (DISCOVER.equals(getId())) {
            return discoverPage();
        }
        if (PLAYLISTS.equals(getId())) {
            return playlistSectionsPage();
        }
        return trendingPage();
    }

    private InfoItemsPage<InfoItem> categoriesPage() {
        final ChannelInfoItemsCollector collector = new ChannelInfoItemsCollector(getServiceId());
        for (final int id : StreetVoiceCategories.IDS) {
            final String url = StreetVoiceCategories.url(id);
            collector.commit(new CategoryInfoItemExtractor(
                    StreetVoiceCategories.name(id), url, firstThumbnail(url)));
        }
        final List<InfoItem> items = new ArrayList<>();
        items.addAll(collector.getItems());
        return new InfoItemsPage<>(items, null, collector.getErrors());
    }

    private InfoItemsPage<InfoItem> playlistSectionsPage() {
        final ChannelInfoItemsCollector collector = new ChannelInfoItemsCollector(getServiceId());
        for (final String sectionId : StreetVoicePlaylistSections.IDS) {
            final String url = StreetVoicePlaylistSections.url(sectionId);
            collector.commit(new CategoryInfoItemExtractor(
                    StreetVoicePlaylistSections.name(sectionId), url, sectionCover(url)));
        }
        final List<InfoItem> items = new ArrayList<>();
        items.addAll(collector.getItems());
        return new InfoItemsPage<>(items, null, collector.getErrors());
    }

    @Nullable
    private String sectionCover(final String url) {
        try {
            final Response response = getDownloader().get(url, Map.of(),
                    getExtractorLocalization());
            if (response == null || response.responseCode() < 200
                    || response.responseCode() >= 300) {
                return null;
            }
            final Document document = Jsoup.parse(response.responseBody());
            final Element cover = document.selectFirst("img.blur-cover");
            if (cover != null) {
                final String src = cover.hasAttr("src") ? cover.attr("src") : cover.absUrl("src");
                if (src != null && !src.isBlank()) {
                    return src;
                }
            }
            final Element firstImage = document.selectFirst(".item_box .work-item img");
            if (firstImage == null) {
                return null;
            }
            final String src = firstImage.hasAttr("src") ? firstImage.attr("src")
                    : firstImage.absUrl("src");
            return src == null || src.isBlank() ? null : src;
        } catch (final Exception ignored) {
            return null;
        }
    }

    private InfoItemsPage<InfoItem> trendingPage() {
        final ChannelInfoItemsCollector collector = new ChannelInfoItemsCollector(getServiceId());
        for (final String slug : StreetVoiceCharts.CHART_SLUGS) {
            final String landingUrl = StreetVoiceCharts.landingUrl(slug);
            final String coverUrl = "ai_generated".equals(slug)
                    ? StreetVoiceCharts.realtimeUrl(slug)
                    : StreetVoiceCharts.latestWeeklyUrl(slug);
            collector.commit(new CategoryInfoItemExtractor(
                    StreetVoiceCharts.nameForSlug(slug), landingUrl, firstThumbnail(coverUrl)));
        }
        final List<InfoItem> items = new ArrayList<>();
        items.addAll(collector.getItems());
        return new InfoItemsPage<>(items, null, collector.getErrors());
    }

    private InfoItemsPage<InfoItem> discoverPage() {
        final List<InfoItem> items = new ArrayList<>();
        final ChannelInfoItemsCollector recommendedCollector = new ChannelInfoItemsCollector(
                getServiceId());
        for (final String scope : List.of("recommend", "all")) {
            for (final int id : StreetVoiceCategories.IDS) {
                final String url = StreetVoiceCategories.url(id, scope);
                final String name = "all".equals(scope)
                        ? "所有音樂｜" + StreetVoiceCategories.name(id)
                        : "街聲推薦｜" + StreetVoiceCategories.name(id);
                recommendedCollector.commit(new CategoryInfoItemExtractor(name, url,
                        firstThumbnail(url)));
            }
        }
        items.addAll(recommendedCollector.getItems());
        final ChannelInfoItemsCollector genreCollector = new ChannelInfoItemsCollector(
                getServiceId());
        final PlaylistInfoItem firstGenre = genrePlaylistItem(
                StreetVoiceDiscover.GENRE_PLAYLISTS.get(0));
        genreCollector.commit(new CategoryInfoItemExtractor("推薦歌單",
                StreetVoiceUtils.BASE_URL + "/music/discover/genres/",
                firstGenre.getThumbnailUrl()));
        items.addAll(genreCollector.getItems());
        final ChannelInfoItemsCollector collector = new ChannelInfoItemsCollector(getServiceId());
        collector.commit(new CategoryInfoItemExtractor("推薦專輯",
                StreetVoiceUtils.BASE_URL + "/music/albums/latest/", latestAlbumCover()));
        items.addAll(collector.getItems());
        return new InfoItemsPage<>(items, null, collector.getErrors());
    }

    private PlaylistInfoItem genrePlaylistItem(final StreetVoiceDiscover.GenrePlaylist genre) {
        final PlaylistInfoItem item = new PlaylistInfoItem(getServiceId(), genre.url, genre.name);
        item.setUploaderName("SV 音樂");
        item.setStreamCount(-1);
        try {
            final String apiUrl = StreetVoiceUtils.API_URL + "/playlist/" + genre.id + "/";
            final Response response = getDownloader().get(apiUrl, Map.of(),
                    getExtractorLocalization());
            if (response != null && response.responseCode() >= 200
                    && response.responseCode() < 300) {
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
            }
        } catch (final Exception ignored) {
            return item;
        }
        return item;
    }

    @Nullable
    private String latestAlbumCover() {
        try {
            final String apiUrl = StreetVoiceUtils.API_URL + "/album/?limit=1";
            final Response response = getDownloader().get(apiUrl, Map.of(),
                    getExtractorLocalization());
            if (response == null || response.responseCode() < 200
                    || response.responseCode() >= 300) {
                return null;
            }
            final JsonObject body = JsonUtils.toJsonObject(response.responseBody());
            final JsonArray results = body.getArray("results");
            if (results == null || results.isEmpty()) {
                return null;
            }
            final Object first = results.getObject(0);
            if (!(first instanceof JsonObject)) {
                return null;
            }
            final String image = StreetVoiceUtils.stringOrEmpty((JsonObject) first, "image").trim();
            return image.isEmpty() ? null : image;
        } catch (final Exception ignored) {
            return null;
        }
    }

    private static final class CoverInfo {
        @Nullable
        final String thumbnail;
        final long count;

        private CoverInfo(@Nullable final String thumbnail, final long count) {
            this.thumbnail = thumbnail;
            this.count = count;
        }
    }

    private CoverInfo chartCover(final String url) {
        try {
            final Response response = getDownloader().get(url, Map.of(),
                    getExtractorLocalization());
            if (response == null || response.responseCode() < 200
                    || response.responseCode() >= 300) {
                return new CoverInfo(null, -1);
            }
            final Document document = Jsoup.parse(response.responseBody());
            final List<StreamInfoItem> songs = StreetVoiceBrowseParser.parseSongs(document,
                    getServiceId());
            final String thumb = songs.isEmpty() ? null : songs.get(0).getThumbnailUrl();
            return new CoverInfo(thumb, songs.size());
        } catch (final Exception ignored) {
            return new CoverInfo(null, -1);
        }
    }

    private static void applyCover(final PlaylistInfoItem item, final CoverInfo cover) {
        if (cover.thumbnail != null && !cover.thumbnail.isEmpty()) {
            item.setThumbnailUrl(cover.thumbnail);
        }
        item.setUploaderName("StreetVoice");
        item.setStreamCount(cover.count);
    }

    private InfoItemsPage<InfoItem> songOfTheDayPage(final int offset)
            throws IOException, ExtractionException {
        final YearMonth month = YearMonth.now().minusMonths(offset);
        final String url = StreetVoiceUtils.BASE_URL + "/music/songoftheday/"
                + month.getYear() + "/" + month.getMonthValue() + "/";
        final Response response = getDownloader().get(url, Map.of(), getExtractorLocalization());
        if (response == null || response.responseCode() < 200 || response.responseCode() >= 300) {
            final int responseCode = response == null ? -1 : response.responseCode();
            throw new ContentNotAvailableException("StreetVoice Song of the Day failed: HTTP "
                    + responseCode);
        }
        final Document document = Jsoup.parse(response.responseBody());
        final List<InfoItem> items = new ArrayList<>();
        items.addAll(StreetVoiceBrowseParser.parseSongs(document, getServiceId()));
        final Page nextPage = offset < 36 ? new Page(url, String.valueOf(offset + 1)) : null;
        return new InfoItemsPage<>(items, nextPage, List.of());
    }

    @Nullable
    private String firstThumbnail(final String url) {
        try {
            final Response response = getDownloader().get(url, Map.of(),
                    getExtractorLocalization());
            if (response == null || response.responseCode() < 200
                    || response.responseCode() >= 300) {
                return null;
            }
            final Document document = Jsoup.parse(response.responseBody());
            final List<StreamInfoItem> songs = StreetVoiceBrowseParser.parseSongs(document,
                    getServiceId());
            return songs.isEmpty() ? null : songs.get(0).getThumbnailUrl();
        } catch (final Exception ignored) {
            return null;
        }
    }

    private static int parseOffset(@Nullable final String value, final int fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            return Math.max(0, Integer.parseInt(value.trim()));
        } catch (final NumberFormatException e) {
            return fallback;
        }
    }

    private static final class CategoryInfoItemExtractor implements ChannelInfoItemExtractor {
        private final String name;
        private final String url;
        @Nullable
        private final String thumbnail;

        private CategoryInfoItemExtractor(final String name, final String url,
                                          @Nullable final String thumbnail) {
            this.name = name;
            this.url = url;
            this.thumbnail = thumbnail;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public String getUrl() {
            return url;
        }

        @Nullable
        @Override
        public String getThumbnailUrl() {
            return thumbnail;
        }

        @Override
        public String getDescription() {
            return "";
        }

        @Override
        public long getSubscriberCount() {
            return -1;
        }

        @Override
        public long getStreamCount() {
            return -1;
        }

        @Override
        public boolean isVerified() {
            return false;
        }
    }
}
