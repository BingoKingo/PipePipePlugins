package io.github.bingokingo.streetvoice;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandler;
import org.schabi.newpipe.extractor.search.SearchExtractor;
import org.schabi.newpipe.extractor.utils.JsonUtils;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class StreetVoiceSearchExtractor extends SearchExtractor {
    public StreetVoiceSearchExtractor(final StreamingService service,
                                      final SearchQueryHandler queryHandler) {
        super(service, queryHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
    }

    @Nonnull
    @Override
    protected InfoItemsPage<InfoItem> getInitialPageInternal()
            throws IOException, ExtractionException {
        return getPageInternal(new Page(getUrl()));
    }

    @Nonnull
    @Override
    protected InfoItemsPage<InfoItem> getPageInternal(@Nonnull final Page page)
            throws IOException, ExtractionException {
        final String pageUrl = page.getUrl();
        if (pageUrl == null || pageUrl.isBlank()) {
            throw new ParsingException("Search page does not contain a URL");
        }
        final Response response = getDownloader().get(pageUrl, Map.of(), getExtractorLocalization());
        if (response == null || response.responseCode() < 200 || response.responseCode() >= 300) {
            final int responseCode = response == null ? -1 : response.responseCode();
            final String body = response == null ? "" : response.responseBody();
            throw new ContentNotAvailableException("StreetVoice search failed: HTTP "
                    + responseCode + responseErrorSuffix(body));
        }

        final JsonObject body = JsonUtils.toJsonObject(response.responseBody());
        final String bodyError = StreetVoiceUtils.bodyErrorMessage(body);
        if (bodyError != null) {
            throw new ContentNotAvailableException("StreetVoice search failed: " + bodyError);
        }

        final List<InfoItem> items = new ArrayList<>();
        final JsonArray results = body.getArray("results");
        if (results != null) {
            for (final Object result : results) {
                if (result instanceof JsonObject) {
                    final JsonObject song = (JsonObject) result;
                    if ("song".equals(StreetVoiceUtils.stringOrEmpty(song, "type"))
                            || !song.has("type")) {
                        items.add(StreetVoiceSongInfoItems.fromJson(song, getServiceId()));
                    }
                }
            }
        }

        final String nextPage = safeNextPageUrl(body.getString("next", ""));
        return new InfoItemsPage<>(items, nextPage == null ? null : new Page(nextPage), List.of());
    }

    private static String responseErrorSuffix(@Nullable final String body) {
        if (body == null || body.isBlank()) {
            return "";
        }
        try {
            final String message = StreetVoiceUtils.bodyErrorMessage(JsonUtils.toJsonObject(body));
            return message == null ? "" : ": " + message;
        } catch (final ParsingException e) {
            return "";
        }
    }

    @Nullable
    private static String safeNextPageUrl(@Nullable final String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            final URI uri = URI.create(value.trim());
            final String scheme = uri.getScheme();
            final String host = uri.getHost();
            final String path = uri.getPath();
            if (scheme == null || host == null || path == null
                    || !"https".equals(scheme.toLowerCase(Locale.ROOT))) {
                return null;
            }
            final String lowerHost = host.toLowerCase(Locale.ROOT);
            if (!"streetvoice.com".equals(lowerHost)
                    && !lowerHost.endsWith(".streetvoice.com")) {
                return null;
            }
            if (!path.startsWith("/api/v4/search/")) {
                return null;
            }
            return value.trim();
        } catch (final IllegalArgumentException e) {
            return null;
        }
    }
}
