package io.stambeto.cyberdeck2077;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.location.Location;
import android.widget.RemoteViews;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import org.json.JSONObject;

public class WeatherWidgetProvider extends AppWidgetProvider {

    private static final String ACTION_REFRESH = "io.stambeto.cyberdeck2077.REFRESH_WEATHER";

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        updateAll(ctx, mgr, ids, true);
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        String a = intent.getAction();
        if (ACTION_REFRESH.equals(a) || "io.stambeto.cyberdeck2077.REFRESH_ALL".equals(a)) {
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, WeatherWidgetProvider.class));
            updateAll(ctx, mgr, ids, true);
        }
    }

    static void updateAll(final Context ctx, final AppWidgetManager mgr, final int[] ids, boolean fetch) {
        if (ids == null || ids.length == 0) return;
        renderAndPush(ctx, mgr, ids);
        if (fetch) {
            final Context appCtx = ctx.getApplicationContext();
            new Thread(() -> {
                try {
                    SharedPreferences sp = CyberStyle.prefs(appCtx);
                    String lat = null;
                    String lon = null;

                    if (CyberStyle.weatherAutoGps(appCtx)) {
                        Location loc = SectorGeoClient.getBestLastLocation(appCtx);
                        if (loc != null) {
                            SectorStore.saveFixIfBetter(appCtx, loc.getLatitude(), loc.getLongitude(), loc.getAccuracy());
                        }
                        if (SectorStore.hasFix(appCtx)) {
                            double uLat = SectorStore.userLat(appCtx);
                            double uLon = SectorStore.userLon(appCtx);
                            lat = String.format(Locale.US, "%.5f", uLat);
                            lon = String.format(Locale.US, "%.5f", uLon);
                            if (SectorStore.sectorCity(appCtx).isEmpty()) {
                                SectorGeoClient.ReverseResult rev = SectorGeoClient.reverseGeocode(uLat, uLon);
                                if (rev != null) SectorStore.savePlace(appCtx, rev.city, rev.area);
                            }
                        }
                    }

                    if (lat == null || lon == null) {
                        String savedLat = sp.getString(CyberStyle.KEY_LAT, "");
                        String savedLon = sp.getString(CyberStyle.KEY_LON, "");
                        if (!savedLat.isEmpty() && !savedLon.isEmpty()) {
                            lat = savedLat;
                            lon = savedLon;
                        }
                    }

                    if (lat == null || lon == null) {
                        AppWidgetManager m = AppWidgetManager.getInstance(appCtx);
                        int[] allIds = m.getAppWidgetIds(new ComponentName(appCtx, WeatherWidgetProvider.class));
                        renderAndPush(appCtx, m, allIds);
                        return;
                    }

                    String urlStr = "https://api.open-meteo.com/v1/forecast?latitude=" + lat
                            + "&longitude=" + lon
                            + "&current=temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m"
                            + "&daily=temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=1";
                    HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
                    conn.setConnectTimeout(6000);
                    conn.setReadTimeout(6000);
                    if (conn.getResponseCode() == 200) {
                        BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                        StringBuilder sb = new StringBuilder();
                        String line;
                        while ((line = br.readLine()) != null) sb.append(line);
                        br.close();
                        JSONObject j = new JSONObject(sb.toString());
                        JSONObject cur = j.getJSONObject("current");
                        JSONObject daily = j.getJSONObject("daily");
                        int temp = (int) Math.round(cur.getDouble("temperature_2m"));
                        int hum = cur.getInt("relative_humidity_2m");
                        int wind = (int) Math.round(cur.getDouble("wind_speed_10m"));
                        int code = cur.getInt("weather_code");
                        int tmax = (int) Math.round(daily.getJSONArray("temperature_2m_max").getDouble(0));
                        int tmin = (int) Math.round(daily.getJSONArray("temperature_2m_min").getDouble(0));
                        sp.edit()
                                .putInt("wx_temp", temp)
                                .putInt("wx_hum", hum)
                                .putInt("wx_wind", wind)
                                .putInt("wx_code", code)
                                .putInt("wx_max", tmax)
                                .putInt("wx_min", tmin)
                                .putBoolean("wx_has", true)
                                .apply();
                        AppWidgetManager m = AppWidgetManager.getInstance(appCtx);
                        int[] allIds = m.getAppWidgetIds(new ComponentName(appCtx, WeatherWidgetProvider.class));
                        renderAndPush(appCtx, m, allIds);
                        ClockCalendarWidgetProvider.updateAll(appCtx, m,
                                m.getAppWidgetIds(new ComponentName(appCtx, ClockCalendarWidgetProvider.class)));
                    }
                    conn.disconnect();
                } catch (Exception ignored) {}
            }).start();
        }
    }

    private static void renderAndPush(Context ctx, AppWidgetManager mgr, int[] ids) {
        Bitmap bmp = render(ctx);
        boolean hasLoc = hasConfiguredLocation(ctx);
        PendingIntent pi;
        if (!hasLoc) {
            Intent open = new Intent(ctx, MainActivity.class);
            pi = PendingIntent.getActivity(ctx, 103, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        } else {
            Intent refresh = new Intent(ctx, WeatherWidgetProvider.class);
            refresh.setAction(ACTION_REFRESH);
            pi = PendingIntent.getBroadcast(ctx, 103, refresh,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        }
        for (int id : ids) {
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_weather);
            rv.setImageViewBitmap(R.id.img_weather, bmp);
            rv.setOnClickPendingIntent(R.id.root_weather, pi);
            mgr.updateAppWidget(id, rv);
        }
    }

    private static boolean hasConfiguredLocation(Context ctx) {
        if (CyberStyle.weatherAutoGps(ctx) && SectorStore.hasFix(ctx)) return true;
        SharedPreferences sp = CyberStyle.prefs(ctx);
        return !sp.getString(CyberStyle.KEY_LAT, "").isEmpty()
                && !sp.getString(CyberStyle.KEY_LON, "").isEmpty();
    }

    private static String codeLabel(int code) {
        if (code == 0) return "CLEAR SKY";
        if (code <= 3) return "CLOUDY";
        if (code <= 48) return "FOG // MIST";
        if (code <= 67) return "RAIN";
        if (code <= 77) return "SNOW";
        if (code <= 82) return "SHOWERS";
        return "STORM";
    }

    static Bitmap render(Context ctx) {
        int W = 480, H = 480;
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        CyberStyle.drawHudPanel(c, W, H, 8f, 24f, 4.5f);
        SharedPreferences sp = CyberStyle.prefs(ctx);
        int temp = sp.getInt("wx_temp", 16);
        int hum = sp.getInt("wx_hum", 66);
        int wind = sp.getInt("wx_wind", 30);
        int code = sp.getInt("wx_code", 0);
        int tmax = sp.getInt("wx_max", 17);
        int tmin = sp.getInt("wx_min", 8);
        boolean hasLoc = hasConfiguredLocation(ctx);
        boolean has = sp.getBoolean("wx_has", false) && hasLoc;

        // Unified Weather-style header: left title, right red stripes + status dot
        CyberStyle.drawWidgetHeader(ctx, c, W,
                "WX // " + CyberStyle.city(ctx),
                true, CyberStyle.RED,
                true, has ? CyberStyle.CYAN : CyberStyle.RED,
                null, 0,
                true);

        // Crisp angular geometric weather icon on top-right
        drawAngularWeatherIcon(c, 356f, 152f, has ? code : 2);

        // Giant crisp ice-white temperature in Rajdhani Bold
        Paint big = new Paint(Paint.ANTI_ALIAS_FLAG);
        big.setTypeface(CyberStyle.fontBold(ctx));
        big.setTextSize(134f);
        CyberStyle.drawGlitchText(c, has ? (temp + "°") : "--°", 36f, 206f, big, CyberStyle.TEXT, 2.8f);

        // Condition banner (Rajdhani SemiBold)
        Path band = CyberStyle.chamferPath(36f, 224f, 276f, 266f, 8f);
        Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG);
        bp.setColor(CyberStyle.CONTROL);
        c.drawPath(band, bp);
        Paint cond = new Paint(Paint.ANTI_ALIAS_FLAG);
        cond.setTypeface(CyberStyle.fontSemiBold(ctx));
        cond.setTextSize(23f);
        cond.setLetterSpacing(0.08f);
        cond.setColor(CyberStyle.TEXT);
        c.drawText(has ? codeLabel(code) : (hasLoc ? "SYNCING..." : "SET CITY"), 52f, 253f, cond);

        // Telemetry grid (Rajdhani Medium #A9B4C8 labels + Rajdhani SemiBold values)
        Paint lbl = new Paint(Paint.ANTI_ALIAS_FLAG);
        lbl.setTypeface(CyberStyle.fontMedium(ctx));
        lbl.setTextSize(22f);
        lbl.setLetterSpacing(0.08f);
        lbl.setColor(CyberStyle.MUTED);

        Paint val = new Paint(Paint.ANTI_ALIAS_FLAG);
        val.setTypeface(CyberStyle.fontSemiBold(ctx));
        val.setTextSize(32f);
        val.setLetterSpacing(0.04f);

        c.drawText("RANGE", 36f, 314f, lbl);
        val.setColor(CyberStyle.TEXT);
        c.drawText(has ? (tmax + "° / " + tmin + "°") : "-- / --", 36f, 350f, val);

        c.drawText("HUMIDITY", 256f, 314f, lbl);
        val.setColor(CyberStyle.CYAN);
        c.drawText(has ? (hum + "%") : "--%", 256f, 350f, val);

        c.drawText("WIND SPD", 36f, 398f, lbl);
        val.setColor(CyberStyle.TEXT);
        c.drawText(has ? (wind + " km/h") : "-- km/h", 36f, 434f, val);

        lbl.setTextAlign(Paint.Align.RIGHT);
        lbl.setColor(has ? CyberStyle.CYAN : CyberStyle.RED);
        c.drawText(has ? "LIVE FEED" : (hasLoc ? "TAP SYNC" : "TAP SETUP"), W - 36f, 434f, lbl);

        CyberStyle.drawHazardStripes(c, 290f, 390f, 444f, 402f, CyberStyle.RED, 9f);
        return bmp;
    }

    /** Crisp angular faceted Cyberpunk weather icons (cyan outline, matching faceted geometry). */
    private static void drawAngularWeatherIcon(Canvas c, float ix, float iy, int code) {
        Paint outline = new Paint(Paint.ANTI_ALIAS_FLAG);
        outline.setStyle(Paint.Style.STROKE);
        outline.setStrokeWidth(6.5f);
        outline.setStrokeJoin(Paint.Join.MITER);
        outline.setStrokeCap(Paint.Cap.SQUARE);
        outline.setColor(CyberStyle.CYAN);

        if (code == 0) {
            // Clear sky: faceted octagon sun + 8 angular rays
            drawAngularOctagon(c, ix, iy, 28f, outline);
            for (int a = 0; a < 8; a++) {
                double rad = Math.toRadians(a * 45);
                float r0 = (a % 2 == 0) ? 39f : 37f;
                float r1 = (a % 2 == 0) ? 56f : 49f;
                c.drawLine(ix + (float) Math.cos(rad) * r0, iy + (float) Math.sin(rad) * r0,
                        ix + (float) Math.cos(rad) * r1, iy + (float) Math.sin(rad) * r1, outline);
            }
        } else if (code == 1 || code == 2) {
            // Partly cloudy: faceted sun peeking behind upper-right of angular 3-bump cloud
            float sx = ix + 24f, sy = iy - 22f;
            Paint sunP = new Paint(outline);
            sunP.setStrokeWidth(5f);
            drawAngularOctagon(c, sx, sy, 18f, sunP);
            int[] angles = {-90, -45, 0, 45};
            for (int deg : angles) {
                double rad = Math.toRadians(deg);
                c.drawLine(sx + (float) Math.cos(rad) * 26f, sy + (float) Math.sin(rad) * 26f,
                        sx + (float) Math.cos(rad) * 35f, sy + (float) Math.sin(rad) * 35f, sunP);
            }
            // Mask behind cloud so sun rays cleanly sit behind the faceted cloud
            Path cloud = buildAngularCloud(ix - 6f, iy + 6f, 0.94f);
            Paint mask = new Paint(Paint.ANTI_ALIAS_FLAG);
            mask.setStyle(Paint.Style.FILL);
            mask.setColor(0xFF0A0F1C);
            c.drawPath(cloud, mask);
            c.drawPath(cloud, outline);
        } else if (code <= 3) {
            // Cloudy / Overcast: unmistakable angular faceted cloud (flat bottom + 3 faceted bumps)
            c.drawPath(buildAngularCloud(ix, iy + 4f, 1.0f), outline);
        } else if (code <= 48) {
            // Fog / Mist: angular cloud + 3 stepped horizontal mist bars
            c.drawPath(buildAngularCloud(ix, iy - 6f, 0.88f), outline);
            Paint mist = new Paint(outline);
            mist.setStrokeWidth(5f);
            c.drawLine(ix - 42f, iy + 28f, ix + 26f, iy + 28f, mist);
            c.drawLine(ix - 26f, iy + 41f, ix + 44f, iy + 41f, mist);
            c.drawLine(ix - 38f, iy + 54f, ix + 18f, iy + 54f, mist);
        } else if (code <= 67 || (code >= 80 && code <= 82)) {
            // Rain / Showers: angular cloud + crisp diagonal cyan rain streaks
            c.drawPath(buildAngularCloud(ix, iy - 8f, 0.92f), outline);
            Paint drop = new Paint(outline);
            drop.setStrokeWidth(5f);
            drop.setColor(CyberStyle.CYAN);
            c.drawLine(ix - 28f, iy + 25f, ix - 36f, iy + 45f, drop);
            c.drawLine(ix - 4f, iy + 25f, ix - 12f, iy + 49f, drop);
            c.drawLine(ix + 20f, iy + 25f, ix + 12f, iy + 45f, drop);
        } else if (code <= 77) {
            // Snow: angular cloud + 3 crisp faceted diamond snowflakes
            c.drawPath(buildAngularCloud(ix, iy - 8f, 0.92f), outline);
            Paint flake = new Paint(outline);
            flake.setStrokeWidth(4.5f);
            flake.setColor(CyberStyle.TEXT);
            drawDiamondFlake(c, ix - 26f, iy + 36f, 7f, flake);
            drawDiamondFlake(c, ix, iy + 44f, 7f, flake);
            drawDiamondFlake(c, ix + 26f, iy + 36f, 7f, flake);
        } else {
            // Storm: angular cloud + sharp angular lightning bolt
            c.drawPath(buildAngularCloud(ix, iy - 10f, 0.92f), outline);
            Paint bolt = new Paint(outline);
            bolt.setStrokeWidth(5.5f);
            bolt.setColor(CyberStyle.RED);
            Path zig = new Path();
            zig.moveTo(ix + 6f, iy + 18f);
            zig.lineTo(ix - 10f, iy + 36f);
            zig.lineTo(ix + 4f, iy + 36f);
            zig.lineTo(ix - 8f, iy + 56f);
            c.drawPath(zig, bolt);
        }
    }

    /** Recognizable angular faceted cloud: flat bottom, 3 distinct faceted bumps on top, chamfered ends. */
    private static Path buildAngularCloud(float cx, float cy, float s) {
        Path p = new Path();
        // Flat horizontal bottom
        p.moveTo(cx - 46f * s, cy + 20f * s);
        // Left chamfered rise -> Bump 1 (left shoulder)
        p.lineTo(cx - 56f * s, cy + 10f * s);
        p.lineTo(cx - 56f * s, cy - 2f * s);
        p.lineTo(cx - 44f * s, cy - 14f * s);
        p.lineTo(cx - 26f * s, cy - 14f * s);
        // Valley into Bump 2 (tall center dome)
        p.lineTo(cx - 20f * s, cy - 8f * s);
        p.lineTo(cx - 10f * s, cy - 28f * s);
        p.lineTo(cx + 16f * s, cy - 28f * s);
        // Valley into Bump 3 (right shoulder)
        p.lineTo(cx + 26f * s, cy - 10f * s);
        p.lineTo(cx + 42f * s, cy - 10f * s);
        // Right chamfered drop -> flat bottom
        p.lineTo(cx + 54f * s, cy + 2f * s);
        p.lineTo(cx + 54f * s, cy + 11f * s);
        p.lineTo(cx + 45f * s, cy + 20f * s);
        p.close();
        return p;
    }

    private static void drawAngularOctagon(Canvas c, float cx, float cy, float r, Paint p) {
        Path oct = new Path();
        for (int i = 0; i < 8; i++) {
            double rad = Math.toRadians(i * 45.0 + 22.5);
            float x = cx + (float) Math.cos(rad) * r;
            float y = cy + (float) Math.sin(rad) * r;
            if (i == 0) oct.moveTo(x, y);
            else oct.lineTo(x, y);
        }
        oct.close();
        c.drawPath(oct, p);
    }

    private static void drawDiamondFlake(Canvas c, float cx, float cy, float r, Paint p) {
        Path d = new Path();
        d.moveTo(cx, cy - r);
        d.lineTo(cx + r, cy);
        d.lineTo(cx, cy + r);
        d.lineTo(cx - r, cy);
        d.close();
        c.drawPath(d, p);
    }
}
