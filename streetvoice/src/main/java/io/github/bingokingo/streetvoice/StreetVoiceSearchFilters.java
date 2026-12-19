package io.github.bingokingo.streetvoice;

import org.schabi.newpipe.extractor.search.filter.Filter;
import org.schabi.newpipe.extractor.search.filter.FilterGroup;
import org.schabi.newpipe.extractor.search.filter.FilterItem;
import org.schabi.newpipe.extractor.search.filter.SearchFiltersBase;

final class StreetVoiceSearchFilters extends SearchFiltersBase {

    StreetVoiceSearchFilters() {
        init();
        build();
    }

    @Override
    protected void init() {
        final int songs = builder.addFilterItem(new FilterItem(
                Filter.ITEM_IDENTIFIER_UNKNOWN,
                StreetVoiceSearchQueryHandlerFactory.TYPE_SONGS));
        final int musicians = builder.addFilterItem(new FilterItem(
                Filter.ITEM_IDENTIFIER_UNKNOWN,
                StreetVoiceSearchQueryHandlerFactory.TYPE_MUSICIANS));
        defaultContentFilterId = songs;
        addContentFilter(builder.createSortGroup("內容", true, new FilterItem[] {
                builder.getFilterForId(songs),
                builder.getFilterForId(musicians)
        }));

        final int recommended = builder.addSortItem(new FilterItem(
                Filter.ITEM_IDENTIFIER_UNKNOWN,
                StreetVoiceSearchQueryHandlerFactory.SCOPE_RECOMMENDED));
        final int allScope = builder.addSortItem(new FilterItem(
                Filter.ITEM_IDENTIFIER_UNKNOWN,
                StreetVoiceSearchQueryHandlerFactory.SCOPE_ALL));
        final int[] categoryIds = new int[StreetVoiceCategories.IDS.size()];
        for (int i = 0; i < StreetVoiceCategories.IDS.size(); i++) {
            categoryIds[i] = builder.addSortItem(new FilterItem(
                    Filter.ITEM_IDENTIFIER_UNKNOWN,
                    StreetVoiceCategories.name(StreetVoiceCategories.IDS.get(i))));
        }
        final FilterItem[] categoryItems = new FilterItem[categoryIds.length];
        for (int i = 0; i < categoryIds.length; i++) {
            categoryItems[i] = builder.getFilterForId(categoryIds[i]);
        }
        final int latest = builder.addSortItem(new FilterItem(
                Filter.ITEM_IDENTIFIER_UNKNOWN,
                StreetVoiceSearchQueryHandlerFactory.SORT_LATEST));
        final int mostPlayed = builder.addSortItem(new FilterItem(
                Filter.ITEM_IDENTIFIER_UNKNOWN,
                StreetVoiceSearchQueryHandlerFactory.SORT_MOST_PLAYED));
        final int mostLiked = builder.addSortItem(new FilterItem(
                Filter.ITEM_IDENTIFIER_UNKNOWN,
                StreetVoiceSearchQueryHandlerFactory.SORT_MOST_LIKED));

        final Filter songVariant = new Filter.Builder(new FilterGroup[] {
                builder.createSortGroup("範圍", true, new FilterItem[] {
                        builder.getFilterForId(recommended),
                        builder.getFilterForId(allScope)
                }),
                builder.createSortGroup("分類", true, categoryItems),
                builder.createSortGroup("排序", true, new FilterItem[] {
                        builder.getFilterForId(latest),
                        builder.getFilterForId(mostPlayed),
                        builder.getFilterForId(mostLiked)
                })
        }).build();
        addContentFilterSortVariant(-1, songVariant);
        addContentFilterSortVariant(songs, songVariant);
    }
}
