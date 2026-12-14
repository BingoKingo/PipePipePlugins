package org.pipepipe.plugins.patreon;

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
import org.schabi.newpipe.extractor.stream.VideoStream;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.List;

public class PatreonStreamExtractor extends StreamExtractor {
    @Nullable
    private JsonObject post;
    @Nullable
    private JsonObject attributes;
    @Nullable
    private JsonObject postFile;
    @Nullable
    private JsonObject campaign;
    private boolean audioContent;

    public PatreonStreamExtractor(final StreamingService service, final LinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String postId = getId();

        final String include = "campaign,images,attachments_media";
        final String fieldsCampaign = "name%2Curl%2Cpatron_count%2Cavatar_photo_url%2C"
                + "avatar_photo_image_urls%2Cvanity%2Cid";
        final String fieldsMedia = "id%2Cimage_urls%2Cdisplay%2Cdownload_url%2Cmetadata%2C"
                + "file_name%2Cmimetype%2Csize_bytes%2Cstate";
        final String url = PatreonUtils.API + "/posts/" + postId + "?include=" + include
                + "&fields%5Bcampaign%5D=" + fieldsCampaign + "&fields%5Bmedia%5D=" + fieldsMedia;

        final JsonObject response;
        try {
            response = PatreonUtils.getJson(downloader, url, true);
        } catch (final ContentNotAvailableException e) {
            throw e;
        } catch (final ExtractionException e) {
            throw new ExtractionException("Failed to get post details", e);
        }

        post = response.getObject("data");
        if (post == null) {
            throw new ExtractionException("Failed to get post details");
        }
        attributes = PatreonUtils.objectOrNull(post, "attributes");
        postFile = PatreonUtils.objectOrNull(attributes, "post_file");
        if (!PatreonUtils.attrBoolean(post, "current_user_can_view", false)) {
            throw new ContentNotAvailableException("This content is exclusive for members.");
        }
        campaign = PatreonUtils.findIncluded(response, "campaign");

        final String postType = PatreonUtils.stringOrEmpty(attributes, "post_type");
        audioContent = ("podcast".equals(postType) || "audio_file".equals(postType))
                && !isVideoPodcast();
    }

    private boolean isVideoPodcast() {
        if (postFile == null) {
            return false;
        }
        final long width = PatreonUtils.longOrDefault(postFile, "width", 0);
        final String url = PatreonUtils.stringOrEmpty(postFile, "url");
        return width > 0 || url.contains(".m3u8");
    }

    @Nonnull
    @Override
    public String getName() {
        return PatreonUtils.stringOrEmpty(attributes, "title");
    }

    @Nonnull
    @Override
    public String getThumbnailUrl() {
        if (post == null) {
            return "";
        }
        return PatreonInfoItems.extractThumbnail(post);
    }

    @Nonnull
    @Override
    public Description getDescription() {
        String description = PatreonUtils.stringOrEmpty(attributes, "content");
        if (description.isEmpty()) {
            description = PatreonUtils.stringOrEmpty(attributes, "content_json_string");
        }
        if (description.isEmpty()) {
            description = PatreonUtils.stringOrEmpty(attributes, "teaser_text");
        }
        if (description.isEmpty()) {
            description = PatreonUtils.stringOrEmpty(attributes, "teaser");
        }
        return description.isEmpty() ? Description.EMPTY_DESCRIPTION
                : new Description(description, Description.HTML);
    }

    @Override
    public long getLength() {
        return PatreonUtils.longOrDefault(postFile, "duration", 0);
    }

    @Override
    public long getViewCount() {
        return PatreonUtils.longOrDefault(attributes, "view_count",
                PatreonUtils.longOrDefault(attributes, "like_count", -1));
    }

    @Override
    public long getLikeCount() {
        return PatreonUtils.longOrDefault(attributes, "like_count", -1);
    }

    @Nullable
    @Override
    public String getTextualUploadDate() {
        final String value = PatreonUtils.stringOrEmpty(attributes, "published_at");
        return value.isEmpty() ? null : value;
    }

    @Nullable
    @Override
    public DateWrapper getUploadDate() {
        final OffsetDateTime parsed = PatreonUtils.parseDate(getTextualUploadDateSafe());
        return parsed == null ? null : new DateWrapper(parsed);
    }

    private String getTextualUploadDateSafe() {
        return PatreonUtils.stringOrEmpty(attributes, "published_at");
    }

    @Nonnull
    @Override
    public String getUploaderUrl() {
        if (campaign != null) {
            final JsonObject campaignAttributes = PatreonUtils.objectOrNull(campaign, "attributes");
            final String vanity = PatreonUtils.stringOrEmpty(campaignAttributes, "vanity");
            if (!vanity.isEmpty()) {
                return PatreonUtils.channelUrl(vanity);
            }
            final String url = PatreonUtils.stringOrEmpty(campaignAttributes, "url");
            if (!url.isEmpty()) {
                return url;
            }
        }
        return "";
    }

    @Nonnull
    @Override
    public String getUploaderName() {
        if (campaign != null) {
            return PatreonUtils.attr(campaign, "name");
        }
        return "";
    }

    @Nonnull
    @Override
    public String getUploaderAvatarUrl() {
        if (campaign != null) {
            final JsonObject campaignAttributes = PatreonUtils.objectOrNull(campaign, "attributes");
            final String url = PatreonUtils.stringOrEmpty(campaignAttributes, "avatar_photo_url");
            if (!url.isEmpty()) {
                return url;
            }
        }
        return "";
    }

    @Override
    public boolean requiresMembership() {
        return !PatreonUtils.attrBoolean(post, "current_user_can_view", true);
    }

    @Override
    public List<AudioStream> getAudioStreams() {
        if (!audioContent || postFile == null) {
            return List.of();
        }
        final String mediaUrl = PatreonUtils.stringOrEmpty(postFile, "url");
        if (!PatreonUtils.isHttpUrl(mediaUrl)) {
            return List.of();
        }
        MediaFormat format = MediaFormat.MP3;
        final String lower = mediaUrl.toLowerCase(java.util.Locale.ROOT);
        if (lower.contains(".m4a") || lower.contains(".aac") || lower.contains(".mp4")
                || lower.contains(".m4b")) {
            format = MediaFormat.M4A;
        } else if (lower.contains(".ogg")) {
            format = MediaFormat.OGG;
        } else if (lower.contains(".opus")) {
            format = MediaFormat.OPUS;
        }
        return List.of(new AudioStream.Builder()
                .setId(Stream.ID_UNKNOWN)
                .setContent(mediaUrl, true)
                .setMediaFormat(format)
                .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
                .setAverageBitrate(AudioStream.UNKNOWN_BITRATE)
                .build());
    }

    @Override
    public List<VideoStream> getVideoStreams() {
        if (audioContent || postFile == null) {
            return List.of();
        }
        final String mediaUrl = PatreonUtils.stringOrEmpty(postFile, "url");
        if (!PatreonUtils.isHttpUrl(mediaUrl)) {
            return List.of();
        }
        final boolean hls = mediaUrl.toLowerCase(java.util.Locale.ROOT).contains(".m3u8");
        return List.of(new VideoStream.Builder()
                .setId(Stream.ID_UNKNOWN)
                .setContent(mediaUrl, true)
                .setMediaFormat(MediaFormat.MPEG_4)
                .setDeliveryMethod(hls ? DeliveryMethod.HLS : DeliveryMethod.PROGRESSIVE_HTTP)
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
