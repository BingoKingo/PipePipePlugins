package org.pipepipe.plugins.crunchyroll;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.channel.ChannelExtractor;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class CrunchyrollChannelExtractor extends ChannelExtractor {
    @Nullable
    private JsonObject series;
    @Nonnull
    private final List<StreamInfoItem> items = new ArrayList<>();

    public CrunchyrollChannelExtractor(final StreamingService service,
                                       final ListLinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String seriesId = getId();

        final JsonObject seriesResponse = CrunchyrollUtils.getJson(downloader,
                CrunchyrollUtils.objectUrl(seriesId));
        series = CrunchyrollUtils.firstObject(seriesResponse);

        final JsonObject seasonsResponse = CrunchyrollUtils.getJson(downloader,
                CrunchyrollUtils.BASE_URL + "/content/v2/cms/series/" + seriesId + "/seasons?"
                        + CrunchyrollUtils.localizationQuery());
        final List<JsonObject> seasons = CrunchyrollUtils.objectList(seasonsResponse);
        Collections.reverse(seasons);

        for (final JsonObject season : seasons) {
            final String seasonId = CrunchyrollUtils.stringOrEmpty(season, "id");
            if (seasonId.isEmpty()) {
                continue;
            }
            try {
                final JsonObject episodesResponse = CrunchyrollUtils.getJson(downloader,
                        CrunchyrollUtils.BASE_URL + "/content/v2/cms/seasons/" + seasonId
                                + "/episodes?" + CrunchyrollUtils.localizationQuery());
                final List<JsonObject> episodes = CrunchyrollUtils.objectList(episodesResponse);
                items.addAll(CrunchyrollInfoItems.episodesToStreamInfoItems(episodes,
                        getServiceId()));
            } catch (final IOException | ExtractionException e) {

            }
        }
    }

    @Nonnull
    @Override
    public String getName() throws ParsingException {
        final String title = CrunchyrollUtils.stringOrEmpty(series, "title");
        return title.isEmpty() ? getId() : title;
    }

    @Nonnull
    @Override
    public String getAvatarUrl() {
        final String avatar = CrunchyrollUtils.imageUrl(
                CrunchyrollUtils.objectOrNull(series, "images"), "poster_tall");
        return avatar;
    }

    @Nonnull
    @Override
    public String getBannerUrl() {
        return CrunchyrollUtils.imageUrl(CrunchyrollUtils.objectOrNull(series, "images"),
                "poster_wide");
    }

    @Override
    public long getSubscriberCount() {
        return UNKNOWN_SUBSCRIBER_COUNT;
    }

    @Nonnull
    @Override
    public String getDescription() {
        return CrunchyrollUtils.stringOrEmpty(series, "description");
    }

    @Override
    public boolean isVerified() {
        return false;
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getInitialPage() {
        return new InfoItemsPage<>(items, null, List.of());
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getPage(@Nonnull final Page page) {
        return InfoItemsPage.emptyPage();
    }
}
