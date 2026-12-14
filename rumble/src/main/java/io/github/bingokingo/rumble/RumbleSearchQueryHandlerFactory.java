package io.github.bingokingo.rumble;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

public class RumbleSearchQueryHandlerFactory extends SearchQueryHandlerFactory {
    @Override
    public String getUrl(final String query,
                         final List<FilterItem> selectedContentFilter,
                         final List<FilterItem> selectedSortFilter) throws ParsingException {
        final String encoded = URLEncoder.encode(query == null ? "" : query, StandardCharsets.UTF_8);
        return RumbleUtils.BASE_URL + "/search/video?q=" + encoded;
    }
}
