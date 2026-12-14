package org.pipepipe.plugins.redbulltv;

import com.grack.nanojson.JsonObject;

import javax.annotation.Nullable;

final class RedBullTvUrls {
    private RedBullTvUrls() {
    }

    static String videoUrl(@Nullable final JsonObject item, final String uriSlug,
                           @Nullable String type, final String id) {
        String slug = uriSlug;
        boolean useDefaultLocale = false;
        String resolvedType = type;
        if (slug == null || slug.isEmpty()) {
            if (item != null) {
                final JsonObject reference = RedBullTvUtils.objectOrNull(item, "reference");
                slug = RedBullTvUtils.stringOrEmpty(reference, "uriSlug");
                if (resolvedType == null || resolvedType.isEmpty()) {
                    resolvedType = RedBullTvUtils.stringOrEmpty(reference, "type");
                }
            }
            if (slug == null || slug.isEmpty()) {
                return RedBullTvUtils.BASE_URL;
            }
            useDefaultLocale = true;
        }

        final String urlPrefix = useDefaultLocale ? "int-en" : urlLocaleFromItem(item);
        final String safeType = resolvedType == null ? "" : resolvedType;

        String pathSegment = "videos";
        if ("episode".equals(safeType) || (id != null && id.contains("episode-videos"))) {
            pathSegment = "episodes";
        } else if ("film".equals(safeType)) {
            pathSegment = "films";
        } else if ("show".equals(safeType)) {
            pathSegment = "shows";
        } else if ("event".equals(safeType)) {
            pathSegment = "events";
        } else if ("live-videos".equals(safeType) || "videoLive".equals(safeType)) {
            pathSegment = "live";
        }
        return RedBullTvUtils.BASE_URL + "/" + urlPrefix + "/" + pathSegment + "/" + slug;
    }

    private static String urlLocaleFromItem(@Nullable final JsonObject item) {

        String id = item == null ? "" : RedBullTvUtils.stringOrEmpty(item, "id");
        if (id.isEmpty() && item != null) {
            final JsonObject reference = RedBullTvUtils.objectOrNull(item, "reference");
            id = RedBullTvUtils.stringOrEmpty(reference, "id");
        }
        final String[] parts = id.split(":");
        if (parts.length >= 5 && !parts[parts.length - 1].isEmpty()) {
            final String apiLocale = parts[parts.length - 1];
            return convertApiLocaleToUrlLocale(apiLocale);
        }
        return "int-en";
    }

    static String convertApiLocaleToUrlLocale(final String apiLocale) {

        if (apiLocale == null || apiLocale.isEmpty()) {
            return "int-en";
        }
        final String[] parts = apiLocale.split("-");
        if (parts.length == 2) {
            String language = parts[0].toLowerCase(java.util.Locale.ROOT);
            String country = parts[1].toLowerCase(java.util.Locale.ROOT);
            if ("int".equals(country)) {
                return "int-" + language;
            }
            return country + "-" + language;
        }
        return apiLocale.toLowerCase(java.util.Locale.ROOT);
    }

    static String convertUrlLocaleToApiLocale(final String urlLocale) {
        if (urlLocale == null || urlLocale.isEmpty()) {
            return "en-INT";
        }
        final String[] parts = urlLocale.split("-");
        if (parts.length == 2) {
            String country = parts[0];
            String language = parts[1];
            if ("int".equals(country)) {
                return language + "-INT";
            }
            return language + "-" + country.toUpperCase(java.util.Locale.ROOT);
        }
        return urlLocale;
    }
}
