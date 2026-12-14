package io.github.bingokingo.streetvoice;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.channel.ChannelExtractor;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.utils.JsonUtils;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class StreetVoiceChannelExtractor extends ChannelExtractor {
    private static final int PAGE_SIZE = 30;

    private JsonObject user = new JsonObject();

    public StreetVoiceChannelExtractor(final StreamingService service,
                                       final ListLinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final Response response = downloader.get(userApiUrl(), Map.of(), getExtractorLocalization());
        checkSuccessfulResponse(response, "channel");
        final JsonObject body = JsonUtils.toJsonObject(response.responseBody());
        final String bodyError = StreetVoiceUtils.bodyErrorMessage(body);
        if (bodyError != null) {
            throw new ContentNotAvailableException("StreetVoice channel failed: " + bodyError);
        }
        user = body;
    }

    @Nonnull
    @Override
    public String getName() throws ParsingException {
        final JsonObject profile = profile();
        final String nickname = StreetVoiceUtils.stringOrEmpty(profile, "nickname").trim();
        if (!nickname.isEmpty()) {
            return nickname;
        }
        final String username = StreetVoiceUtils.stringOrEmpty(user, "username").trim();
        if (!username.isEmpty()) {
            return username;
        }
        return getId();
    }

    @Nonnull
    @Override
    public String getAvatarUrl() {
        return StreetVoiceUtils.stringOrEmpty(profile(), "image").trim();
    }

    @Nonnull
    @Override
    public String getBannerUrl() {
        return StreetVoiceUtils.stringOrEmpty(profile(), "cover_image").trim();
    }

    @Override
    public long getSubscriberCount() {
        return StreetVoiceUtils.longOrDefault(
                profile(), "follower_count", UNKNOWN_SUBSCRIBER_COUNT);
    }

    @Nonnull
    @Override
    public String getDescription() {
        return StreetVoiceUtils.stringOrEmpty(profile(), "introduction");
    }

    @Override
    public boolean isVerified() {
        return StreetVoiceUtils.booleanOrDefault(user, "is_accredited", false);
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getInitialPage()
            throws IOException, ExtractionException {
        return getPage(new Page(userSongsUrl()));
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getPage(@Nonnull final Page page)
            throws IOException, ExtractionException {
        final String pageUrl = page.getUrl();
        if (pageUrl == null || pageUrl.isBlank()) {
            throw new ParsingException("Channel page does not contain a URL");
        }
        final Response response = getDownloader().get(pageUrl, Map.of(), getExtractorLocalization());
        checkSuccessfulResponse(response, "channel songs");
        final JsonObject body = JsonUtils.toJsonObject(response.responseBody());
        final String bodyError = StreetVoiceUtils.bodyErrorMessage(body);
        if (bodyError != null) {
            throw new ContentNotAvailableException("StreetVoice channel songs failed: " + bodyError);
        }

        final List<StreamInfoItem> items = new ArrayList<>();
        final JsonArray results = body.getArray("results");
        if (results != null) {
            for (final Object result : results) {
                if (result instanceof JsonObject) {
                    final JsonObject song = (JsonObject) result;
                    if ("song".equals(StreetVoiceUtils.stringOrEmpty(song, "type"))
                            || !song.has("type")) {
                        items.add(StreetVoiceSongInfoItems.fromJson(song, getServiceId()));
                    }
                }
            }
        }

        final String nextPage = safeNextPageUrl(body.getString("next", ""));
        return new InfoItemsPage<>(items, nextPage == null ? null : new Page(nextPage), List.of());
    }

    private JsonObject profile() {
        final Object value = user.get("profile");
        if (value instanceof JsonObject) {
            return (JsonObject) value;
        }
        return new JsonObject();
    }

    private String userApiUrl() throws ParsingException {
        return StreetVoiceUtils.API_URL + "/user/" + StreetVoiceUtils.encodePathSegment(getId())
                + "/";
    }

    private String userSongsUrl() throws ParsingException {
        return userApiUrl() + "songs/?limit=" + PAGE_SIZE;
    }

    private static void checkSuccessfulResponse(@Nullable final Response response,
                                                final String context) throws ExtractionException {
        if (response == null || response.responseCode() < 200 || response.responseCode() >= 300) {
            final int responseCode = response == null ? -1 : response.responseCode();
            throw new ContentNotAvailableException("StreetVoice " + context + " failed: HTTP "
                    + responseCode + responseErrorSuffix(response == null ? "" : response.responseBody()));
        }
    }

    private static String responseErrorSuffix(@Nullable final String body) {
        if (body == null || body.isBlank()) {
            return "";
        }
        try {
            final String message = StreetVoiceUtils.bodyErrorMessage(JsonUtils.toJsonObject(body));
            return message == null ? "" : ": " + message;
        } catch (final ParsingException e) {
            return "";
        }
    }

    @Nullable
    private static String safeNextPageUrl(@Nullable final String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            final URI uri = URI.create(value.trim());
            final String scheme = uri.getScheme();
            final String host = uri.getHost();
            final String path = uri.getPath();
            if (scheme == null || host == null || path == null
                    || !"https".equals(scheme.toLowerCase(Locale.ROOT))) {
                return null;
            }
            final String lowerHost = host.toLowerCase(Locale.ROOT);
            if (!"streetvoice.com".equals(lowerHost)
                    && !lowerHost.endsWith(".streetvoice.com")) {
                return null;
            }
            if (!path.startsWith("/api/v4/user/") || !path.endsWith("/songs/")) {
                return null;
            }
            return value.trim();
        } catch (final IllegalArgumentException e) {
            return null;
        }
    }
}
