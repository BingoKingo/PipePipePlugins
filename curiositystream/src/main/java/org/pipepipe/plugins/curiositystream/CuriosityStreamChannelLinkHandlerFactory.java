package org.pipepipe.plugins.curiositystream;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import javax.annotation.Nullable;

import java.util.List;
import java.util.regex.Pattern;

public class CuriosityStreamChannelLinkHandlerFactory extends ListLinkHandlerFactory {
    private static final Pattern CATEGORY_URL = Pattern.compile(
            "^https://curiositystream\\.com/categories/([a-zA-Z0-9_-]+)/?", Pattern.CASE_INSENSITIVE);
    private static final Pattern SERIES_URL = Pattern.compile(
            "^https://curiositystream\\.com/series/(\\d+)/?", Pattern.CASE_INSENSITIVE);

    @Override
    public String getId(final String url) throws ParsingException {
        if (url == null || url.isBlank() || !onAcceptUrl(url)) {
            throw new ParsingException("Invalid CuriosityStream channel URL: " + url);
        }
        return url.trim();
    }

    @Override
    public String getUrl(final String id,
                         final List<FilterItem> contentFilter,
                         final List<FilterItem> sortFilter) {
        return id == null ? "" : id;
    }

    @Override
    public boolean onAcceptUrl(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return false;
        }
        final String trimmed = url.trim();
        return CATEGORY_URL.matcher(trimmed).matches() || SERIES_URL.matcher(trimmed).matches();
    }

    @Nullable
    static String categorySlug(@Nullable final String url) {
        if (url == null) {
            return null;
        }
        final java.util.regex.Matcher matcher = CATEGORY_URL.matcher(url.trim());
        return matcher.find() ? matcher.group(1) : null;
    }

    @Nullable
    static String seriesId(@Nullable final String url) {
        if (url == null) {
            return null;
        }
        final java.util.regex.Matcher matcher = SERIES_URL.matcher(url.trim());
        return matcher.find() ? matcher.group(1) : null;
    }
}
