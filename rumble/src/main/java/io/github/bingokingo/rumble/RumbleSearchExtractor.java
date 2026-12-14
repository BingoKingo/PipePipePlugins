package io.github.bingokingo.rumble;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.AntiBotException;
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandler;
import org.schabi.newpipe.extractor.search.SearchExtractor;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class RumbleSearchExtractor extends SearchExtractor {
    private Document doc = new Document("");

    public RumbleSearchExtractor(final StreamingService service,
                                 final SearchQueryHandler queryHandler) {
        super(service, queryHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        doc = fetchDocument(getUrl());
    }

    @Nonnull
    @Override
    protected InfoItemsPage<InfoItem> getInitialPageInternal()
            throws IOException, ExtractionException {
        if (getSearchString().isBlank()) {
            return new InfoItemsPage<>(List.of(), null, List.of());
        }
        return extractAndGetInfoItemsFromPage(doc, getUrl());
    }

    @Nonnull
    @Override
    protected InfoItemsPage<InfoItem> getPageInternal(@Nonnull final Page page)
            throws IOException, ExtractionException {
        final String pageUrl = page.getUrl();
        if (pageUrl == null || pageUrl.isBlank()) {
            throw new ParsingException("Search page does not contain a URL");
        }
        return extractAndGetInfoItemsFromPage(fetchDocument(pageUrl), pageUrl);
    }

    private InfoItemsPage<InfoItem> extractAndGetInfoItemsFromPage(final Document document,
                                                                   final String url)
            throws ParsingException {
        final List<InfoItem> items = new ArrayList<>();
        int filteredCount = 0;
        for (final Element element : document.select("li.video-listing-entry")) {
            final StreamInfoItem item = RumbleInfoItems.fromElement(element, getServiceId(), url);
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
