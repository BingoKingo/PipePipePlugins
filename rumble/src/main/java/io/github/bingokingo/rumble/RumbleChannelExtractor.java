package io.github.bingokingo.rumble;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.channel.ChannelExtractor;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.AntiBotException;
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
import java.util.Map;

public class RumbleChannelExtractor extends ChannelExtractor {
    private Document doc = new Document("");

    public RumbleChannelExtractor(final StreamingService service,
                                  final ListLinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        doc = fetchDocument(getUrl());
    }

    @Nonnull
    @Override
    public String getName() throws ParsingException {
        assertPageFetched();
        final Element title = doc.selectFirst("title");
        if (title != null && !title.text().isBlank()) {
            return title.text().trim();
        }
        return getId();
    }

    @Nonnull
    @Override
    public String getAvatarUrl() throws ParsingException {
        assertPageFetched();
        final Element image = doc.selectFirst(
                "div.channel-header--content img, div.listing-header--content img");
        if (image == null) {
            return "";
        }
        final String src = image.absUrl("src");
        return src.isEmpty() ? image.absUrl("data-src") : src;
    }

    @Nonnull
    @Override
    public String getBannerUrl() throws ParsingException {
        assertPageFetched();
        final Element image = doc.selectFirst(
                "div.channel-header--backsplash img, div.listing-header--backsplash img");
        if (image == null) {
            return "";
        }
        final String src = image.absUrl("src");
        return src.isEmpty() ? image.absUrl("data-src") : src;
    }

    @Override
    public long getSubscriberCount() throws ParsingException {
        assertPageFetched();
        final Element subscriberCount = doc.selectFirst("div.channel-header--title > span");
        return subscriberCount == null ? UNKNOWN_SUBSCRIBER_COUNT
                : RumbleUtils.parseCount(subscriberCount.text());
    }

    @Nonnull
    @Override
    public String getDescription() throws ParsingException {
        assertPageFetched();
        final Element meta = doc.selectFirst("meta[property=og:description], meta[name=description]");
        return meta == null ? "" : meta.attr("content");
    }

    @Override
    public boolean isVerified() throws ParsingException {
        assertPageFetched();
        return doc.selectFirst("svg.channel-header--verified, svg.listing-header--verified") != null;
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getInitialPage()
            throws IOException, ExtractionException {
        return extract(getUrl(), doc, getServiceId());
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getPage(@Nonnull final Page page)
            throws IOException, ExtractionException {
        final String pageUrl = page.getUrl();
        if (pageUrl == null || pageUrl.isBlank()) {
            throw new ParsingException("Channel page does not contain a URL");
        }
        return extract(pageUrl, fetchDocument(pageUrl), getServiceId());
    }

    private static InfoItemsPage<StreamInfoItem> extract(final String url, final Document document,
                                                        final int serviceId)
            throws ParsingException {
        final List<StreamInfoItem> items = new ArrayList<>();
        int filteredCount = 0;
        for (final Element element : document.select("li.video-listing-entry")) {
            final StreamInfoItem item = RumbleInfoItems.fromElement(element, serviceId, url);
            if (item == null) {
                filteredCount++;
            } else {
                items.add(item);
            }
        }
        final String nextPage = RumbleInfoItems.nextPageUrl(document, url);
        return new InfoItemsPage<>(items, nextPage == null ? null : new Page(nextPage),
                List.of(), filteredCount);
    }

    private Document fetchDocument(@Nullable final String url) throws IOException, ExtractionException {
        if (url == null || url.isBlank()) {
            throw new ParsingException("URL is empty");
        }
        final Response response = getDownloader().get(url, Map.of(), getExtractorLocalization());
        if (response == null) {
            throw new ContentNotAvailableException("Rumble at " + url + ": empty HTTP response");
        }
        if (response.responseCode() < 200 || response.responseCode() >= 300) {
            throw new ContentNotAvailableException("Rumble at " + url + ": HTTP "
                    + response.responseCode());
        }
        final String body = response.responseBody();
        if (body.contains("Just a moment...") || body.contains("challenge-error-text")) {
            throw new AntiBotException(getServiceId(), "Rumble returned an anti-bot challenge");
        }
        return Jsoup.parse(body, url);
    }
}
