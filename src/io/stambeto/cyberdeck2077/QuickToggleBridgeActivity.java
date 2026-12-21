package io.stambeto.cyberdeck2077;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

/** Transparent trampoline so returning from Location / Bluetooth / Internet settings refreshes widgets immediately. */
public final class QuickToggleBridgeActivity extends Activity {
    static final String EXTRA_TARGET = "target";
    static final String TARGET_FOCUS = "focus";
    static final String TARGET_UPLINK = "uplink";
    static final String TARGET_LOCATION = "location";

    private static final int REQ_SETTINGS = 3199;
    private String target = "";
    private boolean launched = false;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        target = getIntent() == null ? "" : getIntent().getStringExtra(EXTRA_TARGET);
        if (target == null) target = "";
        launchTarget();
    }

    private void launchTarget() {
        if (launched) return;
        launched = true;
        Intent dest;
        if (TARGET_FOCUS.equals(target)) {
            dest = new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS);
        } else if (TARGET_UPLINK.equals(target)) {
            dest = new Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY);
        } else if (TARGET_LOCATION.equals(target)) {
            dest = new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS);
        } else {
            refreshAndFinish();
            return;
        }

        try {
            startActivityForResult(dest, REQ_SETTINGS);
        } catch (Exception e) {
            Intent fb = TARGET_UPLINK.equals(target)
                    ? new Intent(Settings.ACTION_WIFI_SETTINGS)
                    : (TARGET_FOCUS.equals(target)
                        ? new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                        : new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
            try {
                startActivityForResult(fb, REQ_SETTINGS);
            } catch (Exception ignored) {
                refreshAndFinish();
            }
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        refreshAndFinish();
    }

    @Override protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        // If user swipes Home directly from settings panel, schedule quick refreshes
        scheduleRefresh();
    }

    @Override protected void onDestroy() {
        refreshWidgetsNow(getApplicationContext(), target);
        super.onDestroy();
    }

    private void refreshAndFinish() {
        refreshWidgetsNow(getApplicationContext(), target);
        scheduleRefresh();
        finish();
        overridePendingTransition(0, 0);
    }

    private void scheduleRefresh() {
        final Context app = getApplicationContext();
        final String tgt = target;
        Handler h = new Handler(Looper.getMainLooper());
        h.postDelayed(new Runnable() {
            @Override public void run() { refreshWidgetsNow(app, tgt); }
        }, 600L);
        h.postDelayed(new Runnable() {
            @Override public void run() { refreshWidgetsNow(app, tgt); }
        }, 1800L);
    }

    private static void refreshWidgetsNow(Context ctx, String tgt) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        QuickTogglesWidgetProvider.updateAll(ctx, mgr,
                mgr.getAppWidgetIds(new ComponentName(ctx, QuickTogglesWidgetProvider.class)));
        if (TARGET_LOCATION.equals(tgt)) {
            SectorMapWidgetProvider.updateAll(ctx, mgr,
                    mgr.getAppWidgetIds(new ComponentName(ctx, SectorMapWidgetProvider.class)), true);
        }
    }
}
