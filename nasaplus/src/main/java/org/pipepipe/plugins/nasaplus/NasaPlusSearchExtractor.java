package org.pipepipe.plugins.nasaplus;

import com.grack.nanojson.JsonArray;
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
import java.util.List;

public class NasaPlusSearchExtractor extends SearchExtractor {
    public NasaPlusSearchExtractor(final StreamingService service, final SearchQueryHandler queryHandler) {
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
        if (query == null || query.trim().isEmpty()) {
            return new InfoItemsPage<>(items, null, List.of());
        }
        final String url = NasaPlusUtils.API_BASE_URL + "/video?per_page="
                + Math.max(1, Math.min(100, ((NasaPlusService) getService()).prefInt("results_limit", 20))) + "&page=" + pageNumber
                + "&search=" + NasaPlusUtils.urlEncode(query.trim())
                + "&orderby=relevance&order=desc&_envelope=1";
        final JsonObject envelope = NasaPlusUtils.getJson(getDownloader(), url);
        final Object body = envelope.get("body");
        if (body instanceof JsonArray) {
            for (final Object value : (JsonArray) body) {
                if (value instanceof JsonObject) {
                    final StreamInfoItem stream = NasaPlusInfoItems.videoToStreamInfoItem(
                            (JsonObject) value, getServiceId());
                    if (stream != null) {
                        items.add(stream);
                    }
                }
            }
        }
        final long totalPages = totalPages(envelope);
        Page nextPage = null;
        if (totalPages < 0 ? body instanceof JsonArray
                && ((JsonArray) body).size() >= NasaPlusUtils.ITEMS_PER_PAGE
                : pageNumber < totalPages) {
            nextPage = new Page("nasaplus-search", String.valueOf(pageNumber + 1));
        }
        return new InfoItemsPage<>(items, nextPage, List.of());
    }

    private static long totalPages(@Nullable final JsonObject envelope) {
        if (envelope == null) {
            return -1;
        }
        final JsonObject headers = NasaPlusUtils.objectOrNull(envelope, "headers");
        if (headers == null) {
            return -1;
        }
        for (final java.util.Map.Entry<String, Object> entry : headers.entrySet()) {
            if ("x-wp-totalpages".equalsIgnoreCase(entry.getKey())) {
                try {
                    return Long.parseLong(String.valueOf(entry.getValue()));
                } catch (final NumberFormatException e) {
                    return -1;
                }
            }
        }
        return -1;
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
