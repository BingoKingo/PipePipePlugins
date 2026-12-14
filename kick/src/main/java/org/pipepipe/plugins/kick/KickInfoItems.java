package org.pipepipe.plugins.kick;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.channel.ChannelInfoItem;
import org.schabi.newpipe.extractor.localization.DateWrapper;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;

import javax.annotation.Nullable;

import java.time.OffsetDateTime;

final class KickInfoItems {
    private KickInfoItems() {
    }

    static String channelSlug(@Nullable final JsonObject channel) {
        String slug = KickUtils.stringOrEmpty(channel, "slug");
        if (slug.isEmpty()) {
            final JsonObject user = KickUtils.objectOrNull(channel, "user");
            slug = KickUtils.stringOrEmpty(user, "slug");
        }
        if (slug.isEmpty()) {
            slug = KickUtils.stringOrEmpty(channel, "channel_slug");
        }
        if (slug.isEmpty()) {
            slug = KickUtils.stringOrEmpty(channel, "username");
        }
        return slug;
    }

    static String channelUsername(@Nullable final JsonObject channel) {
        final JsonObject user = KickUtils.objectOrNull(channel, "user");
        String username = KickUtils.stringOrEmpty(user, "username");
        if (username.isEmpty()) {
            username = KickUtils.stringOrEmpty(channel, "username");
        }
        if (username.isEmpty()) {
            username = channelSlug(channel);
        }
        return username;
    }

    static String channelProfilePic(@Nullable final JsonObject channel) {
        final JsonObject user = KickUtils.objectOrNull(channel, "user");
        String pic = KickUtils.stringOrEmpty(user, "profile_pic");
        if (pic.isEmpty()) {
            pic = KickUtils.stringOrEmpty(user, "profilepic");
        }
        if (pic.isEmpty()) {
            pic = KickUtils.stringOrEmpty(user, "profile_picture");
        }
        if (pic.isEmpty()) {
            pic = KickUtils.stringOrEmpty(channel, "profile_pic");
        }
        if (pic.isEmpty()) {
            pic = KickUtils.stringOrEmpty(channel, "profile_picture");
        }
        return pic;
    }

    static String thumbnailSrc(@Nullable final JsonObject item) {
        final JsonObject thumbnail = KickUtils.objectOrNull(item, "thumbnail");
        if (thumbnail != null) {
            final String src = KickUtils.stringOrEmpty(thumbnail, "src");
            if (!src.isEmpty()) {
                return src;
            }
            final String url = KickUtils.stringOrEmpty(thumbnail, "url");
            if (!url.isEmpty()) {
                return url;
            }
        }
        return KickUtils.stringOrEmpty(item, "thumbnail_url");
    }

    @Nullable
    static StreamInfoItem liveToStreamInfoItem(final JsonObject livestream, int serviceId) {
        return liveToStreamInfoItem(livestream, serviceId, null);
    }

    @Nullable
    static StreamInfoItem liveToStreamInfoItem(final JsonObject stream, int serviceId,
                                               @Nullable final JsonObject channel) {
        if (stream == null) {
            return null;
        }
        final JsonObject streamChannel = KickUtils.objectOrNull(stream, "channel");
        final JsonObject effectiveChannel = streamChannel != null ? streamChannel : channel;
        final String slug = !channelSlug(effectiveChannel).isEmpty()
                ? channelSlug(effectiveChannel) : channelSlug(stream);
        if (slug.isEmpty()) {
            return null;
        }
        final String name = !KickUtils.stringOrEmpty(stream, "session_title").isEmpty()
                ? KickUtils.stringOrEmpty(stream, "session_title")
                : !KickUtils.stringOrEmpty(stream, "title").isEmpty()
                ? KickUtils.stringOrEmpty(stream, "title") : channelUsername(effectiveChannel);

        final StreamInfoItem item = new StreamInfoItem(serviceId, KickUtils.channelUrl(slug),
                name, StreamType.LIVE_STREAM);
        final String id = KickUtils.stringOrEmpty(stream, "id");
        item.setUploaderName(channelUsername(effectiveChannel));
        item.setUploaderUrl(KickUtils.channelUrl(slug));
        item.setUploaderId(KickUtils.stringOrEmpty(effectiveChannel, "user_id").isEmpty()
                ? KickUtils.stringOrEmpty(effectiveChannel, "id")
                : KickUtils.stringOrEmpty(effectiveChannel, "user_id"));
        item.setUploaderAvatarUrl(channelProfilePic(effectiveChannel));
        item.setViewCount(KickUtils.longOrDefault(stream, "viewer_count", -1));
        item.setDuration(KickUtils.longOrDefault(stream, "duration", -1));
        final String thumbnail = thumbnailSrc(stream);
        if (!thumbnail.isEmpty()) {
            item.setThumbnailUrl(thumbnail);
        } else {
            final String channelId = KickUtils.stringOrEmpty(effectiveChannel, "id");
            if (!channelId.isEmpty()) {
                item.setThumbnailUrl("https://web.kick.com/api/v1/channels/" + channelId
                        + "/thumbnail.jpeg");
            }
        }
        final OffsetDateTime date = KickUtils.parseDate(
                !KickUtils.stringOrEmpty(stream, "start_time").isEmpty()
                        ? KickUtils.stringOrEmpty(stream, "start_time")
                        : KickUtils.stringOrEmpty(stream, "created_at"));
        if (date != null) {
            item.setUploadDate(new DateWrapper(date));
            item.setTextualUploadDate(date.toString());
        }
        if (!id.isEmpty()) {
            item.setShortDescription("Live on Kick");
        }
        return item;
    }

    @Nullable
    static StreamInfoItem vodToStreamInfoItem(final JsonObject vod, final JsonObject channel,
                                              int serviceId) {
        final String id = KickUtils.stringOrEmpty(vod, "id");
        if (id.isEmpty()) {
            return null;
        }
        final String slug = !channelSlug(channel).isEmpty() ? channelSlug(channel)
                : KickUtils.stringOrEmpty(channel, "slug");
        final String url = KickUtils.BASE_URL + slug + "/videos/" + id;
        final String title = KickUtils.stringOrEmpty(vod, "title");
        final StreamInfoItem item = new StreamInfoItem(serviceId, url, title, StreamType.VIDEO_STREAM);
        item.setUploaderName(channelUsername(channel));
        item.setUploaderUrl(KickUtils.channelUrl(slug));
        final String userId = KickUtils.stringOrEmpty(channel, "user_id");
        item.setUploaderId(userId.isEmpty() ? KickUtils.stringOrEmpty(channel, "id") : userId);
        item.setUploaderAvatarUrl(channelProfilePic(channel));
        item.setViewCount(KickUtils.longOrDefault(vod, "viewer_count", -1));
        item.setDuration(KickUtils.longOrDefault(vod, "duration", -1));
        final String thumbnail = thumbnailSrc(vod);
        if (!thumbnail.isEmpty()) {
            item.setThumbnailUrl(thumbnail);
        }
        final OffsetDateTime date = KickUtils.parseDate(KickUtils.stringOrEmpty(vod, "start_time"));
        if (date != null) {
            item.setUploadDate(new DateWrapper(date));
            item.setTextualUploadDate(date.toString());
        }
        return item;
    }

    @Nullable
    static ChannelInfoItem channelToChannelInfoItem(final JsonObject channel, int serviceId) {
        final String slug = !channelSlug(channel).isEmpty() ? channelSlug(channel)
                : KickUtils.stringOrEmpty(channel, "slug");
        if (slug.isEmpty()) {
            return null;
        }
        final ChannelInfoItem item = new ChannelInfoItem(serviceId, KickUtils.channelUrl(slug),
                channelUsername(channel));
        item.setDescription(KickUtils.stringOrEmpty(KickUtils.objectOrNull(channel, "user"), "bio"));
        item.setThumbnailUrl(channelProfilePic(channel));
        item.setSubscriberCount(KickUtils.longOrDefault(channel, "follower_count",
                KickUtils.longOrDefault(channel, "followersCount", -1)));
        item.setUploaderId(KickUtils.stringOrEmpty(channel, "id"));
        return item;
    }
}
