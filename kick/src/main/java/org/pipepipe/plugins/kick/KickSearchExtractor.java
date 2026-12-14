package org.pipepipe.plugins.kick;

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

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class KickSearchExtractor extends SearchExtractor {
    public KickSearchExtractor(final StreamingService service, final SearchQueryHandler queryHandler) {
        super(service, queryHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader) {
    }

    @Nonnull
    @Override
    protected InfoItemsPage<InfoItem> getInitialPageInternal()
            throws IOException, ExtractionException {
        return search(getSearchString());
    }

    @Nonnull
    @Override
    protected InfoItemsPage<InfoItem> getPageInternal(@Nonnull final Page page) {
        return InfoItemsPage.emptyPage();
    }

    private InfoItemsPage<InfoItem> search(final String query) throws IOException, ExtractionException {
        final List<InfoItem> items = new ArrayList<>();
        if (query == null || query.isBlank()) {
            return new InfoItemsPage<>(items, null, List.of());
        }
        String trimmed = query.trim();
        if (trimmed.length() > KickUtils.SEARCH_QUERY_MAX_LENGTH) {
            trimmed = trimmed.substring(0, KickUtils.SEARCH_QUERY_MAX_LENGTH);
        }

        final JsonObject response = KickUtils.getJson(getDownloader(),
                "https://search.kick.com/api/v1/search/enriched?query=" + KickUtils.urlEncode(trimmed));
        final JsonObject data = KickUtils.objectOrNull(response, "data");
        if (data == null) {
            return new InfoItemsPage<>(items, null, List.of());
        }

        final JsonArray livestreams = data.getArray("livestreams");
        if (livestreams != null) {
            for (final Object value : livestreams) {
                if (value instanceof JsonObject) {
                    final StreamInfoItem stream = KickInfoItems.liveToStreamInfoItem(
                            (JsonObject) value, getServiceId(), null);
                    if (stream != null) {
                        items.add(stream);
                    }
                }
            }
        }

        final JsonArray channels = data.getArray("channels");
        if (channels != null) {
            for (final Object value : channels) {
                if (value instanceof JsonObject) {
                    final org.schabi.newpipe.extractor.channel.ChannelInfoItem channel =
                            KickInfoItems.channelToChannelInfoItem((JsonObject) value, getServiceId());
                    if (channel != null) {
                        items.add(channel);
                    }
                }
            }
        }

        return new InfoItemsPage<>(items, null, List.of());
    }
}
