package io.github.bingokingo.streetvoice;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.channel.ChannelInfoItemExtractor;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

final class StreetVoiceUserInfoItemExtractor implements ChannelInfoItemExtractor {
    private final String name;
    private final String url;
    @Nullable
    private final String thumbnail;
    private final String description;
    private final long subscriberCount;
    private final boolean verified;

    private StreetVoiceUserInfoItemExtractor(final String name, final String url,
                                             @Nullable final String thumbnail,
                                             final String description,
                                             final long subscriberCount,
                                             final boolean verified) {
        this.name = name;
        this.url = url;
        this.thumbnail = thumbnail;
        this.description = description;
        this.subscriberCount = subscriberCount;
        this.verified = verified;
    }

    @Nullable
    static StreetVoiceUserInfoItemExtractor fromJson(@Nonnull final JsonObject user) {
        final JsonObject profile = StreetVoiceUtils.objectOrNull(user, "profile");
        final String username = StreetVoiceUtils.stringOrEmpty(user, "username").trim();
        if (username.isEmpty()) {
            return null;
        }
        String name = StreetVoiceUtils.stringOrEmpty(profile, "nickname").trim();
        if (name.isEmpty()) {
            name = username;
        }
        final String url = StreetVoiceUtils.BASE_URL + "/"
                + StreetVoiceUtils.encodePathSegment(username) + "/";
        final String thumbnail = StreetVoiceUtils.stringOrEmpty(profile, "image").trim();
        final String description = StreetVoiceUtils.stringOrEmpty(profile, "introduction").trim();
        final long subscribers = StreetVoiceUtils.longOrDefault(profile, "follower_count", -1L);
        final boolean verified = StreetVoiceUtils.booleanOrDefault(profile, "is_accredited",
                StreetVoiceUtils.booleanOrDefault(user, "is_accredited", false));
        return new StreetVoiceUserInfoItemExtractor(name, url,
                thumbnail.isEmpty() ? null : thumbnail, description, subscribers, verified);
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public String getUrl() {
        return url;
    }

    @Nullable
    @Override
    public String getThumbnailUrl() {
        return thumbnail;
    }

    @Override
    public String getDescription() {
        return description;
    }

    @Override
    public long getSubscriberCount() {
        return subscriberCount;
    }

    @Override
    public long getStreamCount() {
        return -1;
    }

    @Override
    public boolean isVerified() {
        return verified;
    }
}
