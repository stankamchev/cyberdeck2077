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
        CyberStyle.syncPalette(ctx);
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        NameplateWidgetProvider.updateAll(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, NameplateWidgetProvider.class)));
        ClockCalendarWidgetProvider.updateAll(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, ClockCalendarWidgetProvider.class)));
        TelemetryWidgetProvider.updateAll(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, TelemetryWidgetProvider.class)));
        WeatherWidgetProvider.updateAll(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, WeatherWidgetProvider.class)), false);
        QuickDeckWidgetProvider.updateAll(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, QuickDeckWidgetProvider.class)));
        StepsWidgetProvider.refresh(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, StepsWidgetProvider.class)));
        SectorMapWidgetProvider.updateAll(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, SectorMapWidgetProvider.class)), true);
        QuickTogglesWidgetProvider.updateAll(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, QuickTogglesWidgetProvider.class)));
        NeuralLinkWidgetProvider.updateAll(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, NeuralLinkWidgetProvider.class)), -1);
        QrShardWidgetProvider.updateAll(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, QrShardWidgetProvider.class)));
        NeuralLoadWidgetProvider.updateAll(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, NeuralLoadWidgetProvider.class)));
        AnalogWatchWidgetProvider.updateAll(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, AnalogWatchWidgetProvider.class)));
        DockWidgetProvider.updateAll(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, DockWidgetProvider.class)));
        AirPodsWidgetProvider.updateAll(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, AirPodsWidgetProvider.class)));
        BlackwallWidgetProvider.updateAll(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, BlackwallWidgetProvider.class)));
        SignalWidgetProvider.updateAll(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, SignalWidgetProvider.class)), true);
        SearchBarWidgetProvider.updateAll(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, SearchBarWidgetProvider.class)));
        HoloChassisWidgetProvider.updateAll(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, HoloChassisWidgetProvider.class)));
        SonicShardWidgetProvider.updateAll(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, SonicShardWidgetProvider.class)), false);
        OrbitalWorldWidgetProvider.updateAll(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, OrbitalWorldWidgetProvider.class)));
    }
}
