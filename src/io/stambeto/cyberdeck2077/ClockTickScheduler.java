package io.stambeto.cyberdeck2077;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.PowerManager;

/**
 * Keeps both Chrono + Calendar and Analog Watch synced to the exact system minute
 * even if Android caches/freezes the app process between ACTION_TIME_TICK broadcasts.
 */
public final class ClockTickScheduler {
    public static final String ACTION_MINUTE_TICK = "io.stambeto.cyberdeck2077.MINUTE_TICK";

    private ClockTickScheduler() {}

    public static void scheduleNextMinuteIfInteractive(Context ctx) {
        try {
            PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
            if (pm != null && !pm.isInteractive()) return;

            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            int[] digital = mgr.getAppWidgetIds(new ComponentName(ctx, ClockCalendarWidgetProvider.class));
            int[] analog  = mgr.getAppWidgetIds(new ComponentName(ctx, AnalogWatchWidgetProvider.class));
            int[] orbital = mgr.getAppWidgetIds(new ComponentName(ctx, OrbitalWorldWidgetProvider.class));
            int[] buds    = mgr.getAppWidgetIds(new ComponentName(ctx, AirPodsWidgetProvider.class));
            int[] nload   = mgr.getAppWidgetIds(new ComponentName(ctx, NeuralLoadWidgetProvider.class));
            int[] vitals  = mgr.getAppWidgetIds(new ComponentName(ctx, TelemetryWidgetProvider.class));
            boolean hasAny = (digital != null && digital.length > 0)
                    || (analog != null && analog.length > 0)
                    || (orbital != null && orbital.length > 0)
                    || (buds != null && buds.length > 0)
                    || (nload != null && nload.length > 0)
                    || (vitals != null && vitals.length > 0);
            if (!hasAny) return;

            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;

            long now = System.currentTimeMillis();
            long nextMin = ((now / 60_000L) + 1L) * 60_000L + 150L;

            Intent i = new Intent(ctx, ClockCalendarWidgetProvider.class).setAction(ACTION_MINUTE_TICK);
            PendingIntent pi = PendingIntent.getBroadcast(ctx, 19901, i,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            am.setAndAllowWhileIdle(AlarmManager.RTC, nextMin, pi);
        } catch (Exception ignored) { }
    }
}
