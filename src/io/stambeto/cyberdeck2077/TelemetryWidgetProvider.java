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
        String act = intent == null ? null : intent.getAction();
        if ("io.stambeto.cyberdeck2077.REFRESH_ALL".equals(act)
                || Intent.ACTION_POWER_CONNECTED.equals(act)
                || Intent.ACTION_POWER_DISCONNECTED.equals(act)) {
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, TelemetryWidgetProvider.class));
            if (ids != null && ids.length > 0) updateAll(ctx, mgr, ids);
        }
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

        // 2. Clean Kiroshi Header (clean breathing room past asymmetric 45° chamfer)
        String statusTxt = hot ? "TEMP: HIGH" : (lowBatt ? "PWR: LOW" : (charging ? "CHG: LIVE" : "STATUS: OK"));
        int statusCol = (hot || lowBatt) ? CyberStyle.RED : CyberStyle.GREEN;
        drawMk2DuoHeader(ctx, c, W,
                "VITALS // " + CyberStyle.deviceCode(),
                statusTxt, statusCol);

        float hdrDiv = 78f;
        float footY = H - 28f;
        float footTop = H - 46f;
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

        drawVitalGlassCard(ctx, c, 32f, cardY0, midX - gap * 0.5f, cardY1,
                "RAM", ramPct + "%",
                String.format(Locale.US, "%.1f / %.0f GB", ramUsedGb, ramTotGb),
                ramFrac, ramFrac >= 0.88f ? CyberStyle.RED : CyberStyle.TEAL_FRAME, ramFrac >= 0.88f);

        drawVitalGlassCard(ctx, c, midX + gap * 0.5f, cardY0, W - 32f, cardY1,
                "STORAGE", stPct + "%",
                String.format(Locale.US, "%.0f / %.0f GB", stUsedGb, stTotGb),
                stFrac, stFrac >= 0.88f ? CyberStyle.RED : CyberStyle.TEAL_FRAME, stFrac >= 0.88f);

        // =====================================================================
        // 5. CELL TEMP RECESSED GLASS STRIP (CALM SECONDARY TEAL)
        // =====================================================================
        CyberStyle.drawGlassCard(c, 32f, stripY0, W - 32f, stripY1, 9f,
                0xCC0A111D, 0xDD060A12, hot ? 0x88EC6458 : 0x5550949D, 1.3f, false,
                hot ? CyberStyle.RED : CyberStyle.TEAL_FRAME);

        float stripMidY = (stripY0 + stripY1) * 0.5f;
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(CyberStyle.fontMono(ctx));
        tp.setTextSize(14f);
        tp.setLetterSpacing(0.03f);
        tp.setColor(0xFF7D97A8);
        String tPrefix = "TEMP // ";
        c.drawText(tPrefix, 46f, stripMidY + 5f, tp);
        float valX = 46f + tp.measureText(tPrefix);

        float tempC = temp10 / 10f;
        Paint tv = new Paint(Paint.ANTI_ALIAS_FLAG);
        tv.setTypeface(CyberStyle.fontMono(ctx));
        tv.setTextSize(15.5f);
        tv.setColor(hot ? CyberStyle.RED : CyberStyle.TEXT);
        c.drawText(String.format(Locale.US, "%.1f°C", tempC), valX, stripMidY + 5f, tv);

        float tempFrac = Math.max(0.12f, Math.min(1f, (tempC - 18f) / 32f));
        float ledW = 108f;
        float ledX0 = W - 46f - ledW;
        CyberStyle.drawGlowingSegmentedBar(c, ledX0, stripMidY - 7f, ledW, 14f, 10,
                tempFrac, hot ? CyberStyle.RED : 0xCC50949D, 0xFF142030);

        // =====================================================================
        // 6. CLEAN MONO FOOTER STRIP (WELL INSIDE ASYMMETRIC CHAMFER)
        // =====================================================================
        Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);
        fp.setTypeface(CyberStyle.fontMono(ctx));
        fp.setTextSize(12.5f);
        fp.setLetterSpacing(0.03f);
        fp.setColor(0xFF6E8899);
        c.drawText(String.format(Locale.US, "CORE %.2fV", voltMv / 1000f), 34f, footY, fp);

        float rightEnd = W - 52f;
        CyberStyle.drawHazardStripes(c, rightEnd - 44f, footY - 9f, rightEnd, footY - 1.5f,
                CyberStyle.quietStripeColor(), 5f);

        return bmp;
    }

    private static void drawMk2DuoHeader(Context ctx, Canvas c, int w,
                                         String title,
                                         String statusText, int statusCol) {
        float leftEdge = 44f;
        float rightEdge = w - 32f;

        float stripeW = 72f;
        CyberStyle.drawHazardStripes(c, rightEdge - stripeW, 30f, rightEdge, 41f,
                CyberStyle.quietStripeColor(), 6.5f);

        Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
        sp.setTypeface(CyberStyle.fontMono(ctx));
        sp.setTextSize(13.5f);
        sp.setLetterSpacing(0.04f);
        sp.setTextAlign(Paint.Align.RIGHT);
        sp.setColor(statusCol);
        c.drawText(statusText, rightEdge, 66f, sp);
        float stW = sp.measureText(statusText);
        CyberStyle.drawGlowDot(c, rightEdge - stW - 10f, 61f, 3.8f, statusCol, 8f);

        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(CyberStyle.fontBold(ctx));
        float tSz = 27f;
        tp.setTextSize(tSz);
        tp.setLetterSpacing(0.06f);
        float maxTitleW = (rightEdge - stripeW - 14f) - leftEdge;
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
        CyberStyle.drawNeonText(c, out, leftEdge, 54f, tp,
                CyberStyle.CYAN, CyberStyle.CYAN, 11f, 5f, 130, 165);

        Paint div = new Paint();
        div.setColor(0x5550949D);
        c.drawRect(32f, 76f, w - 32f, 77.5f, div);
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
                                           float frac, int accentColor, boolean critical) {
        CyberStyle.drawGlassCard(c, x0, y0, x1, y1, 10f,
                0xCC0A111D, 0xDD060A12,
                critical ? 0x88EC6458 : 0x5550949D, 1.3f, false, accentColor);

        Paint lbl = new Paint(Paint.ANTI_ALIAS_FLAG);
        lbl.setTypeface(CyberStyle.fontMono(ctx));
        lbl.setTextSize(13.5f);
        lbl.setLetterSpacing(0.04f);
        lbl.setColor(0xFF7D97A8);
        c.drawText(label, x0 + 16f, y0 + 25f, lbl);

        Paint pct = new Paint(Paint.ANTI_ALIAS_FLAG);
        pct.setTypeface(CyberStyle.fontMono(ctx));
        pct.setTextSize(14f);
        pct.setTextAlign(Paint.Align.RIGHT);
        pct.setColor(critical ? CyberStyle.RED : 0xCC70B0BE);
        c.drawText(pctStr, x1 - 14f, y0 + 25f, pct);

        Paint val = new Paint(Paint.ANTI_ALIAS_FLAG);
        val.setTypeface(CyberStyle.fontBold(ctx));
        float sz = 25f;
        val.setTextSize(sz);
        float maxW = (x1 - x0) - 30f;
        while (val.measureText(value) > maxW && sz > 17f) {
            sz -= 1f;
            val.setTextSize(sz);
        }
        val.setColor(CyberStyle.TEXT);
        c.drawText(value, x0 + 16f, y1 - 27f, val);

        // Calm muted-teal rail unless critical (keeps bright cyan focused on 94% Power Core!)
        float gx0 = x0 + 16f, gx1 = x1 - 16f, gy = y1 - 14f;
        Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
        track.setColor(0xFF162333);
        c.drawRoundRect(new RectF(gx0, gy, gx1, gy + 5f), 2.5f, 2.5f, track);

        float fillEnd = gx0 + (gx1 - gx0) * Math.max(0.06f, Math.min(1f, frac));
        Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
        bar.setColor(critical ? CyberStyle.RED : 0xCC50949D);
        c.drawRoundRect(new RectF(gx0, gy, fillEnd, gy + 5f), 2.5f, 2.5f, bar);
    }
}
