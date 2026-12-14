package org.pipepipe.plugins.tedtalks;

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

public class TedTalksPlaylistExtractor extends PlaylistExtractor {
    private static final Pattern PLAYLIST_ID_SLUG = Pattern.compile(
            "ted\\.com/playlists/(\\d+)(?:/([a-zA-Z0-9_-]+))?", Pattern.CASE_INSENSITIVE);
    private static final Pattern TOPIC_SLUG = Pattern.compile(
            "ted\\.com/topics/([a-zA-Z0-9_+-]+)", Pattern.CASE_INSENSITIVE);

    private static final String VIDEOS_INFO_BY_SLUG_QUERY = "query videosInfo($slug: [String!]) { "
            + "videos(slug: $slug, first: 50, isPublished: [true, false], channel: ALL) { nodes { "
            + "id title slug hlsUrl description canonicalUrl viewedCount publishedAt duration "
            + "playerData speakers { nodes { id firstname lastname slug photoUrl } } topics { nodes "
            + "{ id name slug } } nativeDownloads { low medium high } } totalCount } }";

    @Nonnull
    private final List<StreamInfoItem> items = new ArrayList<>();
    @Nonnull
    private String name = "";
    @Nonnull
    private String thumbnail = "";
    private long streamCount = -1;
    private boolean topic;
    private boolean isPlaylistPage;

    public TedTalksPlaylistExtractor(final StreamingService service, final ListLinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String url = getLinkHandler().getOriginalUrl() == null ? ""
                : getLinkHandler().getOriginalUrl();

        if (TOPIC_SLUG.matcher(url).find()) {
            fetchTopic(downloader, url);
            return;
        }
        fetchPlaylist(downloader, url);
    }

    private void fetchPlaylist(final Downloader downloader, final String url)
            throws IOException, ExtractionException {
        isPlaylistPage = true;
        final Matcher matcher = PLAYLIST_ID_SLUG.matcher(url);
        if (!matcher.find()) {
            throw new ContentNotAvailableException("Could not determine playlist from URL.");
        }
        final String id = matcher.group(1);

        final String html;
        try {
            html = TedTalksUtils.getString(downloader, url);
        } catch (final IOException | ExtractionException e) {
            throw new ContentNotAvailableException("This playlist is unavailable.", e);
        }
        final JsonObject playlistData = TedTalksUtils.extractNextDataFromHtml(html, "playlist");
        if (playlistData == null) {
            throw new ContentNotAvailableException("This playlist could not be read.");
        }

        name = TedTalksUtils.stringOrEmpty(playlistData, "title");
        if (name.isEmpty()) {
            name = "TED Playlist";
        }

        final Object primaryImageSet = playlistData.get("primaryImageSet");
        if (primaryImageSet instanceof JsonArray && !((JsonArray) primaryImageSet).isEmpty()
                && ((JsonArray) primaryImageSet).get(0) instanceof JsonObject) {
            thumbnail = TedTalksUtils.stringOrEmpty((JsonObject) ((JsonArray) primaryImageSet).get(0),
                    "url");
        }

        final JsonObject videos = TedTalksUtils.objectOrNull(playlistData, "videos");
        streamCount = videos == null ? 0
                : TedTalksUtils.longOrDefault(videos, "totalCount",
                videos.getArray("nodes") == null ? 0 : videos.getArray("nodes").size());

        final List<String> slugs = new ArrayList<>();
        if (videos != null) {
            final JsonArray nodes = videos.getArray("nodes");
            if (nodes != null) {
                for (final Object value : nodes) {
                    if (value instanceof JsonObject) {
                        final String slug = TedTalksUtils.stringOrEmpty((JsonObject) value, "slug");
                        if (!slug.isEmpty()) {
                            slugs.add(slug);
                        }
                    }
                }
            }
        }


        final List<JsonObject> extraMetadata = new ArrayList<>();
        if (!slugs.isEmpty()) {
            final JsonArray slugArray = new JsonArray();
            slugArray.addAll(slugs);
            final JsonObject variables = new JsonObject();
            variables.put("slug", slugArray);
            final JsonObject responseBody = TedTalksUtils.graphql(downloader, "VIDEOS_INFO_BY_SLUG",
                    variables, "videosInfo", VIDEOS_INFO_BY_SLUG_QUERY);
            if (responseBody != null) {
                final JsonObject data = TedTalksUtils.objectOrNull(responseBody, "data");
                final JsonObject videosObj = TedTalksUtils.objectOrNull(data, "videos");
                final JsonArray nodes = videosObj == null ? null : videosObj.getArray("nodes");
                if (nodes != null) {
                    for (final Object value : nodes) {
                        if (value instanceof JsonObject) {
                            extraMetadata.add((JsonObject) value);
                        }
                    }
                }
            }
        }

        if (videos != null) {
            final JsonArray nodes = videos.getArray("nodes");
            if (nodes != null) {
                for (final Object value : nodes) {
                    if (!(value instanceof JsonObject)) {
                        continue;
                    }
                    final JsonObject playlistVideo = (JsonObject) value;
                    JsonObject extra = null;
                    final String slug = TedTalksUtils.stringOrEmpty(playlistVideo, "slug");
                    for (final JsonObject candidate : extraMetadata) {
                        if (slug.equals(TedTalksUtils.stringOrEmpty(candidate, "slug"))) {
                            extra = candidate;
                            break;
                        }
                    }
                    final StreamInfoItem item = TedTalksInfoItems.videoToStreamInfoItem(playlistVideo,
                            extra, getServiceId());
                    if (item != null) {
                        items.add(item);
                    }
                }
            }
        }
    }

    private void fetchTopic(final Downloader downloader, final String url)
            throws IOException, ExtractionException {
        topic = true;
        final Matcher matcher = TOPIC_SLUG.matcher(url);
        if (!matcher.find()) {
            throw new ContentNotAvailableException("Could not determine topic from URL.");
        }
        final String topicSlug = matcher.group(1);
        String topicName = topicSlug.replace('+', ' ').replace('-', ' ');

        try {
            final JsonObject variables = new JsonObject();
            variables.put("slug", topicSlug);
            final String topicInfoQuery = "query topicInfo($slug: String!) { topic(slug: $slug) { "
                    + "id name slug } }";
            final JsonObject response = TedTalksUtils.graphql(downloader, "TOPIC_INFO", variables,
                    "topicInfo", topicInfoQuery);
            final JsonObject data = TedTalksUtils.objectOrNull(response, "data");
            final JsonObject topicObj = TedTalksUtils.objectOrNull(data, "topic");
            final String apiName = TedTalksUtils.stringOrEmpty(topicObj, "name");
            if (!apiName.isEmpty()) {
                topicName = apiName;
            }
        } catch (final IOException | ExtractionException e) {

        }

        name = topicName;
        streamCount = -1;


        final JsonObject searchResponse = TedTalksUtils.searchRequest(downloader, "", 0,
                "tags:\"" + topicName + "\"");
        final JsonObject results = TedTalksUtils.searchResults(searchResponse);
        if (results == null) {
            return;
        }
        streamCount = TedTalksUtils.longOrDefault(results, "nbHits", -1);
        final JsonArray hits = TedTalksUtils.arrayOrEmpty(results, "hits");
        final List<String> slugs = new ArrayList<>();
        for (final Object value : hits) {
            if (value instanceof JsonObject) {
                final String slug = TedTalksUtils.stringOrEmpty((JsonObject) value, "slug");
                if (!slug.isEmpty()) {
                    slugs.add(slug);
                }
            }
        }

        if (!slugs.isEmpty()) {
            final JsonArray slugArray = new JsonArray();
            slugArray.addAll(slugs);
            final JsonObject variables = new JsonObject();
            variables.put("slug", slugArray);
            final JsonObject responseBody = TedTalksUtils.graphql(downloader, "VIDEOS_INFO_BY_SLUG",
                    variables, "videosInfo", VIDEOS_INFO_BY_SLUG_QUERY);
            if (responseBody != null) {
                final JsonObject data = TedTalksUtils.objectOrNull(responseBody, "data");
                final JsonObject videosObj = TedTalksUtils.objectOrNull(data, "videos");
                final JsonArray nodes = videosObj == null ? null : videosObj.getArray("nodes");
                if (nodes != null) {
                    for (final Object value : nodes) {
                        if (value instanceof JsonObject) {
                            final StreamInfoItem item = TedTalksInfoItems.videoToStreamInfoItem(
                                    (JsonObject) value, null, getServiceId());
                            if (item != null) {
                                items.add(item);
                            }
                        }
                    }
                }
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
        return TedTalksUtils.BASE_URL;
    }

    @Nonnull
    @Override
    public String getUploaderName() {
        return "TED";
    }

    @Nonnull
    @Override
    public String getUploaderAvatarUrl() {
        return TedTalksUtils.FALLBACK_AVATAR;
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
        return new InfoItemsPage<>(items, null, List.of());
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getPage(@Nonnull final Page page) {
        return InfoItemsPage.emptyPage();
    }
}
