package org.pipepipe.plugins.redbulltv;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import javax.annotation.Nullable;

import java.util.List;
import java.util.regex.Pattern;

public class RedBullTvPlaylistLinkHandlerFactory extends ListLinkHandlerFactory {
    private static final Pattern PLAYLIST_URL_REGEX = Pattern.compile(
            "redbull\\.com/.*?/(?:shows|discover)/", Pattern.CASE_INSENSITIVE);

    @Override
    public String getId(final String url) throws ParsingException {
        if (url == null || url.isBlank() || !onAcceptUrl(url)) {
            throw new ParsingException("Invalid Red Bull TV playlist URL: " + url);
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
        return url != null && PLAYLIST_URL_REGEX.matcher(url).find();
    }
}
