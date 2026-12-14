package org.pipepipe.plugins.kick;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import javax.annotation.Nullable;

import java.util.List;

public class KickChannelLinkHandlerFactory extends ListLinkHandlerFactory {
    @Override
    public String getId(final String url) throws ParsingException {
        return KickUtils.extractUsername(url);
    }

    @Override
    public String getUrl(final String id,
                         final List<FilterItem> contentFilter,
                         final List<FilterItem> sortFilter) {
        return KickUtils.channelUrl(id == null ? "" : id);
    }

    @Override
    public boolean onAcceptUrl(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return false;
        }

        try {
            KickUtils.extractUsername(url);
        } catch (final ParsingException e) {
            return false;
        }
        final String trimmed = url.trim();
        return trimmed.matches(
                "(?:https?://)?(?:www\\.)?kick\\.com/[a-zA-Z0-9-_]+(?:/[a-zA-Z0-9-_]+)?/?(?:[?#].*)?")
                || trimmed.matches(
                "(?:https?://)?(?:www\\.)?kick\\.com/[a-zA-Z0-9-_]+/?(?:[?#].*)?");
    }
}
