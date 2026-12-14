package org.pipepipe.plugins.internetarchive;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import javax.annotation.Nullable;

import java.util.List;

public class InternetArchiveChannelLinkHandlerFactory extends ListLinkHandlerFactory {
    @Override
    public String getId(final String url) throws ParsingException {
        if (url == null || url.isBlank() || !onAcceptUrl(url)) {
            throw new ParsingException("Invalid channel URL");
        }
        final String[] fieldAndValue = extractChannelQuery(url);
        return fieldAndValue[0] + ":" + fieldAndValue[1];
    }

    @Override
    public String getUrl(final String id,
                         final List<FilterItem> contentFilter,
                         final List<FilterItem> sortFilter) {
        if (id == null || id.isEmpty()) {
            return "";
        }
        final int colon = id.indexOf(':');
        final String field = colon >= 0 ? id.substring(0, colon) : "creator";
        final String value = colon >= 0 ? id.substring(colon + 1) : id;
        return InternetArchiveUtils.BASE_URL + "/search?query=" + field + ":"
                + InternetArchiveUtils.urlEncode(value);
    }

    @Override
    public boolean onAcceptUrl(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return false;
        }
        final String[] fieldAndValue = extractChannelQuery(url);
        return !fieldAndValue[1].isEmpty();
    }

    static String[] extractChannelQuery(@Nullable final String url) {
        final String normalized = url == null ? "" : url.trim();
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile(
                "archive\\.org/(?:details/)?@([^/?#]+)").matcher(normalized);
        if (matcher.find()) {
            return new String[] {"creator", urlDecode(matcher.group(1))};
        }
        matcher = java.util.regex.Pattern.compile("archive\\.org/search(?:\\.php)?\\?query=creator:([^&#]+)")
                .matcher(normalized);
        if (matcher.find()) {
            return new String[] {"creator", stripSearchQuotes(urlDecode(matcher.group(1)))};
        }
        matcher = java.util.regex.Pattern.compile("archive\\.org/search(?:\\.php)?\\?query=uploader:([^&#]+)")
                .matcher(normalized);
        if (matcher.find()) {
            return new String[] {"uploader", stripSearchQuotes(urlDecode(matcher.group(1)))};
        }
        return new String[] {"creator", ""};
    }

    private static String stripSearchQuotes(@Nullable final String value) {
        if (value == null) {
            return "";
        }
        final String trimmed = value.trim();
        if (trimmed.length() >= 2 && trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
            return trimmed.substring(1, trimmed.length() - 1);
        }
        return trimmed;
    }

    private static String urlDecode(final String value) {
        try {
            return java.net.URLDecoder.decode(value, java.nio.charset.StandardCharsets.UTF_8);
        } catch (final IllegalArgumentException e) {
            return value;
        }
    }
}
