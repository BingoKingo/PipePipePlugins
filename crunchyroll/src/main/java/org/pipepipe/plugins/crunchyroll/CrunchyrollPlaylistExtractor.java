package org.pipepipe.plugins.crunchyroll;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler;
import org.schabi.newpipe.extractor.playlist.PlaylistExtractor;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class CrunchyrollPlaylistExtractor extends PlaylistExtractor {
    @Nullable
    private JsonObject season;
    @Nonnull
    private final List<StreamInfoItem> items = new ArrayList<>();

    public CrunchyrollPlaylistExtractor(final StreamingService service,
                                        final ListLinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String seasonId = getId();

        final JsonObject episodesResponse = CrunchyrollUtils.getJson(downloader,
                CrunchyrollUtils.BASE_URL + "/content/v2/cms/seasons/" + seasonId + "/episodes?"
                        + CrunchyrollUtils.localizationQuery());
        final List<JsonObject> episodes = CrunchyrollUtils.objectList(episodesResponse);
        items.addAll(CrunchyrollInfoItems.episodesToStreamInfoItems(episodes, getServiceId()));

        season = new JsonObject();
        if (!episodes.isEmpty()) {
            final JsonObject first = episodes.get(0);
            JsonObject metadata = CrunchyrollUtils.objectOrNull(first, "episode_metadata");
            if (metadata == null) {
                metadata = first;
            }
            season.put("series_id", CrunchyrollUtils.stringOrEmpty(metadata, "series_id"));
            season.put("series_title", CrunchyrollUtils.stringOrEmpty(metadata, "series_title"));
            season.put("series_slug_title",
                    CrunchyrollUtils.stringOrEmpty(metadata, "series_slug_title"));
            season.put("title", CrunchyrollUtils.stringOrEmpty(metadata, "season_title"));
            final String seasonNumber = CrunchyrollUtils.stringOrEmpty(metadata, "season_number");
            season.put("season_number", seasonNumber);
        }
    }

    @Nonnull
    @Override
    public String getName() throws ParsingException {
        final String title = CrunchyrollUtils.stringOrEmpty(season, "title");
        if (!title.isEmpty()) {
            return title;
        }
        final String number = CrunchyrollUtils.stringOrEmpty(season, "season_number");
        return number.isEmpty() ? getId() : "Season " + number;
    }

    @Nonnull
    @Override
    public String getUploaderUrl() {
        final String seriesId = CrunchyrollUtils.stringOrEmpty(season, "series_id");
        return seriesId.isEmpty() ? "" : CrunchyrollUtils.seriesUrl(seriesId,
                CrunchyrollUtils.stringOrEmpty(season, "series_slug_title"));
    }

    @Nonnull
    @Override
    public String getUploaderName() {
        return CrunchyrollUtils.stringOrEmpty(season, "series_title");
    }

    @Nonnull
    @Override
    public String getUploaderAvatarUrl() {
        return "";
    }

    @Override
    public boolean isUploaderVerified() {
        return false;
    }

    @Override
    public long getStreamCount() {
        return items.size();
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
