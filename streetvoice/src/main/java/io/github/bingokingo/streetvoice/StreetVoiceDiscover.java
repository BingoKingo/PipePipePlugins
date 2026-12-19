package io.github.bingokingo.streetvoice;

import java.util.List;

final class StreetVoiceDiscover {
    static final class GenrePlaylist {
        final String id;
        final String name;
        final String url;

        private GenrePlaylist(final String id, final String name, final String url) {
            this.id = id;
            this.name = name;
            this.url = url;
        }
    }

    static final List<GenrePlaylist> GENRE_PLAYLISTS = List.of(
            new GenrePlaylist("672474", "搖滾推薦歌單",
                    StreetVoiceUtils.BASE_URL + "/svmusic/playlists/672474/"),
            new GenrePlaylist("672478", "嘻哈推薦歌單",
                    StreetVoiceUtils.BASE_URL + "/svmusic/playlists/672478/"),
            new GenrePlaylist("672479", "電子推薦歌單",
                    StreetVoiceUtils.BASE_URL + "/svmusic/playlists/672479/"),
            new GenrePlaylist("672480", "流行推薦歌單",
                    StreetVoiceUtils.BASE_URL + "/svmusic/playlists/672480/"),
            new GenrePlaylist("672481", "民謠推薦歌單",
                    StreetVoiceUtils.BASE_URL + "/svmusic/playlists/672481/"),
            new GenrePlaylist("672482", "創作歌手推薦歌單",
                    StreetVoiceUtils.BASE_URL + "/svmusic/playlists/672482/"),
            new GenrePlaylist("672483", "另類推薦歌單",
                    StreetVoiceUtils.BASE_URL + "/svmusic/playlists/672483/"),
            new GenrePlaylist("672484", "後搖滾推薦歌單",
                    StreetVoiceUtils.BASE_URL + "/svmusic/playlists/672484/"));

    private StreetVoiceDiscover() {
    }
}
