package org.pipepipe.plugins.tedtalks;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import javax.annotation.Nullable;

import java.util.List;
import java.util.regex.Pattern;

public class TedTalksPlaylistLinkHandlerFactory extends ListLinkHandlerFactory {
    private static final Pattern PLAYLIST_URL = Pattern.compile(
            "^https?://(www\\.)?ted\\.com/playlists/\\d+(/[a-zA-Z0-9_-]+)?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern TOPIC_URL = Pattern.compile(
            "^https?://(www\\.)?ted\\.com/topics/[a-zA-Z0-9_+-]+$", Pattern.CASE_INSENSITIVE);

    @Override
    public String getId(final String url) throws ParsingException {
        if (url == null || url.isBlank() || !onAcceptUrl(url)) {
            throw new ParsingException("Invalid TED playlist URL: " + url);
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
        return PLAYLIST_URL.matcher(trimmed).matches() || TOPIC_URL.matcher(trimmed).matches();
    }
}
