package org.pipepipe.plugins.internetarchive;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.comments.CommentsExtractor;
import org.schabi.newpipe.extractor.comments.CommentsInfoItem;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler;
import org.schabi.newpipe.extractor.stream.Description;

import javax.annotation.Nonnull;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class InternetArchiveCommentsExtractor extends CommentsExtractor {
    public InternetArchiveCommentsExtractor(final StreamingService service,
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
        final String identifier = extractIdentifier();
        if (identifier == null || identifier.isEmpty()) {
            return new InfoItemsPage<>(List.of(), null, List.of());
        }
        final List<CommentsInfoItem> items = new ArrayList<>();
        final JsonObject metadata = InternetArchiveUtils.getJson(getDownloader(),
                InternetArchiveUtils.BASE_URL + "/metadata/" + InternetArchiveUtils.urlEncode(identifier));
        final JsonArray reviews = InternetArchiveUtils.arrayOrEmpty(metadata, "reviews");
        for (final Object value : reviews) {
            if (value instanceof JsonObject) {
                items.add(reviewToComment((JsonObject) value));
            }
        }
        return new InfoItemsPage<>(items, null, List.of());
    }

    @Nonnull
    @Override
    public InfoItemsPage<CommentsInfoItem> getPage(@Nonnull final Page page) {
        return InfoItemsPage.emptyPage();
    }

    @javax.annotation.Nullable
    private String extractIdentifier() {
        final String url = getLinkHandler().getOriginalUrl();
        return InternetArchiveUtils.extractIdentifierFromUrl(url);
    }

    private CommentsInfoItem reviewToComment(final JsonObject review) {
        final String reviewer = InternetArchiveUtils.stringOrEmpty(review, "reviewer").isEmpty()
                ? "Anonymous" : InternetArchiveUtils.stringOrEmpty(review, "reviewer");
        String account = InternetArchiveUtils.stringOrEmpty(review, "reviewer_itemname");
        if (account.isEmpty()) {
            account = reviewer;
        }
        if (account.startsWith("@")) {
            account = account.substring(1);
        }
        String title = stripReviewHtml(InternetArchiveUtils.stringOrEmpty(review, "reviewtitle"));
        String body = stripReviewHtml(InternetArchiveUtils.stringOrEmpty(review, "reviewbody"));
        String message;
        if (title.isEmpty()) {
            message = body;
        } else if (body.isEmpty()) {
            message = title;
        } else {
            message = title + "\n\n" + body;
        }
        final String url = getLinkHandler().getOriginalUrl() == null ? "" : getLinkHandler().getOriginalUrl();
        final CommentsInfoItem item = new CommentsInfoItem(getServiceId(), url, reviewer);
        item.setCommentId(InternetArchiveUtils.stringOrEmpty(review, "id").isEmpty()
                ? InternetArchiveUtils.stringOrEmpty(review, "reviewdate") + reviewer
                : InternetArchiveUtils.stringOrEmpty(review, "id"));
        item.setCommentText(new Description(message, Description.PLAIN_TEXT));
        item.setUploaderName(reviewer);
        item.setUploaderId(account);
        item.setUploaderUrl(InternetArchiveUtils.BASE_URL + "/@"
                + InternetArchiveUtils.urlEncode(account));
        if (!InternetArchiveUtils.stringOrEmpty(review, "reviewer_itemname").isEmpty()) {
            item.setUploaderAvatarUrl(InternetArchiveUtils.BASE_URL + "/services/img/@"
                    + InternetArchiveUtils.urlEncode(account));
        }
        final String raw = !InternetArchiveUtils.stringOrEmpty(review, "reviewdate").isEmpty()
                ? InternetArchiveUtils.stringOrEmpty(review, "reviewdate")
                : InternetArchiveUtils.stringOrEmpty(review, "createdate");
        if (!raw.isEmpty()) {
            item.setTextualUploadDate(raw);
            final java.time.OffsetDateTime parsed = InternetArchiveUtils.parseDate(raw);
            if (parsed != null) {
                item.setUploadDate(new org.schabi.newpipe.extractor.localization.DateWrapper(parsed));
            }
        }

        return item;
    }

    static String stripReviewHtml(@javax.annotation.Nullable final String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        return input
                .replaceAll("(?i)<\\s*br\\s*/?>", "\n")
                .replaceAll("(?i)</\\s*p\\s*>", "\n")
                .replaceAll("<[^>]+>", "")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#039;", "'")
                .replace("&apos;", "'")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .trim();
    }
}
