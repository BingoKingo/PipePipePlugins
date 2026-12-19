package io.github.bingokingo.streetvoice;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

final class StreetVoiceSongInfoItems {
    private StreetVoiceSongInfoItems() {
    }

    @Nullable
    static StreamInfoItem fromJson(@Nonnull final JsonObject song, final int serviceId) {
        final String url = StreetVoiceUtils.canonicalSongUrl(song);
        final String name = StreetVoiceUtils.stringOrEmpty(song, "name").trim();
        if (url.isEmpty() || name.isEmpty()) {
            return null;
        }
        final StreamInfoItem item = new StreamInfoItem(
                serviceId,
                url,
                name,
                StreamType.AUDIO_STREAM);
        item.setThumbnailUrl(StreetVoiceUtils.stringOrEmpty(song, "image").trim());
        item.setDuration(StreetVoiceUtils.longOrDefault(song, "length", -1L));
        item.setUploaderName(StreetVoiceUtils.uploaderName(song));
        item.setUploaderUrl(StreetVoiceUtils.uploaderUrl(song));
        item.setUploaderAvatarUrl(StreetVoiceUtils.uploaderAvatarUrl(song));
        item.setUploaderId(StreetVoiceUtils.uploaderId(song));
        item.setViewCount(StreetVoiceUtils.longOrDefault(song, "plays_count", -1L));
        item.setShortDescription(StreetVoiceUtils.stringOrEmpty(song, "synopsis").trim());

        final String createdAt = StreetVoiceUtils.stringOrEmpty(song, "created_at").trim();
        final String uploadDate = !createdAt.isEmpty()
                ? createdAt : StreetVoiceUtils.stringOrEmpty(song, "publish_at").trim();
        if (!uploadDate.isEmpty()) {
            item.setTextualUploadDate(uploadDate);
            item.setUploadDate(StreetVoiceUtils.parseDate(uploadDate));
        }
        return item;
    }
}
