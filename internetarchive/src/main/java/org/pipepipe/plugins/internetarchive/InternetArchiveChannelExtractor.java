package org.pipepipe.plugins.internetarchive;

import com.grack.nanojson.JsonArray;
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

public class InternetArchiveChannelExtractor extends ChannelExtractor {
    @Nonnull
    private String field = "creator";
    @Nonnull
    private String value = "";
    @Nonnull
    private String originalUrl = "";
    @Nonnull
    private final List<StreamInfoItem> items = new ArrayList<>();
    @Nullable
    private String nextCursor;

    public InternetArchiveChannelExtractor(final StreamingService service,
                                           final ListLinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        originalUrl = getLinkHandler().getOriginalUrl() == null ? "" : getLinkHandler().getOriginalUrl();
        final String[] fieldAndValue = InternetArchiveChannelLinkHandlerFactory.extractChannelQuery(
                originalUrl);
        field = fieldAndValue[0];
        value = fieldAndValue[1];
        if (value.isEmpty()) {
            throw new ExtractionException("Invalid or unknown channel");
        }
        fetchFirstPage(downloader, null);
    }

    private void fetchFirstPage(final Downloader downloader, @Nullable final String cursor)
            throws IOException, ExtractionException {

        final String fieldQuery = "creator".equals(field) ? "creator" : "uploader";
        final String query = fieldQuery + ":\"" + value.replace("\"", "") + "\" AND mediatype:"
                + "(movies OR video OR audio OR etree)";
        final StringBuilder url = new StringBuilder(InternetArchiveUtils.SEARCH_URL + "?q="
                + InternetArchiveUtils.urlEncode(query));
        url.append("&fl[]=identifier&fl[]=title&fl[]=description&fl[]=creator&fl[]=subject");
        url.append("&fl[]=date&fl[]=publicdate&fl[]=addeddate&fl[]=runtime&fl[]=downloads");
        url.append("&fl[]=mediatype");
        url.append("&rows=").append(InternetArchiveUtils.ITEMS_PER_PAGE);
        url.append("&page=1");
        url.append("&output=json");
        if (cursor != null && !cursor.isEmpty()) {

        }

        final JsonObject response = InternetArchiveUtils.getJson(downloader, url.toString());
        final JsonObject responseObj = InternetArchiveUtils.objectOrNull(response, "response");
        final JsonArray docs = responseObj == null ? null : responseObj.getArray("docs");
        if (docs != null) {
            for (final Object item : docs) {
                if (item instanceof JsonObject) {
                    final StreamInfoItem stream = InternetArchiveInfoItems.toStreamInfoItem(
                            (JsonObject) item, getServiceId(), value);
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
        return value;
    }

    @Nonnull
    @Override
    public String getAvatarUrl() {
        if (originalUrl.contains("@")) {
            return InternetArchiveUtils.BASE_URL + "/services/img/@"
                    + InternetArchiveUtils.urlEncode(value);
        }
        return InternetArchiveUtils.BASE_URL + "/favicon.ico";
    }

    @Nonnull
    @Override
    public String getBannerUrl() {
        return "";
    }

    @Override
    public long getSubscriberCount() {
        return -1;
    }

    @Nonnull
    @Override
    public String getDescription() {
        if ("Internet Archive".equals(value)) {
            return "Official uploads from the Internet Archive";
        }
        if ("uploader".equals(field)) {
            return "Content uploaded by " + value;
        }
        return "Content credited to " + value + " on the Internet Archive";
    }

    @Override
    public boolean isVerified() {
        return false;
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
