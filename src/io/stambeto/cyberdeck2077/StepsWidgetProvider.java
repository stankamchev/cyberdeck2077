package io.stambeto.cyberdeck2077;

import android.Manifest;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * PICTURE 10: PEDOMETER // A059 — MK.II Kinetic Biometrics HUD.
 * Reads Android's cumulative step-counter sensor only while a widget refresh is in progress.
 * Adaptive aspect-matched Canvas rendering:
 * - Square / 2x2: MK.II armored chassis + giant glowing steps + multi-ring gauge + Distance/Burn recessed cards
 * - Wide / 4x2:   Full Picture 10 telemetry layout with multi-ring goal gauge, stacked Distance/Burn cards,
 *                 24h hourly step index bar graph, and armored RESCAN > button.
 */
public final class StepsWidgetProvider extends AppWidgetProvider {
    private static final String ACTION_REFRESH = "io.stambeto.cyberdeck2077.REFRESH_STEPS";
    private static final String PREFS = "cyber_steps";
    private static final long DAILY_GOAL = 8000L;

    @Override public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        refresh(ctx, mgr, ids, goAsync());
    }

    @Override public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager mgr,
                                                    int appWidgetId, Bundle newOptions) {
        super.onAppWidgetOptionsChanged(ctx, mgr, appWidgetId, newOptions);
        refresh(ctx, mgr, new int[]{appWidgetId}, goAsync());
    }

    @Override public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        if (intent == null) return;
        String action = intent.getAction();
        if (ACTION_REFRESH.equals(action)
                || "io.stambeto.cyberdeck2077.REFRESH_ALL".equals(action)
                || Intent.ACTION_DATE_CHANGED.equals(action)
                || Intent.ACTION_BOOT_COMPLETED.equals(action)) {
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, StepsWidgetProvider.class));
            refresh(ctx, mgr, ids, goAsync());
        }
    }

    static void refresh(Context ctx, AppWidgetManager mgr, int[] ids) {
        refresh(ctx, mgr, ids, null);
    }

    static void refresh(final Context ctx, final AppWidgetManager mgr, final int[] ids,
                        final PendingResult pending) {
        if (ids == null || ids.length == 0) {
            finishQuietly(pending);
            return;
        }
        if (ctx.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION)
                != PackageManager.PERMISSION_GRANTED) {
            show(ctx, mgr, ids, "PERMISSION NEEDED", "OPEN CYBERDECK", 0, false);
            finishQuietly(pending);
            return;
        }

        SensorManager sm = (SensorManager) ctx.getSystemService(Context.SENSOR_SERVICE);
        Sensor sensor = sm == null ? null : sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER);
        if (sensor == null) {
            show(ctx, mgr, ids, "SENSOR OFFLINE", "NO STEP COUNTER", 0, false);
            finishQuietly(pending);
            return;
        }

        final Context appCtx = ctx.getApplicationContext();
        final Handler handler = new Handler(Looper.getMainLooper());
        final SensorManager sensorManager = sm;
        final boolean[] done = new boolean[1];
        final SensorEventListener[] holder = new SensorEventListener[1];
        holder[0] = new SensorEventListener() {
            @Override public void onSensorChanged(SensorEvent event) {
                if (done[0] || event.values.length == 0) return;
                done[0] = true;
                try {
                    sensorManager.unregisterListener(this);
                    long total = Math.max(0L, (long) event.values[0]);
                    long steps = dailySteps(appCtx, total);
                    show(appCtx, AppWidgetManager.getInstance(appCtx), ids,
                            "PEDOMETER // " + CyberStyle.deviceCode(), "DAILY // STEPS", steps, true);
                } finally {
                    finishQuietly(pending);
                }
            }
            @Override public void onAccuracyChanged(Sensor s, int accuracy) { }
        };
        if (!sm.registerListener(holder[0], sensor, SensorManager.SENSOR_DELAY_NORMAL, handler)) {
            show(ctx, mgr, ids, "SENSOR OFFLINE", "NO STEP COUNTER", 0, false);
            finishQuietly(pending);
            return;
        }
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                if (done[0]) return;
                done[0] = true;
                try {
                    SensorEventListener listener = holder[0];
                    sensorManager.unregisterListener(listener);
                    long cached = cachedDailySteps(appCtx);
                    show(appCtx, AppWidgetManager.getInstance(appCtx), ids,
                            "PEDOMETER // " + CyberStyle.deviceCode(), "DAILY // STEPS", cached, true);
                } finally {
                    finishQuietly(pending);
                }
            }
        }, 3000L);
    }

    private static void finishQuietly(PendingResult pending) {
        if (pending != null) {
            try { pending.finish(); } catch (Exception ignored) { }
        }
    }

    private static String todayKey() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    private static long cachedDailySteps(Context ctx) {
        String day = todayKey();
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!day.equals(p.getString("day", ""))) return 0L;
        long baseline = p.getLong("baseline", 0L);
        long last = p.getLong("last", baseline);
        long offset = Math.max(0L, p.getLong("day_offset", 0L));
        return offset + Math.max(0L, last - baseline);
    }

    /**
     * Pure-Java daily step state transition preserving mid-day pre-reboot steps via dayOffset.
     * Returns {newBaseline, newDayOffset, newDailySteps, deltaSteps}.
     */
    static long[] computeDailyStepState(boolean newDay, long total,
                                        long storedBaseline, long storedLast, long storedOffset) {
        long baseline;
        long offset;
        long prevDaily;
        if (newDay) {
            baseline = total;
            offset = 0L;
            prevDaily = 0L;
        } else {
            prevDaily = Math.max(0L, storedOffset) + Math.max(0L, storedLast - storedBaseline);
            if (total < storedLast) {
                // Mid-day reboot detected: hardware counter reset to 0 at boot.
                // Accumulate all pre-reboot steps from today into day_offset and reset baseline to 0.
                offset = prevDaily;
                baseline = 0L;
            } else {
                offset = Math.max(0L, storedOffset);
                baseline = storedBaseline;
            }
        }
        long steps = offset + Math.max(0L, total - baseline);
        long delta = Math.max(0L, steps - prevDaily);
        return new long[]{baseline, offset, steps, delta};
    }

    private static long dailySteps(Context ctx, long total) {
        String day = todayKey();
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String storedDay = p.getString("day", "");
        long storedBaseline = p.getLong("baseline", total);
        long storedLast = p.getLong("last", total);
        long storedOffset = p.getLong("day_offset", 0L);
        boolean newDay = !day.equals(storedDay);

        long[] next = computeDailyStepState(newDay, total, storedBaseline, storedLast, storedOffset);
        long baseline = next[0];
        long offset = next[1];
        long steps = next[2];
        long delta = next[3];

        SharedPreferences.Editor ed = p.edit()
                .putString("day", day)
                .putLong("baseline", baseline)
                .putLong("day_offset", offset)
                .putLong("last", total);

        if (newDay) {
            for (int h = 0; h < 24; h++) {
                ed.putLong("h_" + h, 0L);
            }
        }
        int curHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (delta > 0L) {
            long prevH = newDay ? 0L : p.getLong("h_" + curHour, 0L);
            ed.putLong("h_" + curHour, prevH + delta);
        } else if (steps > 0L) {
            // Ensure current day's pre-existing steps reflect in current hour if no hourly bins populated yet
            long sumBins = 0L;
            if (!newDay) {
                for (int h = 0; h < 24; h++) sumBins += p.getLong("h_" + h, 0L);
            }
            if (sumBins == 0L) {
                ed.putLong("h_" + curHour, steps);
            }
        }
        ed.apply();
        return steps;
    }

    private static long[] readHourlySteps(Context ctx) {
        long[] bins = new long[24];
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!todayKey().equals(p.getString("day", ""))) return bins;
        for (int h = 0; h < 24; h++) {
            bins[h] = Math.max(0L, p.getLong("h_" + h, 0L));
        }
        return bins;
    }

    private static void show(Context ctx, AppWidgetManager mgr, int[] ids,
                             String title, String subtitle, long steps, boolean hasData) {
        PendingIntent refreshPi;
        if ("PERMISSION NEEDED".equals(title)) {
            Intent open = new Intent(ctx, MainActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            refreshPi = PendingIntent.getActivity(ctx, 609, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        } else {
            Intent tap = new Intent(ctx, StepsWidgetProvider.class).setAction(ACTION_REFRESH);
            refreshPi = PendingIntent.getBroadcast(ctx, 608, tap,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        }

        long[] hourly = hasData ? readHourlySteps(ctx) : new long[24];
        for (int id : ids) {
            float[] dp = CyberStyle.resolveWidgetDp(ctx, mgr.getAppWidgetOptions(id), 170f, 170f);
            float wDp = Math.max(110f, dp[0]);
            float hDp = Math.max(110f, dp[1]);
            float aspect = wDp / hDp;

            Bitmap art;
            if (aspect >= 1.38f) {
                int w = 1000;
                int h = Math.max(420, Math.min(680, Math.round(w * (hDp / wDp))));
                art = renderWide(ctx, w, h, title, steps, hasData, hourly);
            } else {
                int w = 540;
                int h = Math.max(440, Math.min(720, Math.round(w * (hDp / wDp))));
                art = renderSquare(ctx, w, h, title, subtitle, steps, hasData);
            }

            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_steps);
            rv.setImageViewBitmap(R.id.img_steps, art);
            rv.setOnClickPendingIntent(R.id.root_steps, refreshPi);
            mgr.updateAppWidget(id, rv);
        }
    }

    // =========================================================================
    // WIDE 4x2 MODE (Picture 10: PEDOMETER // A059 — Full Kinetic Biometrics HUD)
    // =========================================================================
    private static Bitmap renderWide(Context ctx, int W, int H, String title,
                                     long steps, boolean hasData, long[] hourly) {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        // 1. MK.II Armored Obsidian Chassis
        CyberStyle.drawHudPanelMk2(c, W, H, 5.5f, 22f);

        float frac = hasData ? Math.min(1f, steps / (float) DAILY_GOAL) : 0f;
        int pct = Math.round(frac * 100f);
        boolean goalMet = hasData && steps >= DAILY_GOAL;
        int statusCol = !hasData ? CyberStyle.RED : CyberStyle.CYAN;

        // 2. MK.II Header: [BIOMETRICS // ACTIVITY_TRACK] + PEDOMETER // A059 + SYNC: LIVE
        Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG);
        hp.setTypeface(CyberStyle.fontMedium(ctx));
        hp.setTextSize(13.5f);
        hp.setLetterSpacing(0.08f);
        hp.setColor(0xFF7D90A8);
        c.drawText("[BIOMETRICS // ACTIVITY_TRACK]", 30f, 31f, hp);

        float hdrBase = 59f;
        float hdrDiv  = 72f;
        String rightStatus = !hasData ? "OFFLINE" : (goalMet ? "STATUS: MAX" : "SYNC: LIVE");
        drawWideHeader(ctx, c, W, hdrBase, hdrDiv, title, rightStatus, statusCol);

        // 3. Body vertical bounds
        float bodyTop = hdrDiv + 12f;
        float footY   = H - 22f;
        float bodyBot = footY - 26f;
        float bodyH   = Math.max(240f, bodyBot - bodyTop);
        float bodyCy  = bodyTop + bodyH * 0.5f;

        // --- LEFT COLUMN: MULTI-RING CIRCULAR GOAL GAUGE (Picture 10) ---
        float gaugeCx = 192f;
        float gaugeR  = Math.min(126f, Math.min(bodyH * 0.415f, 134f));
        CyberStyle.drawTacticalMultiRing(c, gaugeCx, bodyCy, gaugeR, frac, statusCol, hasData);
        drawPedometerGaugeInner(ctx, c, gaugeCx, bodyCy, gaugeR, steps, pct, hasData, goalMet);

        // --- CENTER COLUMN: STACKED RECESSED DISTANCE & ENERGY BURN CARDS ---
        float colMidX0 = 368f;
        float colMidX1 = 626f;
        float cardGap  = 14f;
        float cardH    = (bodyH - cardGap) * 0.5f;

        double meters = hasData ? (steps * 0.76) : 0.0;
        String distNum, distUnit;
        if (!hasData) {
            distNum = "--";
            distUnit = "KM";
        } else if (steps == 0L) {
            distNum = "0.0";
            distUnit = "KM";
        } else if (meters >= 1000.0) {
            distNum = String.format(Locale.US, "%.2f", meters / 1000.0);
            distUnit = "KM";
        } else {
            distNum = String.valueOf(Math.round(meters));
            distUnit = "M";
        }

        long kcal = hasData ? Math.round(steps * 0.04) : 0L;
        String kcalNum = !hasData ? "--" : String.valueOf(kcal);

        drawWideMetricCard(ctx, c, colMidX0, bodyTop, colMidX1, bodyTop + cardH,
                "DISTANCE", distNum, distUnit, "DAILY RANGE",
                0xFFFFFFFF, CyberStyle.CYAN, CyberStyle.CYAN, true);

        drawWideMetricCard(ctx, c, colMidX0, bodyTop + cardH + cardGap, colMidX1, bodyBot,
                "ENERGY BURN", kcalNum, "KCAL", "CALORIC METRIC",
                CyberStyle.RED, 0xFFFF6682, CyberStyle.RED, false);

        // --- RIGHT COLUMN: 24H ACTIVITY BAR GRAPH + RESCAN > BUTTON ---
        float colRX0 = 648f;
        float colRX1 = W - 28f;
        float btnH   = Math.max(54f, Math.min(68f, bodyH * 0.21f));
        float btnY0  = bodyBot - btnH;
        float graphBot = btnY0 - 16f;

        drawActivity24hGraph(ctx, c, colRX0, bodyTop, colRX1, graphBot, hourly, hasData);

        // Armored RESCAN > button
        String ctaTxt = "PERMISSION NEEDED".equals(title) ? "OPEN CYBERDECK >" : "RESCAN >";
        CyberStyle.drawMk2Button(c, colRX0, btnY0, colRX1, bodyBot, 10f, true, CyberStyle.CYAN);

        // Crimson lower-right highlight lip on button (Picture 10 accent!)
        Path redLip = new Path();
        redLip.moveTo(colRX1 - 44f, bodyBot + 1.5f);
        redLip.lineTo(colRX1 - 10f, bodyBot + 1.5f);
        redLip.lineTo(colRX1 + 1.5f, bodyBot - 10f);
        redLip.lineTo(colRX1 + 1.5f, bodyBot - 30f);
        CyberStyle.drawGlowPath(c, redLip, CyberStyle.RED, 2.4f, 5f, 155);

        Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG);
        bp.setTypeface(CyberStyle.fontBold(ctx));
        bp.setTextSize(26f);
        bp.setLetterSpacing(0.10f);
        bp.setTextAlign(Paint.Align.CENTER);
        CyberStyle.drawNeonText(c, ctaTxt, (colRX0 + colRX1) * 0.5f, (btnY0 + bodyBot) * 0.5f + 9f,
                bp, CyberStyle.CYAN, CyberStyle.CYAN, 11f, 4.5f, 130, 175);

        // 4. Footer Telemetry Strip
        Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);
        fp.setTypeface(CyberStyle.fontMedium(ctx));
        fp.setTextSize(17.5f);
        fp.setLetterSpacing(0.06f);
        fp.setColor(CyberStyle.MUTED);
        String qLbl = "DAILY QUOTA // ";
        c.drawText(qLbl, 30f, footY, fp);
        float qx = 30f + fp.measureText(qLbl);

        fp.setTypeface(CyberStyle.fontBold(ctx));
        String qVal = String.format(Locale.US, "%,d / %,d", hasData ? steps : 0L, DAILY_GOAL);
        CyberStyle.drawNeonText(c, qVal, qx, footY, fp,
                statusCol, statusCol, 9f, 3.5f, 110, 145);
        qx += fp.measureText(qVal) + 16f;

        CyberStyle.drawGlowingSegmentedBar(c, qx, footY - 12f, 118f, 11f, 10, frac,
                statusCol, 0x44233248);

        float rightEnd = W - 28f;
        CyberStyle.drawHazardStripes(c, rightEnd - 70f, footY - 11f, rightEnd, footY - 1f, CyberStyle.RED, 6.5f);
        fp.setTypeface(CyberStyle.fontMedium(ctx));
        fp.setTextSize(16.5f);
        fp.setTextAlign(Paint.Align.RIGHT);
        fp.setColor(0xFF9EB0C8);
        c.drawText(hasData ? "TAP TO SYNC TELEMETRY" : "TAP TO RETRY", rightEnd - 82f, footY, fp);

        return bmp;
    }

    // =========================================================================
    // SQUARE 2x2 MODE — Compact MK.II Armored Pedometer HUD (Zero Clipping)
    // =========================================================================
    private static Bitmap renderSquare(Context ctx, int W, int H, String title, String subtitle,
                                       long steps, boolean hasData) {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        CyberStyle.drawHudPanelMk2(c, W, H, 5.5f, 20f);

        float frac = hasData ? Math.min(1f, steps / (float) DAILY_GOAL) : 0f;
        int pct = Math.round(frac * 100f);
        boolean goalMet = hasData && steps >= DAILY_GOAL;
        int accentCol = !hasData ? CyberStyle.RED : CyberStyle.CYAN;

        // 1. Clean Kiroshi Header (well inside asymmetric 45° chamfer)
        Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG);
        float hdrBase = 54f;
        float hdrDiv  = 68f;
        float rightCursor = W - 32f;
        float dotY = hdrBase - 8f;
        CyberStyle.drawGlowDot(c, rightCursor - 5f, dotY, 5f, accentCol, 10f);
        rightCursor -= 22f;
        CyberStyle.drawHazardStripes(c, rightCursor - 52f, dotY - 5f, rightCursor, dotY + 5f,
                CyberStyle.quietStripeColor(), 6.5f);
        rightCursor -= 64f;

        hp.setTypeface(CyberStyle.fontBold(ctx));
        hp.setTextSize(23.5f);
        hp.setLetterSpacing(0.06f);
        float maxTitleW = Math.max(120f, rightCursor - 44f);
        String outTitle = title == null ? "" : title;
        if (hp.measureText(outTitle) > maxTitleW) {
            while (outTitle.length() > 1 && hp.measureText(outTitle + "…") > maxTitleW) {
                outTitle = outTitle.substring(0, outTitle.length() - 1);
            }
            outTitle = outTitle + "…";
        }
        CyberStyle.drawNeonText(c, outTitle, 44f, hdrBase, hp,
                CyberStyle.CYAN, CyberStyle.CYAN, 10f, 4.5f, 125, 165);

        Paint div = new Paint();
        div.setColor(0x5550949D);
        c.drawRect(30f, hdrDiv, W - 30f, hdrDiv + 1.6f, div);

        // Dynamic vertical layout so 2x2 scales cleanly across any launcher height
        float contentTop = hdrDiv + 10f;
        float footY      = H - 28f;
        float availH     = (footY - 24f) - contentTop;

        float heroH  = availH * 0.44f;
        float barH   = availH * 0.16f;
        float cardH  = availH * 0.30f;
        float vGap   = (availH - heroH - barH - cardH) / 2f;

        float heroCy = contentTop + heroH * 0.5f;
        float barY0  = contentTop + heroH + vGap;
        float cardY0 = barY0 + barH + vGap;

        // 2. HERO ROW: Giant Glowing Steps (Left) + Multi-Ring Circular Gauge (Right)
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(19f);
        p.setLetterSpacing(0.08f);
        p.setColor(CyberStyle.MUTED);
        c.drawText(subtitle, 28f, heroCy - 46f, p);

        float ringR  = Math.min(72f, heroH * 0.42f);
        float ringCx = W - 28f - ringR - 14f;
        float maxCountW = (ringCx - ringR - 22f) - 28f;

        String count = hasData ? String.format(Locale.US, "%,d", steps) : "----";
        p.setTypeface(CyberStyle.fontBold(ctx));
        float countSize = count.length() >= 6 ? 72f : (count.length() >= 5 ? 84f : 96f);
        p.setTextSize(countSize);
        while (p.measureText(count) > maxCountW && countSize > 48f) {
            countSize -= 2f;
            p.setTextSize(countSize);
        }
        CyberStyle.drawNeonText(c, count, 28f, heroCy + 26f, p,
                hasData ? 0xFFFFFFFF : CyberStyle.MUTED,
                accentCol, 16f, 6.5f, 140, 190);

        String badgeTxt = !hasData ? "SENSOR OFFLINE" : (goalMet ? "QUOTA REACHED" : (pct + "% OF GOAL"));
        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(20f);
        p.setLetterSpacing(0.06f);
        CyberStyle.drawNeonText(c, badgeTxt, 28f, heroCy + 60f, p,
                accentCol, accentCol, 10f, 4f, 115, 155);

        // Strictly circular MK.II tactical multi-ring on right
        CyberStyle.drawTacticalMultiRing(c, ringCx, heroCy, ringR, frac, accentCol, hasData);
        drawSquareGaugeInner(ctx, c, ringCx, heroCy, ringR, pct, hasData, accentCol);

        // 3. DAILY QUOTA GLOWING SEGMENTED BAR
        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(18.5f);
        p.setLetterSpacing(0.07f);
        p.setColor(CyberStyle.MUTED);
        c.drawText("DAILY QUOTA", 28f, barY0 + 18f, p);

        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextAlign(Paint.Align.RIGHT);
        String qStr = String.format(Locale.US, "%,d / %,d", hasData ? steps : 0L, DAILY_GOAL);
        CyberStyle.drawNeonText(c, qStr, W - 28f, barY0 + 18f, p,
                CyberStyle.TEXT, accentCol, 9f, 3.5f, 95, 130);
        p.setTextAlign(Paint.Align.LEFT);

        CyberStyle.drawGlowingSegmentedBar(c, 28f, barY0 + 30f, W - 56f, 18f, 16, frac,
                hasData ? CyberStyle.CYAN : CyberStyle.CONTROL, 0x44233248);

        // 4. RECESSED DISTANCE & BURN MK.II CARDS
        double meters = hasData ? (steps * 0.76) : 0.0;
        String distStr = !hasData ? "-- KM"
                : (steps == 0L ? "0.0 KM"
                : (meters >= 1000.0 ? String.format(Locale.US, "%.2f KM", meters / 1000.0)
                : (Math.round(meters) + " M")));
        long kcal = hasData ? Math.round(steps * 0.04) : 0L;
        String kcalStr = !hasData ? "-- KCAL" : (kcal + " KCAL");

        float halfGap = 12f;
        float midX = W * 0.5f;
        drawSquareMetricCard(ctx, c, 28f, cardY0, midX - halfGap * 0.5f, cardY0 + cardH,
                "DISTANCE", distStr, "DAILY RANGE", 0xFFFFFFFF, CyberStyle.CYAN);
        drawSquareMetricCard(ctx, c, midX + halfGap * 0.5f, cardY0, W - 28f, cardY0 + cardH,
                "BURN", kcalStr, "CALORIC METRIC", CyberStyle.RED, CyberStyle.RED);

        // 5. FOOTER
        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(17.5f);
        p.setLetterSpacing(0.06f);
        p.setColor(CyberStyle.MUTED);
        c.drawText(hasData ? "TAP TO RESCAN" : "TAP TO RETRY", 28f, footY, p);

        p.setTextAlign(Paint.Align.RIGHT);
        p.setTypeface(CyberStyle.fontBold(ctx));
        String rightLbl = hasData ? (goalMet ? "STATUS: MAX" : "SYNC: LIVE") : "CHECK ACCESS";
        CyberStyle.drawNeonText(c, rightLbl, W - 28f, footY, p,
                accentCol, accentCol, 9f, 3.5f, 105, 140);

        return bmp;
    }

    private static void drawWideHeader(Context ctx, Canvas c, int W, float baselineY, float dividerY,
                                       String title, String statusText, int statusCol) {
        Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG);
        hp.setTypeface(CyberStyle.fontBold(ctx));
        hp.setLetterSpacing(0.06f);

        float rightCursor = W - 28f;
        float midY = baselineY - 8f;

        hp.setTextAlign(Paint.Align.RIGHT);
        hp.setTextSize(20f);
        CyberStyle.drawNeonText(c, statusText, rightCursor, baselineY, hp,
                statusCol, statusCol, 9f, 4f, 110, 145);
        rightCursor -= hp.measureText(statusText) + 12f;

        CyberStyle.drawGlowDot(c, rightCursor - 5.5f, midY, 5.5f, statusCol, 11f);
        rightCursor -= 24f;

        CyberStyle.drawHazardStripes(c, rightCursor - 82f, midY - 6f, rightCursor, midY + 6f,
                CyberStyle.RED, 7.5f);
        rightCursor -= 96f;

        hp.setTextAlign(Paint.Align.LEFT);
        hp.setTextSize(27f);
        String out = title == null ? "" : title;
        float maxW = Math.max(180f, rightCursor - 30f);
        if (hp.measureText(out) > maxW) {
            while (out.length() > 1 && hp.measureText(out + "…") > maxW) {
                out = out.substring(0, out.length() - 1);
            }
            out = out + "…";
        }
        CyberStyle.drawNeonText(c, out, 30f, baselineY, hp,
                CyberStyle.CYAN, CyberStyle.CYAN, 11f, 5f, 130, 170);

        Paint div = new Paint();
        div.setColor(0x665EF6FF);
        c.drawRect(26f, dividerY, W - 26f, dividerY + 1.8f, div);
    }

    /** Inner details of Picture 10's wide circular gauge: red inner graduated ticks, top notch, chevrons, neon count & target. */
    private static void drawPedometerGaugeInner(Context ctx, Canvas c, float cx, float cy, float r,
                                                long steps, int pct, boolean hasData, boolean goalMet) {
        // Signature crimson inner graduated dial ring (Picture 10)
        float innerR = r - 24f;
        Paint redRing = new Paint(Paint.ANTI_ALIAS_FLAG);
        redRing.setStyle(Paint.Style.STROKE);
        redRing.setStrokeWidth(1.6f);
        redRing.setColor(0x88EC6458);
        c.drawCircle(cx, cy, innerR, redRing);

        Paint rTick = new Paint(Paint.ANTI_ALIAS_FLAG);
        rTick.setStrokeWidth(1.4f);
        for (int i = 0; i < 48; i++) {
            double rad = Math.toRadians(i * 7.5 - 90.0);
            float t0 = innerR - (i % 4 == 0 ? 9f : 5f);
            rTick.setColor(i % 4 == 0 ? 0xCCEC6458 : 0x66EC6458);
            c.drawLine(cx + (float) Math.cos(rad) * t0, cy + (float) Math.sin(rad) * t0,
                    cx + (float) Math.cos(rad) * innerR, cy + (float) Math.sin(rad) * innerR, rTick);
        }

        // Bright 12-o'clock cyan index notch
        Paint notch = new Paint(Paint.ANTI_ALIAS_FLAG);
        notch.setColor(CyberStyle.CYAN);
        Path np = new Path();
        np.moveTo(cx - 5.5f, cy - r - 6f);
        np.lineTo(cx + 5.5f, cy - r - 6f);
        np.lineTo(cx + 5.5f, cy - r + 10f);
        np.lineTo(cx, cy - r + 16f);
        np.lineTo(cx - 5.5f, cy - r + 10f);
        np.close();
        c.drawPath(np, notch);

        // Double upward kinetic chevrons above step count
        drawKineticChevrons(c, cx, cy - r * 0.44f, r * 0.11f, hasData ? CyberStyle.CYAN : CyberStyle.RED);

        // Giant glowing step count in center
        String countStr = hasData ? String.format(Locale.US, "%,d", steps) : "--";
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTypeface(CyberStyle.fontBold(ctx));
        float maxCountW = innerR * 1.48f;
        float sz = countStr.length() <= 2 ? r * 0.62f : (countStr.length() <= 4 ? r * 0.46f : r * 0.36f);
        tp.setTextSize(sz);
        while (tp.measureText(countStr) > maxCountW && sz > 24f) {
            sz -= 2f;
            tp.setTextSize(sz);
        }
        CyberStyle.drawNeonText(c, countStr, cx, cy + sz * 0.24f, tp,
                hasData ? 0xFFFFFFFF : CyberStyle.MUTED,
                hasData ? CyberStyle.CYAN : CyberStyle.RED,
                16f, 6.5f, 145, 195);

        // Glowing % OF GOAL below count
        tp.setTypeface(CyberStyle.fontBold(ctx));
        tp.setTextSize(Math.max(16f, r * 0.165f));
        tp.setLetterSpacing(0.05f);
        String pctLbl = !hasData ? "OFFLINE" : (goalMet ? "QUOTA MET" : (pct + "% OF GOAL"));
        int pCol = hasData ? CyberStyle.CYAN : CyberStyle.RED;
        CyberStyle.drawNeonText(c, pctLbl, cx, cy + r * 0.44f, tp,
                pCol, pCol, 9f, 3.5f, 115, 155);

        // Subtle target readout
        tp.setTypeface(CyberStyle.fontMedium(ctx));
        tp.setTextSize(Math.max(13f, r * 0.125f));
        tp.setLetterSpacing(0.05f);
        tp.setColor(0xFF8EA4BE);
        c.drawText(String.format(Locale.US, "%,d TARGET", DAILY_GOAL), cx, cy + r * 0.60f, tp);
    }

    private static void drawSquareGaugeInner(Context ctx, Canvas c, float cx, float cy, float r,
                                             int pct, boolean hasData, int accentCol) {
        drawKineticChevrons(c, cx, cy - r * 0.26f, Math.max(7f, r * 0.15f), accentCol);

        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTypeface(CyberStyle.fontBold(ctx));
        tp.setTextSize(Math.max(22f, r * 0.38f));
        CyberStyle.drawNeonText(c, hasData ? (pct + "%") : "--", cx, cy + r * 0.34f, tp,
                hasData ? 0xFFFFFFFF : CyberStyle.MUTED, accentCol, 10f, 4f, 120, 165);
    }

    private static void drawKineticChevrons(Canvas c, float cx, float cy, float sz, int col) {
        Paint ic = new Paint(Paint.ANTI_ALIAS_FLAG);
        ic.setStyle(Paint.Style.STROKE);
        ic.setStrokeWidth(2.6f);
        ic.setStrokeCap(Paint.Cap.SQUARE);
        ic.setStrokeJoin(Paint.Join.MITER);

        Path ch1 = new Path();
        ch1.moveTo(cx - sz, cy + sz * 0.2f);
        ch1.lineTo(cx, cy - sz * 0.7f);
        ch1.lineTo(cx + sz, cy + sz * 0.2f);
        CyberStyle.drawGlowPath(c, ch1, col, 2.5f, 5f, 155);

        Path ch2 = new Path();
        ch2.moveTo(cx - sz * 0.68f, cy + sz * 0.85f);
        ch2.lineTo(cx, cy + sz * 0.18f);
        ch2.lineTo(cx + sz * 0.68f, cy + sz * 0.85f);
        ic.setColor((col & 0x00FFFFFF) | 0xAA000000);
        c.drawPath(ch2, ic);
    }

    private static void drawWideMetricCard(Context ctx, Canvas c,
                                           float x0, float y0, float x1, float y1,
                                           String label, String numStr, String unitStr, String subLabel,
                                           int numCol, int unitCol, int accentCol, boolean isDistance) {
        float h = y1 - y0;
        Path card = CyberStyle.chamferPath(x0, y0, x1, y1, 10f);

        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setShader(new LinearGradient(x0, y0, x0, y1, 0xE60B1525, 0xEC060B15, Shader.TileMode.CLAMP));
        c.drawPath(card, bg);

        Paint st = new Paint(Paint.ANTI_ALIAS_FLAG);
        st.setStyle(Paint.Style.STROKE);
        st.setStrokeWidth(1.6f);
        st.setColor((accentCol & 0x00FFFFFF) | 0x66000000);
        c.drawPath(card, st);

        // Glowing vertical left accent rail
        Paint railGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        railGlow.setColor((accentCol & 0x00FFFFFF) | 0x88000000);
        railGlow.setMaskFilter(new BlurMaskFilter(5f, BlurMaskFilter.Blur.NORMAL));
        Paint railCore = new Paint(Paint.ANTI_ALIAS_FLAG);
        railCore.setColor(accentCol);
        c.drawRect(x0 - 1f, y0 + 16f, x0 + 5.5f, y1 - 16f, railGlow);
        c.drawRect(x0, y0 + 16f, x0 + 4.5f, y1 - 16f, railCore);

        // Subtle bottom-right corner micro-triangle accent (Picture 10)
        Path tri = new Path();
        tri.moveTo(x1 - 14f, y1 - 4f);
        tri.lineTo(x1 - 4f, y1 - 4f);
        tri.lineTo(x1 - 4f, y1 - 14f);
        tri.close();
        c.drawPath(tri, railCore);

        // Top-right tactical mini icon (stride runner or flame)
        if (isDistance) {
            drawMiniStrideIcon(c, x1 - 30f, y0 + 28f, accentCol);
        } else {
            drawMiniFlameIcon(c, x1 - 28f, y0 + 28f, accentCol);
        }

        // Label
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(CyberStyle.fontMedium(ctx));
        tp.setTextSize(18f);
        tp.setLetterSpacing(0.07f);
        tp.setColor(CyberStyle.MUTED);
        c.drawText(label, x0 + 18f, y0 + 30f, tp);

        // Hero numeric value + unit (both neon glow!)
        tp.setTypeface(CyberStyle.fontBold(ctx));
        float numSz = Math.min(48f, h * 0.37f);
        tp.setTextSize(numSz);
        float maxW = (x1 - x0) - 34f;
        Paint unitP = new Paint(Paint.ANTI_ALIAS_FLAG);
        unitP.setTypeface(CyberStyle.fontBold(ctx));
        float unitSz = numSz * 0.56f;
        unitP.setTextSize(unitSz);
        while (tp.measureText(numStr) + 8f + unitP.measureText(unitStr) > maxW && numSz > 26f) {
            numSz -= 2f;
            unitSz = numSz * 0.56f;
            tp.setTextSize(numSz);
            unitP.setTextSize(unitSz);
        }

        float valY = y0 + h * 0.67f;
        CyberStyle.drawNeonText(c, numStr, x0 + 18f, valY, tp,
                numCol, accentCol, 13f, 5f, 130, 175);
        float unitX = x0 + 18f + tp.measureText(numStr) + 8f;
        CyberStyle.drawNeonText(c, unitStr, unitX, valY, unitP,
                unitCol, accentCol, 10f, 4f, 115, 155);

        // Sub-caption
        tp.setTypeface(CyberStyle.fontMedium(ctx));
        tp.setTextSize(14.5f);
        tp.setLetterSpacing(0.07f);
        tp.setColor(0xFF7D90A8);
        c.drawText(subLabel, x0 + 18f, y1 - 14f, tp);
    }

    private static void drawSquareMetricCard(Context ctx, Canvas c,
                                             float x0, float y0, float x1, float y1,
                                             String label, String value, String sub,
                                             int valCol, int accentCol) {
        Path card = CyberStyle.chamferPath(x0, y0, x1, y1, 9f);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setShader(new LinearGradient(x0, y0, x0, y1, 0xE60B1525, 0xEC060B15, Shader.TileMode.CLAMP));
        c.drawPath(card, bg);

        Paint st = new Paint(Paint.ANTI_ALIAS_FLAG);
        st.setStyle(Paint.Style.STROKE);
        st.setStrokeWidth(1.6f);
        st.setColor((accentCol & 0x00FFFFFF) | 0x77000000);
        c.drawPath(card, st);

        Paint railGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        railGlow.setColor((accentCol & 0x00FFFFFF) | 0x88000000);
        railGlow.setMaskFilter(new BlurMaskFilter(4.5f, BlurMaskFilter.Blur.NORMAL));
        Paint railCore = new Paint(Paint.ANTI_ALIAS_FLAG);
        railCore.setColor(accentCol);
        c.drawRect(x0 - 1f, y0 + 12f, x0 + 5f, y1 - 12f, railGlow);
        c.drawRect(x0, y0 + 12f, x0 + 4f, y1 - 12f, railCore);

        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(CyberStyle.fontMedium(ctx));
        tp.setTextSize(17.5f);
        tp.setLetterSpacing(0.07f);
        tp.setColor(CyberStyle.MUTED);
        c.drawText(label, x0 + 16f, y0 + 27f, tp);

        tp.setTypeface(CyberStyle.fontBold(ctx));
        float sz = 32f;
        tp.setTextSize(sz);
        float maxW = (x1 - x0) - 24f;
        while (tp.measureText(value) > maxW && sz > 20f) {
            sz -= 1f;
            tp.setTextSize(sz);
        }
        CyberStyle.drawNeonText(c, value, x0 + 16f, y0 + (y1 - y0) * 0.69f, tp,
                valCol, accentCol, 10f, 4f, 115, 160);

        if (y1 - y0 >= 84f) {
            tp.setTypeface(CyberStyle.fontMedium(ctx));
            tp.setTextSize(13f);
            tp.setLetterSpacing(0.06f);
            tp.setColor(0xFF7D90A8);
            c.drawText(sub, x0 + 16f, y1 - 10f, tp);
        }
    }

    /** Right-column 24h hourly step index telemetry graph (Picture 10). */
    private static void drawActivity24hGraph(Context ctx, Canvas c,
                                             float x0, float y0, float x1, float y1,
                                             long[] hourly, boolean hasData) {
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(CyberStyle.fontBold(ctx));
        tp.setTextSize(22f);
        tp.setLetterSpacing(0.06f);
        CyberStyle.drawNeonText(c, "ACTIVITY // 24H", x0, y0 + 22f, tp,
                CyberStyle.CYAN, CyberStyle.CYAN, 10f, 4f, 115, 155);

        tp.setTypeface(CyberStyle.fontMedium(ctx));
        tp.setTextSize(15f);
        tp.setLetterSpacing(0.07f);
        tp.setColor(0xFF8EA4BE);
        c.drawText("HOURLY STEP INDEX", x0, y0 + 42f, tp);

        float plotTop = y0 + 54f;
        float plotBot = y1 - 24f;
        float plotH   = Math.max(60f, plotBot - plotTop);
        float plotW   = x1 - x0;

        // 24 vertical telemetry column tracks
        int cols = 24;
        float gap = 3.2f;
        float bw = (plotW - gap * (cols - 1)) / cols;

        long maxBin = 250L;
        if (hasData && hourly != null) {
            for (int i = 0; i < Math.min(24, hourly.length); i++) {
                if (hourly[i] > maxBin) maxBin = hourly[i];
            }
        }

        Paint slotP = new Paint(Paint.ANTI_ALIAS_FLAG);
        slotP.setColor(0x3828405A);
        for (int i = 0; i < cols; i++) {
            float bx = x0 + i * (bw + gap);
            c.drawRect(bx, plotTop, bx + bw, plotBot, slotP);
        }

        // Subtle horizontal dashed grid lines (25%, 50%, 75%)
        Paint gridP = new Paint(Paint.ANTI_ALIAS_FLAG);
        gridP.setStrokeWidth(1.2f);
        for (int g = 1; g <= 3; g++) {
            float gy = plotTop + plotH * (g * 0.25f);
            gridP.setColor(g == 2 ? 0x554E6E90 : 0x33385270);
            for (float dx = x0; dx < x1 - 3f; dx += 8f) {
                c.drawLine(dx, gy, Math.min(x1, dx + 4.5f), gy, gridP);
            }
        }

        // Illuminated cyan step bars for any active hours
        if (hasData && hourly != null) {
            Paint barGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
            barGlow.setColor(0x775EF6FF);
            barGlow.setMaskFilter(new BlurMaskFilter(5f, BlurMaskFilter.Blur.NORMAL));
            Paint barCore = new Paint(Paint.ANTI_ALIAS_FLAG);
            Paint capP = new Paint(Paint.ANTI_ALIAS_FLAG);
            capP.setColor(0xFFE0FCFF);

            int curHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
            for (int i = 0; i < Math.min(24, hourly.length); i++) {
                long v = hourly[i];
                if (v <= 0L) continue;
                float bx = x0 + i * (bw + gap);
                float bh = Math.max(8f, (v / (float) maxBin) * (plotH - 6f));
                float by = plotBot - bh;
                c.drawRect(bx, by, bx + bw, plotBot, barGlow);
                barCore.setShader(new LinearGradient(bx, by, bx, plotBot,
                        i == curHour ? 0xFF66F7FF : CyberStyle.CYAN, 0xFF0A4A66, Shader.TileMode.CLAMP));
                c.drawRect(bx, by, bx + bw, plotBot, barCore);
                c.drawRect(bx, by, bx + bw, Math.min(plotBot, by + 3f), capP);
            }
        }

        // Crisp glowing baseline
        CyberStyle.drawGlowLine(c, x0, plotBot, x1, plotBot, 0xCC5CEBFF, 1.8f, 4f, 110);

        // X-axis hour ticks (00h, 06h, 12h, 18h, 24h)
        tp.setTypeface(CyberStyle.fontMedium(ctx));
        tp.setTextSize(14.5f);
        tp.setLetterSpacing(0.04f);
        tp.setColor(0xFF8EA4BE);
        String[] labels = new String[]{"00h", "06h", "12h", "18h", "24h"};
        for (int i = 0; i < labels.length; i++) {
            float fracX = i / 4f;
            float lx = x0 + plotW * fracX;
            if (i == 0) tp.setTextAlign(Paint.Align.LEFT);
            else if (i == labels.length - 1) tp.setTextAlign(Paint.Align.RIGHT);
            else tp.setTextAlign(Paint.Align.CENTER);
            c.drawText(labels[i], lx, plotBot + 20f, tp);
        }
        tp.setTextAlign(Paint.Align.LEFT);
    }

    private static void drawMiniStrideIcon(Canvas c, float cx, float cy, int col) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.4f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(col);

        // Speed motion lines
        c.drawLine(cx - 24f, cy - 4f, cx - 14f, cy - 4f, p);
        c.drawLine(cx - 20f, cy + 2f, cx - 12f, cy + 2f, p);
        // Stylised cyber runner
        Paint head = new Paint(Paint.ANTI_ALIAS_FLAG);
        head.setColor(col);
        c.drawCircle(cx + 2f, cy - 9f, 3.2f, head);
        Path body = new Path();
        body.moveTo(cx - 4f, cy - 3f);
        body.lineTo(cx + 2f, cy - 3f);
        body.lineTo(cx + 8f, cy - 6f);
        body.moveTo(cx + 1f, cy - 3f);
        body.lineTo(cx - 2f, cy + 4f);
        body.lineTo(cx - 8f, cy + 9f);
        body.moveTo(cx - 2f, cy + 4f);
        body.lineTo(cx + 5f, cy + 5f);
        body.lineTo(cx + 8f, cy + 11f);
        CyberStyle.drawGlowPath(c, body, col, 2.3f, 5f, 150);
    }

    private static void drawMiniFlameIcon(Canvas c, float cx, float cy, int col) {
        Path flame = new Path();
        flame.moveTo(cx, cy - 12f);
        flame.quadTo(cx + 10f, cy - 2f, cx + 8f, cy + 6f);
        flame.quadTo(cx + 6f, cy + 12f, cx, cy + 12f);
        flame.quadTo(cx - 6f, cy + 12f, cx - 8f, cy + 6f);
        flame.quadTo(cx - 10f, cy - 2f, cx, cy - 12f);
        flame.close();
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor((col & 0x00FFFFFF) | 0x33000000);
        c.drawPath(flame, fill);
        CyberStyle.drawGlowPath(c, flame, col, 2.2f, 5.5f, 165);

        Path inner = new Path();
        inner.moveTo(cx, cy - 2f);
        inner.quadTo(cx + 4f, cy + 3f, cx, cy + 8f);
        inner.quadTo(cx - 4f, cy + 3f, cx, cy - 2f);
        inner.close();
        Paint ip = new Paint(Paint.ANTI_ALIAS_FLAG);
        ip.setColor(0xCCFF8DA3);
        c.drawPath(inner, ip);
    }
}
