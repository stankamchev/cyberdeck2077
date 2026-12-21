package io.stambeto.cyberdeck2077;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

/** Transparent BAL-safe launcher that flashes the clicked Neural Link AI card yellow and clears it as soon as the app opens. */
public final class NeuralLinkLaunchActivity extends Activity {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private boolean cleared = false;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        int slot = getIntent() == null ? -1 : getIntent().getIntExtra(NeuralLinkWidgetProvider.EXTRA_SLOT, -1);
        final Context app = getApplicationContext();
        AppWidgetManager mgr = AppWidgetManager.getInstance(app);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(app, NeuralLinkWidgetProvider.class));

        if (slot >= 0 && slot < NeuralLinkWidgetProvider.slotCount()) {
            NeuralLinkWidgetProvider.updateAll(app, mgr, ids, slot);
            NeuralLinkWidgetProvider.launchSlot(this, slot);

            // Fast clear right as the AI app takes foreground
            MAIN.postDelayed(new Runnable() {
                @Override public void run() { clearHighlight(app); }
            }, 350L);
        }

        finish();
        overridePendingTransition(0, 0);
    }

    @Override protected void onStop() {
        clearHighlight(getApplicationContext());
        super.onStop();
    }

    private void clearHighlight(Context app) {
        if (cleared) return;
        cleared = true;
        AppWidgetManager m = AppWidgetManager.getInstance(app);
        NeuralLinkWidgetProvider.updateAll(app, m,
                m.getAppWidgetIds(new ComponentName(app, NeuralLinkWidgetProvider.class)), -1);
    }
}
