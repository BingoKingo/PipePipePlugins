package io.github.bingokingo.streetvoice;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class StreetVoiceCommentsLinkHandlerFactory extends ListLinkHandlerFactory {
    private static final int PAGE_SIZE = 30;
    private static final Pattern COMMENTS_API_URL_PATTERN = Pattern.compile(
            "^https?://(?:.+\\.)?streetvoice\\.com/api/v4/song/(\\d+)/comments/(?:[/?#].*)?$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern NUMERIC_ID_PATTERN = Pattern.compile("\\d+");

    @Override
    public String getId(final String url) throws ParsingException {
        if (url == null || url.isBlank()) {
            throw new ParsingException("Invalid StreetVoice comments URL: " + url);
        }
        final String value = url.trim();
        if (NUMERIC_ID_PATTERN.matcher(value).matches()) {
            return value;
        }
        final String songId = StreetVoiceStreamLinkHandlerFactory.findSongId(value);
        if (songId != null) {
            return songId;
        }
        final Matcher matcher = COMMENTS_API_URL_PATTERN.matcher(value);
        if (matcher.matches()) {
            return matcher.group(1);
        }
        throw new ParsingException("Invalid StreetVoice comments URL: " + url);
    }

    @Override
    public String getUrl(final String id,
                         final List<FilterItem> contentFilter,
                         final List<FilterItem> sortFilter) {
        return StreetVoiceUtils.API_URL + "/song/" + id + "/comments/?limit=" + PAGE_SIZE;
    }

    @Override
    public boolean onAcceptUrl(final String url) {
        if (url == null || url.isBlank()) {
            return false;
        }
        final String value = url.trim();
        return NUMERIC_ID_PATTERN.matcher(value).matches()
                || StreetVoiceStreamLinkHandlerFactory.findSongId(value) != null
                || COMMENTS_API_URL_PATTERN.matcher(value).matches();
    }
}
