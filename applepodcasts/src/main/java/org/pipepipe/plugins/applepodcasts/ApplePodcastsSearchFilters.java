package org.pipepipe.plugins.applepodcasts;

import org.schabi.newpipe.extractor.search.filter.Filter;
import org.schabi.newpipe.extractor.search.filter.FilterGroup;
import org.schabi.newpipe.extractor.search.filter.FilterItem;
import org.schabi.newpipe.extractor.search.filter.SearchFiltersBase;

final class ApplePodcastsSearchFilters extends SearchFiltersBase {

    ApplePodcastsSearchFilters() {
        init();
        build();
    }

    @Override
    protected void init() {
        final int podcasts = builder.addFilterItem(new FilterItem(
                Filter.ITEM_IDENTIFIER_UNKNOWN,
                ApplePodcastsSearchQueryHandlerFactory.TYPE_PODCASTS));
        final int episodes = builder.addFilterItem(new FilterItem(
                Filter.ITEM_IDENTIFIER_UNKNOWN,
                ApplePodcastsSearchQueryHandlerFactory.TYPE_EPISODES));
        defaultContentFilterId = podcasts;
        addContentFilter(builder.createSortGroup("內容", true, new FilterItem[] {
                builder.getFilterForId(podcasts),
                builder.getFilterForId(episodes)
        }));

        final int[] genreIds = new int[ApplePodcastsUtils.GENRES.size()];
        for (int i = 0; i < ApplePodcastsUtils.GENRES.size(); i++) {
            genreIds[i] = builder.addSortItem(new FilterItem(
                    Filter.ITEM_IDENTIFIER_UNKNOWN,
                    ApplePodcastsUtils.GENRES.get(i).name));
        }
        final FilterItem[] genreItems = new FilterItem[genreIds.length];
        for (int i = 0; i < genreIds.length; i++) {
            genreItems[i] = builder.getFilterForId(genreIds[i]);
        }
        final int relevance = builder.addSortItem(new FilterItem(
                Filter.ITEM_IDENTIFIER_UNKNOWN,
                ApplePodcastsSearchQueryHandlerFactory.SORT_RELEVANCE));
        final int latest = builder.addSortItem(new FilterItem(
                Filter.ITEM_IDENTIFIER_UNKNOWN,
                ApplePodcastsSearchQueryHandlerFactory.SORT_LATEST));

        final Filter episodeVariant = new Filter.Builder(new FilterGroup[] {
                builder.createSortGroup("分類", true, genreItems),
                builder.createSortGroup("排序", true, new FilterItem[] {
                        builder.getFilterForId(relevance),
                        builder.getFilterForId(latest)
                })
        }).build();
        addContentFilterSortVariant(-1, episodeVariant);
        addContentFilterSortVariant(episodes, episodeVariant);
    }
}
