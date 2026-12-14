package io.github.bingokingo.streetvoice;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.kiosk.KioskExtractor;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class StreetVoiceKioskExtractor extends KioskExtractor<StreamInfoItem> {
    static final List<String> KIOSK_IDS = List.of("類型", "熱門類型");

    private static final Pattern SONG_ID_PATTERN = Pattern.compile("/songs/(\\d+)/?");

    public StreetVoiceKioskExtractor(final StreamingService service,
                                     final ListLinkHandler linkHandler,
                                     final String kioskId) {
        super(service, linkHandler, kioskId);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader) {
    }

    @Nonnull
    @Override
    public String getName() {
        return getId();
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getInitialPage()
            throws IOException, ExtractionException {
        return fetchPage(1);
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getPage(@Nonnull final Page page)
            throws IOException, ExtractionException {
        return fetchPage(parsePageNumber(page.getId()));
    }

    private InfoItemsPage<StreamInfoItem> fetchPage(final int pageNumber)
            throws IOException, ExtractionException {
        final String path = pagePath(getId(), pageNumber);
        final String url = StreetVoiceUtils.BASE_URL + path;
        final Response response = getDownloader().get(url, Map.of(), getExtractorLocalization());
        if (response == null || response.responseCode() < 200 || response.responseCode() >= 300) {
            final int responseCode = response == null ? -1 : response.responseCode();
            throw new ContentNotAvailableException("StreetVoice kiosk failed: HTTP "
                    + responseCode);
        }

        final Document document = Jsoup.parse(response.responseBody());
        final List<StreamInfoItem> items = new ArrayList<>();
        final Elements elements = document.select("li.work-item");
        for (final Element element : elements) {
            final StreamInfoItem item = toStreamInfoItem(element);
            if (item != null) {
                items.add(item);
            }
        }

        Page nextPage = null;
        if (isPagedKiosk(getId()) && !items.isEmpty()) {
            nextPage = new Page(url, String.valueOf(pageNumber + 1));
        }
        return new InfoItemsPage<>(items, nextPage, List.of());
    }

    @Nullable
    private StreamInfoItem toStreamInfoItem(@Nonnull final Element element) {
        final Element songLink = findSongLink(element);
        if (songLink == null) {
            return null;
        }
        final String href = resolveUrl(songLink.attr("href"));
        final Matcher idMatcher = SONG_ID_PATTERN.matcher(href);
        if (!idMatcher.find()) {
            return null;
        }
        final Element titleElement = element.select(".work-item-info h4 a").first();
        final String title = titleElement == null ? "" : collapseWhitespace(titleElement.text());
        if (title.isEmpty()) {
            return null;
        }

        final StreamInfoItem item = new StreamInfoItem(getServiceId(), href, title,
                StreamType.AUDIO_STREAM);
        item.setDuration(-1);
        item.setViewCount(-1);

        final Element artistElement = element.select(".work-item-info h5 a").first();
        if (artistElement != null) {
            item.setUploaderName(collapseWhitespace(artistElement.text()));
            final String artistHref = resolveUrl(artistElement.attr("href"));
            if (!artistHref.isEmpty()) {
                item.setUploaderUrl(artistHref);
            }
        }

        final Element image = element.select("img").first();
        if (image != null) {
            final String src = image.hasAttr("src") ? image.attr("src") : "";
            final String resolved = resolveUrl(src);
            if (!resolved.isEmpty()) {
                item.setThumbnailUrl(resolved);
            }
        }
        return item;
    }

    @Nullable
    private static Element findSongLink(@Nonnull final Element element) {
        for (final Element link : element.select("a[href*=\"/songs/\"]")) {
            if (SONG_ID_PATTERN.matcher(link.attr("href")).find()) {
                return link;
            }
        }
        return null;
    }

    private static String resolveUrl(@Nullable final String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        final String trimmed = value.trim();
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            return trimmed;
        }
        return StreetVoiceUtils.BASE_URL + (trimmed.startsWith("/") ? trimmed : "/" + trimmed);
    }

    private static String collapseWhitespace(@Nullable final String value) {
        if (value == null) {
            return "";
        }
        return value.replaceAll("\\s+", " ").trim();
    }

    static String pagePath(final String kioskId, final int pageNumber) {
        final int page = Math.max(1, pageNumber);
        if ("類型".equals(kioskId)) {
            return "/music/browse/0/recommend/latest/" + pageQuery(page);
        }
        return "/music/charts/realtime/all/";
    }

    private static String pageQuery(final int pageNumber) {
        return pageNumber <= 1 ? "" : "?page=" + pageNumber;
    }

    private static boolean isPagedKiosk(@Nullable final String kioskId) {
        return "類型".equals(kioskId);
    }

    private static int parsePageNumber(@Nullable final String value) {
        if (value == null || value.isBlank()) {
            return 1;
        }
        try {
            return Math.max(1, Integer.parseInt(value.trim()));
        } catch (final NumberFormatException e) {
            return 1;
        }
    }
}
