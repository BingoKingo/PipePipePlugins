package org.pipepipe.plugins.patreon;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.channel.ChannelInfoItem;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandler;
import org.schabi.newpipe.extractor.search.SearchExtractor;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class PatreonSearchExtractor extends SearchExtractor {
    private static final int SEARCH_PAGE_SIZE = 20;

    public PatreonSearchExtractor(final StreamingService service, final SearchQueryHandler queryHandler) {
        super(service, queryHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader) {
    }

    @Nonnull
    @Override
    protected InfoItemsPage<InfoItem> getInitialPageInternal()
            throws IOException, ExtractionException {
        return search(getSearchString(), null, true);
    }

    @Nonnull
    @Override
    protected InfoItemsPage<InfoItem> getPageInternal(@Nonnull final Page page)
            throws IOException, ExtractionException {

        return search(getSearchString(), page.getId(), false);
    }

    private InfoItemsPage<InfoItem> search(final String query, @Nullable final String cursor,
                                           final boolean includeChannels)
            throws IOException, ExtractionException {
        final List<InfoItem> items = new ArrayList<>();
        if (query == null || query.isBlank()) {
            return new InfoItemsPage<>(items, null, List.of());
        }
        if (includeChannels) {
            items.addAll(searchChannels(query, 1));
        }
        final PostsPage postsPage = searchPosts(query, cursor == null ? "" : cursor);
        items.addAll(postsPage.items);
        return new InfoItemsPage<>(items,
                postsPage.cursor == null ? null : new Page("patreon-search", postsPage.cursor),
                List.of());
    }

    private List<ChannelInfoItem> searchChannels(final String query, final int page)
            throws IOException, ExtractionException {
        final List<ChannelInfoItem> channels = new ArrayList<>();
        final String url = PatreonUtils.URL_SEARCH_CREATORS + "?" + PatreonUtils.query("q", query)
                + "&page%5Bnumber%5D=" + page + "&json-api-version=1.0&includes=%5B%5D";
        final JsonObject response = PatreonUtils.getJson(getDownloader(), url, false);
        for (final JsonObject item : PatreonUtils.dataObjects(response)) {
            final String id = PatreonUtils.stringOrEmpty(item, "id");
            if (!id.startsWith("campaign_")) {
                continue;
            }
            final JsonObject attributes = PatreonUtils.objectOrNull(item, "attributes");
            final String name = PatreonUtils.stringOrEmpty(attributes, "name");
            final String channelUrl = PatreonUtils.stringOrEmpty(attributes, "url");
            if (name.isEmpty() && channelUrl.isEmpty()) {
                continue;
            }
            final ChannelInfoItem channel = new ChannelInfoItem(getServiceId(),
                    channelUrl.isEmpty() ? PatreonUtils.BASE_URL : channelUrl,
                    name.isEmpty() ? id.substring("campaign_".length()) : name);
            final String avatar = PatreonUtils.stringOrEmpty(attributes, "avatar_photo_url");
            if (!avatar.isEmpty()) {
                channel.setThumbnailUrl(avatar);
            }
            channel.setSubscriberCount(PatreonUtils.longOrDefault(attributes, "patron_count", -1));
            channel.setUploaderId(id.substring("campaign_".length()));
            channels.add(channel);
        }
        return channels;
    }

    private PostsPage searchPosts(final String query, final String cursor)
            throws IOException, ExtractionException {
        final List<StreamInfoItem> items = new ArrayList<>();
        final String url = PatreonUtils.URL_SEARCH_POSTS + "?" + PatreonUtils.query("sort",
                "relevance") + "&" + PatreonUtils.query("filter[query]", query)
                + "&filter%5Bis_for_preview%5D=false&filter%5Bfilter_by_user_subscription%5D=false"
                + "&filter%5Binclude_nsfw%5D=" + ((PatreonService) getService()).prefBoolean("include_nsfw", true)
                + "&fields%5Bcampaign%5D=name%2Curl%2Cpatron_count%2Cavatar_photo_url%2C"
                + "avatar_photo_image_urls"
                + "&fields%5Bpost%5D=comment_count%2Ccontent%2Ccontent_json_string%2C"
                + "content_teaser_text%2Ccreated_at%2Ccurrent_user_can_view%2Cembed%2Cimage%2C"
                + "like_count%2Cpost_file%2Cpost_metadata%2Cpublished_at%2Cpost_type%2Cteaser_text%2C"
                + "thumbnail%2Cthumbnail_url%2Ctitle%2Curl%2Cvideo%2Cvideo_preview"
                + "&fields%5Bmedia%5D=id%2Cimage_urls%2Cdisplay%2Cdownload_url%2Cmetadata%2C"
                + "file_name%2Cstate"
                + "&include=card_post%2Ccard_post.post%2Ccard_post.post.campaign%2C"
                + "card_post.post.images%2Ccard_post.post.media%2Ccard_post.post.attachments_media"
                + "&page%5Bsize%5D=" + SEARCH_PAGE_SIZE + "&page%5Bcursor%5D="
                + PatreonUtils.urlEncode(cursor == null ? "" : cursor)
                + "&json-api-version=1.0&json-api-use-default-includes=false";

        final JsonObject response = PatreonUtils.getJson(getDownloader(), url, true);
        final Map<String, JsonObject> includedMap = PatreonUtils.includedLookup(response);

        for (final JsonObject feedItem : PatreonUtils.dataObjects(response)) {
            final JsonObject cardPostRef = PatreonUtils.relationshipData(feedItem, "card_post");
            if (cardPostRef == null) {
                continue;
            }
            final String cardPostType = PatreonUtils.stringOrEmpty(cardPostRef, "type");
            final String cardPostId = PatreonUtils.stringOrEmpty(cardPostRef, "id");
            if (cardPostType.isEmpty() || cardPostId.isEmpty()) {
                continue;
            }
            final JsonObject cardPost = includedMap.get(cardPostType + ":" + cardPostId);
            if (cardPost == null) {
                continue;
            }
            final JsonObject postRef = PatreonUtils.relationshipData(cardPost, "post");
            if (postRef == null) {
                continue;
            }
            final String postId = PatreonUtils.stringOrEmpty(postRef, "id");
            if (postId.isEmpty()) {
                continue;
            }
            final JsonObject post = includedMap.get("post:" + postId);
            if (post == null) {
                continue;
            }
            final JsonObject campaignRef = PatreonUtils.relationshipData(post, "campaign");
            final JsonObject campaign = campaignRef == null ? null
                    : includedMap.get("campaign:" + PatreonUtils.stringOrEmpty(campaignRef, "id"));
            final JsonObject attributes = PatreonUtils.objectOrNull(campaign, "attributes");
            final JsonObject context = new JsonObject();
            context.put("name", PatreonUtils.stringOrEmpty(attributes, "name"));
            context.put("url", PatreonUtils.stringOrEmpty(attributes, "url"));
            final JsonObject avatarImages = PatreonUtils.objectOrNull(attributes,
                    "avatar_photo_image_urls");
            String thumbnail = PatreonUtils.stringOrEmpty(avatarImages, "thumbnail");
            if (thumbnail.isEmpty()) {
                thumbnail = PatreonUtils.stringOrEmpty(attributes, "avatar_photo_url");
            }
            context.put("thumbnail", thumbnail);
            context.put("subscribers", PatreonUtils.longOrDefault(attributes, "patron_count", 0));


            final StreamInfoItem stream = PatreonChannelExtractor.postToStreamInfoItem(post, context,
                    response, getServiceId());
            if (stream != null) {
                items.add(stream);
            }
        }

        final JsonObject meta = PatreonUtils.objectOrNull(response, "meta");
        final JsonObject pagination = PatreonUtils.objectOrNull(meta, "pagination");
        final JsonObject cursors = PatreonUtils.objectOrNull(pagination, "cursors");
        final String nextCursor = PatreonUtils.stringOrEmpty(cursors, "next");
        return new PostsPage(items, nextCursor.isEmpty() ? null : nextCursor);
    }

    private static final class PostsPage {
        final List<StreamInfoItem> items;
        @Nullable
        final String cursor;

        PostsPage(final List<StreamInfoItem> items, @Nullable final String cursor) {
            this.items = items;
            this.cursor = cursor;
        }
    }
}
