package org.pipepipe.plugins.internetarchive;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import javax.annotation.Nullable;

import java.util.List;

public class InternetArchiveCommentsLinkHandlerFactory extends ListLinkHandlerFactory {
    @Override
    public String getId(final String url) throws ParsingException {
        final String identifier = InternetArchiveUtils.extractIdentifierFromUrl(url);
        if (identifier == null || identifier.isEmpty()) {
            throw new ParsingException("Invalid Internet Archive URL: " + url);
        }
        return identifier;
    }

    @Override
    public String getUrl(final String id,
                         final List<FilterItem> contentFilter,
                         final List<FilterItem> sortFilter) {
        return InternetArchiveUtils.DETAILS_URL + "/" + (id == null ? "" : id);
    }

    @Override
    public boolean onAcceptUrl(@Nullable final String url) {
        return url != null && InternetArchiveUtils.extractIdentifierFromUrl(url) != null;
    }
}
