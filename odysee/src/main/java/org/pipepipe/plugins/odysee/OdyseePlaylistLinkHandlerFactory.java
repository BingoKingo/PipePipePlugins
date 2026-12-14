package org.pipepipe.plugins.odysee;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import javax.annotation.Nullable;

import java.util.List;
import java.util.regex.Pattern;

public class OdyseePlaylistLinkHandlerFactory extends ListLinkHandlerFactory {
    private static final Pattern PLAYLIST_PATTERN = Pattern.compile(
            "^https://odysee\\.com/\\$/playlist/([0-9a-fA-F]+)$");
    private static final Pattern COLLECTION_PATTERN = Pattern.compile(
            "^https://odysee\\.com/\\$/playlist/([0-9a-fA-F-]+)$");
    private static final Pattern FAVORITES_PATTERN = Pattern.compile(
            "^https://odysee\\.com/\\$/playlist/favorites$");
    private static final Pattern WATCH_LATER_PATTERN = Pattern.compile(
            "^https://odysee\\.com/\\$/playlist/watchlater$");

    @Override
    public String getId(final String url) throws ParsingException {
        if (url == null || url.isBlank() || !onAcceptUrl(url)) {
            throw new ParsingException("Invalid playlist URL");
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
        return PLAYLIST_PATTERN.matcher(trimmed).matches()
                || COLLECTION_PATTERN.matcher(trimmed).matches()
                || FAVORITES_PATTERN.matcher(trimmed).matches()
                || WATCH_LATER_PATTERN.matcher(trimmed).matches();
    }
}
