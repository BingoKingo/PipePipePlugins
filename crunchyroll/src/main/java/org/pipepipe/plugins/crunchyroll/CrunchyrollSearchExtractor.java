package org.pipepipe.plugins.crunchyroll;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.channel.ChannelInfoItem;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandler;
import org.schabi.newpipe.extractor.search.SearchExtractor;

import javax.annotation.Nonnull;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class CrunchyrollSearchExtractor extends SearchExtractor {
    private static final int PAGE_SIZE = 100;

    public CrunchyrollSearchExtractor(final StreamingService service,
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
        return search(getSearchString(), true, true);
    }

    @Nonnull
    @Override
    protected InfoItemsPage<InfoItem> getPageInternal(@Nonnull final Page page) {
        return InfoItemsPage.emptyPage();
    }

    private InfoItemsPage<InfoItem> search(final String query, final boolean episodes,
                                           final boolean series) throws IOException, ExtractionException {
        final List<InfoItem> items = new ArrayList<>();
        if (query == null || query.isBlank()) {
            return new InfoItemsPage<>(items, null, List.of());
        }
        final String searchQuery = query.trim().replace(" ", "+");
        final String encoded = CrunchyrollUtils.urlEncode(searchQuery);
        final String base = CrunchyrollUtils.BASE_URL + "/content/v2/discover/search?"
                + CrunchyrollUtils.localizationQuery()
                + "&q=" + encoded + "&ratings=true&n=" + PAGE_SIZE + "&start=0";

        if (episodes) {
            collectSearchResults(items, CrunchyrollUtils.getJson(getDownloader(),
                    base + "&type=episode"), "episode");
        }
        if (series) {
            collectSearchResults(items, CrunchyrollUtils.getJson(getDownloader(),
                    base + "&type=series"), "series");
        }
        return new InfoItemsPage<>(items, null, List.of());
    }

    private void collectSearchResults(final List<InfoItem> items, final JsonObject response,
                                      final String type) {
        final JsonArray data = response.getArray("data");
        if (data == null) {
            return;
        }
        for (final Object result : data) {
            if (!(result instanceof JsonObject)) {
                continue;
            }
            final JsonObject searchResult = (JsonObject) result;
            if (!type.equals(CrunchyrollUtils.stringOrEmpty(searchResult, "type"))) {
                continue;
            }
            final JsonArray nested = searchResult.getArray("items");
            if (nested == null) {
                continue;
            }
            for (final Object nestedItem : nested) {
                if (!(nestedItem instanceof JsonObject)) {
                    continue;
                }
                if ("episode".equals(type)) {
                    addEpisode(items, (JsonObject) nestedItem);
                } else {
                    addSeries(items, (JsonObject) nestedItem);
                }
            }
        }
    }

    private void addEpisode(final List<InfoItem> items, final JsonObject episode) {
        final org.schabi.newpipe.extractor.stream.StreamInfoItem item =
                CrunchyrollInfoItems.episodeToStreamInfoItem(episode, getServiceId());
        if (item != null) {
            items.add(item);
        }
    }

    private void addSeries(final List<InfoItem> items, final JsonObject series) {
        final String id = CrunchyrollUtils.stringOrEmpty(series, "id");
        if (id.isEmpty()) {
            return;
        }
        final String slugTitle = CrunchyrollUtils.stringOrEmpty(series, "slug_title");
        final String title = CrunchyrollUtils.stringOrEmpty(series, "title");
        final ChannelInfoItem item = new ChannelInfoItem(getServiceId(),
                CrunchyrollUtils.seriesUrl(id, slugTitle), title.isEmpty() ? id : title);
        item.setDescription(CrunchyrollUtils.stringOrEmpty(series, "description"));
        item.setUploaderId(id);

        final String thumbnail = CrunchyrollUtils.imageUrl(
                CrunchyrollUtils.objectOrNull(series, "images"), "poster_tall");
        if (!thumbnail.isEmpty()) {
            item.setThumbnailUrl(thumbnail);
        }
        items.add(item);
    }
}
