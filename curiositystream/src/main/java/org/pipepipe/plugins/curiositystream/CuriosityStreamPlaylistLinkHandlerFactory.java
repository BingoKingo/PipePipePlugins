package org.pipepipe.plugins.curiositystream;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import javax.annotation.Nullable;

import java.util.List;
import java.util.regex.Pattern;

public class CuriosityStreamPlaylistLinkHandlerFactory extends ListLinkHandlerFactory {
    private static final Pattern SERIES_URL = Pattern.compile(
            "^https://curiositystream\\.com/series/(\\d+)/?", Pattern.CASE_INSENSITIVE);

    @Override
    public String getId(final String url) throws ParsingException {
        if (url == null || url.isBlank() || !onAcceptUrl(url)) {
            throw new ParsingException("Invalid Collection URL: " + url);
        }
        final java.util.regex.Matcher matcher = SERIES_URL.matcher(url.trim());
        matcher.find();
        return matcher.group(1);
    }

    @Override
    public String getUrl(final String id,
                         final List<FilterItem> contentFilter,
                         final List<FilterItem> sortFilter) {
        return CuriosityStreamUtils.seriesUrl(id == null ? "" : id);
    }

    @Override
    public boolean onAcceptUrl(@Nullable final String url) {
        return url != null && SERIES_URL.matcher(url.trim()).matches();
    }
}
