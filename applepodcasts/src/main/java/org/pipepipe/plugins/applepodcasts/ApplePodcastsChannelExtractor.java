package org.pipepipe.plugins.applepodcasts;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.channel.ChannelExtractor;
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
    @Nullable
    private JsonObject podcast;
    @Nullable
    private JsonArray episodes;

    public ApplePodcastsChannelExtractor(final StreamingService service,
                                         final ListLinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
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
        return ApplePodcastsUtils.firstArtwork(podcast);
    }

    @Nonnull
    @Override
    public String getBannerUrl() {
        return "";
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
        final List<StreamInfoItem> items = new ArrayList<>();
        if (episodes != null) {
            for (final Object result : episodes) {
                if (result instanceof JsonObject) {
                    try {
                        items.add(toStreamInfoItem((JsonObject) result, getServiceId(), podcast));
                    } catch (final ParsingException e) {

                    }
                }
            }
        }
        return new InfoItemsPage<>(items, null, List.of());
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getPage(@Nonnull final Page page) {
        return InfoItemsPage.emptyPage();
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
        if (!artwork.isEmpty()) {
            item.setThumbnailUrl(artwork);
        }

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
