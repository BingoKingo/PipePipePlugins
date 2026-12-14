package org.pipepipe.plugins.fosdem;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler;
import org.schabi.newpipe.extractor.playlist.PlaylistExtractor;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class FosdemPlaylistExtractor extends PlaylistExtractor {
    private static final Pattern PLAYLIST_URL_REGEX = Pattern.compile(
            "^https?://video\\.fosdem\\.org/(\\d{4})/?(\\?[^#]*)?$", Pattern.CASE_INSENSITIVE);
    private static final List<String> CATEGORY_FILTERS = List.of("track", "room", "type");

    @Nonnull
    private final List<StreamInfoItem> items = new ArrayList<>();
    @Nonnull
    private String name = "";
    private long streamCount = -1;
    @Nullable
    private Integer nextPageNumber;

    public FosdemPlaylistExtractor(final StreamingService service, final ListLinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String url = getLinkHandler().getOriginalUrl() == null ? ""
                : getLinkHandler().getOriginalUrl();
        final ParsedPlaylist playlist = parsePlaylistUrl(url);
        if (playlist == null) {
            throw new ExtractionException("Invalid playlist URL: " + url);
        }
        name = describeName(playlist);
        nextPageNumber = fetchPage(downloader, playlist, 1, items, true);
    }

    @Nullable
    static ParsedPlaylist parsePlaylistUrl(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        final Matcher matcher = PLAYLIST_URL_REGEX.matcher(url.trim());
        if (!matcher.matches()) {
            return null;
        }
        final int year;
        try {
            year = Integer.parseInt(matcher.group(1));
        } catch (final NumberFormatException e) {
            return null;
        }
        final ParsedPlaylist result = new ParsedPlaylist(year);
        final String query = matcher.group(2);
        if (query != null && query.startsWith("?")) {
            final String queryString = query.substring(1);
            for (final String pair : queryString.split("&")) {
                if (pair.isEmpty()) {
                    continue;
                }
                final int equals = pair.indexOf('=');
                final String key = FosdemUtils.urlDecode(equals < 0 ? pair
                        : pair.substring(0, equals));
                final String value = FosdemUtils.urlDecode(equals < 0 ? "" : pair.substring(equals + 1));
                if (key.isEmpty()) {
                    continue;
                }
                if (CATEGORY_FILTERS.contains(key) || "speaker".equals(key)) {
                    result.filters.put(key, value);
                }
            }
        }
        return result;
    }

    private static String describeName(final ParsedPlaylist playlist) {
        final StringBuilder name = new StringBuilder("FOSDEM " + playlist.year);
        for (final String filter : CATEGORY_FILTERS) {
            final String value = playlist.filters.get(filter);
            if (value != null && !value.isEmpty()) {
                name.append(" - ").append(capitalize(filter)).append(' ').append(value);
            }
        }
        return name.toString();
    }

    private static String capitalize(final String text) {
        return text.isEmpty() ? text : text.substring(0, 1).toUpperCase() + text.substring(1);
    }

    @Nullable
    private Integer fetchPage(final Downloader downloader, final ParsedPlaylist playlist,
                              final int page, final List<StreamInfoItem> out,
                              final boolean first) throws IOException, ExtractionException {
        final Map<String, String> params = new HashMap<>();
        params.put("page", String.valueOf(page));
        params.put("pageSize", String.valueOf(FosdemUtils.ITEMS_PER_PAGE));
        params.put("sort", "asc");
        params.put("year", String.valueOf(playlist.year));
        params.putAll(playlist.filters);
        final JsonObject data = FosdemUtils.getJson(downloader, FosdemUtils.apiUrl("/events",
                params));
        for (final Object value : FosdemUtils.arrayOrEmpty(data, "items")) {
            if (value instanceof JsonObject) {
                final StreamInfoItem stream = FosdemInfoItems.eventToStreamInfoItem((JsonObject) value,
                        getServiceId());
                if (stream != null) {
                    out.add(stream);
                }
            }
        }
        if (first) {
            streamCount = FosdemUtils.longOrDefault(data, "totalResults", -1);
        }
        final long totalPages = FosdemUtils.longOrDefault(data, "totalPages", -1);
        if (totalPages < 0 ? !out.isEmpty() && FosdemUtils.arrayOrEmpty(data, "items").size()
                >= FosdemUtils.ITEMS_PER_PAGE : page < totalPages) {
            return page + 1;
        }
        return null;
    }

    @Nonnull
    @Override
    public String getName() throws ParsingException {
        return name.isEmpty() ? getId() : name;
    }

    @Nonnull
    @Override
    public String getUploaderUrl() {
        return FosdemUtils.BASE_URL;
    }

    @Nonnull
    @Override
    public String getUploaderName() {
        return "FOSDEM";
    }

    @Nonnull
    @Override
    public String getUploaderAvatarUrl() {
        return "";
    }

    @Override
    public boolean isUploaderVerified() {
        return false;
    }

    @Override
    public long getStreamCount() {
        return streamCount;
    }

    @Nonnull
    @Override
    public String getThumbnailUrl() {
        return "";
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getInitialPage() {
        final Page nextPage = nextPageNumber == null ? null : new Page("fosdem",
                String.valueOf(nextPageNumber));
        return new InfoItemsPage<>(items, nextPage, List.of());
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getPage(@Nonnull final Page page)
            throws IOException, ExtractionException {
        if (page.getId() == null || page.getId().isEmpty()) {
            return InfoItemsPage.emptyPage();
        }
        final String url = getLinkHandler().getOriginalUrl() == null ? ""
                : getLinkHandler().getOriginalUrl();
        final ParsedPlaylist playlist = parsePlaylistUrl(url);
        if (playlist == null) {
            return InfoItemsPage.emptyPage();
        }
        int pageNumber;
        try {
            pageNumber = Integer.parseInt(page.getId());
        } catch (final NumberFormatException e) {
            return InfoItemsPage.emptyPage();
        }
        final List<StreamInfoItem> pageItems = new ArrayList<>();
        final Integer next = fetchPage(getDownloader(), playlist, pageNumber, pageItems, false);
        return new InfoItemsPage<>(pageItems, next == null ? null : new Page("fosdem",
                String.valueOf(next)), List.of());
    }

    private static final class ParsedPlaylist {
        final int year;
        final Map<String, String> filters = new HashMap<>();

        ParsedPlaylist(final int year) {
            this.year = year;
        }
    }
}
