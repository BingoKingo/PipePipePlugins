package org.pipepipe.plugins.fosdem;

import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.plugin.PluginPreferences;
import org.schabi.newpipe.extractor.channel.ChannelExtractor;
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
import org.schabi.newpipe.extractor.playlist.PlaylistExtractor;
import org.schabi.newpipe.extractor.search.SearchExtractor;
import org.schabi.newpipe.extractor.stream.StreamExtractor;
import org.schabi.newpipe.extractor.subscription.SubscriptionExtractor;
import org.schabi.newpipe.extractor.suggestion.SuggestionExtractor;

import java.util.List;

import static org.schabi.newpipe.extractor.StreamingService.ServiceInfo.MediaCapability.VIDEO;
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

public class FosdemService extends StreamingService {
    private final PluginPreferences preferences;

    public FosdemService(final int id) {
        this(id, null);
    }

    public FosdemService(final int id, final PluginPreferences preferences) {
        super(id, "FOSDEM", List.of(VIDEO));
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
        return FosdemUtils.BASE_URL;
    }

    @Override
    public LinkHandlerFactory getStreamLHFactory() {
        return new FosdemStreamLinkHandlerFactory();
    }

    @Override
    public ListLinkHandlerFactory getChannelLHFactory() {
        return new FosdemChannelLinkHandlerFactory();
    }

    @Override
    public ListLinkHandlerFactory getChannelTabLHFactory() {
        return null;
    }

    @Override
    public ListLinkHandlerFactory getPlaylistLHFactory() {
        return new FosdemPlaylistLinkHandlerFactory();
    }

    @Override
    public SearchQueryHandlerFactory getSearchQHFactory() {
        return new FosdemSearchQueryHandlerFactory();
    }

    @Override
    public ListLinkHandlerFactory getCommentsLHFactory() {
        return null;
    }

    @Override
    public SearchExtractor getSearchExtractor(final SearchQueryHandler queryHandler) {
        return new FosdemSearchExtractor(this, queryHandler);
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
        return new FosdemChannelExtractor(this, linkHandler);
    }

    @Override
    public ChannelTabExtractor getChannelTabExtractor(final ListLinkHandler linkHandler)
            throws ExtractionException {
        throw new ExtractionException("Channel tabs are not supported");
    }

    @Override
    public PlaylistExtractor getPlaylistExtractor(final ListLinkHandler linkHandler)
            throws ExtractionException {
        return new FosdemPlaylistExtractor(this, linkHandler);
    }

    @Override
    public StreamExtractor getStreamExtractor(final LinkHandler linkHandler)
            throws ExtractionException {
        return new FosdemStreamExtractor(this, linkHandler);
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

    private static final class TrendingKioskExtractor extends KioskExtractor<StreamInfoItem> {
        static final List<String> KIOSK_IDS = List.of("Trending", "conferences", "recent");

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
        public InfoItemsPage<StreamInfoItem> getInitialPage()
                throws IOException, ExtractionException {
            final Map<String, String> params = new HashMap<>();
            params.put("page", "1");
            params.put("pageSize", String.valueOf(FosdemUtils.ITEMS_PER_PAGE));
            final String id = getId();
            if ("recent".equals(id)) {
                params.put("year", "2025");
            } else {
                final String yearSetting = ((FosdemService) getService())
                        .prefString("edition_year", "");
                if (!yearSetting.isBlank()) {
                    params.put("year", yearSetting.trim());
                }
            }
            final JsonObject data = FosdemUtils.getJson(getDownloader(),
                    FosdemUtils.apiUrl("/events", params));
            final List<StreamInfoItem> items = new ArrayList<>();
            for (final Object value : FosdemUtils.arrayOrEmpty(data, "items")) {
                if (value instanceof JsonObject) {
                    final StreamInfoItem stream = FosdemInfoItems.eventToStreamInfoItem(
                            (JsonObject) value, getServiceId());
                    if (stream != null) {
                        items.add(stream);
                    }
                }
            }
            return new InfoItemsPage<>(items, null, List.of());
        }

        @Override
        public InfoItemsPage<StreamInfoItem> getPage(final Page page) {
            return InfoItemsPage.emptyPage();
        }
    }

}
