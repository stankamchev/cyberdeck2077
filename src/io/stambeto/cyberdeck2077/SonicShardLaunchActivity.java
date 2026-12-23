package io.stambeto.cyberdeck2077;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

/**
 * Translucent BAL-safe bridge activity for SONIC // SHARD:
 * Flashes the glowing LISTENING state on the widget, records the scan timestamp,
 * launches instant audio recognition, and cleanly resets the widget back to SONAR READY.
 */
public final class SonicShardLaunchActivity extends Activity {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private boolean cleared = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        int mode = getIntent() == null
                ? SonicShardWidgetProvider.MODE_SCAN
                : getIntent().getIntExtra(SonicShardWidgetProvider.EXTRA_MODE, SonicShardWidgetProvider.MODE_SCAN);

        final Context app = getApplicationContext();
        AppWidgetManager mgr = AppWidgetManager.getInstance(app);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(app, SonicShardWidgetProvider.class));

        if (mode == SonicShardWidgetProvider.MODE_HISTORY) {
            SonicShardWidgetProvider.launchHistory(this);
        } else {
            boolean launched = SonicShardWidgetProvider.launchAudioScan(this);
            if (launched) {
                SonicShardWidgetProvider.recordScanNow(app);
                SonicShardWidgetProvider.updateAll(app, mgr, ids, true);

                MAIN.postDelayed(new Runnable() {
                    @Override public void run() { clearScanning(app); }
                }, 900L);
            }
        }

        finish();
        overridePendingTransition(0, 0);
    }

    @Override
    protected void onStop() {
        clearScanning(getApplicationContext());
        super.onStop();
    }

    private void clearScanning(Context app) {
        if (cleared) return;
        cleared = true;
        AppWidgetManager mgr = AppWidgetManager.getInstance(app);
        SonicShardWidgetProvider.updateAll(app, mgr,
                mgr.getAppWidgetIds(new ComponentName(app, SonicShardWidgetProvider.class)), false);
    }
}
