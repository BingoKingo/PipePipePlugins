package org.pipepipe.plugins.radiobrowser;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.channel.ChannelExtractor;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class RadioBrowserChannelExtractor extends ChannelExtractor {
    @Nonnull
    private final List<StreamInfoItem> items = new ArrayList<>();
    @Nullable
    private String name;
    @Nullable
    private String avatarUrl;
    @Nullable
    private String bannerUrl;
    @Nonnull
    private String description = "";
    @Nullable
    private String countryCode;

    public RadioBrowserChannelExtractor(final StreamingService service,
                                        final ListLinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        countryCode = extractCountryCode(getLinkHandler().getOriginalUrl());
        if (countryCode == null || countryCode.isEmpty()) {
            throw new ExtractionException("Invalid country URL format");
        }


        fetchStations(downloader, null, countryCode);


        try {
            for (final JsonObject country : RadioBrowserUtils.getJsonArray(downloader,
                    RadioBrowserUtils.apiBaseUrl(downloader) + "/countries")) {
                if (countryCode.equalsIgnoreCase(
                        RadioBrowserUtils.stringOrEmpty(country, "iso_3166_1"))) {
                    final String countryName = RadioBrowserUtils.stringOrEmpty(country, "name");
                    name = "Radios from " + (countryName.isEmpty() ? countryCode : countryName);
                    description = "Radio stations from "
                            + (countryName.isEmpty() ? countryCode : countryName);
                    break;
                }
            }
        } catch (final IOException | ExtractionException e) {

        }
        if (name == null || name.isEmpty()) {
            name = "Radios from " + countryCode;
        }
        avatarUrl = RadioBrowserUtils.countryFlagUrl(countryCode, "w320");
        bannerUrl = RadioBrowserUtils.countryFlagUrl(countryCode, "w1280");
    }

    private void fetchStations(final Downloader downloader, @Nullable final String query,
                               @Nullable final String countryFilter) throws IOException, ExtractionException {
        final JsonObject params = new JsonObject();
        params.put("limit", 20);
        params.put("hidebroken", "true");
        params.put("order", "clickcount");
        params.put("reverse", "true");
        params.put("offset", 0);
        if (query != null && !query.isEmpty()) {
            params.put("name", query);
        }
        if (countryFilter != null && !countryFilter.isEmpty()) {
            params.put("countrycode", countryFilter);
        }
        final List<JsonObject> stations = RadioBrowserUtils.postJsonArray(downloader,
                RadioBrowserUtils.apiBaseUrl(downloader) + "/stations/search", params);
        for (final JsonObject station : stations) {
            final StreamInfoItem stream = RadioBrowserInfoItems.stationToStreamInfoItem(station,
                    getServiceId());
            if (stream != null) {
                items.add(stream);
            }
        }
    }

    @Nullable
    static String extractCountryCode(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        final String trimmed = url.trim();
        final String internalPrefix = "radiobrowser://country/";
        if (trimmed.startsWith(internalPrefix)) {
            final String code = trimmed.substring(internalPrefix.length());
            return code.isEmpty() ? null : code;
        }

        final java.util.regex.Matcher webMatcher = java.util.regex.Pattern.compile(
                "(?:https?://)?(?:www\\.)?radio-browser\\.info/search\\?.*countrycode=([a-zA-Z0-9]+)")
                .matcher(trimmed);
        if (webMatcher.find()) {
            return webMatcher.group(1);
        }
        return null;
    }

    @Nonnull
    @Override
    public String getName() throws ParsingException {
        return name == null || name.isEmpty() ? (countryCode == null ? getId() : countryCode)
                : name;
    }

    @Nonnull
    @Override
    public String getAvatarUrl() {
        return avatarUrl == null ? "" : avatarUrl;
    }

    @Nonnull
    @Override
    public String getBannerUrl() {
        return bannerUrl == null ? "" : bannerUrl;
    }

    @Override
    public long getSubscriberCount() {
        return -1;
    }

    @Nonnull
    @Override
    public String getDescription() {
        return description;
    }

    @Override
    public boolean isVerified() {
        return false;
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getInitialPage() {
        return new InfoItemsPage<>(items, null, List.of());
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getPage(@Nonnull final Page page) {
        return InfoItemsPage.emptyPage();
    }
}
