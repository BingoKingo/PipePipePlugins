package io.github.bingokingo.streetvoice;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.IsoFields;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

final class StreetVoiceCharts {
    static final int PAGE_SIZE = 12;
    static final int TOTAL_WEEKS = 52;
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    static final List<String> CHART_SLUGS = List.of("all", "rock", "folk", "hip_hop", "urban",
            "electronic", "explore", "ai_generated");

    private StreetVoiceCharts() {
    }

    static final class WeekEntry {
        final String slug;
        final int year;
        final int week;
        final String label;
        final String url;
        final String channelId;

        private WeekEntry(final String slug, final int year, final int week, final String label,
                          final String url, final String channelId) {
            this.slug = slug;
            this.year = year;
            this.week = week;
            this.label = label;
            this.url = url;
            this.channelId = channelId;
        }
    }

    static String slugForKiosk(@Nullable final String kioskId) {
        if (kioskId == null) {
            return "all";
        }
        switch (kioskId) {
            case "搖滾":
                return "rock";
            case "民謠":
                return "folk";
            case "嘻哈":
                return "hip_hop";
            case "都會":
                return "urban";
            case "電子":
                return "electronic";
            case "探索":
                return "explore";
            case "AI生成":
                return "ai_generated";
            case "Trending":
            case "總榜":
            default:
                return "all";
        }
    }

    static String nameForSlug(@Nullable final String slug) {
        if (slug == null) {
            return "總榜";
        }
        switch (slug) {
            case "rock":
                return "搖滾";
            case "folk":
                return "民謠";
            case "hip_hop":
                return "嘻哈";
            case "urban":
                return "都會";
            case "electronic":
                return "電子";
            case "explore":
                return "探索";
            case "ai_generated":
                return "AI生成";
            case "all":
            default:
                return "總榜";
        }
    }

    static List<WeekEntry> weeks(final String slug, final int offset) {
        final List<WeekEntry> entries = new ArrayList<>();
        final LocalDate firstMonday = latestMonday();
        final int start = Math.max(0, offset);
        final int end = Math.min(TOTAL_WEEKS, start + PAGE_SIZE);
        for (int i = start; i < end; i++) {
            final LocalDate monday = firstMonday.minusWeeks(i);
            final int year = monday.get(IsoFields.WEEK_BASED_YEAR);
            final int week = monday.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
            final LocalDate sunday = monday.plusDays(6);
            final String label = year + " 第 " + week + " 週 "
                    + monday.format(DATE_FORMAT) + "～" + sunday.format(DATE_FORMAT);
            entries.add(new WeekEntry(slug, year, week, label, weeklyUrl(slug, year, week),
                    channelId(slug, year, week)));
        }
        return entries;
    }

    static boolean hasMoreWeeks(final int offset) {
        return offset + PAGE_SIZE < TOTAL_WEEKS;
    }

    static String landingUrl(final String slug) {
        return StreetVoiceUtils.BASE_URL + "/music/charts/weekly/" + slug + "/";
    }

    static String latestWeeklyUrl(final String slug) {
        final List<WeekEntry> entries = weeks(slug, 0);
        return entries.isEmpty() ? landingUrl(slug) : entries.get(0).url;
    }

    static String weeklyUrl(final String slug, final int year, final int week) {
        return StreetVoiceUtils.BASE_URL + "/music/charts/weekly/" + year + "/" + week + "/"
                + slug + "/";
    }

    static String realtimeUrl(final String slug) {
        return StreetVoiceUtils.BASE_URL + "/music/charts/realtime/" + slug + "/";
    }

    static String channelId(final String slug, final int year, final int week) {
        return "chart/" + slug + "/" + year + "/" + week;
    }

    static String realtimeChannelId(final String slug) {
        return "chart/" + slug + "/realtime";
    }

    static String weekLabel(final int year, final int week) {
        final LocalDate monday = LocalDate.of(year, 1, 4)
                .with(WeekFields.ISO.weekOfWeekBasedYear(), week)
                .with(WeekFields.ISO.dayOfWeek(), 1);
        final LocalDate sunday = monday.plusDays(6);
        return year + " 第 " + week + " 週 " + monday.format(DATE_FORMAT) + "～"
                + sunday.format(DATE_FORMAT);
    }

    private static LocalDate latestMonday() {
        final LocalDate yesterday = LocalDate.now().minusDays(1);
        return yesterday.with(WeekFields.ISO.dayOfWeek(), 1);
    }
}
