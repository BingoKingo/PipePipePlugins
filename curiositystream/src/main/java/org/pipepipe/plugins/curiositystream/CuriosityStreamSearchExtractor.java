package org.pipepipe.plugins.curiositystream;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.channel.ChannelInfoItem;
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
import java.util.List;

public class CuriosityStreamSearchExtractor extends SearchExtractor {
    public CuriosityStreamSearchExtractor(final StreamingService service,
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


        final JsonObject searchBody = new JsonObject();
        searchBody.put("query", query);
        searchBody.put("hitsPerPage", Math.max(1, Math.min(50,
                ((CuriosityStreamService) getService()).prefInt("results_limit", 20))));
        searchBody.put("page", pageNumber - 1);
        final JsonObject filters = new JsonObject();
        filters.put("duration", "");
        searchBody.put("filters", filters);

        final JsonObject response = CuriosityStreamUtils.postJson(getDownloader(),
                CuriosityStreamUtils.API + "/search", searchBody);
        final JsonArray hits = CuriosityStreamUtils.arrayOrEmpty(response, "hits");
        for (final Object value : hits) {
            if (!(value instanceof JsonObject)) {
                continue;
            }
            final JsonObject hit = (JsonObject) value;
            final JsonObject media = new JsonObject();
            String id = CuriosityStreamUtils.stringOrEmpty(hit, "id");
            if (id.isEmpty()) {
                id = CuriosityStreamUtils.stringOrEmpty(hit, "title_id");
            }
            media.put("id", id);
            media.put("title", CuriosityStreamUtils.stringOrEmpty(hit, "title"));
            media.put("title_id", CuriosityStreamUtils.stringOrEmpty(hit, "title_id").isEmpty()
                    ? id : CuriosityStreamUtils.stringOrEmpty(hit, "title_id"));
            media.put("image_medium", CuriosityStreamUtils.stringOrEmpty(hit, "image_medium"));
            media.put("image_large", CuriosityStreamUtils.stringOrEmpty(hit, "image_large"));
            final String description = CuriosityStreamUtils.stringOrEmpty(hit, "description");
            media.put("description", description.isEmpty()
                    ? CuriosityStreamUtils.stringOrEmpty(hit, "short_description") : description);
            media.put("short_description", CuriosityStreamUtils.stringOrEmpty(hit, "short_description"));
            media.put("duration", CuriosityStreamUtils.longOrDefault(hit, "duration", -1));
            media.put("view_count", -1);
            media.put("primary_category",
                    CuriosityStreamUtils.stringOrEmpty(hit, "primary_category"));
            media.put("obj_type", CuriosityStreamUtils.stringOrEmpty(hit, "obj_type").isEmpty()
                    ? "media" : CuriosityStreamUtils.stringOrEmpty(hit, "obj_type"));
            media.put("media_count", CuriosityStreamUtils.longOrDefault(hit, "episodes_count", -1));
            media.put("status", CuriosityStreamUtils.stringOrEmpty(hit, "status"));
            media.put("collection_id", CuriosityStreamUtils.stringOrEmpty(hit, "collection_id"));

            final StreamInfoItem stream = CuriosityStreamInfoItems.mediaToStreamInfoItem(media,
                    getServiceId(), null);
            if (stream != null) {
                items.add(stream);
            }
        }

        final long currentPage = CuriosityStreamUtils.longOrDefault(response, "page", pageNumber - 1);
        final long totalPages = CuriosityStreamUtils.longOrDefault(response, "nbPages", -1);
        Page nextPage = null;
        if (totalPages < 0 ? !hits.isEmpty() : currentPage < totalPages - 1) {
            nextPage = new Page("curiositystream-search", String.valueOf(pageNumber + 1));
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
