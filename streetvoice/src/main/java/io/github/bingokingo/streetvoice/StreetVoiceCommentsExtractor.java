package io.github.bingokingo.streetvoice;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.comments.CommentsExtractor;
import org.schabi.newpipe.extractor.comments.CommentsInfoItem;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler;
import org.schabi.newpipe.extractor.stream.Description;
import org.schabi.newpipe.extractor.utils.JsonUtils;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class StreetVoiceCommentsExtractor extends CommentsExtractor {
    public StreetVoiceCommentsExtractor(final StreamingService service,
                                        final ListLinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
    }

    @Nonnull
    @Override
    public InfoItemsPage<CommentsInfoItem> getInitialPage()
            throws IOException, ExtractionException {
        return getPage(new Page(getUrl()));
    }

    @Nonnull
    @Override
    public InfoItemsPage<CommentsInfoItem> getPage(@Nonnull final Page page)
            throws IOException, ExtractionException {
        final String pageUrl = page.getUrl();
        if (pageUrl == null || pageUrl.isBlank()) {
            throw new ParsingException("Comments page does not contain a URL");
        }
        final Response response = getDownloader().get(pageUrl, Map.of(), getExtractorLocalization());
        checkSuccessfulResponse(response);
        final JsonObject body = JsonUtils.toJsonObject(response.responseBody());
        final String bodyError = StreetVoiceUtils.bodyErrorMessage(body);
        if (bodyError != null) {
            throw new ContentNotAvailableException("StreetVoice comments failed: " + bodyError);
        }

        final List<CommentsInfoItem> items = new ArrayList<>();
        final JsonArray results = body.getArray("results");
        if (results != null) {
            for (final Object resultValue : results) {
                if (resultValue instanceof JsonObject) {
                    final JsonObject comment = (JsonObject) resultValue;
                    if (isVisibleTopLevelComment(comment)) {
                        items.add(toCommentsInfoItem(comment));
                    }
                }
            }
        }

        final int resultCount = results == null ? 0 : results.size();
        final int filteredCount = resultCount - items.size();
        final String nextPage = safeNextPageUrl(body.getString("next", ""), getId());
        return new InfoItemsPage<>(items, nextPage == null ? null : new Page(nextPage), List.of(),
                filteredCount);
    }

    private CommentsInfoItem toCommentsInfoItem(final JsonObject comment) throws ParsingException {
        final String commentId = commentId(comment);
        final String uploaderName = StreetVoiceUtils.uploaderName(comment);
        final CommentsInfoItem item = new CommentsInfoItem(
                getServiceId(), commentUrl(commentId), uploaderName);
        item.setCommentId(commentId);
        item.setCommentText(new Description(
                StreetVoiceUtils.stringOrEmpty(comment, "comment"), Description.PLAIN_TEXT));
        item.setUploaderName(uploaderName);
        item.setUploaderUrl(StreetVoiceUtils.uploaderUrl(comment));
        item.setUploaderAvatarUrl(StreetVoiceUtils.uploaderAvatarUrl(comment));
        item.setUploaderId(StreetVoiceUtils.uploaderId(comment));
        item.setUploaderVerified(isVerifiedUploader(comment));
        final String createdAt = StreetVoiceUtils.stringOrEmpty(comment, "created_at").trim();
        if (!createdAt.isEmpty()) {
            item.setTextualUploadDate(createdAt);
            item.setUploadDate(StreetVoiceUtils.parseDate(createdAt));
        }
        item.setLikeCount(CommentsInfoItem.NO_LIKE_COUNT);
        item.setReplyCount(CommentsInfoItem.UNKNOWN_REPLY_COUNT);
        return item;
    }

    private static boolean isVerifiedUploader(final JsonObject comment) {
        final JsonObject user = StreetVoiceUtils.objectOrNull(comment, "user");
        return StreetVoiceUtils.booleanOrDefault(user, "is_accredited", false);
    }

    private static boolean isVisibleTopLevelComment(final JsonObject comment) {
        if (StreetVoiceUtils.booleanOrDefault(comment, "is_reply", false)) {
            return false;
        }
        if (StreetVoiceUtils.booleanOrDefault(comment, "is_private", false)) {
            return false;
        }
        if (StreetVoiceUtils.booleanOrDefault(comment, "is_removed", false)) {
            return false;
        }
        if (!StreetVoiceUtils.booleanOrDefault(comment, "enable", true)) {
            return false;
        }
        if (!StreetVoiceUtils.booleanOrDefault(comment, "is_public", true)) {
            return false;
        }
        return !StreetVoiceUtils.stringOrEmpty(comment, "comment").trim().isEmpty();
    }

    private static String commentId(final JsonObject comment) {
        final Object value = comment.get("id");
        return value == null ? "" : String.valueOf(value);
    }

    private String commentUrl(final String commentId) throws ParsingException {
        final String baseUrl = songPageUrl();
        final String songUrl = baseUrl.endsWith("/") ? baseUrl : baseUrl + "/";
        return songUrl + "#comment-" + commentId;
    }

    private String songPageUrl() throws ParsingException {
        final String originalUrl = getOriginalUrl();
        if (StreetVoiceStreamLinkHandlerFactory.findSongId(originalUrl) != null) {
            return originalUrl.replaceFirst("[?#].*$", "");
        }
        return StreetVoiceUtils.BASE_URL + "/-/songs/" + getId() + "/";
    }

    private static void checkSuccessfulResponse(@Nullable final Response response)
            throws ExtractionException {
        if (response == null || response.responseCode() < 200 || response.responseCode() >= 300) {
            final int responseCode = response == null ? -1 : response.responseCode();
            throw new ContentNotAvailableException("StreetVoice comments failed: HTTP "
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
    private static String safeNextPageUrl(@Nullable final String value,
                                          final String songId) throws ParsingException {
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
            final String expectedPath = "/api/v4/song/" + songId + "/comments/";
            if (!expectedPath.equals(path)) {
                return null;
            }
            return value.trim();
        } catch (final IllegalArgumentException e) {
            return null;
        }
    }
}
