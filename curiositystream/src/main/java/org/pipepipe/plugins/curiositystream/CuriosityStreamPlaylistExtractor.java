package org.pipepipe.plugins.curiositystream;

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
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CuriosityStreamPlaylistExtractor extends PlaylistExtractor {
    private static final Pattern SERIES_URL = Pattern.compile(
            "^https://curiositystream\\.com/series/(\\d+)/?", Pattern.CASE_INSENSITIVE);

    @Nonnull
    private final List<StreamInfoItem> items = new ArrayList<>();
    @Nonnull
    private String name = "";
    @Nonnull
    private String thumbnail = "";
    @Nonnull
    private String description = "";
    private long streamCount = -1;

    public CuriosityStreamPlaylistExtractor(final StreamingService service,
                                            final ListLinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String url = getLinkHandler().getOriginalUrl() == null ? ""
                : getLinkHandler().getOriginalUrl();
        final Matcher matcher = SERIES_URL.matcher(url);
        if (!matcher.find()) {
            throw new ExtractionException("Invalid Collection URL");
        }
        final String seriesId = matcher.group(1);

        final JsonObject response = CuriosityStreamUtils.getJson(downloader,
                CuriosityStreamUtils.API_V2 + "/series/" + seriesId);
        final JsonObject collection = CuriosityStreamUtils.objectOrNull(response, "data");
        if (collection == null) {
            throw new ExtractionException("Collection not found");
        }

        name = CuriosityStreamUtils.stringOrEmpty(collection, "title");
        if (name.isEmpty()) {
            name = seriesId;
        }
        description = CuriosityStreamUtils.stringOrEmpty(collection, "description");
        thumbnail = CuriosityStreamUtils.stringOrEmpty(collection, "image_large");
        if (thumbnail.isEmpty()) {
            thumbnail = CuriosityStreamUtils.stringOrEmpty(collection, "image_medium");
        }

        final List<JsonObject> media = new ArrayList<>();
        for (final Object value : CuriosityStreamUtils.arrayOrEmpty(collection, "media")) {
            if (value instanceof JsonObject) {
                media.add((JsonObject) value);
            }
        }
        media.sort(Comparator.comparingLong(
                (JsonObject m) -> CuriosityStreamUtils.longOrDefault(m, "collection_order", 0)));

        streamCount = CuriosityStreamUtils.longOrDefault(collection, "media_count",
                media.size());

        for (final JsonObject m : media) {
            final StreamInfoItem stream = CuriosityStreamInfoItems.mediaToStreamInfoItem(m,
                    getServiceId(), collection);
            if (stream != null) {
                items.add(stream);
            }
        }
    }

    @Nonnull
    @Override
    public String getName() throws ParsingException {
        return name.isEmpty() ? getId() : name;
    }

    @Nonnull
    @Override
    public String getUploaderUrl() {
        final String id = extractSeriesId();
        return id == null ? CuriosityStreamUtils.BASE_URL : CuriosityStreamUtils.seriesUrl(id);
    }

    @Nonnull
    @Override
    public String getUploaderName() {
        return name;
    }

    @Nonnull
    @Override
    public String getUploaderAvatarUrl() {
        return thumbnail;
    }

    @Override
    public boolean isUploaderVerified() {
        return false;
    }

    @Override
    public long getStreamCount() {
        return streamCount;
    }

    @Nonnull
    @Override
    public String getThumbnailUrl() {
        return thumbnail;
    }

    @Nullable
    private String extractSeriesId() {
        final String url = getLinkHandler().getOriginalUrl();
        if (url == null) {
            return null;
        }
        final Matcher matcher = SERIES_URL.matcher(url);
        return matcher.find() ? matcher.group(1) : null;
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
