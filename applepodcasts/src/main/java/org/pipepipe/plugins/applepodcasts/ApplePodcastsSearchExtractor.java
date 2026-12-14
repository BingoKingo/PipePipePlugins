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

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class ApplePodcastsSearchExtractor extends SearchExtractor {
    private static final int PAGE_SIZE = 25;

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
        return fetchResults();
    }

    @Nonnull
    @Override
    protected InfoItemsPage<InfoItem> getPageInternal(@Nonnull final Page page) {
        return InfoItemsPage.emptyPage();
    }

    private InfoItemsPage<InfoItem> fetchResults() throws IOException, ExtractionException {
        final String query = getSearchString();
        if (query == null || query.isBlank()) {
            return new InfoItemsPage<>(List.of(), null, List.of());
        }
        final String encoded = ApplePodcastsUtils.urlEncode(query.trim());
        final String country = ((ApplePodcastsService) getService())
                .prefString("country_code", "us");
        final String countryParam = country.isBlank() ? "" : "&country=" + ApplePodcastsUtils.urlEncode(country);
        final boolean allowExplicit = ((ApplePodcastsService) getService())
                .prefBoolean("allow_explicit", false);
        final List<InfoItem> items = new ArrayList<>();


        final JsonObject podcastsResponse = ApplePodcastsUtils.getJson(getDownloader(),
                ApplePodcastsUtils.ITUNES_URL + "/search?media=podcast&entity=podcast&limit="
                        + PAGE_SIZE + "&term=" + encoded + countryParam);
        final JsonArray podcasts = podcastsResponse.getArray("results");
        if (podcasts != null) {
            for (final Object result : podcasts) {
                if (!(result instanceof JsonObject)) {
                    continue;
                }
                final JsonObject podcast = (JsonObject) result;
                final ChannelInfoItem channel = buildChannelInfoItem(podcast, getServiceId());
                if (channel != null) {
                    items.add(channel);
                }
            }
        }


        final JsonObject episodesResponse = ApplePodcastsUtils.getJson(getDownloader(),
                ApplePodcastsUtils.ITUNES_URL + "/search?media=podcast&entity=podcastEpisode&limit="
                        + PAGE_SIZE + "&term=" + encoded + countryParam);
        final JsonArray episodes = episodesResponse.getArray("results");
        if (episodes != null) {
            for (final Object result : episodes) {
                if (!(result instanceof JsonObject)) {
                    continue;
                }
                final JsonObject episode = (JsonObject) result;
                if (!allowExplicit && "explicit".equalsIgnoreCase(
                        ApplePodcastsUtils.stringOrEmpty(episode, "contentAdvisoryRating"))) {
                    continue;
                }
                try {
                    items.add(ApplePodcastsChannelExtractor.toStreamInfoItem(
                            episode, getServiceId(), null));
                } catch (final org.schabi.newpipe.extractor.exceptions.ParsingException e) {

                }
            }
        }

        return new InfoItemsPage<>(items, null, List.of());
    }

    private static ChannelInfoItem buildChannelInfoItem(final JsonObject podcast, final int serviceId) {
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
        final String artwork = ApplePodcastsUtils.firstArtwork(podcast);
        if (!artwork.isEmpty()) {
            item.setThumbnailUrl(artwork);
        }
        item.setDescription(ApplePodcastsUtils.stringOrEmpty(podcast, "artistName"));
        item.setUploaderId(String.valueOf(collectionId));
        final String artist = ApplePodcastsUtils.stringOrEmpty(podcast, "artistName");

        if (!artist.isEmpty()) {
            item.setDescription(artist);
        }
        return item;
    }
}
