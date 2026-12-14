package org.pipepipe.plugins.patreon;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import javax.annotation.Nullable;

import java.util.List;
import java.util.regex.Pattern;

public class PatreonChannelLinkHandlerFactory extends ListLinkHandlerFactory {
    private static final Pattern COLLECTIONS_PATH = Pattern.compile(
            "https://(?:www\\.)?patreon\\.com/cw/[^/?#]+/collections(?:[/?#]|$)",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern PROFILE_URL = Pattern.compile(
            "https://(?:www\\.)?patreon\\.com/profile(?:/creators)?\\?u=(\\d+)",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    @Override
    public String getId(final String url) throws ParsingException {
        if (url == null || url.isBlank() || !onAcceptUrl(url)) {
            throw new ParsingException("Invalid Patreon channel URL: " + url);
        }
        final java.util.regex.Matcher profileMatch = PROFILE_URL.matcher(url.trim());
        if (profileMatch.find()) {
            return profileMatch.group(1);
        }
        final String vanity = PatreonUtils.vanityFromUrl(url);
        if (vanity == null || vanity.isEmpty()) {
            throw new ParsingException("Invalid Patreon channel URL: " + url);
        }
        return vanity;
    }

    @Override
    public String getUrl(final String id,
                         final List<FilterItem> contentFilter,
                         final List<FilterItem> sortFilter) {
        return PatreonUtils.channelUrl(id == null ? "" : id);
    }

    @Override
    public boolean onAcceptUrl(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return false;
        }
        final String trimmed = url.trim();
        if (COLLECTIONS_PATH.matcher(trimmed).find()) {
            return false;
        }
        if (PROFILE_URL.matcher(trimmed).matches()) {
            return true;
        }

        if (trimmed.matches("https://(?:www\\.)?patreon\\.com/.+")) {
            if (PatreonUtils.postIdFromUrl(trimmed) != null) {
                return false;
            }
            return PatreonUtils.vanityFromUrl(trimmed) != null;
        }
        return false;
    }
}
