package org.pipepipe.plugins.kick;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.LinkHandlerFactory;

import javax.annotation.Nullable;

import java.util.regex.Pattern;

public class KickStreamLinkHandlerFactory extends LinkHandlerFactory {
    private static final Pattern LIVE_URL = Pattern.compile(
            "(?:https?://)?(?:www\\.)?kick\\.com/[a-zA-Z0-9-_]+/?(?:[?#].*)?$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern VOD_URL = Pattern.compile(
            "(?:https?://)?(?:www\\.)?kick\\.com/[a-zA-Z0-9-_]+/videos/[a-zA-Z0-9-_]+/?(?:[?#].*)?$",
            Pattern.CASE_INSENSITIVE);

    @Override
    public String getId(final String url) throws ParsingException {
        if (url == null || url.isBlank() || !onAcceptUrl(url)) {
            throw new ParsingException("Invalid Kick URL: " + url);
        }
        return url.trim();
    }

    @Override
    public String getUrl(final String id) {
        return id == null ? "" : id;
    }

    @Override
    public boolean onAcceptUrl(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return false;
        }
        final String trimmed = url.trim();
        return VOD_URL.matcher(trimmed).matches() || LIVE_URL.matcher(trimmed).matches();
    }
}
