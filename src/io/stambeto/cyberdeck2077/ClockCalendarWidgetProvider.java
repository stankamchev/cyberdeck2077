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

        CyberStyle.drawHudPanel(c, W, H, 8f, 40f, 5f);

        // Top HUD header strip
        CyberStyle.drawHazardStripes(c, 58f, 20f, 195f, 34f, CyberStyle.YELLOW, 12f);

        Paint mono = new Paint(Paint.ANTI_ALIAS_FLAG);
        mono.setTypeface(CyberStyle.fontMono(ctx));
        mono.setTextSize(20f);
        mono.setColor(CyberStyle.CYAN);
        mono.setLetterSpacing(0.08f);
        c.drawText("CHRONO // " + CyberStyle.city(ctx), 214f, 34f, mono);

        // Divider between live TextClock (left) and mini calendar (right)
        Paint div = new Paint();
        div.setColor(CyberStyle.CONTROL);
        c.drawRect(518f, 56f, 522f, H - 56f, div);
        Paint tick = new Paint();
        tick.setColor(CyberStyle.YELLOW);
        c.drawRect(516f, 70f, 524f, 130f, tick);
        tick.setColor(CyberStyle.MAGENTA);
        c.drawRect(516f, H - 110f, 524f, H - 70f, tick);

        // Left side decorative footer tags underneath TextClock
        Paint sub = new Paint(mono);
        sub.setTextSize(19f);
        sub.setColor(CyberStyle.MUTED);
        c.drawText("SECTOR // 01   TIME.SYNC", 42f, H - 62f, sub);
        CyberStyle.drawSegmentedBar(c, 42f, H - 46f, 390f, 12f, 16, 0.72f, CyberStyle.YELLOW);

        // Right side: Full Month Calendar rendered in Cyberpunk 2077 style
        Calendar cal = Calendar.getInstance();
        int today = cal.get(Calendar.DAY_OF_MONTH);
        int maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH);
        String monthLabel = new SimpleDateFormat("MMMM // yyyy", Locale.US).format(cal.getTime()).toUpperCase(Locale.US);

        Paint mTitle = new Paint(Paint.ANTI_ALIAS_FLAG);
        mTitle.setTypeface(CyberStyle.fontChakra(ctx));
        mTitle.setTextSize(30f);
        mTitle.setColor(CyberStyle.YELLOW);
        mTitle.setLetterSpacing(0.10f);
        c.drawText(monthLabel, 550f, 90f, mTitle);

        Paint mLine = new Paint();
        mLine.setColor(CyberStyle.YELLOW);
        c.drawRect(550f, 102f, 948f, 105f, mLine);

        // Weekday headers (Mon-Sun)
        String[] days = {"M", "T", "W", "T", "F", "S", "S"};
        Paint hdr = new Paint(mono);
        hdr.setTextSize(20f);
        hdr.setTextAlign(Paint.Align.CENTER);
        hdr.setColor(CyberStyle.CYAN);
        float startX = 562f, colW = 58f;
        for (int i = 0; i < 7; i++) {
            c.drawText(days[i], startX + i * colW + 16f, 140f, hdr);
        }

        // First day offset (Mon = 0 .. Sun = 6)
        Calendar first = (Calendar) cal.clone();
        first.set(Calendar.DAY_OF_MONTH, 1);
        int dow = first.get(Calendar.DAY_OF_WEEK); // Sun=1, Mon=2..Sat=7
        int offset = (dow == Calendar.SUNDAY) ? 6 : (dow - 2);

        Paint dayP = new Paint(Paint.ANTI_ALIAS_FLAG);
        dayP.setTypeface(CyberStyle.fontRajdhani(ctx));
        dayP.setTextSize(28f);
        dayP.setTextAlign(Paint.Align.CENTER);

        int row = 0, col = offset;
        float rowStartY = 186f, rowH = 44f;
        for (int d = 1; d <= maxDay; d++) {
            float cx = startX + col * colW + 16f;
            float cy = rowStartY + row * rowH;
            if (d == today) {
                Path box = CyberStyle.chamferPath(cx - 21f, cy - 26f, cx + 21f, cy + 10f, 6f);
                Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
                bg.setColor(CyberStyle.YELLOW);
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
