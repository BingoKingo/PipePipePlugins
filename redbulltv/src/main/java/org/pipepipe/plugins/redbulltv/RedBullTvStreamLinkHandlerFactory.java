package org.pipepipe.plugins.redbulltv;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.LinkHandlerFactory;

import javax.annotation.Nullable;

import java.util.regex.Pattern;

public class RedBullTvStreamLinkHandlerFactory extends LinkHandlerFactory {
    private static final Pattern CONTENT_DETAILS_URL_REGEX = Pattern.compile(
            "redbull\\.com/.*?/(?:videos|films|episodes|live-events|events|live|podcast-episodes)/",
            Pattern.CASE_INSENSITIVE);

    @Override
    public String getId(final String url) throws ParsingException {
        if (url == null || url.isBlank() || !onAcceptUrl(url)) {
            throw new ParsingException("Invalid Red Bull TV content URL: " + url);
        }
        return url.trim();
    }

    @Override
    public String getUrl(final String id) {
        return id == null ? "" : id;
    }

    @Override
    public boolean onAcceptUrl(@Nullable final String url) {
        return url != null && CONTENT_DETAILS_URL_REGEX.matcher(url).find();
    }
}
