package org.pipepipe.plugins.kick;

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

public class KickChannelExtractor extends ChannelExtractor {
    @Nullable
    private JsonObject channel;
    @Nonnull
    private final List<StreamInfoItem> items = new ArrayList<>();

    public KickChannelExtractor(final StreamingService service, final ListLinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String login = getId();

        channel = KickUtils.getJson(downloader, KickUtils.BASE_URL + "api/v1/channels/" + login);
        final String channelId = KickUtils.stringOrEmpty(channel, "id");

        if (!channelId.isEmpty()) {
            try {
                final JsonObject videos = KickUtils.getJson(downloader,
                        "https://web.kick.com/api/v1/channels/" + channelId + "/videos");
                final JsonArray data = videos.getArray("data");
                if (data != null) {
                    for (final Object value : data) {
                        if (value instanceof JsonObject) {
                            final StreamInfoItem stream = KickInfoItems.vodToStreamInfoItem(
                                    (JsonObject) value, channel, getServiceId());
                            if (stream != null) {
                                items.add(stream);
                            }
                        }
                    }
                }
            } catch (final IOException | ExtractionException e) {

            }
        }


        try {
            final JsonObject liveChannel = KickUtils.getJson(downloader,
                    KickUtils.BASE_URL + "api/v2/channels/" + login);
            final JsonObject livestream = KickUtils.objectOrNull(liveChannel, "livestream");
            if (livestream != null) {
                final StreamInfoItem live = KickInfoItems.liveToStreamInfoItem(livestream,
                        getServiceId(), liveChannel);
                if (live != null) {
                    items.add(0, live);
                }
            }
        } catch (final IOException | ExtractionException e) {

        }
    }

    @Nonnull
    @Override
    public String getName() throws ParsingException {
        final String username = KickInfoItems.channelUsername(channel);
        return username.isEmpty() ? getId() : username;
    }

    @Nonnull
    @Override
    public String getAvatarUrl() {
        return KickInfoItems.channelProfilePic(channel);
    }

    @Nonnull
    @Override
    public String getBannerUrl() {
        final JsonObject banner = KickUtils.objectOrNull(channel, "banner_image");
        if (banner != null) {
            final String url = KickUtils.stringOrEmpty(banner, "url");
            if (!url.isEmpty()) {
                return url;
            }
        }
        return KickUtils.stringOrEmpty(channel, "banner_image");
    }

    @Override
    public long getSubscriberCount() {
        return KickUtils.longOrDefault(channel, "followersCount",
                KickUtils.longOrDefault(channel, "follower_count", -1));
    }

    @Nonnull
    @Override
    public String getDescription() {
        return KickUtils.stringOrEmpty(KickUtils.objectOrNull(channel, "user"), "bio");
    }

    @Override
    public boolean isVerified() {
        return KickUtils.booleanOrDefault(KickUtils.objectOrNull(channel, "user"),
                "is_verified", false);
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
