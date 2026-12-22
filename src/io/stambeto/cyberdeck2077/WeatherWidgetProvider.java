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
import java.util.Locale;
import org.json.JSONObject;

/**
 * WX // <CITY> — MK.II Armored Suite (Picture 08 Left):
 * Live atmospheric HUD with holographic glowing weather icon, recessed Humidity/Wind glass cards,
 * tactical wind compass, and glowing LED thermal range bar.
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
                            + "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m"
                            + "&daily=temperature_2m_max,temperature_2m_min,sunset&timezone=auto&forecast_days=1";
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
                        int feels = (int) Math.round(cur.optDouble("apparent_temperature", temp));
                        int hum = cur.getInt("relative_humidity_2m");
                        int wind = (int) Math.round(cur.getDouble("wind_speed_10m"));
                        int code = cur.getInt("weather_code");
                        int tmax = (int) Math.round(daily.getJSONArray("temperature_2m_max").getDouble(0));
                        int tmin = (int) Math.round(daily.getJSONArray("temperature_2m_min").getDouble(0));
                        String sunsetRaw = daily.has("sunset") && daily.getJSONArray("sunset").length() > 0
                                ? daily.getJSONArray("sunset").optString(0, "") : "";
                        String sunset = "";
                        int tIdx = sunsetRaw.indexOf('T');
                        if (tIdx >= 0 && sunsetRaw.length() >= tIdx + 6) {
                            sunset = sunsetRaw.substring(tIdx + 1, tIdx + 6);
                        }
                        sp.edit()
                                .putInt("wx_temp", temp)
                                .putInt("wx_feels", feels)
                                .putInt("wx_hum", hum)
                                .putInt("wx_wind", wind)
                                .putInt("wx_code", code)
                                .putInt("wx_max", tmax)
                                .putInt("wx_min", tmin)
                                .putString("wx_sunset", sunset)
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
            float[] dp = CyberStyle.resolveWidgetDp(ctx, mgr.getAppWidgetOptions(id), 170f, 170f);
            int W = 500;
            int H = Math.max(440, Math.min(620, Math.round(W * (dp[1] / Math.max(80f, dp[0])))));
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
        return render(ctx, 500, 500);
    }

    static Bitmap render(Context ctx, int W, int H) {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        // 1. MK.II Armored Obsidian Chassis
        CyberStyle.drawHudPanelMk2(c, W, H, 5.5f, 20f);

        SharedPreferences sp = CyberStyle.prefs(ctx);
        int temp = sp.getInt("wx_temp", 16);
        int feels = sp.getInt("wx_feels", temp);
        int hum = sp.getInt("wx_hum", 66);
        int wind = sp.getInt("wx_wind", 30);
        int code = sp.getInt("wx_code", 0);
        int tmax = sp.getInt("wx_max", 17);
        int tmin = sp.getInt("wx_min", 8);
        String sunset = sp.getString("wx_sunset", "");
        boolean hasLoc = hasConfiguredLocation(ctx);
        boolean has = sp.getBoolean("wx_has", false) && hasLoc;

        // 2. MK.II Header: WX // <CITY> + [ENV_SCAN // SECTOR_01] + hazard + LIVE FEED
        String statusLbl = has ? "LIVE FEED" : (hasLoc ? "SYNCING" : "SETUP");
        int statusCol = has ? CyberStyle.CYAN : CyberStyle.RED;
        drawMk2DuoHeader(ctx, c, W,
                "WX // " + CyberStyle.city(ctx),
                "[ENV_SCAN // SECTOR_01]",
                statusLbl, statusCol);

        float hdrDiv = 86f;
        float footY = H - 20f;
        float footTop = H - 38f;
        float bodyH = footTop - hdrDiv;

        // Vertical bands dynamically distributed across H (440..620)
        float thermH = 44f;
        float thermY1 = footTop - 8f;
        float thermY0 = thermY1 - thermH;

        float cardH = Math.max(90f, Math.min(114f, bodyH * 0.275f));
        float cardY1 = thermY0 - 12f;
        float cardY0 = cardY1 - cardH;

        float heroTop = hdrDiv + 6f;
        float heroBot = cardY0 - 10f;
        float heroH = Math.max(132f, heroBot - heroTop);
        float heroCy = (heroTop + heroBot) * 0.5f;

        // =====================================================================
        // 3. HERO ROW: GIANT NEON TEMP + CONDITION (LEFT) & HOLO ICON (RIGHT)
        // =====================================================================
        float iconCx = W - 118f;
        float iconCy = heroCy - 4f;
        float iconScale = Math.max(0.84f, Math.min(1.06f, heroH / 168f));
        drawGlowingWeatherIcon(c, iconCx, iconCy, has ? code : 2, iconScale);

        String tempStr = has ? (temp + "°") : "--°";
        Paint big = new Paint(Paint.ANTI_ALIAS_FLAG);
        big.setTypeface(CyberStyle.fontBold(ctx));
        float bigSz = Math.min(118f, heroH * 0.72f);
        big.setTextSize(bigSz);
        big.setLetterSpacing(0.02f);
        float maxTempW = (iconCx - 66f * iconScale) - 34f;
        while (big.measureText(tempStr) > maxTempW && bigSz > 64f) {
            bigSz -= 3f;
            big.setTextSize(bigSz);
        }
        float tempY = heroCy + bigSz * 0.14f;
        CyberStyle.drawNeonText(c, tempStr, 30f, tempY, big,
                0xFFA4F6FF, CyberStyle.CYAN, 20f, 8f, 135, 170);

        // Condition & feels-like readout under temperature
        String condTxt = has ? (codeLabel(code) + " // FEELS " + feels + "°")
                : (hasLoc ? "SYNCING // ATMOS" : "SET CITY // TAP");
        Paint condP = new Paint(Paint.ANTI_ALIAS_FLAG);
        condP.setTypeface(CyberStyle.fontSemiBold(ctx));
        float condSz = 19.5f;
        condP.setTextSize(condSz);
        condP.setLetterSpacing(0.06f);
        float maxCondW = Math.max(210f, (iconCx - 54f * iconScale) - 32f);
        while (condP.measureText(condTxt) > maxCondW && condSz > 13.5f) {
            condSz -= 1f;
            condP.setTextSize(condSz);
        }
        float condY = Math.min(heroBot - 6f, tempY + 36f);
        CyberStyle.drawNeonText(c, condTxt, 32f, condY, condP,
                CyberStyle.MUTED, CyberStyle.CYAN, 7f, 0f, 75, 0);

        // =====================================================================
        // 4. TWO RECESSED DARK-GLASS SUB-CARDS: HUMIDITY // & WIND //
        // =====================================================================
        float gap = 12f;
        float midX = W * 0.5f;
        drawHumidityCard(ctx, c, 30f, cardY0, midX - gap * 0.5f, cardY1,
                has ? (hum + "%") : "--%", has ? (hum / 100f) : 0f);
        drawWindCard(ctx, c, midX + gap * 0.5f, cardY0, W - 30f, cardY1,
                has ? (wind + " KM/H") : "-- KM/H", has ? Math.min(1f, wind / 60f) : 0f);

        // =====================================================================
        // 5. THERMAL RANGE RECESSED GLASS STRIP WITH GLOWING LED BAR
        // =====================================================================
        CyberStyle.drawGlassCard(c, 30f, thermY0, W - 30f, thermY1, 9f,
                0xCC0D1829, 0xDD070E1A, 0x6600E5FF, 1.5f, false, CyberStyle.CYAN);

        float thermMidY = (thermY0 + thermY1) * 0.5f;
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(CyberStyle.fontMedium(ctx));
        tp.setTextSize(16.5f);
        tp.setLetterSpacing(0.06f);
        tp.setColor(0xFF8EA4BC);
        String tPrefix = "THERMAL RANGE // ";
        c.drawText(tPrefix, 44f, thermMidY + 6f, tp);
        float valX = 44f + tp.measureText(tPrefix);

        Paint tv = new Paint(Paint.ANTI_ALIAS_FLAG);
        tv.setTypeface(CyberStyle.fontBold(ctx));
        tv.setTextSize(18f);
        tv.setLetterSpacing(0.04f);
        String rangeTxt = has ? (tmin + "° — " + tmax + "°") : "--° — --°";
        CyberStyle.drawNeonText(c, rangeTxt, valX, thermMidY + 6f, tv,
                CyberStyle.TEXT, CyberStyle.CYAN, 8f, 3f, 95, 120);

        float thermalFrac = 0f;
        if (has) {
            int span = Math.max(1, tmax - tmin);
            thermalFrac = Math.max(0.12f, Math.min(1f, (float) (temp - tmin) / (float) span));
        }
        float ledW = 112f;
        float ledX0 = W - 44f - ledW;
        CyberStyle.drawGlowingSegmentedBar(c, ledX0, thermMidY - 8f, ledW, 16f, 10,
                thermalFrac, has ? CyberStyle.CYAN : 0xFF314763, 0xFF1A2A40);

        // =====================================================================
        // 6. FOOTER STRIP
        // =====================================================================
        Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);
        fp.setTypeface(CyberStyle.fontMedium(ctx));
        fp.setTextSize(13f);
        fp.setLetterSpacing(0.06f);
        fp.setColor(0xFF7D90A8);
        String leftFoot = (has && !sunset.isEmpty())
                ? ("SUNSET // " + sunset + "  •  ENV v2.41")
                : "ENV DIAGNOSTICS // v2.41";
        c.drawText(leftFoot, 30f, footY, fp);

        float rightEnd = W - 30f;
        float hStripeW = 46f;
        CyberStyle.drawHazardStripes(c, rightEnd - hStripeW, footY - 9.5f, rightEnd, footY - 1f, CyberStyle.RED, 5f);
        fp.setTextAlign(Paint.Align.RIGHT);
        c.drawText(has ? "TAP TO SYNC" : (hasLoc ? "TAP SYNC" : "TAP SETUP"),
                rightEnd - hStripeW - 8f, footY, fp);

        return bmp;
    }

    private static void drawMk2DuoHeader(Context ctx, Canvas c, int w,
                                         String title, String subTag,
                                         String statusText, int statusCol) {
        float rightEdge = w - 28f;

        // Top-right crimson hazard stripes
        float stripeW = 84f;
        CyberStyle.drawHazardStripes(c, rightEdge - stripeW, 30f, rightEdge, 44f, CyberStyle.RED, 7.5f);

        // Sub-right glowing status dot + status badge
        Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
        sp.setTypeface(CyberStyle.fontSemiBold(ctx));
        sp.setTextSize(15.5f);
        sp.setLetterSpacing(0.07f);
        sp.setTextAlign(Paint.Align.RIGHT);
        CyberStyle.drawNeonText(c, statusText, rightEdge, 70f, sp,
                statusCol, statusCol, 8f, 3.5f, 100, 130);
        float stW = sp.measureText(statusText);
        CyberStyle.drawGlowDot(c, rightEdge - stW - 11f, 64.5f, 4.2f, statusCol, 9f);

        // Left glowing title clamped safely before hazard stripes
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(CyberStyle.fontBold(ctx));
        float tSz = 28f;
        tp.setTextSize(tSz);
        tp.setLetterSpacing(0.06f);
        float maxTitleW = (rightEdge - stripeW - 14f) - 28f;
        String out = title == null ? "" : title;
        while (tp.measureText(out) > maxTitleW && tSz > 19f) {
            tSz -= 1.5f;
            tp.setTextSize(tSz);
        }
        if (tp.measureText(out) > maxTitleW) {
            while (out.length() > 1 && tp.measureText(out + "…") > maxTitleW) {
                out = out.substring(0, out.length() - 1);
            }
            out = out + "…";
        }
        CyberStyle.drawNeonText(c, out, 28f, 48f, tp,
                CyberStyle.CYAN, CyberStyle.CYAN, 11f, 5f, 130, 165);

        // Left subtitle micro-tag
        Paint sub = new Paint(Paint.ANTI_ALIAS_FLAG);
        sub.setTypeface(CyberStyle.fontMedium(ctx));
        sub.setTextSize(14f);
        sub.setLetterSpacing(0.06f);
        sub.setColor(0xFF7D90A8);
        c.drawText(subTag, 28f, 70f, sub);

        // Crisp cyan header divider
        Paint div = new Paint();
        div.setColor(0x6600E5FF);
        c.drawRect(26f, 84f, w - 26f, 85.8f, div);
    }

    private static void drawHumidityCard(Context ctx, Canvas c,
                                         float x0, float y0, float x1, float y1,
                                         String value, float frac) {
        CyberStyle.drawGlassCard(c, x0, y0, x1, y1, 10f,
                0xCC0D1829, 0xDD070E1A, 0x6600E5FF, 1.5f, false, CyberStyle.CYAN);

        Paint lbl = new Paint(Paint.ANTI_ALIAS_FLAG);
        lbl.setTypeface(CyberStyle.fontMedium(ctx));
        lbl.setTextSize(15.5f);
        lbl.setLetterSpacing(0.07f);
        lbl.setColor(0xFF8EA4BC);
        c.drawText("HUMIDITY //", x0 + 16f, y0 + 26f, lbl);

        Paint val = new Paint(Paint.ANTI_ALIAS_FLAG);
        val.setTypeface(CyberStyle.fontBold(ctx));
        val.setTextSize(32f);
        val.setLetterSpacing(0.04f);
        CyberStyle.drawNeonText(c, value, x0 + 16f, y1 - 28f, val,
                CyberStyle.TEXT, CyberStyle.CYAN, 10f, 4f, 105, 135);

        // Glowing cyan progress rail at bottom of card
        float gx0 = x0 + 16f, gx1 = x1 - 16f, gy = y1 - 15f;
        Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
        track.setColor(0xFF1A2A40);
        c.drawRoundRect(new RectF(gx0, gy, gx1, gy + 5.5f), 2.8f, 2.8f, track);
        if (frac > 0.01f) {
            float fillEnd = gx0 + (gx1 - gx0) * Math.max(0.06f, Math.min(1f, frac));
            Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
            glow.setColor(0x8800E5FF);
            glow.setMaskFilter(new BlurMaskFilter(6f, BlurMaskFilter.Blur.NORMAL));
            c.drawRoundRect(new RectF(gx0, gy - 1f, fillEnd, gy + 6.5f), 3f, 3f, glow);
            Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
            bar.setColor(CyberStyle.CYAN);
            c.drawRoundRect(new RectF(gx0, gy, fillEnd, gy + 5.5f), 2.8f, 2.8f, bar);
        }
    }

    private static void drawWindCard(Context ctx, Canvas c,
                                     float x0, float y0, float x1, float y1,
                                     String value, float frac) {
        CyberStyle.drawGlassCard(c, x0, y0, x1, y1, 10f,
                0xCC0D1829, 0xDD070E1A, 0x6600E5FF, 1.5f, false, CyberStyle.CYAN);

        Paint lbl = new Paint(Paint.ANTI_ALIAS_FLAG);
        lbl.setTypeface(CyberStyle.fontMedium(ctx));
        lbl.setTextSize(15.5f);
        lbl.setLetterSpacing(0.07f);
        lbl.setColor(0xFF8EA4BC);
        c.drawText("WIND //", x0 + 16f, y0 + 26f, lbl);

        // Right tactical compass rose inside Wind card (circular, zero-stretch)
        float compR = Math.min(22f, (y1 - y0) * 0.23f);
        float compCx = x1 - compR - 14f;
        float compCy = (y0 + y1) * 0.5f + 4f;
        drawWindCompass(c, compCx, compCy, compR);

        // Wind speed value fitted cleanly left of compass
        Paint val = new Paint(Paint.ANTI_ALIAS_FLAG);
        val.setTypeface(CyberStyle.fontBold(ctx));
        float sz = 29f;
        val.setTextSize(sz);
        float maxW = (compCx - compR - 10f) - (x0 + 16f);
        while (val.measureText(value) > maxW && sz > 17f) {
            sz -= 1f;
            val.setTextSize(sz);
        }
        CyberStyle.drawNeonText(c, value, x0 + 16f, y1 - 28f, val,
                CyberStyle.TEXT, CyberStyle.CYAN, 10f, 4f, 100, 130);

        // Subtle wind vector arrow line underneath value
        float ax0 = x0 + 16f;
        float ax1 = Math.max(ax0 + 40f, compCx - compR - 12f);
        float ay = y1 - 12.5f;
        Paint ap = new Paint(Paint.ANTI_ALIAS_FLAG);
        ap.setColor(frac > 0.55f ? CyberStyle.RED : 0x885CA6CC);
        ap.setStrokeWidth(1.8f);
        c.drawLine(ax0, ay, ax1, ay, ap);
        c.drawLine(ax1 - 6f, ay - 3.5f, ax1, ay, ap);
        c.drawLine(ax1 - 6f, ay + 3.5f, ax1, ay, ap);
    }

    private static void drawWindCompass(Canvas c, float cx, float cy, float r) {
        Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(1.8f);
        ring.setColor(0x995CE1FF);
        c.drawCircle(cx, cy, r, ring);

        // 4 cardinal ticks
        Paint tick = new Paint(Paint.ANTI_ALIAS_FLAG);
        tick.setStrokeWidth(1.6f);
        tick.setColor(0xAA00E5FF);
        c.drawLine(cx, cy - r - 4f, cx, cy - r + 2f, tick);
        c.drawLine(cx, cy + r - 2f, cx, cy + r + 4f, tick);
        c.drawLine(cx - r - 4f, cy, cx - r + 2f, cy, tick);
        c.drawLine(cx + r - 2f, cy, cx + r + 4f, cy, tick);

        // Glowing directional arrow pointer (angled NE)
        Path arrow = new Path();
        arrow.moveTo(cx + r * 0.48f, cy - r * 0.48f);
        arrow.lineTo(cx - r * 0.44f, cy - r * 0.06f);
        arrow.lineTo(cx - r * 0.04f, cy + r * 0.06f);
        arrow.lineTo(cx + r * 0.08f, cy + r * 0.46f);
        arrow.close();
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(0xCC00E5FF);
        c.drawPath(arrow, fill);
        CyberStyle.drawGlowPath(c, arrow, CyberStyle.CYAN, 1.4f, 5f, 150);
    }

    /** Holographic glowing angular Cyberpunk weather icons with neon bloom & scanline fill. */
    private static void drawGlowingWeatherIcon(Canvas c, float ix, float iy, int code, float s) {
        // Soft ambient cyan halo floating behind icon on the tactical grid
        Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
        halo.setShader(new RadialGradient(ix, iy, 68f * s,
                new int[]{0x3200E5FF, 0x0E00E5FF, 0x00000000},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(ix, iy, 68f * s, halo);

        if (code == 0) {
            // Clear sky: glowing faceted octagon sun + 8 glowing rays
            Path oct = buildAngularOctagon(ix, iy, 28f * s);
            fillHologramPath(c, oct, CyberStyle.CYAN);
            CyberStyle.drawGlowPath(c, oct, CyberStyle.CYAN, 4.5f, 10f, 185);
            for (int a = 0; a < 8; a++) {
                double rad = Math.toRadians(a * 45);
                float r0 = ((a % 2 == 0) ? 39f : 37f) * s;
                float r1 = ((a % 2 == 0) ? 56f : 49f) * s;
                CyberStyle.drawGlowLine(c,
                        ix + (float) Math.cos(rad) * r0, iy + (float) Math.sin(rad) * r0,
                        ix + (float) Math.cos(rad) * r1, iy + (float) Math.sin(rad) * r1,
                        CyberStyle.CYAN, 4.2f, 7f, 165);
            }
        } else if (code == 1 || code == 2) {
            // Partly cloudy: glowing sun peeking behind upper-right of holographic cloud
            float sx = ix + 24f * s, sy = iy - 22f * s;
            Path sun = buildAngularOctagon(sx, sy, 18f * s);
            CyberStyle.drawGlowPath(c, sun, CyberStyle.CYAN, 3.8f, 8f, 170);
            int[] angles = {-90, -45, 0, 45};
            for (int deg : angles) {
                double rad = Math.toRadians(deg);
                CyberStyle.drawGlowLine(c,
                        sx + (float) Math.cos(rad) * 25f * s, sy + (float) Math.sin(rad) * 25f * s,
                        sx + (float) Math.cos(rad) * 34f * s, sy + (float) Math.sin(rad) * 34f * s,
                        CyberStyle.CYAN, 3.5f, 6f, 155);
            }
            Path cloud = buildAngularCloud(ix - 6f * s, iy + 8f * s, 0.96f * s);
            Paint mask = new Paint(Paint.ANTI_ALIAS_FLAG);
            mask.setColor(0xE008111F);
            c.drawPath(cloud, mask);
            fillHologramPath(c, cloud, CyberStyle.CYAN);
            CyberStyle.drawGlowPath(c, cloud, CyberStyle.CYAN, 4.8f, 11f, 195);
        } else if (code <= 3) {
            // Cloudy / Overcast: iconic glowing holographic cloud (Picture 08)
            Path cloud = buildAngularCloud(ix, iy + 6f * s, 1.04f * s);
            fillHologramPath(c, cloud, CyberStyle.CYAN);
            CyberStyle.drawGlowPath(c, cloud, CyberStyle.CYAN, 5.0f, 12f, 200);
        } else if (code <= 48) {
            // Fog / Mist: glowing cloud + 3 glowing stepped horizontal mist bars
            Path cloud = buildAngularCloud(ix, iy - 6f * s, 0.90f * s);
            fillHologramPath(c, cloud, CyberStyle.CYAN);
            CyberStyle.drawGlowPath(c, cloud, CyberStyle.CYAN, 4.6f, 10f, 185);
            CyberStyle.drawGlowLine(c, ix - 42f * s, iy + 28f * s, ix + 26f * s, iy + 28f * s, CyberStyle.CYAN, 3.8f, 6f, 155);
            CyberStyle.drawGlowLine(c, ix - 26f * s, iy + 40f * s, ix + 44f * s, iy + 40f * s, CyberStyle.CYAN, 3.8f, 6f, 155);
            CyberStyle.drawGlowLine(c, ix - 38f * s, iy + 52f * s, ix + 18f * s, iy + 52f * s, CyberStyle.CYAN, 3.8f, 6f, 155);
        } else if (code <= 67 || (code >= 80 && code <= 82)) {
            // Rain / Showers: glowing cloud + glowing diagonal cyan rain streaks
            Path cloud = buildAngularCloud(ix, iy - 8f * s, 0.94f * s);
            fillHologramPath(c, cloud, CyberStyle.CYAN);
            CyberStyle.drawGlowPath(c, cloud, CyberStyle.CYAN, 4.6f, 10f, 185);
            CyberStyle.drawGlowLine(c, ix - 28f * s, iy + 24f * s, ix - 36f * s, iy + 45f * s, CyberStyle.CYAN, 4.0f, 7f, 175);
            CyberStyle.drawGlowLine(c, ix - 4f * s, iy + 24f * s, ix - 12f * s, iy + 49f * s, CyberStyle.CYAN, 4.0f, 7f, 175);
            CyberStyle.drawGlowLine(c, ix + 20f * s, iy + 24f * s, ix + 12f * s, iy + 45f * s, CyberStyle.CYAN, 4.0f, 7f, 175);
        } else if (code <= 77) {
            // Snow: glowing cloud + 3 glowing faceted diamond snowflakes
            Path cloud = buildAngularCloud(ix, iy - 8f * s, 0.94f * s);
            fillHologramPath(c, cloud, CyberStyle.CYAN);
            CyberStyle.drawGlowPath(c, cloud, CyberStyle.CYAN, 4.6f, 10f, 185);
            CyberStyle.drawGlowPath(c, buildDiamondFlake(ix - 26f * s, iy + 36f * s, 7f * s), CyberStyle.TEXT, 3.2f, 6f, 175);
            CyberStyle.drawGlowPath(c, buildDiamondFlake(ix, iy + 44f * s, 7f * s), CyberStyle.TEXT, 3.2f, 6f, 175);
            CyberStyle.drawGlowPath(c, buildDiamondFlake(ix + 26f * s, iy + 36f * s, 7f * s), CyberStyle.TEXT, 3.2f, 6f, 175);
        } else {
            // Storm: glowing cloud + sharp glowing neon crimson lightning bolt
            Path cloud = buildAngularCloud(ix, iy - 10f * s, 0.94f * s);
            fillHologramPath(c, cloud, CyberStyle.CYAN);
            CyberStyle.drawGlowPath(c, cloud, CyberStyle.CYAN, 4.6f, 10f, 185);
            Path zig = new Path();
            zig.moveTo(ix + 6f * s, iy + 18f * s);
            zig.lineTo(ix - 10f * s, iy + 36f * s);
            zig.lineTo(ix + 4f * s, iy + 36f * s);
            zig.lineTo(ix - 8f * s, iy + 56f * s);
            CyberStyle.drawGlowPath(c, zig, CyberStyle.RED, 4.5f, 9f, 200);
        }
    }

    /** Translucent cyan holographic fill with interior CRT scanlines (matching Picture 08 cloud). */
    private static void fillHologramPath(Canvas c, Path path, int color) {
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor((color & 0x00FFFFFF) | 0x26000000);
        c.drawPath(path, fill);

        c.save();
        c.clipPath(path);
        RectF bounds = new RectF();
        path.computeBounds(bounds, true);
        Paint scan = new Paint();
        scan.setColor((color & 0x00FFFFFF) | 0x33000000);
        for (float y = bounds.top; y <= bounds.bottom; y += 4.5f) {
            c.drawRect(bounds.left, y, bounds.right, y + 1.4f, scan);
        }
        c.restore();
    }

    /** Recognizable angular faceted cloud: flat bottom, 3 distinct faceted bumps on top, chamfered ends. */
    private static Path buildAngularCloud(float cx, float cy, float s) {
        Path p = new Path();
        p.moveTo(cx - 46f * s, cy + 20f * s);
        p.lineTo(cx - 56f * s, cy + 10f * s);
        p.lineTo(cx - 56f * s, cy - 2f * s);
        p.lineTo(cx - 44f * s, cy - 14f * s);
        p.lineTo(cx - 26f * s, cy - 14f * s);
        p.lineTo(cx - 20f * s, cy - 8f * s);
        p.lineTo(cx - 10f * s, cy - 28f * s);
        p.lineTo(cx + 16f * s, cy - 28f * s);
        p.lineTo(cx + 26f * s, cy - 10f * s);
        p.lineTo(cx + 42f * s, cy - 10f * s);
        p.lineTo(cx + 54f * s, cy + 2f * s);
        p.lineTo(cx + 54f * s, cy + 11f * s);
        p.lineTo(cx + 45f * s, cy + 20f * s);
        p.close();
        return p;
    }

    private static Path buildAngularOctagon(float cx, float cy, float r) {
        Path oct = new Path();
        for (int i = 0; i < 8; i++) {
            double rad = Math.toRadians(i * 45.0 + 22.5);
            float x = cx + (float) Math.cos(rad) * r;
            float y = cy + (float) Math.sin(rad) * r;
            if (i == 0) oct.moveTo(x, y);
            else oct.lineTo(x, y);
        }
        oct.close();
        return oct;
    }

    private static Path buildDiamondFlake(float cx, float cy, float r) {
        Path d = new Path();
        d.moveTo(cx, cy - r);
        d.lineTo(cx + r, cy);
        d.lineTo(cx, cy + r);
        d.lineTo(cx - r, cy);
        d.close();
        return d;
    }
}
