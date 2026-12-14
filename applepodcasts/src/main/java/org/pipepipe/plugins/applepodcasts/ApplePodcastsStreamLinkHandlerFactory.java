package org.pipepipe.plugins.applepodcasts;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.LinkHandlerFactory;

import javax.annotation.Nullable;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ApplePodcastsStreamLinkHandlerFactory extends LinkHandlerFactory {
    private static final Pattern HOST_PATTERN = Pattern.compile(
            "^https?://(?:podcasts|embed\\.podcasts)\\.apple\\.com/.*$",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern EPISODE_ID_PATTERN = Pattern.compile("[?&]i=([0-9]+)");

    @Override
    public String getId(final String url) throws ParsingException {
        final String id = findId(url);
        if (id == null) {
            throw new ParsingException("Invalid Apple Podcasts episode URL: " + url);
        }
        return id;
    }

    @Override
    public String getUrl(final String id) {
        return ApplePodcastsUtils.canonicalStreamUrl(id);
    }

    @Override
    public boolean onAcceptUrl(final String url) {
        return findId(url) != null;
    }

    @Nullable
    private static String findId(@Nullable final String url) {
        if (url == null || url.isBlank() || !HOST_PATTERN.matcher(url.trim()).matches()) {
            return null;
        }
        final Matcher matcher = EPISODE_ID_PATTERN.matcher(url);
        return matcher.find() ? matcher.group(1) : null;
    }
}
