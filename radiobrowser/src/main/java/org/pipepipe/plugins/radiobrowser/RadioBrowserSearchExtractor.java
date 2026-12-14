package org.pipepipe.plugins.radiobrowser;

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
import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class RadioBrowserSearchExtractor extends SearchExtractor {
    public RadioBrowserSearchExtractor(final StreamingService service,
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
        return search(getSearchString(), 0);
    }

    @Nonnull
    @Override
    protected InfoItemsPage<InfoItem> getPageInternal(@Nonnull final Page page)
            throws IOException, ExtractionException {
        return search(getSearchString(), parseOffset(page.getId()));
    }

    private InfoItemsPage<InfoItem> search(final String query, final int offset)
            throws IOException, ExtractionException {
        final List<InfoItem> items = new ArrayList<>();


        if (offset == 0 && query != null && !query.isBlank()) {
            try {
                final String queryLower = query.toLowerCase(java.util.Locale.ROOT).trim();
                final List<JsonObject> countries = RadioBrowserUtils.getJsonArray(getDownloader(),
                        RadioBrowserUtils.apiBaseUrl(getDownloader()) + "/countries");
                final List<JsonObject> filtered = new ArrayList<>();
                for (final JsonObject country : countries) {
                    final String name = RadioBrowserUtils.stringOrEmpty(country, "name");
                    if (name.toLowerCase(java.util.Locale.ROOT).contains(queryLower)) {
                        filtered.add(country);
                    }
                }
                filtered.sort(Comparator.comparingLong(
                        (JsonObject c) -> RadioBrowserUtils.longOrDefault(c, "stationcount", 0))
                        .reversed());
                final int count = Math.min(50, filtered.size());
                for (int i = 0; i < count; i++) {
                    final ChannelInfoItem channel = RadioBrowserInfoItems.countryToChannelInfoItem(
                            filtered.get(i), getServiceId());
                    if (channel != null) {
                        items.add(channel);
                    }
                }
            } catch (final IOException | ExtractionException e) {

            }
        }


        final JsonObject params = new JsonObject();
        params.put("name", query == null ? "" : query);
        params.put("limit", 20);
        params.put("hidebroken", "true");
        params.put("order", "name");
        params.put("reverse", true);
        params.put("offset", offset);
        final String countryCode = ((RadioBrowserService) getService())
                .prefString("country_code", "");
        if (!countryCode.isBlank()) {
            params.put("countrycode", countryCode.trim().toUpperCase(java.util.Locale.ROOT));
        }
        final List<JsonObject> stations = RadioBrowserUtils.postJsonArray(getDownloader(),
                RadioBrowserUtils.apiBaseUrl(getDownloader()) + "/stations/search", params);
        for (final JsonObject station : stations) {
            final StreamInfoItem stream = RadioBrowserInfoItems.stationToStreamInfoItem(station,
                    getServiceId());
            if (stream != null) {
                items.add(stream);
            }
        }
        Page nextPage = null;
        if (stations.size() >= 20) {
            nextPage = new Page("radiobrowser-search", String.valueOf(offset + 20));
        }
        return new InfoItemsPage<>(items, nextPage, List.of());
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
