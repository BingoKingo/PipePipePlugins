package org.pipepipe.plugins.tedtalks;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.channel.ChannelInfoItem;
import org.schabi.newpipe.extractor.localization.DateWrapper;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;

import javax.annotation.Nullable;

import java.time.OffsetDateTime;

final class TedTalksInfoItems {
    private TedTalksInfoItems() {
    }

    @Nullable
    static StreamInfoItem videoToStreamInfoItem(final JsonObject video, @Nullable final JsonObject extra,
                                                final int serviceId) {
        if (video == null) {
            return null;
        }
        final String slug = TedTalksUtils.stringOrEmpty(video, "slug");
        if (slug.isEmpty()) {
            return null;
        }
        final String url = TedTalksUtils.TALKS_URL + "/" + slug;
        String name = TedTalksUtils.stringOrEmpty(video, "title");
        if (name.isEmpty()) {
            name = "Unknown TED Talk";
        }
        final StreamInfoItem item = new StreamInfoItem(serviceId, url, name, StreamType.VIDEO_STREAM);
        final long duration = TedTalksUtils.longOrDefault(video, "duration",
                TedTalksUtils.longOrDefault(extra, "duration", -1));
        item.setDuration(duration > 0 ? duration : -1);
        item.setViewCount(TedTalksUtils.longOrDefault(video, "viewedCount",
                TedTalksUtils.longOrDefault(extra, "viewedCount", -1)));

        String publishedAt = TedTalksUtils.stringOrEmpty(video, "publishedAt");
        if (publishedAt.isEmpty()) {
            publishedAt = TedTalksUtils.stringOrEmpty(extra, "publishedAt");
        }
        if (!publishedAt.isEmpty()) {
            item.setTextualUploadDate(publishedAt);
            final OffsetDateTime parsed = TedTalksUtils.parseDate(publishedAt);
            if (parsed != null) {
                item.setUploadDate(new DateWrapper(parsed));
            }
        }

        final String thumbnail = extractThumbnailUrl(video, extra);
        if (!thumbnail.isEmpty()) {
            item.setThumbnailUrl(thumbnail);
        }

        final JsonObject speaker = firstSpeaker(video, extra);
        if (speaker == null) {
            final Object speakersObj = video.get("speakers");
            if (speakersObj instanceof String && !((String) speakersObj).trim().isEmpty()) {
                item.setUploaderName(((String) speakersObj).trim());
                item.setUploaderUrl(TedTalksUtils.SPEAKER_URL);
                item.setUploaderAvatarUrl(TedTalksUtils.FALLBACK_AVATAR);
            }
        }
        if (speaker != null) {
            final String speakerName = TedTalksUtils.formatName(
                    TedTalksUtils.stringOrEmpty(speaker, "firstname"),
                    TedTalksUtils.stringOrEmpty(speaker, "lastname"));
            item.setUploaderName(speakerName.isEmpty()
                    ? TedTalksUtils.stringOrEmpty(speaker, "slug") : speakerName);
            item.setUploaderUrl(TedTalksUtils.speakerUrl(speaker));
            item.setUploaderId(TedTalksUtils.stringOrEmpty(speaker, "id"));
            final String photo = TedTalksUtils.stringOrEmpty(speaker, "photoUrl");
            if (!photo.isEmpty()) {
                item.setUploaderAvatarUrl(photo);
            }
        }
        return item;
    }

    @Nullable
    static JsonObject firstSpeaker(@Nullable final JsonObject video, @Nullable final JsonObject extra) {
        JsonObject speakers = TedTalksUtils.objectOrNull(video, "speakers");
        JsonArray nodes = speakers == null ? new JsonArray() : TedTalksUtils.arrayOrEmpty(speakers, "nodes");
        if (nodes.isEmpty()) {
            speakers = TedTalksUtils.objectOrNull(extra, "speakers");
            nodes = speakers == null ? new JsonArray() : TedTalksUtils.arrayOrEmpty(speakers, "nodes");
        }
        if (!nodes.isEmpty() && nodes.get(0) instanceof JsonObject) {
            return (JsonObject) nodes.get(0);
        }

        return null;
    }

    static String extractThumbnailUrl(@Nullable final JsonObject video, @Nullable final JsonObject extra) {
        JsonObject playerDataSource = video == null ? null : video;
        String playerDataStr = TedTalksUtils.stringOrEmpty(playerDataSource, "playerData");
        if (playerDataStr.isEmpty() && extra != null) {
            playerDataStr = TedTalksUtils.stringOrEmpty(extra, "playerData");
        }
        if (!playerDataStr.isEmpty()) {
            final JsonObject playerData = TedTalksUtils.safeJsonParse(playerDataStr);
            final String thumb = TedTalksUtils.stringOrEmpty(playerData, "thumb");
            if (!thumb.isEmpty()) {
                return thumb;
            }
        }

        for (final JsonObject source : java.util.List.of(video == null ? new JsonObject() : video,
                extra == null ? new JsonObject() : extra)) {
            final Object value = source.get("primaryImageSet");
            if (value instanceof JsonArray) {
                final JsonArray images = (JsonArray) value;
                if (!images.isEmpty() && images.get(0) instanceof JsonObject) {
                    final String imageUrl = TedTalksUtils.stringOrEmpty((JsonObject) images.get(0),
                            "url");
                    if (!imageUrl.isEmpty()) {
                        return imageUrl;
                    }
                }
            }
        }
        return "";
    }
}
