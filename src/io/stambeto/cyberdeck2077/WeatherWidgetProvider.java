package io.stambeto.cyberdeck2077;

import android.app.PendingIntent;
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
import android.widget.RemoteViews;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Calendar;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * WX // <CITY> — Living Atmospheric Glass HUD (Concept 3):
 * Dynamic weather-reactive moody sky & volumetric clouds/rain/sun/storm backdrop,
 * glowing hero temperature, vertical HI/LO Thermal Range Spine with graduated ticks,
 * and frosted chamfered 4-slot hourly temperature curve + precipitation % dock.
 */
public class WeatherWidgetProvider extends AppWidgetProvider {

    private static final String ACTION_REFRESH = "io.stambeto.cyberdeck2077.REFRESH_WEATHER";

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        updateAll(ctx, mgr, ids, true);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager mgr,
                                          int appWidgetId, Bundle newOptions) {
        super.onAppWidgetOptionsChanged(ctx, mgr, appWidgetId, newOptions);
        updateAll(ctx, mgr, new int[]{appWidgetId}, false);
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        String a = intent == null ? null : intent.getAction();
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
            new Thread(new Runnable() {
                @Override public void run() {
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
                                + "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m,is_day"
                                + "&hourly=temperature_2m,precipitation_probability"
                                + "&daily=temperature_2m_max,temperature_2m_min,sunset"
                                + "&timezone=auto&forecast_days=2&forecast_hours=15";
                        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
                        conn.setConnectTimeout(7000);
                        conn.setReadTimeout(7000);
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
                            int feels = (int) Math.round(cur.optDouble("apparent_temperature", temp));
                            int hum = cur.getInt("relative_humidity_2m");
                            int wind = (int) Math.round(cur.getDouble("wind_speed_10m"));
                            int code = cur.getInt("weather_code");
                            boolean isDay = cur.optInt("is_day", 1) == 1;
                            int tmax = (int) Math.round(daily.getJSONArray("temperature_2m_max").getDouble(0));
                            int tmin = (int) Math.round(daily.getJSONArray("temperature_2m_min").getDouble(0));
                            String sunsetRaw = daily.has("sunset") && daily.getJSONArray("sunset").length() > 0
                                    ? daily.getJSONArray("sunset").optString(0, "") : "";
                            String sunset = "";
                            int tIdx = sunsetRaw.indexOf('T');
                            if (tIdx >= 0 && sunsetRaw.length() >= tIdx + 6) {
                                sunset = sunsetRaw.substring(tIdx + 1, tIdx + 6);
                            }

                            // Extract 4 upcoming 3-hour forecast points (indices 0, 3, 6, 9)
                            StringBuilder hLabels = new StringBuilder();
                            StringBuilder hTemps  = new StringBuilder();
                            StringBuilder hPrecip = new StringBuilder();
                            JSONObject hourly = j.optJSONObject("hourly");
                            if (hourly != null) {
                                JSONArray times = hourly.optJSONArray("time");
                                JSONArray temps = hourly.optJSONArray("temperature_2m");
                                JSONArray probs = hourly.optJSONArray("precipitation_probability");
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

                            SharedPreferences.Editor ed = sp.edit()
                                    .putInt("wx_temp", temp)
                                    .putInt("wx_feels", feels)
                                    .putInt("wx_hum", hum)
                                    .putInt("wx_wind", wind)
                                    .putInt("wx_code", code)
                                    .putBoolean("wx_is_day", isDay)
                                    .putInt("wx_max", tmax)
                                    .putInt("wx_min", tmin)
                                    .putString("wx_sunset", sunset)
                                    .putBoolean("wx_has", true);
                            if (hLabels.length() > 0) {
                                ed.putString("wx_h_labels", hLabels.toString())
                                  .putString("wx_h_temps", hTemps.toString())
                                  .putString("wx_h_precip", hPrecip.toString());
                            }
                            ed.apply();

                            AppWidgetManager m = AppWidgetManager.getInstance(appCtx);
                            int[] allIds = m.getAppWidgetIds(new ComponentName(appCtx, WeatherWidgetProvider.class));
                            renderAndPush(appCtx, m, allIds);
                            ClockCalendarWidgetProvider.updateAll(appCtx, m,
                                    m.getAppWidgetIds(new ComponentName(appCtx, ClockCalendarWidgetProvider.class)));
                        }
                        conn.disconnect();
                    } catch (Exception ignored) {}
                }
            }).start();
        }
    }

    private static void renderAndPush(Context ctx, AppWidgetManager mgr, int[] ids) {
        if (ids == null || ids.length == 0) return;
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
            float[] dp = CyberStyle.resolveWidgetDp(ctx, mgr.getAppWidgetOptions(id), 170f, 175f);
            boolean wide = dp[0] >= 250f;
            int W = wide ? 1000 : 540;
            int H = wide
                    ? Math.max(430, Math.min(620, Math.round(W * (dp[1] / Math.max(120f, dp[0])))))
                    : Math.max(470, Math.min(680, Math.round(W * (dp[1] / Math.max(90f, dp[0])))));
            Bitmap bmp = render(ctx, W, H);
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
        return render(ctx, 540, 560);
    }

    // =========================================================================
    // LIVING ATMOSPHERIC GLASS WEATHER HUD (CONCEPT 3)
    // =========================================================================
    static Bitmap render(Context ctx, int W, int H) {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        SharedPreferences sp = CyberStyle.prefs(ctx);
        int temp   = sp.getInt("wx_temp", 16);
        int feels  = sp.getInt("wx_feels", temp);
        int hum    = sp.getInt("wx_hum", 67);
        int wind   = sp.getInt("wx_wind", 16);
        int code   = sp.getInt("wx_code", 2);
        boolean isDay = sp.getBoolean("wx_is_day", true);
        int tmax   = sp.getInt("wx_max", Math.max(temp, 16));
        int tmin   = sp.getInt("wx_min", Math.min(temp - 4, 9));
        boolean hasLoc = hasConfiguredLocation(ctx);
        boolean has    = sp.getBoolean("wx_has", false) && hasLoc;

        // Parse 4-slot hourly forecast (or synthesize clean graceful defaults before first refresh)
        String[] hLabels = parseStrings(sp.getString("wx_h_labels", ""), defaultHourLabels());
        int[] hTemps     = parseInts(sp.getString("wx_h_temps", ""), new int[]{temp, temp - 2, temp - 4, Math.max(tmin, temp - 5)});
        int[] hPrecip    = parseInts(sp.getString("wx_h_precip", ""), new int[]{10, 20, 35, 45});

        // 1. MK.II Armored Obsidian Chassis
        CyberStyle.drawHudPanelMk2(c, W, H, 5.5f, 20f);

        // 2. Living Dynamic Atmospheric Weather Backdrop clipped cleanly inside inner glass
        c.save();
        Path innerClip = CyberStyle.chamferPath(14f, 14f, W - 14f, H - 14f, 16f);
        c.clipPath(innerClip);
        drawAtmosphericBackdrop(c, W, H, code, isDay);
        c.restore();

        // Re-stroke thin subtle inner Kiroshi rail over the backdrop edges so frame stays razor sharp
        Paint rail = new Paint(Paint.ANTI_ALIAS_FLAG);
        rail.setStyle(Paint.Style.STROKE);
        rail.setStrokeWidth(1.4f);
        rail.setColor(0x5550949D);
        c.drawPath(innerClip, rail);

        // 3. Unified Glowing Cyan MK.II Header + cyan accent underline
        String statusLbl = has ? "LIVE FEED" : (hasLoc ? "SYNCING" : "SETUP");
        int statusCol = has ? CyberStyle.GREEN : CyberStyle.RED;
        drawAtmosphericHeader(ctx, c, W, "WX // " + CyberStyle.city(ctx), statusLbl, statusCol);

        float hdrDiv = 78f;
        boolean wide = W >= 800;

        // 4. Layout Geometry
        float dockH   = Math.max(132f, Math.min(168f, H * 0.285f));
        float dockY1  = H - 22f;
        float dockY0  = dockY1 - dockH;
        float heroTop = hdrDiv + 10f;
        float heroBot = dockY0 - 16f;
        float heroH   = Math.max(170f, heroBot - heroTop);

        // 5. Left Foreground Hero Readout (16°, CLOUDY // FEELS 13°, HUM · WIND)
        float leftX = 34f;
        Paint tempP = new Paint(Paint.ANTI_ALIAS_FLAG);
        tempP.setTypeface(CyberStyle.fontBold(ctx));
        float tempSz = Math.min(118f, Math.max(82f, heroH * 0.48f));
        tempP.setTextSize(tempSz);
        tempP.setLetterSpacing(-0.02f);
        String tempStr = has ? (temp + "°") : "--°";
        float tempY = heroTop + heroH * 0.50f;
        CyberStyle.drawNeonText(c, tempStr, leftX, tempY, tempP,
                0xFFF4FBFF, CyberStyle.CYAN, 20f, 7f, 115, 145);

        Paint condP = new Paint(Paint.ANTI_ALIAS_FLAG);
        condP.setTypeface(CyberStyle.fontBold(ctx));
        float condSz = wide ? 24f : 21f;
        condP.setTextSize(condSz);
        condP.setLetterSpacing(0.04f);
        condP.setColor(0xFFEBF4FA);
        String condLine = has ? (codeLabel(code) + " // FEELS " + feels + "°")
                : (hasLoc ? "SYNCING FEED..." : "TAP TO SET CITY");
        float condY = tempY + 34f;
        c.drawText(condLine, leftX + 2f, condY, condP);

        Paint metaP = new Paint(Paint.ANTI_ALIAS_FLAG);
        metaP.setTypeface(CyberStyle.fontMono(ctx));
        metaP.setTextSize(wide ? 16.5f : 14f);
        metaP.setLetterSpacing(0.03f);
        metaP.setColor(0xFFA9C2D6);
        String metaLine = has
                ? ("HUM " + hum + "%  ·  WIND " + wind + " KM/H")
                : "OPEN-METEO // STANDBY";
        c.drawText(metaLine, leftX + 2f, condY + 25f, metaP);

        // 6. Right Foreground Vertical Thermal Range Spine (16° HI / glowing node / 09° LO)
        float spineX = W - 52f;
        float spTop  = heroTop + heroH * 0.16f;
        float spBot  = heroBot - 14f;
        drawThermalSpine(ctx, c, spineX, spTop, spBot, temp, tmin, tmax, has);

        // 7. Bottom Frosted Asymmetric-Chamfered Hourly Forecast Curve Dock
        drawHourlyCurveDock(ctx, c, 28f, dockY0, W - 28f, dockY1, hLabels, hTemps, hPrecip, has);

        return bmp;
    }

    // =========================================================================
    // LIVING ATMOSPHERIC SKY BACKDROP (REACTS TO LIVE WEATHER CODE & DAY/NIGHT)
    // =========================================================================
    private static void drawAtmosphericBackdrop(Canvas c, int W, int H, int code, boolean isDay) {
        boolean isClear = (code == 0);
        boolean isRain  = (code >= 51 && code <= 67) || (code >= 80 && code <= 82);
        boolean isSnow  = (code >= 71 && code <= 77);
        boolean isStorm = (code >= 95);
        boolean isFog   = (code >= 45 && code <= 48);

        // 1. Rich Atmospheric Sky Gradient
        Paint sky = new Paint(Paint.ANTI_ALIAS_FLAG);
        int topCol, midCol, horCol;
        if (isClear && isDay) {
            topCol = 0xFF0A1728;
            midCol = 0xFF13314A;
            horCol = 0xFF285266;
        } else if (isClear) {
            topCol = 0xFF050914;
            midCol = 0xFF0B182A;
            horCol = 0xFF153042;
        } else if (isStorm) {
            topCol = 0xFF070B14;
            midCol = 0xFF142130;
            horCol = 0xFF1E3747;
        } else if (isRain) {
            topCol = 0xFF08101C;
            midCol = 0xFF132738;
            horCol = 0xFF214658;
        } else {
            // Cloudy / Overcast / Fog — signature Concept 3 moody slate-cyan storm atmosphere
            topCol = 0xFF09121E;
            midCol = 0xFF172D3D;
            horCol = 0xFF275060;
        }
        sky.setShader(new LinearGradient(0f, 60f, 0f, H * 0.72f,
                new int[]{topCol, midCol, horCol, 0xFF070C14},
                new float[]{0f, 0.42f, 0.78f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0f, 60f, W, H, sky);

        // 2. Distant Glowing Atmospheric Horizon Mist / Ocean Reflection (Concept 3 signature depth!)
        float horY = H * 0.56f;
        Paint horGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        int glowCol = (isClear && isDay) ? 0x55F5C842 : 0x555EF6FF;
        horGlow.setShader(new RadialGradient(W * 0.54f, horY, W * 0.52f,
                new int[]{glowCol, 0x1A5EF6FF, 0x00000000},
                new float[]{0f, 0.52f, 1f}, Shader.TileMode.CLAMP));
        c.save();
        c.scale(1f, 0.34f, W * 0.54f, horY);
        c.drawCircle(W * 0.54f, horY, W * 0.52f, horGlow);
        c.restore();

        // Subtle horizontal water/horizon reflection shimmer lines below horizon
        Paint ref = new Paint(Paint.ANTI_ALIAS_FLAG);
        ref.setStrokeWidth(1.2f);
        for (int i = 0; i < 6; i++) {
            float ry = horY + 10f + i * 11f;
            float hw = W * (0.24f - i * 0.028f);
            ref.setColor((isClear && isDay) ? (0x24F5C842) : (0x225EF6FF));
            c.drawLine(W * 0.54f - hw, ry, W * 0.54f + hw, ry, ref);
        }

        // 3. Weather-Specific Volumetric Elements
        if (isClear && isDay) {
            // Radiant soft cyber-solar orb in upper-right sky
            float sx = W * 0.72f, sy = H * 0.28f;
            Paint sun = new Paint(Paint.ANTI_ALIAS_FLAG);
            sun.setShader(new RadialGradient(sx, sy, W * 0.28f,
                    new int[]{0xCCFFF6B8, 0x55F5C842, 0x145EF6FF, 0x00000000},
                    new float[]{0f, 0.28f, 0.65f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(sx, sy, W * 0.28f, sun);
        } else if (isClear) {
            // Clear night starfield + subtle crescent moonlight glow
            Paint star = new Paint(Paint.ANTI_ALIAS_FLAG);
            float[][] stars = {
                    {0.18f,0.22f},{0.32f,0.18f},{0.48f,0.25f},{0.64f,0.19f},{0.80f,0.24f},
                    {0.25f,0.34f},{0.58f,0.32f},{0.74f,0.36f},{0.88f,0.29f},{0.42f,0.38f}
            };
            for (int i = 0; i < stars.length; i++) {
                star.setColor(i % 3 == 0 ? 0xCC5EF6FF : 0xAAFFFFFF);
                c.drawCircle(W * stars[i][0], H * stars[i][1], i % 3 == 0 ? 2.2f : 1.5f, star);
            }
            float mx = W * 0.72f, my = H * 0.26f;
            Paint moonAura = new Paint(Paint.ANTI_ALIAS_FLAG);
            moonAura.setShader(new RadialGradient(mx, my, W * 0.22f,
                    new int[]{0x44A8E8FF, 0x125EF6FF, 0x00000000},
                    new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(mx, my, W * 0.22f, moonAura);
        } else {
            // Layered volumetric dark storm-cloud puffs with soft backlit cyan-silver edges
            float[][] clouds = {
                    {0.26f, 0.27f, 0.20f, 0.72f},
                    {0.44f, 0.23f, 0.24f, 0.85f},
                    {0.62f, 0.25f, 0.22f, 0.88f},
                    {0.78f, 0.30f, 0.19f, 0.70f},
                    {0.52f, 0.34f, 0.26f, 0.78f},
                    {0.34f, 0.36f, 0.20f, 0.65f}
            };
            Paint cp = new Paint(Paint.ANTI_ALIAS_FLAG);
            for (float[] cl : clouds) {
                float gx = W * cl[0];
                float gy = H * cl[1];
                float gr = W * cl[2];
                // Subtle sunlit/cyan backlit top halo behind cloud puff
                cp.setShader(new RadialGradient(gx, gy - gr * 0.25f, gr * 1.05f,
                        new int[]{isStorm ? 0x3A68A0B8 : 0x447EC8DC, 0x181B3548, 0x00000000},
                        new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
                c.drawCircle(gx, gy - gr * 0.12f, gr * 1.05f, cp);

                // Sculpted dark moody cloud core
                cp.setShader(new RadialGradient(gx + gr * 0.08f, gy + gr * 0.10f, gr * 0.90f,
                        new int[]{0xAA0C1824, 0x66132534, 0x00000000},
                        new float[]{0f, 0.60f, 1f}, Shader.TileMode.CLAMP));
                c.drawCircle(gx, gy + gr * 0.06f, gr * 0.90f, cp);
            }
        }

        // 4. Slanted Atmospheric Rain Streaks (dense for rain/storm, delicate mist drizzle for cloudy)
        if (isRain || isStorm || (!isClear && !isSnow && !isFog)) {
            int count = isRain || isStorm ? 26 : 12;
            Paint rp = new Paint(Paint.ANTI_ALIAS_FLAG);
            rp.setStrokeCap(Paint.Cap.ROUND);
            rp.setStrokeWidth(isRain || isStorm ? 1.7f : 1.1f);
            rp.setColor(isRain || isStorm ? 0x558AEFFF : 0x267AD2E6);
            for (int i = 0; i < count; i++) {
                float rx = W * (((i * 37 + 19) % 94 + 3) / 100f);
                float ry = H * (0.17f + ((i * 53 + 11) % 44) / 100f);
                float len = (isRain || isStorm) ? 38f : 26f;
                c.drawLine(rx, ry, rx - len * 0.34f, ry + len, rp);
            }
        } else if (isSnow) {
            Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
            for (int i = 0; i < 24; i++) {
                float sx = W * (((i * 41 + 13) % 92 + 4) / 100f);
                float sy = H * (0.18f + ((i * 29 + 7) % 44) / 100f);
                sp.setColor(i % 2 == 0 ? 0xBBFFFFFF : 0x885EF6FF);
                c.drawCircle(sx, sy, i % 3 == 0 ? 2.8f : 1.8f, sp);
            }
        } else if (isFog) {
            // Soft layered volumetric mist clouds (zero harsh horizontal stripes)
            Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);
            float[][] mists = {
                    {0.30f, 0.36f, 0.42f}, {0.68f, 0.32f, 0.46f}, {0.50f, 0.48f, 0.54f}
            };
            for (float[] m : mists) {
                float mx = W * m[0], my = H * m[1], mr = W * m[2];
                fp.setShader(new RadialGradient(mx, my, mr,
                        new int[]{0x2E8CC8DC, 0x105EF6FF, 0x00000000},
                        new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
                c.save();
                c.scale(1f, 0.38f, mx, my);
                c.drawCircle(mx, my, mr, fp);
                c.restore();
            }
        }

        // 5. Crisp Forked Lightning Vein for Thunderstorms
        if (isStorm) {
            Path bolt = new Path();
            float bx = W * 0.60f;
            float by = H * 0.24f;
            bolt.moveTo(bx, by);
            bolt.lineTo(bx - 18f, by + 48f);
            bolt.lineTo(bx - 4f, by + 52f);
            bolt.lineTo(bx - 26f, by + 110f);
            CyberStyle.drawGlowPath(c, bolt, 0xFFE8FEFF, 2.4f, 9f, 220);
        }

        // 6. Bottom darkening scrim so hero text & hourly dock pop with AAA contrast
        Paint scrim = new Paint();
        scrim.setShader(new LinearGradient(0f, H * 0.36f, 0f, H,
                new int[]{0x00070B12, 0x66070B12, 0xCC060910},
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0f, H * 0.36f, W, H, scrim);
    }

    // =========================================================================
    // UNIFIED GLOWING CYAN HEADER + ACCENT UNDERLINE
    // =========================================================================
    private static void drawAtmosphericHeader(Context ctx, Canvas c, int W,
                                              String title, String statusText, int statusCol) {
        float leftEdge = 34f;
        float rightEdge = W - 28f;

        // Quiet top-right diagonal hazard stripes
        float stripeW = W >= 800 ? 104f : 76f;
        CyberStyle.drawHazardStripes(c, rightEdge - stripeW, 24f, rightEdge, 35f,
                CyberStyle.quietStripeColor(), 6.8f);

        // Status dot + mono LIVE FEED badge
        Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
        sp.setTypeface(CyberStyle.fontMono(ctx));
        sp.setTextSize(13.5f);
        sp.setLetterSpacing(0.04f);
        sp.setTextAlign(Paint.Align.RIGHT);
        sp.setColor(statusCol);
        c.drawText(statusText, rightEdge, 62f, sp);
        float stW = sp.measureText(statusText);
        CyberStyle.drawGlowDot(c, rightEdge - stW - 10f, 57f, 3.8f, statusCol, 8f);

        // Glowing Cyan Rajdhani Bold title
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(CyberStyle.fontBold(ctx));
        float tSz = 26f;
        tp.setTextSize(tSz);
        tp.setLetterSpacing(0.06f);
        float maxTitleW = (rightEdge - stripeW - 14f) - leftEdge;
        String out = title == null ? "" : title;
        while (tp.measureText(out) > maxTitleW && tSz > 18f) {
            tSz -= 1.2f;
            tp.setTextSize(tSz);
        }
        CyberStyle.drawNeonText(c, out, leftEdge, 54f, tp,
                CyberStyle.CYAN, CyberStyle.CYAN, 11f, 5f, 130, 165);

        // Clean hairline divider + signature glowing cyan left accent bar
        Paint div = new Paint();
        div.setColor(0x5550949D);
        c.drawRect(28f, 74f, W - 28f, 75.6f, div);

        Paint accGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        accGlow.setColor(0x775EF6FF);
        accGlow.setMaskFilter(new BlurMaskFilter(5f, BlurMaskFilter.Blur.NORMAL));
        c.drawRect(leftEdge, 72f, leftEdge + 84f, 77f, accGlow);
        Paint acc = new Paint();
        acc.setColor(CyberStyle.CYAN);
        c.drawRect(leftEdge, 73f, leftEdge + 84f, 76.5f, acc);
    }

    // =========================================================================
    // RIGHT VERTICAL THERMAL RANGE SPINE (HI / GLOWING NODE / LO + RULER TICKS)
    // =========================================================================
    private static void drawThermalSpine(Context ctx, Canvas c,
                                         float sx, float yTop, float yBot,
                                         int temp, int tmin, int tmax, boolean has) {
        float h = Math.max(80f, yBot - yTop);
        float frac = 0.5f;
        if (has) {
            int span = Math.max(1, tmax - tmin);
            frac = Math.max(0.08f, Math.min(0.95f, (temp - tmin) / (float) span));
        }
        float nodeY = yBot - h * frac;

        // Outer recessed vertical capsule track
        Paint trkBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        trkBg.setColor(0xCC070E18);
        c.drawRoundRect(new RectF(sx - 6f, yTop - 4f, sx + 6f, yBot + 4f), 6f, 6f, trkBg);
        Paint trkSt = new Paint(Paint.ANTI_ALIAS_FLAG);
        trkSt.setStyle(Paint.Style.STROKE);
        trkSt.setStrokeWidth(1.3f);
        trkSt.setColor(0x6650949D);
        c.drawRoundRect(new RectF(sx - 6f, yTop - 4f, sx + 6f, yBot + 4f), 6f, 6f, trkSt);

        // Glowing cyan mercury column from LO up to current temp node
        Paint colGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        colGlow.setStrokeWidth(10f);
        colGlow.setStrokeCap(Paint.Cap.ROUND);
        colGlow.setColor(0x555EF6FF);
        colGlow.setMaskFilter(new BlurMaskFilter(9f, BlurMaskFilter.Blur.NORMAL));
        c.drawLine(sx, nodeY, sx, yBot, colGlow);

        Paint colBar = new Paint(Paint.ANTI_ALIAS_FLAG);
        colBar.setStrokeWidth(6f);
        colBar.setStrokeCap(Paint.Cap.ROUND);
        colBar.setShader(new LinearGradient(sx, yTop, sx, yBot,
                0xFF7CF8FF, 0xFF287D94, Shader.TileMode.CLAMP));
        c.drawLine(sx, nodeY, sx, yBot, colBar);

        // Bright glowing current-temp node
        CyberStyle.drawGlowDot(c, sx, nodeY, 6.2f, 0xFFE8FEFF, 12f);

        // Precision ruler ticks along right side of spine
        Paint tick = new Paint(Paint.ANTI_ALIAS_FLAG);
        tick.setStrokeWidth(1.3f);
        int ticks = 12;
        for (int i = 0; i <= ticks; i++) {
            float ty = yTop + (h * i) / (float) ticks;
            boolean major = (i % 4 == 0);
            tick.setColor(major ? 0x998BB8CC : 0x5550949D);
            c.drawLine(sx + 10f, ty, sx + (major ? 21f : 16f), ty, tick);
        }

        // Crisp HI and LO monospace labels left of spine
        Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
        lp.setTypeface(CyberStyle.fontMono(ctx));
        lp.setTextAlign(Paint.Align.RIGHT);
        lp.setTextSize(14f);
        lp.setColor(0xFFEBF4FA);
        c.drawText(has ? (tmax + "° HI") : "--° HI", sx - 13f, yTop + 6f, lp);
        lp.setColor(0xFF9EB6C9);
        c.drawText(has ? (String.format(Locale.US, "%02d° LO", tmin)) : "--° LO", sx - 13f, yBot + 4f, lp);
    }

    // =========================================================================
    // BOTTOM FROSTED HOURLY TEMPERATURE CURVE + PRECIPITATION % DOCK
    // =========================================================================
    private static void drawHourlyCurveDock(Context ctx, Canvas c,
                                            float x0, float y0, float x1, float y1,
                                            String[] labels, int[] temps, int[] precips, boolean has) {
        CyberStyle.drawGlassCard(c, x0, y0, x1, y1, 12f,
                0xD60A1320, 0xE6060B14, 0x6650949D, 1.5f, false, CyberStyle.TEAL_FRAME);

        float w = x1 - x0;
        float h = y1 - y0;
        int n = 4;
        float colW = w / (float) n;

        int minT = temps[0], maxT = temps[0];
        for (int i = 1; i < n; i++) {
            if (temps[i] < minT) minT = temps[i];
            if (temps[i] > maxT) maxT = temps[i];
        }
        int span = Math.max(2, maxT - minT);

        float timeY   = y0 + 23f;
        float tempY   = y0 + 49f;
        float curveTop = y0 + 66f;
        float curveBot = y1 - 34f;
        float precipY = y1 - 12f;

        float[] px = new float[n];
        float[] py = new float[n];

        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextAlign(Paint.Align.CENTER);

        for (int i = 0; i < n; i++) {
            float cx = x0 + colW * (i + 0.5f);
            px[i] = cx;
            float norm = (temps[i] - minT) / (float) span;
            py[i] = curveBot - norm * Math.max(16f, (curveBot - curveTop));

            // Time header (e.g. 15:00)
            tp.setTypeface(CyberStyle.fontMono(ctx));
            tp.setTextSize(13f);
            tp.setColor(0xFF8EA8BC);
            c.drawText(labels[i], cx, timeY, tp);

            // Bold hourly temp (e.g. 16°)
            tp.setTypeface(CyberStyle.fontBold(ctx));
            tp.setTextSize(23f);
            tp.setColor(CyberStyle.TEXT);
            c.drawText(has ? (temps[i] + "°") : "--°", cx, tempY, tp);

            // Precipitation probability % below curve (e.g. 25%)
            tp.setTypeface(CyberStyle.fontMono(ctx));
            tp.setTextSize(12.5f);
            tp.setColor(precips[i] >= 50 ? CyberStyle.CYAN : 0xFF7D97A8);
            c.drawText(has ? (precips[i] + "%") : "--%", cx, precipY, tp);
        }

        // Smooth cubic Bezier path across the 4 temperature points
        Path curve = new Path();
        curve.moveTo(px[0], py[0]);
        for (int i = 0; i < n - 1; i++) {
            float midX = (px[i] + px[i + 1]) * 0.5f;
            curve.cubicTo(midX, py[i], midX, py[i + 1], px[i + 1], py[i + 1]);
        }

        // Subtle cyan area-gradient fill beneath the curve
        Path area = new Path(curve);
        area.lineTo(px[n - 1], curveBot + 10f);
        area.lineTo(px[0], curveBot + 10f);
        area.close();
        Paint areaP = new Paint(Paint.ANTI_ALIAS_FLAG);
        areaP.setShader(new LinearGradient(0f, curveTop, 0f, curveBot + 12f,
                0x385EF6FF, 0x005EF6FF, Shader.TileMode.CLAMP));
        c.drawPath(area, areaP);

        // Glowing cyan curve stroke + glowing dot nodes
        CyberStyle.drawGlowPath(c, curve, CyberStyle.CYAN, 2.8f, 8f, 175);
        for (int i = 0; i < n; i++) {
            CyberStyle.drawGlowDot(c, px[i], py[i], 4.8f, 0xFFE8FEFF, 10f);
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
