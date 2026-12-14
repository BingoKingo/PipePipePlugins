package org.pipepipe.plugins.nebula;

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
import java.util.List;

public class NebulaChannelExtractor extends ChannelExtractor {
    @Nullable
    private JsonObject channel;
    @Nonnull
    private final List<StreamInfoItem> items = new ArrayList<>();
    @Nullable
    private String nextPageUrl;

    public NebulaChannelExtractor(final StreamingService service, final ListLinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String slug = lastPathSegment(getLinkHandler().getOriginalUrl());
        if (slug.isEmpty()) {
            throw new ExtractionException("Invalid channel URL");
        }

        channel = NebulaUtils.getJson(downloader, NebulaUtils.CONTENT_API + "/content/" + slug,
                false);

        final String id = NebulaUtils.stringOrEmpty(channel, "id");
        if (id.isEmpty()) {
            return;
        }
        final boolean isVideoChannel = !"podcast_channel".equals(
                NebulaUtils.stringOrEmpty(channel, "type"));
        final String episodesUrl;
        if (isVideoChannel) {
            episodesUrl = NebulaUtils.CONTENT_API + "/video_channels/" + id
                    + "/video_episodes/?ordering=-published_at";
        } else {
            episodesUrl = NebulaUtils.CONTENT_API + "/podcast_channels/" + id
                    + "/podcast_episodes/?ordering=-published_at";
        }

        final JsonObject response = NebulaUtils.getJson(downloader, episodesUrl, !isVideoChannel);
        addResults(response);
        final String next = NebulaUtils.stringOrEmpty(response, "next");
        nextPageUrl = next.isEmpty() ? null : next;
    }

    private void addResults(final JsonObject response) {
        for (final Object value : NebulaUtils.arrayOrEmpty(response, "results")) {
            if (value instanceof JsonObject) {
                final StreamInfoItem stream = NebulaInfoItems.toStreamInfoItem((JsonObject) value,
                        getServiceId());
                if (stream != null) {
                    items.add(stream);
                }
            }
        }
    }

    static String lastPathSegment(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return "";
        }
        final String trimmed = url.trim();
        int end = trimmed.length();
        while (end > 0 && trimmed.charAt(end - 1) == '/') {
            end--;
        }
        final int slash = trimmed.lastIndexOf('/', end - 1);
        return slash >= 0 ? trimmed.substring(slash + 1, end) : trimmed.substring(0, end);
    }

    @Nonnull
    @Override
    public String getName() throws ParsingException {
        final String title = NebulaUtils.stringOrEmpty(channel, "title");
        return title.isEmpty() ? lastPathSegment(getLinkHandler().getOriginalUrl()) : title;
    }

    @Nonnull
    @Override
    public String getAvatarUrl() {
        final JsonObject images = NebulaUtils.objectOrNull(channel, "images");
        if (images != null) {
            final JsonObject avatar = NebulaUtils.objectOrNull(images, "avatar");
            final String src = NebulaUtils.stringOrEmpty(avatar, "src");
            if (!src.isEmpty()) {
                return src;
            }
        }
        final JsonObject assets = NebulaUtils.objectOrNull(channel, "assets");
        if (assets != null) {
            return NebulaUtils.stringOrEmpty(assets, "stripped-original");
        }
        return "";
    }

    @Nonnull
    @Override
    public String getBannerUrl() {
        final JsonObject images = NebulaUtils.objectOrNull(channel, "images");
        final JsonObject banner = NebulaUtils.objectOrNull(images, "banner");
        return NebulaUtils.stringOrEmpty(banner, "src");
    }

    @Override
    public long getSubscriberCount() {
        return -1;
    }

    @Nonnull
    @Override
    public String getDescription() {
        return NebulaUtils.stringOrEmpty(channel, "description");
    }

    @Override
    public boolean isVerified() {
        return false;
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getInitialPage() {
        final Page nextPage = nextPageUrl == null || nextPageUrl.isEmpty() ? null
                : new Page(nextPageUrl);
        return new InfoItemsPage<>(items, nextPage, List.of());
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getPage(@Nonnull final Page page)
            throws IOException, ExtractionException {
        if (page.getUrl() == null || page.getUrl().isBlank()) {
            return InfoItemsPage.emptyPage();
        }

        final List<StreamInfoItem> pageItems = new ArrayList<>();
        final JsonObject response = NebulaUtils.getJson(getDownloader(), page.getUrl(), true);
        for (final Object value : NebulaUtils.arrayOrEmpty(response, "results")) {
            if (value instanceof JsonObject) {
                final StreamInfoItem stream = NebulaInfoItems.toStreamInfoItem((JsonObject) value,
                        getServiceId());
                if (stream != null) {
                    pageItems.add(stream);
                }
            }
        }
        final String next = NebulaUtils.stringOrEmpty(response, "next");
        final Page nextPage = next.isEmpty() ? null : new Page(next);
        return new InfoItemsPage<>(pageItems, nextPage, List.of());
    }
}
