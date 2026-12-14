package org.pipepipe.plugins.mixcloud;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.channel.ChannelExtractor;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MixcloudChannelExtractor extends ChannelExtractor {
    private static final Pattern CHANNEL_URL = Pattern.compile(
            "^https://www\\.mixcloud\\.com/([a-zA-Z0-9_-]+)/?$", Pattern.CASE_INSENSITIVE);
    private static final int PAGE_SIZE = 20;

    @Nullable
    private JsonObject user;
    @Nonnull
    private final List<StreamInfoItem> items = new ArrayList<>();
    @Nullable
    private String nextCursor;
    private boolean hasNext;

    public MixcloudChannelExtractor(final StreamingService service, final ListLinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        fetch(downloader, null);
    }

    private void fetch(final Downloader downloader, @Nullable final String cursor)
            throws IOException, ExtractionException {
        final String username = extractUsername();
        if (username.isEmpty()) {
            throw new ContentNotAvailableException("Not able to access channel information");
        }


        if (user == null) {
            final JsonObject lookup = new JsonObject();
            lookup.put("username", username);
            final JsonObject variables = new JsonObject();
            variables.put("lookup", lookup);
            final JsonObject response = MixcloudUtils.graphql(downloader, "ChannelInfoByUsername",
                    variables, "ChannelInfoByUsername", CHANNEL_INFO_QUERY);
            user = response.getObject("data") == null ? null
                    : response.getObject("data").getObject("user");
            if (user == null) {
                throw new ContentNotAvailableException("Channel not found");
            }
        }

        final String channelId = MixcloudUtils.stringOrEmpty(user, "id");
        if (channelId.isEmpty()) {
            return;
        }

        final JsonObject variables = new JsonObject();
        variables.put("id", channelId);
        variables.put("count", PAGE_SIZE);
        variables.put("cursor", cursor == null ? null : cursor);
        final JsonObject response = MixcloudUtils.graphql(downloader, "UserUploadsPagePaginationQuery",
                variables, "UserUploadsPagePaginationQuery", USER_UPLOADS_QUERY);
        final JsonObject data = response.getObject("data");
        final JsonObject node = data == null ? null : data.getObject("node");
        final JsonObject uploads = node == null ? null : MixcloudUtils.objectOrNull(node, "uploads");
        if (uploads == null) {
            return;
        }
        final JsonArray edges = uploads.getArray("edges");
        if (edges != null) {
            for (final Object value : edges) {
                if (!(value instanceof JsonObject)) {
                    continue;
                }
                final JsonObject edge = (JsonObject) value;
                final JsonObject cloudcast = MixcloudUtils.objectOrNull(edge, "node");
                if (cloudcast == null || !MixcloudUtils.booleanOrDefault(cloudcast, "isPlayable",
                        true)) {
                    continue;
                }
                final StreamInfoItem stream = MixcloudInfoItems.cloudcastToStreamInfoItem(cloudcast,
                        getServiceId());
                if (stream != null) {
                    items.add(stream);
                }
            }
        }
        final JsonObject pageInfo = uploads.getObject("pageInfo");
        if (pageInfo != null) {
            hasNext = pageInfo.getBoolean("hasNextPage", false);
            final String endCursor = pageInfo.getString("endCursor", null);
            nextCursor = hasNext ? endCursor : null;
        }
    }

    private String extractUsername() {
        final String url = getLinkHandler().getOriginalUrl() == null ? ""
                : getLinkHandler().getOriginalUrl();
        final Matcher matcher = CHANNEL_URL.matcher(url.trim());
        if (!matcher.matches()) {

            final Matcher m2 = CHANNEL_URL.matcher(url.trim() + "/");
            return m2.matches() ? m2.group(1) : "";
        }
        return matcher.group(1);
    }

    @Nonnull
    @Override
    public String getName() throws ParsingException {
        final String displayName = MixcloudUtils.stringOrEmpty(user, "displayName");
        return displayName.isEmpty() ? extractUsername() : displayName;
    }

    @Nonnull
    @Override
    public String getAvatarUrl() {
        return MixcloudUtils.createThumbnailUrl(MixcloudUtils.stringOrEmpty(
                MixcloudUtils.objectOrNull(user, "picture"), "urlRoot"), 272, 272);
    }

    @Nonnull
    @Override
    public String getBannerUrl() {
        return MixcloudUtils.createThumbnailUrl(MixcloudUtils.stringOrEmpty(
                MixcloudUtils.objectOrNull(user, "coverPicture"), "urlRoot"), 1460, 370);
    }

    @Override
    public long getSubscriberCount() {
        return MixcloudUtils.longOrDefault(MixcloudUtils.objectOrNull(user, "followers"),
                "totalCount", -1);
    }

    @Nonnull
    @Override
    public String getDescription() {
        String description = MixcloudUtils.stringOrEmpty(user, "biog");
        final String country = MixcloudUtils.stringOrEmpty(user, "country");
        final String city = MixcloudUtils.stringOrEmpty(user, "city");
        final StringBuilder location = new StringBuilder();
        if (!country.isEmpty()) {
            location.append(country);
        }
        if (!city.isEmpty()) {
            if (location.length() > 0) {
                location.append(", ");
            }
            location.append(city);
        }
        if (location.length() > 0) {
            description += "\n\n" + location;
        }
        return description;
    }

    @Override
    public boolean isVerified() {
        return false;
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getInitialPage() {
        return new InfoItemsPage<>(items, hasNext && nextCursor != null ? new Page("mixcloud",
                nextCursor) : null, List.of());
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getPage(@Nonnull final Page page)
            throws IOException, ExtractionException {
        if (page.getId() == null || page.getId().isEmpty()) {
            return InfoItemsPage.emptyPage();
        }
        if (user == null || MixcloudUtils.stringOrEmpty(user, "id").isEmpty()) {
            return InfoItemsPage.emptyPage();
        }
        final List<StreamInfoItem> pageItems = new ArrayList<>();
        final JsonObject variables = new JsonObject();
        variables.put("id", MixcloudUtils.stringOrEmpty(user, "id"));
        variables.put("count", PAGE_SIZE);
        variables.put("cursor", page.getId());
        final JsonObject response = MixcloudUtils.graphql(getDownloader(),
                "UserUploadsPagePaginationQuery", variables, "UserUploadsPagePaginationQuery",
                USER_UPLOADS_QUERY);
        final JsonObject data = response.getObject("data");
        final JsonObject node = data == null ? null : data.getObject("node");
        final JsonObject uploads = node == null ? null : MixcloudUtils.objectOrNull(node, "uploads");
        if (uploads == null) {
            return new InfoItemsPage<>(pageItems, null, List.of());
        }
        final JsonArray edges = uploads.getArray("edges");
        if (edges != null) {
            for (final Object value : edges) {
                if (!(value instanceof JsonObject)) {
                    continue;
                }
                final JsonObject cloudcast = MixcloudUtils.objectOrNull((JsonObject) value, "node");
                if (cloudcast == null || !MixcloudUtils.booleanOrDefault(cloudcast, "isPlayable",
                        true)) {
                    continue;
                }
                final StreamInfoItem stream = MixcloudInfoItems.cloudcastToStreamInfoItem(cloudcast,
                        getServiceId());
                if (stream != null) {
                    pageItems.add(stream);
                }
            }
        }
        Page nextPage = null;
        final JsonObject pageInfo = uploads.getObject("pageInfo");
        if (pageInfo != null && pageInfo.getBoolean("hasNextPage", false)) {
            final String endCursor = pageInfo.getString("endCursor", null);
            if (endCursor != null && !endCursor.isEmpty()) {
                nextPage = new Page("mixcloud", endCursor);
            }
        }
        return new InfoItemsPage<>(pageItems, nextPage, List.of());
    }

    private static final String CHANNEL_INFO_QUERY = "query ChannelInfoByUsername($lookup: "
            + "UserLookup!) { user: userLookup(lookup: $lookup) { id displayName biog isViewer city "
            + "country hasCoverPicture hasPicture url liveStream { id name streamStatus hlsUrl "
            + "thumbnailUrl slug owner { isViewer id } } picture { urlRoot } coverPicture { urlRoot "
            + "} socialMediaLinks { platform deeplink } customLinks: customProfileLinks { title url "
            + "} followers { totalCount } } }";

    private static final String USER_UPLOADS_QUERY = "query UserUploadsPagePaginationQuery($id: ID!"
            + ", $count: Int, $cursor: String, $audioTypes: [AudioType!], $orderBy: UploadOrder) { "
            + "node(id: $id) { id ... on User { uploads(first: $count, after: $cursor, audioTypes: "
            + "$audioTypes, orderBy: $orderBy) { edges { node { id name slug url publishDate "
            + "audioLength plays owner { id username displayName url picture { urlRoot } } picture { "
            + "urlRoot } isExclusive isPlayable } } pageInfo { hasNextPage endCursor } } } }";
}
