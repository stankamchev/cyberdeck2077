package io.stambeto.cyberdeck2077;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

public class ClockCalendarWidgetProvider extends AppWidgetProvider {

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        updateAll(ctx, mgr, ids);
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        String act = intent.getAction();
        if ("io.stambeto.cyberdeck2077.REFRESH_ALL".equals(act)
                || Intent.ACTION_DATE_CHANGED.equals(act)
                || Intent.ACTION_TIME_CHANGED.equals(act)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(act)) {
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, ClockCalendarWidgetProvider.class));
            updateAll(ctx, mgr, ids);
        }
    }

    static void updateAll(Context ctx, AppWidgetManager mgr, int[] ids) {
        Bitmap bmp = render(ctx);
        Intent clockIntent = new Intent(ctx, MainActivity.class);
        try {
            Intent desk = ctx.getPackageManager().getLaunchIntentForPackage("com.google.android.deskclock");
            if (desk != null) clockIntent = desk;
        } catch (Exception ignored) {}
        PendingIntent pi = PendingIntent.getActivity(ctx, 101, clockIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        for (int id : ids) {
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_clock);
            rv.setImageViewBitmap(R.id.img_clock_bg, bmp);
            rv.setOnClickPendingIntent(R.id.root_clock, pi);
            mgr.updateAppWidget(id, rv);
        }
    }

    static Bitmap render(Context ctx) {
        int W = 1000, H = 460;
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        CyberStyle.drawHudPanel(c, W, H, 8f, 24f, 4.5f);

        // Unified Weather-style header: left title (x=36), right red stripes + cyan dot + SYNC
        CyberStyle.drawWidgetHeader(ctx, c, W,
                "CHRONO // " + CyberStyle.city(ctx),
                true, CyberStyle.RED,
                true, CyberStyle.CYAN,
                "TIME.SYNC", CyberStyle.CYAN,
                true);

        // Divider between live clock (left) and mini calendar (right)
        Paint div = new Paint();
        div.setColor(CyberStyle.CONTROL);
        c.drawRect(518f, 82f, 521f, H - 36f, div);
        Paint tick = new Paint();
        tick.setColor(CyberStyle.CYAN);
        c.drawRect(516f, 88f, 523f, 138f, tick);
        tick.setColor(CyberStyle.RED);
        c.drawRect(516f, H - 88f, 523f, H - 48f, tick);

        // Left side: Live Rajdhani Bold digital clock + Rajdhani Medium date line
        Calendar cal = Calendar.getInstance();
        String timeStr = new SimpleDateFormat("HH:mm", Locale.US).format(cal.getTime());
        String dateStr = new SimpleDateFormat("EEE // dd MMM yyyy", Locale.US)
                .format(cal.getTime()).toUpperCase(Locale.US);

        Paint clkP = new Paint(Paint.ANTI_ALIAS_FLAG);
        clkP.setTypeface(CyberStyle.fontBold(ctx));
        clkP.setTextSize(172f);
        clkP.setLetterSpacing(0.03f);
        CyberStyle.drawGlitchText(c, timeStr, 36f, 244f, clkP, CyberStyle.TEXT, 3.0f);

        Paint dateP = new Paint(Paint.ANTI_ALIAS_FLAG);
        dateP.setTypeface(CyberStyle.fontMedium(ctx));
        dateP.setTextSize(34f);
        dateP.setLetterSpacing(0.08f);
        dateP.setColor(CyberStyle.MUTED);
        c.drawText(dateStr, 40f, 304f, dateP);

        // Left side decorative footer tags underneath date (Rajdhani Medium, larger #A9B4C8)
        Paint sub = new Paint(Paint.ANTI_ALIAS_FLAG);
        sub.setTypeface(CyberStyle.fontMedium(ctx));
        sub.setTextSize(23f);
        sub.setLetterSpacing(0.08f);
        sub.setColor(CyberStyle.MUTED);
        c.drawText("SECTOR // 01   LIVE CHRONO", 36f, H - 56f, sub);
        CyberStyle.drawSegmentedBar(c, 36f, H - 40f, 420f, 12f, 16, 0.72f, CyberStyle.CYAN);

        // Right side: Full Month Calendar rendered in Rajdhani
        int today = cal.get(Calendar.DAY_OF_MONTH);
        int maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH);
        String monthLabel = new SimpleDateFormat("MMMM // yyyy", Locale.US).format(cal.getTime()).toUpperCase(Locale.US);

        Paint mTitle = new Paint(Paint.ANTI_ALIAS_FLAG);
        mTitle.setTypeface(CyberStyle.fontSemiBold(ctx));
        mTitle.setTextSize(30f);
        mTitle.setColor(CyberStyle.TEXT);
        mTitle.setLetterSpacing(0.08f);
        c.drawText(monthLabel, 548f, 108f, mTitle);

        Paint mLine = new Paint();
        mLine.setColor(CyberStyle.RED);
        c.drawRect(548f, 118f, 956f, 121f, mLine);

        // Weekday headers (Mon-Sun) in Rajdhani Medium
        String[] days = {"M", "T", "W", "T", "F", "S", "S"};
        Paint hdr = new Paint(Paint.ANTI_ALIAS_FLAG);
        hdr.setTypeface(CyberStyle.fontMedium(ctx));
        hdr.setTextSize(23f);
        hdr.setTextAlign(Paint.Align.CENTER);
        hdr.setColor(CyberStyle.CYAN);
        float startX = 562f, colW = 58f;
        for (int i = 0; i < 7; i++) {
            c.drawText(days[i], startX + i * colW + 16f, 154f, hdr);
        }

        // First day offset (Mon = 0 .. Sun = 6)
        Calendar first = (Calendar) cal.clone();
        first.set(Calendar.DAY_OF_MONTH, 1);
        int dow = first.get(Calendar.DAY_OF_WEEK); // Sun=1, Mon=2..Sat=7
        int offset = (dow == Calendar.SUNDAY) ? 6 : (dow - 2);

        Paint dayP = new Paint(Paint.ANTI_ALIAS_FLAG);
        dayP.setTypeface(CyberStyle.fontSemiBold(ctx));
        dayP.setTextSize(29f);
        dayP.setTextAlign(Paint.Align.CENTER);

        int row = 0, col = offset;
        float rowStartY = 198f, rowH = 42f;
        for (int d = 1; d <= maxDay; d++) {
            float cx = startX + col * colW + 16f;
            float cy = rowStartY + row * rowH;
            if (d == today) {
                Path box = CyberStyle.chamferPath(cx - 21f, cy - 26f, cx + 21f, cy + 10f, 6f);
                Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
                bg.setColor(CyberStyle.CYAN);
                c.drawPath(box, bg);
                dayP.setColor(CyberStyle.BG_DEEP);
            } else if (col >= 5) {
                dayP.setColor(CyberStyle.MUTED);
            } else {
                dayP.setColor(CyberStyle.TEXT);
            }
            c.drawText(String.valueOf(d), cx, cy, dayP);
            col++;
            if (col == 7) { col = 0; row++; }
        }

        return bmp;
    }
}
