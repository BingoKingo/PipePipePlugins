package org.pipepipe.plugins.odysee;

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
import java.util.List;

public class OdyseeChannelExtractor extends ChannelExtractor {
    @Nonnull
    private final List<StreamInfoItem> items = new ArrayList<>();
    @Nullable
    private JsonObject channel;
    @Nonnull
    private String name = "";
    @Nonnull
    private String description = "";
    @Nonnull
    private String avatarUrl = "";
    @Nonnull
    private String bannerUrl = "";

    public OdyseeChannelExtractor(final StreamingService service, final ListLinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final OdyseeChannelLinkHandlerFactory.ChannelRef ref = OdyseeChannelLinkHandlerFactory
                .parseChannelUrl(getLinkHandler().getOriginalUrl());
        if (ref == null) {
            throw new ExtractionException("Invalid channel URL");
        }
        final String lbryUrl = "lbry://" + ref.slug + "#" + ref.id;
        channel = OdyseeUtils.resolveClaim(downloader, lbryUrl);
        if (channel == null) {
            throw new ExtractionException("Channel not found");
        }

        final JsonObject value = OdyseeUtils.objectOrNull(channel, "value");
        name = OdyseeUtils.stringOrEmpty(value, "title").isEmpty()
                ? OdyseeUtils.stringOrEmpty(channel, "name") : OdyseeUtils.stringOrEmpty(value,
                "title");
        description = buildDescription(channel);
        final JsonObject thumbnail = OdyseeUtils.objectOrNull(value, "thumbnail");
        avatarUrl = OdyseeUtils.stringOrEmpty(thumbnail, "url");
        final JsonObject cover = OdyseeUtils.objectOrNull(value, "cover");
        bannerUrl = OdyseeUtils.stringOrEmpty(cover, "url");

        String channelId = OdyseeUtils.stringOrEmpty(channel, "claim_id");
        if (channelId.isEmpty() || channelId.length() != OdyseeUtils.CLAIM_ID_LENGTH) {

        }
        if (!channelId.isEmpty()) {
            fetchContents(downloader, channelId);
        }
    }

    private void fetchContents(final Downloader downloader, final String channelId)
            throws IOException, ExtractionException {
        final JsonObject params = new JsonObject();
        final JsonArray channelIds = new JsonArray();
        channelIds.add(channelId);
        params.put("channel_ids", channelIds);
        final JsonArray claimType = new JsonArray();
        claimType.add("stream");
        claimType.add("repost");
        params.put("claim_type", claimType);
        final JsonArray orderBy = new JsonArray();
        orderBy.add("release_time");
        params.put("order_by", orderBy);
        params.put("has_source", true);
        params.put("release_time", "<" + (System.currentTimeMillis() / 1000));
        params.put("page", 1);
        params.put("page_size", 20);

        final JsonObject response = OdyseeUtils.postProxy(downloader, "claim_search", params,
                OdyseeUtils.URL_CLAIM_SEARCH);
        final JsonObject result = OdyseeUtils.objectOrNull(response, "result");
        if (result == null) {
            return;
        }
        for (final Object value : OdyseeUtils.arrayOrEmpty(result, "items")) {
            if (value instanceof JsonObject) {
                final StreamInfoItem stream = OdyseeInfoItems.claimToStreamInfoItem((JsonObject) value,
                        getServiceId());
                if (stream != null) {
                    items.add(stream);
                }
            }
        }
    }

    private static String buildDescription(@Nullable final JsonObject claim) {
        final JsonObject value = OdyseeUtils.objectOrNull(claim, "value");
        final StringBuilder description = new StringBuilder(OdyseeUtils.stringOrEmpty(value,
                "description"));
        final String email = OdyseeUtils.stringOrEmpty(value, "email");
        if (!email.isEmpty()) {
            append(description, "Contact: " + email);
        }
        final String website = OdyseeUtils.stringOrEmpty(value, "website_url");
        if (!website.isEmpty()) {
            append(description, "Site: " + website);
        }
        final JsonArray tags = OdyseeUtils.arrayOrEmpty(value, "tags");
        if (!tags.isEmpty()) {
            final StringBuilder tagNames = new StringBuilder();
            for (final Object tag : tags) {
                if (tag instanceof String) {
                    if (tagNames.length() > 0) {
                        tagNames.append(", ");
                    }
                    tagNames.append((String) tag);
                }
            }
            if (tagNames.length() > 0) {
                append(description, "Tags: " + tagNames);
            }
        }
        return description.toString();
    }

    private static void append(final StringBuilder description, final String line) {
        if (description.length() > 0) {
            description.append('\n');
        }
        description.append(line);
    }

    @Nonnull
    @Override
    public String getName() throws ParsingException {
        if (!name.isEmpty()) {
            return name;
        }
        return getId();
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
