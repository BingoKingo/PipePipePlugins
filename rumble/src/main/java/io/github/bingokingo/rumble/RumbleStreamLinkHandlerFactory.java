package io.github.bingokingo.rumble;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.LinkHandlerFactory;

import javax.annotation.Nullable;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RumbleStreamLinkHandlerFactory extends LinkHandlerFactory {
    private static final Pattern URL_PATTERN = Pattern.compile(
            "^https?://(?:www\\.)?rumble\\.com/(v[a-zA-Z0-9]{4,})"
                    + "(?:-[^/?#]*)?(?:\\.html)?/?(?:[?#].*)?$",
            Pattern.CASE_INSENSITIVE);

    @Override
    public String getId(final String url) throws ParsingException {
        final String id = findId(url);
        if (id == null) {
            throw new ParsingException("Invalid Rumble video URL: " + url);
        }
        return id;
    }

    @Override
    public String getUrl(final String id) throws ParsingException {
        if (id == null || !id.matches("v[a-zA-Z0-9]{4,}")) {
            throw new ParsingException("Invalid Rumble video id: " + id);
        }
        return RumbleUtils.BASE_URL + "/" + id;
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
        final Matcher matcher = URL_PATTERN.matcher(url.trim());
        return matcher.matches() ? matcher.group(1) : null;
    }
}
