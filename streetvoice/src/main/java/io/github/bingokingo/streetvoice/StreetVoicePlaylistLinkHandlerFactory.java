package io.github.bingokingo.streetvoice;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.LinkHandler;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;
import org.schabi.newpipe.extractor.utils.Utils;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class StreetVoicePlaylistLinkHandlerFactory extends ListLinkHandlerFactory {
    private static final Pattern PLAYLIST_URL_PATTERN = Pattern.compile(
            "^https?://(?:.+\\.)?streetvoice\\.com/[^/]+/playlists/(\\d+)(?:[/?#].*)?$",
            Pattern.CASE_INSENSITIVE);

    @Override
    public String getId(final String url) throws ParsingException {
        if (url == null || url.isBlank()) {
            throw new ParsingException("Invalid StreetVoice playlist URL: " + url);
        }
        final Matcher matcher = PLAYLIST_URL_PATTERN.matcher(url.trim());
        if (!matcher.matches()) {
            throw new ParsingException("Invalid StreetVoice playlist URL: " + url);
        }
        return matcher.group(1);
    }

    @Override
    public String getUrl(final String id,
                         final List<FilterItem> contentFilter,
                         final List<FilterItem> sortFilter) {
        return StreetVoiceUtils.BASE_URL + "/-/playlists/" + id + "/";
    }

    @Override
    public boolean onAcceptUrl(final String url) {
        if (url == null || url.isBlank()) {
            return false;
        }
        return PLAYLIST_URL_PATTERN.matcher(url.trim()).matches();
    }

    @Override
    public ListLinkHandler fromUrl(final String url, final String baseUrl) throws ParsingException {
        if (url == null) {
            throw new IllegalArgumentException("URL cannot be null");
        }
        final String polishedUrl = Utils.followGoogleRedirectIfNeeded(url.trim());
        if (!acceptUrl(polishedUrl)) {
            throw new ParsingException("URL not accepted: " + url);
        }
        return new ListLinkHandler(new LinkHandler(polishedUrl, polishedUrl, getId(polishedUrl)));
    }
}
