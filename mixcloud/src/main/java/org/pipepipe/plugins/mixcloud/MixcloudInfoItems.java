package org.pipepipe.plugins.mixcloud;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.channel.ChannelInfoItem;
import org.schabi.newpipe.extractor.localization.DateWrapper;
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;

import javax.annotation.Nullable;

import java.time.OffsetDateTime;

final class MixcloudInfoItems {
    private MixcloudInfoItems() {
    }

    @Nullable
    static StreamInfoItem cloudcastToStreamInfoItem(final JsonObject cloudcast, int serviceId) {
        final String id = MixcloudUtils.stringOrEmpty(cloudcast, "id");
        if (id.isEmpty()) {
            return null;
        }
        String url = MixcloudUtils.stringOrEmpty(cloudcast, "url");
        if (url.isEmpty()) {
            final JsonObject owner = MixcloudUtils.objectOrNull(cloudcast, "owner");
            final String username = MixcloudUtils.stringOrEmpty(owner, "username");
            final String slug = MixcloudUtils.stringOrEmpty(cloudcast, "slug");
            if (!username.isEmpty() && !slug.isEmpty()) {
                url = MixcloudUtils.createMixcloudUrl(username, slug);
            }
        }
        if (url.isEmpty()) {
            return null;
        }
        String name = MixcloudUtils.stringOrEmpty(cloudcast, "name");
        final boolean isPreview = MixcloudUtils.booleanOrDefault(cloudcast, "isExclusive", false)
                && !MixcloudUtils.booleanOrDefault(
                MixcloudUtils.objectOrNull(cloudcast, "owner"), "isSubscribedTo", false);
        if (isPreview) {
            name = "(preview) " + name;
        } else if (MixcloudUtils.booleanOrDefault(cloudcast, "isExclusive", false)) {
            name = "(exclusive) " + name;
        }
        if (name.isEmpty()) {
            name = id;
        }
        final StreamInfoItem item = new StreamInfoItem(serviceId, url, name, StreamType.AUDIO_STREAM);
        final long duration = MixcloudUtils.longOrDefault(cloudcast, "audioLength", -1);
        item.setDuration(isPreview ? 20 : duration > 0 ? duration : -1);
        item.setViewCount(MixcloudUtils.longOrDefault(cloudcast, "plays", -1));
        final String pictureRoot = MixcloudUtils.stringOrEmpty(
                MixcloudUtils.objectOrNull(cloudcast, "picture"), "urlRoot");
        if (!pictureRoot.isEmpty()) {
            item.setThumbnailUrl(MixcloudUtils.createThumbnailUrl(pictureRoot, 600, 600));
        }
        final OffsetDateTime publishedAt = MixcloudUtils.parseDate(
                MixcloudUtils.stringOrEmpty(cloudcast, "publishDate"));
        if (publishedAt != null) {
            item.setUploadDate(new DateWrapper(publishedAt));
            item.setTextualUploadDate(publishedAt.toString());
        }

        final JsonObject owner = MixcloudUtils.objectOrNull(cloudcast, "owner");
        if (owner != null) {
            item.setUploaderName(MixcloudUtils.stringOrEmpty(owner, "displayName"));
            item.setUploaderId(MixcloudUtils.stringOrEmpty(owner, "id"));
            final String username = MixcloudUtils.stringOrEmpty(owner, "username");
            if (!username.isEmpty()) {
                item.setUploaderUrl(MixcloudUtils.createMixcloudUrl(username));
            }
            final String ownerPictureRoot = MixcloudUtils.stringOrEmpty(
                    MixcloudUtils.objectOrNull(owner, "picture"), "urlRoot");
            if (!ownerPictureRoot.isEmpty()) {
                item.setUploaderAvatarUrl(MixcloudUtils.createThumbnailUrl(ownerPictureRoot, 272, 272));
            } else if (pictureRoot != null && !pictureRoot.isEmpty()) {
                item.setUploaderAvatarUrl(MixcloudUtils.createThumbnailUrl(pictureRoot, 272, 272));
            }
        }
        return item;
    }

    @Nullable
    static StreamInfoItem liveStreamToStreamInfoItem(final JsonObject stream, int serviceId) {
        final String id = MixcloudUtils.stringOrEmpty(stream, "id");
        if (id.isEmpty()) {
            return null;
        }
        final JsonObject owner = MixcloudUtils.objectOrNull(stream, "owner");
        final String username = MixcloudUtils.stringOrEmpty(owner, "username");
        final String url = MixcloudUtils.createLiveUrl(username);
        final String name = MixcloudUtils.stringOrEmpty(stream, "name").isEmpty()
                ? MixcloudUtils.stringOrEmpty(owner, "displayName") : MixcloudUtils.stringOrEmpty(
                stream, "name");
        final StreamInfoItem item = new StreamInfoItem(serviceId, url, name,
                StreamType.AUDIO_LIVE_STREAM);
        item.setDuration(0);
        item.setViewCount(MixcloudUtils.longOrDefault(stream, "plays", -1));
        item.setUploaderName(MixcloudUtils.stringOrEmpty(owner, "displayName"));
        item.setUploaderId(MixcloudUtils.stringOrEmpty(owner, "id"));
        if (!username.isEmpty()) {
            item.setUploaderUrl(MixcloudUtils.createMixcloudUrl(username));
        }
        final String thumbnail = MixcloudUtils.stringOrEmpty(stream, "thumbnailUrl");
        if (!thumbnail.isEmpty()) {
            item.setThumbnailUrl(MixcloudUtils.createThumbnailUrl(thumbnail, 600, 355));
        }
        final String ownerPictureRoot = MixcloudUtils.stringOrEmpty(
                MixcloudUtils.objectOrNull(owner, "picture"), "urlRoot");
        if (!ownerPictureRoot.isEmpty()) {
            item.setUploaderAvatarUrl(MixcloudUtils.createThumbnailUrl(ownerPictureRoot, 272, 272));
        }
        return item;
    }

    @Nullable
    static ChannelInfoItem userToChannelInfoItem(final JsonObject user, int serviceId) {
        final String id = MixcloudUtils.stringOrEmpty(user, "id");
        final String username = MixcloudUtils.stringOrEmpty(user, "username");
        if (id.isEmpty() && username.isEmpty()) {
            return null;
        }
        final String displayName = MixcloudUtils.stringOrEmpty(user, "displayName").isEmpty()
                ? username : MixcloudUtils.stringOrEmpty(user, "displayName");
        final ChannelInfoItem item = new ChannelInfoItem(serviceId,
                MixcloudUtils.createMixcloudUrl(username.isEmpty() ? id : username), displayName);
        item.setDescription(MixcloudUtils.stringOrEmpty(user, "biog"));
        item.setUploaderId(id);
        item.setSubscriberCount(MixcloudUtils.longOrDefault(
                MixcloudUtils.objectOrNull(user, "followers"), "totalCount", -1));
        final String pictureRoot = MixcloudUtils.stringOrEmpty(
                MixcloudUtils.objectOrNull(user, "picture"), "urlRoot");
        if (!pictureRoot.isEmpty()) {
            item.setThumbnailUrl(MixcloudUtils.createThumbnailUrl(pictureRoot, 272, 272));
        }
        return item;
    }
}
