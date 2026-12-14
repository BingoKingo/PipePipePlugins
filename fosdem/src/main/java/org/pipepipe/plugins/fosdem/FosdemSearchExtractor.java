package org.pipepipe.plugins.fosdem;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandler;
import org.schabi.newpipe.extractor.search.SearchExtractor;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class FosdemSearchExtractor extends SearchExtractor {
    public FosdemSearchExtractor(final StreamingService service, final SearchQueryHandler queryHandler) {
        super(service, queryHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader) {
    }

    @Nonnull
    @Override
    protected InfoItemsPage<InfoItem> getInitialPageInternal()
            throws IOException, ExtractionException {
        return search(getSearchString(), 1);
    }

    @Nonnull
    @Override
    protected InfoItemsPage<InfoItem> getPageInternal(@Nonnull final Page page)
            throws IOException, ExtractionException {
        return search(getSearchString(), parsePage(page.getId()));
    }

    private InfoItemsPage<InfoItem> search(final String query, final int pageNumber)
            throws IOException, ExtractionException {
        final List<InfoItem> items = new ArrayList<>();
        if (query == null || query.isBlank()) {
            return new InfoItemsPage<>(items, null, List.of());
        }
        final Map<String, String> params = new HashMap<>();
        params.put("q", query.trim());
        params.put("page", String.valueOf(pageNumber));
        params.put("pageSize", String.valueOf(FosdemUtils.ITEMS_PER_PAGE));
        params.put("include", "posts");
        params.put("links", "browser");
        final JsonObject data = FosdemUtils.getJson(getDownloader(),
                FosdemUtils.apiUrl("/search", params));
        for (final Object value : FosdemUtils.arrayOrEmpty(data, "items")) {
            if (value instanceof JsonObject) {
                final StreamInfoItem stream = FosdemInfoItems.eventToStreamInfoItem((JsonObject) value,
                        getServiceId());
                if (stream != null) {
                    items.add(stream);
                }
            }
        }
        final long totalPages = FosdemUtils.longOrDefault(data, "totalPages", -1);
        Page nextPage = null;
        if (totalPages < 0 ? FosdemUtils.arrayOrEmpty(data, "items").size()
                >= FosdemUtils.ITEMS_PER_PAGE : pageNumber < totalPages) {
            nextPage = new Page("fosdem-search", String.valueOf(pageNumber + 1));
        }
        return new InfoItemsPage<>(items, nextPage, List.of());
    }

    private static int parsePage(@Nullable final String value) {
        if (value == null || value.isBlank()) {
            return 1;
        }
        try {
            return Math.max(1, Integer.parseInt(value));
        } catch (final NumberFormatException e) {
            return 1;
        }
    }
}
