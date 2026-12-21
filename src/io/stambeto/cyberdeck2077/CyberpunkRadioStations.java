package io.stambeto.cyberdeck2077;

/** All 15 official Cyberpunk 2077 radio stations mapped to verified in-game soundtrack playlists on YouTube Music. */
final class CyberpunkRadioStations {
    static final Station[] ALL = {
        new Station(
            "88.9", "Pacific Dreams", "Chill Lounge / Instrumental",
            "Chill lounge and instrumental atmospheres.",
            R.drawable.radio_pacific_dreams,
            "PLs1H9tARINqfrx8iE3nFM9PSPVVUdYvcu", "V_nNA1fH6nM"
        ),
        new Station(
            "89.3", "Radio Vexelstrom", "Rock & EDM",
            "Aggressive rock, industrial and EDM.",
            R.drawable.radio_vexelstrom,
            "PLs1H9tARINqepfepzhvsSKSpKTziVFjrv", "DIUzoDj0STc"
        ),
        new Station(
            "89.7", "Growl FM", "Community Mix • Update 2.0",
            "Community-made tracks; DJ Ash voiced by Sasha Grey (Update 2.0).",
            R.drawable.radio_growl_fm,
            "PLs1H9tARINqdR5uBnZh_0UW8Pk8IFcXTo", "Xre14t2DnJE"
        ),
        new Station(
            "91.9", "Royal Blue Radio", "Jazz",
            "Nocturnal Night City jazz.",
            R.drawable.radio_royal_blue,
            "PLs1H9tARINqc-IRtGd5vK3W205zFtBBrx", "vuYZhjtnExk"
        ),
        new Station(
            "92.9", "Night FM", "Electronic Instrumental",
            "Futuristic electronic instrumental.",
            R.drawable.radio_night_fm,
            "PLs1H9tARINqfDZ8iwVqcJyHzeHAPg5ETy", "3bkTTJ_NPVQ"
        ),
        new Station(
            "95.2", "Samizdat Radio", "Club / Electronic Beats",
            "Underground club and electronic beats.",
            R.drawable.radio_samizdat,
            "PLs1H9tARINqcdjPbWSZfm-EB8EhIu6iMO", "f6avBqwkX1I"
        ),
        new Station(
            "96.1", "Ritual FM", "Heavy Metal",
            "Heavy metal and extreme underground metal.",
            R.drawable.radio_ritual_fm,
            "PLs1H9tARINqfDKZuGkxy8Ooz3WJCSikpy", "AtPyeVr9ByI"
        ),
        new Station(
            "98.7", "Body Heat Radio", "Pop",
            "Neon pop and Night City synth hits.",
            R.drawable.radio_body_heat,
            "PLs1H9tARINqdQMb8RGnSlBS5MqoEyyihF", "PkJqtTnPJn4"
        ),
        new Station(
            "99.9", "Impulse", "DJ Set • Update 2.0",
            "Long DJ set by Idris Elba (Update 2.0).",
            R.drawable.radio_impulse,
            "PLD7VamogYhKQtTJ92dNZ7eywwBu09ONmQ", "3h8SoIig85o"
        ),
        new Station(
            "101.9", "The Dirge", "Hip-Hop & Rap",
            "Underground hip-hop and rap.",
            R.drawable.radio_the_dirge,
            "PLs1H9tARINqcadB-rIh8KaouhwmH2h5FI", "42Pi2jnCi5w"
        ),
        new Station(
            "102.0", "HKGN 102.0 FM", "Edgerunners • Update 2.5",
            "Tracks from Cyberpunk: Edgerunners (Update 2.5).",
            R.drawable.radio_hkgn_fm,
            "PLl-vhnGPY7cpGmDrC1P5qzY9QebtwuYAe", "ct4UkZJ19ls"
        ),
        new Station(
            "103.5", "Radio PEBKAC", "Techno",
            "Underground techno and acid electronics.",
            R.drawable.radio_pebkac,
            "PLs1H9tARINqcuBGUo9a57kKbp3CATV7lU", "XV1VkzXpRnM"
        ),
        new Station(
            "106.9", "30 Principales", "Latin Hip-Hop & Reggae",
            "Latin hip-hop, reggaeton and reggae.",
            R.drawable.radio_principales,
            "PLs1H9tARINqetsTtOCL4k-sECWQA-QeiE", "57z7huwHSNg"
        ),
        new Station(
            "107.3", "Morro Rock Radio", "Rock",
            "Rock and punk; hosted by Maximum Mike.",
            R.drawable.radio_morro_rock,
            "PLs1H9tARINqejJDpI3O6f-goOGqSsyj3p", "kOjaxcaEPnk"
        ),
        new Station(
            "107.5", "Dark Star", "Dark Electronic • Update 2.0",
            "Dark electronic, includes Idris Elba tracks (Update 2.0).",
            R.drawable.radio_dark_star,
            "PLs1H9tARINqePNAj2qfmibGeRf3kJYwr-", "egjNbyqhGgs"
        )
    };

    static int clamp(int index) {
        int n = ALL.length;
        return ((index % n) + n) % n;
    }

    static Station get(int index) {
        return ALL[clamp(index)];
    }

    static final class Station {
        final String frequency;
        final String name;
        final String genre;
        final String description;
        final int artRes;
        final String playlistId;
        final String firstVideoId;

        Station(String frequency, String name, String genre, String description,
                int artRes, String playlistId, String firstVideoId) {
            this.frequency = frequency;
            this.name = name;
            this.genre = genre;
            this.description = description;
            this.artRes = artRes;
            this.playlistId = playlistId;
            this.firstVideoId = firstVideoId;
        }

        String displayTitle() {
            if (name.contains(frequency)) return name;
            return frequency + " " + name;
        }

        String freqBadge() {
            return frequency + " FM";
        }

        String ytMusicPlayUrl() {
            return "https://music.youtube.com/watch?v=" + firstVideoId + "&list=" + playlistId;
        }

        String ytPlaylistUrl() {
            return "https://www.youtube.com/watch?v=" + firstVideoId + "&list=" + playlistId;
        }
    }

    private CyberpunkRadioStations() { }
}
