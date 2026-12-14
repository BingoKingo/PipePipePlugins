package org.pipepipe.plugins.odysee;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.channel.ChannelInfoItem;
import org.schabi.newpipe.extractor.localization.DateWrapper;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;

import javax.annotation.Nullable;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

final class OdyseeInfoItems {
    private OdyseeInfoItems() {
    }

    @Nullable
    static StreamInfoItem claimToStreamInfoItem(final JsonObject claim, int serviceId) {
        final String claimId = OdyseeUtils.stringOrEmpty(claim, "claim_id");
        if (claimId.isEmpty()) {
            return null;
        }
        final JsonObject value = OdyseeUtils.objectOrNull(claim, "value");
        String name = OdyseeUtils.stringOrEmpty(value, "title");
        if (name.isEmpty()) {
            name = OdyseeUtils.stringOrEmpty(claim, "name");
        }
        String url = OdyseeUtils.stringOrEmpty(claim, "permanent_url");
        if (url.isEmpty()) {
            url = OdyseeUtils.stringOrEmpty(claim, "canonical_url");
        }
        if (url.isEmpty()) {
            url = "lbry://" + OdyseeUtils.stringOrEmpty(claim, "name") + "#"
                    + claimId.substring(0, Math.min(1, claimId.length()));
        }


        final StreamInfoItem item = new StreamInfoItem(serviceId, url, name, streamType(claim));
        item.setDuration(duration(claim));
        item.setViewCount(0);
        final JsonObject thumbnail = OdyseeUtils.objectOrNull(value, "thumbnail");
        final String thumbnailUrl = OdyseeUtils.stringOrEmpty(thumbnail, "url");
        if (!thumbnailUrl.isEmpty()) {
            item.setThumbnailUrl(thumbnailUrl);
        }
        applyUploader(item, claim);
        final long releaseTime = releaseTime(claim);
        if (releaseTime > 0) {
            final OffsetDateTime date = OffsetDateTime.ofInstant(Instant.ofEpochSecond(releaseTime),
                    ZoneOffset.UTC);
            item.setUploadDate(new DateWrapper(date));
            item.setTextualUploadDate(date.toString());
        }
        return item;
    }

    static StreamType streamType(@Nullable final JsonObject claim) {

        return StreamType.VIDEO_STREAM;
    }

    static long duration(@Nullable final JsonObject claim) {
        final JsonObject value = OdyseeUtils.objectOrNull(claim, "value");
        final JsonObject video = OdyseeUtils.objectOrNull(value, "video");
        if (video != null) {
            return OdyseeUtils.longOrDefault(video, "duration", 0);
        }
        final JsonObject audio = OdyseeUtils.objectOrNull(value, "audio");
        return audio == null ? 0 : OdyseeUtils.longOrDefault(audio, "duration", 0);
    }

    static long releaseTime(@Nullable final JsonObject claim) {
        final JsonObject value = OdyseeUtils.objectOrNull(claim, "value");
        if (value != null && value.containsKey("release_time")) {
            return OdyseeUtils.longOrDefault(value, "release_time", 0);
        }
        if (claim != null && claim.containsKey("timestamp")) {
            return OdyseeUtils.longOrDefault(claim, "timestamp", 0);
        }
        return 0;
    }

    static void applyUploader(final StreamInfoItem item, @Nullable final JsonObject claim) {
        final JsonObject signingChannel = OdyseeUtils.objectOrNull(claim, "signing_channel");
        if (signingChannel == null) {
            item.setUploaderName("Anonymous");
            return;
        }
        final JsonObject channelValue = OdyseeUtils.objectOrNull(signingChannel, "value");
        String uploaderName = OdyseeUtils.stringOrEmpty(channelValue, "title");
        if (uploaderName.isEmpty()) {
            uploaderName = OdyseeUtils.stringOrEmpty(signingChannel, "name");
        }
        item.setUploaderName(uploaderName);
        final String uploaderUrl = OdyseeUtils.stringOrEmpty(signingChannel, "permanent_url");
        if (!uploaderUrl.isEmpty()) {
            item.setUploaderUrl(uploaderUrl);
        }
        final String uploaderId = OdyseeUtils.stringOrEmpty(signingChannel, "claim_id");
        if (!uploaderId.isEmpty()) {
            item.setUploaderId(uploaderId);
        }
        final JsonObject thumbnail = OdyseeUtils.objectOrNull(channelValue, "thumbnail");
        final String avatar = OdyseeUtils.stringOrEmpty(thumbnail, "url");
        if (!avatar.isEmpty()) {
            item.setUploaderAvatarUrl(avatar);
        }
    }

    @Nullable
    static ChannelInfoItem claimToChannelInfoItem(final JsonObject claim, int serviceId) {
        final String claimId = OdyseeUtils.stringOrEmpty(claim, "claim_id");
        if (claimId.isEmpty()) {
            return null;
        }
        final JsonObject value = OdyseeUtils.objectOrNull(claim, "value");
        String name = OdyseeUtils.stringOrEmpty(value, "title");
        if (name.isEmpty()) {
            name = OdyseeUtils.stringOrEmpty(claim, "name");
        }
        String url = OdyseeUtils.stringOrEmpty(claim, "permanent_url");
        if (url.isEmpty()) {
            url = OdyseeUtils.stringOrEmpty(claim, "canonical_url");
        }
        final ChannelInfoItem item = new ChannelInfoItem(serviceId, url, name);
        item.setUploaderId(claimId);
        item.setDescription(OdyseeUtils.stringOrEmpty(value, "description"));
        item.setSubscriberCount(0);
        final JsonObject thumbnail = OdyseeUtils.objectOrNull(value, "thumbnail");
        final String thumbnailUrl = OdyseeUtils.stringOrEmpty(thumbnail, "url");
        if (!thumbnailUrl.isEmpty()) {
            item.setThumbnailUrl(thumbnailUrl);
        }
        return item;
    }
}
