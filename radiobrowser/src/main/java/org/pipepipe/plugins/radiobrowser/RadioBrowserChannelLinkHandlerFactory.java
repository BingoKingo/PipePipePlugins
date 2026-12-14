package org.pipepipe.plugins.radiobrowser;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import javax.annotation.Nullable;

import java.util.List;

public class RadioBrowserChannelLinkHandlerFactory extends ListLinkHandlerFactory {
    @Override
    public String getId(final String url) throws ParsingException {
        final String countryCode = RadioBrowserChannelExtractor.extractCountryCode(url);
        if (countryCode == null || countryCode.isEmpty()) {
            throw new ParsingException("Invalid country URL format");
        }
        return countryCode;
    }

    @Override
    public String getUrl(final String id,
                         final List<FilterItem> contentFilter,
                         final List<FilterItem> sortFilter) {
        return RadioBrowserUtils.webChannelUrl(id == null ? "" : id);
    }

    @Override
    public boolean onAcceptUrl(@Nullable final String url) {
        return RadioBrowserChannelExtractor.extractCountryCode(url) != null;
    }
}
