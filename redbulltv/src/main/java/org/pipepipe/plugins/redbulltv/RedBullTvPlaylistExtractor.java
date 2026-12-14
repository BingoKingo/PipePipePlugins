package org.pipepipe.plugins.redbulltv;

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

public class RedBullTvPlaylistExtractor extends PlaylistExtractor {
    private static final Pattern SHOW_PLAYLIST_REGEX = Pattern.compile(
            "redbull\\.com/.*?/shows/([^/]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern DISCOVER_PLAYLIST_REGEX = Pattern.compile(
            "redbull\\.com/([^/]+)/discover/([^/?#]+)", Pattern.CASE_INSENSITIVE);

    @Nullable
    private JsonObject metadata;
    @Nonnull
    private final List<StreamInfoItem> items = new ArrayList<>();
    @Nonnull
    private String name = "";
    @Nonnull
    private String thumbnail = RedBullTvUtils.DEFAULT_THUMBNAIL_URL;

    public RedBullTvPlaylistExtractor(final StreamingService service,
                                      final ListLinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String url = getLinkHandler().getOriginalUrl() == null ? ""
                : getLinkHandler().getOriginalUrl();

        final Matcher showMatch = SHOW_PLAYLIST_REGEX.matcher(url);
        if (showMatch.find()) {
            fetchShowPlaylist(downloader, showMatch.group(1));
            return;
        }

        final Matcher discoverMatch = DISCOVER_PLAYLIST_REGEX.matcher(url);
        if (discoverMatch.find()) {
            fetchCollectionPlaylist(downloader, discoverMatch.group(1), discoverMatch.group(2));
            return;
        }

        throw new ExtractionException("Invalid playlist URL");
    }

    private void fetchShowPlaylist(final Downloader downloader, final String slug)
            throws IOException, ExtractionException {
        final String metadataUrl = RedBullTvUtils.API_BASE_URL + "/feed/" + RedBullTvUtils.locale()
                + "?filter[type]=shows&filter[uriSlug]=" + slug
                + "&page[limit]=1&rb3Schema=v1:cardList";
        final JsonObject metadataResp = RedBullTvUtils.getJson(downloader, metadataUrl);
        final JsonArray data = metadataResp.getArray("data");
        if (data == null || data.isEmpty() || !(data.get(0) instanceof JsonObject)) {
            throw new ExtractionException("Show not found");
        }
        metadata = (JsonObject) data.get(0);
        name = RedBullTvInfoItems.title(metadata);
        thumbnail = RedBullTvUtils.extractImage(metadata);

        final String videosUrl = RedBullTvUtils.API_BASE_URL + "/feed/en-INT"
                + "?filter[type]=shows&filter[uriSlug]=" + slug
                + "&page[limit]=1&disableUsageRestrictions=true&rb3Schema=v1:tvEpisodesTabs";
        JsonObject videosResp;
        try {
            videosResp = RedBullTvUtils.getJson(downloader, videosUrl);
        } catch (final IOException | ExtractionException e) {
            return;
        }
        final JsonArray seasons = videosResp.getArray("data");
        if (seasons == null) {
            return;
        }
        for (final Object seasonObj : seasons) {
            if (!(seasonObj instanceof JsonObject)) {
                continue;
            }
            final JsonArray episodes = ((JsonObject) seasonObj).getArray("content");
            if (episodes == null) {
                continue;
            }
            for (final Object episodeObj : episodes) {
                if (!(episodeObj instanceof JsonObject)) {
                    continue;
                }
                final JsonObject episode = (JsonObject) episodeObj;
                final JsonObject reference = RedBullTvUtils.objectOrNull(episode, "reference");

                if (reference != null) {
                    if (!episode.containsKey("id")) {
                        final String refId = RedBullTvUtils.stringOrEmpty(reference, "id");
                        if (!refId.isEmpty()) {
                            episode.put("id", refId);
                        }
                    }
                    if (!episode.containsKey("type")) {
                        final String refType = RedBullTvUtils.stringOrEmpty(reference, "type");
                        if (!refType.isEmpty()) {
                            episode.put("type", refType);
                        }
                    }
                    if (reference.containsKey("uriSlug") && !reference.containsKey("uriSlug")) {

                    }
                }
                if (!episode.containsKey("duration")
                        || RedBullTvUtils.longOrDefault(episode, "duration", 0) <= 0) {
                    episode.put("duration", -1);
                }
                addItem(episode);
            }
        }
    }

    private void fetchCollectionPlaylist(final Downloader downloader, final String urlLocale,
                                         final String slug) throws IOException, ExtractionException {
        final String apiLocale = RedBullTvUrls.convertUrlLocaleToApiLocale(urlLocale);
        final String metadataUrl = RedBullTvUtils.API_BASE_URL + "/feed/" + apiLocale
                + "?filter[uriSlug]=" + slug + "&page[limit]=1&rb3Schema=v1:cardList";
        final JsonObject metadataResp = RedBullTvUtils.getJson(downloader, metadataUrl);
        final JsonArray data = metadataResp.getArray("data");
        if (data == null || data.isEmpty() || !(data.get(0) instanceof JsonObject)) {
            throw new ExtractionException("Collection is no longer available");
        }
        metadata = (JsonObject) data.get(0);
        final String collectionId = RedBullTvUtils.stringOrEmpty(metadata, "id");
        name = RedBullTvInfoItems.title(metadata);
        if (name.isEmpty() || "Unknown Title".equals(name)) {
            name = "Collection";
        }
        thumbnail = RedBullTvUtils.extractImage(metadata);

        final String idPartsLocale = collectionId.split(":").length > 4
                ? collectionId.split(":")[4] : apiLocale;
        final String videosUrl = RedBullTvUtils.API_BASE_URL + "/feed/" + idPartsLocale
                + "/related-to/" + collectionId
                + "?filter[type]=episode-videos,videos,films,live-videos"
                + "&scoring=freshness&page[limit]=50&rb3Schema=v1:cardList";
        JsonObject videosResp;
        try {
            videosResp = RedBullTvUtils.getJson(downloader, videosUrl);
        } catch (final IOException | ExtractionException e) {
            return;
        }
        final JsonArray videos = videosResp.getArray("data");
        if (videos != null) {
            for (final Object value : videos) {
                if (value instanceof JsonObject) {
                    addItem((JsonObject) value);
                }
            }
        }
    }

    private void addItem(final JsonObject content) {
        final String url = RedBullTvInfoItems.urlFromItem(content);
        if (url.isEmpty() || RedBullTvUtils.BASE_URL.equals(url)) {
            return;
        }
        final StreamInfoItem stream = RedBullTvInfoItems.toStreamInfoItem(content, getServiceId(), url);
        if (stream != null) {
            items.add(stream);
        }
    }

    @Nonnull
    @Override
    public String getName() throws ParsingException {
        return name.isEmpty() ? getId() : name;
    }

    @Nonnull
    @Override
    public String getThumbnailUrl() {
        return thumbnail;
    }

    @Nonnull
    @Override
    public String getUploaderUrl() {
        return RedBullTvUtils.BASE_URL;
    }

    @Nonnull
    @Override
    public String getUploaderName() {
        return "Red Bull TV";
    }

    @Nonnull
    @Override
    public String getUploaderAvatarUrl() {
        return "";
    }

    @Override
    public boolean isUploaderVerified() {
        return false;
    }

    @Override
    public long getStreamCount() {
        return items.isEmpty() ? -1 : items.size();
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
