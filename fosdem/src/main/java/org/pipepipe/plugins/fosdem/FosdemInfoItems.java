package org.pipepipe.plugins.fosdem;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.localization.DateWrapper;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;

import javax.annotation.Nullable;

import java.time.OffsetDateTime;

final class FosdemInfoItems {
    private FosdemInfoItems() {
    }

    @Nullable
    static StreamInfoItem eventToStreamInfoItem(final JsonObject event, final int serviceId) {
        final String id = FosdemUtils.stringOrEmpty(event, "id");
        final String url = FosdemUtils.stringOrEmpty(event, "url");
        if (id.isEmpty() && url.isEmpty()) {
            return null;
        }
        final String title = FosdemUtils.stringOrEmpty(event, "title").isEmpty()
                ? id : FosdemUtils.stringOrEmpty(event, "title");
        final StreamInfoItem item = new StreamInfoItem(serviceId, url, title + speakerSuffix(event),
                StreamType.VIDEO_STREAM);
        item.setDuration(FosdemUtils.longOrDefault(event, "duration", -1));
        item.setViewCount(0);
        final String thumbnail = FosdemUtils.stringOrEmpty(event, "thumbnailUrl");
        if (!thumbnail.isEmpty()) {
            item.setThumbnailUrl(thumbnail);
        }
        final String publishedAt = FosdemUtils.stringOrEmpty(event, "date");
        if (!publishedAt.isEmpty()) {
            item.setTextualUploadDate(publishedAt);
            final OffsetDateTime parsed = FosdemUtils.parseDate(publishedAt);
            if (parsed != null) {
                item.setUploadDate(new DateWrapper(parsed));
            }
        }

        final long year = FosdemUtils.longOrDefault(event, "year",
                OffsetDateTime.now().getYear());
        item.setUploaderName("FOSDEM " + year);
        item.setUploaderUrl(FosdemUtils.BASE_URL + "/" + year + "/?channel=1");
        item.setShortDescription(FosdemUtils.stringOrEmpty(event, "abstract"));
        return item;
    }

    static String speakerSuffix(@Nullable final JsonObject event) {
        final JsonArray speakers = FosdemUtils.arrayOrEmpty(event, "speakers");
        if (speakers.isEmpty()) {
            return "";
        }
        final StringBuilder names = new StringBuilder();
        for (final Object value : speakers) {
            if (!(value instanceof JsonObject)) {
                continue;
            }
            final String name = FosdemUtils.stringOrEmpty((JsonObject) value, "name");
            if (name.isEmpty()) {
                continue;
            }
            if (names.length() > 0) {
                names.append(", ");
            }
            names.append(name);
        }
        return names.length() == 0 ? "" : " - " + names;
    }
}
