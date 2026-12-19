package io.github.bingokingo.streetvoice;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.MediaFormat;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.AntiBotException;
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.LinkHandler;
import org.schabi.newpipe.extractor.localization.DateWrapper;
import org.schabi.newpipe.extractor.stream.AudioStream;
import org.schabi.newpipe.extractor.stream.DeliveryMethod;
import org.schabi.newpipe.extractor.stream.Description;
import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.InfoItemsCollector;
import org.schabi.newpipe.extractor.stream.StreamExtractor;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamInfoItemExtractor;
import org.schabi.newpipe.extractor.stream.StreamInfoItemsCollector;
import org.schabi.newpipe.extractor.stream.StreamType;
import org.schabi.newpipe.extractor.stream.VideoStream;
import org.schabi.newpipe.extractor.utils.JsonUtils;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class StreetVoiceStreamExtractor extends StreamExtractor {
    private static final Pattern BITRATE_PATTERN = Pattern.compile("\\.mp3\\.(\\d+)k");
    private static final String SONG_FIELDS =
            "album,comments_count,created_at,description,id,image,intro,length,likes_count,"
                    + "lyrics,name,nickname,plays_count,profile,publish_at,"
                    + "share_count,synopsis,user,username";

    private JsonObject song = new JsonObject();
    private List<AudioStream> audioStreams = List.of();

    public StreetVoiceStreamExtractor(final StreamingService service,
                                      final LinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String songId = getId();
        if (!songId.matches("\\d+")) {
            throw new ParsingException("Invalid StreetVoice song id: " + songId);
        }

        final String songApi = StreetVoiceUtils.API_URL + "/song/" + songId + "/";
        final String metadataUrl = songApi + "?fields=" + SONG_FIELDS;
        final Response response = downloader.get(metadataUrl, Map.of(), getExtractorLocalization());
        checkSuccessfulResponse(response, songId);

        final JsonObject body = JsonUtils.toJsonObject(response.responseBody());
        final String bodyError = StreetVoiceUtils.bodyErrorMessage(body);
        if (bodyError != null) {
            throw new ContentNotAvailableException("StreetVoice song " + songId + ": " + bodyError);
        }
        song = body;

        final Set<String> streamUrls = new LinkedHashSet<>();
        final List<AudioStream> streams = new ArrayList<>();
        addStream(downloader, songApi + "hls/file/", "hls", DeliveryMethod.HLS, streams,
                streamUrls);
        addStream(downloader, songApi + "file/", "http", DeliveryMethod.PROGRESSIVE_HTTP,
                streams, streamUrls);
        addStream(downloader, songApi + "file/original/", "original",
                DeliveryMethod.PROGRESSIVE_HTTP, streams, streamUrls);
        audioStreams = List.copyOf(streams);
    }

    @Nonnull
    @Override
    public String getName() throws ParsingException {
        final String name = StreetVoiceUtils.stringOrEmpty(song, "name").trim();
        if (!name.isEmpty()) {
            return name;
        }
        try {
            return getId();
        } catch (final ParsingException e) {
            return "";
        }
    }

    @Nonnull
    @Override
    public String getThumbnailUrl() {
        return StreetVoiceUtils.stringOrEmpty(song, "image").trim();
    }

    @Nonnull
    @Override
    public Description getDescription() {
        final String synopsis = firstNonEmpty(
                StreetVoiceUtils.stringOrEmpty(song, "synopsis"),
                StreetVoiceUtils.stringOrEmpty(song, "description"),
                StreetVoiceUtils.stringOrEmpty(song, "intro")).trim();
        final String lyricsText = StreetVoiceUtils.stringOrEmpty(song, "lyrics").trim();
        final StringBuilder builder = new StringBuilder();
        if (!synopsis.isEmpty()) {
            builder.append(synopsis);
        }
        if (!lyricsText.isEmpty()) {
            if (builder.length() > 0) {
                builder.append("\n\n");
            }
            builder.append("歌詞\n").append(lyricsText);
        }
        if (builder.length() == 0) {
            return Description.EMPTY_DESCRIPTION;
        }
        return new Description(builder.toString(), Description.PLAIN_TEXT);
    }

    private static String firstNonEmpty(final String... values) {
        for (final String value : values) {
            if (value != null && !value.trim().isEmpty()) {
                return value;
            }
        }
        return "";
    }

    @Override
    public long getLength() {
        return Math.max(0L, StreetVoiceUtils.longOrDefault(song, "length", 0L));
    }

    @Override
    public long getViewCount() {
        return StreetVoiceUtils.longOrDefault(song, "plays_count", -1L);
    }

    @Override
    public long getLikeCount() {
        return StreetVoiceUtils.longOrDefault(song, "likes_count", -1L);
    }

    @Override
    public long getDislikeCount() {
        return -1L;
    }

    @Nullable
    @Override
    public String getTextualUploadDate() {
        return uploadDateText();
    }

    @Nullable
    @Override
    public DateWrapper getUploadDate() {
        return StreetVoiceUtils.parseDate(uploadDateText());
    }

    @Nonnull
    @Override
    public String getUploaderName() {
        return StreetVoiceUtils.uploaderName(song);
    }

    @Nonnull
    @Override
    public String getUploaderUrl() {
        return StreetVoiceUtils.uploaderUrl(song);
    }

    @Nonnull
    @Override
    public String getUploaderAvatarUrl() {
        return StreetVoiceUtils.uploaderAvatarUrl(song);
    }

    @Override
    public List<AudioStream> getAudioStreams() {
        assertPageFetched();
        return audioStreams;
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
        return StreamType.AUDIO_STREAM;
    }

    @Override
    public boolean isSupportComments() {
        return true;
    }

    @Override
    public boolean isSupportRelatedItems() {
        return true;
    }

    @Override
    public InfoItemsCollector<? extends InfoItem, ? extends org.schabi.newpipe.extractor.InfoItemExtractor>
    getRelatedItems() {
        try {
            final String songId = getId();
            final String radioUrl = StreetVoiceUtils.BASE_URL
                    + "/api/v5/radio_song_ids/?song_id="
                    + StreetVoiceUtils.encodeQuery(songId);
            final Response radioResponse = getDownloader().get(radioUrl, Map.of(),
                    getExtractorLocalization());
            if (radioResponse == null || !isSuccessful(radioResponse.responseCode())) {
                return null;
            }
            final JsonObject radioBody = JsonUtils.toJsonObject(radioResponse.responseBody());
            final JsonArray songIds = radioBody.getArray("song_ids");
            if (songIds == null || songIds.isEmpty()) {
                return null;
            }
            final List<String> nextIds = new ArrayList<>();
            for (final Object value : songIds) {
                if (nextIds.size() >= 10) {
                    break;
                }
                if (value instanceof Number && ((Number) value).longValue() > 0) {
                    nextIds.add(String.valueOf(((Number) value).longValue()));
                } else if (value instanceof String && !((String) value).trim().isEmpty()) {
                    nextIds.add(((String) value).trim());
                }
            }
            if (nextIds.isEmpty()) {
                return null;
            }
            final String listUrl = StreetVoiceUtils.BASE_URL + "/api/v5/song/?offset=0&song_ids="
                    + StreetVoiceUtils.encodeQuery(String.join(",", nextIds))
                    + "&limit=" + nextIds.size();
            final Response listResponse = getDownloader().get(listUrl, Map.of(),
                    getExtractorLocalization());
            if (listResponse == null || !isSuccessful(listResponse.responseCode())) {
                return null;
            }
            final JsonObject listBody = JsonUtils.toJsonObject(listResponse.responseBody());
            final JsonArray results = listBody.getArray("results");
            if (results == null) {
                return null;
            }
            final java.util.Map<String, JsonObject> byId = new java.util.HashMap<>();
            for (final Object value : results) {
                if (value instanceof JsonObject) {
                    final JsonObject songObj = (JsonObject) value;
                    byId.put(String.valueOf(StreetVoiceUtils.longOrDefault(songObj, "id", -1L)),
                            songObj);
                }
            }
            final StreamInfoItemsCollector collector = new StreamInfoItemsCollector(getServiceId());
            for (final String nextId : nextIds) {
                final JsonObject songObj = byId.get(nextId);
                if (songObj == null) {
                    continue;
                }
                final StreamInfoItem item = StreetVoiceSongInfoItems.fromJson(songObj,
                        getServiceId());
                if (item != null) {
                    collector.commit(new SongInfoItemExtractor(item));
                }
            }
            return collector;
        } catch (final Exception ignored) {
            return null;
        }
    }

    private static final class SongInfoItemExtractor implements StreamInfoItemExtractor {
        private final StreamInfoItem item;

        private SongInfoItemExtractor(final StreamInfoItem item) {
            this.item = item;
        }

        @Override
        public String getName() {
            return item.getName();
        }

        @Override
        public String getUrl() {
            return item.getUrl();
        }

        @Override
        public String getThumbnailUrl() {
            final String thumb = item.getThumbnailUrl();
            return thumb == null ? "" : thumb;
        }

        @Override
        public StreamType getStreamType() {
            return item.getStreamType();
        }

        @Override
        public long getDuration() {
            return item.getDuration();
        }

        @Override
        public long getViewCount() {
            return item.getViewCount();
        }

        @Nonnull
        @Override
        public String getUploaderName() {
            final String name = item.getUploaderName();
            return name == null ? "" : name;
        }

        @Nullable
        @Override
        public String getUploaderId() {
            return item.getUploaderId();
        }

        @Override
        public String getUploaderUrl() {
            final String url = item.getUploaderUrl();
            return url == null ? "" : url;
        }

        @Nullable
        @Override
        public String getUploaderAvatarUrl() {
            return item.getUploaderAvatarUrl();
        }

        @Override
        public boolean isUploaderVerified() {
            return item.isUploaderVerified();
        }

        @Nullable
        @Override
        public String getTextualUploadDate() {
            return item.getTextualUploadDate();
        }

        @Nullable
        @Override
        public DateWrapper getUploadDate() {
            return item.getUploadDate();
        }

        @Nullable
        @Override
        public String getShortDescription() {
            return item.getShortDescription();
        }

        @Override
        public boolean isRoundPlayStream() {
            return item.isRoundPlayStream();
        }
    }

    private void addStream(@Nonnull final Downloader downloader,
                           final String endpoint,
                           final String formatId,
                           final DeliveryMethod deliveryMethod,
                           final List<AudioStream> streams,
                           final Set<String> streamUrls) throws AntiBotException {
        try {
            final Response response = downloader.post(endpoint, Map.of(), new byte[0]);
            if (response == null || !isSuccessful(response.responseCode())) {
                return;
            }
            final JsonObject body = JsonUtils.toJsonObject(response.responseBody());
            if (StreetVoiceUtils.bodyErrorMessage(body) != null) {
                return;
            }
            final String fileUrl = StreetVoiceUtils.stringOrEmpty(body, "file").trim();
            if (!StreetVoiceUtils.isHttpUrl(fileUrl) || !streamUrls.add(fileUrl)) {
                return;
            }
            streams.add(new AudioStream.Builder()
                    .setId(formatId)
                    .setContent(fileUrl, true)
                    .setMediaFormat(MediaFormat.MP3)
                    .setDeliveryMethod(deliveryMethod)
                    .setAverageBitrate(extractMp3Kbps(fileUrl))
                    .build());
        } catch (final AntiBotException e) {
            throw e;
        } catch (final IOException | ExtractionException e) {
            return;
        }
    }

    private static void checkSuccessfulResponse(@Nullable final Response response,
                                                final String songId) throws ExtractionException {
        if (response == null) {
            throw new ContentNotAvailableException("StreetVoice song " + songId
                    + ": empty HTTP response");
        }
        if (!isSuccessful(response.responseCode())) {
            final String body = response.responseBody();
            String detail = "";
            try {
                detail = StreetVoiceUtils.bodyErrorMessage(JsonUtils.toJsonObject(body));
                if (detail == null) {
                    detail = "";
                } else {
                    detail = ": " + detail;
                }
            } catch (final ParsingException e) {
                detail = "";
            }
            throw new ContentNotAvailableException("StreetVoice song " + songId
                    + ": HTTP " + response.responseCode() + detail);
        }
    }

    private static boolean isSuccessful(final int responseCode) {
        return responseCode >= 200 && responseCode < 300;
    }

    private static int extractMp3Kbps(final String url) {
        final Matcher matcher = BITRATE_PATTERN.matcher(url);
        if (!matcher.find()) {
            return AudioStream.UNKNOWN_BITRATE;
        }
        try {
            return Integer.parseInt(matcher.group(1));
        } catch (final NumberFormatException e) {
            return AudioStream.UNKNOWN_BITRATE;
        }
    }

    @Nullable
    private String uploadDateText() {
        final String createdAt = StreetVoiceUtils.stringOrEmpty(song, "created_at").trim();
        if (!createdAt.isEmpty()) {
            return createdAt;
        }
        final String publishAt = StreetVoiceUtils.stringOrEmpty(song, "publish_at").trim();
        return publishAt.isEmpty() ? null : publishAt;
    }
}
