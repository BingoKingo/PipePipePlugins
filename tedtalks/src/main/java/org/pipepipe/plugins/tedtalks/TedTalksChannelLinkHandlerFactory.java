package org.pipepipe.plugins.tedtalks;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import javax.annotation.Nullable;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TedTalksChannelLinkHandlerFactory extends ListLinkHandlerFactory {
    private static final Pattern SPEAKER_URL = Pattern.compile(
            "^https?://(www\\.)?ted\\.com/speakers/[^/\\s]+(\\?.*)?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern SPEAKER_SLUG = Pattern.compile(
            "ted\\.com/speakers/([a-zA-Z0-9_-]+)(?:\\?|$)", Pattern.CASE_INSENSITIVE);

    @Override
    public String getId(final String url) throws ParsingException {
        if (url == null || url.isBlank() || !onAcceptUrl(url)) {
            throw new ParsingException("Invalid TED speaker URL: " + url);
        }
        final Matcher matcher = SPEAKER_SLUG.matcher(url.trim());
        if (matcher.find()) {
            return matcher.group(1);
        }
        throw new ParsingException("Invalid TED speaker URL: " + url);
    }

    @Override
    public String getUrl(final String id,
                         final List<FilterItem> contentFilter,
                         final List<FilterItem> sortFilter) {
        return TedTalksUtils.SPEAKER_URL + "/" + (id == null ? "" : id);
    }

    @Override
    public boolean onAcceptUrl(@Nullable final String url) {
        return url != null && SPEAKER_URL.matcher(url.trim()).matches();
    }
}
