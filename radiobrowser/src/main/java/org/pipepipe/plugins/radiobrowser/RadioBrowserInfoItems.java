package org.pipepipe.plugins.radiobrowser;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.channel.ChannelInfoItem;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;

import javax.annotation.Nullable;

final class RadioBrowserInfoItems {
    private RadioBrowserInfoItems() {
    }

    @Nullable
    static StreamInfoItem stationToStreamInfoItem(final JsonObject station, int serviceId) {
        final String uuid = RadioBrowserUtils.stringOrEmpty(station, "stationuuid");
        if (uuid.isEmpty()) {
            return null;
        }
        final String name = RadioBrowserUtils.stringOrEmpty(station, "name");
        final StreamInfoItem item = new StreamInfoItem(serviceId, RadioBrowserUtils.stationUrl(uuid),
                name.isEmpty() ? uuid : name, StreamType.AUDIO_LIVE_STREAM);
        item.setDuration(-1);
        item.setViewCount(RadioBrowserUtils.longOrDefault(station, "clickcount", -1));

        String thumbnail = stationFavicon(station);
        if (thumbnail.isEmpty()) {
            final String countryCode = RadioBrowserUtils.stringOrEmpty(station, "countrycode");
            if (!countryCode.isEmpty()) {
                thumbnail = RadioBrowserUtils.countryFlagUrl(countryCode, "w640");
            }
        }
        if (!thumbnail.isEmpty()) {
            item.setThumbnailUrl(thumbnail);
        }
        item.setUploaderName("Radios from " + (RadioBrowserUtils.stringOrEmpty(station, "country")
                .isEmpty() ? "Unknown" : RadioBrowserUtils.stringOrEmpty(station, "country")));
        final String countryCode = RadioBrowserUtils.stringOrEmpty(station, "countrycode");
        if (!countryCode.isEmpty()) {
            item.setUploaderUrl(RadioBrowserUtils.webChannelUrl(countryCode));
            item.setUploaderId(countryCode);
            final String avatar = RadioBrowserUtils.countryFlagUrl(countryCode, "w640");
            if (!avatar.isEmpty()) {
                item.setUploaderAvatarUrl(avatar);
            }
        }
        item.setShortDescription(RadioBrowserUtils.formatStationDescription(station));
        return item;
    }

    static String stationFavicon(@Nullable final JsonObject station) {
        return RadioBrowserUtils.stringOrEmpty(station, "favicon");
    }

    @Nullable
    static ChannelInfoItem countryToChannelInfoItem(final JsonObject country, int serviceId) {
        final String iso = RadioBrowserUtils.stringOrEmpty(country, "iso_3166_1");
        if (iso.isEmpty()) {
            return null;
        }
        final String countryName = RadioBrowserUtils.stringOrEmpty(country, "name");
        final ChannelInfoItem item = new ChannelInfoItem(serviceId, RadioBrowserUtils.webChannelUrl(iso),
                "Radios from " + (countryName.isEmpty() ? "Unknown" : countryName));
        item.setDescription("Radio stations from " + (countryName.isEmpty() ? iso : countryName));
        item.setThumbnailUrl(RadioBrowserUtils.countryFlagUrl(iso, "w320"));
        item.setSubscriberCount(0);
        item.setUploaderId(iso);
        return item;
    }
}
