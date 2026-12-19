package io.github.bingokingo.streetvoice;

import java.util.List;

final class StreetVoiceCategories {
    static final List<Integer> IDS = List.of(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13,
            14, 15, 16, 17, 18, 19, 20, 21);

    private StreetVoiceCategories() {
    }

    static String name(final int id) {
        switch (id) {
            case 0: return "全部類型";
            case 1: return "搖滾";
            case 2: return "嘻哈／饒舌";
            case 3: return "電子";
            case 4: return "流行";
            case 5: return "民謠";
            case 6: return "創作歌手";
            case 7: return "另類";
            case 8: return "後搖滾";
            case 9: return "金屬";
            case 10: return "龐克";
            case 11: return "雷鬼／放克";
            case 12: return "R&B／靈魂";
            case 13: return "古典";
            case 14: return "藍調";
            case 15: return "爵士";
            case 16: return "配樂／新世紀";
            case 17: return "世界";
            case 18: return "宗教";
            case 19: return "ACG";
            case 20: return "舞曲";
            case 21: return "實驗";
            default: return "全部類型";
        }
    }

    static String url(final int id) {
        return url(id, "recommend");
    }

    static String url(final int id, final String scope) {
        final String safeScope = "all".equals(scope) ? "all" : "recommend";
        return StreetVoiceUtils.BASE_URL + "/music/browse/" + id + "/" + safeScope + "/latest/";
    }

    static String channelId(final int id) {
        return channelId(id, "recommend");
    }

    static String channelId(final int id, final String scope) {
        final String safeScope = "all".equals(scope) ? "all" : "recommend";
        return "category/" + id + "/" + safeScope;
    }

    static int parseChannelId(final String id) {
        if (id != null && id.startsWith("category/")) {
            final String[] parts = id.substring("category/".length()).split("/");
            try {
                return Integer.parseInt(parts[0]);
            } catch (final NumberFormatException ignored) {
                return 0;
            }
        }
        return 0;
    }

    static String parseScope(final String id) {
        if (id != null && id.startsWith("category/")) {
            final String[] parts = id.substring("category/".length()).split("/");
            if (parts.length > 1 && "all".equals(parts[1])) {
                return "all";
            }
        }
        return "recommend";
    }
}
