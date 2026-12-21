package io.stambeto.cyberdeck2077;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.widget.RemoteViews;

/** Custom Cyberpunk 2077 radio widget with station art, live blue/pink EQ bars, and YouTube Music sync. */
public final class RadioWidgetProvider extends AppWidgetProvider {
    private static final int W = 1000;
    private static final int H = 460;

    @Override public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        updateAll(ctx, mgr, ids);
    }

    @Override public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        String action = intent == null ? null : intent.getAction();
        if (RadioContract.ACTION_PREVIOUS.equals(action)
                || RadioContract.ACTION_TOGGLE.equals(action)
                || RadioContract.ACTION_NEXT.equals(action)) {
            RadioMediaListenerService.handleControl(ctx, action);
        } else if (RadioContract.ACTION_STATE.equals(action)
                || "io.stambeto.cyberdeck2077.REFRESH_ALL".equals(action)) {
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            updateAll(ctx, mgr, mgr.getAppWidgetIds(new ComponentName(ctx, RadioWidgetProvider.class)));
        }
    }

    private static PendingIntent controlPi(Context ctx, String action, int code) {
        Intent i = new Intent(ctx, RadioWidgetProvider.class).setAction(action);
        return PendingIntent.getBroadcast(ctx, code, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void updateAll(Context ctx, AppWidgetManager mgr, int[] ids) {
        if (ids == null || ids.length == 0) return;

        SharedPreferences p = ctx.getSharedPreferences(RadioContract.PREFS, Context.MODE_PRIVATE);
        int stationIdx = CyberpunkRadioStations.clamp(p.getInt(RadioContract.KEY_STATION_INDEX, 0));
        int state = p.getInt(RadioContract.KEY_STATE, RadioContract.STATE_IDLE);
        long loadingSince = p.getLong(RadioContract.KEY_LOADING_SINCE, 0L);
        if (state == RadioContract.STATE_LOADING && loadingSince > 0L
                && System.currentTimeMillis() - loadingSince > 20000L) {
            state = RadioContract.STATE_IDLE;
            p.edit().putInt(RadioContract.KEY_STATE, RadioContract.STATE_IDLE)
                    .putLong(RadioContract.KEY_LOADING_SINCE, 0L).apply();
        }
        String title = p.getString(RadioContract.KEY_TITLE, "");
        String artist = p.getString(RadioContract.KEY_ARTIST, "");

        CyberpunkRadioStations.Station station = CyberpunkRadioStations.get(stationIdx);
        Bitmap stationArt = BitmapFactory.decodeResource(ctx.getResources(), station.artRes);
        Bitmap panel = render(ctx, station, title, artist, state, stationArt);

        Intent open = new Intent(ctx, NightFmActivity.class);
        PendingIntent openPi = PendingIntent.getActivity(ctx, 2078, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent prevPi = controlPi(ctx, RadioContract.ACTION_PREVIOUS, 2079);
        PendingIntent togglePi = controlPi(ctx, RadioContract.ACTION_TOGGLE, 2080);
        PendingIntent nextPi = controlPi(ctx, RadioContract.ACTION_NEXT, 2081);

        for (int id : ids) {
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_radio);
            rv.setImageViewBitmap(R.id.img_radio, panel);

            rv.setViewVisibility(R.id.radio_eq_idle, state == RadioContract.STATE_IDLE ? View.VISIBLE : View.GONE);
            rv.setViewVisibility(R.id.radio_eq_loading, state == RadioContract.STATE_LOADING ? View.VISIBLE : View.GONE);
            rv.setViewVisibility(R.id.radio_eq_playing, state == RadioContract.STATE_PLAYING ? View.VISIBLE : View.GONE);

            rv.setOnClickPendingIntent(R.id.root_radio, openPi);
            rv.setOnClickPendingIntent(R.id.radio_previous, prevPi);
            rv.setOnClickPendingIntent(R.id.radio_toggle, togglePi);
            rv.setOnClickPendingIntent(R.id.radio_next, nextPi);
            mgr.updateAppWidget(id, rv);
        }
    }

    private static Bitmap render(Context ctx, CyberpunkRadioStations.Station station,
                                 String trackTitle, String trackArtist,
                                 int state, Bitmap art) {
        Bitmap bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bitmap);
        CyberStyle.drawHudPanel(c, W, H, 7f, 27f, 4f);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        // Header bar (y = 0..64)
        p.setColor(CyberStyle.MAGENTA);
        c.drawRect(26, 29, 72, 37, p);

        p.setTypeface(CyberStyle.fontMono(ctx));
        p.setTextSize(19);
        p.setLetterSpacing(0.10f);
        p.setColor(CyberStyle.YELLOW);
        c.drawText("RADIO // NIGHT FM", 86, 47, p);

        int dotCol;
        String badge;
        if (state == RadioContract.STATE_PLAYING) {
            dotCol = CyberStyle.GREEN;
            badge = "ON AIR";
        } else if (state == RadioContract.STATE_LOADING) {
            dotCol = CyberStyle.AMBER;
            badge = "LOADING";
        } else {
            dotCol = CyberStyle.MUTED;
            badge = "STANDBY";
        }
        p.setTextSize(15);
        p.setLetterSpacing(0.08f);
        p.setTextAlign(Paint.Align.RIGHT);
        p.setColor(dotCol);
        float badgeW = p.measureText(badge);
        c.drawText(badge, 968, 46, p);
        p.setTextAlign(Paint.Align.LEFT);
        c.drawCircle(968 - badgeW - 16, 40, 6.5f, p);

        // Actual Cyberpunk station artwork (x = 32..212, y = 72..252, 180 x 180)
        float ax = 32, ay = 72, as = 180;
        p.setColor(0xFF0A0E18);
        c.drawRoundRect(ax, ay, ax + as, ay + as, 6, 6, p);
        if (art != null) {
            c.drawBitmap(art, null, new RectF(ax + 2, ay + 2, ax + as - 2, ay + as - 2), p);
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3f);
        p.setColor(state == RadioContract.STATE_PLAYING ? CyberStyle.CYAN
                : (state == RadioContract.STATE_LOADING ? CyberStyle.AMBER : CyberStyle.CONTROL));
        c.drawRoundRect(ax, ay, ax + as, ay + as, 6, 6, p);
        p.setStyle(Paint.Style.FILL);

        // Track & station info (x = 236..966)
        String primaryLine;
        String secondaryLine;
        String tertiaryLine;
        if (state == RadioContract.STATE_LOADING) {
            primaryLine = station.name.toUpperCase();
            secondaryLine = "TUNING " + station.freqBadge() + "  //  BUFFERING...";
            tertiaryLine = station.genre.toUpperCase();
        } else if (state == RadioContract.STATE_PLAYING && trackTitle != null && !trackTitle.isEmpty()) {
            primaryLine = trackTitle;
            secondaryLine = (trackArtist != null && !trackArtist.isEmpty())
                    ? trackArtist : station.displayTitle();
            tertiaryLine = station.displayTitle().toUpperCase() + "  //  " + station.genre.toUpperCase();
        } else {
            primaryLine = station.name.toUpperCase();
            secondaryLine = station.freqBadge() + "  //  " + station.genre.toUpperCase();
            tertiaryLine = station.description;
        }

        p.setTypeface(CyberStyle.fontChakra(ctx));
        p.setTextSize(37);
        p.setLetterSpacing(0.03f);
        p.setColor(CyberStyle.TEXT);
        c.drawText(clip(primaryLine, p, 728), 236, 113, p);

        p.setTypeface(CyberStyle.fontMono(ctx));
        p.setTextSize(20);
        p.setLetterSpacing(0.05f);
        p.setColor(state == RadioContract.STATE_LOADING ? CyberStyle.AMBER : CyberStyle.CYAN);
        c.drawText(clip(secondaryLine, p, 728), 236, 148, p);

        p.setTextSize(15);
        p.setLetterSpacing(0.04f);
        p.setColor(CyberStyle.MUTED);
        c.drawText(clip(tertiaryLine, p, 728), 236, 179, p);

        // Recessed bay behind the animated ViewFlipper blue/pink equalizer (x = 234..968, y = 196..258)
        p.setColor(0xAA060912);
        c.drawRoundRect(234, 196, 968, 258, 5, 5, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.5f);
        p.setColor(0x88293044);
        c.drawRoundRect(234, 196, 968, 258, 5, 5, p);
        p.setStyle(Paint.Style.FILL);

        // Dedicated transport controls row (y = 276..364) — strictly above footer!
        boolean showPause = (state == RadioContract.STATE_PLAYING || state == RadioContract.STATE_LOADING);
        drawControlButton(ctx, c, p, 32, 276, 330, 364, "|◀", "PREV", false, CyberStyle.YELLOW);
        drawControlButton(ctx, c, p, 344, 276, 656, 364,
                showPause ? "Ⅱ" : "▶",
                state == RadioContract.STATE_LOADING ? "PAUSE • LOADING" : (showPause ? "PAUSE" : "PLAY"),
                true,
                state == RadioContract.STATE_LOADING ? CyberStyle.AMBER
                        : (showPause ? CyberStyle.MAGENTA : CyberStyle.CYAN));
        drawControlButton(ctx, c, p, 670, 276, 968, 364, "▶|", "NEXT", false, CyberStyle.YELLOW);

        // Footer divider & clean status strip (y = 382..446)
        p.setColor(CyberStyle.CONTROL);
        c.drawRect(26, 382, 974, 384, p);

        p.setTypeface(CyberStyle.fontMono(ctx));
        p.setTextSize(16);
        p.setLetterSpacing(0.08f);
        String footerText;
        int footerCol;
        if (state == RadioContract.STATE_PLAYING) {
            footerText = "STREAM // CONNECTED";
            footerCol = CyberStyle.GREEN;
        } else if (state == RadioContract.STATE_LOADING) {
            footerText = "STREAM // CONNECTING...";
            footerCol = CyberStyle.AMBER;
        } else {
            footerText = "TAP PLAY TO TUNE IN";
            footerCol = CyberStyle.YELLOW;
        }
        p.setColor(footerCol);
        c.drawText(footerText, 36, 424, p);

        p.setTextAlign(Paint.Align.RIGHT);
        p.setColor(CyberStyle.CYAN);
        c.drawText(station.freqBadge() + "  //  2077", 964, 424, p);
        p.setTextAlign(Paint.Align.LEFT);

        return bitmap;
    }

    private static void drawControlButton(Context ctx, Canvas c, Paint p,
                                          float x0, float y0, float x1, float y1,
                                          String glyph, String label, boolean primary, int accent) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(primary ? 0xE6141C2E : 0xCC0D1220);
        c.drawRoundRect(x0, y0, x1, y1, 6, 6, p);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(primary ? 2.5f : 1.5f);
        p.setColor(primary ? accent : CyberStyle.CONTROL);
        c.drawRoundRect(x0, y0, x1, y1, 6, 6, p);
        p.setStyle(Paint.Style.FILL);

        float cx = (x0 + x1) * 0.5f;
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(CyberStyle.fontChakra(ctx));
        p.setTextSize(primary ? 34 : 26);
        p.setLetterSpacing(0f);
        p.setColor(accent);
        c.drawText(glyph, cx, y0 + 46, p);

        p.setTypeface(CyberStyle.fontMono(ctx));
        p.setTextSize(14);
        p.setLetterSpacing(0.08f);
        p.setColor(primary ? CyberStyle.TEXT : CyberStyle.MUTED);
        c.drawText(label, cx, y0 + 74, p);
        p.setTextAlign(Paint.Align.LEFT);
    }

    private static String clip(String value, Paint p, float maxWidth) {
        String s = value == null || value.isEmpty() ? "NIGHT CITY SIGNAL" : value;
        if (p.measureText(s) <= maxWidth) return s;
        while (s.length() > 1 && p.measureText(s + "…") > maxWidth) {
            s = s.substring(0, s.length() - 1);
        }
        return s + "…";
    }
}
