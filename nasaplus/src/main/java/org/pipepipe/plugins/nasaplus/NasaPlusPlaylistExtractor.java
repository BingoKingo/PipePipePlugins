package org.pipepipe.plugins.nasaplus;

import com.grack.nanojson.JsonArray;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class NasaPlusPlaylistExtractor extends PlaylistExtractor {
    private static final Pattern SERIES_URL_REGEX = Pattern.compile(
            "plus\\.nasa\\.gov/series/([^/?#]+)", Pattern.CASE_INSENSITIVE);

    @Nonnull
    private final List<StreamInfoItem> items = new ArrayList<>();
    @Nonnull
    private String name = "";
    private long streamCount = -1;

    public NasaPlusPlaylistExtractor(final StreamingService service, final ListLinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String url = getLinkHandler().getOriginalUrl() == null ? ""
                : getLinkHandler().getOriginalUrl();
        final Matcher matcher = SERIES_URL_REGEX.matcher(url);
        if (!matcher.find()) {
            throw new ExtractionException("Invalid playlist URL: " + url);
        }
        final String slug = matcher.group(1);
        final JsonObject series = NasaPlusChannelExtractor.findSeriesBySlug(downloader, slug);
        if (series == null) {
            throw new ExtractionException("Series not found: " + slug);
        }
        name = NasaPlusUtils.stringOrEmpty(series, "name").isEmpty()
                ? slug : NasaPlusUtils.stringOrEmpty(series, "name");
        streamCount = NasaPlusUtils.longOrDefault(series, "count", -1);
        final String seriesId = NasaPlusUtils.stringOrEmpty(series, "id");
        if (seriesId.isEmpty()) {
            return;
        }

        final JsonObject envelope = NasaPlusUtils.getJson(downloader, NasaPlusUtils.API_BASE_URL
                + "/video?per_page=" + NasaPlusUtils.ITEMS_PER_PAGE + "&page=1&orderby=date"
                + "&order=asc&_envelope=1&series=" + seriesId);
        final Object body = envelope.get("body");
        if (body instanceof JsonArray) {
            for (final Object value : (JsonArray) body) {
                if (value instanceof JsonObject) {
                    final StreamInfoItem stream = NasaPlusInfoItems.videoToStreamInfoItem(
                            (JsonObject) value, getServiceId());
                    if (stream != null) {
                        items.add(stream);
                    }
                }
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
        return NasaPlusUtils.BASE_URL;
    }

    @Nonnull
    @Override
    public String getUploaderName() {
        return "NASA+";
    }

    @Nonnull
    @Override
    public String getUploaderAvatarUrl() {
        return NasaPlusUtils.BASE_URL + "/favicon.ico";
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
        return "";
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
