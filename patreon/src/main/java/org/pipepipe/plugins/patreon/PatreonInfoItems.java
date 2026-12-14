package org.pipepipe.plugins.patreon;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.localization.DateWrapper;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;

import javax.annotation.Nullable;

import java.time.OffsetDateTime;

final class PatreonInfoItems {
    private PatreonInfoItems() {
    }

    @Nullable
    static StreamInfoItem toStreamInfoItem(final JsonObject post, final int serviceId,
                                           @Nullable final JsonObject context) {
        final String id = PatreonUtils.stringOrEmpty(post, "id");
        if (id.isEmpty()) {
            return null;
        }
        String url = PatreonUtils.canonicalPostUrl(post);
        if (url.isEmpty()) {
            url = PatreonUtils.postUrl(id);
        }
        final String title = PatreonUtils.attr(post, "title").isEmpty()
                ? PatreonUtils.stringOrEmpty(post, "title") : PatreonUtils.attr(post, "title");
        final String postType = PatreonUtils.attr(post, "post_type");
        final boolean isAudio = "podcast".equals(postType) || "audio_file".equals(postType);
        final StreamInfoItem item = new StreamInfoItem(serviceId, url,
                title.isEmpty() ? id : title, isAudio ? StreamType.AUDIO_STREAM
                : StreamType.VIDEO_STREAM);

        final JsonObject postFile = PatreonUtils.attrObject(post, "post_file");
        final long duration = PatreonUtils.longOrDefault(postFile, "duration", -1);
        item.setDuration(duration > 0 ? duration : -1);
        item.setViewCount(PatreonUtils.longOrDefault(PatreonUtils.objectOrNull(post, "attributes"),
                "view_count", -1));
        item.setUploaderName(context == null ? "" : firstNonEmpty(
                PatreonUtils.stringOrEmpty(context, "name"), PatreonUtils.attr(context, "name")));
        if (context != null) {
            final String uploaderUrl = firstNonEmpty(
                    PatreonUtils.stringOrEmpty(context, "url"), PatreonUtils.attr(context, "url"));
            if (!uploaderUrl.isEmpty()) {
                item.setUploaderUrl(uploaderUrl);
            }
            final String avatar = firstNonEmpty(PatreonUtils.stringOrEmpty(context, "thumbnail"),
                    PatreonUtils.attr(context, "avatar_photo_url"));
            if (!avatar.isEmpty()) {
                item.setUploaderAvatarUrl(avatar);
            }
        }
        final String campaignId = PatreonUtils.relationshipId(post, "campaign");
        if (campaignId != null) {
            item.setUploaderId(campaignId);
        }

        final String thumbnail = extractThumbnail(post);
        if (!thumbnail.isEmpty()) {
            item.setThumbnailUrl(thumbnail);
        }
        final String publishedAt = PatreonUtils.attr(post, "published_at");
        if (!publishedAt.isEmpty()) {
            item.setTextualUploadDate(publishedAt);
            final OffsetDateTime parsed = PatreonUtils.parseDate(publishedAt);
            if (parsed != null) {
                item.setUploadDate(new DateWrapper(parsed));
            }
        }
        final String teaser = PatreonUtils.attr(post, "teaser_text");
        if (!teaser.isEmpty()) {
            item.setShortDescription(teaser);
        }
        return item;
    }

    static String extractThumbnail(@Nullable final JsonObject post) {
        final JsonObject thumbnail = PatreonUtils.attrObject(post, "thumbnail");
        String url = PatreonUtils.stringOrEmpty(thumbnail, "url");
        if (!url.isEmpty()) {
            return url;
        }
        final JsonObject image = PatreonUtils.attrObject(post, "image");
        url = PatreonUtils.stringOrEmpty(image, "thumb_url");
        if (!url.isEmpty()) {
            return url;
        }
        final JsonObject postFile = PatreonUtils.attrObject(post, "post_file");
        final JsonObject defaultThumbnail = PatreonUtils.objectOrNull(postFile, "default_thumbnail");
        return PatreonUtils.stringOrEmpty(defaultThumbnail, "url");
    }

    static String firstNonEmpty(@Nullable final String first, @Nullable final String second) {
        if (first != null && !first.isEmpty()) {
            return first;
        }
        return second == null ? "" : second;
    }
}
