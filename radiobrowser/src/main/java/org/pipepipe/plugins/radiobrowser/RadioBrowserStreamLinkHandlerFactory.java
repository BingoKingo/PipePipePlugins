package org.pipepipe.plugins.radiobrowser;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.LinkHandlerFactory;

import javax.annotation.Nullable;

public class RadioBrowserStreamLinkHandlerFactory extends LinkHandlerFactory {
    @Override
    public String getId(final String url) throws ParsingException {
        final String id = RadioBrowserStreamExtractor.extractStationUuid(url);
        if (id == null || id.isEmpty()) {
            throw new ParsingException("Invalid station URL format");
        }
        return id;
    }

    @Override
    public String getUrl(final String id) {
        return RadioBrowserUtils.stationUrl(id == null ? "" : id);
    }

    @Override
    public boolean onAcceptUrl(@Nullable final String url) {
        return RadioBrowserStreamExtractor.extractStationUuid(url) != null;
    }
}
