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
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.text.format.DateFormat;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

/** CHRONO // ANALOG (2x2): Faceted metallic tactical watch dial with glowing cyan/crimson hands & digital sub-readout. */
public final class AnalogWatchWidgetProvider extends AppWidgetProvider {

    @Override public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        updateAll(ctx, mgr, ids);
    }

    @Override public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager mgr, int id, Bundle newOptions) {
        updateAll(ctx, mgr, new int[]{id});
    }

    @Override public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        String action = intent == null ? null : intent.getAction();
        if ("io.stambeto.cyberdeck2077.REFRESH_ALL".equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_DATE_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)) {
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            updateAll(ctx, mgr, mgr.getAppWidgetIds(new ComponentName(ctx, AnalogWatchWidgetProvider.class)));
        }
    }

    static void updateAll(Context ctx, AppWidgetManager mgr, int[] ids) {
        if (ids == null || ids.length == 0) return;
        PendingIntent openClock = clockIntent(ctx);
        for (int id : ids) {
            float[] dp = CyberStyle.resolveWidgetDp(ctx, mgr.getAppWidgetOptions(id), 170f, 175f);
            int W = 540;
            int H = Math.max(480, Math.min(720, Math.round(W * (dp[1] / Math.max(100f, dp[0])))));
            Bitmap bmp = render(ctx, W, H);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_analog_watch);
            rv.setImageViewBitmap(R.id.img_analog_watch, bmp);
            rv.setOnClickPendingIntent(R.id.root_analog_watch, openClock);
            mgr.updateAppWidget(id, rv);
        }
        ClockTickScheduler.scheduleNextMinuteIfInteractive(ctx);
    }

    private static PendingIntent clockIntent(Context ctx) {
        android.content.pm.PackageManager pm = ctx.getPackageManager();
        Intent clock = null;
        for (String pkg : new String[]{
                "com.google.android.deskclock", "com.android.deskclock",
                "com.sec.android.app.clockpackage", "com.oneplus.deskclock"}) {
            try {
                clock = pm.getLaunchIntentForPackage(pkg);
                if (clock != null) break;
            } catch (Exception ignored) { }
        }
        if (clock == null) {
            Intent alarms = new Intent(AlarmClock.ACTION_SHOW_ALARMS);
            if (alarms.resolveActivity(pm) != null) clock = alarms;
        }
        if (clock == null) {
            Intent timers = new Intent(AlarmClock.ACTION_SHOW_TIMERS);
            if (timers.resolveActivity(pm) != null) clock = timers;
        }
        if (clock == null) {
            clock = new Intent(ctx, MainActivity.class);
        }
        clock.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(ctx, 1301, clock,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static Bitmap render(Context ctx) {
        return render(ctx, 540, 540);
    }

    static Bitmap render(Context ctx, int W, int H) {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        // Outer signature Cyberdeck HUD frame
        CyberStyle.drawHudPanel(c, W, H, 6f, 20f, 4.5f);

        // Unified glowing Cyan header
        CyberStyle.drawWidgetHeaderAt(ctx, c, W, 52f, 66f, 26f,
                "CHRONO // T-77",
                true, CyberStyle.RED,
                true, CyberStyle.CYAN,
                "SYNC", CyberStyle.CYAN,
                true);

        Calendar cal = Calendar.getInstance();
        int hour24 = cal.get(Calendar.HOUR_OF_DAY);
        int hour12 = cal.get(Calendar.HOUR);
        int minute = cal.get(Calendar.MINUTE);
        int second = cal.get(Calendar.SECOND);
        boolean is24h = DateFormat.is24HourFormat(ctx);

        float barH = 66f;
        float barY1 = H - 24f;
        float barY0 = barY1 - barH;
        float dialTop = 76f;
        float dialBot = barY0 - 14f;
        float cx = W * 0.5f;
        float cy = (dialTop + dialBot) * 0.5f;
        float rOuter = Math.min(176f, Math.min((W - 76f) * 0.48f, (dialBot - dialTop) * 0.46f));
        float rInner = rOuter * 0.795f;

        // Ambient soft cyan/crimson dual rim bloom behind the watch bezel
        Paint amb = new Paint(Paint.ANTI_ALIAS_FLAG);
        amb.setShader(new RadialGradient(cx - 52f, cy - 52f, rOuter + 28f,
                new int[]{0x405EF6FF, 0x005EF6FF}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, rOuter + 24f, amb);
        amb.setShader(new RadialGradient(cx + 58f, cy + 54f, rOuter + 22f,
                new int[]{0x38EC6458, 0x00EC6458}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, rOuter + 24f, amb);

        // --- 12-SEGMENT FACETED METALLIC BEZEL ---
        drawFacetedBezel(c, cx, cy, rOuter, rInner);

        // --- DEEP DIAL FACE ---
        Paint dialFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        dialFill.setShader(new RadialGradient(cx, cy - 20f, rInner,
                new int[]{0xFF10223A, 0xFF07101E, 0xFF04070F},
                new float[]{0f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, rInner - 1f, dialFill);

        // Subtle inner tactical telemetry rings & faint crosshair
        Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
        grid.setStyle(Paint.Style.STROKE);
        grid.setStrokeWidth(1.2f);
        grid.setColor(0x285EF6FF);
        c.drawCircle(cx, cy, rInner - 18f, grid);
        c.drawCircle(cx, cy, rInner - 52f, grid);
        grid.setColor(0x18FFFFFF);
        c.drawLine(cx - (rInner - 22f), cy, cx + (rInner - 22f), cy, grid);
        c.drawLine(cx, cy - (rInner - 22f), cx, cy + (rInner - 22f), grid);

        // Glowing inner cyan dial rim hairline
        Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(2.4f);
        rim.setColor(0xAA5EF6FF);
        c.drawCircle(cx, cy, rInner - 2f, rim);

        // --- 60 PRECISION TICK MARKS ---
        for (int i = 0; i < 60; i++) {
            double rad = Math.toRadians(i * 6.0 - 90.0);
            float cos = (float) Math.cos(rad);
            float sin = (float) Math.sin(rad);
            if (i % 15 == 0) {
                // Cardinal 12/3/6/9: bold Neon Crimson with soft bloom
                float r0 = rInner - 26f;
                float r1 = rInner - 6f;
                CyberStyle.drawGlowLine(c,
                        cx + cos * r0, cy + sin * r0,
                        cx + cos * r1, cy + sin * r1,
                        CyberStyle.RED, 4.2f, 7f, 180);
            } else if (i % 5 == 0) {
                // Hour ticks: glowing Cyber Cyan
                float r0 = rInner - 20f;
                float r1 = rInner - 6f;
                CyberStyle.drawGlowLine(c,
                        cx + cos * r0, cy + sin * r0,
                        cx + cos * r1, cy + sin * r1,
                        CyberStyle.CYAN, 2.8f, 5f, 140);
            } else {
                // Minute sub-ticks
                Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
                mp.setStrokeWidth(1.4f);
                mp.setColor(0x66A9B4C8);
                float r0 = rInner - 12f;
                float r1 = rInner - 6f;
                c.drawLine(cx + cos * r0, cy + sin * r0, cx + cos * r1, cy + sin * r1, mp);
            }
        }

        // Micro 24H dial callouts
        Paint micro = new Paint(Paint.ANTI_ALIAS_FLAG);
        micro.setTypeface(CyberStyle.fontMedium(ctx));
        micro.setTextSize(15f);
        micro.setTextAlign(Paint.Align.CENTER);
        micro.setColor(0x99A9B4C8);
        c.drawText("12", cx, cy - rInner + 42f, micro);
        c.drawText("06", cx, cy + rInner - 32f, micro);
        c.drawText("09", cx - rInner + 38f, cy + 5f, micro);

        // --- DATE WINDOW AT 3 O'CLOCK ---
        String dow = new SimpleDateFormat("EEE", Locale.US).format(cal.getTime()).toUpperCase(Locale.US);
        String monDay = new SimpleDateFormat("dd MMM", Locale.US).format(cal.getTime()).toUpperCase(Locale.US);
        float dwX0 = cx + 22f;
        float dwX1 = cx + rInner - 32f;
        float dwY0 = cy - 14f;
        float dwY1 = cy + 14f;
        CyberStyle.drawGlassCard(c, dwX0, dwY0, dwX1, dwY1, 4f,
                0xE6060C17, 0xE6040810, 0xAAEC6458, 1.6f, false, 0);
        // Crimson tag fill on left half of date window
        Paint dwTag = new Paint(Paint.ANTI_ALIAS_FLAG);
        dwTag.setColor(0x38EC6458);
        c.drawRect(dwX0 + 2f, dwY0 + 2f, dwX0 + 34f, dwY1 - 2f, dwTag);

        Paint dp = new Paint(Paint.ANTI_ALIAS_FLAG);
        dp.setTypeface(CyberStyle.fontBold(ctx));
        dp.setTextSize(14f);
        dp.setColor(CyberStyle.RED);
        c.drawText(dow, dwX0 + 6f, cy + 5f, dp);
        dp.setTypeface(CyberStyle.fontSemiBold(ctx));
        dp.setColor(CyberStyle.TEXT);
        c.drawText(monDay, dwX0 + 37f, cy + 5f, dp);

        // Subtle curved dial engraving label at bottom
        micro.setTextSize(13f);
        micro.setLetterSpacing(0.14f);
        micro.setColor(0x885EF6FF);
        c.drawText("KIROSHI // 2077", cx, cy + 58f, micro);

        // --- GLOWING TACTICAL HANDS ---
        float hourAngleDeg = ((hour12 % 12) + minute / 60f) * 30f - 90f;
        float minAngleDeg  = (minute + second / 60f) * 6f - 90f;
        // Sleek crimson tactical balance needle synced to the minute fraction / live second
        float secAngleDeg  = ((second > 0 ? second : ((minute * 7) % 60)) * 6f) - 90f;

        drawTacticalHand(c, cx, cy, hourAngleDeg, 74f, 16f, 9f, CyberStyle.CYAN);
        drawTacticalHand(c, cx, cy, minAngleDeg, 106f, 20f, 6.5f, CyberStyle.CYAN);

        // Crimson sweep needle
        double sRad = Math.toRadians(secAngleDeg);
        float sCos = (float) Math.cos(sRad);
        float sSin = (float) Math.sin(sRad);
        CyberStyle.drawGlowLine(c,
                cx - sCos * 26f, cy - sSin * 26f,
                cx + sCos * 112f, cy + sSin * 112f,
                CyberStyle.RED, 2.4f, 7f, 200);

        // Glowing center mechanical pivot hub
        Paint hubOuter = new Paint(Paint.ANTI_ALIAS_FLAG);
        hubOuter.setColor(0xFF1A283D);
        c.drawCircle(cx, cy, 12.5f, hubOuter);
        Paint hubRing = new Paint(Paint.ANTI_ALIAS_FLAG);
        hubRing.setStyle(Paint.Style.STROKE);
        hubRing.setStrokeWidth(2.4f);
        hubRing.setColor(CyberStyle.CYAN);
        c.drawCircle(cx, cy, 12.5f, hubRing);
        CyberStyle.drawGlowDot(c, cx, cy, 5.2f, CyberStyle.RED, 11f);

        // --- BOTTOM DIGITAL TELEMETRY STRIP ---
        float barX0 = 28f, barX1 = W - 28f;
        CyberStyle.drawGlassCard(c, barX0, barY0, barX1, barY1, 10f,
                0xE60B1526, 0xE6050912, 0x885EF6FF, 1.8f, false, 0);

        // Digital Time (Left)
        String digTime;
        String suffix;
        if (is24h) {
            digTime = String.format(Locale.US, "%02d:%02d", hour24, minute);
            suffix = "24H";
        } else {
            int h12 = hour12 == 0 ? 12 : hour12;
            digTime = String.format(Locale.US, "%02d:%02d", h12, minute);
            suffix = hour24 >= 12 ? "PM" : "AM";
        }
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(CyberStyle.fontBold(ctx));
        tp.setTextSize(38f);
        tp.setLetterSpacing(0.04f);
        // Subtle glow behind digital time
        Paint tGlow = new Paint(tp);
        tGlow.setColor(0x665EF6FF);
        tGlow.setMaskFilter(new BlurMaskFilter(6f, BlurMaskFilter.Blur.NORMAL));
        c.drawText(digTime, barX0 + 18f, barY0 + 47f, tGlow);
        tp.setColor(CyberStyle.CYAN);
        c.drawText(digTime, barX0 + 18f, barY0 + 47f, tp);

        float timeEnd = barX0 + 18f + tp.measureText(digTime) + 8f;
        Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
        sp.setTypeface(CyberStyle.fontSemiBold(ctx));
        sp.setTextSize(17f);
        sp.setColor(CyberStyle.RED);
        c.drawText(suffix, timeEnd, barY0 + 33f, sp);

        // Vertical divider
        Paint div = new Paint();
        div.setColor(0x66233248);
        c.drawRect(barX0 + 168f, barY0 + 12f, barX0 + 170f, barY1 - 12f, div);

        // Date + UTC Offset (Center)
        String dateIso = new SimpleDateFormat("yyyy.MM.dd", Locale.US).format(cal.getTime());
        String utcStr = CyberStyle.formatUtcOffset(cal.getTimeInMillis());

        sp.setTypeface(CyberStyle.fontSemiBold(ctx));
        sp.setTextSize(21f);
        sp.setColor(CyberStyle.TEXT);
        c.drawText(dateIso, barX0 + 184f, barY0 + 34f, sp);

        sp.setTypeface(CyberStyle.fontMedium(ctx));
        sp.setTextSize(17f);
        sp.setColor(CyberStyle.MUTED);
        c.drawText(utcStr + "  //  LIVE", barX0 + 184f, barY0 + 55f, sp);

        // Right mini dual telemetry bars
        float miniX = barX1 - 88f;
        CyberStyle.drawGlowingSegmentedBar(c, miniX, barY0 + 19f, 70f, 10f, 7, (minute / 60f), CyberStyle.CYAN, 0x55233248);
        CyberStyle.drawGlowingSegmentedBar(c, miniX, barY0 + 38f, 70f, 10f, 7, (hour24 / 24f), CyberStyle.RED, 0x55233248);

        return bmp;
    }

    private static void drawFacetedBezel(Canvas c, float cx, float cy, float rOut, float rIn) {
        int sides = 12;
        Paint facetPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint seamPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        seamPaint.setStyle(Paint.Style.STROKE);
        seamPaint.setStrokeWidth(1.8f);

        Path outerPoly = new Path();
        for (int i = 0; i < sides; i++) {
            double a0 = Math.toRadians(i * (360.0 / sides) - 105.0);
            double a1 = Math.toRadians((i + 1) * (360.0 / sides) - 105.0);
            double mid = (a0 + a1) * 0.5;

            float ox0 = cx + (float) Math.cos(a0) * rOut;
            float oy0 = cy + (float) Math.sin(a0) * rOut;
            float ox1 = cx + (float) Math.cos(a1) * rOut;
            float oy1 = cy + (float) Math.sin(a1) * rOut;
            float ix1 = cx + (float) Math.cos(a1) * rIn;
            float iy1 = cy + (float) Math.sin(a1) * rIn;
            float ix0 = cx + (float) Math.cos(a0) * rIn;
            float iy0 = cy + (float) Math.sin(a0) * rIn;

            if (i == 0) outerPoly.moveTo(ox0, oy0);
            outerPoly.lineTo(ox1, oy1);

            Path seg = new Path();
            seg.moveTo(ox0, oy0);
            seg.lineTo(ox1, oy1);
            seg.lineTo(ix1, iy1);
            seg.lineTo(ix0, iy0);
            seg.close();

            // Directional metallic bevel lighting from top-left (-135 deg)
            double lightDot = Math.cos(mid + Math.toRadians(135.0));
            int cTop = blendMetallic(lightDot, 0xFF2B4160, 0xFF0E1726);
            int cBot = blendMetallic(lightDot * 0.6, 0xFF18273D, 0xFF070C15);
            facetPaint.setShader(new LinearGradient(ox0, oy0, ix1, iy1, cTop, cBot, Shader.TileMode.CLAMP));
            c.drawPath(seg, facetPaint);

            // Facet bevel seam highlight
            seamPaint.setColor(lightDot > 0.15 ? 0x885EF6FF : (lightDot < -0.35 ? 0x66EC6458 : 0x55425A7C));
            c.drawPath(seg, seamPaint);

            // Tech notch accent on outer facet midpoint
            float mx = (ox0 + ox1) * 0.5f;
            float my = (oy0 + oy1) * 0.5f;
            float tx = cx + (float) Math.cos(mid) * (rOut - 9f);
            float ty = cy + (float) Math.sin(mid) * (rOut - 9f);
            Paint notch = new Paint(Paint.ANTI_ALIAS_FLAG);
            notch.setStrokeWidth(2.6f);
            notch.setColor((i % 3 == 0) ? CyberStyle.RED : 0x885EF6FF);
            c.drawLine(mx, my, tx, ty, notch);
        }
        outerPoly.close();

        // Outer neon edge rim
        CyberStyle.drawGlowPath(c, outerPoly, 0xAA5EF6FF, 2.2f, 6f, 110);

        // Tactical glowing arc highlights on bezel perimeter
        RectF arcRect = new RectF(cx - (rOut - 4f), cy - (rOut - 4f), cx + (rOut - 4f), cy + (rOut - 4f));
        Paint arcGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        arcGlow.setStyle(Paint.Style.STROKE);
        arcGlow.setStrokeWidth(3.2f);
        arcGlow.setColor(CyberStyle.CYAN);
        arcGlow.setMaskFilter(new BlurMaskFilter(5f, BlurMaskFilter.Blur.NORMAL));
        c.drawArc(arcRect, 195f, 82f, false, arcGlow);

        arcGlow.setColor(CyberStyle.RED);
        c.drawArc(arcRect, 20f, 68f, false, arcGlow);
    }

    private static int blendMetallic(double dot, int hi, int lo) {
        float t = (float) Math.max(0.0, Math.min(1.0, (dot + 1.0) * 0.5));
        int r = (int) (((lo >> 16) & 0xFF) + (((hi >> 16) & 0xFF) - ((lo >> 16) & 0xFF)) * t);
        int g = (int) (((lo >> 8) & 0xFF) + (((hi >> 8) & 0xFF) - ((lo >> 8) & 0xFF)) * t);
        int b = (int) ((lo & 0xFF) + ((hi & 0xFF) - (lo & 0xFF)) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static void drawTacticalHand(Canvas c, float cx, float cy, float angleDeg,
                                         float len, float tail, float halfW, int color) {
        c.save();
        c.rotate(angleDeg, cx, cy);

        Path hand = new Path();
        hand.moveTo(cx - tail, cy - halfW * 0.45f);
        hand.lineTo(cx + len * 0.78f, cy - halfW);
        hand.lineTo(cx + len, cy);
        hand.lineTo(cx + len * 0.78f, cy + halfW);
        hand.lineTo(cx - tail, cy + halfW * 0.45f);
        hand.close();

        // Dark translucent body fill
        Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
        body.setColor(0xCC061423);
        c.drawPath(hand, body);

        // Neon outer glow + luminous cyan frame
        CyberStyle.drawGlowPath(c, hand, color, 2.8f, 8f, 190);

        // Hot white-cyan core spine
        Paint core = new Paint(Paint.ANTI_ALIAS_FLAG);
        core.setStrokeWidth(1.8f);
        core.setStrokeCap(Paint.Cap.ROUND);
        core.setColor(CyberStyle.TEXT);
        c.drawLine(cx + 14f, cy, cx + len - 10f, cy, core);

        c.restore();
    }
}
