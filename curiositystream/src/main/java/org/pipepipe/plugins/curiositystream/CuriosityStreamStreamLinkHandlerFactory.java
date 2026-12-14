package org.pipepipe.plugins.curiositystream;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.LinkHandlerFactory;

import javax.annotation.Nullable;

import java.util.regex.Pattern;

public class CuriosityStreamStreamLinkHandlerFactory extends LinkHandlerFactory {
    private static final Pattern CONTENT_URL = Pattern.compile(
            "^https://curiositystream\\.com/(?:title|video|media|documentary|episode)/(\\d+)/?",
            Pattern.CASE_INSENSITIVE);

    @Override
    public String getId(final String url) throws ParsingException {
        final String id = findId(url);
        if (id == null) {
            throw new ParsingException("Invalid Curiosity Stream URL: " + url);
        }
        return id;
    }

    @Override
    public String getUrl(final String id) {
        return CuriosityStreamUtils.BASE_URL + "/video/" + id;
    }

    @Override
    public boolean onAcceptUrl(@Nullable final String url) {
        return findId(url) != null;
    }

    @Nullable
    private static String findId(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        final java.util.regex.Matcher matcher = CONTENT_URL.matcher(url.trim());
        return matcher.matches() ? matcher.group(1) : null;
    }
}
