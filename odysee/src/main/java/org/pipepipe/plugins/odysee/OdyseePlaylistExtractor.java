package org.pipepipe.plugins.odysee;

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

public class OdyseePlaylistExtractor extends PlaylistExtractor {
    private static final Pattern PLAYLIST_PATTERN = Pattern.compile(
            "^https://odysee\\.com/\\$/playlist/([0-9a-fA-F]+)$");
    private static final Pattern COLLECTION_PATTERN = Pattern.compile(
            "^https://odysee\\.com/\\$/playlist/([0-9a-fA-F-]+)$");

    @Nonnull
    private String name = "";
    private long streamCount = -1;
    @Nonnull
    private String thumbnail = "";
    @Nonnull
    private String uploaderName = "Anonymous";
    @Nonnull
    private String uploaderUrl = "";
    @Nonnull
    private String uploaderAvatarUrl = "";
    @Nonnull
    private final List<StreamInfoItem> items = new ArrayList<>();

    public OdyseePlaylistExtractor(final StreamingService service, final ListLinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String url = getLinkHandler().getOriginalUrl() == null ? ""
                : getLinkHandler().getOriginalUrl();

        Matcher matcher = PLAYLIST_PATTERN.matcher(url);
        if (matcher.matches()) {
            fetchPublishedPlaylist(downloader, matcher.group(1), url);
            return;
        }
        matcher = COLLECTION_PATTERN.matcher(url);
        if (matcher.matches()) {
            throw new ContentNotAvailableException(
                    "Private Odysee collections require login; only published playlists are supported");
        }
        throw new ContentNotAvailableException("Invalid playlist URL");
    }

    private void fetchPublishedPlaylist(final Downloader downloader, final String playlistId,
                                        final String url) throws IOException, ExtractionException {
        final JsonObject params = new JsonObject();
        params.put("include_is_my_output", true);
        final JsonArray claimIds = new JsonArray();
        claimIds.add(playlistId);
        params.put("claim_ids", claimIds);
        params.put("page", 1);
        params.put("page_size", 1);
        params.put("no_totals", true);
        final JsonObject response = OdyseeUtils.postProxy(downloader, "claim_search", params,
                OdyseeUtils.URL_CLAIM_SEARCH);
        final JsonObject result = OdyseeUtils.objectOrNull(response, "result");
        final JsonArray resultItems = result == null ? null : result.getArray("items");
        if (resultItems == null || resultItems.isEmpty() || !(resultItems.get(0) instanceof JsonObject)) {
            throw new ContentNotAvailableException("Playlist not found");
        }
        final JsonObject playlistMetadata = (JsonObject) resultItems.get(0);
        final JsonObject value = OdyseeUtils.objectOrNull(playlistMetadata, "value");
        name = OdyseeUtils.stringOrEmpty(value, "title").isEmpty() ? playlistId
                : OdyseeUtils.stringOrEmpty(value, "title");

        final JsonObject signingChannel = OdyseeUtils.objectOrNull(playlistMetadata, "signing_channel");
        if (signingChannel != null) {
            final JsonObject channelValue = OdyseeUtils.objectOrNull(signingChannel, "value");
            uploaderName = OdyseeUtils.stringOrEmpty(channelValue, "title").isEmpty()
                    ? OdyseeUtils.stringOrEmpty(signingChannel, "name")
                    : OdyseeUtils.stringOrEmpty(channelValue, "title");
            uploaderUrl = OdyseeUtils.stringOrEmpty(signingChannel, "permanent_url");
            uploaderAvatarUrl = OdyseeUtils.stringOrEmpty(
                    OdyseeUtils.objectOrNull(channelValue, "thumbnail"), "url");
        }
        final JsonObject valueThumbnail = OdyseeUtils.objectOrNull(value, "thumbnail");
        thumbnail = OdyseeUtils.stringOrEmpty(valueThumbnail, "url");

        final JsonArray claims = OdyseeUtils.arrayOrEmpty(value, "claims");
        streamCount = claims.size();

        if (!claims.isEmpty()) {

            for (final Object valueObj : claims) {
                if (valueObj instanceof String) {
                    addClaimByUrl(downloader, (String) valueObj);
                } else if (valueObj instanceof JsonObject) {

                    final StreamInfoItem stream = OdyseeInfoItems.claimToStreamInfoItem(
                            (JsonObject) valueObj, getServiceId());
                    if (stream != null) {
                        items.add(stream);
                    }
                }
            }
        }
    }

    private void addClaimByUrl(final Downloader downloader, final String claimUrl)
            throws IOException, ExtractionException {
        JsonObject claim = null;
        if (claimUrl.startsWith("lbry://") || claimUrl.startsWith("http")) {
            claim = OdyseeUtils.resolveClaim(downloader, claimUrl);
        } else if (claimUrl.matches("[0-9a-fA-F]+")) {

            final JsonObject params = new JsonObject();
            final JsonArray claimIds = new JsonArray();
            claimIds.add(claimUrl);
            params.put("claim_ids", claimIds);
            params.put("page", 1);
            params.put("page_size", 1);
            params.put("no_totals", true);
            claim = OdyseeUtils.claimSearchFirst(downloader, params);
        } else {
            claim = OdyseeUtils.resolveClaim(downloader, "lbry://" + claimUrl);
        }
        if (claim == null) {
            return;
        }
        final StreamInfoItem stream = OdyseeInfoItems.claimToStreamInfoItem(claim, getServiceId());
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
        return new InfoItemsPage<>(items, null, List.of());
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getPage(@Nonnull final Page page) {
        return InfoItemsPage.emptyPage();
    }
}
