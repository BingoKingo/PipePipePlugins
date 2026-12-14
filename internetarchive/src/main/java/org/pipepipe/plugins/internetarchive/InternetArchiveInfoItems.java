package org.pipepipe.plugins.internetarchive;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.localization.DateWrapper;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;

import javax.annotation.Nullable;

import java.time.OffsetDateTime;

final class InternetArchiveInfoItems {
    private InternetArchiveInfoItems() {
    }

    @Nullable
    static StreamInfoItem toStreamInfoItem(final JsonObject item, final int serviceId,
                                           @Nullable final String uploaderName) {
        final String id = InternetArchiveUtils.identifier(item);
        if (id.isEmpty()) {
            return null;
        }
        String name = InternetArchiveUtils.title(item);
        if (name.isEmpty()) {
            name = id;
        }
        final String url = InternetArchiveUtils.DETAILS_URL + "/" + id;

        final String mediatype = InternetArchiveUtils.metadataString(item, "mediatype").toLowerCase(
                java.util.Locale.ROOT);
        final boolean isAudio = "audio".equals(mediatype) || "etree".equals(mediatype);
        final StreamInfoItem stream = new StreamInfoItem(serviceId, url, name,
                isAudio ? StreamType.AUDIO_STREAM : StreamType.VIDEO_STREAM);
        stream.setDuration(extractDuration(item));
        stream.setViewCount(InternetArchiveUtils.longOrDefault(item, "downloads",
                InternetArchiveUtils.longOrDefault(item, "downloads".toLowerCase(), -1)));
        stream.setThumbnailUrl(InternetArchiveUtils.BASE_URL + "/services/img/"
                + InternetArchiveUtils.urlEncode(id));
        stream.setShortDescription(InternetArchiveUtils.description(item));
        stream.setUploaderName(uploaderName == null || uploaderName.isEmpty()
                ? InternetArchiveUtils.creator(item) : uploaderName);
        stream.setUploaderUrl("");
        stream.setUploaderId(stream.getUploaderName());
        stream.setUploaderAvatarUrl(InternetArchiveUtils.BASE_URL + "/services/img/@"
                + InternetArchiveUtils.urlEncode(stream.getUploaderName()));

        String publishedAt = InternetArchiveUtils.metadataString(item, "addeddate");
        if (publishedAt.isEmpty()) {
            publishedAt = InternetArchiveUtils.metadataString(item, "publicdate");
        }
        if (publishedAt.isEmpty()) {
            publishedAt = InternetArchiveUtils.metadataString(item, "date");
        }
        if (!publishedAt.isEmpty()) {
            stream.setTextualUploadDate(publishedAt);
            final OffsetDateTime parsed = InternetArchiveUtils.parseDate(publishedAt);
            if (parsed != null) {
                stream.setUploadDate(new DateWrapper(parsed));
            }
        }
        return stream;
    }

    static long extractDuration(@Nullable final JsonObject itemInfo) {
        String raw = InternetArchiveUtils.metadataString(itemInfo, "runtime");
        if (raw.isEmpty()) {
            raw = InternetArchiveUtils.metadataString(itemInfo, "duration");
        }
        return InternetArchiveUtils.parseDuration(raw);
    }
}
