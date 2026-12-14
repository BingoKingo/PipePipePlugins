package io.github.bingokingo.streetvoice;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.LinkHandler;
import org.schabi.newpipe.extractor.linkhandler.LinkHandlerFactory;
import org.schabi.newpipe.extractor.utils.Utils;

import javax.annotation.Nullable;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class StreetVoiceStreamLinkHandlerFactory extends LinkHandlerFactory {
    private static final Pattern SONG_URL_PATTERN = Pattern.compile(
            "^https?://(?:.+\\.)?streetvoice\\.com/[^/]+/songs/(\\d+)(?:[/?#].*)?$",
            Pattern.CASE_INSENSITIVE);

    @Override
    public String getId(final String url) throws ParsingException {
        final String songId = findSongId(url);
        if (songId == null) {
            throw new ParsingException("Invalid StreetVoice song URL: " + url);
        }
        return songId;
    }

    @Override
    public String getUrl(final String id) {
        return StreetVoiceUtils.BASE_URL + "/-/songs/" + id + "/";
    }

    @Override
    public boolean onAcceptUrl(final String url) {
        return findSongId(url) != null;
    }

    @Override
    public LinkHandler fromUrl(final String url, final String baseUrl) throws ParsingException {
        if (url == null) {
            throw new IllegalArgumentException("URL cannot be null");
        }
        final String polishedUrl = Utils.followGoogleRedirectIfNeeded(url.trim());
        if (!acceptUrl(polishedUrl)) {
            throw new ParsingException("URL not accepted: " + url);
        }
        final String id = getId(polishedUrl);
        return new LinkHandler(polishedUrl, polishedUrl, id);
    }

    @Nullable
    public static String findSongId(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        final Matcher matcher = SONG_URL_PATTERN.matcher(url.trim());
        if (!matcher.matches()) {
            return null;
        }
        return matcher.group(1);
    }
}
