package io.stambeto.cyberdeck2077;

import android.app.Notification;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.List;

/** Syncs Cyberpunk 2077 playlist playback from YouTube Music / YouTube into the widget and app. */
public final class RadioMediaListenerService extends NotificationListenerService {
    private static final String PKG_YT_MUSIC = "com.google.android.apps.youtube.music";
    private static final String PKG_YOUTUBE = "com.google.android.youtube";
    private static final String PKG_SPOTIFY = "com.spotify.music";

    private static volatile boolean connected = false;
    private static volatile MediaController activeController = null;
    private static volatile String activePackage = "";
    private static MediaController.Callback controllerCallback = null;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private MediaSessionManager sessionManager;
    private MediaSessionManager.OnActiveSessionsChangedListener sessionsListener;

    static boolean isListenerEnabled(Context ctx) {
        if (connected) return true;
        try {
            String flat = Settings.Secure.getString(ctx.getContentResolver(), "enabled_notification_listeners");
            return flat != null && flat.contains(ctx.getPackageName());
        } catch (Exception e) {
            return false;
        }
    }

    static boolean isSupportedPackage(String pkg) {
        return PKG_YT_MUSIC.equals(pkg) || PKG_YOUTUBE.equals(pkg) || PKG_SPOTIFY.equals(pkg);
    }

    @Override public void onListenerConnected() {
        super.onListenerConnected();
        connected = true;
        setupSessionManager();
        scanActiveNotifications();
        publish(this);
    }

    @Override public void onListenerDisconnected() {
        connected = false;
        teardownSessionManager();
        setController(null, "");
        super.onListenerDisconnected();
    }

    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn != null) updateFromNotification(sbn);
    }

    @Override public void onNotificationRemoved(StatusBarNotification sbn) {
        if (sbn != null && sbn.getPackageName().equals(activePackage)) {
            refreshFromActiveSessions();
        }
    }

    private void setupSessionManager() {
        try {
            sessionManager = (MediaSessionManager) getSystemService(MEDIA_SESSION_SERVICE);
            if (sessionManager == null) return;
            ComponentName cn = new ComponentName(this, RadioMediaListenerService.class);
            sessionsListener = new MediaSessionManager.OnActiveSessionsChangedListener() {
                @Override public void onActiveSessionsChanged(List<MediaController> controllers) {
                    pickController(controllers);
                }
            };
            sessionManager.addOnActiveSessionsChangedListener(sessionsListener, cn, mainHandler);
            pickController(sessionManager.getActiveSessions(cn));
        } catch (Exception ignored) { }
    }

    private void teardownSessionManager() {
        try {
            if (sessionManager != null && sessionsListener != null) {
                sessionManager.removeOnActiveSessionsChangedListener(sessionsListener);
            }
        } catch (Exception ignored) { }
        sessionsListener = null;
    }

    private void refreshFromActiveSessions() {
        try {
            if (sessionManager != null) {
                ComponentName cn = new ComponentName(this, RadioMediaListenerService.class);
                pickController(sessionManager.getActiveSessions(cn));
                return;
            }
        } catch (Exception ignored) { }
        setController(null, "");
        saveState(this, RadioContract.STATE_IDLE, null, null);
    }

    private void scanActiveNotifications() {
        try {
            StatusBarNotification[] active = getActiveNotifications();
            if (active != null) {
                for (StatusBarNotification n : active) {
                    updateFromNotification(n);
                }
            }
        } catch (Exception ignored) { }
    }

    private void pickController(List<MediaController> controllers) {
        MediaController best = null;
        if (controllers != null) {
            for (MediaController mc : controllers) {
                if (mc == null || !isSupportedPackage(mc.getPackageName())) continue;
                PlaybackState ps = mc.getPlaybackState();
                int st = ps == null ? PlaybackState.STATE_NONE : ps.getState();
                if (st == PlaybackState.STATE_PLAYING || st == PlaybackState.STATE_BUFFERING
                        || st == PlaybackState.STATE_CONNECTING) {
                    best = mc;
                    break;
                }
                if (best == null || PKG_YT_MUSIC.equals(mc.getPackageName())) {
                    best = mc;
                }
            }
        }
        if (best != null) {
            setController(best, best.getPackageName());
            syncController(best);
        } else {
            setController(null, "");
            SharedPreferences p = getSharedPreferences(RadioContract.PREFS, MODE_PRIVATE);
            int cur = p.getInt(RadioContract.KEY_STATE, RadioContract.STATE_IDLE);
            long loadingSince = p.getLong(RadioContract.KEY_LOADING_SINCE, 0L);
            if (cur == RadioContract.STATE_LOADING && System.currentTimeMillis() - loadingSince < 12000L) {
                return; // Still waiting for YouTube Music to spin up after tapping Play
            }
            saveState(this, RadioContract.STATE_IDLE, null, null);
        }
    }

    private void updateFromNotification(StatusBarNotification sbn) {
        String pkg = sbn.getPackageName();
        if (!isSupportedPackage(pkg)) return;
        Notification n = sbn.getNotification();
        Object rawToken = (n == null || n.extras == null) ? null : n.extras.get(Notification.EXTRA_MEDIA_SESSION);
        if (!(rawToken instanceof MediaSession.Token)) return;
        try {
            MediaController next = new MediaController(this, (MediaSession.Token) rawToken);
            setController(next, pkg);
            syncController(next);
        } catch (Exception ignored) { }
    }

    private synchronized void setController(final MediaController next, String pkg) {
        if (activeController == next && activePackage.equals(pkg)) return;
        if (activeController != null && controllerCallback != null) {
            try { activeController.unregisterCallback(controllerCallback); } catch (Exception ignored) { }
        }
        activeController = next;
        activePackage = pkg == null ? "" : pkg;
        controllerCallback = (next == null) ? null : new MediaController.Callback() {
            @Override public void onMetadataChanged(MediaMetadata metadata) { syncController(next); }
            @Override public void onPlaybackStateChanged(PlaybackState state) { syncController(next); }
            @Override public void onSessionDestroyed() { refreshFromActiveSessions(); }
        };
        if (next != null && controllerCallback != null) {
            try { next.registerCallback(controllerCallback, mainHandler); } catch (Exception ignored) { }
        }
    }

    private void syncController(MediaController controller) {
        if (controller == null) return;
        try {
            MediaMetadata meta = controller.getMetadata();
            String title = meta == null ? "" : firstNonEmpty(
                    meta.getString(MediaMetadata.METADATA_KEY_TITLE),
                    meta.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE));
            String artist = meta == null ? "" : firstNonEmpty(
                    meta.getString(MediaMetadata.METADATA_KEY_ARTIST),
                    meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST));

            PlaybackState ps = controller.getPlaybackState();
            int mapped = mapPlaybackState(ps);

            // Clean up any "(Cyberpunk 2077 ...)" suffix from YouTube titles so the widget looks ultra-clean
            title = cleanCyberpunkTitle(title);

            SharedPreferences.Editor ed = getSharedPreferences(RadioContract.PREFS, MODE_PRIVATE).edit();
            ed.putInt(RadioContract.KEY_STATE, mapped);
            if (!title.isEmpty()) ed.putString(RadioContract.KEY_TITLE, title);
            ed.putString(RadioContract.KEY_ARTIST, artist);
            if (mapped == RadioContract.STATE_PLAYING) {
                ed.putBoolean(RadioContract.KEY_NEEDS_RETUNE, false);
                ed.putLong(RadioContract.KEY_LOADING_SINCE, 0L);
            } else if (mapped == RadioContract.STATE_LOADING) {
                ed.putLong(RadioContract.KEY_LOADING_SINCE, System.currentTimeMillis());
            }
            ed.apply();
            publish(this);
        } catch (Exception ignored) { }
    }

    private static int mapPlaybackState(PlaybackState ps) {
        if (ps == null) return RadioContract.STATE_IDLE;
        int s = ps.getState();
        if (s == PlaybackState.STATE_PLAYING) return RadioContract.STATE_PLAYING;
        if (s == PlaybackState.STATE_BUFFERING
                || s == PlaybackState.STATE_CONNECTING
                || s == PlaybackState.STATE_SKIPPING_TO_NEXT
                || s == PlaybackState.STATE_SKIPPING_TO_PREVIOUS) {
            return RadioContract.STATE_LOADING;
        }
        return RadioContract.STATE_IDLE;
    }

    private static String cleanCyberpunkTitle(String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        int idx = s.indexOf(" (Cyberpunk");
        if (idx > 2) s = s.substring(0, idx).trim();
        int idx2 = s.indexOf(" — Cyberpunk");
        if (idx2 > 2) s = s.substring(0, idx2).trim();
        return s;
    }

    private static String firstNonEmpty(String a, String b) {
        if (a != null && !a.trim().isEmpty()) return a.trim();
        return b == null ? "" : b.trim();
    }

    private static void saveState(Context ctx, int state, String title, String artist) {
        SharedPreferences.Editor ed = ctx.getSharedPreferences(RadioContract.PREFS, MODE_PRIVATE).edit();
        ed.putInt(RadioContract.KEY_STATE, state);
        if (title != null) ed.putString(RadioContract.KEY_TITLE, title);
        if (artist != null) ed.putString(RadioContract.KEY_ARTIST, artist);
        if (state == RadioContract.STATE_IDLE) ed.putLong(RadioContract.KEY_LOADING_SINCE, 0L);
        ed.apply();
        publish(ctx);
    }

    static void publish(Context ctx) {
        ctx.sendBroadcast(new Intent(RadioContract.ACTION_STATE).setPackage(ctx.getPackageName()));
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, RadioWidgetProvider.class));
        RadioWidgetProvider.updateAll(ctx, mgr, ids);
    }

    /** Launches the exact verified Cyberpunk 2077 station playlist in YouTube Music. */
    static void tuneStation(Context ctx, int index) {
        int clamped = CyberpunkRadioStations.clamp(index);
        CyberpunkRadioStations.Station station = CyberpunkRadioStations.get(clamped);

        ctx.getSharedPreferences(RadioContract.PREFS, MODE_PRIVATE).edit()
                .putInt(RadioContract.KEY_STATION_INDEX, clamped)
                .putInt(RadioContract.KEY_STATE, RadioContract.STATE_LOADING)
                .putString(RadioContract.KEY_TITLE, "")
                .putString(RadioContract.KEY_ARTIST, "")
                .putBoolean(RadioContract.KEY_NEEDS_RETUNE, false)
                .putLong(RadioContract.KEY_LOADING_SINCE, System.currentTimeMillis())
                .apply();
        publish(ctx);

        // Try YouTube Music directly first so it starts playing the station playlist immediately
        Intent ytm = new Intent(Intent.ACTION_VIEW, Uri.parse(station.ytMusicPlayUrl()));
        ytm.setPackage(PKG_YT_MUSIC);
        ytm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            ctx.startActivity(ytm);
            return;
        } catch (Exception ignored) { }

        // Fallback to YouTube / default handler
        Intent yt = new Intent(Intent.ACTION_VIEW, Uri.parse(station.ytPlaylistUrl()));
        yt.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            ctx.startActivity(yt);
        } catch (Exception ignored) {
            saveState(ctx, RadioContract.STATE_IDLE, "", "");
        }
    }

    /** Handles widget & app transport button presses, including Pause while Loading. */
    static void handleControl(Context ctx, String action) {
        SharedPreferences prefs = ctx.getSharedPreferences(RadioContract.PREFS, MODE_PRIVATE);
        int selected = CyberpunkRadioStations.clamp(prefs.getInt(RadioContract.KEY_STATION_INDEX, 0));
        int state = prefs.getInt(RadioContract.KEY_STATE, RadioContract.STATE_IDLE);
        boolean needsRetune = prefs.getBoolean(RadioContract.KEY_NEEDS_RETUNE, true);
        MediaController c = activeController;

        if (RadioContract.ACTION_TOGGLE.equals(action)) {
            if (state == RadioContract.STATE_PLAYING || state == RadioContract.STATE_LOADING) {
                // Pressing PAUSE during PLAYING or LOADING pauses/cancels immediately!
                if (c != null) {
                    try { c.getTransportControls().pause(); } catch (Exception ignored) { }
                }
                saveState(ctx, RadioContract.STATE_IDLE, null, null);
                return;
            }
            // Currently IDLE: resume active Cyberpunk session if same station, else tune station in YouTube Music
            if (c != null && !needsRetune) {
                try {
                    prefs.edit()
                            .putInt(RadioContract.KEY_STATE, RadioContract.STATE_LOADING)
                            .putLong(RadioContract.KEY_LOADING_SINCE, System.currentTimeMillis())
                            .apply();
                    publish(ctx);
                    c.getTransportControls().play();
                    return;
                } catch (Exception ignored) { }
            }
            tuneStation(ctx, selected);
            return;
        }

        if (RadioContract.ACTION_PREVIOUS.equals(action) || RadioContract.ACTION_NEXT.equals(action)) {
            if (state == RadioContract.STATE_PLAYING && c != null) {
                // While actively playing, skip to previous / next Cyberpunk track in the station playlist
                try {
                    prefs.edit()
                            .putInt(RadioContract.KEY_STATE, RadioContract.STATE_LOADING)
                            .putLong(RadioContract.KEY_LOADING_SINCE, System.currentTimeMillis())
                            .apply();
                    publish(ctx);
                    if (RadioContract.ACTION_PREVIOUS.equals(action)) {
                        c.getTransportControls().skipToPrevious();
                    } else {
                        c.getTransportControls().skipToNext();
                    }
                    return;
                } catch (Exception ignored) { }
            }
            // When idle or loading, step the Cyberpunk 2077 station dial on the widget
            int delta = RadioContract.ACTION_PREVIOUS.equals(action) ? -1 : 1;
            int nextIdx = CyberpunkRadioStations.clamp(selected + delta);
            prefs.edit()
                    .putInt(RadioContract.KEY_STATION_INDEX, nextIdx)
                    .putInt(RadioContract.KEY_STATE, RadioContract.STATE_IDLE)
                    .putString(RadioContract.KEY_TITLE, "")
                    .putString(RadioContract.KEY_ARTIST, "")
                    .putBoolean(RadioContract.KEY_NEEDS_RETUNE, true)
                    .putLong(RadioContract.KEY_LOADING_SINCE, 0L)
                    .apply();
            publish(ctx);
        }
    }
}
