package org.pipepipe.plugins.internetarchive;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.MediaFormat;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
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
import java.util.Locale;

public class InternetArchiveStreamExtractor extends StreamExtractor {
    private static final List<String> VIDEO_EXTENSIONS = List.of(
            "mp4", "m4v", "mov", "webm", "ogv", "ogg", "mpg", "mpeg", "avi", "mkv");
    private static final List<String> AUDIO_EXTENSIONS = List.of(
            "mp3", "ogg", "flac", "wav", "m4a", "opus", "aac", "oga");
    private static final List<String> SUBTITLE_EXTENSIONS = List.of("srt", "vtt", "webvtt", "ass", "sub");

    @Nullable
    private JsonObject itemInfo;
    @Nullable
    private String originalLink;

    public InternetArchiveStreamExtractor(final StreamingService service, final LinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        originalLink = getOriginalUrl();
        final String identifier = InternetArchiveUtils.extractIdentifierFromUrl(originalLink);
        if (identifier == null || identifier.isEmpty()) {
            throw new ExtractionException("Invalid Internet Archive URL");
        }
        itemInfo = InternetArchiveUtils.getJson(downloader,
                InternetArchiveUtils.BASE_URL + "/metadata/" + InternetArchiveUtils.urlEncode(identifier));
        if (itemInfo.isEmpty() || InternetArchiveUtils.identifier(itemInfo).isEmpty()) {
            throw new ContentNotAvailableException("This Internet Archive item is not available.");
        }
    }

    @Nonnull
    @Override
    public String getName() {
        final String title = InternetArchiveUtils.title(itemInfo);
        final String id = InternetArchiveUtils.identifier(itemInfo);
        return title.isEmpty() ? id : title;
    }

    @Nonnull
    @Override
    public String getThumbnailUrl() {
        final String id = InternetArchiveUtils.identifier(itemInfo);
        return id.isEmpty() ? "" : InternetArchiveUtils.BASE_URL + "/services/img/"
                + InternetArchiveUtils.urlEncode(id);
    }

    @Nonnull
    @Override
    public Description getDescription() {
        final String description = InternetArchiveUtils.description(itemInfo);
        return description.isEmpty() ? Description.EMPTY_DESCRIPTION
                : new Description(description, Description.HTML);
    }

    @Override
    public long getLength() {
        return InternetArchiveInfoItems.extractDuration(itemInfo);
    }

    @Override
    public long getViewCount() {
        return InternetArchiveUtils.longOrDefault(itemInfo, "downloads", -1);
    }

    @Nullable
    @Override
    public String getTextualUploadDate() {
        String value = InternetArchiveUtils.metadataString(itemInfo, "addeddate");
        if (value.isEmpty()) {
            value = InternetArchiveUtils.metadataString(itemInfo, "publicdate");
        }
        if (value.isEmpty()) {
            value = InternetArchiveUtils.metadataString(itemInfo, "date");
        }
        return value.isEmpty() ? null : value;
    }

    @Nullable
    @Override
    public DateWrapper getUploadDate() {
        final OffsetDateTime parsed = InternetArchiveUtils.parseDate(getTextualUploadDateSafe());
        return parsed == null ? null : new DateWrapper(parsed);
    }

    private String getTextualUploadDateSafe() {
        return getTextualUploadDateUnchecked();
    }

    private String getTextualUploadDateUnchecked() {
        String value = InternetArchiveUtils.metadataString(itemInfo, "addeddate");
        if (value.isEmpty()) {
            value = InternetArchiveUtils.metadataString(itemInfo, "publicdate");
        }
        if (value.isEmpty()) {
            value = InternetArchiveUtils.metadataString(itemInfo, "date");
        }
        return value;
    }

    @Nonnull
    @Override
    public String getUploaderUrl() {
        return InternetArchiveUtils.BASE_URL;
    }

    @Nonnull
    @Override
    public String getUploaderName() {
        final String creator = InternetArchiveUtils.creator(itemInfo);
        return creator.isEmpty() ? "Internet Archive" : creator;
    }

    @Override
    public List<AudioStream> getAudioStreams() {
        final List<AudioStream> streams = new ArrayList<>();
        if (itemInfo == null) {
            return streams;
        }
        final String identifier = InternetArchiveUtils.identifier(itemInfo);
        if (identifier.isEmpty()) {
            return streams;
        }
        final String selectedFile = InternetArchiveUtils.extractSelectedFileFromUrl(originalLink);
        for (final JsonObject file : playableFiles(itemInfo)) {
            final String name = fileName(file);
            if (name.isEmpty() || !isAudio(name, file)) {
                continue;
            }
            if (selectedFile != null && !selectedFile.isEmpty()
                    && !selectedFile.equals(name)) {
                continue;
            }
            streams.add(new AudioStream.Builder()
                    .setId(Stream.ID_UNKNOWN)
                    .setContent(InternetArchiveUtils.downloadUrl(identifier, name), true)
                    .setMediaFormat(audioFormat(name))
                    .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
                    .setAverageBitrate(parseKbps(InternetArchiveUtils.stringOrEmpty(file, "bitrate")))
                    .build());
        }
        return streams;
    }

    @Override
    public List<VideoStream> getVideoStreams() {
        final List<VideoStream> streams = new ArrayList<>();
        if (itemInfo == null) {
            return streams;
        }
        final String identifier = InternetArchiveUtils.identifier(itemInfo);
        if (identifier.isEmpty()) {
            return streams;
        }
        final String selectedFile = InternetArchiveUtils.extractSelectedFileFromUrl(originalLink);
        for (final JsonObject file : playableFiles(itemInfo)) {
            final String name = fileName(file);
            if (name.isEmpty() || !isVideo(name, file)) {
                continue;
            }
            if (selectedFile != null && !selectedFile.isEmpty() && !selectedFile.equals(name)) {
                continue;
            }
            final String ext = InternetArchiveUtils.fileExtension(name);
            streams.add(new VideoStream.Builder()
                    .setId(Stream.ID_UNKNOWN)
                    .setContent(InternetArchiveUtils.downloadUrl(identifier, name), true)
                    .setMediaFormat(videoFormat(ext))
                    .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
                    .setIsVideoOnly(false)
                    .setResolution(VideoStream.RESOLUTION_UNKNOWN)
                    .setCodec(videoCodec(ext))
                    .build());
        }


        if (streams.isEmpty() && (getAudioStreams().isEmpty())) {
            for (final JsonObject file : playableFiles(itemInfo)) {
                final String name = fileName(file);
                if (name.toLowerCase(Locale.ROOT).endsWith(".m3u8")) {
                    streams.add(new VideoStream.Builder()
                            .setId(Stream.ID_UNKNOWN)
                            .setContent(InternetArchiveUtils.downloadUrl(identifier, name), true)
                            .setMediaFormat(MediaFormat.MPEG_4)
                            .setDeliveryMethod(DeliveryMethod.HLS)
                            .setIsVideoOnly(false)
                            .setResolution(VideoStream.RESOLUTION_UNKNOWN)
                            .build());
                    break;
                }
            }
        }
        return streams;
    }

    @Override
    public List<VideoStream> getVideoOnlyStreams() {
        return List.of();
    }

    @Nonnull
    @Override
    public List<SubtitlesStream> getSubtitlesDefault() {
        final List<SubtitlesStream> subtitles = new ArrayList<>();
        if (itemInfo == null) {
            return subtitles;
        }
        final String identifier = InternetArchiveUtils.identifier(itemInfo);
        if (identifier.isEmpty()) {
            return subtitles;
        }
        for (final JsonObject file : playableFiles(itemInfo)) {
            final String name = fileName(file);
            if (name.isEmpty()) {
                continue;
            }
            final String ext = InternetArchiveUtils.fileExtension(name);
            if (!SUBTITLE_EXTENSIONS.contains(ext)) {
                continue;
            }
            subtitles.add(new SubtitlesStream.Builder()
                    .setId(name)
                    .setContent(InternetArchiveUtils.downloadUrl(identifier, name), true)
                    .setMediaFormat("srt".equals(ext) ? MediaFormat.SRT : MediaFormat.VTT)
                    .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
                    .setLanguageCode("en")
                    .setAutoGenerated(false)
                    .build());
        }
        return subtitles;
    }

    @Override
    public StreamType getStreamType() {
        final String mediatype = InternetArchiveUtils.metadataString(itemInfo, "mediatype")
                .toLowerCase(Locale.ROOT);
        if (("audio".equals(mediatype) || "etree".equals(mediatype))
                && !hasVideo()) {
            return StreamType.AUDIO_STREAM;
        }
        return StreamType.VIDEO_STREAM;
    }

    private boolean hasVideo() {
        for (final JsonObject file : playableFiles(itemInfo)) {
            if (isVideo(fileName(file), file)) {
                return true;
            }
        }
        return false;
    }

    private static List<JsonObject> playableFiles(@Nullable final JsonObject itemInfo) {
        final List<JsonObject> files = new ArrayList<>();
        if (itemInfo == null) {
            return files;
        }
        for (final Object value : InternetArchiveUtils.arrayOrEmpty(itemInfo, "files")) {
            if (value instanceof JsonObject) {
                files.add((JsonObject) value);
            }
        }
        return files;
    }

    private static String fileName(final JsonObject file) {
        String name = InternetArchiveUtils.stringOrEmpty(file, "name");
        if (name.isEmpty()) {
            name = InternetArchiveUtils.stringOrEmpty(file, "file");
        }
        return name;
    }

    private static boolean isVideo(final String name, final JsonObject file) {
        final String ext = InternetArchiveUtils.fileExtension(name);
        if (VIDEO_EXTENSIONS.contains(ext)) {
            return true;
        }
        final String format = InternetArchiveUtils.stringOrEmpty(file, "format").toLowerCase(
                Locale.ROOT);
        return format.contains("mpeg4") || format.contains("h.264") || format.contains("mp4")
                || format.contains("webm") || format.contains("ogv") || format.contains("mpeg");
    }

    private static boolean isAudio(final String name, final JsonObject file) {
        final String ext = InternetArchiveUtils.fileExtension(name);
        if (AUDIO_EXTENSIONS.contains(ext)) {
            return true;
        }
        final String format = InternetArchiveUtils.stringOrEmpty(file, "format").toLowerCase(
                Locale.ROOT);
        return format.contains("mp3") || format.contains("flac") || format.contains("ogg")
                || format.contains("wav") || format.contains("m4a") || format.contains("opus");
    }

    private static MediaFormat videoFormat(final String ext) {
        if ("webm".equals(ext)) {
            return MediaFormat.WEBM;
        }
        return MediaFormat.MPEG_4;
    }

    private static String videoCodec(final String ext) {
        switch (ext) {
            case "webm": return "vp8";
            case "ogv": return "theora";
            case "mpg":
            case "mpeg": return "mpeg2video";
            case "avi": return "";
            default: return "h264";
        }
    }

    private static MediaFormat audioFormat(final String name) {
        final String ext = InternetArchiveUtils.fileExtension(name);
        switch (ext) {
            case "mp3": return MediaFormat.MP3;
            case "m4a":
            case "aac": return MediaFormat.M4A;
            case "ogg":
            case "oga": return MediaFormat.OGG;
            case "opus": return MediaFormat.OPUS;
            case "flac": return MediaFormat.OGG;
            case "wav": return MediaFormat.OGG;
            default: return MediaFormat.MP3;
        }
    }

    private static int parseKbps(@Nullable final String value) {
        if (value == null || value.isBlank()) {
            return AudioStream.UNKNOWN_BITRATE;
        }
        final java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("(\\d+)\\s*kbps",
                java.util.regex.Pattern.CASE_INSENSITIVE).matcher(value);
        if (matcher.find()) {
            return Integer.parseInt(matcher.group(1)) * 1000;
        }
        return AudioStream.UNKNOWN_BITRATE;
    }

    @Override
    public boolean isSupportComments() {
        return true;
    }

    @Override
    public boolean isSupportBulletComments() {
        return false;
    }
}
