package org.pipepipe.plugins.redbulltv;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.MediaFormat;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.LinkHandler;
import org.schabi.newpipe.extractor.localization.DateWrapper;
import org.schabi.newpipe.extractor.stream.AudioStream;
import org.schabi.newpipe.extractor.stream.DeliveryMethod;
import org.schabi.newpipe.extractor.stream.Description;
import org.schabi.newpipe.extractor.stream.Stream;
import org.schabi.newpipe.extractor.stream.StreamExtractor;
import org.schabi.newpipe.extractor.stream.StreamType;
import org.schabi.newpipe.extractor.stream.SubtitlesStream;
import org.schabi.newpipe.extractor.stream.VideoStream;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RedBullTvStreamExtractor extends StreamExtractor {
    private static final Pattern CONTENT_PATH_PATTERN = Pattern.compile(
            "/([^/]+)/(videos|films|episodes|live-events|events|live|podcast-episodes)/([^/?#]+)",
            Pattern.CASE_INSENSITIVE);

    @Nullable
    private JsonObject item;
    @Nullable
    private JsonObject playerData;
    private boolean audioContent;
    private long duration;
    private OffsetDateTime publishedDate;

    public RedBullTvStreamExtractor(final StreamingService service, final LinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String url = getOriginalUrl();
        final Matcher matcher = CONTENT_PATH_PATTERN.matcher(url);
        if (!matcher.find()) {

            fetchFromPageConfig(downloader, url);
            return;
        }

        final String urlLocale = matcher.group(1);
        final String urlContentType = matcher.group(2).toLowerCase(java.util.Locale.ROOT);
        final String slug = matcher.group(3);
        final String apiLocale = RedBullTvUrls.convertUrlLocaleToApiLocale(urlLocale);

        if ("podcast-episodes".equals(urlContentType)) {
            fetchPodcast(downloader, apiLocale, slug);
            return;
        }

        final String contentType;
        if ("episodes".equals(urlContentType)) {
            contentType = "episode-videos";
        } else if ("videos".equals(urlContentType)) {
            contentType = "videos";
        } else if ("films".equals(urlContentType)) {
            contentType = "films";
        } else if ("live".equals(urlContentType) || "live-events".equals(urlContentType)
                || "events".equals(urlContentType)) {
            contentType = "live-videos";
        } else {
            contentType = "videos";
        }

        final JsonObject queryResponse = RedBullTvUtils.getJson(downloader,
                RedBullTvUtils.API_BASE_URL + "/query/" + apiLocale
                        + "?filter[type]=" + contentType
                        + "&filter[uriSlug]=" + RedBullTvUtils.urlEncode(slug)
                        + "&page[limit]=1&rb3Schema=v1:cardList");
        final JsonArray data = queryResponse.getArray("data");
        if (data == null || data.isEmpty() || !(data.get(0) instanceof JsonObject)) {
            throw new ExtractionException("Content not found for type '" + contentType + "'");
        }
        applyItem(downloader, (JsonObject) data.get(0), contentType);
    }

    private void applyItem(final Downloader downloader, final JsonObject content,
                           final String contentType) throws IOException, ExtractionException {
        item = content;
        final String videoId = RedBullTvUtils.stringOrEmpty(content, "id");
        duration = RedBullTvUtils.longOrDefault(content, "duration", 0);
        publishedDate = RedBullTvInfoItems.publishedDate(content);
        if (videoId.isEmpty()) {
            throw new ExtractionException("Missing video id");
        }

        playerData = RedBullTvUtils.getJson(downloader,
                RedBullTvUtils.PLAYER_API_URL + "?videoId=" + RedBullTvUtils.urlEncode(videoId));
        final String videoUrl = RedBullTvUtils.stringOrEmpty(playerData, "videoUrl");
        if (videoUrl.isEmpty()) {
            throw new ExtractionException("Failed to fetch video sources");
        }
    }

    private void fetchPodcast(final Downloader downloader, final String apiLocale, final String slug)
            throws IOException, ExtractionException {
        audioContent = true;
        final JsonObject queryResponse = RedBullTvUtils.getJson(downloader,
                RedBullTvUtils.API_BASE_URL + "/query/" + apiLocale
                        + "?filter[type]=audio-episodes"
                        + "&filter[uriSlug]=" + RedBullTvUtils.urlEncode(slug)
                        + "&page[limit]=1&rb3Schema=v1:cardList");
        final JsonArray data = queryResponse.getArray("data");
        if (data == null || data.isEmpty() || !(data.get(0) instanceof JsonObject)) {
            throw new ExtractionException("Podcast episode not found");
        }
        item = (JsonObject) data.get(0);
        duration = RedBullTvUtils.longOrDefault(item, "duration", 0);
        publishedDate = RedBullTvInfoItems.publishedDate(item);
        final String audioId = RedBullTvUtils.stringOrEmpty(item, "id");
        playerData = RedBullTvUtils.getJson(downloader,
                RedBullTvUtils.PODCAST_PLAYER_API_URL + "?audioId=" + RedBullTvUtils.urlEncode(audioId));
    }

    private void fetchFromPageConfig(final Downloader downloader, final String url)
            throws IOException, ExtractionException {

        String path = url;
        final int schemeEnd = path.indexOf("://");
        if (schemeEnd >= 0) {
            final int slash = path.indexOf('/', schemeEnd + 3);
            path = slash >= 0 ? path.substring(slash) : "/";
        }
        final JsonObject configResp = RedBullTvUtils.getJson(downloader,
                RedBullTvUtils.BASE_URL + "/v3/config/pages?url=" + RedBullTvUtils.urlEncode(path));
        String endpoint = findPageConfigEndpoint(configResp);
        if (endpoint == null || endpoint.isEmpty()) {
            throw new ExtractionException("No page config endpoint found");
        }
        final String fullEndpoint = RedBullTvUtils.BASE_URL + "/v3/api/graphql/v1" + endpoint
                + "&rb3Schema=v1:cardList";
        final JsonObject feedResp = RedBullTvUtils.getJson(downloader, fullEndpoint);
        final JsonArray data = feedResp.getArray("data");
        if (data == null || data.isEmpty() || !(data.get(0) instanceof JsonObject)) {
            throw new ExtractionException("No content data found");
        }
        JsonObject content = (JsonObject) data.get(0);
        String contentId = RedBullTvUtils.stringOrEmpty(content, "id");
        final JsonObject badge = RedBullTvUtils.objectOrNull(content, "badge");
        final JsonObject badgeReference = RedBullTvUtils.objectOrNull(badge, "reference");
        final String badgeId = RedBullTvUtils.stringOrEmpty(badgeReference, "id");
        if (!badgeId.isEmpty()) {
            contentId = badgeId;
        }
        if (contentId.contains("audio-episodes")) {

            item = content;
            audioContent = true;
            playerData = RedBullTvUtils.getJson(downloader,
                    RedBullTvUtils.PODCAST_PLAYER_API_URL + "?audioId="
                            + RedBullTvUtils.urlEncode(contentId));
        } else {
            applyItem(downloader, content, "videos");
        }
    }

    @Nullable
    private static String findPageConfigEndpoint(final JsonObject configResp) {
        final JsonObject data = RedBullTvUtils.objectOrNull(configResp, "data");
        final JsonArray panels = RedBullTvUtils.arrayOrEmpty(data, "panels");
        for (final Object panelObj : panels) {
            if (!(panelObj instanceof JsonObject)) {
                continue;
            }
            final JsonObject panel = (JsonObject) panelObj;
            final String panelModule = RedBullTvUtils.stringOrEmpty(panel, "panelModule");
            final JsonObject config = RedBullTvUtils.objectOrNull(panel, "config");
            final String endpoint = RedBullTvUtils.stringOrEmpty(config, "endpoint");
            if ("rbgemc-rb3/page-config/page-config-panel".equals(panelModule)
                    && !endpoint.isEmpty()) {
                return endpoint;
            }
        }
        for (final Object panelObj : panels) {
            if (!(panelObj instanceof JsonObject)) {
                continue;
            }
            final JsonObject panel = (JsonObject) panelObj;
            final JsonObject config = RedBullTvUtils.objectOrNull(panel, "config");
            final String endpoint = RedBullTvUtils.stringOrEmpty(config, "endpoint");
            if (!endpoint.isEmpty()
                    && (endpoint.contains("/feed/") || endpoint.contains("/content/"))) {
                return endpoint;
            }
        }
        return null;
    }

    @Nonnull
    @Override
    public String getName() {
        return RedBullTvInfoItems.title(item);
    }

    @Nonnull
    @Override
    public String getThumbnailUrl() {
        return RedBullTvUtils.extractImage(item);
    }

    @Nonnull
    @Override
    public Description getDescription() {
        final String description = RedBullTvInfoItems.description(item);
        return description.isEmpty() ? Description.EMPTY_DESCRIPTION
                : new Description(description, Description.HTML);
    }

    @Override
    public long getLength() {
        return duration;
    }

    @Override
    public long getViewCount() {
        return -1;
    }

    @Nullable
    @Override
    public String getTextualUploadDate() {
        return publishedDate == null ? null : publishedDate.toString();
    }

    @Nullable
    @Override
    public DateWrapper getUploadDate() {
        return publishedDate == null ? null : new DateWrapper(publishedDate);
    }

    @Nonnull
    @Override
    public String getUploaderUrl() {
        return RedBullTvUtils.BASE_URL;
    }

    @Nonnull
    @Override
    public String getUploaderName() {
        return audioContent ? "Red Bull Podcasts" : "Red Bull TV";
    }

    @Override
    public List<AudioStream> getAudioStreams() {
        if (!audioContent || playerData == null) {
            return List.of();
        }
        final String audioUrl = RedBullTvUtils.stringOrEmpty(playerData, "audioUrl");
        if (!RedBullTvUtils.isHttpUrl(audioUrl)) {
            return List.of();
        }
        return List.of(new AudioStream.Builder()
                .setId(Stream.ID_UNKNOWN)
                .setContent(audioUrl, true)
                .setMediaFormat(MediaFormat.MP3)
                .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
                .setAverageBitrate(AudioStream.UNKNOWN_BITRATE)
                .build());
    }

    @Override
    public List<VideoStream> getVideoStreams() {
        if (audioContent || playerData == null) {
            return List.of();
        }
        final String videoUrl = RedBullTvUtils.stringOrEmpty(playerData, "videoUrl");
        if (!RedBullTvUtils.isHttpUrl(videoUrl)) {
            return List.of();
        }
        return List.of(new VideoStream.Builder()
                .setId(Stream.ID_UNKNOWN)
                .setContent(videoUrl, true)
                .setMediaFormat(MediaFormat.MPEG_4)
                .setDeliveryMethod(DeliveryMethod.HLS)
                .setIsVideoOnly(false)
                .setResolution(VideoStream.RESOLUTION_UNKNOWN)
                .build());
    }

    @Override
    public List<VideoStream> getVideoOnlyStreams() {
        return List.of();
    }

    @Nonnull
    @Override
    public List<SubtitlesStream> getSubtitlesDefault() {
        final List<SubtitlesStream> subtitles = new ArrayList<>();
        if (playerData == null || audioContent) {
            return subtitles;
        }
        final String assetId = RedBullTvUtils.stringOrEmpty(playerData, "assetId");
        final JsonObject languages = RedBullTvUtils.objectOrNull(playerData,
                "availableSubtitleLanguages");
        if (assetId.isEmpty() || languages == null) {
            return subtitles;
        }
        for (final Map.Entry<String, Object> entry : languages.entrySet()) {
            final String locale = entry.getKey();
            final String vttUrl = "https://play.redbull.com/vtt/v1/rbtv/" + assetId
                    + "/vod/fmp4/" + locale + "/0/1/CC.vtt"
                    + "?category=personal_computer&os_family=http&device_group=group_3";
            subtitles.add(new SubtitlesStream.Builder()
                    .setId(locale)
                    .setContent(vttUrl, true)
                    .setMediaFormat(MediaFormat.VTT)
                    .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
                    .setLanguageCode(locale)
                    .setAutoGenerated(false)
                    .build());
        }
        return subtitles;
    }

    @Override
    public StreamType getStreamType() {
        return audioContent ? StreamType.AUDIO_STREAM : StreamType.VIDEO_STREAM;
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
