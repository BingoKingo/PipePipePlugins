package org.pipepipe.plugins.odysee;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;
import com.grack.nanojson.JsonParser;
import com.grack.nanojson.JsonParserException;

import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.channel.ChannelInfoItem;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandler;
import org.schabi.newpipe.extractor.search.SearchExtractor;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class OdyseeSearchExtractor extends SearchExtractor {
    private static final int PAGE_SIZE = 10;

    public OdyseeSearchExtractor(final StreamingService service, final SearchQueryHandler queryHandler) {
        super(service, queryHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader) {
    }

    @Nonnull
    @Override
    protected InfoItemsPage<InfoItem> getInitialPageInternal()
            throws IOException, ExtractionException {
        return searchStreams(getSearchString(), 0);
    }

    @Nonnull
    @Override
    protected InfoItemsPage<InfoItem> getPageInternal(@Nonnull final Page page)
            throws IOException, ExtractionException {
        return searchStreams(getSearchString(), parseOffset(page.getId()));
    }

    private InfoItemsPage<InfoItem> searchStreams(final String query, final int from)
            throws IOException, ExtractionException {
        return searchStreams(query, from, PAGE_SIZE, null);
    }

    private InfoItemsPage<InfoItem> searchStreams(final String query, final int from,
                                                  final int size, @Nullable final String channelId)
            throws IOException, ExtractionException {
        final List<InfoItem> items = new ArrayList<>();
        if (query == null || query.isBlank()) {
            return new InfoItemsPage<>(items, null, List.of());
        }
        final List<JsonObject> claims = searchClaims(query.trim(), from, size, "file",
                    ((OdyseeService) getService()).prefBoolean("allow_mature_content", false),
                channelId, null);
        for (final JsonObject claim : claims) {
            final StreamInfoItem stream = OdyseeInfoItems.claimToStreamInfoItem(claim, getServiceId());
            if (stream != null) {
                items.add(stream);
            }
        }
        if (from == 0) {

            try {
                final List<JsonObject> channels = searchClaims(query.trim(), 0, size, "channel",
                        ((OdyseeService) getService()).prefBoolean("allow_mature_content", false), null, null);
                for (final JsonObject claim : channels) {
                    final ChannelInfoItem channel = OdyseeInfoItems.claimToChannelInfoItem(claim,
                            getServiceId());
                    if (channel != null) {
                        items.add(channel);
                    }
                }
            } catch (final IOException | ExtractionException e) {

            }
        }
        Page nextPage = null;
        if (claims.size() >= size) {
            nextPage = new Page("odysee-search", String.valueOf(from + size));
        }
        return new InfoItemsPage<>(items, nextPage, List.of());
    }


    static InfoItemsPage<InfoItem> searchChannels(final Downloader downloader,
                                                  final String query, final int from, final int size,
                                                  final int serviceId)
            throws IOException, ExtractionException {
        final List<InfoItem> items = new ArrayList<>();
        if (query == null || query.isBlank()) {
            return new InfoItemsPage<>(items, null, List.of());
        }

        final List<JsonObject> claims = searchClaimsStatic(downloader, query.trim(), from, size,
                "channel", false, null, null, serviceId);
        for (final JsonObject claim : claims) {
            final ChannelInfoItem channel = OdyseeInfoItems.claimToChannelInfoItem(claim, serviceId);
            if (channel != null) {
                items.add(channel);
            }
        }
        Page nextPage = null;
        if (items.size() >= size) {
            nextPage = new Page("odysee-channels", String.valueOf(from + size));
        }
        return new InfoItemsPage<>(items, nextPage, List.of());
    }

    private List<JsonObject> searchClaims(final String search, final int from, final int size,
                                          final String type, final boolean nsfw,
                                          @Nullable final String channelId,
                                          @Nullable final String sortBy)
            throws IOException, ExtractionException {
        return searchClaimsStatic(getDownloader(), search, from, size, type, nsfw, channelId,
                sortBy, getServiceId());
    }

    private static List<JsonObject> searchClaimsStatic(final Downloader downloader,
                                                       final String search, final int from,
                                                       final int size, final String type,
                                                       final boolean nsfw,
                                                       @Nullable final String channelId,
                                                       @Nullable final String sortBy,
                                                       final int serviceId)
            throws IOException, ExtractionException {
        final StringBuilder url = new StringBuilder("https://lighthouse.odysee.tv/search?s="
                + OdyseeUtils.urlEncode(search) + "&from=" + from + "&size=" + size + "&nsfw="
                + nsfw);
        if ("file".equals(type)) {
            url.append("&claimType=file&mediaType=video");
        } else {
            url.append("&claimType=").append(OdyseeUtils.urlEncode(type));
        }
        if (channelId != null && !channelId.isEmpty()) {
            url.append("&channel_id=").append(OdyseeUtils.urlEncode(channelId));
        }
        if (sortBy != null && !sortBy.isEmpty()) {
            url.append("&sort_by=").append(OdyseeUtils.urlEncode(sortBy));
        }

        final Response response = downloader.get(url.toString(), java.util.Map.of(
                "User-Agent", List.of(OdyseeUtils.REQUEST_HEADERS.get("user-agent"))));
        if (response == null) {
            throw new ExtractionException("Empty HTTP response for Odysee search");
        }
        if (response.responseCode() == 408) {
            return List.of();
        }
        if (response.responseCode() >= 300) {
            throw new ExtractionException("Failed to search with code " + response.responseCode()
                    + "\n" + response.responseBody());
        }
        if (response.responseBody() == null || response.responseBody().isEmpty()) {
            throw new ExtractionException("Failed to search due to empty body");
        }

        final JsonArray hits;
        try {
            hits = JsonParser.array().from(response.responseBody());
        } catch (final JsonParserException e) {
            throw new ExtractionException("Invalid JSON from Odysee search", e);
        }

        final List<JsonObject> claims = new ArrayList<>();
        for (final Object value : hits) {
            if (!(value instanceof JsonObject)) {
                continue;
            }
            final JsonObject hit = (JsonObject) value;
            final String name = OdyseeUtils.stringOrEmpty(hit, "name");
            final String claimId = OdyseeUtils.stringOrEmpty(hit, "claimId");
            if (name.isEmpty() || claimId.isEmpty()) {
                continue;
            }
            final JsonObject claim = OdyseeUtils.resolveClaim(downloader,
                    "lbry://" + name + "#" + claimId);
            if (claim != null) {
                claims.add(claim);
            }
        }
        return claims;
    }

    private static int parseOffset(@Nullable final String value) {
        if (value == null || value.isBlank()) {
            return 0;
        }
        try {
            return Math.max(0, Integer.parseInt(value));
        } catch (final NumberFormatException e) {
            return 0;
        }
    }
}
