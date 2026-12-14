package org.pipepipe.plugins.curiositystream;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;

import javax.annotation.Nullable;

final class CuriosityStreamInfoItems {
    private CuriosityStreamInfoItems() {
    }

    static String title(@Nullable final JsonObject media) {
        final String episodeNumber = CuriosityStreamUtils.stringOrEmpty(media,
                "episode_number_display");
        final String name = CuriosityStreamUtils.stringOrEmpty(media, "title");
        if (!episodeNumber.isEmpty()) {
            return episodeNumber + " - " + name;
        }
        return name;
    }

    static String description(@Nullable final JsonObject media) {
        final String description = CuriosityStreamUtils.stringOrEmpty(media, "description");
        if (!description.isEmpty()) {
            return description;
        }
        return CuriosityStreamUtils.stringOrEmpty(media, "short_description");
    }

    static String thumbnail(@Nullable final JsonObject media) {
        final String medium = CuriosityStreamUtils.stringOrEmpty(media, "image_medium");
        if (!medium.isEmpty()) {
            return medium;
        }
        final String large = CuriosityStreamUtils.stringOrEmpty(media, "image_large");
        if (!large.isEmpty()) {
            return large;
        }
        return CuriosityStreamUtils.MISSING_IMG;
    }

    @Nullable
    static StreamInfoItem mediaToStreamInfoItem(final JsonObject media, final int serviceId,
                                                @Nullable final JsonObject collection) {
        final String id = CuriosityStreamUtils.stringOrEmpty(media, "id");
        if (id.isEmpty()) {
            return null;
        }
        String name = title(media);
        if (name.isEmpty()) {
            name = id;
        }
        final StreamInfoItem item = new StreamInfoItem(serviceId,
                CuriosityStreamUtils.videoUrl(media, id), name, StreamType.VIDEO_STREAM);
        item.setDuration(CuriosityStreamUtils.longOrDefault(media, "duration", -1));
        item.setViewCount(CuriosityStreamUtils.longOrDefault(media, "view_count",
                CuriosityStreamUtils.longOrDefault(media, "num_views", -1)));
        final String thumb = thumbnail(media);
        if (!thumb.isEmpty()) {
            item.setThumbnailUrl(thumb);
        }
        item.setShortDescription(description(media));

        if (collection != null) {
            final String collectionId = CuriosityStreamUtils.stringOrEmpty(collection, "id");
            final String collectionTitle = CuriosityStreamUtils.stringOrEmpty(collection, "title");
            if (!collectionId.isEmpty()) {
                item.setUploaderId("series_" + collectionId);
                item.setUploaderUrl(CuriosityStreamUtils.seriesUrl(collectionId));
            }
            item.setUploaderName(collectionTitle);
            final String avatar = CuriosityStreamUtils.stringOrEmpty(collection, "image_large");
            if (!avatar.isEmpty()) {
                item.setUploaderAvatarUrl(avatar);
            } else {
                item.setUploaderAvatarUrl(CuriosityStreamUtils.stringOrEmpty(collection,
                        "image_medium"));
            }
        } else {
            final String collectionId = CuriosityStreamUtils.stringOrEmpty(media, "collection_id");
            final String primaryCategory = CuriosityStreamUtils.stringOrEmpty(media,
                    "primary_category");
            if (!collectionId.isEmpty()) {
                item.setUploaderId("series_" + collectionId);
                item.setUploaderUrl(CuriosityStreamUtils.seriesUrl(collectionId));
            } else {
                item.setUploaderName(primaryCategory.isEmpty() ? "CuriosityStream" : primaryCategory);
                item.setUploaderUrl(CuriosityStreamUtils.BASE_URL);
            }
            if (item.getUploaderName() == null || item.getUploaderName().isEmpty()) {
                item.setUploaderName("CuriosityStream");
            }
        }
        return item;
    }

    @Nullable
    static PlaylistInfoItem collectionToPlaylistInfoItem(final JsonObject collection, int serviceId) {
        final String id = CuriosityStreamUtils.stringOrEmpty(collection, "id");
        if (id.isEmpty()) {
            return null;
        }
        final PlaylistInfoItem item = new PlaylistInfoItem(serviceId,
                CuriosityStreamUtils.seriesUrl(id),
                CuriosityStreamUtils.stringOrEmpty(collection, "title").isEmpty()
                        ? id : CuriosityStreamUtils.stringOrEmpty(collection, "title"));
        String thumbnail = CuriosityStreamUtils.stringOrEmpty(collection, "image_large");
        if (thumbnail.isEmpty()) {
            thumbnail = CuriosityStreamUtils.stringOrEmpty(collection, "image_medium");
        }
        if (!thumbnail.isEmpty()) {
            item.setThumbnailUrl(thumbnail);
        }
        item.setUploaderName(item.getName());
        item.setUploaderUrl(CuriosityStreamUtils.seriesUrl(id));
        item.setStreamCount(CuriosityStreamUtils.longOrDefault(collection, "media_count", -1));
        return item;
    }
}
