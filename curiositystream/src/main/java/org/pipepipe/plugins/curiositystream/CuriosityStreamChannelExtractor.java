package org.pipepipe.plugins.curiositystream;

import com.grack.nanojson.JsonArray;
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
import java.util.Comparator;
import java.util.List;

public class CuriosityStreamChannelExtractor extends ChannelExtractor {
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
    private boolean seriesChannel;

    public CuriosityStreamChannelExtractor(final StreamingService service,
                                           final ListLinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String url = getLinkHandler().getOriginalUrl() == null ? ""
                : getLinkHandler().getOriginalUrl();

        final String categorySlug = CuriosityStreamChannelLinkHandlerFactory.categorySlug(url);
        if (categorySlug != null) {
            fetchCategory(downloader, categorySlug, url);
            return;
        }
        final String seriesId = CuriosityStreamChannelLinkHandlerFactory.seriesId(url);
        if (seriesId != null) {
            fetchSeries(downloader, seriesId);
            return;
        }
        throw new ExtractionException("Invalid Channel URL");
    }

    private void fetchCategory(final Downloader downloader, final String categorySlug,
                               final String url) throws IOException, ExtractionException {
        name = categorySlug;
        description = "Documentaries in the " + categorySlug + " category";


        try {
            final JsonObject categoriesResponse = CuriosityStreamUtils.getJson(downloader,
                    CuriosityStreamUtils.API_V1 + "/categories");
            for (final Object value : CuriosityStreamUtils.arrayOrEmpty(categoriesResponse, "data")) {
                if (!(value instanceof JsonObject)) {
                    continue;
                }
                JsonObject category = (JsonObject) value;
                if (categorySlug.equals(CuriosityStreamUtils.stringOrEmpty(category, "name"))) {
                    applyCategory(category);
                    break;
                }

                for (final Object sub : CuriosityStreamUtils.arrayOrEmpty(category, "subcategories")) {
                    if (sub instanceof JsonObject
                            && categorySlug.equals(CuriosityStreamUtils.stringOrEmpty(
                            (JsonObject) sub, "name"))) {
                        applyCategory((JsonObject) sub);
                        break;
                    }
                }
            }
        } catch (final IOException | ExtractionException e) {

        }

        final JsonObject result = CuriosityStreamUtils.getJson(downloader,
                CuriosityStreamUtils.API_V1 + "/media?filterBy=category&term="
                        + CuriosityStreamUtils.urlEncode(categorySlug)
                        + "&collections=true&limit=" + Math.max(1, Math.min(50,
                                ((CuriosityStreamService) getService()).prefInt("results_limit", 20)))
                        + "&sort=creation_date_desc");
        final JsonObject data = CuriosityStreamUtils.objectOrNull(result, "data");
        addMediaFromData(result, data, null);

        addMediaFromData(result, result, null);
    }

    private void applyCategory(final JsonObject category) {
        final String label = CuriosityStreamUtils.stringOrEmpty(category, "label");
        if (!label.isEmpty()) {
            name = label;
            description = "Documentaries in the " + label + " category";
        }
        avatarUrl = emptyToNull(CuriosityStreamUtils.stringOrEmpty(category, "image_url"));
        if (avatarUrl == null || CuriosityStreamUtils.MISSING_IMG.equals(avatarUrl)) {
            avatarUrl = null;
        }
        bannerUrl = emptyToNull(CuriosityStreamUtils.stringOrEmpty(category, "background_url"));
        if (bannerUrl != null && CuriosityStreamUtils.MISSING_IMG.equals(bannerUrl)) {
            bannerUrl = null;
        }
    }

    private void fetchSeries(final Downloader downloader, final String seriesId)
            throws IOException, ExtractionException {
        seriesChannel = true;
        final JsonObject response = CuriosityStreamUtils.getJson(downloader,
                CuriosityStreamUtils.API_V2 + "/series/" + seriesId);
        final JsonObject collection = CuriosityStreamUtils.objectOrNull(response, "data");
        if (collection == null) {
            throw new ExtractionException("Collection not found");
        }

        name = CuriosityStreamUtils.stringOrEmpty(collection, "title");
        if (name.isEmpty()) {
            name = seriesId;
        }
        description = CuriosityStreamUtils.stringOrEmpty(collection, "description");
        if (description.isEmpty()) {
            description = "Documentary series \"" + name + "\"";
        }
        String thumbnail = CuriosityStreamUtils.stringOrEmpty(collection, "image_large");
        if (thumbnail.isEmpty()) {
            thumbnail = CuriosityStreamUtils.stringOrEmpty(collection, "image_medium");
        }
        avatarUrl = emptyToNull(thumbnail);
        bannerUrl = emptyToNull(CuriosityStreamUtils.stringOrEmpty(collection, "background_url"));

        final List<JsonObject> media = new ArrayList<>();
        for (final Object value : CuriosityStreamUtils.arrayOrEmpty(collection, "media")) {
            if (value instanceof JsonObject) {
                media.add((JsonObject) value);
            }
        }

        media.sort(Comparator.comparingLong(
                (JsonObject m) -> CuriosityStreamUtils.longOrDefault(m, "collection_order", 0))
                .reversed());
        for (final JsonObject item : media) {
            final StreamInfoItem stream = CuriosityStreamInfoItems.mediaToStreamInfoItem(item,
                    getServiceId(), collection);
            if (stream != null) {
                items.add(stream);
            }
        }
    }

    private void addMediaFromData(final JsonObject response, @Nullable final JsonObject container,
                                  @Nullable final JsonObject collection) {
        if (container == null) {
            return;
        }
        Object value = container.get("items");
        if (!(value instanceof JsonArray)) {
            value = container.get("media");
        }
        if (!(value instanceof JsonArray)) {

            final Object data = response.get("data");
            if (data instanceof JsonArray) {
                value = data;
            }
        }
        if (!(value instanceof JsonArray)) {
            return;
        }
        for (final Object entry : (JsonArray) value) {
            if (entry instanceof JsonObject) {
                final JsonObject media = (JsonObject) entry;
                if (CuriosityStreamUtils.stringOrEmpty(media, "id").isEmpty()) {

                    final JsonObject nested = CuriosityStreamUtils.objectOrNull(media, "media");
                    if (nested != null) {
                        addMediaFromData(response, nested, collection);
                    }
                    continue;
                }
                final StreamInfoItem stream = CuriosityStreamInfoItems.mediaToStreamInfoItem(media,
                        getServiceId(), collection);
                if (stream != null) {

                    boolean duplicate = false;
                    for (final StreamInfoItem existing : items) {
                        if (existing.getUrl().equals(stream.getUrl())) {
                            duplicate = true;
                            break;
                        }
                    }
                    if (!duplicate) {
                        items.add(stream);
                    }
                }
            }
        }
    }

    @Nullable
    private static String emptyToNull(@Nullable final String value) {
        return value == null || value.isEmpty() ? null : value;
    }

    @Nonnull
    @Override
    public String getName() throws ParsingException {
        return name == null || name.isEmpty() ? getId() : name;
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
