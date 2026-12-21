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
import android.graphics.Canvas;
import android.graphics.Paint;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;
import android.os.Looper;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Reads Android's cumulative step-counter sensor only while a widget refresh is in progress. */
public final class StepsWidgetProvider extends AppWidgetProvider {
    private static final String ACTION_REFRESH = "io.stambeto.cyberdeck2077.REFRESH_STEPS";
    private static final String PREFS = "cyber_steps";
    private static final long DAILY_GOAL = 8000L;

    @Override public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        refresh(ctx, mgr, ids);
    }

    @Override public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        if (ACTION_REFRESH.equals(intent.getAction())
                || "io.stambeto.cyberdeck2077.REFRESH_ALL".equals(intent.getAction())
                || Intent.ACTION_DATE_CHANGED.equals(intent.getAction())
                || Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, StepsWidgetProvider.class));
            refresh(ctx, mgr, ids);
        }
    }

    static void refresh(Context ctx, AppWidgetManager mgr, int[] ids) {
        if (ids == null || ids.length == 0) return;
        if (ctx.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION)
                != PackageManager.PERMISSION_GRANTED) {
            show(ctx, mgr, ids, "PERMISSION NEEDED", "OPEN CYBERDECK", 0, false);
            return;
        }

        SensorManager sm = (SensorManager) ctx.getSystemService(Context.SENSOR_SERVICE);
        Sensor sensor = sm == null ? null : sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER);
        if (sensor == null) {
            show(ctx, mgr, ids, "SENSOR OFFLINE", "NO STEP COUNTER", 0, false);
            return;
        }

        final Handler handler = new Handler(Looper.getMainLooper());
        final SensorManager sensorManager = sm;
        final SensorEventListener[] holder = new SensorEventListener[1];
        holder[0] = new SensorEventListener() {
            private boolean finished;
            @Override public void onSensorChanged(SensorEvent event) {
                if (finished || event.values.length == 0) return;
                finished = true;
                sensorManager.unregisterListener(this);
                long total = Math.max(0L, (long) event.values[0]);
                long steps = dailySteps(ctx, total);
                show(ctx, mgr, ids, "PEDOMETER // " + CyberStyle.deviceCode(), "DAILY // STEPS", steps, true);
            }
            @Override public void onAccuracyChanged(Sensor s, int accuracy) { }
        };
        if (!sm.registerListener(holder[0], sensor, SensorManager.SENSOR_DELAY_NORMAL, handler)) {
            show(ctx, mgr, ids, "SENSOR OFFLINE", "NO STEP COUNTER", 0, false);
            return;
        }
        handler.postDelayed(() -> {
            SensorEventListener listener = holder[0];
            sm.unregisterListener(listener);
        }, 3000L);
    }

    private static long dailySteps(Context ctx, long total) {
        String day = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String storedDay = p.getString("day", "");
        long baseline = p.getLong("baseline", total);
        long last = p.getLong("last", total);
        if (!day.equals(storedDay) || total < last) {
            baseline = total;
        }
        long steps = Math.max(0L, total - baseline);
        p.edit().putString("day", day).putLong("baseline", baseline).putLong("last", total).apply();
        return steps;
    }

    private static void show(Context ctx, AppWidgetManager mgr, int[] ids,
                             String title, String subtitle, long steps, boolean hasData) {
        Bitmap art = render(ctx, title, subtitle, steps, hasData);
        PendingIntent refresh;
        if ("PERMISSION NEEDED".equals(title)) {
            Intent open = new Intent(ctx, MainActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            refresh = PendingIntent.getActivity(ctx, 609, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        } else {
            Intent tap = new Intent(ctx, StepsWidgetProvider.class).setAction(ACTION_REFRESH);
            refresh = PendingIntent.getBroadcast(ctx, 608, tap,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        }
        for (int id : ids) {
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_steps);
            rv.setImageViewBitmap(R.id.img_steps, art);
            rv.setOnClickPendingIntent(R.id.root_steps, refresh);
            mgr.updateAppWidget(id, rv);
        }
    }

    private static Bitmap render(Context ctx, String title, String subtitle, long steps, boolean hasData) {
        int w = 480, h = 480;
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        CyberStyle.drawHudPanel(c, w, h, 8f, 24f, 4.5f);

        // Unified Weather-style header
        CyberStyle.drawWidgetHeader(ctx, c, w,
                title,
                true, CyberStyle.RED,
                true, hasData ? CyberStyle.CYAN : CyberStyle.RED,
                null, 0,
                true);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(23f);
        p.setLetterSpacing(0.07f);
        p.setColor(CyberStyle.MUTED);
        c.drawText(subtitle, 36f, 108f, p);

        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(108f);
        p.setColor(hasData ? CyberStyle.TEXT : CyberStyle.MUTED);
        String count = hasData ? String.format(Locale.US, "%,d", steps) : "----";
        CyberStyle.drawGlitchText(c, count, 35f, 224f, p, p.getColor(), 2f);

        p.setTypeface(CyberStyle.fontSemiBold(ctx));
        p.setTextSize(24f);
        p.setColor(CyberStyle.TEXT);
        c.drawText("GOAL  //  8,000", 36f, 282f, p);
        CyberStyle.drawSegmentedBar(c, 36f, 302f, 408f, 22f, 16,
                hasData ? Math.min(1f, steps / (float) DAILY_GOAL) : 0f,
                hasData ? CyberStyle.CYAN : CyberStyle.CONTROL);

        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(21f);
        p.setColor(CyberStyle.MUTED);
        c.drawText(hasData ? "TAP TO RESCAN" : "TAP TO RETRY", 36f, 384f, p);
        p.setColor(CyberStyle.CYAN);
        String tail = hasData ? "SINCE FIRST SYNC" : "CHECK ACCESS";
        float tw = p.measureText(tail);
        c.drawText(tail, w - 36f - tw, 384f, p);
        return bmp;
    }
}
