package org.pipepipe.plugins.nebula;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.LinkHandlerFactory;

import javax.annotation.Nullable;

import java.util.regex.Pattern;

public class NebulaStreamLinkHandlerFactory extends LinkHandlerFactory {
    private static final Pattern CONTENT_REGEX = Pattern.compile(
            "^https://nebula\\.tv/videos/([a-zA-Z0-9-_]+)/?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern EPISODE_REGEX = Pattern.compile(
            "^https://nebula\\.tv/([a-zA-Z0-9-_]+/[a-zA-Z0-9-_]+)/?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern CLASS_LESSON_REGEX = Pattern.compile(
            "^https://nebula\\.tv/([a-zA-Z0-9-_]+/[0-9]+)$", Pattern.CASE_INSENSITIVE);

    private static final Pattern RESERVED_FIRST_SEGMENTS = Pattern.compile(
            "^https://nebula\\.tv/(?:library|videos|classes|settings|login|signup|search)/.*$",
            Pattern.CASE_INSENSITIVE);

    @Override
    public String getId(final String url) throws ParsingException {
        if (url == null || url.isBlank() || !onAcceptUrl(url)) {
            throw new ParsingException("Invalid Nebula content URL: " + url);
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
        if (CONTENT_REGEX.matcher(trimmed).matches()) {
            return true;
        }
        if (CLASS_LESSON_REGEX.matcher(trimmed).matches()) {
            return true;
        }
        if (RESERVED_FIRST_SEGMENTS.matcher(trimmed).matches()) {
            return false;
        }
        return EPISODE_REGEX.matcher(trimmed).matches();
    }
}
