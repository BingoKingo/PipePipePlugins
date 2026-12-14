package org.pipepipe.plugins.redbulltv;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.localization.DateWrapper;
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;

import javax.annotation.Nullable;

import java.time.OffsetDateTime;

final class RedBullTvInfoItems {
    private RedBullTvInfoItems() {
    }

    static String urlFromItem(final JsonObject item) {
        final String type = RedBullTvUtils.stringOrEmpty(item, "type");
        final String id = RedBullTvUtils.stringOrEmpty(item, "id");
        String uriSlug = "";
        final JsonObject reference = RedBullTvUtils.objectOrNull(item, "reference");
        if (reference != null) {
            uriSlug = RedBullTvUtils.stringOrEmpty(reference, "uriSlug");
        }
        return RedBullTvUrls.videoUrl(item, uriSlug, type, id);
    }

    static String title(@Nullable final JsonObject item) {
        final String contentTitle = RedBullTvUtils.stringOrEmpty(
                RedBullTvUtils.objectOrNull(item, "content"), "title");
        if (!contentTitle.isEmpty()) {
            return contentTitle;
        }
        final String title = RedBullTvUtils.stringOrEmpty(item, "title");
        return title.isEmpty() ? "Unknown Title" : title;
    }

    static String description(@Nullable final JsonObject item) {
        final JsonObject content = RedBullTvUtils.objectOrNull(item, "content");
        final String standfirst = RedBullTvUtils.stringOrEmpty(content, "standfirst");
        if (!standfirst.isEmpty()) {
            return standfirst;
        }
        final String subHeading = RedBullTvUtils.stringOrEmpty(content, "subHeading");
        if (!subHeading.isEmpty()) {
            return subHeading;
        }
        return RedBullTvUtils.stringOrEmpty(content, "description");
    }

    static OffsetDateTime publishedDate(@Nullable final JsonObject item) {
        if (item == null) {
            return null;
        }
        final JsonObject event = RedBullTvUtils.objectOrNull(item, "event");
        final String eventStart = RedBullTvUtils.stringOrEmpty(event, "startDate");
        if (!eventStart.isEmpty()) {
            final OffsetDateTime parsed = RedBullTvUtils.parseDate(eventStart);
            if (parsed != null) {
                return parsed;
            }
        }
        final String startDate = RedBullTvUtils.stringOrEmpty(item, "startDate");
        if (!startDate.isEmpty()) {
            final OffsetDateTime parsed = RedBullTvUtils.parseDate(startDate);
            if (parsed != null) {
                return parsed;
            }
        }
        final JsonObject content = RedBullTvUtils.objectOrNull(item, "content");
        final String publishedDate = RedBullTvUtils.stringOrEmpty(content, "publishedDate");
        return publishedDate.isEmpty() ? null : RedBullTvUtils.parseDate(publishedDate);
    }

    @Nullable
    static StreamInfoItem toStreamInfoItem(final JsonObject item, final int serviceId,
                                           final String url) {
        final String id = RedBullTvUtils.stringOrEmpty(item, "id");
        if (id.isEmpty() && url.isEmpty()) {
            return null;
        }
        final String name = title(item);
        final boolean isLive = id.contains("live-videos")
                || "live-videos".equals(RedBullTvUtils.stringOrEmpty(item, "type"))
                || "live".equals(RedBullTvUtils.stringOrEmpty(item, "type"));
        final boolean isAudio = id.contains("audio-episodes")
                || "audioEpisode".equals(RedBullTvUtils.stringOrEmpty(item, "type"));
        final StreamInfoItem stream = new StreamInfoItem(serviceId,
                url.isEmpty() ? id : url, name,
                isAudio ? StreamType.AUDIO_STREAM : isLive ? StreamType.LIVE_STREAM
                        : StreamType.VIDEO_STREAM);
        stream.setThumbnailUrl(RedBullTvUtils.extractImage(item));
        stream.setDuration(RedBullTvUtils.longOrDefault(item, "duration", -1));
        stream.setUploaderName("Red Bull TV");
        stream.setUploaderUrl(RedBullTvUtils.BASE_URL);
        final OffsetDateTime date = publishedDate(item);
        if (date != null) {
            stream.setUploadDate(new DateWrapper(date));
            stream.setTextualUploadDate(date.toString());
        }
        stream.setShortDescription(description(item));
        return stream;
    }

    @Nullable
    static PlaylistInfoItem toPlaylistInfoItem(final JsonObject item, final int serviceId,
                                               final String url) {
        final String id = RedBullTvUtils.stringOrEmpty(item, "id");
        if (id.isEmpty()) {
            return null;
        }
        final PlaylistInfoItem playlist = new PlaylistInfoItem(serviceId,
                url.isEmpty() ? id : url, title(item));
        playlist.setThumbnailUrl(RedBullTvUtils.extractImage(item));
        playlist.setUploaderName("Red Bull TV");
        playlist.setUploaderUrl(RedBullTvUtils.BASE_URL);
        playlist.setStreamCount(RedBullTvUtils.longOrDefault(item, "nrOfEpisodes", -1));
        return playlist;
    }
}
