package io.github.bingokingo.rumble;

import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.parser.Parser;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;

import javax.annotation.Nullable;

import java.net.URI;
import java.util.Locale;

final class RumbleInfoItems {
    private RumbleInfoItems() {
    }

    @Nullable
    static StreamInfoItem fromElement(final Element element, final int serviceId,
                                      final String baseUrl) {
        final Element anchor = element.selectFirst("a.video-item--a");
        if (anchor == null) {
            return null;
        }
        final String url = RumbleUtils.resolveUrl(anchor.attr("href"), baseUrl);
        if (url == null || url.isEmpty()) {
            return null;
        }

        Element titleElement = element.selectFirst("h3.video-item--title");
        String name = titleElement == null ? "" : titleElement.text().trim();
        if (name.isEmpty()) {
            name = anchor.attr("title").trim();
        }
        if (name.isEmpty()) {
            return null;
        }
        name = Parser.unescapeEntities(name, false);

        final StreamInfoItem item = new StreamInfoItem(serviceId, url, name, StreamType.VIDEO_STREAM);
        item.setDuration(durationFromElement(element));

        Element image = element.selectFirst("img.video-item--img");
        if (image == null) {
            image = element.selectFirst("img.video-item--img-img");
        }
        if (image != null) {
            String thumbnail = image.absUrl("src");
            if (thumbnail.isEmpty()) {
                thumbnail = image.absUrl("data-src");
            }
            item.setThumbnailUrl(thumbnail);
        }

        final Element views = element.selectFirst(".video-item--views");
        item.setViewCount(views == null ? -1L : RumbleUtils.parseCount(views.text()));
        addUploader(element, item, baseUrl);
        addUploadDate(element, item);
        return item;
    }

    @Nullable
    static String nextPageUrl(final Document document, final String currentUrl) {
        final Element nextLink = document.selectFirst("link[rel=next]");
        if (nextLink == null || nextLink.attr("href").isBlank()) {
            return null;
        }
        final String resolved = RumbleUtils.resolveUrl(nextLink.attr("href"), currentUrl);
        if (resolved == null) {
            return null;
        }
        try {
            final String host = URI.create(resolved).getHost();
            if (host == null) {
                return null;
            }
            final String lowerHost = host.toLowerCase(Locale.ROOT);
            if (!"rumble.com".equals(lowerHost) && !"www.rumble.com".equals(lowerHost)) {
                return null;
            }
            return resolved;
        } catch (final IllegalArgumentException e) {
            return null;
        }
    }

    private static long durationFromElement(final Element element) {
        final Element duration = element.selectFirst(".video-item--duration");
        if (duration == null) {
            return -1L;
        }
        String value = duration.attr("data-value").trim();
        if (value.isEmpty()) {
            value = duration.text().trim();
        }
        return RumbleUtils.parseDuration(value);
    }

    private static void addUploader(final Element element, final StreamInfoItem item,
                                    final String baseUrl) {
        final Element address = element.selectFirst("address.video-item--by");
        if (address == null) {
            return;
        }

        String uploaderName = "";
        final Element uploaderNameElement = address.selectFirst("div");
        if (uploaderNameElement != null) {
            uploaderName = uploaderNameElement.text().trim();
        }
        if (uploaderName.isEmpty()) {
            uploaderName = address.text().trim();
            if (uploaderName.toLowerCase(Locale.ROOT).startsWith("by ")) {
                uploaderName = uploaderName.substring(3).trim();
            }
        }
        item.setUploaderName(uploaderName);

        final Element uploaderLink = address.selectFirst("a");
        if (uploaderLink != null) {
            final String uploaderUrl = RumbleUtils.resolveUrl(uploaderLink.attr("href"), baseUrl);
            if (uploaderUrl != null) {
                item.setUploaderUrl(uploaderUrl);
            }
        }
    }

    private static void addUploadDate(final Element element, final StreamInfoItem item) {
        final Element date = element.selectFirst(".video-item--time");
        if (date == null) {
            return;
        }
        final String textualDate = date.attr("datetime").trim();
        if (!textualDate.isEmpty()) {
            item.setTextualUploadDate(textualDate);
            item.setUploadDate(RumbleUtils.parseDate(textualDate));
        }
    }
}
