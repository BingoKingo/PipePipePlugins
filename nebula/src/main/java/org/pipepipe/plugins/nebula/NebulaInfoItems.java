package org.pipepipe.plugins.nebula;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.localization.DateWrapper;
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;

import javax.annotation.Nullable;

import java.time.OffsetDateTime;

final class NebulaInfoItems {
    private NebulaInfoItems() {
    }

    static String thumbnail(@Nullable final JsonObject content) {
        if (content == null) {
            return "";
        }
        final JsonObject images = NebulaUtils.objectOrNull(content, "images");
        if (images != null) {
            final JsonObject thumbnail = NebulaUtils.objectOrNull(images, "thumbnail");
            final String src = NebulaUtils.stringOrEmpty(thumbnail, "src");
            if (!src.isEmpty()) {
                return src;
            }
            final JsonObject channelAvatar = NebulaUtils.objectOrNull(images, "channel_avatar");
            final String avatarSrc = NebulaUtils.stringOrEmpty(channelAvatar, "src");
            if (!avatarSrc.isEmpty()) {
                return avatarSrc;
            }
        }
        final JsonObject assets = NebulaUtils.objectOrNull(content, "assets");
        if (assets != null) {
            final String stripped = NebulaUtils.stringOrEmpty(assets, "stripped-original");
            if (!stripped.isEmpty()) {
                return stripped;
            }
        }
        return "";
    }

    static String channelAvatar(@Nullable final JsonObject content) {
        final JsonObject images = NebulaUtils.objectOrNull(content, "images");
        final JsonObject channelAvatar = NebulaUtils.objectOrNull(images, "channel_avatar");
        return NebulaUtils.stringOrEmpty(channelAvatar, "src");
    }

    @Nullable
    static StreamInfoItem toStreamInfoItem(final JsonObject content, final int serviceId) {
        final String id = NebulaUtils.stringOrEmpty(content, "id");
        if (id.isEmpty()) {
            return null;
        }
        String url = NebulaUtils.stringOrEmpty(content, "share_url");
        if (url.isEmpty()) {
            final String channelSlug = NebulaUtils.stringOrEmpty(content, "channel_slug");
            final String slug = NebulaUtils.stringOrEmpty(content, "slug");
            if (!channelSlug.isEmpty() && !slug.isEmpty()) {
                url = NebulaUtils.BASE_URL + channelSlug + "/" + slug;
            }
        }
        if (url.isEmpty()) {
            return null;
        }
        final String title = NebulaUtils.stringOrEmpty(content, "title");
        final boolean isPodcast = "podcast_episode".equals(NebulaUtils.stringOrEmpty(content, "type"));
        final StreamInfoItem item = new StreamInfoItem(serviceId, url, title,
                isPodcast ? StreamType.AUDIO_STREAM : StreamType.VIDEO_STREAM);
        final String pic = thumbnail(content);
        if (!pic.isEmpty()) {
            item.setThumbnailUrl(pic);
        }
        item.setDuration(NebulaUtils.longOrDefault(content, "duration", -1));
        item.setViewCount(-1);

        String publishedAt = NebulaUtils.stringOrEmpty(content, "published_at");
        if (publishedAt.isEmpty()) {
            final JsonObject klass = NebulaUtils.objectOrNull(content, "class");
            publishedAt = NebulaUtils.stringOrEmpty(klass, "published_at");
        }
        if (!publishedAt.isEmpty()) {
            item.setTextualUploadDate(publishedAt);
            final OffsetDateTime parsed = NebulaUtils.parseDate(publishedAt);
            if (parsed != null) {
                item.setUploadDate(new DateWrapper(parsed));
            }
        }

        final JsonObject klass = NebulaUtils.objectOrNull(content, "class");
        if (klass != null) {
            final String creator = NebulaUtils.stringOrEmpty(klass, "creator");
            item.setUploaderName(creator);
            item.setUploaderUrl(creator);
            item.setUploaderId(creator);
        } else {
            item.setUploaderName(NebulaUtils.stringOrEmpty(content, "channel_title"));
            final String channelSlug = NebulaUtils.stringOrEmpty(content, "channel_slug");
            if (!channelSlug.isEmpty()) {
                item.setUploaderUrl(NebulaUtils.channelUrl(channelSlug));
            }
            item.setUploaderId(NebulaUtils.stringOrEmpty(content, "channel_id"));
            final String avatar = channelAvatar(content);
            if (!avatar.isEmpty()) {
                item.setUploaderAvatarUrl(avatar);
            }
        }
        return item;
    }

    @Nullable
    static PlaylistInfoItem toPlaylistInfoItem(final JsonObject content, final int serviceId,
                                               final String url) {
        final String id = NebulaUtils.stringOrEmpty(content, "id");
        if (id.isEmpty() || url.isEmpty()) {
            return null;
        }
        final PlaylistInfoItem item = new PlaylistInfoItem(serviceId, url,
                NebulaUtils.stringOrEmpty(content, "title"));
        item.setPlaylistType(org.schabi.newpipe.extractor.playlist.PlaylistInfo.PlaylistType.NORMAL);
        item.setStreamCount(NebulaUtils.longOrDefault(content, "episodes_count",
                NebulaUtils.longOrDefault(content, "lesson_count", -1)));
        item.setUploaderId(NebulaUtils.stringOrEmpty(content, "video_channel_slug"));
        item.setUploaderName(NebulaUtils.stringOrEmpty(content, "video_channel_title"));
        final String channelSlug = NebulaUtils.stringOrEmpty(content, "video_channel_slug");
        if (!channelSlug.isEmpty()) {
            item.setUploaderUrl(NebulaUtils.channelUrl(channelSlug));
        }
        return item;
    }
}
