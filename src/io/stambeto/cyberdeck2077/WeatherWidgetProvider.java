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
import android.graphics.Shader;
import android.location.Location;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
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
            int W = Math.max(1, Math.round(dp[0] * scale));
            int H = Math.max(1, Math.round(dp[1] * scale));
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
                bmp = render(ctx, W, H, dp[0], dp[1]);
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
        return render(ctx, 700, 370, 350f, 185f);
    }

    static Bitmap render(Context ctx, int W, int H) {
        return render(ctx, W, H, 350f, 185f);
    }

    /** Draws in resolved dp coordinates so the bitmap and RemoteViews keep the same aspect ratio. */
    static Bitmap render(Context ctx, int W, int H, float dpW, float dpH) {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.RGB_565);
        Canvas c = new Canvas(bmp);
        CyberStyle.syncPalette(ctx);
        c.drawColor(CyberStyle.BG_MAIN);
        c.save();
        c.scale(W / Math.max(1f, dpW), H / Math.max(1f, dpH));

        SharedPreferences sp = CyberStyle.prefs(ctx);
        boolean hasLoc = hasConfiguredLocation(ctx);
        boolean has = sp.getBoolean("wx_has", false);
        int temp = sp.getInt("wx_temp", 0), feels = sp.getInt("wx_feels", 0);
        int hum = sp.getInt("wx_hum", -1), wind = sp.getInt("wx_wind", -1);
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
        int wxCase = classifyCase(code, has ? temp : 99);
        // The published compact/standard bounds overlap; the standard 270×135 default takes priority.
        boolean standard = dpW >= 270f && dpW <= 349f && dpH >= 135f && dpH <= 184f;
        boolean compact = !standard && dpW >= 250f && dpW <= 299f && dpH >= 120f && dpH <= 149f;
        boolean wide = !standard && !compact && dpW >= 350f && dpW <= 440f && dpH >= 185f && dpH <= 280f;
        float shellW = dpW, shellH = dpH;
        float headerScale = 0.40f;
        float headerBase = CyberStyle.HDR_BASELINE_Y * headerScale;
        float headerDivider = CyberStyle.HDR_DIVIDER_Y * headerScale;
        CyberStyle.drawHudPanelMk2(c, shellW, shellH, 5.5f, Math.min(22f, shellH * 0.1f));
        String headerStatus = compact ? (status.startsWith("LIVE") ? "LIVE"
                : (status.startsWith("OFFLINE") ? "OFFLINE" : (status.startsWith("NO FIX") ? "NO FIX" : status)))
                : (status.startsWith("LIVE") ? "LIVE // " + new SimpleDateFormat("HH:mm", Locale.US).format(new Date(epoch)) : status);
        CyberStyle.drawWidgetHeaderAt(ctx, c, shellW, headerBase, headerDivider,
                CyberStyle.HDR_TEXT_SIZE * headerScale,
                "WX // " + CyberStyle.city(ctx), true, CyberStyle.quietStripeColor(), true,
                statusColor, headerStatus, statusColor, true);

        float footerTop = shellH - 18f;
        float bodyTop = headerDivider + 4f;
        float bodyBottom = footerTop - 3f;
        float bodyH = Math.max(54f, bodyBottom - bodyTop);
        float split = shellW * 0.49f;
        float leftX = 12f, leftR = split - 6f;
        float rightX = split + 5f, rightR = shellW - 12f;
        float gap = 4f;
        Paint divider = new Paint(Paint.ANTI_ALIAS_FLAG);
        divider.setColor(CyberStyle.frameBorderColor());
        c.drawRect(split - 0.35f, bodyTop + 1f, split + 0.35f, bodyBottom - 1f, divider);
        divider.setColor(CyberStyle.activeHighlightColor());
        c.drawRect(split - 1f, bodyTop + bodyH * 0.44f, split + 1f, bodyTop + bodyH * 0.56f, divider);
        float heroH;
        if (compact) heroH = bodyH;
        else if (!wide) heroH = bodyH * 0.60f;
        else {
            float lowerZoneH = Math.min(56f, Math.max(38f, bodyH * 0.28f));
            heroH = Math.max(58f, bodyH - lowerZoneH - gap);
        }

        // Hero column: large temperature, distinct condition emblem and feels-like line.
        float heroBase = bodyTop + (compact ? Math.min(heroH * 0.60f, 42f)
                : (wide ? Math.min(heroH * 0.54f, 43f) : 34f));
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(CyberStyle.fontBold(ctx)); p.setColor(CyberStyle.TEXT);
        p.setTextSize(compact ? 38f : (wide ? 43f : 39f));
        String tempText = has ? temp + "°" : "--°";
        drawWeatherFit(c, tempText, leftX, heroBase, p, leftR - leftX - (compact ? 46f : 51f));
        float iconR = Math.min(compact ? 20f : 25f, Math.max(15f, heroH * 0.29f));
        float iconCx = leftR - iconR - 1f;
        float iconCy = bodyTop + Math.min(heroH * 0.48f, 43f);
        drawWeatherBracket(c, iconCx - iconR - 4f, iconCy - iconR - 4f,
                iconCx + iconR + 4f, iconCy + iconR + 4f);
        drawHolographicWeatherEmblem(ctx, c, iconCx, iconCy, iconR, wxCase, day);
        String[] conditions = {"CLEAR", "CLOUDY", "FOG / MIST", "RAIN / SHOWERS", "THUNDERSTORM", "SNOW / FREEZING"};
        p.setTypeface(CyberStyle.fontBold(ctx)); p.setTextSize(compact ? 10f : 10.5f);
        int conditionColor = !has ? CyberStyle.MUTED : (wxCase == CASE_STORM ? CyberStyle.RED
                : (wxCase == CASE_SNOW ? CyberStyle.AMBER : (wxCase == CASE_CLEAR || wxCase == CASE_RAIN
                ? CyberStyle.CYAN : CyberStyle.TEXT)));
        p.setColor(conditionColor);
        drawWeatherFit(c, has ? conditions[wxCase - 1] : "NO WEATHER CACHE", leftX + 1f,
                bodyTop + (compact ? 55f : (wide ? 57f : 47f)), p, leftR - leftX - 2f);
        p.setTypeface(CyberStyle.fontMedium(ctx)); p.setTextSize(9.5f); p.setColor(CyberStyle.MUTED);
        drawWeatherFit(c, has && feels != 0 ? "FEELS LIKE " + feels + "°" : "FEELS LIKE --",
                leftX + 1f, bodyTop + (compact ? 67f : (wide ? 69f : 56f)), p, leftR - leftX - 2f);

        // Right four-slot forecast panel, using the same chamfered cards and frame token as the suite.
        float chartH = compact ? bodyH : Math.max(42f, heroH - 2f);
        drawWeatherPanel(c, rightX, bodyTop, rightR, bodyTop + chartH, shellW < 310f ? 5f : 7f);
        p.setTypeface(CyberStyle.fontBold(ctx)); p.setTextSize(8.5f); p.setColor(CyberStyle.CYAN);
        c.drawText("HOURLY // TEMP & RAIN", rightX + 7f, bodyTop + 12f, p);
        String[] labels = parseStrings(sp.getString("wx_h_labels", ""), new String[]{"--","--","--","--"});
        int[] temps = parseInts(sp.getString("wx_h_temps", ""), new int[]{0,0,0,0});
        int[] pops = parseInts(sp.getString("wx_h_precip", ""), new int[]{0,0,0,0});
        int n = Math.min(4, Math.min(labels.length, Math.min(temps.length, pops.length)));
        float slotW = (rightR - rightX - 14f) / 4f;
        boolean shortChart = chartH <= 60f;
        float labelOffset = shortChart ? 21f : Math.max(23f, chartH * 0.18f);
        float tempOffset = shortChart ? 31f : Math.max(37f, chartH * 0.40f);
        float lineOffset = shortChart ? 35f : Math.max(48f, chartH * 0.54f);
        float popOffset = shortChart ? 42f : chartH - 29f;
        float ticksOffset = shortChart ? 46f : chartH - 25f;
        float labelY = bodyTop + labelOffset;
        float tempY = bodyTop + tempOffset;
        float lineBaseY = bodyTop + lineOffset;
        float popY = bodyTop + popOffset;
        float ticksY = bodyTop + ticksOffset;
        float curveAmplitude = shortChart ? 3f : Math.min(24f, Math.max(10f, chartH * 0.14f));
        float[] pointX = new float[4], pointY = new float[4];
        for (int i = 0; i < 4; i++) {
            float x = rightX + 7f + slotW * (i + 0.5f);
            float y = lineBaseY - (has && i < n ? Math.max(0f, Math.min(1f, (temps[i] + 15f) / 50f)) * curveAmplitude : 0f);
            pointX[i] = x; pointY[i] = y;
            p.setTypeface(CyberStyle.fontMono(ctx)); p.setTextSize(7f); p.setColor(CyberStyle.MUTED);
            drawWeatherCentered(c, has && i < n ? labels[i] : "--", x, labelY, p, slotW - 2f);
            p.setTypeface(CyberStyle.fontBold(ctx)); p.setTextSize(9f); p.setColor(CyberStyle.TEXT);
            drawWeatherCentered(c, has && i < n ? temps[i] + "°" : "--°", x, tempY, p, slotW - 2f);
            p.setTypeface(CyberStyle.fontMono(ctx)); p.setTextSize(7f); p.setColor(CyberStyle.MUTED);
            drawWeatherCentered(c, has && i < n ? pops[i] + "%" : "--", x, popY, p, slotW - 2f);
            for (int tick=0; tick<5; tick++) {
                p.setColor(has && i<n && pops[i] >= (tick+1)*20 ? CyberStyle.CYAN : CyberStyle.OFF_UI);
                float tickW = Math.min(3.2f, (slotW - 10f) / 5f);
                float tx = x - 2.5f * tickW + tick * tickW;
                c.drawRoundRect(tx, ticksY, tx + tickW - 1f, ticksY + 3f, 1f, 1f, p);
            }
        }
        if (has && n > 0) {
            if (n > 1) {
                Path curve = new Path();
                curve.moveTo(pointX[0], pointY[0]);
                for (int i = 0; i < n - 1; i++) {
                    float midX = (pointX[i] + pointX[i + 1]) * 0.5f;
                    curve.cubicTo(midX, pointY[i], midX, pointY[i + 1], pointX[i + 1], pointY[i + 1]);
                }
                float fillBottom = popY - 5f;
                Path area = new Path(curve);
                area.lineTo(pointX[n - 1], fillBottom); area.lineTo(pointX[0], fillBottom); area.close();
                Paint shade = new Paint(Paint.ANTI_ALIAS_FLAG);
                shade.setShader(new LinearGradient(0f, lineBaseY - curveAmplitude, 0f, fillBottom,
                        0x335EF6FF, 0x005EF6FF, Shader.TileMode.CLAMP));
                c.drawPath(area, shade);
                CyberStyle.drawGlowPath(c, curve, CyberStyle.activeHighlightColor(), 1.5f, 4f, 135);
            }
            p.setStyle(Paint.Style.FILL); p.setColor(CyberStyle.TEXT);
            for (int i = 0; i < n; i++) c.drawCircle(pointX[i], pointY[i], 2.3f, p);
        }

        // Daily telemetry occupies the left lower zone in standard and wide buckets.
        if (!compact) {
            float lowerTop = bodyTop + heroH + gap;
            drawDailyRangePanel(c, ctx, leftX, lowerTop, leftR, bodyBottom,
                    tmin, tmax, temp, has, sunsetText(sp.getString("wx_sunset", "")), wide);
        }

        // Standard shows humidity/wind; wide adds the visibility panel.
        if (!compact) {
            float lowerTop = bodyTop + heroH + gap;
            int panelCount = wide ? 3 : 2;
            float panelGap = 3f;
            float panelW = (rightR - rightX - panelGap * (panelCount - 1)) / panelCount;
            String[] names = wide ? new String[]{"HUMIDITY", "WIND", "VISIBILITY"} : new String[]{"HUMIDITY", "WIND"};
            String[] values = {
                    has && hum >= 0 ? hum + "%" : "--",
                    has && wind >= 0 ? wind + " KM/H" : "--",
                    has && sp.getFloat("wx_vis_km", -1f) >= 0f
                            ? String.format(Locale.US, "%.1f KM", sp.getFloat("wx_vis_km", -1f)) : "--"
            };
            for (int i = 0; i < panelCount; i++) {
                float x0 = rightX + i * (panelW + panelGap), x1 = x0 + panelW;
                drawWeatherPanel(c, x0, lowerTop, x1, bodyBottom, 5f);
                p.setTypeface(CyberStyle.fontBold(ctx)); p.setTextSize(7.5f); p.setColor(CyberStyle.MUTED);
                drawWeatherCentered(c, names[i], (x0 + x1) * 0.5f, lowerTop + 12f, p, panelW - 8f);
                p.setTypeface(CyberStyle.fontBold(ctx)); p.setTextSize(wide ? 11f : 9.5f); p.setColor(CyberStyle.TEXT);
                drawWeatherCentered(c, values[i], (x0 + x1) * 0.5f, lowerTop + (wide ? 28f : 22f), p, panelW - 8f);
                if (i == 1 && wide) {
                    p.setTypeface(CyberStyle.fontMono(ctx)); p.setTextSize(7f); p.setColor(CyberStyle.MUTED);
                    drawWeatherCentered(c, has ? sp.getString("wx_wind_dir", "--") : "--", (x0 + x1) * 0.5f,
                            Math.min(bodyBottom - 4f, lowerTop + 39f), p, panelW - 8f);
                }
                if (i == 0) {
                    float barL = x0 + 8f, barR = x1 - 8f;
                    float gapSeg = 1.2f, segW = Math.max(2f, (barR - barL - gapSeg * 7f) / 8f);
                    float barY = bodyBottom - 6f;
                    for (int seg = 0; seg < 8; seg++) {
                        p.setColor(has && hum >= (seg + 1) * 12 ? CyberStyle.CYAN : CyberStyle.OFF_UI);
                        float sx = barL + seg * (segW + gapSeg);
                        c.drawRoundRect(sx, barY, sx + segW, barY + 3f, 1f, 1f, p);
                    }
                }
            }
        }

        // Canonical three-zone footer with a bounded cache-age label and quiet hazard hatch.
        p.setColor(CyberStyle.frameBorderColor());
        c.drawRect(12f, footerTop, shellW - 12f, footerTop + 0.7f, p);
        p.setTypeface(CyberStyle.fontMono(ctx)); p.setTextSize(7.5f); p.setColor(CyberStyle.MUTED);
        String ageLabel = age == Long.MAX_VALUE ? "TAP // SYNC" : (age < 60000L ? "<1M" : (age / 60000L) + "M AGO");
        String footerText = "WX // OPEN-METEO · " + ageLabel;
        if (standard && has && sp.getFloat("wx_vis_km", -1f) >= 0f) {
            footerText += String.format(Locale.US, " · VIS %.1f KM", sp.getFloat("wx_vis_km", -1f));
        }
        drawWeatherFit(c, footerText, 14f, shellH - 5f, p, shellW - 44f);
        CyberStyle.drawHazardStripes(c, shellW - 25f, shellH - 11f, shellW - 13f, shellH - 5f,
                CyberStyle.quietStripeColor(), 3f);
        c.restore();
        return bmp;
    }

    private static void drawWeatherPanel(Canvas c, float x0, float y0, float x1, float y1, float chamfer) {
        Path panel = CyberStyle.chamferPathAsym(x0, y0, x1, y1, chamfer, chamfer);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xEE0E1420); c.drawPath(panel, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1f); p.setColor(CyberStyle.frameBorderColor());
        c.drawPath(panel, p); p.setStyle(Paint.Style.FILL); p.setColor(CyberStyle.activeHighlightColor());
        c.drawRect(x0 + 1f, y0 + 1f, x0 + Math.min(15f, x1 - x0), y0 + 2f, p);
    }

    private static void drawDailyRangePanel(Canvas c, Context ctx, float x0, float y0, float x1, float y1,
                                            int low, int high, int current, boolean has, String sunset,
                                            boolean wide) {
        drawWeatherPanel(c, x0, y0, x1, y1, wide ? 7f : 5f);
        float w = x1 - x0, h = Math.max(20f, y1 - y0);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(CyberStyle.fontBold(ctx)); p.setTextSize(wide ? 8f : 7f); p.setColor(CyberStyle.MUTED);
        c.drawText("DAILY RANGE", x0 + 7f, y0 + 11f, p);
        p.setTypeface(CyberStyle.fontMono(ctx)); p.setTextSize(wide ? 8f : 7f);
        p.setTextAlign(Paint.Align.RIGHT); p.setColor(CyberStyle.AMBER);
        c.drawText("SUNSET " + (has ? sunset : "--"), x1 - 7f, y0 + 11f, p);
        p.setTextAlign(Paint.Align.LEFT);

        float trackL = x0 + Math.max(34f, w * 0.27f);
        float trackR = x1 - Math.max(34f, w * 0.27f);
        if (trackR <= trackL + 12f) {
            trackL = x0 + w * 0.31f;
            trackR = x1 - w * 0.31f;
        }
        float trackY = y0 + Math.max(18f, Math.min(30f, h * 0.60f));
        p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(4f);
        p.setColor(CyberStyle.OFF_UI); c.drawLine(trackL, trackY, trackR, trackY, p);
        if (has && trackR > trackL) {
            p.setShader(new LinearGradient(trackL, trackY, trackR, trackY,
                    new int[]{CyberStyle.CYAN, CyberStyle.AMBER}, null, Shader.TileMode.CLAMP));
            p.setStrokeWidth(3.2f); c.drawLine(trackL, trackY, trackR, trackY, p); p.setShader(null);
        }
        float fraction = high > low ? Math.max(0f, Math.min(1f, (current - low) / (float)(high - low))) : 0.5f;
        float thumbX = trackL + (trackR - trackL) * fraction;

        p.setStyle(Paint.Style.FILL); p.setTypeface(CyberStyle.fontBold(ctx)); p.setTextSize(wide ? 13f : 8.5f);
        p.setColor(has ? CyberStyle.CYAN : CyberStyle.MUTED);
        drawWeatherFit(c, has ? String.format(Locale.US, "%02d°", low) : "--°", x0 + 7f,
                trackY + 4f, p, Math.max(25f, trackL - x0 - 11f));
        p.setTextAlign(Paint.Align.RIGHT); p.setColor(has ? CyberStyle.TEXT : CyberStyle.MUTED);
        drawWeatherFit(c, has ? String.format(Locale.US, "%02d°", high) : "--°", x1 - 7f,
                trackY + 4f, p, Math.max(25f, x1 - trackR - 11f));
        p.setTextAlign(Paint.Align.LEFT);
        if (has && trackR > trackL) {
            p.setColor(CyberStyle.TEXT); c.drawCircle(thumbX, trackY, 4.1f, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1f); p.setColor(CyberStyle.CYAN);
            c.drawCircle(thumbX, trackY, 5.3f, p); p.setStyle(Paint.Style.FILL);
        }
        p.setTypeface(CyberStyle.fontMono(ctx)); p.setTextSize(6.5f); p.setColor(CyberStyle.MUTED);
        c.drawText("LO", x0 + 7f, y1 - 4f, p);
        p.setTextAlign(Paint.Align.RIGHT); c.drawText("HI", x1 - 7f, y1 - 4f, p);
    }

    private static void drawWeatherBracket(Canvas c, float x0, float y0, float x1, float y1) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(CyberStyle.frameBorderColor()); p.setStrokeWidth(0.8f);
        float l = 7f;
        c.drawLine(x0, y0, x0 + l, y0, p); c.drawLine(x0, y0, x0, y0 + l, p);
        c.drawLine(x1 - l, y0, x1, y0, p); c.drawLine(x1, y0, x1, y0 + l, p);
        c.drawLine(x0, y1 - l, x0, y1, p); c.drawLine(x0, y1, x0 + l, y1, p);
        c.drawLine(x1, y1 - l, x1, y1, p); c.drawLine(x1 - l, y1, x1, y1, p);
    }

    private static void drawWeatherFit(Canvas c, String text, float x, float baseline, Paint p, float maxWidth) {
        String value = text == null ? "" : text;
        if (p.measureText(value) > maxWidth) {
            while (value.length() > 1 && p.measureText(value + "…") > maxWidth) value = value.substring(0, value.length() - 1);
            value += "…";
        }
        c.drawText(value, x, baseline, p);
    }

    private static void drawWeatherCentered(Canvas c, String text, float centerX, float baseline, Paint p, float maxWidth) {
        String value = text == null ? "" : text;
        if (p.measureText(value) > maxWidth) {
            while (value.length() > 1 && p.measureText(value + "…") > maxWidth) value = value.substring(0, value.length() - 1);
            value += "…";
        }
        c.drawText(value, centerX - p.measureText(value) * 0.5f, baseline, p);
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
