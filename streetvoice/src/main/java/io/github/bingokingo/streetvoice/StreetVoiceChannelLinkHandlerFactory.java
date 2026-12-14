package io.github.bingokingo.streetvoice;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class StreetVoiceChannelLinkHandlerFactory extends ListLinkHandlerFactory {
    private static final Pattern CHANNEL_URL_PATTERN = Pattern.compile(
            "^https?://(?:.+\\.)?streetvoice\\.com/([^/]+)/?(?:[?#].*)?$",
            Pattern.CASE_INSENSITIVE);
    private static final Set<String> RESERVED_FIRST_SEGMENTS = Set.of(
            "about", "accounts", "api", "comments", "djangojs", "feed", "gigs", "jsi18n",
            "legal", "merchandise", "music", "opportunities", "pages", "partnership",
            "search", "songs", "static", "streetvoice", "svapp", "user", "users");

    @Override
    public String getId(final String url) throws ParsingException {
        final String username = findUsername(url);
        if (username == null) {
            throw new ParsingException("Invalid StreetVoice channel URL: " + url);
        }
        return username;
    }

    @Override
    public String getUrl(final String id,
                         final List<FilterItem> contentFilter,
                         final List<FilterItem> sortFilter) {
        return StreetVoiceUtils.BASE_URL + "/" + StreetVoiceUtils.encodePathSegment(id) + "/";
    }

    @Override
    public boolean onAcceptUrl(final String url) {
        return findUsername(url) != null;
    }

    private static String findUsername(final String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        final Matcher matcher = CHANNEL_URL_PATTERN.matcher(url.trim());
        if (!matcher.matches()) {
            return null;
        }
        final String username = matcher.group(1).trim();
        if (username.isEmpty()
                || RESERVED_FIRST_SEGMENTS.contains(username.toLowerCase(Locale.ROOT))) {
            return null;
        }
        return username;
    }
}
