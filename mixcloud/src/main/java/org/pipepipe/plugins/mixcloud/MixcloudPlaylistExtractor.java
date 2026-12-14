package org.pipepipe.plugins.mixcloud;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException;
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

public class MixcloudPlaylistExtractor extends PlaylistExtractor {
    private static final Pattern PLAYLIST_URL = Pattern.compile(
            "^https://www\\.mixcloud\\.com/([^/]+)/playlists/([^/]+)/?$", Pattern.CASE_INSENSITIVE);

    @Nonnull
    private final List<StreamInfoItem> items = new ArrayList<>();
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
    @Nullable
    private String nextCursor;

    public MixcloudPlaylistExtractor(final StreamingService service, final ListLinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String url = getLinkHandler().getOriginalUrl() == null ? ""
                : getLinkHandler().getOriginalUrl();
        final Matcher matcher = PLAYLIST_URL.matcher(url);
        if (!matcher.find()) {
            throw new ContentNotAvailableException("Invalid playlist URL");
        }
        final String username = matcher.group(1);
        final String playlistSlug = matcher.group(2);


        try {
            final JsonObject lookup = new JsonObject();
            lookup.put("username", username);
            lookup.put("slug", playlistSlug);
            final JsonObject detailsVariables = new JsonObject();
            detailsVariables.put("lookup", lookup);
            final JsonObject detailsResponse = MixcloudUtils.graphql(downloader,
                    "PlaylistDetailsQuery", detailsVariables, "PlaylistDetailsQuery",
                    PLAYLIST_DETAILS_QUERY);
            final JsonObject data = detailsResponse.getObject("data");
            final JsonObject playlist = data == null ? null : data.getObject("playlist");
            if (playlist != null) {
                name = MixcloudUtils.stringOrEmpty(playlist, "name");
                final JsonObject picture = MixcloudUtils.objectOrNull(playlist, "picture");
                thumbnail = MixcloudUtils.createThumbnailUrl(
                        MixcloudUtils.stringOrEmpty(picture, "urlRoot"), 272, 272);
                final JsonObject count = MixcloudUtils.objectOrNull(playlist, "items");
                streamCount = MixcloudUtils.longOrDefault(count, "totalCount", -1);
                applyOwner(playlist, username);
            }
        } catch (final IOException | ExtractionException e) {

        }


        nextCursor = fetchPage(downloader, username, playlistSlug, null, items);
    }

    private void applyOwner(final JsonObject playlist, final String username) {
        final JsonObject owner = MixcloudUtils.objectOrNull(playlist, "owner");
        if (owner != null) {
            uploaderName = MixcloudUtils.stringOrEmpty(owner, "displayName").isEmpty() ? username
                    : MixcloudUtils.stringOrEmpty(owner, "displayName");
            final String ownerUsername = MixcloudUtils.stringOrEmpty(owner, "username").isEmpty()
                    ? username : MixcloudUtils.stringOrEmpty(owner, "username");
            uploaderUrl = MixcloudUtils.createMixcloudUrl(ownerUsername);
            uploaderAvatarUrl = MixcloudUtils.createThumbnailUrl(MixcloudUtils.stringOrEmpty(
                    MixcloudUtils.objectOrNull(owner, "picture"), "urlRoot"), 272, 272);
        } else {
            uploaderName = username;
            uploaderUrl = MixcloudUtils.createMixcloudUrl(username);
        }
    }

    @Nullable
    private String fetchPage(final Downloader downloader, final String username,
                             final String playlistSlug, @Nullable final String cursor,
                             final List<StreamInfoItem> out)
            throws IOException, ExtractionException {
        final JsonObject lookup = new JsonObject();
        lookup.put("username", username);
        lookup.put("slug", playlistSlug);
        final JsonObject variables = new JsonObject();
        variables.put("lookup", lookup);
        variables.put("count", 20);
        variables.put("cursor", cursor);
        final JsonObject response = MixcloudUtils.graphql(downloader, "PlaylistContentsQuery",
                variables, "PlaylistContentsQuery", PLAYLIST_CONTENTS_QUERY);
        final JsonObject data = response.getObject("data");
        final JsonObject playlist = data == null ? null : data.getObject("playlist");
        if (playlist == null) {
            return null;
        }
        if (name.isEmpty()) {
            name = MixcloudUtils.stringOrEmpty(playlist, "name");
        }
        final JsonObject itemsObj = MixcloudUtils.objectOrNull(playlist, "items");
        if (itemsObj == null) {
            return null;
        }
        final JsonArray edges = itemsObj.getArray("edges");
        if (edges != null) {
            for (final Object value : edges) {
                if (!(value instanceof JsonObject)) {
                    continue;
                }
                final JsonObject cloudcast = MixcloudUtils.objectOrNull((JsonObject) value,
                        "cloudcast");
                if (cloudcast == null || !MixcloudUtils.booleanOrDefault(cloudcast, "isPlayable",
                        true)) {
                    continue;
                }
                final StreamInfoItem stream = MixcloudInfoItems.cloudcastToStreamInfoItem(cloudcast,
                        getServiceId());
                if (stream != null) {
                    out.add(stream);
                }
            }
        }
        final JsonObject pageInfo = itemsObj.getObject("pageInfo");
        if (pageInfo != null && pageInfo.getBoolean("hasNextPage", false)) {
            final String endCursor = pageInfo.getString("endCursor", null);
            return (endCursor == null || endCursor.isEmpty()) ? null : endCursor;
        }
        return null;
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
        return new InfoItemsPage<>(items, nextCursor == null ? null : new Page("mixcloud",
                nextCursor), List.of());
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getPage(@Nonnull final Page page)
            throws IOException, ExtractionException {
        if (page.getId() == null || page.getId().isEmpty()) {
            return InfoItemsPage.emptyPage();
        }

        final String url = getLinkHandler().getOriginalUrl() == null ? ""
                : getLinkHandler().getOriginalUrl();
        final Matcher matcher = PLAYLIST_URL.matcher(url);
        if (!matcher.find()) {
            return InfoItemsPage.emptyPage();
        }
        final List<StreamInfoItem> pageItems = new ArrayList<>();
        final String nextCursor = fetchPage(getDownloader(), matcher.group(1), matcher.group(2),
                page.getId(), pageItems);
        final Page nextPage = nextCursor == null ? null : new Page("mixcloud", nextCursor);
        return new InfoItemsPage<>(pageItems, nextPage, List.of());
    }

    private static final String PLAYLIST_DETAILS_QUERY = "query PlaylistDetailsQuery($lookup: "
            + "PlaylistLookup!) { playlist: playlistLookup(lookup: $lookup) { id name description "
            + "items { totalCount } picture { urlRoot } owner { id username displayName picture { "
            + "urlRoot } } } viewer { id } }";

    private static final String PLAYLIST_CONTENTS_QUERY = "query PlaylistContentsQuery($lookup: "
            + "PlaylistLookup!, $count: Int = 20, $cursor: String) { playlist: playlistLookup("
            + "lookup: $lookup) { id name description items(first: $count, after: $cursor) { edges "
            + "{ node { cloudcast { id name slug url publishDate audioLength plays owner { id "
            + "username displayName picture { urlRoot } } picture { urlRoot } isExclusive "
            + "isExclusivePreviewOnly isPlayable } } } pageInfo { hasNextPage endCursor } } } }";
}
