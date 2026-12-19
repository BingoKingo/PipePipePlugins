package org.pipepipe.plugins.applepodcasts;

import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.plugin.PluginPreferences;
import org.schabi.newpipe.extractor.channel.ChannelExtractor;
import org.schabi.newpipe.extractor.channel.ChannelInfoItem;
import org.schabi.newpipe.extractor.channel.ChannelTabExtractor;
import org.schabi.newpipe.extractor.comments.CommentsExtractor;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.kiosk.KioskList;
import org.schabi.newpipe.extractor.linkhandler.LinkHandler;
import org.schabi.newpipe.extractor.linkhandler.LinkHandlerFactory;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;
import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandler;
import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.Filter;
import org.schabi.newpipe.extractor.playlist.PlaylistExtractor;
import org.schabi.newpipe.extractor.search.SearchExtractor;
import org.schabi.newpipe.extractor.stream.StreamExtractor;
import org.schabi.newpipe.extractor.subscription.SubscriptionExtractor;
import org.schabi.newpipe.extractor.suggestion.SuggestionExtractor;

import java.util.List;

import static org.schabi.newpipe.extractor.StreamingService.ServiceInfo.MediaCapability.AUDIO;
import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.kiosk.KioskExtractor;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.InfoItem;
import java.io.IOException;
import java.util.ArrayList;
import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;
import java.util.HashMap;
import java.util.Map;

public class ApplePodcastsService extends StreamingService {
    private final PluginPreferences preferences;

    public ApplePodcastsService(final int id) {
        this(id, null);
    }

    public ApplePodcastsService(final int id, final PluginPreferences preferences) {
        super(id, "Apple Podcasts", List.of(AUDIO));
        this.preferences = preferences;
    }


    public boolean prefBoolean(final String key, final boolean defaultValue) {
        if (preferences == null) {
            return defaultValue;
        }
        final String value = preferences.getString(key);
        return value == null ? defaultValue : Boolean.parseBoolean(value.trim());
    }

    public String prefString(final String key, final String defaultValue) {
        if (preferences == null) {
            return defaultValue;
        }
        final String value = preferences.getString(key);
        return value == null || value.isBlank() ? defaultValue : value.trim();
    }

    public int prefInt(final String key, final int defaultValue) {
        try {
            return Integer.parseInt(prefString(key, String.valueOf(defaultValue)));
        } catch (final NumberFormatException e) {
            return defaultValue;
        }
    }

    @Override
    public String getBaseUrl() {
        return ApplePodcastsUtils.BASE_URL;
    }

    @Override
    public LinkHandlerFactory getStreamLHFactory() {
        return new ApplePodcastsStreamLinkHandlerFactory();
    }

    @Override
    public ListLinkHandlerFactory getChannelLHFactory() {
        return new ApplePodcastsChannelLinkHandlerFactory();
    }

    @Override
    public ListLinkHandlerFactory getChannelTabLHFactory() {
        return null;
    }

    @Override
    public ListLinkHandlerFactory getPlaylistLHFactory() {
        return null;
    }

    @Override
    public SearchQueryHandlerFactory getSearchQHFactory() {
        return new ApplePodcastsSearchQueryHandlerFactory();
    }

    @Override
    public ListLinkHandlerFactory getCommentsLHFactory() {
        return null;
    }

    @Override
    public SearchExtractor getSearchExtractor(final SearchQueryHandler queryHandler) {
        return new ApplePodcastsSearchExtractor(this, queryHandler);
    }

    @Override
    public SuggestionExtractor getSuggestionExtractor() {
        return null;
    }

    @Override
    public SubscriptionExtractor getSubscriptionExtractor() {
        return null;
    }

    @Override
    public KioskList getKioskList() throws ExtractionException {
        final KioskList list = new KioskList(this);
        try {
            for (final String kioskId : TrendingKioskExtractor.KIOSK_IDS) {
                list.addKioskEntry(
                        (service, url, id) -> new TrendingKioskExtractor(service,
                                new ListLinkHandler(url, url, id, List.of(), null), id),
                        new KioskLinkHandlerFactory(),
                        kioskId);
            }
        } catch (final Exception e) {
            throw new ExtractionException(e);
        }
        list.setDefaultKiosk("Trending");
        return list;
    }

    @Override
    public ChannelExtractor getChannelExtractor(final ListLinkHandler linkHandler)
            throws ExtractionException {
        return new ApplePodcastsChannelExtractor(this, linkHandler);
    }

    @Override
    public ChannelTabExtractor getChannelTabExtractor(final ListLinkHandler linkHandler)
            throws ExtractionException {
        throw new ExtractionException("Channel tabs are not supported");
    }

    @Override
    public PlaylistExtractor getPlaylistExtractor(final ListLinkHandler linkHandler)
            throws ExtractionException {
        throw new ExtractionException("Playlists are not supported");
    }

    @Override
    public StreamExtractor getStreamExtractor(final LinkHandler linkHandler)
            throws ExtractionException {
        return new ApplePodcastsStreamExtractor(this, linkHandler);
    }

    @Override
    public CommentsExtractor getCommentsExtractor(final ListLinkHandler linkHandler)
            throws ExtractionException {
        throw new ExtractionException("Comments are not supported");
    }

    private static final class KioskLinkHandlerFactory extends ListLinkHandlerFactory {
        @Override
        public String getId(final String url) {
            return url;
        }

        @Override
        public String getUrl(final String id,
                             final List<FilterItem> contentFilter,
                             final List<FilterItem> sortFilter) {
            return id;
        }

        @Override
        public boolean onAcceptUrl(final String url) {
            return url != null && !url.isBlank();
        }
    }

    private static final class TrendingKioskExtractor extends KioskExtractor<InfoItem> {
        static final List<String> KIOSK_IDS = List.of("Trending", "New & hot");

        TrendingKioskExtractor(final StreamingService service, final ListLinkHandler linkHandler,
                               final String kioskId) {
            super(service, linkHandler, kioskId);
        }

        @Override
        public void onFetchPage(final Downloader downloader) {
        }

        @Override
        public String getName() {
            return getId();
        }

        @Override
        public InfoItemsPage<InfoItem> getInitialPage()
                throws IOException, ExtractionException {
            if ("New & hot".equals(getId())) {
                return episodesPage(null);
            }
            return trendingPage();
        }

        @Override
        public InfoItemsPage<InfoItem> getPage(final Page page)
                throws IOException, ExtractionException {
            if ("New & hot".equals(getId())) {
                return episodesPage(page);
            }
            return trendingPage();
        }

        private InfoItemsPage<InfoItem> trendingPage()
                throws IOException, ExtractionException {
            final String country = ((ApplePodcastsService) getService())
                    .prefString("country_code", "us").toLowerCase(java.util.Locale.ROOT);
            final String storefront = country.isBlank() ? "us" : country;
            final String url = "https://rss.applemarketingtools.com/api/v2/" + storefront
                    + "/podcasts/top/100/podcasts.json";
            final JsonObject feedResponse = ApplePodcastsUtils.getJson(getDownloader(), url);
            final JsonObject feed = ApplePodcastsUtils.objectOrNull(feedResponse, "feed");
            final JsonArray results = feed == null ? null : feed.getArray("results");
            final List<InfoItem> items = new ArrayList<>();
            if (results != null) {
                for (final Object result : results) {
                    if (!(result instanceof JsonObject)) {
                        continue;
                    }
                    final JsonObject podcast = (JsonObject) result;
                    final String id = ApplePodcastsUtils.stringOrEmpty(podcast, "id");
                    final String name = ApplePodcastsUtils.stringOrEmpty(podcast, "name");
                    if (id.isEmpty() || name.isEmpty()) {
                        continue;
                    }
                    final ChannelInfoItem item = new ChannelInfoItem(getServiceId(),
                            ApplePodcastsUtils.channelUrl(id), name);
                    final String artwork = ApplePodcastsUtils.upgradeArtwork(
                            ApplePodcastsUtils.stringOrEmpty(podcast, "artworkUrl100"));
                    if (!artwork.isEmpty()) {
                        item.setThumbnailUrl(artwork);
                    }
                    item.setDescription(ApplePodcastsUtils.stringOrEmpty(podcast, "artistName"));
                    item.setUploaderId(id);
                    items.add(item);
                }
            }
            for (final ApplePodcastsUtils.Genre genre : ApplePodcastsUtils.GENRES) {
                final ChannelInfoItem container = new ChannelInfoItem(getServiceId(),
                        ApplePodcastsUtils.genreUrl(genre.id), genre.name);
                container.setDescription(genre.name);
                items.add(container);
            }
            return new InfoItemsPage<>(items, null, List.of());
        }

        private InfoItemsPage<InfoItem> episodesPage(final Page page)
                throws IOException, ExtractionException {
            final SearchExtractor search = getService().getSearchExtractor(
                    getService().getSearchQHFactory().fromQuery("podcast",
                            List.of(new FilterItem(Filter.ITEM_IDENTIFIER_UNKNOWN,
                                    ApplePodcastsSearchQueryHandlerFactory.TYPE_EPISODES)),
                            List.of(new FilterItem(Filter.ITEM_IDENTIFIER_UNKNOWN,
                                    ApplePodcastsSearchQueryHandlerFactory.SORT_LATEST))));
            search.fetchPage();
            final InfoItemsPage<InfoItem> searchPage = page == null
                    ? search.getInitialPage() : search.getPage(page);
            final List<InfoItem> items = new ArrayList<>();
            for (final InfoItem item : searchPage.getItems()) {
                if (item instanceof StreamInfoItem) {
                    items.add(item);
                }
            }
            return new InfoItemsPage<>(items, searchPage.getNextPage(), searchPage.getErrors());
        }
    }

}
