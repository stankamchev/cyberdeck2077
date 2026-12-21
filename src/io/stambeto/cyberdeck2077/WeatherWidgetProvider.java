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
                    String lat = sp.getString(CyberStyle.KEY_LAT, "42.5048");
                    String lon = sp.getString(CyberStyle.KEY_LON, "27.4747");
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
                    }
                    conn.disconnect();
                } catch (Exception ignored) {}
            }).start();
        }
    }

    private static void renderAndPush(Context ctx, AppWidgetManager mgr, int[] ids) {
        Bitmap bmp = render(ctx);
        Intent refresh = new Intent(ctx, WeatherWidgetProvider.class);
        refresh.setAction(ACTION_REFRESH);
        PendingIntent pi = PendingIntent.getBroadcast(ctx, 103, refresh,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        for (int id : ids) {
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_weather);
            rv.setImageViewBitmap(R.id.img_weather, bmp);
            rv.setOnClickPendingIntent(R.id.root_weather, pi);
            mgr.updateAppWidget(id, rv);
        }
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

        CyberStyle.drawHudPanel(c, W, H, 8f, 34f, 4.5f);
        SharedPreferences sp = CyberStyle.prefs(ctx);
        int temp = sp.getInt("wx_temp", 16);
        int hum = sp.getInt("wx_hum", 66);
        int wind = sp.getInt("wx_wind", 30);
        int code = sp.getInt("wx_code", 0);
        int tmax = sp.getInt("wx_max", 17);
        int tmin = sp.getInt("wx_min", 8);
        boolean has = sp.getBoolean("wx_has", false);

        Paint mono = new Paint(Paint.ANTI_ALIAS_FLAG);
        mono.setTypeface(CyberStyle.fontMono(ctx));
        mono.setTextSize(20f);
        mono.setColor(CyberStyle.CYAN);
        mono.setLetterSpacing(0.10f);
        c.drawText("WX // " + CyberStyle.city(ctx), 36f, 52f, mono);

        Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
        dot.setColor(has ? CyberStyle.GREEN : CyberStyle.AMBER);
        c.drawCircle(436f, 44f, 7f, dot);

        Paint div = new Paint();
        div.setColor(CyberStyle.CONTROL);
        c.drawRect(34f, 66f, W - 34f, 69f, div);

        // Crisp geometric sun/cloud icon on top-right
        Paint iconP = new Paint(Paint.ANTI_ALIAS_FLAG);
        iconP.setStyle(Paint.Style.STROKE);
        iconP.setStrokeWidth(7f);
        iconP.setColor(code <= 1 ? CyberStyle.YELLOW : CyberStyle.CYAN);
        float ix = 356f, iy = 158f;
        if (code <= 1) {
            c.drawCircle(ix, iy, 30f, iconP);
            for (int a = 0; a < 8; a++) {
                double rad = Math.toRadians(a * 45);
                c.drawLine(ix + (float) Math.cos(rad) * 42f, iy + (float) Math.sin(rad) * 42f,
                        ix + (float) Math.cos(rad) * 58f, iy + (float) Math.sin(rad) * 58f, iconP);
            }
        } else {
            Path cloud = new Path();
            cloud.moveTo(ix - 48f, iy + 22f);
            cloud.lineTo(ix + 48f, iy + 22f);
            cloud.lineTo(ix + 54f, iy + 2f);
            cloud.lineTo(ix + 22f, iy - 22f);
            cloud.lineTo(ix - 18f, iy - 26f);
            cloud.lineTo(ix - 48f, iy - 2f);
            cloud.close();
            c.drawPath(cloud, iconP);
            if (code >= 50) {
                Paint r = new Paint(iconP);
                r.setStrokeWidth(5f);
                r.setColor(CyberStyle.YELLOW);
                c.drawLine(ix - 24f, iy + 32f, ix - 34f, iy + 50f, r);
                c.drawLine(ix, iy + 32f, ix - 10f, iy + 50f, r);
                c.drawLine(ix + 24f, iy + 32f, ix + 14f, iy + 50f, r);
            }
        }

        // Giant electric yellow temperature
        Paint big = new Paint(Paint.ANTI_ALIAS_FLAG);
        big.setTypeface(CyberStyle.fontChakra(ctx));
        big.setTextSize(128f);
        CyberStyle.drawGlitchText(c, temp + "°", 36f, 206f, big, CyberStyle.YELLOW, 2.8f);

        // Condition banner
        Path band = CyberStyle.chamferPath(36f, 232f, 270f, 270f, 8f);
        Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG);
        bp.setColor(CyberStyle.CONTROL);
        c.drawPath(band, bp);
        Paint cond = new Paint(mono);
        cond.setTextSize(20f);
        cond.setColor(CyberStyle.TEXT);
        c.drawText(codeLabel(code), 52f, 258f, cond);

        // Telemetry grid
        Paint lbl = new Paint(mono);
        lbl.setTextSize(18f);
        lbl.setColor(CyberStyle.MUTED);
        Paint val = new Paint(mono);
        val.setTextSize(28f);
        val.setColor(CyberStyle.CYAN);

        c.drawText("RANGE", 36f, 324f, lbl);
        val.setColor(CyberStyle.TEXT);
        c.drawText(tmax + "° / " + tmin + "°", 36f, 358f, val);

        c.drawText("HUMIDITY", 256f, 324f, lbl);
        val.setColor(CyberStyle.CYAN);
        c.drawText(hum + "%", 256f, 358f, val);

        c.drawText("WIND SPD", 36f, 404f, lbl);
        val.setColor(CyberStyle.YELLOW);
        c.drawText(wind + " km/h", 36f, 438f, val);

        lbl.setTextAlign(Paint.Align.RIGHT);
        lbl.setColor(has ? CyberStyle.GREEN : CyberStyle.AMBER);
        c.drawText(has ? "LIVE FEED" : "TAP SYNC", W - 36f, 434f, lbl);

        CyberStyle.drawHazardStripes(c, 286f, 392f, 444f, 404f, CyberStyle.YELLOW, 10f);
        return bmp;
    }
}
