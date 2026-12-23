package io.stambeto.cyberdeck2077;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

/** Translucent BAL-safe launcher for the 5-slot DOCK // CYBERDECK BAR widget. */
public final class DockLaunchActivity extends Activity {
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        int slot = getIntent() == null ? -1 : getIntent().getIntExtra(DockWidgetProvider.EXTRA_SLOT, -1);
        if (slot >= 0 && slot < DockStore.SLOT_COUNT) {
            Context app = getApplicationContext();
            DockStore.setActiveSlot(app, slot);
            AppWidgetManager mgr = AppWidgetManager.getInstance(app);
            DockWidgetProvider.updateAll(app, mgr,
                    mgr.getAppWidgetIds(new ComponentName(app, DockWidgetProvider.class)));
            try {
                Intent launch = DockStore.resolveLaunchIntent(this, slot);
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(launch);
                }
            } catch (Exception ignored) { }
        }
        finish();
        overridePendingTransition(0, 0);
    }
}
