package org.pipepipe.plugins.nasaplus;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.localization.DateWrapper;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;

import javax.annotation.Nullable;

import java.time.OffsetDateTime;

final class NasaPlusInfoItems {
    private NasaPlusInfoItems() {
    }

    @Nullable
    static StreamInfoItem videoToStreamInfoItem(final JsonObject item, int serviceId) {
        return videoToStreamInfoItem(item, serviceId, false);
    }

    @Nullable
    static StreamInfoItem videoToStreamInfoItem(final JsonObject item, int serviceId,
                                                boolean scheduled) {
        if (item == null) {
            return null;
        }
        final String name = NasaPlusUtils.title(item);
        final String id = NasaPlusUtils.stringOrEmpty(item, "id");
        final String url = scheduled ? NasaPlusUtils.scheduledVideoPageUrl(item)
                : NasaPlusUtils.videoPageUrl(item);
        if (name.isEmpty() && id.isEmpty() && url.isEmpty()) {
            return null;
        }
        final boolean isLive = scheduled && scheduledStatus(item).liveOrPlanned;
        final StreamInfoItem stream = new StreamInfoItem(serviceId, url,
                name.isEmpty() ? id : name, isLive ? StreamType.LIVE_STREAM
                : StreamType.VIDEO_STREAM);
        stream.setDuration(scheduled ? scheduledDuration(item, isLive)
                : NasaPlusUtils.metaNumber(item, "runtime"));
        stream.setViewCount(0);
        final String thumbnail = scheduled ? NasaPlusUtils.scheduledThumbnail(item)
                : NasaPlusUtils.thumbnail(item);
        if (!thumbnail.isEmpty()) {
            stream.setThumbnailUrl(thumbnail);
        }
        stream.setUploaderName("NASA+");
        stream.setUploaderUrl(NasaPlusUtils.BASE_URL);
        stream.setUploaderId("nasa-plus");

        if (scheduled) {
            final long startTime = NasaPlusUtils.metaNumber(item, "first_aired_date");
            if (startTime > 0) {
                final OffsetDateTime parsed = OffsetDateTime.ofInstant(
                        java.time.Instant.ofEpochSecond(startTime), java.time.ZoneOffset.UTC);
                stream.setUploadDate(new DateWrapper(parsed));
                stream.setTextualUploadDate(parsed.toString());
            }
        } else {
            String publishedAt = NasaPlusUtils.stringOrEmpty(item, "date_gmt");
            if (publishedAt.isEmpty()) {
                publishedAt = NasaPlusUtils.stringOrEmpty(item, "date");
            }
            if (!publishedAt.isEmpty()) {
                stream.setTextualUploadDate(publishedAt);
                final OffsetDateTime parsed = NasaPlusUtils.parseDate(publishedAt);
                if (parsed != null) {
                    stream.setUploadDate(new DateWrapper(parsed));
                }
            }
        }
        return stream;
    }

    static long scheduledDuration(final JsonObject item, final boolean isLiveOrPlanned) {
        final long startTime = NasaPlusUtils.metaNumber(item, "first_aired_date");
        final long endTime = NasaPlusUtils.metaNumber(item, "end_aired_date");
        final long eventDuration = startTime > 0 && endTime > 0 ? endTime - startTime : 0;
        return isLiveOrPlanned ? 0 : eventDuration;
    }

    static ScheduledStatus scheduledStatus(final JsonObject item) {
        return scheduledStatus(item, System.currentTimeMillis() / 1000);
    }

    static ScheduledStatus scheduledStatus(final JsonObject item, final long nowSeconds) {
        final long startTime = NasaPlusUtils.metaNumber(item, "first_aired_date");
        final long endTime = NasaPlusUtils.metaNumber(item, "end_aired_date");
        final boolean hasVideoUrl = !NasaPlusUtils.metaString(item, "video-url").isEmpty();
        final boolean isLive = startTime > 0 && nowSeconds >= startTime
                && (endTime == 0 || nowSeconds <= endTime);
        final boolean isUpcoming = startTime > 0 && nowSeconds < startTime;
        final boolean isPast = startTime > 0 && endTime > 0 && nowSeconds > endTime;
        final ScheduledStatus status = new ScheduledStatus();
        status.startTime = startTime;
        status.endTime = endTime;
        status.hasVideoUrl = hasVideoUrl;
        status.isLive = isLive;
        status.isUpcoming = isUpcoming;
        status.isPast = isPast;
        status.liveOrPlanned = isLive || isUpcoming;
        return status;
    }

    static final class ScheduledStatus {
        long startTime;
        long endTime;
        boolean hasVideoUrl;
        boolean isLive;
        boolean isUpcoming;
        boolean isPast;
        boolean liveOrPlanned;
    }
}
