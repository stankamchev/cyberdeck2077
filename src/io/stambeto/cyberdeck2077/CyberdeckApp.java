package io.stambeto.cyberdeck2077;

import android.app.Application;
import android.app.NotificationManager;
import android.appwidget.AppWidgetManager;
import android.bluetooth.BluetoothA2dp;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothProfile;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.hardware.camera2.CameraManager;
import android.location.LocationManager;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

/** Keeps Cyberdeck Quick Toggles & Sector Map synced live with Torch, Bluetooth, Wi-Fi, 5G & Location. */
public final class CyberdeckApp extends Application {
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private String rearFlashId = null;
    private long lastStepsSyncMs = 0L;
    private long lastAirPodsTickMs = 0L;

    @Override public void onCreate() {
        super.onCreate();
        CyberStyle.syncPalette(this);
        registerTorchSync();
        registerSettingsObservers();
        registerSystemBroadcastSync();
        registerNetworkSync();
        registerAudioDeviceSync();
        SignalDiagnosticsManager.ensureDisplayInfoListener(this);
    }

    private void registerAudioDeviceSync() {
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            am.registerAudioDeviceCallback(new AudioDeviceCallback() {
                @Override public void onAudioDevicesAdded(AudioDeviceInfo[] addedDevices) {
                    if (containsBluetoothAudio(addedDevices)) {
                        refreshAirPodsWidget(true);
                    }
                }

                @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] removedDevices) {
                    if (containsBluetoothAudio(removedDevices)) {
                        AirPodsManager.State st = AirPodsManager.readState(CyberdeckApp.this);
                        if (!st.connected) AirPodsManager.clearPersistedBattery(CyberdeckApp.this);
                        refreshAirPodsWidget(false);
                        mainHandler.removeCallbacks(delayedAirPodsRecheck);
                        mainHandler.postDelayed(delayedAirPodsRecheck, 1500L);
                    }
                }
            }, mainHandler);
        } catch (Exception ignored) { }
    }

    private static boolean containsBluetoothAudio(AudioDeviceInfo[] devices) {
        if (devices == null) return false;
        for (AudioDeviceInfo d : devices) {
            if (d == null) continue;
            int t = d.getType();
            if (t == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
                    || t == AudioDeviceInfo.TYPE_BLE_HEADSET
                    || t == AudioDeviceInfo.TYPE_BLUETOOTH_SCO) {
                return true;
            }
        }
        return false;
    }

    private final Runnable delayedAirPodsRecheck = new Runnable() {
        @Override public void run() {
            AirPodsManager.State st = AirPodsManager.readState(CyberdeckApp.this);
            if (!st.connected) AirPodsManager.clearPersistedBattery(CyberdeckApp.this);
            refreshAirPodsWidget(false);
        }
    };

    private void registerTorchSync() {
        try {
            CameraManager cm = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
            if (cm == null) return;
            rearFlashId = QuickTogglesWidgetProvider.findFlashCamera(cm);
            cm.registerTorchCallback(new CameraManager.TorchCallback() {
                @Override public void onTorchModeChanged(String cameraId, boolean enabled) {
                    if (rearFlashId != null && !rearFlashId.equals(cameraId)) return;
                    boolean changed = QuickTogglesWidgetProvider.setTorchKnownState(CyberdeckApp.this, enabled);
                    if (changed) refreshQuickToggles();
                }

                @Override public void onTorchModeUnavailable(String cameraId) {
                    if (rearFlashId != null && !rearFlashId.equals(cameraId)) return;
                    boolean changed = QuickTogglesWidgetProvider.setTorchKnownState(CyberdeckApp.this, false);
                    if (changed) refreshQuickToggles();
                }
            }, mainHandler);
        } catch (Exception ignored) { }
    }

    private void registerSettingsObservers() {
        try {
            ContentResolver cr = getContentResolver();
            ContentObserver obs = new ContentObserver(mainHandler) {
                @Override public void onChange(boolean selfChange, Uri uri) {
                    postRefresh(true);
                    // Also follow up once after radio/network handoff settles
                    mainHandler.postDelayed(settledRefresh, 1200L);
                    if (uri != null && uri.toString().contains("zen_mode")) {
                        refreshNeuralLoadWidget();
                    }
                    if (uri != null && uri.toString().contains("location")) {
                        scheduleSectorRefresh();
                        refreshBlackwallWidget();
                    }
                    if (uri != null && (uri.toString().contains("private_dns")
                            || uri.toString().contains("scan_always_enabled")
                            || uri.toString().contains("lock_screen_allow_private")
                            || uri.toString().contains("screen_off_timeout"))) {
                        refreshBlackwallWidget();
                    }
                }
            };
            cr.registerContentObserver(Settings.Global.getUriFor("zen_mode"), false, obs);
            cr.registerContentObserver(Settings.Global.getUriFor(Settings.Global.WIFI_ON), false, obs);
            cr.registerContentObserver(Settings.Global.getUriFor("mobile_data"), false, obs);
            cr.registerContentObserver(Settings.Global.getUriFor(Settings.Global.AIRPLANE_MODE_ON), false, obs);
            cr.registerContentObserver(Settings.Global.getUriFor("private_dns_mode"), false, obs);
            cr.registerContentObserver(Settings.Global.getUriFor("private_dns_specifier"), false, obs);
            cr.registerContentObserver(Settings.Global.getUriFor("wifi_scan_always_enabled"), false, obs);
            cr.registerContentObserver(Settings.Global.getUriFor("ble_scan_always_enabled"), false, obs);
            cr.registerContentObserver(Settings.Secure.getUriFor("location_mode"), false, obs);
            cr.registerContentObserver(Settings.Secure.getUriFor("lock_screen_allow_private_notifications"), false, obs);
            cr.registerContentObserver(Settings.System.getUriFor(Settings.System.SCREEN_OFF_TIMEOUT), false, obs);
        } catch (Exception ignored) { }
    }

    private void registerSystemBroadcastSync() {
        try {
            IntentFilter filter = new IntentFilter();
            filter.addAction(LocationManager.MODE_CHANGED_ACTION);
            filter.addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED);
            filter.addAction(WifiManager.WIFI_STATE_CHANGED_ACTION);
            filter.addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION);
            filter.addAction(Intent.ACTION_SCREEN_ON);
            filter.addAction(Intent.ACTION_USER_PRESENT);
            filter.addAction(Intent.ACTION_TIME_TICK);
            filter.addAction(Intent.ACTION_TIME_CHANGED);
            filter.addAction(Intent.ACTION_DATE_CHANGED);
            filter.addAction(BluetoothDevice.ACTION_ACL_CONNECTED);
            filter.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);
            filter.addAction(AirPodsManager.ACTION_BT_BATTERY_CHANGED);
            filter.addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED);
            filter.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);

            BroadcastReceiver rx = new BroadcastReceiver() {
                @Override public void onReceive(Context context, Intent intent) {
                    String act = intent == null ? "" : intent.getAction();
                    if (Intent.ACTION_TIME_TICK.equals(act)
                            || Intent.ACTION_TIME_CHANGED.equals(act)
                            || Intent.ACTION_DATE_CHANGED.equals(act)) {
                        refreshClockWidget();
                        refreshAnalogWatchWidget();
                        refreshQrShardIfCounting();
                        refreshNeuralLoadWidget();
                        refreshBlackwallWidget();
                        refreshSignalWidget(false);
                        refreshHoloChassisWidget();
                        refreshOrbitalWorldWidget();
                        refreshAirPodsWidgetThrottled();
                        return;
                    }
                    if (AirPodsManager.ACTION_BT_BATTERY_CHANGED.equals(act)) {
                        AirPodsManager.handleSystemBatteryBroadcast(context, intent);
                        refreshAirPodsWidget(false);
                        return;
                    }
                    if (BluetoothDevice.ACTION_ACL_CONNECTED.equals(act)
                            || BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(act)
                            || BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED.equals(act)
                            || BluetoothAdapter.ACTION_STATE_CHANGED.equals(act)) {
                        boolean disconnected = AirPodsManager.handleConnectionBroadcast(context, intent);
                        boolean connectedEv = BluetoothDevice.ACTION_ACL_CONNECTED.equals(act)
                                || (BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED.equals(act)
                                    && intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1) == BluetoothProfile.STATE_CONNECTED);
                        refreshAirPodsWidget(connectedEv && !disconnected);
                        if (disconnected) {
                            mainHandler.removeCallbacks(delayedAirPodsRecheck);
                            mainHandler.postDelayed(delayedAirPodsRecheck, 1500L);
                        }
                        return;
                    }
                    postRefresh(true);
                    mainHandler.postDelayed(settledRefresh, 1200L);
                    if (Intent.ACTION_SCREEN_ON.equals(act)
                            || Intent.ACTION_USER_PRESENT.equals(act)
                            || NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED.equals(act)) {
                        refreshClockWidget();
                        refreshAnalogWatchWidget();
                        refreshNeuralLoadWidget();
                        refreshBlackwallWidget();
                        if (Intent.ACTION_SCREEN_ON.equals(act) || Intent.ACTION_USER_PRESENT.equals(act)) {
                            refreshStepsWidgetThrottled();
                            refreshAirPodsWidget(false);
                            refreshSignalWidget(true);
                            refreshHoloChassisWidget();
                            refreshOrbitalWorldWidget();
                            refreshTelemetryWidget();
                            ClockTickScheduler.scheduleNextMinuteIfInteractive(CyberdeckApp.this);
                        }
                    }
                    if (LocationManager.MODE_CHANGED_ACTION.equals(act)) {
                        scheduleSectorRefresh();
                    }
                }
            };

            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(rx, filter, Context.RECEIVER_EXPORTED);
            } else {
                registerReceiver(rx, filter);
            }
        } catch (Exception ignored) { }
    }

    private void registerNetworkSync() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return;
            cm.registerDefaultNetworkCallback(new ConnectivityManager.NetworkCallback() {
                @Override public void onAvailable(Network network) { postRefresh(false); }
                @Override public void onLost(Network network) { postRefresh(false); }
                @Override public void onCapabilitiesChanged(Network network, NetworkCapabilities caps) { postRefresh(false); }
            });
        } catch (Exception ignored) { }
    }

    private void postRefresh(boolean immediate) {
        mainHandler.removeCallbacks(debouncedRefresh);
        if (immediate) {
            mainHandler.post(debouncedRefresh);
        } else {
            mainHandler.postDelayed(debouncedRefresh, 200L);
        }
    }

    private final Runnable debouncedRefresh = new Runnable() {
        @Override public void run() {
            refreshQuickToggles();
            refreshBlackwallWidget();
            refreshSignalWidget(false);
        }
    };

    private final Runnable settledRefresh = new Runnable() {
        @Override public void run() { refreshQuickToggles(); }
    };

    private void refreshQuickToggles() {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(this);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(this, QuickTogglesWidgetProvider.class));
            QuickTogglesWidgetProvider.updateAll(this, mgr, ids);
        } catch (Exception ignored) { }
    }

    private final Runnable settledSectorRefresh = new Runnable() {
        @Override public void run() { refreshSectorWidget(); }
    };

    private void scheduleSectorRefresh() {
        refreshSectorWidget();
        mainHandler.removeCallbacks(settledSectorRefresh);
        // When Location turns ON, re-sync once fused GPS/Wi-Fi lock settles so tiles reload automatically
        if (SectorGeoClient.isLocationEnabled(this)) {
            mainHandler.postDelayed(settledSectorRefresh, 2800L);
        }
    }

    private void refreshClockWidget() {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(this);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(this, ClockCalendarWidgetProvider.class));
            ClockCalendarWidgetProvider.updateAll(this, mgr, ids);
        } catch (Exception ignored) { }
    }

    private void refreshAnalogWatchWidget() {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(this);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(this, AnalogWatchWidgetProvider.class));
            AnalogWatchWidgetProvider.updateAll(this, mgr, ids);
        } catch (Exception ignored) { }
    }

    private void refreshAirPodsWidget(boolean scanBle) {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(this);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(this, AirPodsWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                AirPodsWidgetProvider.updateAll(this, mgr, ids);
                if (scanBle) AirPodsWidgetProvider.triggerScanAndRefresh(this);
            }
        } catch (Exception ignored) { }
    }

    private void refreshBlackwallWidget() {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(this);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(this, BlackwallWidgetProvider.class));
            BlackwallWidgetProvider.updateAll(this, mgr, ids);
        } catch (Exception ignored) { }
    }

    private void refreshSignalWidget(boolean allowPing) {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(this);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(this, SignalWidgetProvider.class));
            SignalWidgetProvider.updateAll(this, mgr, ids, allowPing);
        } catch (Exception ignored) { }
    }

    private void refreshHoloChassisWidget() {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(this);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(this, HoloChassisWidgetProvider.class));
            HoloChassisWidgetProvider.updateAll(this, mgr, ids);
        } catch (Exception ignored) { }
    }

    private void refreshOrbitalWorldWidget() {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(this);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(this, OrbitalWorldWidgetProvider.class));
            OrbitalWorldWidgetProvider.updateAll(this, mgr, ids);
        } catch (Exception ignored) { }
    }

    private void refreshAirPodsWidgetThrottled() {
        long now = System.currentTimeMillis();
        if (now - lastAirPodsTickMs < 180_000L) return;
        lastAirPodsTickMs = now;
        refreshAirPodsWidget(false);
    }

    private void refreshTelemetryWidget() {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(this);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(this, TelemetryWidgetProvider.class));
            TelemetryWidgetProvider.updateAll(this, mgr, ids);
        } catch (Exception ignored) { }
    }

    private void refreshQrShardIfCounting() {
        try {
            long until = QrShardStore.revealedUntilMs(this);
            if (until > 0L) {
                if (System.currentTimeMillis() >= until) {
                    QrShardStore.hideNow(this);
                }
                AppWidgetManager mgr = AppWidgetManager.getInstance(this);
                int[] ids = mgr.getAppWidgetIds(new ComponentName(this, QrShardWidgetProvider.class));
                QrShardWidgetProvider.updateAll(this, mgr, ids);
            }
        } catch (Exception ignored) { }
    }

    private void refreshNeuralLoadWidget() {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(this);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(this, NeuralLoadWidgetProvider.class));
            NeuralLoadWidgetProvider.updateAll(this, mgr, ids);
        } catch (Exception ignored) { }
    }

    private void refreshStepsWidgetThrottled() {
        long now = System.currentTimeMillis();
        if (now - lastStepsSyncMs < 180_000L) return;
        lastStepsSyncMs = now;
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(this);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(this, StepsWidgetProvider.class));
            StepsWidgetProvider.refresh(this, mgr, ids);
        } catch (Exception ignored) { }
    }

    private void refreshSectorWidget() {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(this);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(this, SectorMapWidgetProvider.class));
            SectorMapWidgetProvider.updateAll(this, mgr, ids, true);
        } catch (Exception ignored) { }
    }
}
