package io.github.bingokingo.bitchute;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.LinkHandlerFactory;

import javax.annotation.Nullable;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class BitChuteStreamLinkHandlerFactory extends LinkHandlerFactory {
    private static final Pattern URL_PATTERN = Pattern.compile(
            "^https?://(?:[a-z0-9-]+\\.)?bitchute\\.com/(?:video|embed)/"
                    + "([a-zA-Z0-9_-]{11,})(?:[/?#].*)?$",
            Pattern.CASE_INSENSITIVE);

    @Override
    public String getId(final String url) throws ParsingException {
        final String id = findId(url);
        if (id == null) {
            throw new ParsingException("Invalid BitChute video URL: " + url);
        }
        return id;
    }

    @Override
    public String getUrl(final String id) {
        return BitChuteUtils.BASE_URL + "/video/" + id;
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
        return matcher.matches() ? matcher.group(1) : null;
    }
}
