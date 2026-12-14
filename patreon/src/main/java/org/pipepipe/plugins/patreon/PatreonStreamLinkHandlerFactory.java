package org.pipepipe.plugins.patreon;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.LinkHandlerFactory;

import javax.annotation.Nullable;

import java.util.regex.Pattern;

public class PatreonStreamLinkHandlerFactory extends LinkHandlerFactory {
    private static final Pattern COLLECTIONS_PATH = Pattern.compile(
            "https://(?:www\\.)?patreon\\.com/cw/[^/?#]+/collections(?:[/?#]|$)",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern CONTENT_URL = Pattern.compile(
            "https://(?:www\\.)?patreon\\.com/(?:[^/]+/)?posts/.*-(\\d+)/?",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    @Override
    public String getId(final String url) throws ParsingException {
        final String id = findId(url);
        if (id == null) {
            throw new ParsingException("Invalid Patreon post URL: " + url);
        }
        return id;
    }

    @Override
    public String getUrl(final String id) {
        return PatreonUtils.postUrl(id == null ? "" : id);
    }

    @Override
    public boolean onAcceptUrl(@Nullable final String url) {
        return findId(url) != null;
    }

    @Nullable
    private static String findId(@Nullable final String url) {
        if (url == null || url.isBlank() || COLLECTIONS_PATH.matcher(url).find()) {
            return null;
        }
        return PatreonUtils.postIdFromUrl(url);
    }
}
