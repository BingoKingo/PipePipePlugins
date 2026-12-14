package org.pipepipe.plugins.patreon;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import javax.annotation.Nullable;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PatreonPlaylistLinkHandlerFactory extends ListLinkHandlerFactory {
    private static final Pattern COLLECTION_URL = Pattern.compile(
            "https://(?:www\\.)?patreon\\.com/cw/([^/?#]+)/collections\\?(?:[^#]*&)?collection_id=(\\d+)",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    @Override
    public String getId(final String url) throws ParsingException {
        if (url == null || url.isBlank()) {
            throw new ParsingException("Invalid collection url");
        }
        final Matcher matcher = COLLECTION_URL.matcher(url.trim());
        if (!matcher.find()) {
            throw new ParsingException("Invalid collection url");
        }
        return matcher.group(1) + ":" + matcher.group(2);
    }

    @Override
    public String getUrl(final String id,
                         final List<FilterItem> contentFilter,
                         final List<FilterItem> sortFilter) {
        if (id == null || id.isEmpty()) {
            return "";
        }
        final int colon = id.lastIndexOf(':');
        if (colon < 0) {
            return id;
        }
        final String vanity = id.substring(0, colon);
        final String collectionId = id.substring(colon + 1);
        return PatreonUtils.BASE_URL + "/cw/" + vanity + "/collections?collection_id="
                + collectionId;
    }

    @Override
    public boolean onAcceptUrl(@Nullable final String url) {
        return url != null && COLLECTION_URL.matcher(url.trim()).find();
    }
}
