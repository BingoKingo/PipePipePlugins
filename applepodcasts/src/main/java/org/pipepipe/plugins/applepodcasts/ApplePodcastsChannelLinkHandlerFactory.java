package org.pipepipe.plugins.applepodcasts;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import javax.annotation.Nullable;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ApplePodcastsChannelLinkHandlerFactory extends ListLinkHandlerFactory {
    private static final Pattern URL_PATTERN = Pattern.compile(
            "^https?://(?:podcasts|embed\\.podcasts)\\.apple\\.com/(?:[a-zA-Z]{2}/)?podcast"
                    + "(?:/[^/?#]+)?/(?:id)?([0-9]+)(?:[/?#].*)?$",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    @Override
    public String getId(final String url) throws ParsingException {
        if (url == null || url.isBlank()) {
            throw new ParsingException("Invalid Apple Podcasts channel URL: " + url);
        }
        final Matcher matcher = URL_PATTERN.matcher(url.trim());
        if (!matcher.matches()) {
            throw new ParsingException("Invalid Apple Podcasts channel URL: " + url);
        }
        return matcher.group(1);
    }

    @Override
    public String getUrl(final String id,
                         final List<FilterItem> contentFilter,
                         final List<FilterItem> sortFilter) {
        return ApplePodcastsUtils.channelUrl(id);
    }

    @Override
    public boolean onAcceptUrl(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return false;
        }
        return URL_PATTERN.matcher(url.trim()).matches();
    }
}
