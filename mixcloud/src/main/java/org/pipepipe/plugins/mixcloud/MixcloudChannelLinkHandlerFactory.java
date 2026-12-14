package org.pipepipe.plugins.mixcloud;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import javax.annotation.Nullable;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MixcloudChannelLinkHandlerFactory extends ListLinkHandlerFactory {
    private static final Pattern CHANNEL_URL = Pattern.compile(
            "^https://www\\.mixcloud\\.com/([a-zA-Z0-9_-]+)/?$", Pattern.CASE_INSENSITIVE);

    @Override
    public String getId(final String url) throws ParsingException {
        if (url == null || url.isBlank() || !onAcceptUrl(url)) {
            throw new ParsingException("Invalid Mixcloud channel URL: " + url);
        }
        final String trimmed = url.trim();
        final Matcher matcher = CHANNEL_URL.matcher(trimmed);
        if (matcher.matches()) {
            return matcher.group(1);
        }
        final Matcher matcher2 = CHANNEL_URL.matcher(trimmed + "/");
        if (matcher2.matches()) {
            return matcher2.group(1);
        }
        throw new ParsingException("Invalid Mixcloud channel URL: " + url);
    }

    @Override
    public String getUrl(final String id,
                         final List<FilterItem> contentFilter,
                         final List<FilterItem> sortFilter) {
        return MixcloudUtils.createMixcloudUrl(id == null ? "" : id);
    }

    @Override
    public boolean onAcceptUrl(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return false;
        }
        final String trimmed = url.trim();
        return CHANNEL_URL.matcher(trimmed).matches()
                || CHANNEL_URL.matcher(trimmed + "/").matches();
    }
}
