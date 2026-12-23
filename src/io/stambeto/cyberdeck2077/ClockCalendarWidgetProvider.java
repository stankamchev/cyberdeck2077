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
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

/**
 * CHRONO // <CITY> — MK.II Armored Suite (Picture 06):
 * Live digital clock, 24H badge, day-progress bar, tactical crosshair calendar matrix & Prev/Next month switcher.
 */
public class ClockCalendarWidgetProvider extends AppWidgetProvider {
    static final String ACTION_CAL_PREV  = "io.stambeto.cyberdeck2077.CAL_PREV_MONTH";
    static final String ACTION_CAL_NEXT  = "io.stambeto.cyberdeck2077.CAL_NEXT_MONTH";
    static final String ACTION_CAL_TODAY = "io.stambeto.cyberdeck2077.CAL_TODAY_MONTH";
    private static final String KEY_MONTH_OFFSET = "cal_month_offset";
    private static long lastAuxTickRefreshMs = 0L;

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
        if (ACTION_CAL_PREV.equals(act)) {
            int cur = CyberStyle.prefs(ctx).getInt(KEY_MONTH_OFFSET, 0);
            CyberStyle.prefs(ctx).edit().putInt(KEY_MONTH_OFFSET, cur - 1).apply();
        } else if (ACTION_CAL_NEXT.equals(act)) {
            int cur = CyberStyle.prefs(ctx).getInt(KEY_MONTH_OFFSET, 0);
            CyberStyle.prefs(ctx).edit().putInt(KEY_MONTH_OFFSET, cur + 1).apply();
        } else if (ACTION_CAL_TODAY.equals(act) || Intent.ACTION_DATE_CHANGED.equals(act)) {
            CyberStyle.prefs(ctx).edit().putInt(KEY_MONTH_OFFSET, 0).apply();
        } else if (ClockTickScheduler.ACTION_MINUTE_TICK.equals(act)) {
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            updateAll(ctx, mgr, mgr.getAppWidgetIds(new ComponentName(ctx, ClockCalendarWidgetProvider.class)));
            AnalogWatchWidgetProvider.updateAll(ctx, mgr,
                    mgr.getAppWidgetIds(new ComponentName(ctx, AnalogWatchWidgetProvider.class)));
            OrbitalWorldWidgetProvider.updateAll(ctx, mgr,
                    mgr.getAppWidgetIds(new ComponentName(ctx, OrbitalWorldWidgetProvider.class)));
            long now = System.currentTimeMillis();
            if (now - lastAuxTickRefreshMs >= 180_000L) {
                lastAuxTickRefreshMs = now;
                AirPodsWidgetProvider.updateAll(ctx, mgr,
                        mgr.getAppWidgetIds(new ComponentName(ctx, AirPodsWidgetProvider.class)));
                NeuralLoadWidgetProvider.updateAll(ctx, mgr,
                        mgr.getAppWidgetIds(new ComponentName(ctx, NeuralLoadWidgetProvider.class)));
                TelemetryWidgetProvider.updateAll(ctx, mgr,
                        mgr.getAppWidgetIds(new ComponentName(ctx, TelemetryWidgetProvider.class)));
            }
            ClockTickScheduler.scheduleNextMinuteIfInteractive(ctx);
            return;
        } else if (!"io.stambeto.cyberdeck2077.REFRESH_ALL".equals(act)
                && !Intent.ACTION_TIME_CHANGED.equals(act)
                && !Intent.ACTION_TIMEZONE_CHANGED.equals(act)) {
            return;
        }
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, ClockCalendarWidgetProvider.class));
        updateAll(ctx, mgr, ids);
    }

    static void updateAll(Context ctx, AppWidgetManager mgr, int[] ids) {
        if (ids == null || ids.length == 0) return;
        int monthOffset = CyberStyle.prefs(ctx).getInt(KEY_MONTH_OFFSET, 0);

        Intent clockIntent = new Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS);
        clockIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (clockIntent.resolveActivity(ctx.getPackageManager()) == null) {
            clockIntent = new Intent(ctx, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        }
        try {
            Intent desk = ctx.getPackageManager().getLaunchIntentForPackage("com.google.android.deskclock");
            if (desk != null) clockIntent = desk;
        } catch (Exception ignored) { }
        PendingIntent clockPi = PendingIntent.getActivity(ctx, 101, clockIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent calIntent = null;
        try {
            calIntent = ctx.getPackageManager().getLaunchIntentForPackage("com.google.android.calendar");
        } catch (Exception ignored) { }
        if (calIntent == null) {
            Intent catCal = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR);
            if (catCal.resolveActivity(ctx.getPackageManager()) != null) {
                calIntent = catCal;
            }
        }
        if (calIntent == null) {
            calIntent = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("content://com.android.calendar/time/"));
            if (calIntent.resolveActivity(ctx.getPackageManager()) == null) {
                calIntent = new Intent(ctx, MainActivity.class);
            }
        }
        calIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent calPi = PendingIntent.getActivity(ctx, 105, calIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        PendingIntent prevPi = PendingIntent.getBroadcast(ctx, 106,
                new Intent(ctx, ClockCalendarWidgetProvider.class).setAction(ACTION_CAL_PREV),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent nextPi = PendingIntent.getBroadcast(ctx, 107,
                new Intent(ctx, ClockCalendarWidgetProvider.class).setAction(ACTION_CAL_NEXT),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent todayPi = (monthOffset != 0)
                ? PendingIntent.getBroadcast(ctx, 108,
                    new Intent(ctx, ClockCalendarWidgetProvider.class).setAction(ACTION_CAL_TODAY),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE)
                : calPi;

        for (int id : ids) {
            float[] dp = CyberStyle.resolveWidgetDp(ctx, mgr.getAppWidgetOptions(id), 350f, 165f);
            int outW = 1000;
            int outH = Math.max(430, Math.min(580, Math.round(outW * (dp[1] / Math.max(120f, dp[0])))));
            Bitmap bmp = render(ctx, monthOffset, outW, outH);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_clock);
            rv.setImageViewBitmap(R.id.img_clock_bg, bmp);
            rv.setOnClickPendingIntent(R.id.clock_left_tap, clockPi);
            rv.setOnClickPendingIntent(R.id.cal_prev_month, prevPi);
            rv.setOnClickPendingIntent(R.id.cal_today_month, todayPi);
            rv.setOnClickPendingIntent(R.id.cal_next_month, nextPi);
            rv.setOnClickPendingIntent(R.id.cal_grid_tap, calPi);
            mgr.updateAppWidget(id, rv);
        }
        ClockTickScheduler.scheduleNextMinuteIfInteractive(ctx);
    }

    static Bitmap render(Context ctx) {
        return render(ctx, CyberStyle.prefs(ctx).getInt(KEY_MONTH_OFFSET, 0));
    }

    static Bitmap render(Context ctx, int monthOffset) {
        return render(ctx, monthOffset, 1000, 470);
    }

    // =========================================================================
    // PICTURE 06: CHRONO // <CITY> — MK.II ARMORED TEMPORAL HUD
    // =========================================================================
    static Bitmap render(Context ctx, int monthOffset, int W, int H) {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        // 1. MK.II Armored Obsidian Chassis
        CyberStyle.drawHudPanelMk2(c, W, H, 5.5f, 22f);

        Calendar nowCal = Calendar.getInstance();
        String utcTag = CyberStyle.formatUtcOffset(nowCal.getTimeInMillis());

        // 2. Clean Kiroshi Header (well inside asymmetric 45° chamfer; dropped crowded top micro-label)
        drawMk2Header(ctx, c, W, 56f, 70f,
                "CHRONO // " + CyberStyle.city(ctx),
                "SYNC // " + utcTag, CyberStyle.GREEN);

        float bodyTop = 80f;
        float footY   = H - 28f;
        float bodyBot = H - 46f;

        // 3. Center Tactical Spine Divider (matching Picture 06's glowing Cyan + Crimson tech spine)
        drawCenterSpine(c, 502f, bodyTop + 4f, bodyBot - 4f);

        // =====================================================================
        // LEFT HALF: LIVE DIGITAL CLOCK + 24H/AM/PM BADGE + DATE + LIVE CHRONO BAR
        // =====================================================================
        boolean is24h = DateFormat.is24HourFormat(ctx);
        String timeStr;
        String formatBadge;
        if (is24h) {
            timeStr = new SimpleDateFormat("HH:mm", Locale.US).format(nowCal.getTime());
            formatBadge = "24H";
        } else {
            timeStr = new SimpleDateFormat("hh:mm", Locale.US).format(nowCal.getTime());
            formatBadge = nowCal.get(Calendar.HOUR_OF_DAY) >= 12 ? "PM" : "AM";
        }
        String dateStr = new SimpleDateFormat("EEE // dd MMM yyyy", Locale.US)
                .format(nowCal.getTime()).toUpperCase(Locale.US);

        Paint clkP = new Paint(Paint.ANTI_ALIAS_FLAG);
        clkP.setTypeface(CyberStyle.fontBold(ctx));
        float clkSz = 160f;
        clkP.setTextSize(clkSz);
        clkP.setLetterSpacing(0.02f);
        float maxClkW = 376f;
        while (clkP.measureText(timeStr) > maxClkW && clkSz > 120f) {
            clkSz -= 4f;
            clkP.setTextSize(clkSz);
        }
        float clkX = 32f;
        float clkBaseY = bodyTop + 132f;

        // Dual-pass luminous cyan-white neon bloom behind crisp white clock digits (Picture 06 glow)
        drawNeonText(c, timeStr, clkX, clkBaseY, clkP, CyberStyle.TEXT, CyberStyle.CYAN, 22f, 10f, 130, 155);

        // Glowing Cyan "24H" / "AM" / "PM" pill badge right beside top-right of the clock digits
        float clkRight = clkX + clkP.measureText(timeStr);
        float badgeX0 = Math.min(424f, clkRight + 12f);
        float badgeY0 = clkBaseY - clkSz * 0.68f;
        RectF badgeRect = new RectF(badgeX0, badgeY0, badgeX0 + 54f, badgeY0 + 30f);
        Paint bgGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        bgGlow.setColor(0x665EF6FF);
        bgGlow.setMaskFilter(new BlurMaskFilter(7f, BlurMaskFilter.Blur.NORMAL));
        c.drawRoundRect(badgeRect, 5f, 5f, bgGlow);
        Paint badgeFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        badgeFill.setColor(CyberStyle.CYAN);
        c.drawRoundRect(badgeRect, 5f, 5f, badgeFill);

        Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG);
        bp.setTypeface(CyberStyle.fontBold(ctx));
        bp.setTextSize(19f);
        bp.setTextAlign(Paint.Align.CENTER);
        bp.setColor(0xFF040912);
        c.drawText(formatBadge, badgeRect.centerX(), badgeRect.centerY() + 7f, bp);

        // Glowing Cyan date line + NC-STAMP micro subline
        Paint dateP = new Paint(Paint.ANTI_ALIAS_FLAG);
        dateP.setTypeface(CyberStyle.fontSemiBold(ctx));
        dateP.setTextSize(31f);
        dateP.setLetterSpacing(0.06f);
        float dateY = clkBaseY + 46f;
        drawNeonText(c, dateStr, 36f, dateY, dateP, CyberStyle.CYAN, CyberStyle.CYAN, 13f, 6f, 135, 165);

        Paint subP = new Paint(Paint.ANTI_ALIAS_FLAG);
        subP.setTypeface(CyberStyle.fontMedium(ctx));
        subP.setTextSize(14.5f);
        subP.setLetterSpacing(0.06f);
        subP.setColor(0xFF7D90A8);
        c.drawText("YEAR 2077 OFFSET // NC-STAMP", 36f, dateY + 24f, subP);

        // Bottom Live Chrono Telemetry Box (corner brackets + honest 24h day-progress bar)
        float boxX0 = 32f, boxX1 = 476f;
        float boxY1 = bodyBot - 4f;
        float boxY0 = boxY1 - 72f;
        drawSubtleCorners(c, boxX0, boxY0, boxX1, boxY1, 11f);

        Paint secP = new Paint(Paint.ANTI_ALIAS_FLAG);
        secP.setTypeface(CyberStyle.fontSemiBold(ctx));
        secP.setTextSize(22f);
        secP.setLetterSpacing(0.06f);
        drawNeonText(c, "SECTOR // 01   LIVE CHRONO", boxX0 + 10f, boxY0 + 30f, secP,
                CyberStyle.TEXT, CyberStyle.CYAN, 9f, 4f, 95, 115);

        Paint latP = new Paint(Paint.ANTI_ALIAS_FLAG);
        latP.setTypeface(CyberStyle.fontMedium(ctx));
        latP.setTextSize(11.5f);
        latP.setLetterSpacing(0.05f);
        latP.setTextAlign(Paint.Align.RIGHT);
        latP.setColor(0xFF7D90A8);
        c.drawText("SYNC: LIVE", boxX1 - 10f, boxY0 + 17f, latP);
        c.drawText("STABLE CLOCK_GEN", boxX1 - 10f, boxY0 + 31f, latP);

        // Real 24h day progress fraction (0.0 at midnight -> 1.0 at 23:59)
        float dayFrac = (nowCal.get(Calendar.HOUR_OF_DAY) * 60f + nowCal.get(Calendar.MINUTE)) / 1440f;
        dayFrac = Math.max(0.06f, Math.min(1f, dayFrac));
        drawMk2DayProgressBar(c, boxX0 + 10f, boxY0 + 44f, (boxX1 - boxX0) - 20f, 16f, 16, dayFrac);

        // =====================================================================
        // RIGHT HALF: INTERACTIVE PREV/NEXT MONTH + TACTICAL CROSSHAIR MATRIX
        // =====================================================================
        float calX0 = 524f, calX1 = W - 28f;
        drawSubtleCorners(c, calX0, bodyTop + 2f, calX1, bodyBot - 4f, 12f);

        Calendar displayCal = (Calendar) nowCal.clone();
        displayCal.set(Calendar.DAY_OF_MONTH, 1);
        displayCal.add(Calendar.MONTH, monthOffset);
        boolean isCurrentMonth = (displayCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR)
                && displayCal.get(Calendar.MONTH) == nowCal.get(Calendar.MONTH));
        int today = nowCal.get(Calendar.DAY_OF_MONTH);
        int maxDay = displayCal.getActualMaximum(Calendar.DAY_OF_MONTH);
        String monthLabel = new SimpleDateFormat("MMM // yyyy", Locale.US)
                .format(displayCal.getTime()).toUpperCase(Locale.US);

        // Prev (<) and Next (>) glowing chamfered buttons
        float btnY0 = bodyTop + 8f, btnY1 = bodyTop + 44f;
        drawMonthArrowMk2(c, calX0 + 12f, btnY0, calX0 + 50f, btnY1, true);
        drawMonthArrowMk2(c, calX1 - 50f, btnY0, calX1 - 12f, btnY1, false);

        // Month title with neon bloom + glowing cyan underline accent
        float calCx = (calX0 + calX1) * 0.5f;
        Paint mTitle = new Paint(Paint.ANTI_ALIAS_FLAG);
        mTitle.setTypeface(CyberStyle.fontBold(ctx));
        mTitle.setTextSize(31f);
        mTitle.setTextAlign(Paint.Align.CENTER);
        mTitle.setLetterSpacing(0.08f);
        drawNeonText(c, monthLabel, calCx, btnY1 - 6f, mTitle,
                isCurrentMonth ? CyberStyle.TEXT : CyberStyle.CYAN, CyberStyle.CYAN, 11f, 5f, 115, 145);

        Paint mGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        mGlow.setShader(new LinearGradient(calCx - 110f, 0, calCx + 110f, 0,
                new int[]{0x005EF6FF, 0xCC5EF6FF, 0x005EF6FF},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(calCx - 110f, btnY1 + 5f, calCx + 110f, btnY1 + 7.5f, mGlow);

        // Weekday headers (M T W T F S S)
        float gridX0 = calX0 + 14f, gridX1 = calX1 - 14f;
        float gridW = gridX1 - gridX0;
        float colW = gridW / 7f;

        String[] days = {"M", "T", "W", "T", "F", "S", "S"};
        Paint hdr = new Paint(Paint.ANTI_ALIAS_FLAG);
        hdr.setTypeface(CyberStyle.fontSemiBold(ctx));
        hdr.setTextSize(20f);
        hdr.setTextAlign(Paint.Align.CENTER);
        hdr.setColor(0xFF8FA4BE);
        float hdrY = btnY1 + 31f;
        for (int i = 0; i < 7; i++) {
            c.drawText(days[i], gridX0 + colW * (i + 0.5f), hdrY, hdr);
        }

        // First day offset (Mon = 0 .. Sun = 6)
        int dow = displayCal.get(Calendar.DAY_OF_WEEK);
        int offset = (dow == Calendar.SUNDAY) ? 6 : (dow - 2);
        int totalCells = offset + maxDay;
        int numRows = Math.max(5, (totalCells + 6) / 7);

        float gridTop = hdrY + 12f;
        float gridBot = bodyBot - 12f;
        float rowH = (gridBot - gridTop) / numRows;

        // Tactical Crosshair Matrix Gridlines + '+' intersections (Picture 06 signature!)
        Paint gLine = new Paint(Paint.ANTI_ALIAS_FLAG);
        gLine.setColor(0x705B86B4);
        gLine.setStrokeWidth(1.5f);
        for (int r = 0; r <= numRows; r++) {
            float gy = gridTop + r * rowH;
            c.drawLine(gridX0, gy, gridX1, gy, gLine);
        }
        for (int col = 0; col <= 7; col++) {
            float gx = gridX0 + col * colW;
            c.drawLine(gx, gridTop, gx, gridBot, gLine);
        }
        Paint cross = new Paint(Paint.ANTI_ALIAS_FLAG);
        cross.setColor(0xCC5CE1FF);
        cross.setStrokeWidth(1.8f);
        for (int r = 0; r <= numRows; r++) {
            float gy = gridTop + r * rowH;
            for (int col = 0; col <= 7; col++) {
                float gx = gridX0 + col * colW;
                c.drawLine(gx - 4.5f, gy, gx + 4.5f, gy, cross);
                c.drawLine(gx, gy - 4.5f, gx, gy + 4.5f, cross);
            }
        }

        // Calendar Day Numbers + Glowing Chamfered Today Highlight
        Paint dayP = new Paint(Paint.ANTI_ALIAS_FLAG);
        dayP.setTypeface(CyberStyle.fontSemiBold(ctx));
        float daySz = numRows >= 6 ? 24f : 27f;
        dayP.setTextSize(daySz);
        dayP.setTextAlign(Paint.Align.CENTER);

        int row = 0, col = offset;
        for (int d = 1; d <= maxDay; d++) {
            float cellCx = gridX0 + colW * (col + 0.5f);
            float cellCy = gridTop + rowH * (row + 0.5f);
            float textY  = cellCy + daySz * 0.34f;

            if (isCurrentMonth && d == today) {
                float bw = Math.min(colW - 8f, 48f);
                float bh = Math.min(rowH - 6f, 40f);
                Path box = CyberStyle.chamferPath(
                        cellCx - bw * 0.5f, cellCy - bh * 0.5f,
                        cellCx + bw * 0.5f, cellCy + bh * 0.5f, 7f);
                Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
                fill.setColor(0x555EF6FF);
                c.drawPath(box, fill);
                CyberStyle.drawGlowPath(c, box, CyberStyle.CYAN, 2.4f, 8f, 195);
                dayP.setTypeface(CyberStyle.fontBold(ctx));
                drawNeonText(c, String.valueOf(d), cellCx, textY, dayP,
                        CyberStyle.TEXT, CyberStyle.CYAN, 9f, 4f, 130, 170);
                dayP.setTypeface(CyberStyle.fontSemiBold(ctx));
            } else {
                drawNeonText(c, String.valueOf(d), cellCx, textY, dayP,
                        col >= 5 ? 0xFFC2D4E6 : CyberStyle.TEXT, CyberStyle.CYAN, 7f, 0f, 75, 0);
            }
            col++;
            if (col == 7) { col = 0; row++; }
        }

        // =====================================================================
        // FOOTER STRIP
        // =====================================================================
        Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);
        fp.setTypeface(CyberStyle.fontMedium(ctx));
        fp.setTextSize(13f);
        fp.setLetterSpacing(0.06f);
        fp.setColor(0xFF7D90A8);
        fp.setTypeface(CyberStyle.fontMono(ctx));
        fp.setTextSize(13.5f);
        fp.setColor(0xFF6E8899);
        c.drawText("CHRONO // TIME_NET v2.14", 34f, footY, fp);

        float rightEnd = W - 54f;
        CyberStyle.drawHazardStripes(c, rightEnd - 52f, footY - 9f, rightEnd, footY - 1.5f,
                CyberStyle.quietStripeColor(), 5.5f);

        return bmp;
    }

    private static String formatUtcOffset(long nowMs) {
        int offMin = TimeZone.getDefault().getOffset(nowMs) / 60000;
        String sign = offMin >= 0 ? "+" : "-";
        int absMin = Math.abs(offMin);
        int h = absMin / 60;
        int m = absMin % 60;
        if (m == 0) return String.format(Locale.US, "UTC%s%02d", sign, h);
        return String.format(Locale.US, "UTC%s%02d:%02d", sign, h, m);
    }

    private static void drawMk2Header(Context ctx, Canvas c, int w, float baselineY, float dividerY,
                                      String title, String statusText, int statusCol) {
        Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG);
        hp.setTypeface(CyberStyle.fontBold(ctx));
        hp.setLetterSpacing(0.06f);

        float rightCursor = w - 34f;
        float midY = baselineY - 8f;

        hp.setTextAlign(Paint.Align.RIGHT);
        hp.setTypeface(CyberStyle.fontMono(ctx));
        hp.setTextSize(18f);
        hp.setColor(statusCol);
        c.drawText(statusText, rightCursor, baselineY, hp);
        rightCursor -= hp.measureText(statusText) + 12f;

        CyberStyle.drawGlowDot(c, rightCursor - 5f, midY, 4.8f, statusCol, 10f);
        rightCursor -= 22f;

        float stripeW = 84f;
        CyberStyle.drawHazardStripes(c, rightCursor - stripeW, midY - 5f, rightCursor, midY + 5f, CyberStyle.quietStripeColor(), 7.5f);
        rightCursor -= (stripeW + 16f);

        hp.setTypeface(CyberStyle.fontBold(ctx));
        hp.setTextAlign(Paint.Align.LEFT);
        hp.setTextSize(26f);
        drawNeonText(c, title, 48f, baselineY, hp, CyberStyle.CYAN, CyberStyle.CYAN, 11f, 5f, 130, 165);

        Paint div = new Paint();
        div.setColor(0x5550949D);
        c.drawRect(32f, dividerY, w - 32f, dividerY + 1.6f, div);
    }

    private static void drawCenterSpine(Canvas c, float cx, float y0, float y1) {
        // Subtle vertical trace line
        Paint trace = new Paint(Paint.ANTI_ALIAS_FLAG);
        trace.setColor(0x553B5B7D);
        trace.setStrokeWidth(1.5f);
        c.drawLine(cx, y0, cx, y1, trace);

        // Glowing Cyber Cyan upper & lower spine bars
        float h = y1 - y0;
        CyberStyle.drawGlowLine(c, cx, y0 + 10f, cx, y0 + h * 0.36f, CyberStyle.CYAN, 4.2f, 6f, 165);
        CyberStyle.drawGlowLine(c, cx, y1 - h * 0.30f, cx, y1 - 8f, CyberStyle.CYAN, 4.2f, 6f, 165);

        // Glowing Neon Crimson tactical chevron wings at top and bottom of spine
        Paint red = new Paint(Paint.ANTI_ALIAS_FLAG);
        red.setStyle(Paint.Style.STROKE);
        red.setStrokeWidth(2.0f);
        red.setColor(CyberStyle.RED);
        c.drawLine(cx - 12f, y0 + 2f, cx - 5f, y0 + 9f, red);
        c.drawLine(cx + 12f, y0 + 2f, cx + 5f, y0 + 9f, red);
        c.drawLine(cx - 12f, y1 - 2f, cx - 5f, y1 - 9f, red);
        c.drawLine(cx + 12f, y1 - 2f, cx + 5f, y1 - 9f, red);
    }

    private static void drawMk2DayProgressBar(Canvas c, float x0, float y0, float w, float h, int segs, float frac) {
        RectF tray = new RectF(x0, y0, x0 + w, y0 + h);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(0xDD060C17);
        c.drawRoundRect(tray, 2.5f, 2.5f, bg);
        bg.setStyle(Paint.Style.STROKE);
        bg.setStrokeWidth(1.3f);
        bg.setColor(0x775EF6FF);
        c.drawRoundRect(tray, 2.5f, 2.5f, bg);

        float pad = 3.5f;
        float gap = 3.5f;
        float sw = (w - pad * 2f - gap * (segs - 1)) / segs;
        int filled = Math.max(1, Math.round(Math.max(0f, Math.min(1f, frac)) * segs));
        float slant = (h - pad * 2f) * 0.28f;

        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setColor(0x665EF6FF);
        glow.setMaskFilter(new BlurMaskFilter(5f, BlurMaskFilter.Blur.NORMAL));
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        for (int i = 0; i < segs; i++) {
            float sx = x0 + pad + i * (sw + gap);
            Path sp = new Path();
            sp.moveTo(sx + slant, y0 + pad);
            sp.lineTo(sx + sw + slant, y0 + pad);
            sp.lineTo(sx + sw, y0 + h - pad);
            sp.lineTo(sx, y0 + h - pad);
            sp.close();
            if (i < filled) {
                c.drawPath(sp, glow);
                p.setColor(CyberStyle.CYAN);
            } else {
                p.setColor(0xFF1A2A40);
            }
            c.drawPath(sp, p);
        }
    }

    private static void drawMonthArrowMk2(Canvas c, float x0, float y0, float x1, float y1, boolean left) {
        Path box = CyberStyle.chamferPath(x0, y0, x1, y1, 7f);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(0x335EF6FF);
        c.drawPath(box, bg);
        CyberStyle.drawGlowPath(c, box, 0xCC5EF6FF, 1.8f, 4f, 130);

        float cx = (x0 + x1) * 0.5f;
        float cy = (y0 + y1) * 0.5f;
        Path chev = new Path();
        if (left) {
            chev.moveTo(cx + 4f, cy - 7.5f);
            chev.lineTo(cx - 5f, cy);
            chev.lineTo(cx + 4f, cy + 7.5f);
        } else {
            chev.moveTo(cx - 4f, cy - 7.5f);
            chev.lineTo(cx + 5f, cy);
            chev.lineTo(cx - 4f, cy + 7.5f);
        }
        Paint st = new Paint(Paint.ANTI_ALIAS_FLAG);
        st.setStyle(Paint.Style.STROKE);
        st.setStrokeWidth(2.6f);
        st.setStrokeCap(Paint.Cap.ROUND);
        st.setStrokeJoin(Paint.Join.ROUND);
        st.setColor(CyberStyle.CYAN);
        c.drawPath(chev, st);
    }

    private static void drawNeonText(Canvas c, String text, float x, float y, Paint base,
                                     int coreCol, int glowCol, float wideR, float tightR,
                                     int wideAlpha, int tightAlpha) {
        if (wideR > 0.5f && wideAlpha > 0) {
            Paint wg = new Paint(base);
            wg.setColor((glowCol & 0x00FFFFFF) | ((wideAlpha & 0xFF) << 24));
            wg.setMaskFilter(new BlurMaskFilter(wideR, BlurMaskFilter.Blur.NORMAL));
            c.drawText(text, x, y, wg);
        }
        if (tightR > 0.5f && tightAlpha > 0) {
            Paint tg = new Paint(base);
            tg.setColor((glowCol & 0x00FFFFFF) | ((tightAlpha & 0xFF) << 24));
            tg.setMaskFilter(new BlurMaskFilter(tightR, BlurMaskFilter.Blur.NORMAL));
            c.drawText(text, x, y, tg);
        }
        base.setColor(coreCol);
        c.drawText(text, x, y, base);
    }

    private static void drawSubtleCorners(Canvas c, float x0, float y0, float x1, float y1, float len) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.4f);
        p.setColor(0x664D6E92);
        c.drawLine(x0, y0 + len, x0, y0, p); c.drawLine(x0, y0, x0 + len, y0, p);
        c.drawLine(x1 - len, y0, x1, y0, p); c.drawLine(x1, y0, x1, y0 + len, p);
        c.drawLine(x0, y1 - len, x0, y1, p); c.drawLine(x0, y1, x0 + len, y1, p);
        c.drawLine(x1 - len, y1, x1, y1, p); c.drawLine(x1, y1, x1, y1 - len, p);
    }
}
