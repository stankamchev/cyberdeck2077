package io.stambeto.cyberdeck2077;

final class RadioContract {
    static final String PREFS = "night_fm";
    static final String ACTION_STATE = "io.stambeto.cyberdeck2077.RADIO_STATE";
    static final String ACTION_PREVIOUS = "io.stambeto.cyberdeck2077.RADIO_PREVIOUS";
    static final String ACTION_TOGGLE = "io.stambeto.cyberdeck2077.RADIO_TOGGLE";
    static final String ACTION_NEXT = "io.stambeto.cyberdeck2077.RADIO_NEXT";

    static final int STATE_IDLE = 0;
    static final int STATE_LOADING = 1;
    static final int STATE_PLAYING = 2;

    static final String KEY_STATION_INDEX = "selectedStation";
    static final String KEY_STATE = "playbackState";
    static final String KEY_TITLE = "title";
    static final String KEY_ARTIST = "artist";
    static final String KEY_NEEDS_RETUNE = "needsRetune";
    static final String KEY_LOADING_SINCE = "loadingSince";

    private RadioContract() { }
}
