package org.pipepipe.plugins.nebula;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import javax.annotation.Nullable;

import java.util.List;
import java.util.regex.Pattern;

public class NebulaChannelLinkHandlerFactory extends ListLinkHandlerFactory {
    private static final Pattern CHANNEL_REGEX = Pattern.compile(
            "^https://nebula\\.tv/([a-zA-Z0-9-_]+)/?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern CONTENT_REGEX = Pattern.compile(
            "^https://nebula\\.tv/videos/", Pattern.CASE_INSENSITIVE);
    private static final Pattern EPISODE_REGEX = Pattern.compile(
            "^https://nebula\\.tv/[a-zA-Z0-9-_]+/[a-zA-Z0-9-_]+/?$", Pattern.CASE_INSENSITIVE);

    @Override
    public String getId(final String url) throws ParsingException {
        if (url == null || url.isBlank() || !onAcceptUrl(url)) {
            throw new ParsingException("Invalid Nebula channel URL: " + url);
        }
        return NebulaChannelExtractor.lastPathSegment(url);
    }

    @Override
    public String getUrl(final String id,
                         final List<FilterItem> contentFilter,
                         final List<FilterItem> sortFilter) {
        return NebulaUtils.channelUrl(id == null ? "" : id);
    }

    @Override
    public boolean onAcceptUrl(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return false;
        }
        final String trimmed = url.trim();
        if (CONTENT_REGEX.matcher(trimmed).find() || EPISODE_REGEX.matcher(trimmed).matches()) {
            return false;
        }
        return CHANNEL_REGEX.matcher(trimmed).matches();
    }
}
