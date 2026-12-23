package io.stambeto.cyberdeck2077;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.RemoteViews;

/**
 * SIGNAL // <CITY> — MK.II Armored Suite (Picture 05):
 * Adaptive 4x2/4x3 Main Diagnostics Waveform HUD, 4x1 Compact Strip, and 2x2 Tile.
 * Reads exact live (widthDp, heightDp) in onAppWidgetOptionsChanged for zero stretching.
 */
public final class SignalWidgetProvider extends AppWidgetProvider {
    static final String ACTION_DIAGNOSE = "io.stambeto.cyberdeck2077.SIGNAL_DIAGNOSE";

    private static final int COL_STABLE = 0xFF1DED83;
    private static final double DAILY_BAR_SCALE_BYTES = 5.0 * 1024.0 * 1024.0 * 1024.0;

    @Override public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        updateAll(ctx, mgr, ids, true, goAsync());
    }

    @Override public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager mgr,
                                                    int appWidgetId, Bundle newOptions) {
        super.onAppWidgetOptionsChanged(ctx, mgr, appWidgetId, newOptions);
        SignalDiagnosticsManager.Snapshot snap = SignalDiagnosticsManager.readSnapshot(ctx);
        updateOne(ctx, mgr, appWidgetId, newOptions, snap);
    }

    @Override public void onReceive(final Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        String action = intent == null ? null : intent.getAction();
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, SignalWidgetProvider.class));

        if (ACTION_DIAGNOSE.equals(action)) {
            final Context appCtx = ctx.getApplicationContext();
            final PendingResult pr = goAsync();
            // Start ping FIRST so pinging=true is already set before rendering "PROBING // 8.8.8.8"
            SignalDiagnosticsManager.runPingDiagnose(appCtx, true, new Runnable() {
                @Override public void run() {
                    try {
                        AppWidgetManager m = AppWidgetManager.getInstance(appCtx);
                        updateAll(appCtx, m, m.getAppWidgetIds(new ComponentName(appCtx, SignalWidgetProvider.class)), false);
                    } finally {
                        if (pr != null) {
                            try { pr.finish(); } catch (Exception ignored) { }
                        }
                    }
                }
            });
            updateAll(ctx, mgr, ids, false);
        } else if ("io.stambeto.cyberdeck2077.REFRESH_ALL".equals(action)) {
            updateAll(ctx, mgr, ids, false);
        }
    }

    static void updateAll(final Context ctx, AppWidgetManager mgr, int[] ids, boolean triggerPing) {
        updateAll(ctx, mgr, ids, triggerPing, null);
    }

    static void updateAll(final Context ctx, AppWidgetManager mgr, int[] ids,
                          boolean triggerPing, final PendingResult pr) {
        if (ids == null || ids.length == 0) {
            if (pr != null) {
                try { pr.finish(); } catch (Exception ignored) { }
            }
            return;
        }
        final Context appCtx = ctx.getApplicationContext();
        if (triggerPing) {
            SignalDiagnosticsManager.runPingDiagnose(appCtx, false, new Runnable() {
                @Override public void run() {
                    try {
                        AppWidgetManager m = AppWidgetManager.getInstance(appCtx);
                        int[] cur = m.getAppWidgetIds(new ComponentName(appCtx, SignalWidgetProvider.class));
                        if (cur != null && cur.length > 0) {
                            SignalDiagnosticsManager.Snapshot s2 = SignalDiagnosticsManager.readSnapshot(appCtx);
                            for (int id : cur) updateOne(appCtx, m, id, m.getAppWidgetOptions(id), s2);
                        }
                    } finally {
                        if (pr != null) {
                            try { pr.finish(); } catch (Exception ignored) { }
                        }
                    }
                }
            });
        } else if (pr != null) {
            try { pr.finish(); } catch (Exception ignored) { }
        }
        SignalDiagnosticsManager.Snapshot snap = SignalDiagnosticsManager.readSnapshot(ctx);
        for (int id : ids) {
            updateOne(ctx, mgr, id, mgr.getAppWidgetOptions(id), snap);
        }
    }

    private static void updateOne(Context ctx, AppWidgetManager mgr, int appWidgetId,
                                  Bundle opts, SignalDiagnosticsManager.Snapshot s) {
        float[] dp = CyberStyle.resolveWidgetDp(ctx, opts, 350f, 165f);
        float innerW = Math.max(110f, dp[0]);
        float innerH = Math.max(52f, dp[1]);

        boolean isTile = innerW < 235f;
        boolean isStrip = !isTile && innerH < 120f;

        Bitmap bmp;
        int layoutId;
        if (isTile) {
            int W = 520;
            int H = Math.max(420, Math.min(680, Math.round(W * (innerH / innerW))));
            bmp = renderTile(ctx, s, W, H);
            layoutId = R.layout.widget_signal_tile;
        } else if (isStrip) {
            int W = 1000;
            int H = Math.max(170, Math.min(280, Math.round(W * (innerH / innerW))));
            bmp = renderStrip(ctx, s, W, H);
            layoutId = R.layout.widget_signal_strip;
        } else {
            int W = 1000;
            int H = Math.max(410, Math.min(820, Math.round(W * (innerH / innerW))));
            bmp = renderMain(ctx, s, W, H);
            layoutId = R.layout.widget_signal;
        }

        PendingIntent piDiag = PendingIntent.getBroadcast(ctx, 1700,
                new Intent(ctx, SignalWidgetProvider.class).setAction(ACTION_DIAGNOSE),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent netPanel = new Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY);
        netPanel.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent piNet = PendingIntent.getActivity(ctx, 1701, netPanel,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), layoutId);
        rv.setImageViewBitmap(R.id.img_signal_bg, bmp);
        rv.setOnClickPendingIntent(R.id.sig_zone_diag, piDiag);
        rv.setOnClickPendingIntent(R.id.sig_zone_net, piNet);
        mgr.updateAppWidget(appWidgetId, rv);
    }

    // =========================================================================
    // PICTURE 05: SIGNAL // <CITY> — MK.II ARMORED DIAGNOSTICS HUD (4x2 / 4x3)
    // =========================================================================
    static Bitmap renderMain(Context ctx, SignalDiagnosticsManager.Snapshot s, int W, int H) {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        boolean roomy = H >= 560;

        // 1. MK.II Armored Obsidian Chassis
        CyberStyle.drawHudPanelMk2(c, W, H, 5.5f, 22f);

        String city = CyberStyle.city(ctx);
        String shortNet = s.isWifi ? "WI-FI" : ("5G".equals(s.netHero) ? "5G NR" : s.netHero);
        String statusTxt = !s.online ? "UPLINK: OFFLINE"
                : (s.diagnosing ? "PROBING // 8.8.8.8" : ("UPLINK: STABLE // " + shortNet));
        int statusCol = !s.online ? CyberStyle.RED : CyberStyle.CYAN;

        // 2. Clean Kiroshi Header (clean breathing room inside asymmetric 45° chamfer)
        drawMk2Header(ctx, c, W, 56f, 70f, "SIGNAL // " + city, statusTxt, statusCol);

        float bodyTop = 80f;
        float footY   = H - 28f;
        float bodyBot = H - 46f;
        float bodyH   = Math.max(280f, bodyBot - bodyTop);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        // 3-Column Layout matching Picture 05
        float c1x0 = 28f, c1x1 = 278f;
        float c2x0 = 290f, c2x1 = 552f;
        float c3x0 = 564f, c3x1 = W - 28f;

        // =====================================================================
        // COLUMN 1: 5G HERO + SIGNAL BARS + dBm  &  PING / JITTER CARD
        // =====================================================================
        float heroH = Math.min(200f, bodyH * 0.46f);
        float heroBot = bodyTop + heroH;

        // Decorative corner tech bracket at top-right of 5G zone
        drawCornerAccent(c, c1x1 - 2f, bodyTop + 4f, 16f, true, false);
        drawCornerAccent(c, c1x1 - 2f, heroBot - 6f, 14f, true, true);
        drawMicroCircuit(c, c1x1 - 54f, bodyTop + 14f, 44f, 22f);

        // Big glowing Cyan 5G / 4G / WI-FI hero with two-pass holographic bloom
        float heroSz = s.netHero.length() > 2 ? (roomy ? 66f : 56f) : (roomy ? 94f : 80f);
        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(heroSz);
        int heroCol = s.online ? CyberStyle.CYAN : CyberStyle.MUTED;
        float heroBaseY = bodyTop + heroSz * 0.88f;
        CyberStyle.drawNeonText(c, s.netHero, c1x0 + 2f, heroBaseY, p,
                heroCol, heroCol, 18f, 8f, 140, 175);

        // 5-bar glowing Cyan signal ramp + glowing dBm right next to it
        float barsH = roomy ? 42f : 35f;
        float barsY = heroBot - barsH - 30f;
        drawMk2SignalBars(c, c1x0 + 2f, barsY, 92f, barsH, s.bars, s.online);

        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(roomy ? 30f : 27f);
        String dbmTxt = s.dbm < 0 ? (s.dbm + " dBm") : "-- dBm";
        int dbmCol = s.online ? CyberStyle.CYAN : CyberStyle.MUTED;
        CyberStyle.drawNeonText(c, dbmTxt, c1x0 + 102f, barsY + barsH - 2f, p,
                dbmCol, dbmCol, 10f, 4.5f, 120, 150);

        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(15f);
        p.setLetterSpacing(0.05f);
        p.setColor(0xFF96AAC2);
        c.drawText(clip(s.dbmKind + " // " + s.netSub, p, c1x1 - c1x0 - 8f), c1x0 + 2f, heroBot - 6f, p);

        // Bottom Ping + Jitter recessed sub-panel
        float pingTop = heroBot + 8f;
        drawMk2SubPanel(c, c1x0, pingTop, c1x1, bodyBot, 8f);
        float pingH = bodyBot - pingTop;

        float r1Cy = pingTop + pingH * 0.30f;
        int pingCol = s.pingOk ? COL_STABLE : (s.online ? CyberStyle.CYAN : CyberStyle.RED);
        drawPingReticleMk2(c, c1x0 + 34f, r1Cy + 4f, roomy ? 23f : 19f, pingCol);

        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(15.5f);
        p.setLetterSpacing(0.05f);
        p.setColor(0xFF9EB0C8);
        c.drawText("PING // 8.8.8.8", c1x0 + 66f, r1Cy - 6f, p);

        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(roomy ? 36f : 31f);
        String pingVal = s.pingMs > 0 ? (s.pingMs + " ms") : "-- ms";
        drawGlowText(c, pingVal, c1x0 + 66f, r1Cy + (roomy ? 28f : 24f), p, pingCol, 6f);

        float r2Y = pingTop + pingH * 0.68f;
        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(15.5f);
        p.setColor(0xFF9EB0C8);
        c.drawText("JITTER // LIVE", c1x0 + 16f, r2Y - 4f, p);

        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(roomy ? 34f : 29f);
        String jitVal = s.pingMs > 0 ? (s.jitterMs + " ms") : "-- ms";
        drawGlowText(c, jitVal, c1x0 + 16f, r2Y + (roomy ? 28f : 24f), p, pingCol, 6f);

        drawMicroTelemetryBars(c, c1x1 - 66f, bodyBot - 22f, 54f, 10f);

        // =====================================================================
        // COLUMN 2: LIVE TRAFFIC CARD  &  DATA CONSUMED CARD
        // =====================================================================
        float trH = Math.min(185f, bodyH * 0.42f);
        float trBot = bodyTop + trH;
        drawMk2SubPanel(c, c2x0, bodyTop, c2x1, trBot, 8f);
        drawSubPanelHeader(ctx, c, c2x0, bodyTop, c2x1, "LIVE TRAFFIC", null);

        float trMidY = bodyTop + 38f + (trH - 42f) * 0.50f;
        float colHalfW = (c2x1 - c2x0 - 24f) * 0.5f;
        drawTrafficStatMk2(ctx, c, c2x0 + 14f, trMidY, "DOWN", s.downKbps, true, roomy);
        drawTrafficStatMk2(ctx, c, c2x0 + 14f + colHalfW + 6f, trMidY, "UP", s.upKbps, false, roomy);

        // Bottom DATA CONSUMED sub-panel
        float dataTop = trBot + 12f;
        drawMk2SubPanel(c, c2x0, dataTop, c2x1, bodyBot, 8f);
        drawSubPanelHeader(ctx, c, c2x0, dataTop, c2x1, "DATA CONSUMED", null);

        float dInnerTop = dataTop + 36f;
        float dInnerH   = Math.max(100f, bodyBot - dInnerTop - 8f);
        float dBarX0 = c2x0 + 14f, dBarX1 = c2x1 - 14f, dBarW = dBarX1 - dBarX0;

        // Data Today row
        float row1Y = dInnerTop + dInnerH * 0.22f;
        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(15.5f);
        p.setColor(0xFF9EB0C8);
        c.drawText(s.dataIsWifi ? "WI-FI TODAY" : "MOBILE TODAY", dBarX0, row1Y, p);

        p.setTextAlign(Paint.Align.RIGHT);
        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(20f);
        p.setColor(CyberStyle.TEXT);
        c.drawText(SignalDiagnosticsManager.formatBytesShort(s.todayBytes), dBarX1, row1Y, p);
        p.setTextAlign(Paint.Align.LEFT);

        float todayFrac = s.todayBytes > 0
                ? Math.max(0.08f, Math.min(1f, (float) (s.todayBytes / DAILY_BAR_SCALE_BYTES)))
                : 0f;
        drawRecessedBar(c, dBarX0, row1Y + 9f, dBarW, roomy ? 16f : 13f, todayFrac, CyberStyle.CYAN, false);

        // Monthly Limit row (only apply Mobile Plan cap to Mobile data, never mislabel Wi-Fi against Mobile cap)
        float row2Y = dInnerTop + dInnerH * 0.65f;
        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(14.5f);
        p.setColor(0xFF9EB0C8);
        boolean applyPlanCap = !s.dataIsWifi && s.planGb > 0;
        String monLbl = s.dataIsWifi
                ? "WI-FI THIS MONTH"
                : (s.planGb > 0 ? ("MOBILE PLAN // " + s.planGb + " GB") : "MOBILE THIS MONTH");
        c.drawText(monLbl, dBarX0, row2Y, p);

        String monVal = SignalDiagnosticsManager.formatBytesShort(s.monthBytes)
                + (applyPlanCap ? (" / " + s.planGb + " GB") : "");
        p.setTextAlign(Paint.Align.RIGHT);
        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(18f);
        p.setColor(CyberStyle.TEXT);
        c.drawText(monVal, dBarX1, row2Y + 21f, p);
        p.setTextAlign(Paint.Align.LEFT);

        float monthFrac = (s.monthBytes > 0 && applyPlanCap)
                ? Math.max(0.06f, Math.min(1f, (float) (s.monthBytes / (s.planGb * 1024.0 * 1024.0 * 1024.0))))
                : (s.monthBytes > 0 ? Math.min(1f, (float) (s.monthBytes / (100.0 * 1024.0 * 1024.0 * 1024.0))) : 0f);
        drawRecessedBar(c, dBarX0, row2Y + 29f, dBarW, roomy ? 16f : 13f, monthFrac, CyberStyle.RED, true);

        // =====================================================================
        // COLUMN 3: UPLINK FREQUENCY // LIVE WAVEFORM + DIAGNOSE > BUTTON
        // =====================================================================
        drawMk2SubPanel(c, c3x0, bodyTop, c3x1, bodyBot, 8f);
        drawSubPanelHeader(ctx, c, c3x0, bodyTop, c3x1, "UPLINK FREQUENCY // LIVE WAVEFORM", "HISTORY");

        float btnH  = roomy ? 52f : 44f;
        float btnY1 = bodyBot - 10f;
        float btnY0 = btnY1 - btnH;
        float btnX1 = c3x1 - 12f;
        float btnX0 = btnX1 - 166f;

        float gx0 = c3x0 + 14f;
        float gy0 = bodyTop + 44f;
        float gx1 = c3x1 - 14f;
        float gy1 = btnY0 - 28f;
        drawWaveformOscilloscope(ctx, c, gx0, gy0, gx1, gy1, s.historyKbps, s.online);

        // Decorative telemetry trace bottom-left inside waveform card
        drawWaveformDecoLeft(c, c3x0 + 16f, btnY0 + 8f, btnX0 - c3x0 - 28f, btnH - 12f);

        // Dual-glow Cyan + Crimson DIAGNOSE > button
        drawDiagnoseButtonMk2(ctx, c, btnX0, btnY0, btnX1, btnY1, s.diagnosing);

        // =====================================================================
        // FOOTER STRIP
        // =====================================================================
        p.setTypeface(CyberStyle.fontMono(ctx));
        p.setTextSize(12.5f);
        p.setLetterSpacing(0.03f);
        p.setColor(0xFF6E8899);
        String footLeft = (s.isWifi ? "WI-FI" : "CELLULAR") + " // " + s.netSub;
        c.drawText(clip(footLeft, p, W * 0.52f), 34f, footY, p);

        float rightEnd = W - 54f;
        CyberStyle.drawHazardStripes(c, rightEnd - 54f, footY - 9f, rightEnd, footY - 1.5f,
                CyberStyle.quietStripeColor(), 5.5f);
        p.setTextAlign(Paint.Align.LEFT);

        return bmp;
    }

    // =========================================================================
    // 4x1 COMPACT STRIP — MK.II ARMORED SINGLE-ROW TELEMETRY
    // =========================================================================
    static Bitmap renderStrip(Context ctx, SignalDiagnosticsManager.Snapshot s, int W, int H) {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        CyberStyle.drawHudPanelMk2(c, W, H, 5f, 16f);

        String city = CyberStyle.city(ctx);
        int statusCol = s.online ? CyberStyle.CYAN : CyberStyle.RED;
        drawMk2Header(ctx, c, W, 38f, 48f, "SIGNAL // " + city,
                s.online ? "STABLE" : "OFFLINE", statusCol);

        float cy = 48f + (H - 54f) * 0.54f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint div = new Paint();
        div.setColor(0x443A5778);

        // Col 1: 5G / WI-FI Hero
        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(s.netHero.length() > 2 ? 40f : 54f);
        drawGlowText(c, s.netHero, 28f, cy + 16f, p, s.online ? CyberStyle.CYAN : CyberStyle.MUTED, 6f);

        c.drawRect(168f, 58f, 170f, H - 18f, div);

        // Col 2: dBm
        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(32f);
        p.setColor(CyberStyle.CYAN);
        c.drawText(s.dbm < 0 ? (s.dbm + "") : "--", 186f, cy + 4f, p);
        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(16f);
        p.setColor(0xFF9EB0C8);
        c.drawText("dBm " + s.dbmKind, 186f, cy + 28f, p);

        c.drawRect(318f, 58f, 320f, H - 18f, div);

        // Col 3: DOWN / UP live traffic
        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(15.5f);
        p.setColor(CyberStyle.CYAN);
        c.drawText("↓ DOWN", 336f, cy - 16f, p);
        p.setColor(CyberStyle.RED);
        c.drawText("↑ UP", 472f, cy - 16f, p);

        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(28f);
        p.setColor(CyberStyle.CYAN);
        c.drawText(SignalDiagnosticsManager.formatRateValue(s.downKbps), 336f, cy + 12f, p);
        p.setColor(CyberStyle.RED);
        c.drawText(SignalDiagnosticsManager.formatRateValue(s.upKbps), 472f, cy + 12f, p);

        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(14.5f);
        p.setColor(0xFF9EB0C8);
        c.drawText(SignalDiagnosticsManager.formatRateUnit(s.downKbps), 336f, cy + 32f, p);
        c.drawText(SignalDiagnosticsManager.formatRateUnit(s.upKbps), 472f, cy + 32f, p);

        c.drawRect(598f, 58f, 600f, H - 18f, div);

        // Col 4: PING
        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(15.5f);
        p.setColor(0xFF9EB0C8);
        c.drawText("PING", 616f, cy - 16f, p);
        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(30f);
        p.setColor(s.pingOk ? COL_STABLE : CyberStyle.TEXT);
        c.drawText(s.pingMs > 0 ? (s.pingMs + "ms") : "--", 616f, cy + 14f, p);
        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(14.5f);
        p.setColor(0xFF9EB0C8);
        c.drawText("8.8.8.8", 616f, cy + 32f, p);

        c.drawRect(744f, 58f, 746f, H - 18f, div);

        // Col 5: DATA TODAY
        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(15.5f);
        p.setColor(0xFF9EB0C8);
        c.drawText("DATA TODAY", 762f, cy - 16f, p);
        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(28f);
        p.setColor(CyberStyle.TEXT);
        c.drawText(SignalDiagnosticsManager.formatBytesShort(s.todayBytes), 762f, cy + 12f, p);
        float todayFrac = s.todayBytes > 0 ? Math.min(1f, (float) (s.todayBytes / DAILY_BAR_SCALE_BYTES)) : 0f;
        drawRecessedBar(c, 762f, cy + 20f, W - 792f, 11f, todayFrac, CyberStyle.CYAN, false);

        return bmp;
    }

    // =========================================================================
    // 2x2 SQUARE TILE — MK.II ARMORED COMPACT DIAGNOSTICS
    // =========================================================================
    static Bitmap renderTile(Context ctx, SignalDiagnosticsManager.Snapshot s, int W, int H) {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        CyberStyle.drawHudPanelMk2(c, W, H, 5.5f, 20f);

        String city = CyberStyle.city(ctx);
        int statusCol = s.online ? CyberStyle.CYAN : CyberStyle.RED;
        drawMk2Header(ctx, c, W, 46f, 58f, "SIGNAL // " + city,
                s.online ? "STABLE" : "OFF", statusCol);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint div = new Paint();
        div.setColor(0x443A5778);

        // Hero Row: Big Glowing Cyan 5G / WI-FI + Bars & dBm
        float heroSz = s.netHero.length() > 2 ? 62f : 92f;
        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(heroSz);
        drawGlowText(c, s.netHero, 30f, 160f, p, s.online ? CyberStyle.CYAN : CyberStyle.MUTED, 8f);

        drawMk2SignalBars(c, W - 146f, 84f, 114f, 40f, s.bars, s.online);
        p.setTextAlign(Paint.Align.RIGHT);
        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(28f);
        p.setColor(CyberStyle.CYAN);
        c.drawText(s.dbm < 0 ? (s.dbm + " dBm") : "-- dBm", W - 30f, 160f, p);
        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(16f);
        p.setColor(0xFF9EB0C8);
        c.drawText(s.dbmKind + " // " + s.netSub, W - 30f, 184f, p);
        p.setTextAlign(Paint.Align.LEFT);

        float midY = H * 0.43f;
        c.drawRect(30f, midY, W - 30f, midY + 1.5f, div);

        // Middle Row: PING (left) + LIVE TRAFFIC DOWN/UP (right)
        float r2Y = midY + 32f;
        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(17f);
        p.setColor(0xFF9EB0C8);
        c.drawText("PING // 8.8.8.8", 30f, r2Y, p);
        p.setTextAlign(Paint.Align.RIGHT);
        c.drawText("LIVE TRAFFIC", W - 30f, r2Y, p);
        p.setTextAlign(Paint.Align.LEFT);

        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(34f);
        drawGlowText(c, s.pingMs > 0 ? (s.pingMs + " ms") : "-- ms", 30f, r2Y + 40f, p,
                s.pingOk ? COL_STABLE : CyberStyle.TEXT, 5f);

        p.setTextAlign(Paint.Align.RIGHT);
        p.setTextSize(26f);
        p.setColor(CyberStyle.CYAN);
        String[] pair = SignalDiagnosticsManager.formatTileRatePair(s.downKbps, s.upKbps);
        c.drawText(pair[0], W - 30f, r2Y + 34f, p);
        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(15.5f);
        p.setColor(0xFF9EB0C8);
        c.drawText(pair[1], W - 30f, r2Y + 56f, p);
        p.setTextAlign(Paint.Align.LEFT);

        // Data Today Bar
        float barLabelY = H - 102f;
        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(18f);
        p.setColor(0xFF9EB0C8);
        c.drawText("DATA TODAY", 30f, barLabelY, p);

        p.setTextAlign(Paint.Align.RIGHT);
        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(23f);
        p.setColor(CyberStyle.TEXT);
        c.drawText(SignalDiagnosticsManager.formatBytesShort(s.todayBytes), W - 30f, barLabelY, p);
        p.setTextAlign(Paint.Align.LEFT);

        float todayFrac = s.todayBytes > 0 ? Math.min(1f, (float) (s.todayBytes / DAILY_BAR_SCALE_BYTES)) : 0f;
        drawRecessedBar(c, 30f, barLabelY + 12f, W - 60f, 16f, todayFrac, CyberStyle.CYAN, false);

        // Footer
        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(16f);
        p.setColor(0xFF7D90A8);
        c.drawText(city + " // LIVE", 30f, H - 24f, p);
        p.setTextAlign(Paint.Align.RIGHT);
        p.setColor(CyberStyle.CYAN);
        c.drawText("TAP // DIAGNOSE", W - 30f, H - 24f, p);
        p.setTextAlign(Paint.Align.LEFT);

        return bmp;
    }

    // =========================================================================
    // MK.II DRAWING HELPERS (PICTURE 05 FIDELITY)
    // =========================================================================
    private static void drawMk2Header(Context ctx, Canvas c, int w, float baselineY, float dividerY,
                                      String title, String statusText, int statusCol) {
        Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG);
        hp.setLetterSpacing(0.06f);

        float rightCursor = w - 34f;
        float midY = baselineY - 8f;

        if (statusText != null && !statusText.isEmpty()) {
            hp.setTextAlign(Paint.Align.RIGHT);
            hp.setTypeface(CyberStyle.fontMono(ctx));
            hp.setTextSize(w < 600 ? 15.5f : 18f);
            hp.setColor(statusCol);
            c.drawText(statusText, rightCursor, baselineY, hp);
            rightCursor -= hp.measureText(statusText) + 12f;
        }

        CyberStyle.drawGlowDot(c, rightCursor - 4.8f, midY, 4.8f, statusCol, 10f);
        rightCursor -= 22f;

        float stripeW = w >= 720 ? 84f : 56f;
        if (rightCursor - stripeW > w * 0.42f) {
            CyberStyle.drawHazardStripes(c, rightCursor - stripeW, midY - 5f, rightCursor, midY + 5f,
                    CyberStyle.quietStripeColor(), 7.5f);
            rightCursor -= (stripeW + 16f);
        }

        // Restore Rajdhani Bold for unified glowing Cyan MK.II title
        hp.setTypeface(CyberStyle.fontBold(ctx));
        hp.setTextAlign(Paint.Align.LEFT);
        hp.setTextSize(w < 600 ? 22f : 25.5f);
        String out = clip(title, hp, Math.max(100f, rightCursor - 34f));
        CyberStyle.drawNeonText(c, out, 34f, baselineY, hp,
                CyberStyle.CYAN, CyberStyle.CYAN, 11f, 5f, 130, 165);

        Paint div = new Paint();
        div.setColor(0x5550949D);
        c.drawRect(32f, dividerY, w - 32f, dividerY + 1.6f, div);
    }

    private static void drawMk2SubPanel(Canvas c, float x0, float y0, float x1, float y1, float ch) {
        Path p = CyberStyle.chamferPathAsym(x0, y0, x1, y1, 0f, ch);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setShader(new LinearGradient(x0, y0, x0, y1, 0xD80A1424, 0xE2050A14, Shader.TileMode.CLAMP));
        c.drawPath(p, bg);

        Paint st = new Paint(Paint.ANTI_ALIAS_FLAG);
        st.setStyle(Paint.Style.STROKE);
        st.setStrokeWidth(1.5f);
        st.setColor(0x8838587A);
        c.drawPath(p, st);

        // Crisp cyan accent ticks on top-left and bottom-right corner
        Paint accent = new Paint(Paint.ANTI_ALIAS_FLAG);
        accent.setColor(CyberStyle.CYAN);
        c.drawRect(x0, y0, x0 + 18f, y0 + 2.5f, accent);
        c.drawRect(x0, y0, x0 + 2.5f, y0 + 14f, accent);
        c.drawRect(x1 - 14f, y0, x1, y0 + 2.5f, accent);
    }

    private static void drawSubPanelHeader(Context ctx, Canvas c, float x0, float y0, float x1,
                                           String leftTitle, String rightTag) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(CyberStyle.fontSemiBold(ctx));
        p.setTextSize(17.5f);
        p.setLetterSpacing(0.07f);
        CyberStyle.drawNeonText(c, leftTitle, x0 + 14f, y0 + 24f, p,
                CyberStyle.CYAN, CyberStyle.CYAN, 8f, 3.5f, 110, 140);

        if (rightTag != null) {
            p.setTextAlign(Paint.Align.RIGHT);
            p.setTypeface(CyberStyle.fontMedium(ctx));
            p.setTextSize(15f);
            p.setColor(0xFF8EA4BE);
            c.drawText(rightTag, x1 - 14f, y0 + 24f, p);
            p.setTextAlign(Paint.Align.LEFT);
        }

        Paint div = new Paint();
        div.setColor(0x55365578);
        c.drawRect(x0 + 10f, y0 + 33f, x1 - 10f, y0 + 34.5f, div);
    }

    private static void drawMk2SignalBars(Canvas c, float x0, float y0, float w, float h, int bars, boolean online) {
        // Map Android 0..4 bars cleanly onto 5 tactical ascending bars matching Picture 05
        int lit = !online ? 0 : (bars <= 0 ? 1 : Math.min(5, bars + 1));
        int count = 5;
        float gap = 5f;
        float bw = (w - gap * (count - 1)) / count;
        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setColor(0x775EF6FF);
        glow.setMaskFilter(new BlurMaskFilter(6f, BlurMaskFilter.Blur.NORMAL));
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int i = 0; i < count; i++) {
            float bh = h * (0.28f + i * 0.18f);
            float bx = x0 + i * (bw + gap);
            float by = y0 + h - bh;
            if (i < lit) {
                c.drawRoundRect(bx, by, bx + bw, y0 + h, 2.5f, 2.5f, glow);
                fill.setColor(CyberStyle.CYAN);
            } else {
                fill.setColor(0x55243A56);
            }
            c.drawRoundRect(bx, by, bx + bw, y0 + h, 2.5f, 2.5f, fill);
        }
    }

    private static void drawPingReticleMk2(Canvas c, float cx, float cy, float r, int col) {
        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setStyle(Paint.Style.STROKE);
        glow.setStrokeWidth(4.5f);
        glow.setColor((col & 0x00FFFFFF) | 0x66000000);
        glow.setMaskFilter(new BlurMaskFilter(5f, BlurMaskFilter.Blur.NORMAL));
        c.drawCircle(cx, cy, r, glow);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.4f);
        p.setColor(col);
        c.drawCircle(cx, cy, r, p);
        c.drawCircle(cx, cy, r * 0.45f, p);
        c.drawLine(cx - r - 4f, cy, cx + r + 4f, cy, p);
        c.drawLine(cx, cy - r - 4f, cx, cy + r + 4f, p);
    }

    private static void drawTrafficStatMk2(Context ctx, Canvas c, float x, float midY,
                                           String label, float kbps, boolean isDown, boolean roomy) {
        int col = isDown ? CyberStyle.CYAN : CyberStyle.RED;
        Paint ap = new Paint(Paint.ANTI_ALIAS_FLAG);
        ap.setStyle(Paint.Style.STROKE);
        ap.setStrokeWidth(2.4f);
        ap.setStrokeCap(Paint.Cap.ROUND);
        ap.setStrokeJoin(Paint.Join.ROUND);
        ap.setColor(col);
        float ax = x + 6f, ay = midY - 26f;
        c.drawLine(ax, ay - 6f, ax, ay + 6f, ap);
        if (isDown) {
            c.drawLine(ax - 4.5f, ay + 1.5f, ax, ay + 6f, ap);
            c.drawLine(ax + 4.5f, ay + 1.5f, ax, ay + 6f, ap);
        } else {
            c.drawLine(ax - 4.5f, ay - 1.5f, ax, ay - 6f, ap);
            c.drawLine(ax + 4.5f, ay - 1.5f, ax, ay - 6f, ap);
        }

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(16.5f);
        p.setLetterSpacing(0.05f);
        p.setColor(0xFF9EB0C8);
        c.drawText(label, x + 18f, midY - 20f, p);

        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(roomy ? 40f : 34f);
        drawGlowText(c, SignalDiagnosticsManager.formatRateValue(kbps), x, midY + (roomy ? 20f : 16f), p, col, 6f);

        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(16.5f);
        p.setColor(isDown ? 0xCC5EF6FF : 0xCCEC6458);
        c.drawText(SignalDiagnosticsManager.formatRateUnit(kbps), x, midY + (roomy ? 42f : 37f), p);
    }

    private static void drawRecessedBar(Canvas c, float x0, float y0, float w, float h,
                                        float frac, int accentCol, boolean striped) {
        RectF tray = new RectF(x0, y0, x0 + w, y0 + h);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(0xDD060C17);
        c.drawRoundRect(tray, 2.5f, 2.5f, bg);
        bg.setStyle(Paint.Style.STROKE);
        bg.setStrokeWidth(1.3f);
        bg.setColor(0x773C5D82);
        c.drawRoundRect(tray, 2.5f, 2.5f, bg);

        float clamped = Math.max(0f, Math.min(1f, frac));
        if (clamped <= 0.005f) return;

        float pad = 2.5f;
        float fw = Math.max(6f, (w - pad * 2f) * clamped);
        RectF fillRect = new RectF(x0 + pad, y0 + pad, x0 + pad + fw, y0 + h - pad);

        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setColor((accentCol & 0x00FFFFFF) | 0x66000000);
        glow.setMaskFilter(new BlurMaskFilter(6f, BlurMaskFilter.Blur.NORMAL));
        c.drawRoundRect(fillRect, 2f, 2f, glow);

        if (striped) {
            CyberStyle.drawHazardStripes(c, fillRect.left, fillRect.top, fillRect.right, fillRect.bottom, accentCol, 5.5f);
        } else {
            Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);
            fp.setColor(accentCol);
            c.drawRoundRect(fillRect, 2f, 2f, fp);
        }
    }

    /** Oscilloscope grid + smooth glowing cyan Bezier waveform curve + live endpoint dot (Picture 05). */
    private static void drawWaveformOscilloscope(Context ctx, Canvas c,
                                                 float gx0, float gy0, float gx1, float gy1,
                                                 float[] hist, boolean online) {
        float gw = gx1 - gx0, gh = gy1 - gy0;

        // Tactical oscilloscope grid (vertical + horizontal hairlines)
        Paint grid = new Paint();
        grid.setColor(0x285EF6FF);
        grid.setStrokeWidth(1f);
        for (int i = 0; i <= 4; i++) {
            float gy = gy0 + gh * (i / 4f);
            c.drawLine(gx0, gy, gx1, gy, grid);
        }
        for (int i = 0; i <= 6; i++) {
            float gx = gx0 + gw * (i / 6f);
            c.drawLine(gx, gy0, gx, gy1, grid);
        }

        // Dashed horizontal center reference line
        Paint dash = new Paint(Paint.ANTI_ALIAS_FLAG);
        dash.setStyle(Paint.Style.STROKE);
        dash.setStrokeWidth(1.4f);
        dash.setColor(0x555E80A4);
        dash.setPathEffect(new DashPathEffect(new float[]{6f, 5f}, 0f));
        float midY = gy0 + gh * 0.50f;
        c.drawLine(gx0, midY, gx1, midY, dash);

        // Compute normalized points from live history (honest peak scale >= 8 KB/s)
        float maxVal = 8f;
        if (hist != null) {
            for (float v : hist) if (v > maxVal) maxVal = v;
        }

        if (hist != null && hist.length >= 2) {
            int n = hist.length;
            float[] px = new float[n];
            float[] py = new float[n];
            float peakY = gy1;
            int peakIdx = -1;
            for (int i = 0; i < n; i++) {
                px[i] = gx0 + (gw * i / (n - 1f));
                float norm = Math.max(0.05f, Math.min(0.94f, hist[i] / maxVal));
                py[i] = gy1 - gh * norm;
                if (hist[i] > 0.2f && py[i] < peakY) {
                    peakY = py[i];
                    peakIdx = i;
                }
            }

            // Smooth Catmull-Rom / cubic Bezier spline through telemetry points
            Path line = new Path();
            Path area = new Path();
            line.moveTo(px[0], py[0]);
            area.moveTo(px[0], gy1);
            area.lineTo(px[0], py[0]);
            for (int i = 0; i < n - 1; i++) {
                float mx = (px[i] + px[i + 1]) * 0.5f;
                line.cubicTo(mx, py[i], mx, py[i + 1], px[i + 1], py[i + 1]);
                area.cubicTo(mx, py[i], mx, py[i + 1], px[i + 1], py[i + 1]);
            }
            area.lineTo(px[n - 1], gy1);
            area.close();

            int col = online ? CyberStyle.CYAN : CyberStyle.OFF_UI;
            Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
            fill.setShader(new LinearGradient(0, gy0, 0, gy1,
                    (col & 0x00FFFFFF) | 0x48000000, (col & 0x00FFFFFF) | 0x05000000, Shader.TileMode.CLAMP));
            c.drawPath(area, fill);

            CyberStyle.drawGlowPath(c, line, col, 3.0f, 8f, 185);

            // Crisp peak marker cap (like Picture 05)
            if (peakIdx >= 0 && peakY < gy1 - 24f) {
                Paint cap = new Paint(Paint.ANTI_ALIAS_FLAG);
                cap.setColor(0xDD5EF6FF);
                c.drawRect(px[peakIdx] - 8f, peakY - 7f, px[peakIdx] + 8f, peakY - 5f, cap);
            }

            // Glowing live NOW endpoint dot
            CyberStyle.drawGlowDot(c, px[n - 1], py[n - 1], 5.5f, col, 13f);
        }

        // X-axis labels underneath oscilloscope
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(15f);
        p.setColor(0xFF8FA5BE);
        float lblY = gy1 + 20f;
        c.drawText("-60s", gx0, lblY, p);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText("-30s", (gx0 + gx1) * 0.5f, lblY, p);
        p.setTextAlign(Paint.Align.RIGHT);
        p.setColor(CyberStyle.CYAN);
        c.drawText("NOW", gx1, lblY, p);
        p.setTextAlign(Paint.Align.LEFT);
    }

    /** Dual-glow Cyan + Crimson DIAGNOSE > MK.II button (Picture 05). */
    private static void drawDiagnoseButtonMk2(Context ctx, Canvas c,
                                              float x0, float y0, float x1, float y1, boolean diagnosing) {
        float ch = 10f;
        Path btn = CyberStyle.chamferPath(x0, y0, x1, y1, ch);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setShader(new LinearGradient(x0, y0, x0, y1,
                diagnosing ? 0xEE18334A : 0xEE0D2234,
                diagnosing ? 0xEE0A1826 : 0xEE06101B,
                Shader.TileMode.CLAMP));
        c.drawPath(btn, bg);

        // Left half glowing Cyan frame, right half glowing Neon Crimson accent (matching Picture 05!)
        CyberStyle.drawGlowPath(c, btn, CyberStyle.CYAN, 2.2f, 5f, 145);

        float bl = 26f;
        Path br = new Path();
        br.moveTo(x1 - ch - bl, y1);
        br.lineTo(x1 - ch, y1);
        br.lineTo(x1, y1 - ch);
        br.lineTo(x1, y0 + ch);
        br.lineTo(x1 - ch, y0);
        br.lineTo(x1 - ch - bl * 0.6f, y0);
        CyberStyle.drawGlowPath(c, br, CyberStyle.RED, 2.6f, 6f, 165);

        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTypeface(CyberStyle.fontBold(ctx));
        tp.setTextSize(21f);
        tp.setLetterSpacing(0.06f);
        CyberStyle.drawNeonText(c, diagnosing ? "PROBING..." : "DIAGNOSE >",
                (x0 + x1) * 0.5f, (y0 + y1) * 0.5f + 7.5f, tp,
                CyberStyle.TEXT, CyberStyle.CYAN, 9f, 4f, 115, 145);
    }

    private static void drawWaveformDecoLeft(Canvas c, float x0, float y0, float w, float h) {
        if (w < 40f) return;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0x664B6B8E);
        c.drawRect(x0, y0 + 6f, x0 + 34f, y0 + 12f, p);
        p.setColor(0xAA5EF6FF);
        c.drawRect(x0 + 40f, y0 + 6f, x0 + 50f, y0 + 12f, p);
        p.setColor(0x554B6B8E);
        for (int i = 0; i < 6; i++) {
            c.drawRect(x0 + 58f + i * 6f, y0 + 5f, x0 + 61f + i * 6f, y0 + 13f, p);
        }
        c.drawRect(x0, y0 + 22f, x0 + Math.min(w - 14f, 88f), y0 + 25f, p);
        p.setColor(0x885EF6FF);
        c.drawRect(x0, y0 + 30f, x0 + Math.min(w - 28f, 54f), y0 + 32f, p);
    }

    private static void drawCornerAccent(Canvas c, float x, float y, float len, boolean right, boolean bottom) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.5f);
        p.setColor(0x664E6E92);
        float dx = right ? -len : len;
        float dy = bottom ? -len : len;
        c.drawLine(x, y, x + dx, y, p);
        c.drawLine(x, y, x, y + dy, p);
    }

    private static void drawMicroCircuit(Canvas c, float x0, float y0, float w, float h) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0x444B6B8E);
        c.drawRect(x0, y0, x0 + w, y0 + 1.5f, p);
        c.drawRect(x0 + 10f, y0 + 7f, x0 + w, y0 + 8.5f, p);
        c.drawRect(x0 + 22f, y0 + 14f, x0 + w, y0 + 15.5f, p);
    }

    private static void drawMicroTelemetryBars(Canvas c, float x0, float y0, float w, float h) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0x554D6E92);
        c.drawRect(x0, y0, x0 + 16f, y0 + 3f, p);
        c.drawRect(x0 + 20f, y0, x0 + 34f, y0 + 3f, p);
        c.drawRect(x0 + 38f, y0, x0 + w, y0 + 3f, p);
        p.setColor(0x885EF6FF);
        c.drawRect(x0 + 14f, y0 + 6f, x0 + 32f, y0 + 9f, p);
        p.setColor(0x554D6E92);
        c.drawRect(x0 + 36f, y0 + 6f, x0 + w, y0 + 9f, p);
    }

    private static void drawGlowText(Canvas c, String text, float x, float y, Paint p, int col, float blur) {
        CyberStyle.drawNeonText(c, text, x, y, p, col, col, Math.max(10f, blur * 2.1f), Math.max(4.5f, blur * 0.85f), 130, 165);
    }

    private static String clip(String value, Paint p, float maxWidth) {
        String s = value == null ? "" : value;
        if (p.measureText(s) <= maxWidth) return s;
        while (s.length() > 1 && p.measureText(s + "…") > maxWidth) {
            s = s.substring(0, s.length() - 1);
        }
        return s + "…";
    }
}
