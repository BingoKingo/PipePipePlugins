package org.pipepipe.plugins.crunchyroll;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.LinkHandlerFactory;

import javax.annotation.Nullable;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CrunchyrollStreamLinkHandlerFactory extends LinkHandlerFactory {
    private static final Pattern URL_PATTERN = Pattern.compile(
            "^https?://(?:www\\.)?crunchyroll\\.com/(?:[a-z]{2}(?:-[a-z]{2})?/)?watch/"
                    + "([A-Za-z0-9]+)(?:/.*)?(?:\\?.*)?$",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    @Override
    public String getId(final String url) throws ParsingException {
        final String id = findId(url);
        if (id == null) {
            throw new ParsingException("Invalid Crunchyroll episode URL: " + url);
        }
        return id;
    }

    @Override
    public String getUrl(final String id) {
        return CrunchyrollUtils.episodeUrl(id, null);
    }

    @Override
    public boolean onAcceptUrl(final String url) {
        return findId(url) != null;
    }

    @Nullable
    private static String findId(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        final Matcher matcher = URL_PATTERN.matcher(url.trim());
        return matcher.matches() ? matcher.group(1).toUpperCase(java.util.Locale.ROOT) : null;
    }
}
