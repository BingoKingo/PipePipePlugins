package org.pipepipe.plugins.redbulltv;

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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RedBullTvChannelExtractor extends ChannelExtractor {
    private static final Pattern CHANNEL_PARSE_REGEX = Pattern.compile(
            "redbull\\.com/([^/]+)/(shows|events|athlete)/([^/]+)", Pattern.CASE_INSENSITIVE);

    @Nullable
    private JsonObject metadata;
    @Nonnull
    private final List<StreamInfoItem> items = new ArrayList<>();

    public RedBullTvChannelExtractor(final StreamingService service,
                                     final ListLinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String url = getLinkHandler().getOriginalUrl();

        if (RedBullTvUtils.BASE_URL.equals(url)) {
            fetchRootFeed(downloader);
            return;
        }

        final Matcher matcher = CHANNEL_PARSE_REGEX.matcher(url == null ? "" : url);
        if (!matcher.find()) {
            throw new ExtractionException("Invalid channel URL");
        }
        final String urlLocale = matcher.group(1);
        final String channelType = matcher.group(2).toLowerCase(java.util.Locale.ROOT);
        final String slug = matcher.group(3);
        final String apiLocale = RedBullTvUrls.convertUrlLocaleToApiLocale(urlLocale);

        final String apiType;
        if ("events".equals(channelType)) {
            apiType = "event-profiles";
        } else if ("athlete".equals(channelType)) {
            apiType = "person-profiles";
        } else {
            apiType = "shows";
        }


        try {
            final JsonObject metadataResp = RedBullTvUtils.getJson(downloader,
                    RedBullTvUtils.API_BASE_URL + "/feed/" + apiLocale
                            + "?filter[type]=" + apiType
                            + "&filter[uriSlug]=" + slug
                            + "&page[limit]=1&rb3Schema=v1:cardList");
            final JsonArray data = metadataResp.getArray("data");
            if (data != null && !data.isEmpty() && data.get(0) instanceof JsonObject) {
                metadata = (JsonObject) data.get(0);
            }
        } catch (final IOException | ExtractionException e) {

        }

        if ("event-profiles".equals(apiType)) {
            fetchEventVideos(downloader, apiLocale);
        } else if ("person-profiles".equals(apiType)) {
            fetchAthleteVideos(downloader, slug);
        } else if ("shows".equals(apiType)) {

        }
    }

    private void fetchRootFeed(final Downloader downloader) throws IOException, ExtractionException {
        final JsonObject response = RedBullTvUtils.getJson(downloader,
                RedBullTvUtils.API_BASE_URL + "/feed/" + RedBullTvUtils.locale()
                        + "?filter[type]=videos,shows,films,episode-videos,live-videos"
                        + "&page[limit]=20&page[offset]=0&scoring=freshness&spaces=rbtv"
                        + "&rb3Schema=v1:cardList&rb3UseEditorialTitle=true");
        final JsonArray data = response.getArray("data");
        if (data != null) {
            for (final Object value : data) {
                if (!(value instanceof JsonObject)) {
                    continue;
                }
                addItem((JsonObject) value);
            }
        }
    }

    private void fetchEventVideos(final Downloader downloader, final String apiLocale)
            throws IOException, ExtractionException {
        if (metadata == null) {
            throw new ExtractionException("Channel not found");
        }
        final String id = RedBullTvUtils.stringOrEmpty(metadata, "id");
        if (id.isEmpty()) {
            return;
        }
        final String locale = id.split(":").length > 4 ? id.split(":")[4] : "en-INT";
        final JsonObject response = RedBullTvUtils.getJson(downloader,
                RedBullTvUtils.API_BASE_URL + "/feed/" + locale + "/related-to/" + id
                        + "?filter[type]=episode-videos,live-videos,recap-videos,videos"
                        + "&scoring=freshness&page[limit]=20&page[offset]=0"
                        + "&rb3Schema=v1:cardList");
        final JsonArray data = response.getArray("data");
        if (data != null) {
            for (final Object value : data) {
                if (value instanceof JsonObject) {
                    addItem((JsonObject) value);
                }
            }
        }
    }

    private void fetchAthleteVideos(final Downloader downloader, final String slug)
            throws IOException, ExtractionException {
        final String tagUrl = RedBullTvUtils.API_BASE_URL + "/feed/en-INT"
                + "?filter[relationships.tags]=rrn:slug:person-profiles:" + slug
                + "&filter[type]=rrn:content:shows,rrn:content:films,rrn:content:episode-videos,"
                + "rrn:content:videos&scoring=featuredFresh&score.featuredFresh.subType=rail2"
                + "&page[limit]=20&page[offset]=0&rb3Schema=v1:cardList";
        JsonObject response;
        try {
            response = RedBullTvUtils.getJson(downloader, tagUrl);
        } catch (final IOException | ExtractionException e) {
            response = null;
        }
        JsonArray data = response == null ? null : response.getArray("data");
        if (data == null || data.isEmpty()) {
            final String tileUrl = RedBullTvUtils.API_BASE_URL + "/feed/en-INT/related-to/"
                    + "rrn:slug:person-profiles:" + slug
                    + "?scoring=featured&score.featured.subType=editorsPick"
                    + "&score.featured.localeMixing=en-INT&disableUsageRestrictions=true"
                    + "&filter[type]=episode-videos,films,videos,live-videos,recap-videos"
                    + "&page[limit]=20&rb3Schema=v1:cardList";
            response = RedBullTvUtils.getJson(downloader, tileUrl);
            data = response.getArray("data");
        }
        if (data != null) {
            for (final Object value : data) {
                if (value instanceof JsonObject) {
                    addItem((JsonObject) value);
                }
            }
        }
    }

    private void addItem(final JsonObject content) {
        final String type = RedBullTvUtils.stringOrEmpty(content, "type");
        final String id = RedBullTvUtils.stringOrEmpty(content, "id");
        if (id.contains("shows") || "shows".equals(type) || "show".equals(type)) {
            return;
        }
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
        if (getLinkHandler().getOriginalUrl() == null
                || RedBullTvUtils.BASE_URL.equals(getLinkHandler().getOriginalUrl())) {
            return "Red Bull TV";
        }
        if (metadata == null) {
            return "Red Bull TV";
        }
        final String title = RedBullTvInfoItems.title(metadata);
        return title.isEmpty() ? "Red Bull TV" : title;
    }

    @Nonnull
    @Override
    public String getAvatarUrl() {
        return RedBullTvUtils.extractImage(metadata);
    }

    @Nonnull
    @Override
    public String getBannerUrl() {
        return RedBullTvUtils.extractImage(metadata);
    }

    @Override
    public long getSubscriberCount() {
        return -1;
    }

    @Nonnull
    @Override
    public String getDescription() {
        return RedBullTvInfoItems.description(metadata);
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
