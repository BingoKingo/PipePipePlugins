package org.pipepipe.plugins.nasaplus;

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

import static org.schabi.newpipe.extractor.StreamingService.ServiceInfo.MediaCapability.LIVE;
import static org.schabi.newpipe.extractor.StreamingService.ServiceInfo.MediaCapability.VIDEO;
import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.kiosk.KioskExtractor;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;
import org.schabi.newpipe.extractor.InfoItem;
import java.io.IOException;
import java.util.ArrayList;
import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;
import java.util.HashMap;
import java.util.Map;

public class NasaPlusService extends StreamingService {
    private final PluginPreferences preferences;

    public NasaPlusService(final int id) {
        this(id, null);
    }

    public NasaPlusService(final int id, final PluginPreferences preferences) {
        super(id, "NASA+", List.of(VIDEO, LIVE));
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
        return NasaPlusUtils.BASE_URL;
    }

    @Override
    public LinkHandlerFactory getStreamLHFactory() {
        return new NasaPlusStreamLinkHandlerFactory();
    }

    @Override
    public ListLinkHandlerFactory getChannelLHFactory() {
        return new NasaPlusChannelLinkHandlerFactory();
    }

    @Override
    public ListLinkHandlerFactory getChannelTabLHFactory() {
        return null;
    }

    @Override
    public ListLinkHandlerFactory getPlaylistLHFactory() {
        return new NasaPlusPlaylistLinkHandlerFactory();
    }

    @Override
    public SearchQueryHandlerFactory getSearchQHFactory() {
        return new NasaPlusSearchQueryHandlerFactory();
    }

    @Override
    public ListLinkHandlerFactory getCommentsLHFactory() {
        return null;
    }

    @Override
    public SearchExtractor getSearchExtractor(final SearchQueryHandler queryHandler) {
        return new NasaPlusSearchExtractor(this, queryHandler);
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
        return new NasaPlusChannelExtractor(this, linkHandler);
    }

    @Override
    public ChannelTabExtractor getChannelTabExtractor(final ListLinkHandler linkHandler)
            throws ExtractionException {
        throw new ExtractionException("Channel tabs are not supported");
    }

    @Override
    public PlaylistExtractor getPlaylistExtractor(final ListLinkHandler linkHandler)
            throws ExtractionException {
        return new NasaPlusPlaylistExtractor(this, linkHandler);
    }

    @Override
    public StreamExtractor getStreamExtractor(final LinkHandler linkHandler)
            throws ExtractionException {
        return new NasaPlusStreamExtractor(this, linkHandler);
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
        static final List<String> KIOSK_IDS = List.of("Trending", "live", "Featured");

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
            final int limit = Math.max(1, Math.min(100,
                    ((NasaPlusService) getService()).prefInt("results_limit", 20)));
            final String endpoint;
            switch (getId()) {
                case "live": endpoint = "/scheduled_video?per_page=" + limit
                        + "&orderby=date&order=desc&_embed=wp:featuredmedia"; break;
                case "Featured": endpoint = "/series?per_page=" + limit; break;
                case "Trending":
                default: endpoint = "/video?per_page=" + limit
                        + "&page=1&orderby=date&order=desc&_envelope=1"; break;
            }
            final JsonObject envelope = NasaPlusUtils.getJson(getDownloader(),
                    NasaPlusUtils.API_BASE_URL + endpoint);
            final Object body = "Trending".equals(getId()) ? envelope.get("body") : null;
            final JsonArray array = body instanceof JsonArray ? (JsonArray) body
                    : envelope.getArray("data");
            final List<StreamInfoItem> items = new ArrayList<>();
            if (array == null) {
                return new InfoItemsPage<>(items, null, List.of());
            }
            for (final Object value : array) {
                if (!(value instanceof JsonObject)) {
                    continue;
                }
                final JsonObject item = (JsonObject) value;
                if ("Featured".equals(getId())) {
                    final String url = NasaPlusUtils.stringOrEmpty(item, "link").isEmpty()
                            ? NasaPlusUtils.BASE_URL + "/series/"
                                    + NasaPlusUtils.stringOrEmpty(item, "slug") + "/"
                            : NasaPlusUtils.stringOrEmpty(item, "link");
                    final StreamInfoItem stream = new StreamInfoItem(getServiceId(), url,
                            NasaPlusUtils.rendered(item, "title"), StreamType.VIDEO_STREAM);
                    stream.setThumbnailUrl(NasaPlusUtils.stringOrEmpty(item, "featured_image"));
                    stream.setUploaderName("NASA+");
                    items.add(stream);
                } else if ("live".equals(getId())) {
                    final StreamInfoItem stream = new StreamInfoItem(getServiceId(),
                            NasaPlusUtils.scheduledVideoPageUrl(item),
                            NasaPlusUtils.rendered(item, "title"), StreamType.LIVE_STREAM);
                    stream.setThumbnailUrl(NasaPlusUtils.scheduledThumbnail(item));
                    stream.setUploaderName("NASA+");
                    items.add(stream);
                } else {
                    final StreamInfoItem stream = NasaPlusInfoItems.videoToStreamInfoItem(item,
                            getServiceId());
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
