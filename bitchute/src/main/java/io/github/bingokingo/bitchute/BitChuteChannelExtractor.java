package io.github.bingokingo.bitchute;

import com.grack.nanojson.JsonArray;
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

public class BitChuteChannelExtractor extends ChannelExtractor {
    private static final int PAGE_SIZE = 20;

    private JsonObject channel = new JsonObject();

    public BitChuteChannelExtractor(final StreamingService service,
                                    final ListLinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        channel = BitChuteStreamExtractor.postJson(
                downloader,
                BitChuteUtils.API_URL + "/beta/channel",
                BitChuteStreamExtractor.request("channel_id", getId()));
    }

    @Nonnull
    @Override
    public String getName() throws ParsingException {
        final String name = BitChuteUtils.stringOrEmpty(channel, "channel_name").trim();
        return name.isEmpty() ? getId() : name;
    }

    @Nonnull
    @Override
    public String getAvatarUrl() {
        return BitChuteUtils.stringOrEmpty(channel, "thumbnail_url").trim();
    }

    @Nonnull
    @Override
    public String getBannerUrl() {
        return "";
    }

    @Override
    public long getSubscriberCount() {
        return BitChuteUtils.longOrDefault(channel, "subscriber_count", UNKNOWN_SUBSCRIBER_COUNT);
    }

    @Nonnull
    @Override
    public String getDescription() {
        return BitChuteUtils.stringOrEmpty(channel, "description");
    }

    @Override
    public boolean isVerified() {
        return false;
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getInitialPage()
            throws IOException, ExtractionException {
        return fetchVideos(0);
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getPage(@Nonnull final Page page)
            throws IOException, ExtractionException {
        return fetchVideos(parseOffset(page.getId()));
    }

    private InfoItemsPage<StreamInfoItem> fetchVideos(final int offset)
            throws IOException, ExtractionException {
        final JsonObject body = BitChuteStreamExtractor.postJson(
                getDownloader(),
                BitChuteUtils.API_URL + "/beta/channel/videos",
                channelVideosRequest(getId(), offset));

        final List<StreamInfoItem> items = new ArrayList<>();
        final JsonArray results = body.getArray("videos");
        if (results != null) {
            for (final Object result : results) {
                if (result instanceof JsonObject) {
                    final JsonObject video = (JsonObject) result;
                    if (video.get("channel") == null) {
                        video.put("channel", channelSummary());
                    }
                    items.add(BitChuteSearchExtractor.toStreamInfoItem(video, getServiceId()));
                }
            }
        }

        final int returnedCount = results == null ? 0 : results.size();
        final int total = BitChuteUtils.intOrDefault(channel, "video_count", -1);
        final int nextOffset = offset + returnedCount;
        Page nextPage = null;
        if (returnedCount > 0 && (total < 0 || nextOffset < total)) {
            nextPage = new Page(getUrl(), String.valueOf(nextOffset));
        }
        return new InfoItemsPage<>(items, nextPage, List.of());
    }

    private JsonObject channelSummary() throws ParsingException {
        final JsonObject summary = new JsonObject();
        summary.put("channel_id", getId());
        summary.put("channel_name", BitChuteUtils.stringOrEmpty(channel, "channel_name"));
        String channelUrl = BitChuteUtils.stringOrEmpty(channel, "channel_url");
        if (channelUrl.isEmpty()) {
            channelUrl = "/channel/" + getId() + "/";
        }
        summary.put("channel_url", channelUrl);
        summary.put("thumbnail_url", BitChuteUtils.stringOrEmpty(channel, "thumbnail_url"));
        return summary;
    }

    private static JsonObject channelVideosRequest(final String channelId, final int offset) {
        final JsonObject body = new JsonObject();
        body.put("channel_id", channelId);
        body.put("offset", offset);
        body.put("limit", PAGE_SIZE);
        return body;
    }

    private static int parseOffset(@Nullable final String value) {
        if (value == null || value.isBlank()) {
            return 0;
        }
        try {
            return Math.max(0, Integer.parseInt(value));
        } catch (final NumberFormatException e) {
            return 0;
        }
    }
}
