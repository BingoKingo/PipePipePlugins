package org.pipepipe.plugins.applepodcasts;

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

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class ApplePodcastsSearchExtractor extends SearchExtractor {
    private static final int FETCH_LIMIT = 100;

    public ApplePodcastsSearchExtractor(final StreamingService service,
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
        return fetchOffset(0);
    }

    @Nonnull
    @Override
    protected InfoItemsPage<InfoItem> getPageInternal(@Nonnull final Page page)
            throws IOException, ExtractionException {
        return fetchOffset(parseOffset(page.getId()));
    }

    private InfoItemsPage<InfoItem> fetchOffset(final int offset)
            throws IOException, ExtractionException {
        final String query = getSearchString();
        if (query == null || query.isBlank()) {
            return new InfoItemsPage<>(List.of(), null, List.of());
        }
        final String encoded = ApplePodcastsUtils.urlEncode(query.trim());
        final String country = ((ApplePodcastsService) getService())
                .prefString("country_code", "us");
        final String countryParam = country.isBlank() ? ""
                : "&country=" + ApplePodcastsUtils.urlEncode(country);
        final boolean episodes = ApplePodcastsSearchQueryHandlerFactory.hasName(
                getLinkHandler().getContentFilters(),
                ApplePodcastsSearchQueryHandlerFactory.TYPE_EPISODES);
        final String genreName = ApplePodcastsSearchQueryHandlerFactory.genreName(
                getLinkHandler().getSortFilter());
        final boolean latest = ApplePodcastsSearchQueryHandlerFactory.hasName(
                getLinkHandler().getSortFilter(),
                ApplePodcastsSearchQueryHandlerFactory.SORT_LATEST);
        final boolean allowExplicit = ((ApplePodcastsService) getService())
                .prefBoolean("allow_explicit", false);
        final String entity = episodes ? "podcastEpisode" : "podcast";
        final String url = ApplePodcastsUtils.ITUNES_URL + "/search?media=podcast&entity="
                + entity + "&limit=" + FETCH_LIMIT + "&offset=" + offset + "&term=" + encoded
                + countryParam;
        final JsonObject response = ApplePodcastsUtils.getJson(getDownloader(), url);
        final JsonArray results = response.getArray("results");
        int fetched = 0;
        final List<InfoItem> items = new ArrayList<>();
        if (results != null) {
            fetched = results.size();
            final List<JsonObject> objects = new ArrayList<>();
            for (final Object result : results) {
                if (result instanceof JsonObject) {
                    objects.add((JsonObject) result);
                }
            }
            if (latest) {
                objects.sort(Comparator.comparing(
                        (final JsonObject obj) -> ApplePodcastsUtils.stringOrEmpty(obj,
                                "releaseDate")).reversed());
            }
            for (final JsonObject object : objects) {
                if (!matchesGenre(object, genreName)) {
                    continue;
                }
                if (episodes) {
                    if (!allowExplicit && "explicit".equalsIgnoreCase(
                            ApplePodcastsUtils.stringOrEmpty(object, "contentAdvisoryRating"))) {
                        continue;
                    }
                    try {
                        items.add(ApplePodcastsChannelExtractor.toStreamInfoItem(
                                object, getServiceId(), null));
                    } catch (final org.schabi.newpipe.extractor.exceptions.ParsingException e) {
                        // Skip invalid episode entries.
                    }
                } else {
                    final ChannelInfoItem channel = buildChannelInfoItem(object, getServiceId());
                    if (channel != null) {
                        items.add(channel);
                    }
                }
            }
        }
        Page nextPage = null;
        if (fetched >= FETCH_LIMIT) {
            final int nextOffset = offset + FETCH_LIMIT;
            final String nextUrl = ApplePodcastsUtils.ITUNES_URL
                    + "/search?media=podcast&entity=" + entity + "&limit=" + FETCH_LIMIT
                    + "&offset=" + nextOffset + "&term=" + encoded + countryParam;
            nextPage = new Page(nextUrl, String.valueOf(nextOffset));
        }
        final int filteredCount = Math.max(0, fetched - items.size());
        return new InfoItemsPage<>(items, nextPage, List.of(), filteredCount);
    }

    private static boolean matchesGenre(@Nonnull final JsonObject object,
                                        @Nullable final String genreName) {
        if (genreName == null || genreName.isEmpty()) {
            return true;
        }
        if (genreName.equalsIgnoreCase(
                ApplePodcastsUtils.stringOrEmpty(object, "primaryGenreName"))) {
            return true;
        }
        final Object genres = object.get("genres");
        if (genres instanceof JsonArray) {
            for (final Object value : (JsonArray) genres) {
                if (value instanceof JsonObject) {
                    final String name = ApplePodcastsUtils.stringOrEmpty(
                            (JsonObject) value, "name");
                    if (genreName.equalsIgnoreCase(name)) {
                        return true;
                    }
                } else if (value instanceof String) {
                    if (genreName.equalsIgnoreCase(((String) value).trim())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static int parseOffset(@Nullable final String value) {
        if (value == null || value.isBlank()) {
            return 0;
        }
        try {
            return Math.max(0, Integer.parseInt(value.trim()));
        } catch (final NumberFormatException e) {
            return 0;
        }
    }

    static ChannelInfoItem buildChannelInfoItem(final JsonObject podcast, final int serviceId) {
        final long collectionId = ApplePodcastsUtils.longOrDefault(podcast, "collectionId",
                ApplePodcastsUtils.longOrDefault(podcast, "trackId", -1));
        if (collectionId <= 0) {
            return null;
        }
        String name = ApplePodcastsUtils.stringOrEmpty(podcast, "collectionName");
        if (name.isEmpty()) {
            name = ApplePodcastsUtils.stringOrEmpty(podcast, "trackName");
        }
        if (name.isEmpty()) {
            name = ApplePodcastsUtils.stringOrEmpty(podcast, "artistName");
        }
        final ChannelInfoItem item = new ChannelInfoItem(serviceId,
                ApplePodcastsUtils.channelUrl(String.valueOf(collectionId)),
                name.isEmpty() ? String.valueOf(collectionId) : name);
        item.setThumbnailUrl(ApplePodcastsUtils.firstArtwork(podcast));
        final String artist = ApplePodcastsUtils.stringOrEmpty(podcast, "artistName");
        item.setDescription(artist);
        item.setUploaderId(String.valueOf(collectionId));
        return item;
    }
}
