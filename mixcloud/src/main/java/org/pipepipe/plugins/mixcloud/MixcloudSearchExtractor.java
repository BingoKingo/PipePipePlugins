package org.pipepipe.plugins.mixcloud;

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
import javax.annotation.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class MixcloudSearchExtractor extends SearchExtractor {
    public MixcloudSearchExtractor(final StreamingService service, final SearchQueryHandler queryHandler) {
        super(service, queryHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader) {
    }

    @Nonnull
    @Override
    protected InfoItemsPage<InfoItem> getInitialPageInternal()
            throws IOException, ExtractionException {
        return search(getSearchString(), null, true, true);
    }

    @Nonnull
    @Override
    protected InfoItemsPage<InfoItem> getPageInternal(@Nonnull final Page page)
            throws IOException, ExtractionException {
        return search(getSearchString(), page.getId(), true, false);
    }

    private InfoItemsPage<InfoItem> search(final String query, @Nullable final String cursor,
                                           final boolean includeStreams, final boolean includeChannels)
            throws IOException, ExtractionException {
        final List<InfoItem> items = new ArrayList<>();
        if (query == null || query.isBlank()) {
            return new InfoItemsPage<>(items, null, List.of());
        }
        @Nullable String nextCursor = null;

        if (includeStreams) {
            final JsonObject variables = new JsonObject();
            variables.put("count", Math.max(1, Math.min(50,
                    ((MixcloudService) getService()).prefInt("results_limit", 20))));
            variables.put("term", query);
            variables.put("cursor", cursor);
            final JsonObject response = MixcloudUtils.graphql(getDownloader(),
                    "SearchResultsCloudcastsQuery", variables, "SearchResultsCloudcastsQuery",
                    SEARCH_CLOUDCASTS_QUERY);
            final JsonObject searchQuery = nested(response, "data", "viewer", "search", "searchQuery");
            final JsonObject cloudcasts = MixcloudUtils.objectOrNull(searchQuery, "cloudcasts");
            if (cloudcasts != null) {
                final JsonArray edges = cloudcasts.getArray("edges");
                if (edges != null) {
                    for (final Object value : edges) {
                        if (!(value instanceof JsonObject)) {
                            continue;
                        }
                        final JsonObject cloudcast = MixcloudUtils.objectOrNull((JsonObject) value,
                                "node");
                        if (cloudcast == null || !MixcloudUtils.booleanOrDefault(cloudcast,
                                "isPlayable", true)) {
                            continue;
                        }
                        final StreamInfoItem stream = MixcloudInfoItems.cloudcastToStreamInfoItem(
                                cloudcast, getServiceId());
                        if (stream != null) {
                            items.add(stream);
                        }
                    }
                }
                final JsonObject pageInfo = cloudcasts.getObject("pageInfo");
                if (pageInfo != null && pageInfo.getBoolean("hasNextPage", false)) {
                    final String endCursor = pageInfo.getString("endCursor", null);
                    nextCursor = (endCursor == null || endCursor.isEmpty()) ? null : endCursor;
                }
            }
        }

        if (includeChannels) {
            final JsonObject variables = new JsonObject();
            variables.put("count", Math.max(1, Math.min(50,
                    ((MixcloudService) getService()).prefInt("results_limit", 20))));
            variables.put("dateJoinedAfter", null);
            variables.put("isUploader", null);
            variables.put("term", query);
            variables.put("cursor", null);
            final JsonObject response = MixcloudUtils.graphql(getDownloader(),
                    "SearchResultsUsersQuery", variables, "SearchResultsUsersQuery",
                    SEARCH_USERS_QUERY);
            final JsonObject searchQuery = nested(response, "data", "viewer", "search", "searchQuery");
            final JsonObject users = MixcloudUtils.objectOrNull(searchQuery, "users");
            if (users != null) {
                final JsonArray edges = users.getArray("edges");
                if (edges != null) {
                    for (final Object value : edges) {
                        if (!(value instanceof JsonObject)) {
                            continue;
                        }
                        final JsonObject user = MixcloudUtils.objectOrNull((JsonObject) value, "node");
                        if (user == null) {
                            continue;
                        }
                        final org.schabi.newpipe.extractor.channel.ChannelInfoItem channel =
                                MixcloudInfoItems.userToChannelInfoItem(user, getServiceId());
                        if (channel != null) {
                            items.add(channel);
                        }
                    }
                }
            }
        }

        return new InfoItemsPage<>(items, nextCursor == null ? null : new Page("mixcloud",
                nextCursor), List.of());
    }

    @Nullable
    private static JsonObject nested(final JsonObject root, final String... keys) {
        JsonObject current = root;
        for (final String key : keys) {
            current = MixcloudUtils.objectOrNull(current, key);
            if (current == null) {
                return null;
            }
        }
        return current;
    }

    private static final String SEARCH_CLOUDCASTS_QUERY = "query SearchResultsCloudcastsQuery("
            + "$count: Int = 10, $cursor: String, $term: String!) { viewer { search { searchQuery("
            + "term: $term) { cloudcasts(first: $count, after: $cursor) { edges { node { id name "
            + "slug url audioLength plays publishDate picture { urlRoot } owner { id username "
            + "displayName url picture { urlRoot } } isPlayable isExclusive } } pageInfo { "
            + "hasNextPage endCursor } } } } id } }";

    private static final String SEARCH_USERS_QUERY = "query SearchResultsUsersQuery($count: Int = "
            + "5, $cursor: String, $dateJoinedAfter: DateJoinedAfterFilter, $isUploader: "
            + "IsUploaderFilter, $term: String!) { viewer { search { searchQuery(term: $term) { "
            + "users(first: $count, after: $cursor, dateJoinedAfter: $dateJoinedAfter, isUploader: "
            + "$isUploader) { edges { node { id biog displayName username picture { urlRoot } "
            + "coverPicture { urlRoot } followers { totalCount } } } pageInfo { endCursor "
            + "hasNextPage } } } } id } }";
}
