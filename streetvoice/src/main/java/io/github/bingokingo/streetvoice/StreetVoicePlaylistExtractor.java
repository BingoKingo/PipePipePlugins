package io.github.bingokingo.streetvoice;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler;
import org.schabi.newpipe.extractor.playlist.PlaylistExtractor;
import org.schabi.newpipe.extractor.playlist.PlaylistInfo;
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

public class StreetVoicePlaylistExtractor extends PlaylistExtractor {
    private static final int PAGE_SIZE = 30;

    private JsonObject playlist = new JsonObject();

    public StreetVoicePlaylistExtractor(final StreamingService service,
                                        final ListLinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final Response response = downloader.get(playlistApiUrl(), Map.of(), getExtractorLocalization());
        checkSuccessfulResponse(response, "playlist");
        final JsonObject body = JsonUtils.toJsonObject(response.responseBody());
        final String bodyError = StreetVoiceUtils.bodyErrorMessage(body);
        if (bodyError != null) {
            throw new ContentNotAvailableException("StreetVoice playlist failed: " + bodyError);
        }
        playlist = body;
    }

    @Nonnull
    @Override
    public String getName() throws ParsingException {
        final String name = StreetVoiceUtils.stringOrEmpty(playlist, "name").trim();
        return name.isEmpty() ? getId() : name;
    }

    @Nonnull
    @Override
    public String getThumbnailUrl() {
        return StreetVoiceUtils.stringOrEmpty(playlist, "image").trim();
    }

    @Nonnull
    @Override
    public String getUploaderUrl() {
        return StreetVoiceUtils.uploaderUrl(playlist);
    }

    @Nonnull
    @Override
    public String getUploaderName() {
        return StreetVoiceUtils.uploaderName(playlist);
    }

    @Nonnull
    @Override
    public String getUploaderAvatarUrl() {
        return StreetVoiceUtils.uploaderAvatarUrl(playlist);
    }

    @Override
    public boolean isUploaderVerified() {
        final JsonObject user = StreetVoiceUtils.objectOrNull(playlist, "user");
        return StreetVoiceUtils.booleanOrDefault(user, "is_accredited", false);
    }

    @Override
    public long getStreamCount() {
        final long songsCount = StreetVoiceUtils.longOrDefault(playlist, "songs_count", -1L);
        if (songsCount >= 0) {
            return songsCount;
        }
        return StreetVoiceUtils.longOrDefault(playlist, "count", -1L);
    }

    @Nonnull
    @Override
    public PlaylistInfo.PlaylistType getPlaylistType() {
        return PlaylistInfo.PlaylistType.NORMAL;
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getInitialPage()
            throws IOException, ExtractionException {
        return getPage(new Page(playlistSongsUrl()));
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getPage(@Nonnull final Page page)
            throws IOException, ExtractionException {
        final String pageUrl = page.getUrl();
        if (pageUrl == null || pageUrl.isBlank()) {
            throw new ParsingException("Playlist page does not contain a URL");
        }
        final Response response = getDownloader().get(pageUrl, Map.of(), getExtractorLocalization());
        checkSuccessfulResponse(response, "playlist songs");
        final JsonObject body = JsonUtils.toJsonObject(response.responseBody());
        final String bodyError = StreetVoiceUtils.bodyErrorMessage(body);
        if (bodyError != null) {
            throw new ContentNotAvailableException("StreetVoice playlist songs failed: " + bodyError);
        }

        final List<StreamInfoItem> items = new ArrayList<>();
        final JsonArray results = body.getArray("results");
        if (results != null) {
            for (final Object resultValue : results) {
                if (resultValue instanceof JsonObject) {
                    final JsonObject result = (JsonObject) resultValue;
                    final JsonObject song = StreetVoiceUtils.objectOrNull(result, "song");
                    if (song != null) {
                        items.add(StreetVoiceSongInfoItems.fromJson(song, getServiceId()));
                    }
                }
            }
        }

        final String nextPage = safeNextPageUrl(body.getString("next", ""));
        return new InfoItemsPage<>(items, nextPage == null ? null : new Page(nextPage), List.of());
    }

    private String playlistApiUrl() throws ParsingException {
        return StreetVoiceUtils.API_URL + "/playlist/" + getId() + "/";
    }

    private String playlistSongsUrl() throws ParsingException {
        return playlistApiUrl() + "songs/?limit=" + PAGE_SIZE;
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
            if (!path.startsWith("/api/v4/playlist/") || !path.endsWith("/songs/")) {
                return null;
            }
            return value.trim();
        } catch (final IllegalArgumentException e) {
            return null;
        }
    }
}
