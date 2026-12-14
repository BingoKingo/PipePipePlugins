package io.github.bingokingo.bitchute;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandler;
import org.schabi.newpipe.extractor.search.SearchExtractor;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class BitChuteSearchExtractor extends SearchExtractor {
    private static final int PAGE_SIZE = 20;

    public BitChuteSearchExtractor(final StreamingService service,
                                   final SearchQueryHandler queryHandler) {
        super(service, queryHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
    }

    @Nonnull
    @Override
    protected InfoItemsPage<InfoItem> getInitialPageInternal()
            throws IOException, ExtractionException {
        if (getSearchString().isBlank()) {
            return new InfoItemsPage<>(List.of(), null, List.of());
        }
        return fetchPage(0);
    }

    @Nonnull
    @Override
    protected InfoItemsPage<InfoItem> getPageInternal(@Nonnull final Page page)
            throws IOException, ExtractionException {
        if (getSearchString().isBlank()) {
            return new InfoItemsPage<>(List.of(), null, List.of());
        }
        return fetchPage(parseOffset(page.getId()));
    }

    private InfoItemsPage<InfoItem> fetchPage(final int offset) throws IOException, ExtractionException {
        final JsonObject body = BitChuteStreamExtractor.postJson(
                getDownloader(),
                BitChuteUtils.API_URL + "/beta/search/videos",
                searchRequest(getSearchString(), offset,
                        ((BitChuteService) getService()).prefBoolean("allow_nsfw", false)));

        final List<InfoItem> items = new ArrayList<>();
        final JsonArray results = body.getArray("videos");
        if (results != null) {
            for (final Object result : results) {
                if (result instanceof JsonObject) {
                    items.add(toStreamInfoItem((JsonObject) result, getServiceId()));
                }
            }
        }

        final int returnedCount = results == null ? 0 : results.size();
        final int total = BitChuteUtils.intOrDefault(body, "video_count", -1);
        final int nextOffset = offset + returnedCount;
        Page nextPage = null;
        if (returnedCount > 0 && (total < 0 || nextOffset < total)) {
            nextPage = new Page(getSearchString(), String.valueOf(nextOffset));
        }
        return new InfoItemsPage<>(items, nextPage, List.of());
    }

    private static JsonObject searchRequest(final String query, final int offset,
                                              final boolean allowNsfw) {
        final JsonObject body = new JsonObject();
        body.put("offset", offset);
        body.put("limit", PAGE_SIZE);
        body.put("query", query);
        body.put("kind", "video");
        body.put("sensitivity_id", allowNsfw ? "all" : "normal");
        body.put("sort", "");
        body.put("duration", "");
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

    static StreamInfoItem toStreamInfoItem(final JsonObject video, final int serviceId)
            throws ParsingException {
        final String id = BitChuteUtils.stringOrEmpty(video, "video_id").trim();
        String url = BitChuteUtils.resolveUrl(
                BitChuteUtils.stringOrEmpty(video, "video_url"), BitChuteUtils.BASE_URL);
        if (url == null && !id.isEmpty()) {
            url = BitChuteUtils.canonicalVideoUrl(id);
        }
        if (url == null || url.isEmpty()) {
            throw new ParsingException("BitChute search result has no video URL");
        }

        final String name = BitChuteUtils.stringOrEmpty(video, "video_name").trim();
        final StreamInfoItem item = new StreamInfoItem(serviceId, url, name, StreamType.VIDEO_STREAM);
        item.setDuration(BitChuteUtils.parseDuration(BitChuteUtils.stringOrEmpty(video, "duration")));
        item.setViewCount(BitChuteUtils.longOrDefault(video, "view_count", -1L));
        item.setThumbnailUrl(BitChuteUtils.stringOrEmpty(video, "thumbnail_url").trim());

        final JsonObject channel = BitChuteUtils.objectOrNull(video, "channel");
        item.setUploaderName(BitChuteUtils.stringOrEmpty(channel, "channel_name").trim());
        final String uploaderUrl = BitChuteUtils.resolveUrl(
                BitChuteUtils.stringOrEmpty(channel, "channel_url"), BitChuteUtils.BASE_URL);
        if (uploaderUrl != null) {
            item.setUploaderUrl(uploaderUrl);
        }
        item.setUploaderAvatarUrl(BitChuteUtils.stringOrEmpty(channel, "thumbnail_url").trim());
        item.setUploaderId(BitChuteUtils.stringOrEmpty(channel, "channel_id").trim());
        item.setUploaderVerified(false);

        final String createdAt = BitChuteUtils.stringOrEmpty(video, "date_published").trim();
        if (!createdAt.isEmpty()) {
            item.setTextualUploadDate(createdAt);
            item.setUploadDate(BitChuteUtils.parseDate(createdAt));
        }
        return item;
    }
}
