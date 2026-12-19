package io.github.bingokingo.streetvoice;

import java.util.List;

import javax.annotation.Nullable;

final class StreetVoicePlaylistSections {
    static final List<String> IDS = List.of("1", "chillouttree", "DJ", "campus", "2style",
            "situation", "7");

    private StreetVoicePlaylistSections() {
    }

    static String name(@Nullable final String id) {
        if (id == null) {
            return "特別企劃";
        }
        switch (id) {
            case "1":
                return "特別企劃";
            case "chillouttree":
                return "小樹精選";
            case "DJ":
                return "駐站DJ";
            case "campus":
                return "校園推廣";
            case "2style":
                return "熱推";
            case "situation":
                return "情境";
            case "7":
                return "街頭自選集";
            default:
                return "特別企劃";
        }
    }

    static String description(@Nullable final String id) {
        if (id == null) {
            return "";
        }
        switch (id) {
            case "1":
                return "大海航行靠舵手，鍵盤樂評有街聲，各種音樂主題、時事、節日、音樂節歌單都在這裡。";
            case "chillouttree":
                return "想聽站上精選之最？快來聽聽由音樂總監小樹為您挑選的必聽推薦，不定期更新！";
            case "DJ":
                return "「這樣的時代與這樣的歌，你有沒有聽過？」街聲特約音樂人駐站選歌，更多元的觀點和更新鮮的選樂口味！";
            case "campus":
                return "青春！熱血！校園活動精選歌單，他們唱的都是我們時代的歌！";
            case "2style":
                return "街聲熱推 TOP 50，訂閱各分類歌單，最流行的歌曲現在就跟上！";
            case "situation":
                return "選個和你現在心情相符的情境，和音樂一起散步一起旅行，一起發呆一起看雨，不管你做任何事情，讓音樂在你身邊陪你。";
            case "7":
                return "會員私房歌單精選大公開！愛聽音樂的你快來設計自己的主題歌單，就有機會入選街頭大DJ！";
            default:
                return "";
        }
    }

    static String url(@Nullable final String id) {
        return StreetVoiceUtils.BASE_URL + "/music/playlist/section/"
                + (id == null ? "1" : id) + "/";
    }

    static String channelId(@Nullable final String id) {
        return "playlist-section/" + (id == null ? "1" : id);
    }

    static String parseChannelId(@Nullable final String id) {
        if (id != null && id.startsWith("playlist-section/")) {
            final String sectionId = id.substring("playlist-section/".length()).trim();
            if (!sectionId.isEmpty() && !sectionId.contains("/")) {
                return sectionId;
            }
        }
        return "1";
    }
}
