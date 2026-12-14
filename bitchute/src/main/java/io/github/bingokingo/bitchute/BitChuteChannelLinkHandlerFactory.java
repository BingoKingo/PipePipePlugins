package io.github.bingokingo.bitchute;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import javax.annotation.Nullable;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class BitChuteChannelLinkHandlerFactory extends ListLinkHandlerFactory {
    private static final Pattern URL_PATTERN = Pattern.compile(
            "^https?://(?:[a-z0-9-]+\\.)?bitchute\\.com/channel/([a-zA-Z0-9_-]+)(?:[/?#].*)?$",
            Pattern.CASE_INSENSITIVE);

    @Override
    public String getId(final String url) throws ParsingException {
        if (url == null || url.isBlank()) {
            throw new ParsingException("Invalid BitChute channel URL: " + url);
        }
        final Matcher matcher = URL_PATTERN.matcher(url.trim());
        if (!matcher.matches()) {
            throw new ParsingException("Invalid BitChute channel URL: " + url);
        }
        return matcher.group(1);
    }

    @Override
    public String getUrl(final String id,
                         final List<FilterItem> contentFilter,
                         final List<FilterItem> sortFilter) {
        return BitChuteUtils.BASE_URL + "/channel/" + id;
    }

    @Override
    public boolean onAcceptUrl(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return false;
        }
        return URL_PATTERN.matcher(url.trim()).matches();
    }
}
