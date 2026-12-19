package org.pipepipe.plugins.applepodcasts;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.channel.ChannelExtractor;
import org.schabi.newpipe.extractor.channel.ChannelInfoItem;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler;
import org.schabi.newpipe.extractor.localization.DateWrapper;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

public class ApplePodcastsChannelExtractor extends ChannelExtractor {
    private static final int PAGE_SIZE = 25;

    @Nullable
    private JsonObject podcast;
    @Nullable
    private JsonArray episodes;
    private final boolean genre;
    private final int genreId;
    @Nullable
    private JsonArray genreResults;
    private String firstGenreArtwork = "";

    public ApplePodcastsChannelExtractor(final StreamingService service,
                                         final ListLinkHandler linkHandler) {
        super(service, linkHandler);
        String rawId = "";
        try {
            rawId = getId();
        } catch (final ParsingException ignored) {
            rawId = "";
        }
        genre = rawId != null && rawId.startsWith("genre/");
        int parsedGenreId = 0;
        if (genre) {
            try {
                parsedGenreId = Integer.parseInt(rawId.substring("genre/".length()));
            } catch (final NumberFormatException ignored) {
                parsedGenreId = 0;
            }
        }
        genreId = parsedGenreId;
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        if (genre) {
            final String term = ApplePodcastsUtils.genreName(genreId);
            final String country = ((ApplePodcastsService) getService())
                    .prefString("country_code", "us");
            final String countryParam = country.isBlank() ? ""
                    : "&country=" + ApplePodcastsUtils.urlEncode(country);
            final JsonObject response = ApplePodcastsUtils.getJson(downloader,
                    ApplePodcastsUtils.ITUNES_URL + "/search?media=podcast&entity=podcast&limit=100"
                            + "&term=" + ApplePodcastsUtils.urlEncode(term) + countryParam);
            genreResults = response.getArray("results");
            if (genreResults != null && !genreResults.isEmpty()
                    && genreResults.get(0) instanceof JsonObject) {
                firstGenreArtwork = ApplePodcastsUtils.firstArtwork(
                        (JsonObject) genreResults.get(0));
            }
            return;
        }
        final String id = getId();
        final JsonObject response = ApplePodcastsUtils.getJson(downloader,
                ApplePodcastsUtils.ITUNES_URL + "/lookup?id=" + id
                        + "&entity=podcastEpisode&limit=200");
        final JsonArray results = response.getArray("results");
        if (results == null || results.isEmpty()) {
            throw new ExtractionException("Apple Podcasts channel not found: " + id);
        }
        for (final Object result : results) {
            if (!(result instanceof JsonObject)) {
                continue;
            }
            final JsonObject item = (JsonObject) result;
            final String kind = ApplePodcastsUtils.stringOrEmpty(item, "kind");
            final String wrapperType = ApplePodcastsUtils.stringOrEmpty(item, "wrapperType");
            if (podcast == null && !kind.contains("episode") && !wrapperType.contains("episode")) {
                podcast = item;
            }
        }
        if (podcast == null && results.get(0) instanceof JsonObject) {
            podcast = (JsonObject) results.get(0);
        }

        final JsonArray collected = new JsonArray();
        for (final Object result : results) {
            if (!(result instanceof JsonObject)) {
                continue;
            }
            final JsonObject item = (JsonObject) result;
            if (item == podcast) {
                continue;
            }
            final String kind = ApplePodcastsUtils.stringOrEmpty(item, "kind");
            final String wrapperType = ApplePodcastsUtils.stringOrEmpty(item, "wrapperType");
            final boolean explicit = "explicit".equalsIgnoreCase(
                    ApplePodcastsUtils.stringOrEmpty(item, "contentAdvisoryRating"));
            final boolean allowExplicit = ((ApplePodcastsService) getService())
                    .prefBoolean("allow_explicit", false);
            if ((kind.contains("episode") || wrapperType.contains("episode")
                    || item.has("episodeUrl")) && (allowExplicit || !explicit)) {
                collected.add(item);
            }
        }
        episodes = collected;
    }

    @Nonnull
    @Override
    public String getName() throws ParsingException {
        if (genre) {
            return ApplePodcastsUtils.genreName(genreId);
        }
        final String name = ApplePodcastsUtils.stringOrEmpty(podcast, "collectionName");
        if (!name.isEmpty()) {
            return name;
        }
        final String trackName = ApplePodcastsUtils.stringOrEmpty(podcast, "trackName");
        return trackName.isEmpty() ? getId() : trackName;
    }

    @Nonnull
    @Override
    public String getAvatarUrl() {
        if (genre) {
            return firstGenreArtwork;
        }
        return ApplePodcastsUtils.firstArtwork(podcast);
    }

    @Nonnull
    @Override
    public String getBannerUrl() {
        if (genre) {
            return firstGenreArtwork;
        }
        return ApplePodcastsUtils.firstArtwork(podcast);
    }

    @Override
    public long getSubscriberCount() {
        return UNKNOWN_SUBSCRIBER_COUNT;
    }

    @Nonnull
    @Override
    public String getDescription() {
        String description = ApplePodcastsUtils.stringOrEmpty(podcast, "description");
        if (description.isEmpty()) {
            description = ApplePodcastsUtils.stringOrEmpty(podcast, "artistName");
        }
        return description;
    }

    @Override
    public boolean isVerified() {
        return false;
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getInitialPage() {
        if (genre) {
            return genreSlicePage(0);
        }
        return slicePage(0);
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getPage(@Nonnull final Page page) {
        if (genre) {
            return genreSlicePage(parseOffset(page.getId()));
        }
        return slicePage(parseOffset(page.getId()));
    }

    @SuppressWarnings("unchecked")
    private InfoItemsPage<StreamInfoItem> genreSlicePage(final int offset) {
        final List<ChannelInfoItem> all = new ArrayList<>();
        if (genreResults != null) {
            for (final Object result : genreResults) {
                if (result instanceof JsonObject) {
                    final ChannelInfoItem item = ApplePodcastsSearchExtractor
                            .buildChannelInfoItem((JsonObject) result, getServiceId());
                    if (item != null) {
                        all.add(item);
                    }
                }
            }
        }
        final int start = Math.min(Math.max(0, offset), all.size());
        final int end = Math.min(all.size(), start + PAGE_SIZE);
        final List<InfoItem> items = new ArrayList<>(all.subList(start, end));
        Page nextPage = null;
        if (end < all.size()) {
            String url = ApplePodcastsUtils.genreUrl(genreId);
            try {
                url = getUrl();
            } catch (final ParsingException ignored) {
                url = ApplePodcastsUtils.genreUrl(genreId);
            }
            nextPage = new Page(url, String.valueOf(end));
        }
        return (InfoItemsPage<StreamInfoItem>) (InfoItemsPage<?>) new InfoItemsPage<>(
                items, nextPage, List.of());
    }

    private InfoItemsPage<StreamInfoItem> slicePage(final int offset) {
        final List<StreamInfoItem> all = new ArrayList<>();
        if (episodes != null) {
            for (final Object result : episodes) {
                if (result instanceof JsonObject) {
                    try {
                        all.add(toStreamInfoItem((JsonObject) result, getServiceId(), podcast));
                    } catch (final ParsingException e) {

                    }
                }
            }
        }
        final int start = Math.min(Math.max(0, offset), all.size());
        final int end = Math.min(all.size(), start + PAGE_SIZE);
        final List<StreamInfoItem> items = new ArrayList<>(all.subList(start, end));
        Page nextPage = null;
        if (end < all.size()) {
            String url = ApplePodcastsUtils.BASE_URL + "/";
            try {
                url = getUrl();
            } catch (final ParsingException ignored) {
                url = ApplePodcastsUtils.BASE_URL + "/";
            }
            nextPage = new Page(url, String.valueOf(end));
        }
        return new InfoItemsPage<>(items, nextPage, List.of());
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

    static StreamInfoItem toStreamInfoItem(final JsonObject episode, final int serviceId,
                                           @Nullable final JsonObject podcast)
            throws ParsingException {
        final long numericId = ApplePodcastsUtils.longOrDefault(episode, "trackId", -1);
        if (numericId <= 0) {
            final String trackId = ApplePodcastsUtils.stringOrEmpty(episode, "trackId");
            if (trackId.isEmpty()) {
                throw new ParsingException("Apple Podcasts episode has no id");
            }
            return build(episode, serviceId, podcast, trackId);
        }
        return build(episode, serviceId, podcast, String.valueOf(numericId));
    }

    private static StreamInfoItem build(final JsonObject episode, final int serviceId,
                                        @Nullable final JsonObject podcast, final String id) {
        final String url = ApplePodcastsUtils.canonicalStreamUrl(id);

        String name = ApplePodcastsUtils.stringOrEmpty(episode, "trackName");
        if (name.isEmpty()) {
            name = ApplePodcastsUtils.stringOrEmpty(episode, "title");
        }

        final StreamInfoItem item = new StreamInfoItem(serviceId, url,
                name.isEmpty() ? id : name, StreamType.AUDIO_STREAM);

        final long millis = ApplePodcastsUtils.longOrDefault(episode, "trackTimeMillis",
                ApplePodcastsUtils.longOrDefault(episode, "durationInMilliseconds", -1));
        item.setDuration(millis < 0 ? -1 : millis / 1000);

        String artwork = ApplePodcastsUtils.firstArtwork(episode);
        if (artwork.isEmpty()) {
            artwork = ApplePodcastsUtils.firstArtwork(podcast);
        }
        item.setThumbnailUrl(artwork);

        String uploader = ApplePodcastsUtils.stringOrEmpty(episode, "artistName");
        if (uploader.isEmpty()) {
            uploader = ApplePodcastsUtils.stringOrEmpty(episode, "collectionName");
        }
        if (uploader.isEmpty()) {
            uploader = ApplePodcastsUtils.stringOrEmpty(podcast, "artistName");
        }
        item.setUploaderName(uploader);

        final long collectionId = ApplePodcastsUtils.longOrDefault(episode, "collectionId", -1);
        if (collectionId > 0) {
            item.setUploaderUrl(ApplePodcastsUtils.channelUrl(String.valueOf(collectionId)));
            item.setUploaderId(String.valueOf(collectionId));
        }
        final String podcastArtwork = ApplePodcastsUtils.firstArtwork(podcast);
        if (!podcastArtwork.isEmpty()) {
            item.setUploaderAvatarUrl(podcastArtwork);
        }

        final String releaseDate = ApplePodcastsUtils.stringOrEmpty(episode, "releaseDate");
        if (!releaseDate.isEmpty()) {
            item.setTextualUploadDate(releaseDate);
            final OffsetDateTime parsed = ApplePodcastsUtils.parseDate(releaseDate);
            if (parsed != null) {
                item.setUploadDate(new DateWrapper(parsed));
            }
        }

        final String shortDescription = ApplePodcastsUtils.stringOrEmpty(episode, "shortDescription");
        if (!shortDescription.isEmpty()) {
            item.setShortDescription(ApplePodcastsUtils.stripHtml(shortDescription));
        }
        return item;
    }
}
