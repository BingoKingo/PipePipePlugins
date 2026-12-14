package org.pipepipe.plugins.mixcloud;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.LinkHandlerFactory;

import javax.annotation.Nullable;

import java.util.regex.Pattern;

public class MixcloudStreamLinkHandlerFactory extends LinkHandlerFactory {
    private static final Pattern CONTENT_DETAILS_URL = Pattern.compile(
            "^https://www\\.mixcloud\\.com/([^/]+)/([^/?#]+)/?(\\?.*)?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern LIVE_STREAM_URL = Pattern.compile(
            "^https://www\\.mixcloud\\.com/live/([a-zA-Z0-9_-]+)/?$", Pattern.CASE_INSENSITIVE);

    @Override
    public String getId(final String url) throws ParsingException {
        if (url == null || url.isBlank() || !onAcceptUrl(url)) {
            throw new ParsingException("Invalid Mixcloud URL: " + url);
        }
        return url.trim();
    }

    @Override
    public String getUrl(final String id) {
        return id == null ? "" : id;
    }

    @Override
    public boolean onAcceptUrl(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return false;
        }
        final String trimmed = url.trim();
        if (LIVE_STREAM_URL.matcher(trimmed).matches()) {
            return true;
        }
        if (!CONTENT_DETAILS_URL.matcher(trimmed).matches()) {
            return false;
        }
        if (isReservedUrl(trimmed)) {
            return false;
        }
        if (trimmed.matches("^https://www\\.mixcloud\\.com/[^/]+/(playlists|favorites|listens|reposts|tracks)(/|$).*")) {
            return false;
        }
        return true;
    }

    private static boolean isReservedUrl(final String url) {

        final String[] reservedPrefixes = {
            "https://www.mixcloud.com/genres/",
            "https://www.mixcloud.com/pro/",
            "https://www.mixcloud.com/premium/",
            "https://www.mixcloud.com/login/",
            "https://www.mixcloud.com/brand/",
            "https://www.mixcloud.com/privacy/",
            "https://www.mixcloud.com/terms/",
            "https://www.mixcloud.com/dmca/",
            "https://www.mixcloud.com/developers/",
            "https://www.mixcloud.com/about/",
            "https://www.mixcloud.com/settings/",
            "https://www.mixcloud.com/notifications/",
            "https://www.mixcloud.com/upload/",
            "https://www.mixcloud.com/plans/",
            "https://www.mixcloud.com/dashboard/",
            "https://www.mixcloud.com/jobs/",
            "https://www.mixcloud.com/press/",
            "https://www.mixcloud.com/advertise/",
            "https://www.mixcloud.com/faq/",
            "https://www.mixcloud.com/categories/",
            "https://www.mixcloud.com/signup/",
            "https://www.mixcloud.com/contact/",
            "https://www.mixcloud.com/apps/",
            "https://www.mixcloud.com/featured/",
            "https://www.mixcloud.com/popular/",
            "https://www.mixcloud.com/new/",
            "https://www.mixcloud.com/search/",
            "https://www.mixcloud.com/discover/",
            "https://www.mixcloud.com/playlists/",
            "https://www.mixcloud.com/trending/",
            "https://www.mixcloud.com/favorites/",
            "https://www.mixcloud.com/history/",
            "https://www.mixcloud.com/listen-later/",
            "https://www.mixcloud.com/live/",
            "https://www.mixcloud.com/home/"
        };
        for (final String prefix : reservedPrefixes) {
            if (url.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }
}
