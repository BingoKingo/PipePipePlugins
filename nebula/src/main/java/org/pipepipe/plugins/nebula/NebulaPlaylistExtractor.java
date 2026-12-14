package org.pipepipe.plugins.nebula;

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

public class NebulaPlaylistExtractor extends PlaylistExtractor {
    @Nonnull
    private String name = "";
    @Nonnull
    private String uploaderName = "";
    @Nonnull
    private String uploaderUrl = "";
    @Nonnull
    private String uploaderAvatarUrl = "";
    @Nonnull
    private String thumbnail = "";
    private long streamCount = -1;
    @Nonnull
    private final List<StreamInfoItem> items = new ArrayList<>();
    @Nullable
    private String nextPageUrl;

    public NebulaPlaylistExtractor(final StreamingService service, final ListLinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String playlistId = getId();
        final String url = NebulaUtils.CONTENT_API + "/video_playlists/" + playlistId
                + "/video_episodes/";

        final JsonObject response = NebulaUtils.getJson(downloader, url, false);
        addResults(response);
        final String next = NebulaUtils.stringOrEmpty(response, "next");
        nextPageUrl = next.isEmpty() ? null : next;


        final List<JsonObject> firstPageResults = results(response);
        if (!firstPageResults.isEmpty()) {
            final JsonObject firstVideo = firstPageResults.get(0);
            final String channelSlug = NebulaUtils.stringOrEmpty(firstVideo, "channel_slug");
            if (!channelSlug.isEmpty()) {
                try {
                    final JsonObject channelResponse = NebulaUtils.getJson(downloader,
                            NebulaUtils.CONTENT_API + "/content/" + channelSlug, false);
                    uploaderName = NebulaUtils.stringOrEmpty(channelResponse, "title");
                    final String slug = NebulaUtils.stringOrEmpty(channelResponse, "slug");
                    uploaderUrl = NebulaUtils.channelUrl(slug.isEmpty() ? channelSlug : slug);
                    final JsonObject images = NebulaUtils.objectOrNull(channelResponse, "images");
                    final JsonObject avatar = NebulaUtils.objectOrNull(images, "avatar");
                    uploaderAvatarUrl = NebulaUtils.stringOrEmpty(avatar, "src");
                    final JsonObject featured = NebulaUtils.objectOrNull(images, "featured");
                    thumbnail = NebulaUtils.stringOrEmpty(featured, "src");
                    if (thumbnail.isEmpty()) {
                        thumbnail = uploaderAvatarUrl;
                    }
                    for (final Object value : NebulaUtils.arrayOrEmpty(channelResponse, "playlists")) {
                        if (value instanceof JsonObject) {
                            final JsonObject playlist = (JsonObject) value;
                            if (playlistId.equals(NebulaUtils.stringOrEmpty(playlist, "id"))) {
                                name = NebulaUtils.stringOrEmpty(playlist, "title");
                                break;
                            }
                        }
                    }
                } catch (final IOException | ExtractionException e) {

                }
            }
        }
        streamCount = items.size();
    }

    private static List<JsonObject> results(final JsonObject response) {
        final List<JsonObject> out = new ArrayList<>();
        for (final Object value : NebulaUtils.arrayOrEmpty(response, "results")) {
            if (value instanceof JsonObject) {
                out.add((JsonObject) value);
            }
        }
        return out;
    }

    private void addResults(final JsonObject response) {
        for (final JsonObject content : results(response)) {
            final StreamInfoItem stream = NebulaInfoItems.toStreamInfoItem(content, getServiceId());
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
        return uploaderUrl;
    }

    @Nonnull
    @Override
    public String getUploaderName() {
        return uploaderName;
    }

    @Nonnull
    @Override
    public String getUploaderAvatarUrl() {
        return uploaderAvatarUrl;
    }

    @Override
    public boolean isUploaderVerified() {
        return false;
    }

    @Override
    public long getStreamCount() {
        return streamCount < 0 ? items.size() : streamCount;
    }

    @Nonnull
    @Override
    public String getThumbnailUrl() {
        return thumbnail;
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getInitialPage() {
        final Page next = nextPageUrl == null ? null : new Page(nextPageUrl);
        return new InfoItemsPage<>(items, next, List.of());
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getPage(@Nonnull final Page page)
            throws IOException, ExtractionException {
        if (page.getUrl() == null || page.getUrl().isBlank()) {
            return InfoItemsPage.emptyPage();
        }
        final List<StreamInfoItem> pageItems = new ArrayList<>();
        final JsonObject response = NebulaUtils.getJson(getDownloader(), page.getUrl(), false);
        for (final JsonObject content : results(response)) {
            final StreamInfoItem stream = NebulaInfoItems.toStreamInfoItem(content, getServiceId());
            if (stream != null) {
                pageItems.add(stream);
            }
        }
        final String next = NebulaUtils.stringOrEmpty(response, "next");
        return new InfoItemsPage<>(pageItems, next.isEmpty() ? null : new Page(next), List.of());
    }
}
