package org.pipepipe.plugins.tedtalks;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.channel.ChannelExtractor;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TedTalksChannelExtractor extends ChannelExtractor {
    private static final Pattern TALK_HREF = Pattern.compile(
            "href=['\"]/talks/([a-z0-9_]+)['\"]", Pattern.CASE_INSENSITIVE);
    private static final String VIDEOS_INFO_BY_SLUG_QUERY = "query videosInfo($slug: [String!]) { "
            + "videos(slug: $slug, first: 50, isPublished: [true, false], channel: ALL) { nodes { "
            + "id title slug hlsUrl description canonicalUrl viewedCount publishedAt duration "
            + "playerData speakers { nodes { id firstname lastname slug photoUrl } } topics { nodes "
            + "{ id name slug } } nativeDownloads { low medium high } } totalCount } }";

    @Nonnull
    private final List<StreamInfoItem> items = new ArrayList<>();
    @Nullable
    private String name;
    @Nullable
    private String avatarUrl;
    @Nonnull
    private String description = "";
    @Nonnull
    private String speakerSlug = "";

    public TedTalksChannelExtractor(final StreamingService service, final ListLinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        speakerSlug = getId();
        final String cleanUrl = TedTalksUtils.SPEAKER_URL + "/" + speakerSlug;

        String html = null;
        boolean pageOk = true;
        try {
            html = TedTalksUtils.getString(downloader, cleanUrl);
        } catch (final IOException | ExtractionException e) {
            pageOk = false;
        }

        List<String> talkSlugs = new ArrayList<>();
        if (pageOk && html != null) {

            try {
                final Document doc = Jsoup.parse(html);
                final Element mainElement = doc.select("div.main").first();
                if (mainElement != null) {
                    final Element nameEl = mainElement.select(".profile-header__name").first();
                    if (nameEl != null && !nameEl.text().trim().isEmpty()) {
                        name = nameEl.text().trim();
                    }
                    final Element photoEl = mainElement.select("img.thumb__image").first();
                    if (photoEl != null) {
                        avatarUrl = photoEl.attr("src");
                    }
                    final Element profileIntro = mainElement.select(".profile-intro").first();
                    if (profileIntro != null) {
                        description = profileIntro.html();
                    }
                    final Element section = mainElement.select("div.section").first();
                    if (section != null) {
                        description += section.html();
                    }
                }
            } catch (final RuntimeException e) {

            }
            talkSlugs = extractTalkSlugsFromHtml(html);
        } else {

            talkSlugs = findTalksViaSearch(downloader, speakerSlug);
        }

        if (name == null || name.isEmpty()) {
            name = speakerSlug.replace('_', ' ');
        }

        if (talkSlugs.isEmpty()) {
            return;
        }


        final List<JsonObject> videos = new ArrayList<>();
        for (int start = 0; start < talkSlugs.size(); start += 50) {
            final List<String> batch = talkSlugs.subList(start,
                    Math.min(start + 50, talkSlugs.size()));
            final JsonArray slugs = new JsonArray();
            slugs.addAll(batch);
            final JsonObject variables = new JsonObject();
            variables.put("slug", slugs);
            final JsonObject responseBody = TedTalksUtils.graphql(downloader, "VIDEOS_INFO_BY_SLUG",
                    variables, "videosInfo", VIDEOS_INFO_BY_SLUG_QUERY);
            if (responseBody == null) {
                continue;
            }
            final JsonObject data = TedTalksUtils.objectOrNull(responseBody, "data");
            final JsonObject videosObj = TedTalksUtils.objectOrNull(data, "videos");
            final JsonArray nodes = videosObj == null ? null : videosObj.getArray("nodes");
            if (nodes != null) {
                for (final Object value : nodes) {
                    if (value instanceof JsonObject) {
                        videos.add((JsonObject) value);
                    }
                }
            }
        }


        videos.sort((a, b) -> {
            final OffsetDateTimeKey ka = OffsetDateTimeKey.of(
                    TedTalksUtils.stringOrEmpty(a, "publishedAt"));
            final OffsetDateTimeKey kb = OffsetDateTimeKey.of(
                    TedTalksUtils.stringOrEmpty(b, "publishedAt"));
            return kb.value.compareTo(ka.value);
        });

        for (final JsonObject video : videos) {
            final StreamInfoItem item = TedTalksInfoItems.videoToStreamInfoItem(video, null,
                    getServiceId());
            if (item != null) {
                items.add(item);
            }
        }
    }

    private static List<String> extractTalkSlugsFromHtml(final String html) {
        final Set<String> slugs = new LinkedHashSet<>();
        final Matcher matcher = TALK_HREF.matcher(html == null ? "" : html);
        while (matcher.find()) {
            final String slug = matcher.group(1);
            if (slug != null && !slug.isEmpty()) {
                slugs.add(slug);
            }
        }
        return new ArrayList<>(slugs);
    }

    private List<String> findTalksViaSearch(final Downloader downloader, final String channelSlug)
            throws IOException, ExtractionException {
        final List<String> talkSlugs = new ArrayList<>();
        final String query = channelSlug.replace('_', ' ');
        for (int page = 0; page < 5; page++) {
            final JsonObject response = TedTalksUtils.searchRequest(downloader, query, page, null);
            final JsonObject results = TedTalksUtils.searchResults(response);
            if (results == null) {
                break;
            }
            final JsonArray hits = TedTalksUtils.arrayOrEmpty(results, "hits");
            for (final Object value : hits) {
                if (value instanceof JsonObject) {
                    final String slug = TedTalksUtils.stringOrEmpty((JsonObject) value, "slug");
                    if (!slug.isEmpty() && !talkSlugs.contains(slug)) {
                        talkSlugs.add(slug);
                    }
                }
            }
            if (page >= TedTalksUtils.longOrDefault(results, "nbPages", 1) - 1) {
                break;
            }
        }
        return talkSlugs;
    }

    private static final class OffsetDateTimeKey implements Comparable<OffsetDateTimeKey> {
        final java.time.OffsetDateTime value;

        private OffsetDateTimeKey(final java.time.OffsetDateTime value) {
            this.value = value == null ? java.time.OffsetDateTime.MIN : value;
        }

        static OffsetDateTimeKey of(@Nullable final String value) {
            final java.time.OffsetDateTime parsed = TedTalksUtils.parseDate(value);
            return new OffsetDateTimeKey(parsed);
        }

        @Override
        public int compareTo(final OffsetDateTimeKey other) {
            return value.compareTo(other.value);
        }
    }

    @Nonnull
    @Override
    public String getName() throws ParsingException {
        return name == null || name.isEmpty() ? speakerSlug : name;
    }

    @Nonnull
    @Override
    public String getAvatarUrl() {
        return avatarUrl == null ? "" : avatarUrl;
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
