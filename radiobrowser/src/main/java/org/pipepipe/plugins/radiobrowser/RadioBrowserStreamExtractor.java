package org.pipepipe.plugins.radiobrowser;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.MediaFormat;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.linkhandler.LinkHandler;
import org.schabi.newpipe.extractor.stream.AudioStream;
import org.schabi.newpipe.extractor.stream.DeliveryMethod;
import org.schabi.newpipe.extractor.stream.Description;
import org.schabi.newpipe.extractor.stream.Stream;
import org.schabi.newpipe.extractor.stream.StreamExtractor;
import org.schabi.newpipe.extractor.stream.StreamType;
import org.schabi.newpipe.extractor.stream.VideoStream;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.util.List;

public class RadioBrowserStreamExtractor extends StreamExtractor {
    @Nullable
    private JsonObject station;

    public RadioBrowserStreamExtractor(final StreamingService service, final LinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String url = getOriginalUrl();
        final String stationUuid = extractStationUuid(url);
        if (stationUuid == null || stationUuid.isEmpty()) {
            throw new ExtractionException("Invalid station URL format");
        }

        final List<JsonObject> stations = RadioBrowserUtils.getJsonArray(downloader,
                RadioBrowserUtils.apiBaseUrl(downloader) + "/stations/byuuid/" + stationUuid);
        if (stations.isEmpty()) {
            throw new ExtractionException("Station not found: " + stationUuid);
        }
        station = stations.get(0);
    }

    @Nullable
    static String extractStationUuid(@Nullable final String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        final String trimmed = url.trim();
        final String internalPrefix = "radiobrowser://station/";
        if (trimmed.startsWith(internalPrefix)) {
            final String id = trimmed.substring(internalPrefix.length());
            return id.chars().allMatch(c -> Character.isLetterOrDigit(c) || c == '-')
                    ? id : null;
        }
        final String webPrefix = "https://www.radio-browser.info/history/";
        if (trimmed.startsWith(webPrefix)) {
            return trimmed.substring(webPrefix.length());
        }
        final String webPrefixInsecure = "http://www.radio-browser.info/history/";
        if (trimmed.startsWith(webPrefixInsecure)) {
            return trimmed.substring(webPrefixInsecure.length());
        }

        final String altPrefix = "https://radio-browser.info/history/";
        if (trimmed.startsWith(altPrefix)) {
            return trimmed.substring(altPrefix.length());
        }
        return null;
    }

    @Nonnull
    @Override
    public String getName() {
        final String name = RadioBrowserUtils.stringOrEmpty(station, "name");
        return name.isEmpty() ? getIdSafe() : name;
    }

    private String getIdSafe() {
        try {
            return getId();
        } catch (final Exception e) {
            return "";
        }
    }

    @Nonnull
    @Override
    public String getThumbnailUrl() {
        String favicon = RadioBrowserInfoItems.stationFavicon(station);
        if (favicon.isEmpty()) {
            final String countryCode = RadioBrowserUtils.stringOrEmpty(station, "countrycode");
            if (!countryCode.isEmpty()) {
                favicon = RadioBrowserUtils.countryFlagUrl(countryCode, "w640");
            }
        }
        return favicon;
    }

    @Nonnull
    @Override
    public Description getDescription() {
        final String description = RadioBrowserUtils.formatStationDescription(station);
        return description.isEmpty() ? Description.EMPTY_DESCRIPTION
                : new Description(description, Description.HTML);
    }

    @Override
    public long getLength() {
        return 0;
    }

    @Override
    public long getViewCount() {
        return RadioBrowserUtils.longOrDefault(station, "clickcount", -1);
    }

    @Nonnull
    @Override
    public String getUploaderUrl() {
        final String countryCode = RadioBrowserUtils.stringOrEmpty(station, "countrycode");
        return countryCode.isEmpty() ? "" : RadioBrowserUtils.webChannelUrl(countryCode);
    }

    @Nonnull
    @Override
    public String getUploaderName() {
        final String country = RadioBrowserUtils.stringOrEmpty(station, "country");
        return "Radios from " + (country.isEmpty() ? "Unknown" : country);
    }

    @Nonnull
    @Override
    public String getUploaderAvatarUrl() {
        final String countryCode = RadioBrowserUtils.stringOrEmpty(station, "countrycode");
        return countryCode.isEmpty() ? "" : RadioBrowserUtils.countryFlagUrl(countryCode, "w640");
    }

    @Override
    public List<AudioStream> getAudioStreams() {
        return getAudioStreamsInternal();
    }

    private List<AudioStream> getAudioStreamsInternal() {
        if (station == null) {
            return List.of();
        }
        String mediaUrl = RadioBrowserUtils.stringOrEmpty(station, "url_resolved");
        if (mediaUrl.isEmpty()) {
            mediaUrl = RadioBrowserUtils.stringOrEmpty(station, "url");
        }
        if (!RadioBrowserUtils.isHttpUrl(mediaUrl)) {
            return List.of();
        }
        final boolean hls = RadioBrowserUtils.longOrDefault(station, "hls", 0) == 1
                || mediaUrl.toLowerCase(java.util.Locale.ROOT).contains(".m3u8");
        final String codec = RadioBrowserUtils.stringOrEmpty(station, "codec").toLowerCase(
                java.util.Locale.ROOT);
        MediaFormat format = MediaFormat.MP3;
        if (codec.contains("aac") || codec.contains("m4a")) {
            format = MediaFormat.M4A;
        } else if (codec.contains("ogg")) {
            format = MediaFormat.OGG;
        } else if (codec.contains("opus")) {
            format = MediaFormat.OPUS;
        }
        return List.of(new AudioStream.Builder()
                .setId(Stream.ID_UNKNOWN)
                .setContent(mediaUrl, true)
                .setMediaFormat(format)
                .setDeliveryMethod(hls ? DeliveryMethod.HLS : DeliveryMethod.PROGRESSIVE_HTTP)
                .setAverageBitrate((int) RadioBrowserUtils.longOrDefault(station, "bitrate", -1)
                        * 1000)
                .setAudioLocale(RadioBrowserUtils.stringOrEmpty(station, "countrycode"))
                .build());
    }

    @Override
    public List<VideoStream> getVideoStreams() {
        return List.of();
    }

    @Override
    public List<VideoStream> getVideoOnlyStreams() {
        return List.of();
    }

    @Override
    public StreamType getStreamType() {
        return StreamType.AUDIO_LIVE_STREAM;
    }

    @Override
    public boolean isSupportComments() {
        return false;
    }

    @Override
    public boolean isSupportBulletComments() {
        return false;
    }
}
