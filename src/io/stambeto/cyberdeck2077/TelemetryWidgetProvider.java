package io.stambeto.cyberdeck2077;

import android.app.ActivityManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.widget.RemoteViews;
import java.util.Locale;

/**
 * VITALS // <DEVICE> — MK.II Armored Suite (Picture 08 Right):
 * Live hardware telemetry with glowing Power Core voltage/charge multi-ring,
 * recessed RAM & Storage dark-glass cards, and glowing LED Cell Temp bar.
 */
public class TelemetryWidgetProvider extends AppWidgetProvider {

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        updateAll(ctx, mgr, ids);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager mgr,
                                          int appWidgetId, Bundle newOptions) {
        super.onAppWidgetOptionsChanged(ctx, mgr, appWidgetId, newOptions);
        updateAll(ctx, mgr, new int[]{appWidgetId});
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, TelemetryWidgetProvider.class));
        if (ids != null && ids.length > 0) updateAll(ctx, mgr, ids);
    }

    static void updateAll(Context ctx, AppWidgetManager mgr, int[] ids) {
        if (ids == null || ids.length == 0) return;
        Intent refresh = new Intent(ctx, TelemetryWidgetProvider.class);
        refresh.setAction("io.stambeto.cyberdeck2077.REFRESH_ALL");
        PendingIntent pi = PendingIntent.getBroadcast(ctx, 102, refresh,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        for (int id : ids) {
            float[] dp = CyberStyle.resolveWidgetDp(ctx, mgr.getAppWidgetOptions(id), 170f, 170f);
            int W = 500;
            int H = Math.max(440, Math.min(620, Math.round(W * (dp[1] / Math.max(80f, dp[0])))));
            Bitmap bmp = render(ctx, W, H);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_telemetry);
            rv.setImageViewBitmap(R.id.img_telemetry, bmp);
            rv.setOnClickPendingIntent(R.id.root_telemetry, pi);
            mgr.updateAppWidget(id, rv);
        }
    }

    static Bitmap render(Context ctx) {
        return render(ctx, 500, 500);
    }

    static Bitmap render(Context ctx, int W, int H) {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        // 1. MK.II Armored Obsidian Chassis
        CyberStyle.drawHudPanelMk2(c, W, H, 5.5f, 20f);

        // Battery telemetry
        Intent b = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int level = 0, scale = 100, temp10 = 0, voltMv = 0, status = 0;
        if (b != null) {
            level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, 0);
            scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            temp10 = b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
            voltMv = b.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
            status = b.getIntExtra(BatteryManager.EXTRA_STATUS, 0);
        }
        float battPct = Math.max(0f, Math.min(1f, level / (float) Math.max(1, scale)));
        int battInt = Math.round(battPct * 100f);
        boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING
                || status == BatteryManager.BATTERY_STATUS_FULL;
        boolean lowBatt = battInt <= 20;
        boolean hot = temp10 >= 420;
        int battColor = lowBatt ? CyberStyle.RED : CyberStyle.CYAN;

        // RAM telemetry
        ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        float ramFrac = 0.5f;
        double ramUsedGb = 0, ramTotGb = 0;
        if (am != null) {
            am.getMemoryInfo(mi);
            ramTotGb = mi.totalMem / (1024.0 * 1024.0 * 1024.0);
            ramUsedGb = (mi.totalMem - mi.availMem) / (1024.0 * 1024.0 * 1024.0);
            ramFrac = (float) Math.max(0, Math.min(1, ramUsedGb / Math.max(0.1, ramTotGb)));
        }

        // Storage telemetry
        StatFs sf = new StatFs(Environment.getDataDirectory().getPath());
        long totBytes = sf.getTotalBytes();
        long availBytes = sf.getAvailableBytes();
        double stTotGb = totBytes / (1024.0 * 1024.0 * 1024.0);
        double stUsedGb = (totBytes - availBytes) / (1024.0 * 1024.0 * 1024.0);
        float stFrac = (float) Math.max(0, Math.min(1, stUsedGb / Math.max(0.1, stTotGb)));

        // 2. MK.II Header: VITALS // <DEVICE> + [BIOMETRICS // SYSTEM_CORE] + hazard + STATUS
        String statusTxt = hot ? "TEMP: HIGH" : (lowBatt ? "PWR: LOW" : (charging ? "CHG: LIVE" : "STATUS: OK"));
        int statusCol = (hot || lowBatt) ? CyberStyle.RED : CyberStyle.CYAN;
        drawMk2DuoHeader(ctx, c, W,
                "VITALS // " + CyberStyle.deviceCode(),
                "[BIOMETRICS // SYSTEM_CORE]",
                statusTxt, statusCol);

        float hdrDiv = 86f;
        float footY = H - 20f;
        float footTop = H - 38f;
        float bodyH = footTop - hdrDiv;

        // Pixel-aligned vertical bands matching WeatherWidgetProvider across H (440..620)
        float stripH = 44f;
        float stripY1 = footTop - 8f;
        float stripY0 = stripY1 - stripH;

        float cardH = Math.max(90f, Math.min(114f, bodyH * 0.275f));
        float cardY1 = stripY0 - 12f;
        float cardY0 = cardY1 - cardH;

        float heroTop = hdrDiv + 6f;
        float heroBot = cardY0 - 10f;
        float heroH = Math.max(132f, heroBot - heroTop);
        float heroCy = (heroTop + heroBot) * 0.5f;

        // =====================================================================
        // 3. HERO ROW: GIANT BATTERY % (LEFT) + GLOWING POWER CORE RING (RIGHT)
        // =====================================================================
        float ringR = Math.max(46f, Math.min(58f, heroH * 0.34f));
        float ringCx = W - 114f;
        float ringCy = heroCy - 2f;
        drawPowerCoreRingMk2(ctx, c, ringCx, ringCy, ringR, battPct, battColor, charging, voltMv / 1000f);

        String pctStr = battInt + "%";
        Paint big = new Paint(Paint.ANTI_ALIAS_FLAG);
        big.setTypeface(CyberStyle.fontBold(ctx));
        float bigSz = Math.min(116f, heroH * 0.70f);
        big.setTextSize(bigSz);
        big.setLetterSpacing(0.02f);
        float maxPctW = (ringCx - ringR - 26f) - 30f;
        while (big.measureText(pctStr) > maxPctW && bigSz > 64f) {
            bigSz -= 3f;
            big.setTextSize(bigSz);
        }
        float pctY = heroCy + bigSz * 0.14f;
        CyberStyle.drawNeonText(c, pctStr, 30f, pctY, big,
                lowBatt ? 0xFFFF96AB : 0xFFA4F6FF, battColor, 20f, 8f, 135, 170);

        // Power core subtitle directly below battery %
        String pwrSub = charging ? "POWER // CHARGING" : "POWER // CORE";
        Paint subP = new Paint(Paint.ANTI_ALIAS_FLAG);
        subP.setTypeface(CyberStyle.fontSemiBold(ctx));
        subP.setTextSize(20f);
        subP.setLetterSpacing(0.08f);
        float subY = Math.min(heroBot - 6f, pctY + 36f);
        CyberStyle.drawNeonText(c, pwrSub, 32f, subY, subP,
                charging ? CyberStyle.CYAN : CyberStyle.MUTED,
                battColor, 7f, 0f, charging ? 110 : 75, 0);

        // =====================================================================
        // 4. TWO RECESSED DARK-GLASS SUB-CARDS: RAM // & STORAGE //
        // =====================================================================
        float gap = 12f;
        float midX = W * 0.5f;
        int ramPct = Math.round(ramFrac * 100f);
        int stPct = Math.round(stFrac * 100f);

        drawVitalGlassCard(ctx, c, 30f, cardY0, midX - gap * 0.5f, cardY1,
                "RAM //", ramPct + "%",
                String.format(Locale.US, "%.1f / %.0f GB", ramUsedGb, ramTotGb),
                ramFrac, ramFrac >= 0.88f ? CyberStyle.RED : CyberStyle.CYAN);

        drawVitalGlassCard(ctx, c, midX + gap * 0.5f, cardY0, W - 30f, cardY1,
                "STORAGE //", stPct + "%",
                String.format(Locale.US, "%.0f / %.0f GB", stUsedGb, stTotGb),
                stFrac, stFrac >= 0.88f ? CyberStyle.RED : CyberStyle.CYAN);

        // =====================================================================
        // 5. CELL TEMP RECESSED GLASS STRIP WITH GLOWING LED BAR
        // =====================================================================
        CyberStyle.drawGlassCard(c, 30f, stripY0, W - 30f, stripY1, 9f,
                0xCC0D1829, 0xDD070E1A, hot ? 0x88FF2D55 : 0x6600E5FF, 1.5f, false,
                hot ? CyberStyle.RED : CyberStyle.CYAN);

        float stripMidY = (stripY0 + stripY1) * 0.5f;
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(CyberStyle.fontMedium(ctx));
        tp.setTextSize(16.5f);
        tp.setLetterSpacing(0.06f);
        tp.setColor(0xFF8EA4BC);
        String tPrefix = "CELL TEMP // ";
        c.drawText(tPrefix, 44f, stripMidY + 6f, tp);
        float valX = 44f + tp.measureText(tPrefix);

        float tempC = temp10 / 10f;
        Paint tv = new Paint(Paint.ANTI_ALIAS_FLAG);
        tv.setTypeface(CyberStyle.fontBold(ctx));
        tv.setTextSize(18.5f);
        tv.setLetterSpacing(0.04f);
        CyberStyle.drawNeonText(c, String.format(Locale.US, "%.1f°C", tempC),
                valX, stripMidY + 6f, tv,
                hot ? 0xFFFF96AB : CyberStyle.TEXT,
                hot ? CyberStyle.RED : CyberStyle.CYAN, 8f, 3f, 95, 120);

        float tempFrac = Math.max(0.12f, Math.min(1f, (tempC - 18f) / 32f));
        float ledW = 112f;
        float ledX0 = W - 44f - ledW;
        CyberStyle.drawGlowingSegmentedBar(c, ledX0, stripMidY - 8f, ledW, 16f, 10,
                tempFrac, hot ? CyberStyle.RED : CyberStyle.CYAN, 0xFF1A2A40);

        // =====================================================================
        // 6. FOOTER STRIP
        // =====================================================================
        Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);
        fp.setTypeface(CyberStyle.fontMedium(ctx));
        fp.setTextSize(13f);
        fp.setLetterSpacing(0.06f);
        fp.setColor(0xFF7D90A8);
        c.drawText(String.format(Locale.US, "HW DIAGNOSTICS // %.2fV", voltMv / 1000f), 30f, footY, fp);

        float rightEnd = W - 30f;
        float hStripeW = 46f;
        CyberStyle.drawHazardStripes(c, rightEnd - hStripeW, footY - 9.5f, rightEnd, footY - 1f, CyberStyle.RED, 5f);
        fp.setTextAlign(Paint.Align.RIGHT);
        c.drawText("TAP TO RE-SCAN", rightEnd - hStripeW - 8f, footY, fp);

        return bmp;
    }

    private static void drawMk2DuoHeader(Context ctx, Canvas c, int w,
                                         String title, String subTag,
                                         String statusText, int statusCol) {
        float rightEdge = w - 28f;

        // Top-right crimson hazard stripes
        float stripeW = 84f;
        CyberStyle.drawHazardStripes(c, rightEdge - stripeW, 30f, rightEdge, 44f, CyberStyle.RED, 7.5f);

        // Sub-right glowing status dot + status text
        Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
        sp.setTypeface(CyberStyle.fontSemiBold(ctx));
        sp.setTextSize(15.5f);
        sp.setLetterSpacing(0.07f);
        sp.setTextAlign(Paint.Align.RIGHT);
        CyberStyle.drawNeonText(c, statusText, rightEdge, 70f, sp,
                statusCol, statusCol, 8f, 3.5f, 100, 130);
        float stW = sp.measureText(statusText);
        CyberStyle.drawGlowDot(c, rightEdge - stW - 11f, 64.5f, 4.2f, statusCol, 9f);

        // Left glowing title clamped cleanly before hazard stripes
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

    private static void drawPowerCoreRingMk2(Context ctx, Canvas c, float cx, float cy, float r,
                                             float frac, int color, boolean charging, float volts) {
        // MK.II Tactical Multi-Ring circular gauge (targeting brackets, precision ticks, glowing arc, core halo)
        CyberStyle.drawTacticalMultiRing(c, cx, cy, r, frac, color, true);

        // Scale inner lightning bolt & voltage cleanly to inner core disc (rCore = r - 20f)
        float s = Math.max(0.75f, Math.min(1.05f, r / 56f));

        // Glowing angular lightning bolt glyph
        Path bolt = new Path();
        bolt.moveTo(cx + 3f * s, cy - 23f * s);
        bolt.lineTo(cx - 9f * s, cy - 4f * s);
        bolt.lineTo(cx - 1f * s, cy - 4f * s);
        bolt.lineTo(cx - 4f * s, cy + 7f * s);
        bolt.lineTo(cx + 9f * s, cy - 12f * s);
        bolt.lineTo(cx + 1f * s, cy - 12f * s);
        bolt.close();

        Paint boltGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        boltGlow.setColor((color & 0x00FFFFFF) | (charging ? 0xCC000000 : 0x88000000));
        boltGlow.setMaskFilter(new BlurMaskFilter(6f * s, BlurMaskFilter.Blur.NORMAL));
        c.drawPath(bolt, boltGlow);

        Paint boltCore = new Paint(Paint.ANTI_ALIAS_FLAG);
        boltCore.setColor(charging ? 0xFFFFFFFF : color);
        c.drawPath(bolt, boltCore);

        // Glowing voltage readout cleanly under bolt
        Paint vp = new Paint(Paint.ANTI_ALIAS_FLAG);
        vp.setTextAlign(Paint.Align.CENTER);
        vp.setTypeface(CyberStyle.fontBold(ctx));
        float vSz = 19.5f * s;
        vp.setTextSize(vSz);
        String vTxt = String.format(Locale.US, "%.2fV", volts);
        float maxCoreW = Math.max(40f, (r - 22f) * 1.75f);
        while (vp.measureText(vTxt) > maxCoreW && vSz > 13f) {
            vSz -= 1f;
            vp.setTextSize(vSz);
        }
        CyberStyle.drawNeonText(c, vTxt, cx, cy + 23f * s, vp,
                CyberStyle.TEXT, color, 8f, 3.5f, 110, 145);
    }

    private static void drawVitalGlassCard(Context ctx, Canvas c,
                                           float x0, float y0, float x1, float y1,
                                           String label, String pctStr, String value,
                                           float frac, int accentColor) {
        CyberStyle.drawGlassCard(c, x0, y0, x1, y1, 10f,
                0xCC0D1829, 0xDD070E1A,
                (accentColor & 0x00FFFFFF) | 0x66000000, 1.5f, false, accentColor);

        Paint lbl = new Paint(Paint.ANTI_ALIAS_FLAG);
        lbl.setTypeface(CyberStyle.fontMedium(ctx));
        lbl.setTextSize(15.5f);
        lbl.setLetterSpacing(0.07f);
        lbl.setColor(0xFF8EA4BC);
        c.drawText(label, x0 + 16f, y0 + 26f, lbl);

        Paint pct = new Paint(Paint.ANTI_ALIAS_FLAG);
        pct.setTypeface(CyberStyle.fontBold(ctx));
        pct.setTextSize(17.5f);
        pct.setTextAlign(Paint.Align.RIGHT);
        CyberStyle.drawNeonText(c, pctStr, x1 - 14f, y0 + 26f, pct,
                accentColor, accentColor, 7f, 3f, 100, 130);

        Paint val = new Paint(Paint.ANTI_ALIAS_FLAG);
        val.setTypeface(CyberStyle.fontBold(ctx));
        float sz = 26f;
        val.setTextSize(sz);
        float maxW = (x1 - x0) - 30f;
        while (val.measureText(value) > maxW && sz > 17f) {
            sz -= 1f;
            val.setTextSize(sz);
        }
        CyberStyle.drawNeonText(c, value, x0 + 16f, y1 - 28f, val,
                CyberStyle.TEXT, accentColor, 9f, 3.5f, 95, 125);

        // Glowing usage rail along bottom of card
        float gx0 = x0 + 16f, gx1 = x1 - 16f, gy = y1 - 15f;
        Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
        track.setColor(0xFF1A2A40);
        c.drawRoundRect(new RectF(gx0, gy, gx1, gy + 5.5f), 2.8f, 2.8f, track);

        float fillEnd = gx0 + (gx1 - gx0) * Math.max(0.06f, Math.min(1f, frac));
        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setColor((accentColor & 0x00FFFFFF) | 0x88000000);
        glow.setMaskFilter(new BlurMaskFilter(6f, BlurMaskFilter.Blur.NORMAL));
        c.drawRoundRect(new RectF(gx0, gy - 1f, fillEnd, gy + 6.5f), 3f, 3f, glow);

        Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
        bar.setColor(accentColor);
        c.drawRoundRect(new RectF(gx0, gy, fillEnd, gy + 5.5f), 2.8f, 2.8f, bar);
    }
}
