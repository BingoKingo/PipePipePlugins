package org.pipepipe.plugins.crunchyroll;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import javax.annotation.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CrunchyrollChannelLinkHandlerFactory extends ListLinkHandlerFactory {
    private static final Pattern URL_PATTERN = Pattern.compile(
            "^https?://(?:www\\.)?crunchyroll\\.com/(?:[a-z]{2}(?:-[a-z]{2})?/)?series/"
                    + "([A-Za-z0-9]+)(?:/[^?#]*)?(?:[?#].*)?$",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    @Override
    public String getId(final String url) throws ParsingException {
        if (url == null || url.isBlank()) {
            throw new ParsingException("Invalid Crunchyroll series URL: " + url);
        }
        final Matcher matcher = URL_PATTERN.matcher(url.trim());
        if (!matcher.matches()) {
            throw new ParsingException("Invalid Crunchyroll series URL: " + url);
        }
        return matcher.group(1).toUpperCase(Locale.ROOT);
    }

    @Override
    public String getUrl(final String id,
                         final List<FilterItem> contentFilter,
                         final List<FilterItem> sortFilter) {
        return CrunchyrollUtils.seriesUrl(id, null);
    }

    @Override
    public boolean onAcceptUrl(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return false;
        }
        return URL_PATTERN.matcher(url.trim()).matches();
    }
}
