package org.pipepipe.plugins.internetarchive;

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

public class InternetArchivePlaylistExtractor extends PlaylistExtractor {
    @Nonnull
    private String name = "";
    @Nonnull
    private String thumbnail = "";
    @Nonnull
    private String uploaderName = "Internet Archive";
    private long streamCount = -1;
    @Nonnull
    private final List<StreamInfoItem> items = new ArrayList<>();

    public InternetArchivePlaylistExtractor(final StreamingService service,
                                            final ListLinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String identifier = getId();
        final JsonObject itemInfo = InternetArchiveUtils.getJson(downloader,
                InternetArchiveUtils.BASE_URL + "/metadata/" + InternetArchiveUtils.urlEncode(identifier));
        if (itemInfo.isEmpty() || InternetArchiveUtils.identifier(itemInfo).isEmpty()) {
            throw new ExtractionException("This Internet Archive item is not available.");
        }

        name = InternetArchiveUtils.title(itemInfo).isEmpty() ? identifier
                : InternetArchiveUtils.title(itemInfo);
        thumbnail = InternetArchiveUtils.BASE_URL + "/services/img/"
                + InternetArchiveUtils.urlEncode(identifier);
        uploaderName = InternetArchiveUtils.creator(itemInfo).isEmpty() ? "Internet Archive"
                : InternetArchiveUtils.creator(itemInfo);

        final String mediatype = InternetArchiveUtils.metadataString(itemInfo, "mediatype");
        if ("collection".equals(mediatype)) {
            streamCount = InternetArchiveUtils.longOrDefault(itemInfo, "item_count", -1);
            fetchCollection(downloader, identifier);
        } else {

            streamCount = 1;
            final StreamInfoItem stream = InternetArchiveInfoItems.toStreamInfoItem(itemInfo,
                    getServiceId(), uploaderName);
            if (stream != null) {
                items.add(stream);
            }
        }
    }

    private void fetchCollection(final Downloader downloader, final String identifier)
            throws IOException, ExtractionException {
        final String query = "collection:\"" + identifier.replace("\"", "") + "\" AND mediatype:"
                + "(movies OR video OR audio OR etree)";
        final StringBuilder url = new StringBuilder(InternetArchiveUtils.SEARCH_URL + "?q="
                + InternetArchiveUtils.urlEncode(query));
        url.append("&fl[]=identifier&fl[]=title&fl[]=description&fl[]=creator&fl[]=subject");
        url.append("&fl[]=date&fl[]=publicdate&fl[]=addeddate&fl[]=runtime&fl[]=downloads");
        url.append("&fl[]=mediatype");
        url.append("&rows=").append(InternetArchiveUtils.FETCH_ROWS);
        url.append("&page=1");
        url.append("&output=json");
        url.append("&sort[]=").append(InternetArchiveUtils.urlEncode("downloads desc"));

        final JsonObject response = InternetArchiveUtils.getJson(downloader, url.toString());
        final JsonObject responseObj = InternetArchiveUtils.objectOrNull(response, "response");
        final JsonArray docs = responseObj == null ? null : responseObj.getArray("docs");
        if (docs != null) {
            for (final Object value : docs) {
                if (value instanceof JsonObject) {
                    final StreamInfoItem stream = InternetArchiveInfoItems.toStreamInfoItem(
                            (JsonObject) value, getServiceId(), uploaderName);
                    if (stream != null) {
                        items.add(stream);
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
        return InternetArchiveUtils.BASE_URL;
    }

    @Nonnull
    @Override
    public String getUploaderName() {
        return uploaderName;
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
