package org.pipepipe.plugins.nebula;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.MediaFormat;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.linkhandler.LinkHandler;
import org.schabi.newpipe.extractor.localization.DateWrapper;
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
import java.time.OffsetDateTime;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class NebulaStreamExtractor extends StreamExtractor {
    private static final Pattern CONTENT_REGEX = Pattern.compile(
            "^https://nebula\\.tv/videos/([a-zA-Z0-9-_]+)/?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern EPISODE_REGEX = Pattern.compile(
            "^https://nebula\\.tv/([a-zA-Z0-9-_]+/[a-zA-Z0-9-_]+)/?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern CLASS_LESSON_REGEX = Pattern.compile(
            "^https://nebula\\.tv/([a-zA-Z0-9-_]+/[0-9]+)$", Pattern.CASE_INSENSITIVE);

    @Nullable
    private JsonObject content;
    @Nullable
    private String manifestUrl;
    @Nullable
    private String audioUrl;

    public NebulaStreamExtractor(final StreamingService service, final LinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String url = getOriginalUrl() == null ? getUrl() : getOriginalUrl();
        final String contentUrl = resolveContentUrl(url);
        if (contentUrl == null) {
            throw new ExtractionException("Unsupported Nebula content URL: " + url);
        }
        content = NebulaUtils.getJson(downloader, contentUrl, true);

        if ("podcast_episode".equals(NebulaUtils.stringOrEmpty(content, "type"))
                || !NebulaUtils.stringOrEmpty(content, "episode_url").isEmpty()) {
            audioUrl = NebulaUtils.stringOrEmpty(content, "episode_url");
        } else {
            final String id = NebulaUtils.stringOrEmpty(content, "id");
            final boolean isLesson = "lesson".equals(NebulaUtils.stringOrEmpty(content, "type"))
                    || CLASS_LESSON_REGEX.matcher(url).matches();
            final String manifestType = isLesson ? "lessons" : "video_episodes";
            final String token = NebulaUtils.accessToken(downloader);
            manifestUrl = NebulaUtils.CONTENT_API + "/" + manifestType + "/" + id
                    + "/manifest.m3u8?token=" + NebulaUtils.urlEncode(token)
                    + "&app_version=" + NebulaUtils.APP_VERSION + "&platform=web";
        }
    }

    @Nullable
    private static String resolveContentUrl(final String url) {
        Matcher matcher = CONTENT_REGEX.matcher(url);
        if (matcher.matches()) {
            return NebulaUtils.CONTENT_API + "/content/videos/" + matcher.group(1);
        }
        matcher = EPISODE_REGEX.matcher(url);
        if (matcher.matches()) {
            return NebulaUtils.CONTENT_API + "/content/" + matcher.group(1);
        }
        matcher = CLASS_LESSON_REGEX.matcher(url);
        if (matcher.matches()) {
            return NebulaUtils.CONTENT_API + "/content/" + matcher.group(1) + "/";
        }
        return null;
    }

    @Nonnull
    @Override
    public String getName() {
        return NebulaUtils.stringOrEmpty(content, "title");
    }

    @Nonnull
    @Override
    public String getThumbnailUrl() {
        return NebulaInfoItems.thumbnail(content);
    }

    @Nonnull
    @Override
    public Description getDescription() {
        String description = NebulaUtils.stringOrEmpty(content, "description");
        if (description.isEmpty()) {
            final JsonObject klass = NebulaUtils.objectOrNull(content, "class");
            description = NebulaUtils.stringOrEmpty(klass, "description");
        }
        return description.isEmpty() ? Description.EMPTY_DESCRIPTION
                : new Description(description, Description.HTML);
    }

    @Override
    public long getLength() {
        return NebulaUtils.longOrDefault(content, "duration", 0);
    }

    @Override
    public long getViewCount() {
        return -1;
    }

    @Nullable
    @Override
    public String getTextualUploadDate() {
        String value = NebulaUtils.stringOrEmpty(content, "published_at");
        if (value.isEmpty()) {
            value = NebulaUtils.stringOrEmpty(NebulaUtils.objectOrNull(content, "class"),
                    "published_at");
        }
        return value.isEmpty() ? null : value;
    }

    @Nullable
    @Override
    public DateWrapper getUploadDate() throws org.schabi.newpipe.extractor.exceptions.ParsingException {
        final OffsetDateTime parsed = NebulaUtils.parseDate(getTextualUploadDate());
        return parsed == null ? null : new DateWrapper(parsed);
    }

    @Nonnull
    @Override
    public String getUploaderUrl() {
        final JsonObject klass = NebulaUtils.objectOrNull(content, "class");
        if (klass != null) {
            return NebulaUtils.stringOrEmpty(klass, "creator");
        }
        final String channelSlug = NebulaUtils.stringOrEmpty(content, "channel_slug");
        return channelSlug.isEmpty() ? "" : NebulaUtils.channelUrl(channelSlug);
    }

    @Nonnull
    @Override
    public String getUploaderName() {
        final JsonObject klass = NebulaUtils.objectOrNull(content, "class");
        if (klass != null) {
            return NebulaUtils.stringOrEmpty(klass, "creator");
        }
        return NebulaUtils.stringOrEmpty(content, "channel_title");
    }

    @Override
    public List<AudioStream> getAudioStreams() {
        if (audioUrl == null || audioUrl.isBlank() || !NebulaUtils.isHttpUrl(audioUrl)) {
            return List.of();
        }
        return List.of(new AudioStream.Builder()
                .setId(Stream.ID_UNKNOWN)
                .setContent(audioUrl, true)
                .setMediaFormat(MediaFormat.MP3)
                .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
                .setAverageBitrate(128_000)
                .setAudioLocale("en")
                .build());
    }

    @Override
    public List<VideoStream> getVideoStreams() {
        if (audioUrl != null) {
            return List.of();
        }
        if (manifestUrl == null || !NebulaUtils.isHttpUrl(manifestUrl)) {
            return List.of();
        }
        return List.of(new VideoStream.Builder()
                .setId(Stream.ID_UNKNOWN)
                .setContent(manifestUrl, true)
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

    @Override
    public StreamType getStreamType() {
        return audioUrl == null ? StreamType.VIDEO_STREAM : StreamType.AUDIO_STREAM;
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
