package org.pipepipe.plugins.fosdem;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import javax.annotation.Nullable;

import java.util.List;
import java.util.regex.Pattern;

public class FosdemChannelLinkHandlerFactory extends ListLinkHandlerFactory {
    private static final Pattern CHANNEL_URL_REGEX = Pattern.compile(
            "^https?://video\\.fosdem\\.org/?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern SPEAKER_URL_REGEX = Pattern.compile(
            "^https?://(?:archive\\.)?fosdem\\.org/(?:\\d{4}/)?schedule/speaker/([^/?#]+)",
            Pattern.CASE_INSENSITIVE);

    @Override
    public String getId(final String url) throws ParsingException {
        if (url == null || url.isBlank() || !onAcceptUrl(url)) {
            throw new ParsingException("Invalid FOSDEM channel URL: " + url);
        }
        return url.trim();
    }

    @Override
    public String getUrl(final String id,
                         final List<FilterItem> contentFilter,
                         final List<FilterItem> sortFilter) {
        return id == null ? "" : id;
    }

    @Override
    public boolean onAcceptUrl(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return false;
        }
        final String trimmed = url.trim();
        return CHANNEL_URL_REGEX.matcher(trimmed).matches()
                || FosdemChannelExtractor.extractYearFromChannelUrl(trimmed) != null
                || FosdemChannelExtractor.extractSpeakerSlug(trimmed) != null;
    }
}
