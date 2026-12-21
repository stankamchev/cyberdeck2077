package io.stambeto.cyberdeck2077;

import android.appwidget.AppWidgetManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

public class BootAndRefreshReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        refreshAllWidgets(ctx);
    }

    public static void refreshAllWidgets(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        NameplateWidgetProvider.updateAll(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, NameplateWidgetProvider.class)));
        ClockCalendarWidgetProvider.updateAll(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, ClockCalendarWidgetProvider.class)));
        TelemetryWidgetProvider.updateAll(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, TelemetryWidgetProvider.class)));
        WeatherWidgetProvider.updateAll(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, WeatherWidgetProvider.class)), true);
        QuickDeckWidgetProvider.updateAll(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, QuickDeckWidgetProvider.class)));
        StepsWidgetProvider.refresh(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, StepsWidgetProvider.class)));
        RadioWidgetProvider.updateAll(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, RadioWidgetProvider.class)));
        SectorMapWidgetProvider.updateAll(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, SectorMapWidgetProvider.class)), true);
        QuickTogglesWidgetProvider.updateAll(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, QuickTogglesWidgetProvider.class)));
        NeuralLinkWidgetProvider.updateAll(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, NeuralLinkWidgetProvider.class)), -1);
        QrShardWidgetProvider.updateAll(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, QrShardWidgetProvider.class)));
    }
}
