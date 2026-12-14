package org.pipepipe.plugins.mixcloud;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import javax.annotation.Nullable;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MixcloudPlaylistLinkHandlerFactory extends ListLinkHandlerFactory {
    private static final Pattern PLAYLIST_URL = Pattern.compile(
            "^https://www\\.mixcloud\\.com/([^/]+)/playlists/([^/]+)/?$", Pattern.CASE_INSENSITIVE);

    @Override
    public String getId(final String url) throws ParsingException {
        if (url == null || url.isBlank()) {
            throw new ParsingException("Invalid Mixcloud playlist URL: " + url);
        }
        final Matcher matcher = PLAYLIST_URL.matcher(url.trim());
        if (!matcher.matches()) {
            throw new ParsingException("Invalid Mixcloud playlist URL: " + url);
        }
        return matcher.group(1) + ":" + matcher.group(2);
    }

    @Override
    public String getUrl(final String id,
                         final List<FilterItem> contentFilter,
                         final List<FilterItem> sortFilter) {
        if (id == null || id.isEmpty()) {
            return "";
        }
        final int colon = id.indexOf(':');
        if (colon < 0) {
            return id;
        }
        return MixcloudUtils.BASE_URL + "/" + id.substring(0, colon) + "/playlists/"
                + id.substring(colon + 1);
    }

    @Override
    public boolean onAcceptUrl(@Nullable final String url) {
        return url != null && PLAYLIST_URL.matcher(url.trim()).matches();
    }
}
