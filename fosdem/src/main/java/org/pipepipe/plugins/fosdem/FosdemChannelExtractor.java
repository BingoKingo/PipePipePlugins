package org.pipepipe.plugins.fosdem;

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
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class FosdemChannelExtractor extends ChannelExtractor {
    private static final Pattern PLAYLIST_URL_REGEX = Pattern.compile(
            "^https?://video\\.fosdem\\.org/(\\d{4})/?(\\?[^#]*)?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern SPEAKER_URL_REGEX = Pattern.compile(
            "^https?://(?:archive\\.)?fosdem\\.org/(?:\\d{4}/)?schedule/speaker/([^/?#]+)",
            Pattern.CASE_INSENSITIVE);

    @Nonnull
    private final List<StreamInfoItem> items = new ArrayList<>();
    @Nonnull
    private String name = "";
    @Nonnull
    private String description = FosdemUtils.CHANNEL_DESCRIPTION;
    @Nonnull
    private String avatarUrl = "";
    @Nonnull
    private String bannerUrl = "";

    public FosdemChannelExtractor(final StreamingService service, final ListLinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String url = getLinkHandler().getOriginalUrl() == null ? ""
                : getLinkHandler().getOriginalUrl();


        final String speakerSlug = extractSpeakerSlug(url);
        if (speakerSlug != null && !speakerSlug.isEmpty()) {
            fetchSpeakerChannel(downloader, speakerSlug);
            return;
        }


        final Integer year = extractYearFromChannelUrl(url);
        if (year != null) {
            fetchEventsPage(downloader, year, 1);
            name = "FOSDEM " + year;
            description = "FOSDEM " + year + " talks.\n\n" + FosdemUtils.CHANNEL_DESCRIPTION;
            bannerUrl = FosdemUtils.SCHEDULE_BASE_URL + "/" + year + "/apple-touch-icon.png";
            avatarUrl = bannerUrl;
            return;
        }


        name = "FOSDEM";
        avatarUrl = FosdemUtils.SCHEDULE_BASE_URL + "/apple-touch-icon.png";
        bannerUrl = FosdemUtils.SCHEDULE_BASE_URL + "/apple-touch-icon.png";
        final String yearSetting = ((FosdemService) getService()).prefString("edition_year", "");
        Integer settingYear = null;
        if (!yearSetting.isBlank()) {
            try {
                settingYear = Integer.parseInt(yearSetting.trim());
            } catch (final NumberFormatException ignored) {
                settingYear = null;
            }
        }
        fetchEventsPage(downloader, settingYear, 1);
    }

    private void fetchSpeakerChannel(final Downloader downloader, final String slug)
            throws IOException, ExtractionException {
        final JsonObject speaker = FosdemUtils.getJsonOrNull(downloader,
                FosdemUtils.apiUrl("/speakers/" + FosdemUtils.urlEncode(slug), null));
        if (speaker == null) {
            throw new ExtractionException("Speaker not found: " + slug);
        }
        name = FosdemUtils.stringOrEmpty(speaker, "name");
        if (name.isEmpty()) {
            name = slug;
        }
        description = FosdemUtils.stringOrEmpty(speaker, "biography") + "\n\n"
                + FosdemUtils.LICENSE_NOTICE;

        fetchSpeakerEventsPage(downloader, slug, 1);
    }

    private void fetchEventsPage(final Downloader downloader, @Nullable final Integer year,
                                 final int page) throws IOException, ExtractionException {
        final Map<String, String> params = new HashMap<>();
        params.put("page", String.valueOf(page));
        params.put("pageSize", String.valueOf(FosdemUtils.ITEMS_PER_PAGE));
        if (year != null) {
            params.put("year", String.valueOf(year));
        }
        final JsonObject data = FosdemUtils.getJson(downloader, FosdemUtils.apiUrl("/events",
                params));
        for (final Object value : FosdemUtils.arrayOrEmpty(data, "items")) {
            if (value instanceof JsonObject) {
                final StreamInfoItem stream = FosdemInfoItems.eventToStreamInfoItem((JsonObject) value,
                        getServiceId());
                if (stream != null) {
                    items.add(stream);
                }
            }
        }
    }

    private void fetchSpeakerEventsPage(final Downloader downloader, final String slug,
                                        final int page) throws IOException, ExtractionException {
        final Map<String, String> params = new HashMap<>();
        params.put("page", String.valueOf(page));
        params.put("pageSize", String.valueOf(FosdemUtils.ITEMS_PER_PAGE));
        final JsonObject data = FosdemUtils.getJson(downloader,
                FosdemUtils.apiUrl("/speakers/" + FosdemUtils.urlEncode(slug) + "/events", params));
        for (final Object value : FosdemUtils.arrayOrEmpty(data, "items")) {
            if (value instanceof JsonObject) {
                final StreamInfoItem stream = FosdemInfoItems.eventToStreamInfoItem((JsonObject) value,
                        getServiceId());
                if (stream != null) {
                    items.add(stream);
                }
            }
        }
    }

    @Nullable
    static String extractSpeakerSlug(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        final Matcher matcher = SPEAKER_URL_REGEX.matcher(url.trim());
        return matcher.find() ? FosdemUtils.urlDecode(matcher.group(1)) : null;
    }

    @Nullable
    static Integer extractYearFromChannelUrl(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        final Matcher matcher = PLAYLIST_URL_REGEX.matcher(url.trim());
        if (!matcher.matches()) {
            return null;
        }
        final String query = matcher.group(2);
        if (query == null || !query.contains("channel=1")) {
            return null;
        }
        try {
            return Integer.parseInt(matcher.group(1));
        } catch (final NumberFormatException e) {
            return null;
        }
    }

    @Nonnull
    @Override
    public String getName() throws ParsingException {
        return name.isEmpty() ? getId() : name;
    }

    @Nonnull
    @Override
    public String getAvatarUrl() {
        return avatarUrl;
    }

    @Nonnull
    @Override
    public String getBannerUrl() {
        return bannerUrl;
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
