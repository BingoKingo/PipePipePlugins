package org.pipepipe.plugins.fosdem;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.LinkHandlerFactory;

import javax.annotation.Nullable;

import java.util.regex.Pattern;

public class FosdemStreamLinkHandlerFactory extends LinkHandlerFactory {
    private static final Pattern CONTENT_DETAILS_URL_REGEX = Pattern.compile(
            "^https?://(?:archive\\.)?fosdem\\.org/(\\d{4})/schedule/event/([^/?#]+)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern VIDEO_FILE_URL_REGEX = Pattern.compile(
            "^https?://video\\.fosdem\\.org/(\\d{4})/([^/?#]+)/([^/?#]+?)(?:\\.av1)?"
                    + "\\.(?:mp4|webm|vtt)(?:[?#].*)?$", Pattern.CASE_INSENSITIVE);

    @Override
    public String getId(final String url) throws ParsingException {
        if (url == null || url.isBlank() || !onAcceptUrl(url)) {
            throw new ParsingException("Invalid FOSDEM content URL: " + url);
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
        return CONTENT_DETAILS_URL_REGEX.matcher(trimmed).find()
                || VIDEO_FILE_URL_REGEX.matcher(trimmed).matches();
    }
}
