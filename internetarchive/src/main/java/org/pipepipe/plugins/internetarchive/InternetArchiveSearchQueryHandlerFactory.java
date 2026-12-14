package org.pipepipe.plugins.internetarchive;

import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import java.util.List;

public class InternetArchiveSearchQueryHandlerFactory extends SearchQueryHandlerFactory {
    @Override
    public String getUrl(final String query,
                         final List<FilterItem> selectedContentFilter,
                         final List<FilterItem> selectedSortFilter) {
        return query == null ? "" : query;
    }
}
