package org.pipepipe.plugins.patreon;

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

public class PatreonChannelExtractor extends ChannelExtractor {
    @Nullable
    private JsonObject campaign;
    @Nonnull
    private final List<StreamInfoItem> items = new ArrayList<>();
    @Nullable
    private String nextPageUrl;

    public PatreonChannelExtractor(final StreamingService service, final ListLinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String vanity = getId();
        if (vanity.chars().allMatch(Character::isDigit)) {
            campaign = PatreonUtils.findCampaignByUserId(downloader, vanity);
        } else {
            campaign = PatreonUtils.findCampaignByVanity(downloader, vanity);
        }
        if (campaign == null) {
            throw new ExtractionException("Channel not found");
        }
        final String campaignId = PatreonUtils.stringOrEmpty(campaign, "id");
        if (campaignId.isEmpty()) {
            return;
        }

        final JsonObject context = contextFromCampaign(campaign, vanity);
        final JsonObject response = getPosts(downloader, campaignId, null, null, null);
        addPosts(response, context);
        final JsonObject links = PatreonUtils.objectOrNull(response, "links");
        final String next = PatreonUtils.stringOrEmpty(links, "next");
        nextPageUrl = next.isEmpty() ? null : next;
    }

    static JsonObject contextFromCampaign(final JsonObject campaign, final String vanity) {
        final JsonObject attributes = PatreonUtils.objectOrNull(campaign, "attributes");
        final JsonObject context = new JsonObject();
        context.put("name", PatreonUtils.attr(campaign, "name"));
        String url = PatreonUtils.attr(campaign, "vanity").isEmpty() ? vanity
                : PatreonUtils.attr(campaign, "vanity");
        context.put("url", PatreonUtils.channelUrl(url));
        context.put("thumbnail", PatreonUtils.stringOrEmpty(attributes, "avatar_photo_url"));
        if (context.getString("thumbnail", "").isEmpty()) {
            final JsonObject avatarImages = PatreonUtils.objectOrNull(attributes,
                    "avatar_photo_image_urls");
            context.put("thumbnail", PatreonUtils.stringOrEmpty(avatarImages, "thumbnail"));
        }
        context.put("subscribers", PatreonUtils.longOrDefault(attributes, "patron_count", 0));
        return context;
    }

    static JsonObject getPosts(final Downloader downloader, final String campaignId,
                               @Nullable final String nextPage, @Nullable final String collectionId,
                               @Nullable final String searchQuery) throws IOException, ExtractionException {
        if (nextPage != null && !nextPage.isEmpty()) {
            return PatreonUtils.getJson(downloader, nextPage, true);
        }
        final StringBuilder url = new StringBuilder(PatreonUtils.API + "/posts?");
        url.append(PatreonUtils.query("filter[campaign_id]", campaignId));
        if (collectionId != null && !collectionId.isEmpty()) {
            url.append('&').append(PatreonUtils.query("filter[collection_id]", collectionId));
            url.append("&filter%5Bmedia_types%5D=video%2Caudio");
        }
        if (searchQuery != null && !searchQuery.isEmpty()) {
            url.append('&').append(PatreonUtils.query("filter[search_query]", searchQuery));
        }
        url.append("&include=images%2Cmedia%2Cattachments_media");
        url.append("&filter%5Bcontains_exclusive_posts%5D=true");
        url.append(collectionId == null ? "&sort=-published_at" : "&sort=collection_order");
        url.append("&fields%5Bpost%5D=title%2Ccontent%2Ccontent_json_string%2Cteaser_text%2C"
                + "post_type%2Cpost_file%2Cembed%2Cimage%2Cpost_metadata%2Cpublished_at%2Curl%2C"
                + "like_count%2Ccurrent_user_can_view%2Cthumbnail");
        url.append("&fields%5Bmedia%5D=id%2Cimage_urls%2Cdisplay%2Cdownload_url%2Cmetadata%2C"
                + "file_name%2Cstate");
        return PatreonUtils.getJson(downloader, url.toString(), true);
    }

    private void addPosts(final JsonObject response, final JsonObject context) {
        for (final JsonObject post : PatreonUtils.dataObjects(response)) {
            final StreamInfoItem stream = postToStreamInfoItem(post, context, response, getServiceId());
            if (stream != null) {
                items.add(stream);
            }
        }
    }

    @Nullable
    static StreamInfoItem postToStreamInfoItem(final JsonObject post, final JsonObject context,
                                               final JsonObject response, final int serviceId) {
        final String postType = PatreonUtils.attr(post, "post_type");
        final boolean typeSupported = "video_external_file".equals(postType)
                || "video_embed".equals(postType) || "podcast".equals(postType)
                || "audio_file".equals(postType);
        if (!typeSupported) {
            return null;
        }
        final JsonObject postFile = PatreonUtils.attrObject(post, "post_file");
        final String postFileUrl = PatreonUtils.stringOrEmpty(postFile, "url");
        if (postFileUrl.isEmpty()) {

            return null;
        }
        return PatreonInfoItems.toStreamInfoItem(post, serviceId, context);
    }

    @Nonnull
    @Override
    public String getName() throws ParsingException {
        final String name = PatreonUtils.attr(campaign, "name");
        return name.isEmpty() ? getId() : name;
    }

    @Nonnull
    @Override
    public String getAvatarUrl() {
        final JsonObject attributes = PatreonUtils.objectOrNull(campaign, "attributes");
        final String url = PatreonUtils.stringOrEmpty(attributes, "avatar_photo_url");
        if (!url.isEmpty()) {
            return url;
        }
        final JsonObject images = PatreonUtils.objectOrNull(attributes, "avatar_photo_image_urls");
        return PatreonUtils.stringOrEmpty(images, "thumbnail");
    }

    @Nonnull
    @Override
    public String getBannerUrl() {
        final JsonObject attributes = PatreonUtils.objectOrNull(campaign, "attributes");
        String url = PatreonUtils.stringOrEmpty(attributes, "image_url");
        if (url.isEmpty()) {
            url = PatreonUtils.stringOrEmpty(attributes, "cover_photo_url");
        }
        if (url.isEmpty()) {
            final JsonObject coverImages = PatreonUtils.objectOrNull(attributes,
                    "cwh_cover_image_urls");
            url = PatreonUtils.stringOrEmpty(coverImages, "large");
        }
        return url;
    }

    @Override
    public long getSubscriberCount() {
        return PatreonUtils.longOrDefault(PatreonUtils.objectOrNull(campaign, "attributes"),
                "patron_count", -1);
    }

    @Nonnull
    @Override
    public String getDescription() {
        final JsonObject attributes = PatreonUtils.objectOrNull(campaign, "attributes");
        final String description = PatreonUtils.stringOrEmpty(attributes, "description");
        return description.isEmpty() ? PatreonUtils.stringOrEmpty(attributes, "summary")
                : description;
    }

    @Override
    public boolean isVerified() {
        return false;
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
        final String vanity = getId();
        final JsonObject context = campaign == null ? new JsonObject()
                : contextFromCampaign(campaign, vanity);
        for (final JsonObject post : PatreonUtils.dataObjects(response)) {
            final StreamInfoItem stream = postToStreamInfoItem(post, context, response, getServiceId());
            if (stream != null) {
                pageItems.add(stream);
            }
        }
        final JsonObject links = PatreonUtils.objectOrNull(response, "links");
        final String next = PatreonUtils.stringOrEmpty(links, "next");
        return new InfoItemsPage<>(pageItems, next.isEmpty() ? null : new Page(next, ""), List.of());
    }
}
