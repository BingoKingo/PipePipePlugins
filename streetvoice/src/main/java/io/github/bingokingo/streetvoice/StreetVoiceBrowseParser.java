package io.github.bingokingo.streetvoice;

import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class StreetVoiceBrowseParser {
    private static final Pattern SONG_ID_PATTERN = Pattern.compile("/songs/(\\d+)/?");

    private StreetVoiceBrowseParser() {
    }

    static List<StreamInfoItem> parseSongs(@Nullable final Document document,
                                           final int serviceId) {
        final List<StreamInfoItem> items = new ArrayList<>();
        if (document == null) {
            return items;
        }
        for (final Element element : document.select("li.work-item")) {
            final StreamInfoItem item = toStreamInfoItem(element, serviceId);
            if (item != null) {
                items.add(item);
            }
        }
        return items;
    }

    @Nullable
    private static StreamInfoItem toStreamInfoItem(@Nullable final Element element,
                                                   final int serviceId) {
        if (element == null) {
            return null;
        }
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
        final String title = collapseWhitespace(titleElement == null ? "" : titleElement.text());
        if (title.isEmpty()) {
            return null;
        }

        final StreamInfoItem item = new StreamInfoItem(serviceId, href, title,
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
        String thumbnail = "";
        if (image != null) {
            thumbnail = resolveUrl(image.hasAttr("src") ? image.attr("src") : "");
        }
        item.setThumbnailUrl(thumbnail);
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
}
