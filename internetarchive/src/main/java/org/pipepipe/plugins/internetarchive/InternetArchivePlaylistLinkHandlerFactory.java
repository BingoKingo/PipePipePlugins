package org.pipepipe.plugins.internetarchive;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import javax.annotation.Nullable;

import java.util.List;
import java.util.regex.Pattern;

public class InternetArchivePlaylistLinkHandlerFactory extends ListLinkHandlerFactory {
    private static final Pattern DETAILS_URL = Pattern.compile(
            "archive\\.org/details/[^/?#]+", Pattern.CASE_INSENSITIVE);

    @Override
    public String getId(final String url) throws ParsingException {
        final String identifier = InternetArchiveUtils.extractIdentifierFromUrl(url);
        if (identifier == null || identifier.isEmpty()) {
            throw new ParsingException("Invalid playlist URL");
        }
        return identifier;
    }

    @Override
    public String getUrl(final String id,
                         final List<FilterItem> contentFilter,
                         final List<FilterItem> sortFilter) {
        return InternetArchiveUtils.DETAILS_URL + "/" + (id == null ? "" : id)
                + "?isArchivePlaylist=1";
    }

    @Override
    public boolean onAcceptUrl(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return false;
        }
        final String trimmed = url.trim();
        if (!DETAILS_URL.matcher(trimmed).find()) {
            return false;
        }
        if (trimmed.matches("(?i).*archive\\.org/details/@.*")) {
            return false;
        }
        if (InternetArchiveUtils.extractSelectedFileFromUrl(trimmed) != null) {
            return false;
        }
        if (trimmed.contains("isArchiveContent=1")) {
            return false;
        }
        return trimmed.contains("isArchivePlaylist=1");
    }
}
