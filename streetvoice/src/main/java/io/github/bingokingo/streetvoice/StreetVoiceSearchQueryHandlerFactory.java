package io.github.bingokingo.streetvoice;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.Filter;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import java.util.List;

public class StreetVoiceSearchQueryHandlerFactory extends SearchQueryHandlerFactory {
    private static final int SEARCH_LIMIT = 30;
    private static final int SONG_LIMIT = 100;
    static final String TYPE_SONGS = "歌曲";
    static final String TYPE_MUSICIANS = "音樂人";
    static final String SCOPE_RECOMMENDED = "街聲推薦";
    static final String SCOPE_ALL = "所有音樂";
    static final String SORT_LATEST = "最新";
    static final String SORT_MOST_PLAYED = "最多播放";
    static final String SORT_MOST_LIKED = "最多喜歡";

    private final StreetVoiceSearchFilters searchFilters = new StreetVoiceSearchFilters();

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
                         final List<FilterItem> selectedSortFilter) throws ParsingException {
        final String q = query == null ? "" : query.trim();
        if (hasName(selectedContentFilter, TYPE_MUSICIANS)) {
            return StreetVoiceUtils.API_URL + "/search/?q="
                    + StreetVoiceUtils.encodeQuery(q)
                    + "&type=user&limit=" + SEARCH_LIMIT;
        }
        if (q.isEmpty()) {
            final String scope = hasName(selectedSortFilter, SCOPE_ALL) ? "all" : "recommend";
            final String sort = sortToken(selectedSortFilter);
            return StreetVoiceUtils.BASE_URL + "/music/browse/"
                    + categoryId(selectedSortFilter) + "/" + scope + "/" + sort + "/";
        }
        return StreetVoiceUtils.API_URL + "/search/?q="
                + StreetVoiceUtils.encodeQuery(q)
                + "&type=song&limit=" + SONG_LIMIT;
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

    static int categoryId(final List<FilterItem> filters) {
        for (final int id : StreetVoiceCategories.IDS) {
            if (hasName(filters, StreetVoiceCategories.name(id))) {
                return id;
            }
        }
        return 0;
    }

    static String sortToken(final List<FilterItem> filters) {
        if (hasName(filters, SORT_MOST_PLAYED)) {
            return "most_play";
        }
        if (hasName(filters, SORT_MOST_LIKED)) {
            return "most_liked";
        }
        return "latest";
    }
}
