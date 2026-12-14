package org.pipepipe.plugins.nebula;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import javax.annotation.Nullable;

import java.util.List;
import java.util.regex.Pattern;

public class NebulaPlaylistLinkHandlerFactory extends ListLinkHandlerFactory {
    private static final Pattern PLAYLIST_REGEX = Pattern.compile(
            "^https://content\\.api\\.nebula\\.app/video_playlists/(video_playlist:[a-z0-9]{8}-"
                    + "[a-z0-9]{4}-[a-z0-9]{4}-[a-z0-9]{4}-[a-z0-9]{12})/video_episodes/$",
            Pattern.CASE_INSENSITIVE);

    @Override
    public String getId(final String url) throws ParsingException {
        if (url == null || url.isBlank()) {
            throw new ParsingException("Invalid Nebula playlist URL: " + url);
        }
        final java.util.regex.Matcher matcher = PLAYLIST_REGEX.matcher(url.trim());
        if (!matcher.matches()) {
            throw new ParsingException("Invalid Nebula playlist URL: " + url);
        }
        return matcher.group(1);
    }

    @Override
    public String getUrl(final String id,
                         final List<FilterItem> contentFilter,
                         final List<FilterItem> sortFilter) {
        return NebulaUtils.CONTENT_API + "/video_playlists/" + (id == null ? "" : id)
                + "/video_episodes/";
    }

    @Override
    public boolean onAcceptUrl(@Nullable final String url) {
        return url != null && PLAYLIST_REGEX.matcher(url.trim()).matches();
    }
}
