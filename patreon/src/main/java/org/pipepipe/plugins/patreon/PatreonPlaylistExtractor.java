package org.pipepipe.plugins.patreon;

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

public class PatreonPlaylistExtractor extends PlaylistExtractor {
    private static final Pattern COLLECTION_URL = Pattern.compile(
            "https://(?:www\\.)?patreon\\.com/cw/([^/?#]+)/collections\\?(?:[^#]*&)?collection_id=(\\d+)",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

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

    public PatreonPlaylistExtractor(final StreamingService service, final ListLinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String url = getLinkHandler().getOriginalUrl() == null ? ""
                : getLinkHandler().getOriginalUrl();
        final Matcher matcher = COLLECTION_URL.matcher(url);
        if (!matcher.find()) {
            throw new ExtractionException("Invalid collection url");
        }
        final String vanity = matcher.group(1);
        final String collectionId = matcher.group(2);

        final String channelUrl = PatreonUtils.channelUrl(vanity);

        JsonObject campaign = PatreonUtils.findCampaignByVanity(downloader, vanity);
        if (campaign == null) {
            throw new ExtractionException("Channel not found");
        }
        final String campaignId = PatreonUtils.stringOrEmpty(campaign, "id");
        if (campaignId.isEmpty()) {
            throw new ExtractionException("Campaign id missing");
        }

        final JsonObject context = PatreonChannelExtractor.contextFromCampaign(campaign, vanity);
        uploaderName = PatreonInfoItems.firstNonEmpty(
                PatreonUtils.stringOrEmpty(context, "name"), PatreonUtils.attr(campaign, "name"));
        uploaderUrl = PatreonInfoItems.firstNonEmpty(PatreonUtils.stringOrEmpty(context, "url"),
                channelUrl);
        uploaderAvatarUrl = PatreonUtils.stringOrEmpty(context, "thumbnail");


        final String collectionsUrl = PatreonUtils.API + "/campaigns/" + campaignId + "?include=collections";
        final JsonObject collectionsResponse = PatreonUtils.getJson(downloader, collectionsUrl, true);
        JsonObject collection = null;
        final JsonArray included = PatreonUtils.arrayOrEmpty(collectionsResponse, "included");
        for (final Object value : included) {
            if (value instanceof JsonObject) {
                final JsonObject item = (JsonObject) value;
                if ("collection".equals(PatreonUtils.stringOrEmpty(item, "type"))
                        && collectionId.equals(PatreonUtils.stringOrEmpty(item, "id"))) {
                    collection = item;
                    break;
                }
            }
        }
        if (collection == null) {
            throw new ExtractionException("Collection not found");
        }
        final JsonObject collectionAttributes = PatreonUtils.objectOrNull(collection, "attributes");
        name = PatreonInfoItems.firstNonEmpty(PatreonUtils.stringOrEmpty(collectionAttributes,
                "title"), "Collection");
        final JsonObject collectionThumbnail = PatreonUtils.objectOrNull(collectionAttributes,
                "thumbnail");
        thumbnail = PatreonInfoItems.firstNonEmpty(
                PatreonUtils.stringOrEmpty(collectionThumbnail, "thumbnail_large"),
                PatreonInfoItems.firstNonEmpty(PatreonUtils.stringOrEmpty(collectionThumbnail,
                        "original"), PatreonUtils.stringOrEmpty(collectionThumbnail, "thumbnail")));

        final JsonObject response = PatreonChannelExtractor.getPosts(downloader, campaignId, null,
                collectionId, null);

        for (final JsonObject post : PatreonUtils.dataObjects(response)) {
            final StreamInfoItem stream = PatreonChannelExtractor.postToStreamInfoItem(post, context,
                    response, getServiceId());
            if (stream != null) {
                items.add(stream);
            }
        }
        final JsonObject links = PatreonUtils.objectOrNull(response, "links");
        final String next = PatreonUtils.stringOrEmpty(links, "next");
        nextPageUrl = next.isEmpty() ? null : next;
        streamCount = items.size();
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
        return streamCount;
    }

    @Nonnull
    @Override
    public String getThumbnailUrl() {
        return thumbnail;
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getInitialPage() {
        return new InfoItemsPage<>(items, nextPageUrl == null ? null : new Page(nextPageUrl, ""),
                List.of());
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getPage(@Nonnull final Page page)
            throws IOException, ExtractionException {
        if (page.getUrl() == null || page.getUrl().isBlank()) {
            return InfoItemsPage.emptyPage();
        }

        final JsonObject response = PatreonUtils.getJson(getDownloader(), page.getUrl(), true);
        final List<StreamInfoItem> pageItems = new ArrayList<>();
        for (final JsonObject post : PatreonUtils.dataObjects(response)) {
            final StreamInfoItem stream = PatreonChannelExtractor.postToStreamInfoItem(post,
                    new JsonObject(), response, getServiceId());
            if (stream != null) {
                pageItems.add(stream);
            }
        }
        final JsonObject links = PatreonUtils.objectOrNull(response, "links");
        final String next = PatreonUtils.stringOrEmpty(links, "next");
        return new InfoItemsPage<>(pageItems, next.isEmpty() ? null : new Page(next, ""), List.of());
    }
}
