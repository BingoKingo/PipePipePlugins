package org.pipepipe.plugins.crunchyroll;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.localization.DateWrapper;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;

import javax.annotation.Nullable;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

final class CrunchyrollInfoItems {
    private CrunchyrollInfoItems() {
    }

    @Nullable
    static StreamInfoItem episodeToStreamInfoItem(final JsonObject episode, final int serviceId) {
        final String id = CrunchyrollUtils.stringOrEmpty(episode, "id");
        if (id.isEmpty()) {
            return null;
        }
        JsonObject metadata = CrunchyrollUtils.objectOrNull(episode, "episode_metadata");
        if (metadata == null) {
            metadata = episode;
        }

        final String slugTitle = CrunchyrollUtils.stringOrEmpty(episode, "slug_title");
        final String url = CrunchyrollUtils.episodeUrl(id, slugTitle);

        final long seasonNumber = CrunchyrollUtils.longOrDefault(metadata, "season_number", -1);
        final long episodeNumber = CrunchyrollUtils.longOrDefault(metadata, "episode_number", -1);
        final String title = CrunchyrollUtils.stringOrEmpty(episode, "title");
        final String audioLocale = CrunchyrollUtils.stringOrEmpty(metadata, "audio_locale");

        final StringBuilder name = new StringBuilder();
        if (seasonNumber > 0) {
            name.append('S').append(seasonNumber);
            if (episodeNumber > 0) {
                name.append('E').append(episodeNumber);
            }
            name.append(' ');
        }
        if (!audioLocale.isEmpty()) {
            name.append('[').append(audioLocale.toUpperCase(java.util.Locale.ROOT)).append("] ");
        }
        name.append(title.isEmpty() ? id : title);

        final StreamInfoItem item = new StreamInfoItem(serviceId, url, name.toString(),
                StreamType.VIDEO_STREAM);

        final long durationMs = CrunchyrollUtils.longOrDefault(metadata, "duration_ms", -1);
        item.setDuration(durationMs > 0 ? durationMs / 1000 : -1);

        final String seriesId = CrunchyrollUtils.stringOrEmpty(metadata, "series_id");
        final String seriesTitle = CrunchyrollUtils.stringOrEmpty(metadata, "series_title");
        final String seriesSlugTitle = CrunchyrollUtils.stringOrEmpty(metadata, "series_slug_title");
        item.setUploaderName(seriesTitle);
        if (!seriesId.isEmpty()) {
            item.setUploaderUrl(CrunchyrollUtils.seriesUrl(seriesId, seriesSlugTitle));
            item.setUploaderId(seriesId);
        }

        final String thumbnail = CrunchyrollUtils.imageUrl(
                CrunchyrollUtils.objectOrNull(episode, "images"), "thumbnail");
        if (!thumbnail.isEmpty()) {
            item.setThumbnailUrl(thumbnail);
        }

        final String uploadDate = CrunchyrollUtils.stringOrEmpty(metadata, "upload_date");
        if (!uploadDate.isEmpty()) {
            item.setTextualUploadDate(uploadDate);
            final OffsetDateTime parsed = CrunchyrollUtils.parseDate(uploadDate);
            if (parsed != null) {
                item.setUploadDate(new DateWrapper(parsed));
            }
        }
        return item;
    }

    static List<StreamInfoItem> episodesToStreamInfoItems(final List<JsonObject> episodes,
                                                          final int serviceId) {
        final List<StreamInfoItem> items = new ArrayList<>();
        for (final JsonObject episode : episodes) {
            final StreamInfoItem item = episodeToStreamInfoItem(episode, serviceId);
            if (item != null) {
                items.add(item);
            }
        }
        return items;
    }
}
