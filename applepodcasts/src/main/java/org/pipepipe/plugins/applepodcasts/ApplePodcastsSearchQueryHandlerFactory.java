package org.pipepipe.plugins.applepodcasts;

import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.Filter;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import java.util.List;

public class ApplePodcastsSearchQueryHandlerFactory extends SearchQueryHandlerFactory {
    static final String TYPE_PODCASTS = "播客";
    static final String TYPE_EPISODES = "單集";
    static final String SORT_RELEVANCE = "相關性";
    static final String SORT_LATEST = "最新發布";

    private final ApplePodcastsSearchFilters searchFilters = new ApplePodcastsSearchFilters();

    @Override
    public Filter getAvailableContentFilter() {
        return searchFilters.getContentFilters();
    }

    @Override
    public Filter getAvailableSortFilter() {
        return searchFilters.getSortFilters();
    }

    @Override
    public FilterItem getFilterItem(final int filterId) {
        return searchFilters.getFilterItem(filterId);
    }

    @Override
    public Filter getContentFilterSortFilterVariant(final int contentFilterId) {
        return searchFilters.getContentFilterSortFilterVariant(contentFilterId);
    }

    @Override
    public String getUrl(final String query,
                         final List<FilterItem> selectedContentFilter,
                         final List<FilterItem> selectedSortFilter) {
        return query == null ? "" : query;
    }

    static boolean hasName(final List<FilterItem> filters, final String name) {
        if (filters == null) {
            return false;
        }
        for (final FilterItem item : filters) {
            if (item != null && name.equals(item.getName())) {
                return true;
            }
        }
        return false;
    }

    static String genreName(final List<FilterItem> filters) {
        for (final ApplePodcastsUtils.Genre genre : ApplePodcastsUtils.GENRES) {
            if (hasName(filters, genre.name)) {
                return genre.name;
            }
        }
        return null;
    }
}
