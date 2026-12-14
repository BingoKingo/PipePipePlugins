package org.pipepipe.plugins.nebula;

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
import java.util.List;

public class NebulaSearchExtractor extends SearchExtractor {
    public NebulaSearchExtractor(final StreamingService service, final SearchQueryHandler queryHandler) {
        super(service, queryHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader) {
    }

    @Nonnull
    @Override
    protected InfoItemsPage<InfoItem> getInitialPageInternal()
            throws IOException, ExtractionException {
        return search(getSearchString());
    }

    @Nonnull
    @Override
    protected InfoItemsPage<InfoItem> getPageInternal(@Nonnull final Page page)
            throws IOException, ExtractionException {
        return searchUrl(page.getUrl());
    }

    private InfoItemsPage<InfoItem> search(final String query) throws IOException, ExtractionException {
        if (query == null || query.isBlank()) {
            return new InfoItemsPage<>(List.of(), null, List.of());
        }
        final String encodedQuery = NebulaUtils.urlEncode(query);
        final String videoUrl = NebulaUtils.CONTENT_API + "/video_episodes/search/?include=&q="
                + encodedQuery;
        final String podcastUrl = NebulaUtils.CONTENT_API + "/podcast_episodes/search/?q="
                + encodedQuery;
        final String channelsUrl = NebulaUtils.CONTENT_API + "/video_channels/search/?include=&q="
                + encodedQuery;
        final String podcastChannelsUrl = NebulaUtils.CONTENT_API + "/podcast_channels/search/?q="
                + encodedQuery;

        final List<InfoItem> items = new ArrayList<>();
        final boolean includePodcasts = ((NebulaService) getService())
                .prefBoolean("include_podcasts", true);
        addStreams(items, NebulaUtils.getJson(getDownloader(), videoUrl, false));
        if (includePodcasts) {
            addStreams(items, NebulaUtils.getJson(getDownloader(), podcastUrl, true));
        }
        addChannels(items, NebulaUtils.getJson(getDownloader(), channelsUrl, false));
        if (includePodcasts) {
            addChannels(items, NebulaUtils.getJson(getDownloader(), podcastChannelsUrl, true));
        }
        return new InfoItemsPage<>(items, null, List.of());
    }

    private InfoItemsPage<InfoItem> searchUrl(@Nullable final String url)
            throws IOException, ExtractionException {
        if (url == null || url.isBlank()) {
            return InfoItemsPage.emptyPage();
        }

        final List<InfoItem> items = new ArrayList<>();
        final JsonObject response = NebulaUtils.getJson(getDownloader(), url, false);
        addStreams(items, response);
        addChannels(items, response);
        final String next = NebulaUtils.stringOrEmpty(response, "next");
        return new InfoItemsPage<>(items, next.isEmpty() ? null : new Page(next), List.of());
    }

    private void addStreams(final List<InfoItem> items, final JsonObject response) {
        for (final Object value : NebulaUtils.arrayOrEmpty(response, "results")) {
            if (value instanceof JsonObject) {
                final org.schabi.newpipe.extractor.stream.StreamInfoItem stream =
                        NebulaInfoItems.toStreamInfoItem((JsonObject) value, getServiceId());
                if (stream != null) {
                    items.add(stream);
                }
            }
        }
    }

    private void addChannels(final List<InfoItem> items, final JsonObject response) {
        for (final Object value : NebulaUtils.arrayOrEmpty(response, "results")) {
            if (!(value instanceof JsonObject)) {
                continue;
            }
            final JsonObject channel = (JsonObject) value;
            final String slug = NebulaUtils.stringOrEmpty(channel, "slug");
            if (slug.isEmpty()) {
                continue;
            }
            final ChannelInfoItem item = new ChannelInfoItem(getServiceId(),
                    NebulaUtils.channelUrl(slug), NebulaUtils.stringOrEmpty(channel, "title"));
            item.setDescription(NebulaUtils.stringOrEmpty(channel, "description"));
            item.setSubscriberCount(-1);
            item.setUploaderId(NebulaUtils.stringOrEmpty(channel, "id"));
            final JsonObject images = NebulaUtils.objectOrNull(channel, "images");
            if (images != null) {
                final JsonObject avatar = NebulaUtils.objectOrNull(images, "avatar");
                final String avatarUrl = NebulaUtils.stringOrEmpty(avatar, "src");
                if (!avatarUrl.isEmpty()) {
                    item.setThumbnailUrl(avatarUrl);
                } else {
                    final Object assetsObj = channel.get("assets");
                    if (assetsObj instanceof JsonObject) {
                        final String stripped = NebulaUtils.stringOrEmpty((JsonObject) assetsObj,
                                "stripped-original");
                        if (!stripped.isEmpty()) {
                            item.setThumbnailUrl(stripped);
                        }
                    }
                }
            }
            items.add(item);
        }
    }
}
