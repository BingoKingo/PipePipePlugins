package org.pipepipe.plugins.internetarchive;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.LinkHandlerFactory;

import javax.annotation.Nullable;

import java.util.regex.Pattern;

public class InternetArchiveStreamLinkHandlerFactory extends LinkHandlerFactory {
    private static final Pattern DETAILS_URL = Pattern.compile(
            "archive\\.org/details/[^/?#]+", Pattern.CASE_INSENSITIVE);

    @Override
    public String getId(final String url) throws ParsingException {
        final String identifier = InternetArchiveUtils.extractIdentifierFromUrl(url);
        if (identifier == null || identifier.isEmpty()) {
            throw new ParsingException("Invalid Internet Archive URL: " + url);
        }
        return identifier;
    }

    @Override
    public String getUrl(final String id) {
        return InternetArchiveUtils.DETAILS_URL + "/" + (id == null ? "" : id);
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
        return !trimmed.contains("isArchivePlaylist=1");
    }
}
