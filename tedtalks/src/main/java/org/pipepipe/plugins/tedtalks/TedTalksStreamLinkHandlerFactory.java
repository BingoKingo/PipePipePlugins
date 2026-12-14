package org.pipepipe.plugins.tedtalks;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.LinkHandlerFactory;

import javax.annotation.Nullable;

import java.util.regex.Pattern;

public class TedTalksStreamLinkHandlerFactory extends LinkHandlerFactory {
    private static final Pattern TALK_URL = Pattern.compile(
            "^https?://(www\\.)?ted\\.com/talks/[^/\\s]+(\\?.*)?$", Pattern.CASE_INSENSITIVE);

    @Override
    public String getId(final String url) throws ParsingException {
        final String id = findSlug(url);
        if (id == null) {
            throw new ParsingException("Invalid TED talk URL: " + url);
        }
        return id;
    }

    @Override
    public String getUrl(final String id) {
        return TedTalksUtils.TALKS_URL + "/" + (id == null ? "" : id);
    }

    @Override
    public boolean onAcceptUrl(@Nullable final String url) {
        return findSlug(url) != null;
    }

    @Nullable
    private static String findSlug(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        final String trimmed = url.trim();
        if (!TALK_URL.matcher(trimmed).matches()) {
            return null;
        }
        final java.util.regex.Matcher matcher = Pattern.compile(
                "ted\\.com/talks/([^?#]+)", Pattern.CASE_INSENSITIVE).matcher(trimmed);
        return matcher.find() ? matcher.group(1) : null;
    }
}
