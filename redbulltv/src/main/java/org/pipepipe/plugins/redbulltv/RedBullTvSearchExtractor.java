package org.pipepipe.plugins.redbulltv;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandler;
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem;
import org.schabi.newpipe.extractor.search.SearchExtractor;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class RedBullTvSearchExtractor extends SearchExtractor {
    private static final int ITEMS_PER_PAGE = 20;

    public RedBullTvSearchExtractor(final StreamingService service,
                                    final SearchQueryHandler queryHandler) {
        super(service, queryHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader) {
    }

    @Nonnull
    @Override
    protected InfoItemsPage<InfoItem> getInitialPageInternal()
            throws IOException, ExtractionException {
        return fetchSearch(getSearchString(), 0);
    }

    @Nonnull
    @Override
    protected InfoItemsPage<InfoItem> getPageInternal(@Nonnull final Page page)
            throws IOException, ExtractionException {
        return fetchSearch(getSearchString(), parseOffset(page.getId()));
    }

    private InfoItemsPage<InfoItem> fetchSearch(final String query, final int offset)
            throws IOException, ExtractionException {
        final List<InfoItem> items = new ArrayList<>();
        if (query == null || query.isBlank()) {
            return new InfoItemsPage<>(items, null, List.of());
        }
        final String url = RedBullTvUtils.API_BASE_URL + "/feed/" + RedBullTvUtils.locale()
                + "?rb3SearchString=" + RedBullTvUtils.urlEncode(query)
                + "&rb3SearchTab=all&rb3Schema=v1:searchResults"
                + "&page[limit]=" + ITEMS_PER_PAGE + "&page[offset]=" + offset;

        final JsonObject response = RedBullTvUtils.getJson(getDownloader(), url);
        final JsonArray data = response.getArray("data");
        JsonArray rawItems;
        if (data != null && !data.isEmpty()) {
            rawItems = data;
        } else {
            rawItems = RedBullTvUtils.arrayOrEmpty(response.getObject("data"), "results");
            if (rawItems.isEmpty()) {
                final JsonArray results = response.getArray("results");
                if (results != null) {
                    rawItems = results;
                }
            }
        }

        final Map<String, JsonObject> deduplicated = new LinkedHashMap<>();
        if (rawItems != null) {
            for (final Object value : rawItems) {
                if (value instanceof JsonObject) {
                    final JsonObject item = (JsonObject) value;
                    final String id = RedBullTvUtils.stringOrEmpty(item, "id");
                    final String key = id.isEmpty() ? String.valueOf(item.hashCode()) : id;
                    deduplicated.putIfAbsent(key, item);
                }
            }
        }

        for (final JsonObject item : deduplicated.values()) {
            addItem(items, item);
        }

        final int returned = rawItems == null ? 0 : rawItems.size();
        Page nextPage = null;
        if (returned >= ITEMS_PER_PAGE) {
            nextPage = new Page(getLinkHandler().getUrl(),
                    String.valueOf(offset + ITEMS_PER_PAGE));
        }
        return new InfoItemsPage<>(items, nextPage, List.of());
    }

    private void addItem(final List<InfoItem> items, final JsonObject item) {
        final String id = RedBullTvUtils.stringOrEmpty(item, "id");
        final String type = RedBullTvUtils.stringOrEmpty(item, "type");
        if (type.equals("athlete")) {
            return;
        }
        final boolean isShow = "shows".equals(type) || id.contains("shows")
                || id.contains("content:shows");
        final boolean isCollection = id.contains("collections") || "discipline".equals(type)
                || "collection".equals(type);

        if (isShow || isCollection) {
            final PlaylistInfoItem playlist = toPlaylist(item, isCollection);
            if (playlist != null) {
                items.add(playlist);
            }
            return;
        }


        if (type.equals("event") && !id.contains("live-videos")) {

        }
        final String url = RedBullTvInfoItems.urlFromItem(item);
        final StreamInfoItem stream = RedBullTvInfoItems.toStreamInfoItem(item, getServiceId(), url);
        if (stream != null && !url.isEmpty() && !RedBullTvUtils.BASE_URL.equals(url)) {
            items.add(stream);
        }
    }

    @Nullable
    private PlaylistInfoItem toPlaylist(final JsonObject item, final boolean isCollection) {
        final String id = RedBullTvUtils.stringOrEmpty(item, "id");
        if (id.isEmpty()) {
            return null;
        }
        String slug = "";
        final JsonObject reference = RedBullTvUtils.objectOrNull(item, "reference");
        if (reference != null) {
            slug = RedBullTvUtils.stringOrEmpty(reference, "uriSlug");
        }
        if (slug.isEmpty()) {
            slug = RedBullTvUtils.stringOrEmpty(item, "uriSlug");
        }
        if (slug.isEmpty()) {
            return null;
        }
        String playlistUrl;
        if (isCollection) {
            final String idLocale = id.split(":").length > 4 ? id.split(":")[4] : "en-INT";
            final String urlLocale = RedBullTvUrls.convertApiLocaleToUrlLocale(idLocale);
            playlistUrl = RedBullTvUtils.BASE_URL + "/" + urlLocale + "/discover/" + slug;
        } else {
            playlistUrl = RedBullTvUtils.BASE_URL + "/int-en/shows/" + slug;
        }
        final PlaylistInfoItem playlist = RedBullTvInfoItems.toPlaylistInfoItem(item, getServiceId(),
                playlistUrl);
        return playlist;
    }

    private static int parseOffset(@Nullable final String value) {
        if (value == null || value.isBlank()) {
            return 0;
        }
        try {
            return Math.max(0, Integer.parseInt(value));
        } catch (final NumberFormatException e) {
            return 0;
        }
    }
}
