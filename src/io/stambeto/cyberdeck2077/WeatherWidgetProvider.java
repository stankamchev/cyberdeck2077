package io.stambeto.cyberdeck2077;

import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.location.Location;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.graphics.Color;
import android.graphics.Rect;
import android.view.WindowManager;
import android.widget.RemoteViews;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * WX // <CITY> (4x2 Adaptive Weather Matrix):
 * Full-width Netrunner Cyberdeck atmospheric HUD implementing all 6 adaptive weather cases:
 *   01 Clear/Sun · 02 Overcast/Cloudy · 03 Fog/Mist · 04 Rain/Showers · 05 Thunderstorm · 06 Snow/Freezing
 * Features bespoke glowing cyan holographic weather emblems, horizontal LO->HI thermal slider,
 * 4-slot live Open-Meteo hourly temperature curve, segmented POP/Precipitation bars, and adaptive footer.
 */
public class WeatherWidgetProvider extends AppWidgetProvider {

    private static final String ACTION_REFRESH = "io.stambeto.cyberdeck2077.REFRESH_WEATHER";
    private static final String EXTRA_WIDGET_ID = AppWidgetManager.EXTRA_APPWIDGET_ID;
    private static final int WEATHER_JOB_ID = 2077;
    private static final long WEATHER_JOB_INTERVAL = 30L * 60L * 1000L;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final long GO_ASYNC_TIMEOUT_MS = 7500L;

    private static final int CASE_CLEAR = 1;
    private static final int CASE_CLOUD = 2;
    private static final int CASE_FOG   = 3;
    private static final int CASE_RAIN  = 4;
    private static final int CASE_STORM = 5;
    private static final int CASE_SNOW  = 6;

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        ensureWeatherJob(ctx);
        updateAll(ctx, mgr, ids, false, goAsync());
    }

    @Override
    public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager mgr,
                                          int appWidgetId, Bundle newOptions) {
        super.onAppWidgetOptionsChanged(ctx, mgr, appWidgetId, newOptions);
        updateAll(ctx, mgr, new int[]{appWidgetId}, false, null);
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        String a = intent == null ? null : intent.getAction();
        if (ACTION_REFRESH.equals(a)) {
            int widgetId = intent.getIntExtra(EXTRA_WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
            if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return;
            SharedPreferences sp = CyberStyle.prefs(ctx);
            sp.edit().putString("wx_sync_state", "SYNCING").apply();
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, WeatherWidgetProvider.class));
            renderAndPush(ctx, mgr, ids);
            fetchWeather(ctx.getApplicationContext(), goAsync());
        } else if ("io.stambeto.cyberdeck2077.REFRESH_ALL".equals(a)) {
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, WeatherWidgetProvider.class));
            updateAll(ctx, mgr, ids, false, goAsync());
        }
    }

    static void updateAll(final Context ctx, final AppWidgetManager mgr, final int[] ids, boolean fetch) {
        updateAll(ctx, mgr, ids, fetch, null);
    }

    static void updateAll(final Context ctx, final AppWidgetManager mgr, final int[] ids,
                          boolean fetch, final PendingResult pending) {
        if (ids == null || ids.length == 0) {
            if (pending != null) {
                try { pending.finish(); } catch (Exception ignored) { }
            }
            return;
        }
        ensureWeatherJob(ctx);
        if (fetch) CyberStyle.prefs(ctx).edit().putString("wx_sync_state", "SYNCING").apply();
        renderAndPush(ctx, mgr, ids);
        if (fetch) fetchWeather(ctx.getApplicationContext(), pending);
        else if (pending != null) pending.finish();
    }

    private static void fetchWeather(final Context appCtx, final PendingResult pending) {
        final AtomicBoolean finished = new AtomicBoolean(false);
        final Runnable finishOnce = new Runnable() {
            @Override public void run() {
                if (pending != null && finished.compareAndSet(false, true)) {
                    try { pending.finish(); } catch (Exception ignored) { }
                }
            }
        };
        if (pending != null) {
            MAIN.postDelayed(finishOnce, GO_ASYNC_TIMEOUT_MS);
        }

        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    SharedPreferences sp = CyberStyle.prefs(appCtx);
                    String lat = null;
                    String lon = null;

                    if (CyberStyle.weatherAutoGps(appCtx)) {
                        try {
                            Location loc = SectorGeoClient.getBestLastLocation(appCtx);
                            if (loc != null) {
                                SectorStore.saveFixIfBetter(appCtx, loc.getLatitude(), loc.getLongitude(), loc.getAccuracy());
                            }
                            if (SectorStore.hasFix(appCtx)) {
                                double uLat = SectorStore.userLat(appCtx);
                                double uLon = SectorStore.userLon(appCtx);
                                lat = String.format(Locale.US, "%.5f", uLat);
                                lon = String.format(Locale.US, "%.5f", uLon);
                            }
                        } catch (SecurityException ignored) { /* Fall through to configured manual coordinates. */ }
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
                        sp.edit().putString("wx_sync_state", "ERROR").apply();
                        AppWidgetManager m = AppWidgetManager.getInstance(appCtx);
                        renderAndPush(appCtx, m, m.getAppWidgetIds(new ComponentName(appCtx, WeatherWidgetProvider.class)));
                        return;
                    }

                    String urlStr = "https://api.open-meteo.com/v1/forecast?latitude=" + lat
                            + "&longitude=" + lon
                            + "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m,wind_direction_10m,wind_gusts_10m,precipitation,is_day"
                            + "&hourly=temperature_2m,precipitation_probability,visibility,uv_index"
                            + "&daily=temperature_2m_max,temperature_2m_min,sunset,uv_index_max"
                            + "&timezone=auto&forecast_days=2&forecast_hours=15";
                    HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
                    conn.setConnectTimeout(7000);
                    conn.setReadTimeout(7000);
                    int responseCode = conn.getResponseCode();
                    if (responseCode != 200) throw new java.io.IOException("Open-Meteo HTTP " + responseCode);
                    {
                        BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                        StringBuilder sb = new StringBuilder();
                        String line;
                        while ((line = br.readLine()) != null) sb.append(line);
                        br.close();

                        JSONObject j = new JSONObject(sb.toString());
                        JSONObject cur = j.getJSONObject("current");
                        JSONObject daily = j.getJSONObject("daily");
                        if (!cur.has("temperature_2m") || !cur.has("weather_code")
                                || !daily.has("temperature_2m_max") || !daily.has("temperature_2m_min")
                                || daily.getJSONArray("temperature_2m_max").length() == 0
                                || daily.getJSONArray("temperature_2m_min").length() == 0) {
                            throw new java.io.IOException("Incomplete Open-Meteo payload");
                        }
                        int temp   = (int) Math.round(cur.getDouble("temperature_2m"));
                        int feels  = (int) Math.round(cur.optDouble("apparent_temperature", temp));
                        int hum    = cur.has("relative_humidity_2m") ? cur.getInt("relative_humidity_2m") : -1;
                        int wind   = cur.has("wind_speed_10m") ? (int) Math.round(cur.getDouble("wind_speed_10m")) : -1;
                        int wDir   = (int) Math.round(cur.optDouble("wind_direction_10m", 0));
                        int gusts  = (int) Math.round(cur.optDouble("wind_gusts_10m", wind));
                        float precipMm = (float) cur.optDouble("precipitation", 0.0);
                        int code   = cur.getInt("weather_code");
                        boolean isDay = cur.optInt("is_day", 1) == 1;
                        int tmax   = (int) Math.round(daily.getJSONArray("temperature_2m_max").getDouble(0));
                        int tmin   = (int) Math.round(daily.getJSONArray("temperature_2m_min").getDouble(0));
                        float uvMax = daily.has("uv_index_max") && daily.getJSONArray("uv_index_max").length() > 0
                                ? (float) daily.getJSONArray("uv_index_max").optDouble(0, 0.0) : 0f;

                        float visKm = -1f;
                        float curUv = uvMax;
                        StringBuilder hLabels = new StringBuilder();
                        StringBuilder hTemps  = new StringBuilder();
                        StringBuilder hPrecip = new StringBuilder();
                        JSONObject hourly = j.optJSONObject("hourly");
                        if (hourly != null) {
                            JSONArray times = hourly.optJSONArray("time");
                            JSONArray temps = hourly.optJSONArray("temperature_2m");
                            JSONArray probs = hourly.optJSONArray("precipitation_probability");
                            JSONArray visArr = hourly.optJSONArray("visibility");
                            JSONArray uvArr  = hourly.optJSONArray("uv_index");
                            if (visArr != null && visArr.length() > 0) {
                                visKm = Math.max(0.1f, (float) (visArr.optDouble(0, 10000.0) / 1000.0));
                            }
                            if (uvArr != null && uvArr.length() > 0) {
                                curUv = (float) uvArr.optDouble(0, uvMax);
                            }
                            int[] pick = {0, 3, 6, 9};
                            for (int k = 0; k < pick.length; k++) {
                                int idx = pick[k];
                                if (times != null && temps != null && idx < times.length() && idx < temps.length()) {
                                    if (k > 0) {
                                        hLabels.append(',');
                                        hTemps.append(',');
                                        hPrecip.append(',');
                                    }
                                    String ts = times.optString(idx, "");
                                    int ti = ts.indexOf('T');
                                    String hhmm = (ti >= 0 && ts.length() >= ti + 6)
                                            ? ts.substring(ti + 1, ti + 6) : ("+" + (k * 3) + "H");
                                    hLabels.append(hhmm);
                                    hTemps.append((int) Math.round(temps.optDouble(idx, temp)));
                                    int pr = (probs != null && idx < probs.length()) ? probs.optInt(idx, 0) : 0;
                                    hPrecip.append(Math.max(0, Math.min(100, pr)));
                                }
                            }
                        }

                        long syncEpoch = System.currentTimeMillis();
                        String syncStamp = new SimpleDateFormat("HH:mm", Locale.US).format(new Date(syncEpoch))
                                + " " + formatUtcOffset();

                        SharedPreferences.Editor ed = sp.edit()
                                .putInt("wx_temp", temp)
                                .putInt("wx_feels", feels)
                                .putInt("wx_hum", hum)
                                .putInt("wx_wind", wind)
                                .putString("wx_wind_dir", compassDir(wDir))
                                .putInt("wx_gusts", gusts)
                                .putFloat("wx_precip_mm", precipMm)
                                .putFloat("wx_vis_km", visKm)
                                .putFloat("wx_uv", curUv)
                                .putInt("wx_code", code)
                                .putBoolean("wx_is_day", isDay)
                                .putInt("wx_max", tmax)
                                .putInt("wx_min", tmin)
                                .putString("wx_sunset", daily.optJSONArray("sunset") != null
                                        && daily.optJSONArray("sunset").length() > 0
                                        ? daily.optJSONArray("sunset").optString(0, "") : "")
                                .putString("wx_sync", syncStamp)
                                .putLong("wx_sync_epoch_ms", syncEpoch)
                                .putString("wx_sync_state", "OK")
                                .putBoolean("wx_has", true);
                        if (hLabels.length() > 0) {
                            ed.putString("wx_h_labels", hLabels.toString())
                              .putString("wx_h_temps", hTemps.toString())
                              .putString("wx_h_precip", hPrecip.toString());
                        }
                        ed.apply();

                        AppWidgetManager m = AppWidgetManager.getInstance(appCtx);
                        renderAndPush(appCtx, m, m.getAppWidgetIds(new ComponentName(appCtx, WeatherWidgetProvider.class)));
                        ClockCalendarWidgetProvider.updateAll(appCtx, m,
                                m.getAppWidgetIds(new ComponentName(appCtx, ClockCalendarWidgetProvider.class)));
                    }
                    conn.disconnect();
                } catch (Exception ignored) {
                    SharedPreferences sp = CyberStyle.prefs(appCtx);
                    sp.edit().putString("wx_sync_state", "ERROR").apply();
                    AppWidgetManager mgr = AppWidgetManager.getInstance(appCtx);
                    renderAndPush(appCtx, mgr, mgr.getAppWidgetIds(new ComponentName(appCtx, WeatherWidgetProvider.class)));
                } finally {
                    MAIN.removeCallbacks(finishOnce);
                    finishOnce.run();
                }
            }
        }).start();
    }

    private static void renderAndPush(Context ctx, AppWidgetManager mgr, int[] ids) {
        if (ids == null || ids.length == 0) return;
        for (int id : ids) {
            float[] dp = CyberStyle.resolveWidgetDp(ctx, mgr.getAppWidgetOptions(id), 350f, 185f);
            float scale = Math.min(2f, ctx.getResources().getDisplayMetrics().density);
            int W = Math.max(500, Math.min(1200, Math.round(dp[0] * scale)));
            int H = Math.max(240, Math.min(760, Math.round(dp[1] * scale)));
            long screenCap = 2419200L;
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                WindowManager wm = (WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE);
                Rect b = wm.getCurrentWindowMetrics().getBounds();
                screenCap = Math.min(screenCap, (long)(6L * b.width() * b.height() * 35 / 100));
            }
            long maxPixels = Math.max(1L, screenCap / 2L);
            if ((long) W * H > maxPixels) {
                double f = Math.sqrt((double) maxPixels / ((long) W * H));
                W = Math.max(1, (int) Math.floor(W * f));
                H = Math.max(1, (int) Math.floor(H * f));
            }
            Bitmap bmp = null;
            try {
                bmp = render(ctx, W, H);
                RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_weather);
                rv.setImageViewBitmap(R.id.img_weather, bmp);
                rv.setViewVisibility(R.id.txt_weather_fallback, android.view.View.GONE);
                bindRootAction(ctx, id, rv);
                mgr.updateAppWidget(id, rv);
            } catch (Throwable failure) {
                RemoteViews fallback = new RemoteViews(ctx.getPackageName(), R.layout.widget_weather);
                fallback.setViewVisibility(R.id.img_weather, android.view.View.GONE);
                fallback.setViewVisibility(R.id.txt_weather_fallback, android.view.View.VISIBLE);
                fallback.setContentDescription(R.id.root_weather, "ERR // SYNC LOST — TAP TO RETRY");
                bindRootAction(ctx, id, fallback);
                mgr.updateAppWidget(id, fallback);
            } finally { if (bmp != null && !bmp.isRecycled()) bmp.recycle(); }
        }
    }

    private static void bindRootAction(Context ctx, int appWidgetId, RemoteViews rv) {
        if (!hasConfiguredLocation(ctx)) {
            PendingIntent configure = PendingIntent.getActivity(ctx, 103,
                    new Intent(ctx, MainActivity.class),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            rv.setOnClickPendingIntent(R.id.root_weather, configure);
        } else {
            Intent refresh = new Intent(ctx, WeatherWidgetProvider.class)
                    .setAction(ACTION_REFRESH).putExtra(EXTRA_WIDGET_ID, appWidgetId);
            PendingIntent retry = PendingIntent.getBroadcast(ctx, 1000 + appWidgetId, refresh,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            rv.setOnClickPendingIntent(R.id.root_weather, retry);
        }
    }

    private static boolean hasConfiguredLocation(Context ctx) {
        if (CyberStyle.weatherAutoGps(ctx) && SectorStore.hasFix(ctx)) return true;
        SharedPreferences sp = CyberStyle.prefs(ctx);
        return !sp.getString(CyberStyle.KEY_LAT, "").isEmpty()
                && !sp.getString(CyberStyle.KEY_LON, "").isEmpty();
    }

    private static int classifyCase(int code, int temp) {
        if (code >= 95) return CASE_STORM;
        if ((code >= 71 && code <= 77) || code == 85 || code == 86 || temp <= 0) return CASE_SNOW;
        if ((code >= 51 && code <= 67) || (code >= 80 && code <= 82)) return CASE_RAIN;
        if (code >= 45 && code <= 48) return CASE_FOG;
        if (code == 0 || code == 1) return CASE_CLEAR;
        return CASE_CLOUD;
    }

    private static String compassDir(int deg) {
        String[] dirs = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        int idx = (int) Math.round(((deg % 360 + 360) % 360) / 45.0) % 8;
        return dirs[idx];
    }

    private static String formatUtcOffset() {
        return CyberStyle.formatUtcOffset(System.currentTimeMillis());
    }

    static Bitmap render(Context ctx) {
        return render(ctx, 1000, 540);
    }

    // =========================================================================
    // 4x2 ADAPTIVE 6-CASE WEATHER MATRIX RENDERER
    // =========================================================================
    static Bitmap render(Context ctx, int W, int H) {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.RGB_565);
        Canvas c = new Canvas(bmp);
        c.drawColor(CyberStyle.BG_MAIN);
        SharedPreferences sp = CyberStyle.prefs(ctx);
        boolean hasLoc = hasConfiguredLocation(ctx);
        boolean has = sp.getBoolean("wx_has", false);
        int temp = sp.getInt("wx_temp", 0), feels = sp.getInt("wx_feels", 0);
        int hum = sp.getInt("wx_hum", -1), wind = sp.getInt("wx_wind", -1), gust = sp.getInt("wx_gusts", -1);
        int code = sp.getInt("wx_code", 0), tmin = sp.getInt("wx_min", 0), tmax = sp.getInt("wx_max", 0);
        boolean day = sp.getBoolean("wx_is_day", true);
        String state = sp.getString("wx_sync_state", "ERROR");
        long epoch = sp.getLong("wx_sync_epoch_ms", 0L);
        long age = epoch > 0 ? Math.max(0L, System.currentTimeMillis() - epoch) : Long.MAX_VALUE;
        int statusColor = CyberStyle.CYAN;
        String status = "LIVE // " + (epoch > 0 ? sp.getString("wx_sync", "--:--") : "--:--");
        if (!has) { status = hasLoc ? "OFFLINE // NO CACHE" : "NO FIX // CONFIGURE"; statusColor = CyberStyle.RED; }
        else if ("SYNCING".equals(state)) { status = "SYNC"; statusColor = CyberStyle.AMBER; }
        else if ("ERROR".equals(state)) { status = "OFFLINE"; statusColor = CyberStyle.RED; }
        else if (age > 3600000L) { status = "STALE"; statusColor = CyberStyle.AMBER; }
        String tempText = has ? temp + "°" : "--°";
        int wxCase = classifyCase(code, has ? temp : 99);
        boolean compact = W < 600 || H < 300;
        float s = Math.min(W / 1000f, H / 540f);
        c.save(); c.scale(s, s);
        CyberStyle.drawHudPanelMk2(c, 1000, 540, 4, 18);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(CyberStyle.fontBold(ctx)); p.setTextSize(34); p.setColor(CyberStyle.activeHighlightColor());
        c.drawText("WX // " + CyberStyle.city(ctx), 34, 48, p);
        p.setTypeface(CyberStyle.fontMono(ctx)); p.setTextSize(19); p.setColor(statusColor);
        c.drawText(status, 760, 46, p);
        p.setColor(CyberStyle.RED); for(int i=0;i<6;i++) c.drawLine(680+i*10, 35, 686+i*10, 42, p);
        p.setColor(statusColor); c.drawCircle(747, 39, 6, p);
        p.setColor(CyberStyle.frameBorderColor()); c.drawRect(30, 65, 970, 67, p);
        float split = 470;
        p.setColor(CyberStyle.frameBorderColor()); c.drawRect(split, 86, split+2, 510, p);
        p.setTypeface(CyberStyle.fontBold(ctx)); p.setTextSize(112); p.setColor(CyberStyle.TEXT);
        c.drawText(tempText, 40, 220, p);
        p.setTextSize(28); p.setColor(CyberStyle.MUTED);
        String[] cond = {"CLEAR", "CLOUDY", "FOG / MIST", "RAIN / SHOWERS", "THUNDERSTORM", "SNOW / FREEZING"};
        c.drawText(has ? cond[wxCase-1] : "--", 44, 265, p);
        p.setTextSize(21); c.drawText(has && feels != 0 ? "FEELS LIKE " + feels + "°" : "FEELS LIKE --", 44, 298, p);
        drawHolographicWeatherEmblem(ctx, c, 365, 220, 65, wxCase, day);
        // Left daily range and sunset panel is hidden at compact bounds.
        if (!compact) {
            p.setColor(0xFF0E1420); c.drawRect(35, 340, 450, 495, p);
            p.setColor(CyberStyle.MUTED); p.setTextSize(20); c.drawText("DAILY RANGE", 50, 372, p);
            p.setColor(CyberStyle.TEXT); p.setTextSize(28);
            c.drawText(has ? tmin + "° LO" : "--° LO", 52, 420, p);
            c.drawText(has ? tmax + "° HI" : "--° HI", 325, 420, p);
            String sunset = has ? sunsetText(sp.getString("wx_sunset", "")) : "--";
            p.setColor(CyberStyle.AMBER); p.setTextSize(19); c.drawText("SUNSET " + sunset, 50, 470, p);
        }
        // Right hourly plot with four cached slots.
        p.setColor(0xFF0E1420); c.drawRect(495, 86, 965, 325, p);
        p.setColor(CyberStyle.CYAN); p.setTextSize(22); c.drawText("HOURLY // TEMP & RAIN", 515, 118, p);
        String[] labels = parseStrings(sp.getString("wx_h_labels", ""), new String[]{"--","--","--","--"});
        int[] temps = parseInts(sp.getString("wx_h_temps", ""), new int[]{0,0,0,0});
        int[] pops = parseInts(sp.getString("wx_h_precip", ""), new int[]{0,0,0,0});
        int n = Math.min(4, Math.min(labels.length, Math.min(temps.length, pops.length)));
        Path curve = new Path();
        for(int i=0;i<4;i++) {
            int x = 550 + i*105;
            int y = 245 - (has && i<n ? Math.max(0, Math.min(40, temps[i])) : 0);
            if (i == 0) curve.moveTo(x, y); else curve.lineTo(x, y);
            p.setColor(CyberStyle.MUTED); p.setTextSize(16); c.drawText(has && i<n ? labels[i] : "--", x-15, 153, p);
            p.setColor(CyberStyle.TEXT); p.setTextSize(23); c.drawText(has && i<n ? temps[i]+"°" : "--°", x-14, 220, p);
            p.setColor(CyberStyle.CYAN); c.drawCircle(x, y, 5, p);
            p.setColor(CyberStyle.MUTED); c.drawText(has && i<n ? pops[i]+"%" : "--", x-12, 290, p);
            for (int tick=0; tick<5; tick++) {
                p.setColor(has && i<n && pops[i] >= (tick+1)*20 ? CyberStyle.CYAN : CyberStyle.OFF_UI);
                c.drawRect(x-18+tick*8, 300, x-12+tick*8, 310, p);
            }
        }
        if (has && n > 1) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3); p.setColor(CyberStyle.CYAN); c.drawPath(curve, p); p.setStyle(Paint.Style.FILL); }
        // Compact metric panels; visibility moves into footer when width is constrained.
        int[] values = {hum, wind, (int)sp.getFloat("wx_vis_km", -1f)};
        String[] names = {"HUMIDITY", "WIND", "VISIBILITY"};
        for(int i=0;!compact && i<3;i++) {
            int x=495+i*158; p.setColor(0xFF0E1420); c.drawRect(x, 345, x+145, 495, p);
            p.setColor(CyberStyle.MUTED); p.setTextSize(17); c.drawText(names[i], x+8, 375, p);
            p.setColor(CyberStyle.TEXT); p.setTextSize(25);
            String val = !has || values[i] < 0 ? "--" : (i==0 ? values[i]+"%" : (i==1 ? values[i]+" km/h" : String.format(Locale.US,"%.1f km",sp.getFloat("wx_vis_km",-1f))));
            c.drawText(val, x+8, 425, p);
            if (i==1 && has) { p.setTextSize(15); p.setColor(CyberStyle.MUTED); c.drawText(sp.getString("wx_wind_dir","--"),x+8,460,p); }
        }
        p.setTypeface(CyberStyle.fontMono(ctx)); p.setTextSize(16); p.setColor(CyberStyle.MUTED);
        String ageLabel = age == Long.MAX_VALUE ? "TAP // SYNC" : (age < 60000L ? "<1M" : (age / 60000L) + "M AGO");
        c.drawText("WX // OPEN-METEO · " + ageLabel, 38, 525, p);
        c.restore();
        return bmp;
    }

    private static String sunsetText(String raw) {
        if (raw == null || raw.length() < 16 || raw.charAt(10) != 'T') return "--";
        String time = raw.substring(11, 16);
        return time.matches("[0-2][0-9]:[0-5][0-9]") ? time : "--";
    }

    private static void ensureWeatherJob(Context ctx) {
        JobScheduler scheduler = (JobScheduler) ctx.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (scheduler == null || scheduler.getPendingJob(WEATHER_JOB_ID) != null) return;
        JobInfo job = new JobInfo.Builder(WEATHER_JOB_ID,
                new ComponentName(ctx, WeatherJobService.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setRequiresBatteryNotLow(false)
                .setPeriodic(WEATHER_JOB_INTERVAL)
                .build();
        scheduler.schedule(job);
    }

    public static class WeatherJobService extends JobService {
        @Override public boolean onStartJob(final JobParameters params) {
            int[] ids = AppWidgetManager.getInstance(this).getAppWidgetIds(
                    new ComponentName(this, WeatherWidgetProvider.class));
            if (ids.length > 0) {
                Intent refresh = new Intent(this, WeatherWidgetProvider.class).setAction(ACTION_REFRESH)
                        .putExtra(EXTRA_WIDGET_ID, ids[0]);
                sendBroadcast(refresh);
            }
            jobFinished(params, false);
            return false;
        }
        @Override public boolean onStopJob(JobParameters params) { return false; }
    }

    @Override public void onDeleted(Context ctx, int[] appWidgetIds) {
        super.onDeleted(ctx, appWidgetIds);
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        if (mgr.getAppWidgetIds(new ComponentName(ctx, WeatherWidgetProvider.class)).length == 0) {
            JobScheduler scheduler = (JobScheduler) ctx.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (scheduler != null) scheduler.cancel(WEATHER_JOB_ID);
        }
    }

    // =========================================================================
    // HEADER
    // =========================================================================
    private static void drawMatrixHeader(Context ctx, Canvas c, int W,
                                         String title, String statusText, int statusCol) {
        float baseY = 54f;
        float midY  = baseY - 8f;
        float rightCursor = W - 36f;

        Paint stP = new Paint(Paint.ANTI_ALIAS_FLAG);
        stP.setTypeface(CyberStyle.fontMono(ctx));
        stP.setTextSize(18f);
        stP.setLetterSpacing(0.05f);
        stP.setTextAlign(Paint.Align.RIGHT);
        stP.setColor(statusCol);
        c.drawText(statusText, rightCursor, baseY, stP);
        rightCursor -= stP.measureText(statusText) + 12f;

        CyberStyle.drawGlowDot(c, rightCursor - 5f, midY, 5f, statusCol, 10f);
        rightCursor -= 24f;

        float stripeW = 86f;
        if (rightCursor - stripeW > W * 0.42f) {
            CyberStyle.drawHazardStripes(c, rightCursor - stripeW, midY - 5f, rightCursor, midY + 5f,
                    CyberStyle.quietStripeColor(), 7.5f);
        }

        Paint titleP = new Paint(Paint.ANTI_ALIAS_FLAG);
        titleP.setTypeface(CyberStyle.fontBold(ctx));
        titleP.setTextSize(26f);
        titleP.setLetterSpacing(0.06f);
        CyberStyle.drawNeonText(c, title, 36f, baseY, titleP,
                CyberStyle.CYAN, CyberStyle.CYAN, 11f, 5f, 130, 165);

        Paint div = new Paint();
        div.setColor(0x5550949D);
        c.drawRect(32f, 72f, W - 32f, 73.6f, div);
    }

    // =========================================================================
    // HORIZONTAL THERMAL RANGE SLIDER (RANGE // 07° LO  [===o---]  13° HI)
    // =========================================================================
    private static void drawHorizontalRangeBar(Context ctx, Canvas c,
                                               float x0, float x1, float cy,
                                               int temp, int tmin, int tmax, boolean has) {
        Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
        lp.setTypeface(CyberStyle.fontMono(ctx));
        lp.setTextSize(16.5f);
        lp.setLetterSpacing(0.03f);

        String loTxt = "RANGE // " + (has ? String.format(Locale.US, "%02d° LO", tmin) : "--° LO");
        String hiTxt = has ? String.format(Locale.US, "%02d° HI", tmax) : "--° HI";

        lp.setColor(0xFF8AA8BC);
        c.drawText("RANGE // ", x0, cy + 5.5f, lp);
        float pW = lp.measureText("RANGE // ");
        lp.setColor(CyberStyle.TEXT);
        String loNum = has ? String.format(Locale.US, "%02d° LO", tmin) : "--° LO";
        c.drawText(loNum, x0 + pW, cy + 5.5f, lp);

        lp.setTextAlign(Paint.Align.RIGHT);
        c.drawText(hiTxt, x1, cy + 5.5f, lp);
        lp.setTextAlign(Paint.Align.LEFT);

        float barX0 = x0 + lp.measureText(loTxt) + 18f;
        float barX1 = x1 - lp.measureText(hiTxt) - 18f;
        float barW  = Math.max(80f, barX1 - barX0);

        // Recessed track line + fine tick markers
        Paint trk = new Paint(Paint.ANTI_ALIAS_FLAG);
        trk.setColor(0x55365366);
        trk.setStrokeWidth(4.5f);
        trk.setStrokeCap(Paint.Cap.ROUND);
        c.drawLine(barX0, cy, barX1, cy, trk);

        Paint tick = new Paint(Paint.ANTI_ALIAS_FLAG);
        tick.setColor(0x6650949D);
        tick.setStrokeWidth(1.4f);
        for (int i = 0; i <= 4; i++) {
            float tx = barX0 + barW * (i / 4f);
            c.drawLine(tx, cy - 6f, tx, cy + 6f, tick);
        }

        float frac = 0.5f;
        if (has) {
            int span = Math.max(1, tmax - tmin);
            frac = Math.max(0.06f, Math.min(0.94f, (temp - tmin) / (float) span));
        }
        float knobX = barX0 + barW * frac;

        // Glowing cyan filled bar from LO to current temp
        CyberStyle.drawGlowLine(c, barX0, cy, knobX, cy, CyberStyle.CYAN, 4.5f, 8f, 165);
        CyberStyle.drawGlowDot(c, knobX, cy, 7.5f, 0xFFE8FEFF, 12f);
    }

    // =========================================================================
    // 4-SLOT LIVE HOURLY TEMPERATURE CURVE
    // =========================================================================
    private static void drawHourlyCurveBand(Context ctx, Canvas c,
                                            float x0, float x1, float y0, float y1,
                                            String[] labels, int[] temps, boolean has) {
        int n = 4;
        float w = x1 - x0;
        float padX = 36f;
        float stepX = (w - padX * 2f) / (n - 1);

        int minT = temps[0], maxT = temps[0];
        for (int i = 1; i < n; i++) {
            if (temps[i] < minT) minT = temps[i];
            if (temps[i] > maxT) maxT = temps[i];
        }
        int span = Math.max(2, maxT - minT);

        float timeY    = y0 + 18f;
        float tempY    = y0 + 46f;
        float curveTop = y0 + 62f;
        float curveBot = y1 - 8f;

        float[] px = new float[n];
        float[] py = new float[n];

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTextAlign(Paint.Align.CENTER);

        for (int i = 0; i < n; i++) {
            float cx = x0 + padX + stepX * i;
            px[i] = cx;
            float norm = (temps[i] - minT) / (float) span;
            py[i] = curveBot - norm * Math.max(14f, curveBot - curveTop);

            p.setTypeface(CyberStyle.fontMono(ctx));
            p.setTextSize(15.5f);
            p.setColor(0xFF8AA8BC);
            c.drawText(labels[i], cx, timeY, p);

            p.setTypeface(CyberStyle.fontBold(ctx));
            p.setTextSize(26f);
            p.setColor(CyberStyle.TEXT);
            c.drawText(has ? (temps[i] + "°") : "--°", cx, tempY, p);
        }

        // Smooth glowing Bezier temperature curve + subtle fill
        Path curve = new Path();
        curve.moveTo(px[0], py[0]);
        for (int i = 0; i < n - 1; i++) {
            float midX = (px[i] + px[i + 1]) * 0.5f;
            curve.cubicTo(midX, py[i], midX, py[i + 1], px[i + 1], py[i + 1]);
        }

        Path area = new Path(curve);
        area.lineTo(px[n - 1], curveBot + 6f);
        area.lineTo(px[0], curveBot + 6f);
        area.close();
        Paint areaP = new Paint(Paint.ANTI_ALIAS_FLAG);
        areaP.setShader(new LinearGradient(0f, curveTop, 0f, curveBot + 8f,
                0x305EF6FF, 0x005EF6FF, Shader.TileMode.CLAMP));
        c.drawPath(area, areaP);

        CyberStyle.drawGlowPath(c, curve, CyberStyle.CYAN, 3.0f, 8f, 175);
        for (int i = 0; i < n; i++) {
            CyberStyle.drawGlowDot(c, px[i], py[i], 5.5f, 0xFFE8FEFF, 10f);
        }
    }

    // =========================================================================
    // POP / PRECIPITATION SEGMENTED BAR ROW
    // =========================================================================
    private static void drawPopSegmentedRow(Context ctx, Canvas c,
                                            float x0, float x1, float baselineY,
                                            int[] precips, boolean has) {
        Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
        lp.setTypeface(CyberStyle.fontMono(ctx));
        lp.setTextSize(15.5f);
        lp.setLetterSpacing(0.03f);
        lp.setColor(0xFF8AA8BC);
        String lbl = "POP / PRECIPITATION";
        c.drawText(lbl, x0, baselineY, lp);

        float startX = x0 + lp.measureText(lbl) + 22f;
        float availW = x1 - startX;
        float slotW  = availW / 3f;

        Paint vp = new Paint(Paint.ANTI_ALIAS_FLAG);
        vp.setTypeface(CyberStyle.fontBold(ctx));
        vp.setTextSize(19f);
        vp.setTextAlign(Paint.Align.RIGHT);

        // Display upcoming 3 precipitation intervals (indices 1, 2, 3)
        for (int i = 0; i < 3; i++) {
            int pct = precips[Math.min(3, i + 1)];
            float sx0 = startX + i * slotW;
            float sx1 = sx0 + slotW - (i < 2 ? 22f : 0f);
            float barW = Math.max(54f, (sx1 - sx0) - 56f);
            float frac = has ? (pct / 100f) : 0f;
            int barCol = pct >= 60 ? CyberStyle.CYAN : 0xCC5EF6FF;

            CyberStyle.drawGlowingSegmentedBar(c, sx0, baselineY - 13f, barW, 13f, 8,
                    frac, barCol, 0xFF142230);

            vp.setColor(pct >= 60 ? CyberStyle.CYAN : CyberStyle.TEXT);
            c.drawText(has ? (pct + "%") : "--%", sx1, baselineY, vp);
        }
    }

    // =========================================================================
    // BESPOKE HOLOGRAPHIC WEATHER EMBLEMS — ALL 6 ADAPTIVE CASES
    // =========================================================================
    private static void drawHolographicWeatherEmblem(Context ctx, Canvas c,
                                                     float cx, float cy, float R, int wxCase, boolean isDay) {
        // Soft ambient holographic radial backing glow
        Paint amb = new Paint(Paint.ANTI_ALIAS_FLAG);
        amb.setShader(new RadialGradient(cx, cy, R * 1.45f,
                new int[]{wxCase == CASE_STORM ? 0x36EC6458 : 0x325EF6FF, 0x00000000},
                new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, R * 1.45f, amb);

        switch (wxCase) {
            case CASE_CLEAR:
                if (isDay) drawHoloSun(c, cx, cy, R);
                else drawHoloNightMoon(c, cx, cy, R);
                break;
            case CASE_FOG:   drawHoloFog(c, cx, cy, R); break;
            case CASE_RAIN:  drawHoloRain(c, cx, cy, R); break;
            case CASE_STORM: drawHoloStorm(ctx, c, cx, cy, R); break;
            case CASE_SNOW:  drawHoloSnowflake(c, cx, cy, R); break;
            default:         drawHoloCloud(c, cx, cy, R, true); break;
        }
    }

    /** CASE 01 (NIGHT) — Holographic crescent moon + twinkling telemetry stars for Clear Night. */
    private static void drawHoloNightMoon(Canvas c, float cx, float cy, float R) {
        float mr = R * 0.62f;
        Path outer = new Path();
        outer.addCircle(cx - R * 0.08f, cy, mr, Path.Direction.CW);
        Path cut = new Path();
        cut.addCircle(cx + mr * 0.44f, cy - mr * 0.20f, mr * 0.84f, Path.Direction.CW);
        outer.op(cut, Path.Op.DIFFERENCE);

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setShader(new RadialGradient(cx - mr * 0.25f, cy, mr * 1.2f,
                new int[]{0x555EF6FF, 0x1E102A3A}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawPath(outer, fill);
        CyberStyle.drawGlowPath(c, outer, CyberStyle.CYAN, 2.8f, 9f, 185);

        // 3 crisp holographic 4-point stars
        drawHoloStar(c, cx + R * 0.48f, cy - R * 0.46f, R * 0.16f);
        drawHoloStar(c, cx + R * 0.64f, cy - R * 0.05f, R * 0.10f);
        drawHoloStar(c, cx + R * 0.34f, cy + R * 0.42f, R * 0.11f);
    }

    private static void drawHoloStar(Canvas c, float sx, float sy, float r) {
        Path st = new Path();
        st.moveTo(sx, sy - r);
        st.lineTo(sx + r * 0.28f, sy - r * 0.28f);
        st.lineTo(sx + r, sy);
        st.lineTo(sx + r * 0.28f, sy + r * 0.28f);
        st.lineTo(sx, sy + r);
        st.lineTo(sx - r * 0.28f, sy + r * 0.28f);
        st.lineTo(sx - r, sy);
        st.lineTo(sx - r * 0.28f, sy - r * 0.28f);
        st.close();
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFFE4FCFF);
        c.drawPath(st, p);
        CyberStyle.drawGlowPath(c, st, CyberStyle.CYAN, 1.4f, 4f, 140);
    }

    /** CASE 01 — Radiant glowing cyan holographic sun with concentric corona + 16 faceted triangular rays. */
    private static void drawHoloSun(Canvas c, float cx, float cy, float R) {
        float coreR = R * 0.50f;
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setShader(new RadialGradient(cx, cy, coreR,
                new int[]{0x445EF6FF, 0x18102A3A}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, coreR, fill);

        Path disc = new Path();
        disc.addCircle(cx, cy, coreR, Path.Direction.CW);
        CyberStyle.drawGlowPath(c, disc, CyberStyle.CYAN, 3.0f, 9f, 185);

        Paint innerRing = new Paint(Paint.ANTI_ALIAS_FLAG);
        innerRing.setStyle(Paint.Style.STROKE);
        innerRing.setStrokeWidth(1.4f);
        innerRing.setColor(0x999CF8FF);
        c.drawCircle(cx, cy, coreR * 0.78f, innerRing);

        // 16 sharp faceted triangular rays around corona
        int rays = 16;
        Path rayPath = new Path();
        for (int i = 0; i < rays; i++) {
            double a = i * (Math.PI * 2.0 / rays);
            double da = Math.PI / rays * 0.55;
            float rIn  = coreR + 7f;
            float rOut = (i % 2 == 0) ? (R * 1.02f) : (R * 0.84f);
            rayPath.moveTo(cx + (float) Math.cos(a - da) * rIn, cy + (float) Math.sin(a - da) * rIn);
            rayPath.lineTo(cx + (float) Math.cos(a) * rOut, cy + (float) Math.sin(a) * rOut);
            rayPath.lineTo(cx + (float) Math.cos(a + da) * rIn, cy + (float) Math.sin(a + da) * rIn);
            rayPath.close();
        }
        CyberStyle.drawGlowPath(c, rayPath, CyberStyle.CYAN, 2.0f, 6f, 165);
    }

    /** Builds a sculpted volumetric cloud contour path centered at (cx, cy). */
    private static Path buildCloudPath(float cx, float cy, float rx, float ry) {
        Path p = new Path();
        p.moveTo(cx - rx * 0.72f, cy + ry * 0.52f);
        p.lineTo(cx + rx * 0.72f, cy + ry * 0.52f);
        p.cubicTo(cx + rx * 1.04f, cy + ry * 0.52f, cx + rx * 1.06f, cy - ry * 0.08f, cx + rx * 0.68f, cy - ry * 0.14f);
        p.cubicTo(cx + rx * 0.66f, cy - ry * 0.74f, cx + rx * 0.04f, cy - ry * 0.96f, cx - rx * 0.18f, cy - ry * 0.52f);
        p.cubicTo(cx - rx * 0.52f, cy - ry * 0.72f, cx - rx * 0.96f, cy - ry * 0.28f, cx - rx * 0.88f, cy + ry * 0.14f);
        p.cubicTo(cx - rx * 1.02f, cy + ry * 0.36f, cx - rx * 0.88f, cy + ry * 0.52f, cx - rx * 0.72f, cy + ry * 0.52f);
        p.close();
        return p;
    }

    /** CASE 02 — Double layered glowing cyan holographic cloud with fine etched hatch texture. */
    private static void drawHoloCloud(Canvas c, float cx, float cy, float R, boolean doubleLayer) {
        if (doubleLayer) {
            Path back = buildCloudPath(cx - R * 0.28f, cy - R * 0.18f, R * 0.78f, R * 0.52f);
            Paint bf = new Paint(Paint.ANTI_ALIAS_FLAG);
            bf.setColor(0x221A4B63);
            c.drawPath(back, bf);
            CyberStyle.drawGlowPath(c, back, 0xAA5EF6FF, 1.8f, 5f, 110);
        }

        Path front = buildCloudPath(cx + (doubleLayer ? R * 0.12f : 0f), cy + (doubleLayer ? R * 0.08f : -R * 0.14f),
                R * 0.94f, R * 0.60f);
        Paint ff = new Paint(Paint.ANTI_ALIAS_FLAG);
        ff.setShader(new LinearGradient(cx, cy - R * 0.6f, cx, cy + R * 0.5f,
                0x443B9AB5, 0xCC0A1B2B, Shader.TileMode.CLAMP));
        c.drawPath(front, ff);

        // Subtle etched holographic diagonal hatch lines clipped inside cloud (matches sheet!)
        c.save();
        c.clipPath(front);
        Paint hatch = new Paint(Paint.ANTI_ALIAS_FLAG);
        hatch.setColor(0x285EF6FF);
        hatch.setStrokeWidth(1.2f);
        for (float hx = cx - R * 1.5f; hx < cx + R * 1.5f; hx += 9f) {
            c.drawLine(hx, cy - R, hx - R * 0.45f, cy + R, hatch);
        }
        c.restore();

        CyberStyle.drawGlowPath(c, front, CyberStyle.CYAN, 2.8f, 9f, 185);
    }

    /** CASE 03 — Holographic cloud floating over 3 sinuous glowing cyan mist waves. */
    private static void drawHoloFog(Canvas c, float cx, float cy, float R) {
        drawHoloCloud(c, cx + R * 0.12f, cy - R * 0.06f, R * 0.86f, false);

        for (int i = 0; i < 3; i++) {
            float wy = cy + R * (0.28f + i * 0.22f);
            float hw = R * (1.02f - i * 0.08f);
            Path wave = new Path();
            wave.moveTo(cx - hw, wy);
            wave.cubicTo(cx - hw * 0.35f, wy - 12f, cx + hw * 0.35f, wy + 12f, cx + hw, wy);
            CyberStyle.drawGlowPath(c, wave, i == 1 ? 0xFFE8FEFF : CyberStyle.CYAN, 2.6f, 7f, 165);
        }
    }

    /** CASE 04 — Volumetric storm cloud + dense slanted luminous cyan rain streaks. */
    private static void drawHoloRain(Canvas c, float cx, float cy, float R) {
        drawHoloCloud(c, cx, cy - R * 0.14f, R * 0.90f, false);

        for (int i = -3; i <= 3; i++) {
            float rx = cx + i * (R * 0.24f);
            float ry0 = cy + R * (0.24f + (Math.abs(i) % 2) * 0.08f);
            float len = R * (0.48f - (Math.abs(i) % 2) * 0.10f);
            CyberStyle.drawGlowLine(c, rx, ry0, rx - len * 0.38f, ry0 + len,
                    CyberStyle.CYAN, 2.4f, 6f, 165);
        }
    }

    /** CASE 05 — Storm cloud with crackling crimson energy veins + glowing lightning bolt + red ALERT tag. */
    private static void drawHoloStorm(Context ctx, Canvas c, float cx, float cy, float R) {
        drawHoloCloud(c, cx, cy - R * 0.12f, R * 0.92f, false);

        // Crackling crimson energy veins inside/around storm cloud
        Path vein1 = new Path();
        vein1.moveTo(cx - R * 0.48f, cy - R * 0.34f);
        vein1.lineTo(cx - R * 0.16f, cy - R * 0.18f);
        vein1.lineTo(cx + R * 0.12f, cy - R * 0.36f);
        vein1.lineTo(cx + R * 0.56f, cy - R * 0.10f);
        CyberStyle.drawGlowPath(c, vein1, CyberStyle.RED, 2.2f, 7f, 195);

        // Forked glowing cyan-white lightning bolt striking down
        Path bolt = new Path();
        bolt.moveTo(cx + 6f, cy + R * 0.06f);
        bolt.lineTo(cx - 18f, cy + R * 0.42f);
        bolt.lineTo(cx + 2f, cy + R * 0.42f);
        bolt.lineTo(cx - 16f, cy + R * 0.88f);
        CyberStyle.drawGlowPath(c, bolt, 0xFFE8FEFF, 3.8f, 11f, 225);

        // Crisp crimson ALERT badge top-right of cloud
        Paint ap = new Paint(Paint.ANTI_ALIAS_FLAG);
        ap.setTypeface(CyberStyle.fontBold(ctx));
        ap.setTextSize(15f);
        ap.setLetterSpacing(0.08f);
        CyberStyle.drawNeonText(c, "ALERT", cx + R * 0.62f, cy - R * 0.54f, ap,
                CyberStyle.RED, CyberStyle.RED, 8f, 0f, 130, 0);
    }

    /** CASE 06 — Intricate glowing cyan 6-pointed crystalline holographic snowflake + frost sparks. */
    private static void drawHoloSnowflake(Canvas c, float cx, float cy, float R) {
        Path flake = new Path();
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3.0 - Math.PI / 2.0;
            float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
            float arm = R * 0.94f;
            flake.moveTo(cx, cy);
            flake.lineTo(cx + cos * arm, cy + sin * arm);

            // Two pairs of crystalline chevron branches along each arm
            for (float f : new float[]{0.44f, 0.72f}) {
                float bx = cx + cos * arm * f;
                float by = cy + sin * arm * f;
                float bLen = R * (f < 0.5f ? 0.26f : 0.20f);
                double a1 = a + 0.78, a2 = a - 0.78;
                flake.moveTo(bx, by);
                flake.lineTo(bx + (float) Math.cos(a1) * bLen, by + (float) Math.sin(a1) * bLen);
                flake.moveTo(bx, by);
                flake.lineTo(bx + (float) Math.cos(a2) * bLen, by + (float) Math.sin(a2) * bLen);
            }
        }
        CyberStyle.drawGlowPath(c, flake, CyberStyle.CYAN, 2.8f, 9f, 195);
        CyberStyle.drawGlowDot(c, cx, cy, 6.5f, 0xFFE8FEFF, 10f);

        // Drifting frost sparks
        float[][] sparks = {{-1.05f,-0.52f},{1.02f,-0.46f},{-0.96f,0.62f},{1.08f,0.54f}};
        for (float[] sp : sparks) {
            CyberStyle.drawGlowDot(c, cx + sp[0] * R, cy + sp[1] * R, 2.5f, CyberStyle.CYAN, 6f);
        }
    }

    private static String[] defaultHourLabels() {
        Calendar cal = Calendar.getInstance();
        int h = cal.get(Calendar.HOUR_OF_DAY);
        String[] out = new String[4];
        for (int i = 0; i < 4; i++) {
            out[i] = String.format(Locale.US, "%02d:00", (h + i * 3) % 24);
        }
        return out;
    }

    private static String[] parseStrings(String csv, String[] fallback) {
        if (csv == null || csv.trim().isEmpty()) return fallback;
        String[] parts = csv.split(",");
        if (parts.length < 4) return fallback;
        return new String[]{parts[0].trim(), parts[1].trim(), parts[2].trim(), parts[3].trim()};
    }

    private static int[] parseInts(String csv, int[] fallback) {
        if (csv == null || csv.trim().isEmpty()) return fallback;
        String[] parts = csv.split(",");
        if (parts.length < 4) return fallback;
        int[] out = new int[4];
        for (int i = 0; i < 4; i++) {
            try {
                out[i] = Integer.parseInt(parts[i].trim());
            } catch (Exception e) {
                out[i] = fallback[i];
            }
        }
        return out;
    }
}
