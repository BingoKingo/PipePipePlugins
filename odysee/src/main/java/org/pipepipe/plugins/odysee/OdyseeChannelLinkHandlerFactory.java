package org.pipepipe.plugins.odysee;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import javax.annotation.Nullable;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class OdyseeChannelLinkHandlerFactory extends ListLinkHandlerFactory {
    private static final Pattern CHANNEL_URL = Pattern.compile(
            "^(https://(?:odysee\\.com|open\\.lbry\\.com)/|lbry://)"
                    + "(@[^/@]+)(:|#)([a-fA-F0-9]+)(\\?|$)", Pattern.CASE_INSENSITIVE);

    @Override
    public String getId(final String url) throws ParsingException {
        final ChannelRef ref = parseChannelUrl(url);
        if (ref == null) {
            throw new ParsingException("Invalid Odysee channel URL: " + url);
        }
        return ref.slug + ":" + ref.id;
    }

    @Override
    public String getUrl(final String id,
                         final List<FilterItem> contentFilter,
                         final List<FilterItem> sortFilter) {
        if (id == null || id.isEmpty()) {
            return "";
        }

        if (id.startsWith("http") || id.startsWith("lbry://")) {
            return id;
        }
        final int colon = id.lastIndexOf(':');
        if (colon < 0) {
            return OdyseeUtils.BASE_URL + "/" + id;
        }
        return OdyseeUtils.BASE_URL + "/" + id.substring(0, colon) + ":"
                + id.substring(colon + 1);
    }

    @Override
    public boolean onAcceptUrl(@Nullable final String url) {
        return parseChannelUrl(url) != null;
    }

    @Nullable
    static ChannelRef parseChannelUrl(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        final Matcher matcher = CHANNEL_URL.matcher(url.trim());
        if (!matcher.matches()) {
            return null;
        }
        return new ChannelRef(matcher.group(2), matcher.group(4));
    }

    static final class ChannelRef {
        final String slug;
        final String id;

        ChannelRef(final String slug, final String id) {
            this.slug = slug;
            this.id = id;
        }
    }
}
