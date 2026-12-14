package org.pipepipe.plugins.internetarchive;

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

public class InternetArchiveSearchExtractor extends SearchExtractor {
    public InternetArchiveSearchExtractor(final StreamingService service,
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

        final String sanitized = sanitizeQuery(query);
        if (sanitized.isEmpty()) {
            return new InfoItemsPage<>(items, null, List.of());
        }
        final String effectiveQuery = sanitized + " AND mediatype:(movies OR video OR audio OR etree)"
                + " AND NOT access-restricted-item:true";
        final StringBuilder url = new StringBuilder(InternetArchiveUtils.SEARCH_URL + "?q="
                + InternetArchiveUtils.urlEncode(effectiveQuery));
        url.append("&fl[]=identifier&fl[]=title&fl[]=description&fl[]=creator&fl[]=subject");
        url.append("&fl[]=date&fl[]=publicdate&fl[]=addeddate&fl[]=runtime&fl[]=downloads");
        url.append("&fl[]=mediatype");
        url.append("&rows=").append(InternetArchiveUtils.FETCH_ROWS);
        url.append("&page=").append(pageNumber);
        url.append("&output=json");
        final String sortOrder = ((InternetArchiveService) getService())
                .prefString("sort_order", "downloads desc");
        if (!sortOrder.isBlank()) {
            url.append("&sort[]=").append(InternetArchiveUtils.urlEncode(sortOrder.trim()));
        }

        final JsonObject response = InternetArchiveUtils.getJson(getDownloader(), url.toString());
        final JsonObject responseObj = InternetArchiveUtils.objectOrNull(response, "response");
        final JsonArray docs = responseObj == null ? null : responseObj.getArray("docs");
        if (docs != null) {
            for (final Object value : docs) {
                if (value instanceof JsonObject) {
                    final StreamInfoItem stream = InternetArchiveInfoItems.toStreamInfoItem(
                            (JsonObject) value, getServiceId(), null);
                    if (stream != null) {
                        items.add(stream);
                    }
                }
            }
        }
        final long totalPages = totalPages(responseObj);
        Page nextPage = null;
        if (totalPages < 0 ? docs != null && docs.size() >= InternetArchiveUtils.FETCH_ROWS
                : pageNumber < totalPages) {
            nextPage = new Page("internetarchive-search", String.valueOf(pageNumber + 1));
        }
        return new InfoItemsPage<>(items, nextPage, List.of());
    }

    private static long totalPages(@Nullable final JsonObject responseObj) {
        if (responseObj == null) {
            return -1;
        }
        final long numFound = InternetArchiveUtils.longOrDefault(responseObj, "numFound", -1);
        if (numFound < 0) {
            return -1;
        }
        return (numFound + InternetArchiveUtils.FETCH_ROWS - 1) / InternetArchiveUtils.FETCH_ROWS;
    }

    private static String sanitizeQuery(final String query) {

        final String stripped = query.trim().replaceAll("[+\\-&|!(){}\\[\\]^\"~*?:\\\\/]", " ");
        final String collapsed = stripped.replaceAll("\\s+", " ").trim();
        if (collapsed.length() <= 300) {
            return collapsed;
        }
        return collapsed.substring(0, 300);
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
