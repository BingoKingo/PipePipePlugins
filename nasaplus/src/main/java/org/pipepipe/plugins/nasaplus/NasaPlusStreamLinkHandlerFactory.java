package org.pipepipe.plugins.nasaplus;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.LinkHandlerFactory;

import javax.annotation.Nullable;

import java.util.regex.Pattern;

public class NasaPlusStreamLinkHandlerFactory extends LinkHandlerFactory {
    private static final Pattern VIDEO_URL_REGEX = Pattern.compile(
            "plus\\.nasa\\.gov/video/([^/?#]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern SCHEDULED_VIDEO_URL_REGEX = Pattern.compile(
            "plus\\.nasa\\.gov/scheduled-video/([^/?#]+)", Pattern.CASE_INSENSITIVE);

    @Override
    public String getId(final String url) throws ParsingException {
        if (url == null || url.isBlank() || !onAcceptUrl(url)) {
            throw new ParsingException("Invalid NASA+ video URL: " + url);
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
        return VIDEO_URL_REGEX.matcher(trimmed).find()
                || SCHEDULED_VIDEO_URL_REGEX.matcher(trimmed).find();
    }
}
