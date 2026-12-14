package org.pipepipe.plugins.tedtalks;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandler;
import org.schabi.newpipe.extractor.search.SearchExtractor;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class TedTalksSearchExtractor extends SearchExtractor {
    private static final int HITS_PER_PAGE = 24;
    private static final String VIDEOS_INFO_BY_SLUG_QUERY = "query videosInfo($slug: [String!]) { "
            + "videos(slug: $slug, first: 50, isPublished: [true, false], channel: ALL) { nodes { "
            + "id title slug hlsUrl description canonicalUrl viewedCount publishedAt duration "
            + "playerData speakers { nodes { id firstname lastname slug photoUrl } } topics { nodes "
            + "{ id name slug } } nativeDownloads { low medium high } } totalCount } }";

    public TedTalksSearchExtractor(final StreamingService service, final SearchQueryHandler queryHandler) {
        super(service, queryHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader) {
    }

    @Nonnull
    @Override
    protected InfoItemsPage<InfoItem> getInitialPageInternal()
            throws IOException, ExtractionException {
        return search(getSearchString(), 0);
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
        if (query == null) {
            return new InfoItemsPage<>(items, null, List.of());
        }

        final JsonObject searchResponse = TedTalksUtils.searchRequest(getDownloader(), query,
                pageNumber, null);
        final JsonObject results = TedTalksUtils.searchResults(searchResponse);
        if (results == null) {
            return new InfoItemsPage<>(items, null, List.of());
        }
        final JsonArray hits = TedTalksUtils.arrayOrEmpty(results, "hits");
        if (hits.isEmpty()) {
            return new InfoItemsPage<>(items, null, List.of());
        }


        final List<String> slugs = new ArrayList<>();
        for (final Object value : hits) {
            if (value instanceof JsonObject) {
                final String slug = TedTalksUtils.stringOrEmpty((JsonObject) value, "slug");
                if (!slug.isEmpty()) {
                    slugs.add(slug);
                }
            }
        }

        final List<JsonObject> extraMetadata = new ArrayList<>();
        for (int start = 0; start < slugs.size(); start += 50) {
            final List<String> batch = slugs.subList(start, Math.min(start + 50, slugs.size()));
            final JsonArray slugArray = new JsonArray();
            slugArray.addAll(batch);
            final JsonObject variables = new JsonObject();
            variables.put("slug", slugArray);
            final JsonObject responseBody = TedTalksUtils.graphql(getDownloader(),
                    "VIDEOS_INFO_BY_SLUG", variables, "videosInfo", VIDEOS_INFO_BY_SLUG_QUERY);
            if (responseBody == null) {
                continue;
            }
            final JsonObject data = TedTalksUtils.objectOrNull(responseBody, "data");
            final JsonObject videosObj = TedTalksUtils.objectOrNull(data, "videos");
            final JsonArray nodes = videosObj == null ? null : videosObj.getArray("nodes");
            if (nodes != null) {
                for (final Object value : nodes) {
                    if (value instanceof JsonObject) {
                        extraMetadata.add((JsonObject) value);
                    }
                }
            }
        }

        for (final Object value : hits) {
            if (!(value instanceof JsonObject)) {
                continue;
            }
            final JsonObject hit = (JsonObject) value;
            final String slug = TedTalksUtils.stringOrEmpty(hit, "slug");
            JsonObject extra = null;
            for (final JsonObject candidate : extraMetadata) {
                if (slug.equals(TedTalksUtils.stringOrEmpty(candidate, "slug"))) {
                    extra = candidate;
                    break;
                }
            }
            final org.schabi.newpipe.extractor.stream.StreamInfoItem item =
                    TedTalksInfoItems.videoToStreamInfoItem(hit, extra, getServiceId());
            if (item != null) {
                items.add(item);
            }
        }

        final int totalHits = (int) TedTalksUtils.longOrDefault(results, "nbHits", 0);
        final int totalPages = totalHits <= 0 ? 0 : (int) Math.ceil(totalHits / (double) HITS_PER_PAGE);
        final boolean hasNextPage = pageNumber < totalPages - 1;
        Page nextPage = null;
        if (hasNextPage) {
            nextPage = new Page("tedtalks-search", String.valueOf(pageNumber + 1));
        }
        return new InfoItemsPage<>(items, nextPage, List.of());
    }

    private static int parsePage(@Nullable final String value) {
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
