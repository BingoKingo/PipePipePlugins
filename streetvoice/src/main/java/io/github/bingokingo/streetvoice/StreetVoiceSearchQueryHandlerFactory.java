package io.github.bingokingo.streetvoice;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import java.util.List;

public class StreetVoiceSearchQueryHandlerFactory extends SearchQueryHandlerFactory {
    private static final int SEARCH_LIMIT = 30;

    @Override
    public String getUrl(final String query,
                         final List<FilterItem> selectedContentFilter,
                         final List<FilterItem> selectedSortFilter) throws ParsingException {
        return StreetVoiceUtils.API_URL + "/search/?q="
                + StreetVoiceUtils.encodeQuery(query == null ? "" : query)
                + "&type=song&limit=" + SEARCH_LIMIT;
    }
}
