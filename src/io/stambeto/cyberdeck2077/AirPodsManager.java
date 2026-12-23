package io.stambeto.cyberdeck2077;

import android.Manifest;
import android.bluetooth.BluetoothA2dp;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothClass;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.BluetoothSocket;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanFilter;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelUuid;
import android.os.SystemClock;
import android.util.SparseArray;
import android.view.KeyEvent;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Collections;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Universal Bluetooth Earbuds & Headphones engine supporting EVERY brand:
 * - CMF by Nothing / Nothing Ear: Native RFCOMM NT-Link (L/R/Case % + Charging + real 1-tap ANC/Ambient/Off)
 * - Sony (WF/WH-1000XM), Skullcandy Rail, Bose, JBL, Samsung, Pixel, generic BT:
 *   Android Bluetooth battery broadcasts + BLE GATT Battery Service (0x180F/0x2A19) + Play/Pause & Volume
 * - Apple AirPods / Beats: BLE 0x004C L/R/Case % + Charging + HFP battery + Play/Pause & Volume
 */
public final class AirPodsManager {
    private static final String PREFS = "cyber_airpods_prefs";
    private static final int APPLE_MFR_ID = 0x004C;

    // Standard Android Bluetooth HFP battery level broadcast
    public static final String ACTION_BT_BATTERY_CHANGED =
            "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED";
    public static final String EXTRA_BT_BATTERY_LEVEL =
            "android.bluetooth.device.extra.BATTERY_LEVEL";

    // Nothing / CMF NT-Link RFCOMM SPP UUID
    private static final UUID NOTHING_SPP_UUID = UUID.fromString("aeac4a03-dff5-498f-843a-34487cf133eb");
    // Standard Bluetooth SIG GATT Battery Service & Characteristic (works on Sony, Rail, JBL, Bose, etc.)
    private static final UUID GATT_BATTERY_SERVICE = UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb");
    private static final UUID GATT_BATTERY_LEVEL   = UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb");

    // Nothing / CMF RFCOMM Command IDs
    private static final int NT_CMD_READ_BATTERY = 0xC007;
    private static final int NT_RSP_BATTERY      = 0x4007;
    private static final int NT_CMD_READ_ANC     = 0xC01E;
    private static final int NT_RSP_ANC          = 0x401E;
    private static final int NT_CMD_SET_ANC      = 0xF00F;

    public static final int PROTO_GENERIC_BT    = 0;
    public static final int PROTO_NOTHING_CMF   = 1;
    public static final int PROTO_APPLE_AIRPODS = 2;

    public static final int MODE_OFF = 1;
    public static final int MODE_ANC = 2;
    public static final int MODE_TRANSPARENCY = 3;

    private static volatile boolean scanning = false;
    private static volatile int ntSeq = 1;
    private static final Object RFCOMM_LOCK = new Object();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static final class State {
        public boolean btPermissionGranted;
        public boolean btEnabled;
        public boolean connected;
        public int protocol;      // PROTO_NOTHING_CMF / PROTO_APPLE_AIRPODS / PROTO_GENERIC_BT
        public String brandTag;   // Short header tag: "CMF", "SONY", "RAIL", "PODS", "BUDS"
        public String deviceName;
        public String deviceAddress;
        public int mainPct;       // Single unified battery % (0..100 or -1)
        public int leftPct;       // -1 if unknown
        public int rightPct;      // -1 if unknown
        public int casePct;       // -1 if unknown
        public boolean leftCharging;
        public boolean rightCharging;
        public boolean caseCharging;
        public int mode;          // MODE_OFF / MODE_ANC / MODE_TRANSPARENCY (for CMF/Nothing)
        public int volumePct;     // 0..100
        public boolean musicPlaying;
        public String statusNote;
        public long updatedMs;

        public boolean hasSplitBattery() {
            return leftPct >= 0 || rightPct >= 0 || casePct >= 0;
        }

        public int heroBatteryPct() {
            if (leftPct >= 0 && rightPct >= 0) return Math.min(leftPct, rightPct);
            if (leftPct >= 0) return leftPct;
            if (rightPct >= 0) return rightPct;
            if (mainPct >= 0) return mainPct;
            if (casePct >= 0) return casePct;
            return -1;
        }

        public boolean anyCharging() {
            return leftCharging || rightCharging || caseCharging;
        }
    }

    private AirPodsManager() {}

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean hasBluetoothPermissions(Context ctx) {
        if (Build.VERSION.SDK_INT >= 31) {
            return ctx.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
                    && ctx.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED;
        }
        return ctx.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    /** Called when Android broadcasts android.bluetooth.device.action.BATTERY_LEVEL_CHANGED for ANY BT device! */
    public static void handleSystemBatteryBroadcast(Context ctx, Intent intent) {
        if (intent == null) return;
        int level = intent.getIntExtra(EXTRA_BT_BATTERY_LEVEL, -1);
        BluetoothDevice dev = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
        if (level < 0 || level > 100) return;

        // Ignore battery broadcasts from non-audio wearables (e.g. smartwatches) or unrelated BT devices
        if (dev != null && isWearableOnlyDevice(dev)) return;
        String activeAddr = findActiveAudioAddress(ctx);
        if (dev != null && activeAddr != null && !activeAddr.isEmpty()) {
            String devAddr = dev.getAddress();
            if (devAddr != null && !devAddr.equalsIgnoreCase(activeAddr)) return;
        }

        SharedPreferences.Editor ed = prefs(ctx).edit();
        ed.putInt("main_pct", level);
        ed.putLong("updated_ms", System.currentTimeMillis());
        if (dev != null) {
            try {
                String addr = dev.getAddress();
                String name = hasBluetoothPermissions(ctx) ? dev.getName() : null;
                if (addr != null) ed.putString("last_bat_addr", addr);
                if (name != null && !name.trim().isEmpty()) {
                    ed.putString("last_bat_name", name.trim());
                }
            } catch (SecurityException ignored) { }
        }
        ed.apply();
    }

    /**
     * Handles ACL/A2DP/Adapter state broadcasts. Clears persisted battery immediately on disconnect/BT-off
     * so stale readings never linger. Returns true if a disconnect/teardown occurred and a delayed re-check is needed.
     */
    public static boolean handleConnectionBroadcast(Context ctx, Intent intent) {
        if (intent == null) return false;
        String action = intent.getAction();
        if (BluetoothAdapter.ACTION_STATE_CHANGED.equals(action)) {
            int state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1);
            if (state == BluetoothAdapter.STATE_OFF || state == BluetoothAdapter.STATE_TURNING_OFF) {
                clearPersistedBattery(ctx);
                return true;
            }
            return false;
        }
        if (BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED.equals(action)) {
            int state = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1);
            if (state == BluetoothProfile.STATE_DISCONNECTED || state == BluetoothProfile.STATE_DISCONNECTING) {
                BluetoothDevice dev = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
                clearBatteryIfMatchesOrNoAudio(ctx, dev);
                return true;
            }
            return false;
        }
        if (BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(action)) {
            BluetoothDevice dev = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
            clearBatteryIfMatchesOrNoAudio(ctx, dev);
            return true;
        }
        return false;
    }

    public static void clearPersistedBattery(Context ctx) {
        prefs(ctx).edit()
                .putInt("main_pct", -1)
                .putInt("left_pct", -1)
                .putInt("right_pct", -1)
                .putInt("case_pct", -1)
                .putBoolean("left_chg", false)
                .putBoolean("right_chg", false)
                .putBoolean("case_chg", false)
                .putString("note", "STANDBY")
                .apply();
    }

    private static void clearBatteryIfMatchesOrNoAudio(Context ctx, BluetoothDevice dev) {
        SharedPreferences p = prefs(ctx);
        String savedAddr = p.getString("addr", "");
        String lastBatAddr = p.getString("last_bat_addr", "");
        String devAddr = dev != null ? dev.getAddress() : null;
        boolean matches = (devAddr == null)
                || (!savedAddr.isEmpty() && devAddr.equalsIgnoreCase(savedAddr))
                || (!lastBatAddr.isEmpty() && devAddr.equalsIgnoreCase(lastBatAddr));
        if (matches || findActiveAudioAddress(ctx) == null) {
            clearPersistedBattery(ctx);
        }
    }

    private static boolean isWearableOnlyDevice(BluetoothDevice dev) {
        if (dev == null) return false;
        try {
            BluetoothClass bc = dev.getBluetoothClass();
            if (bc == null) return false;
            int major = bc.getMajorDeviceClass();
            return major == BluetoothClass.Device.Major.WEARABLE
                    || major == BluetoothClass.Device.Major.PERIPHERAL
                    || major == BluetoothClass.Device.Major.COMPUTER
                    || major == BluetoothClass.Device.Major.PHONE;
        } catch (SecurityException ignored) {
            return false;
        }
    }

    private static String findActiveAudioAddress(Context ctx) {
        AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return null;
        AudioDeviceInfo[] outs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS);
        for (AudioDeviceInfo dev : outs) {
            int type = dev.getType();
            if (type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || type == AudioDeviceInfo.TYPE_BLE_HEADSET) {
                String addr = dev.getAddress();
                if (addr != null && !addr.isEmpty()) return addr;
                CharSequence pn = dev.getProductName();
                return pn != null ? pn.toString() : "";
            }
        }
        return null;
    }

    /**
     * Pure-Java connection attribution guard so unrelated BT devices (e.g. smartwatch HFP)
     * never falsely mark disconnected earbuds as connected.
     */
    static boolean resolveAudioConnected(boolean btEnabled,
                                         boolean hasA2dpOrBleOutput,
                                         boolean hasVerifiedScoAudio,
                                         boolean a2dpProfileConnected,
                                         boolean matchedNonWearableAudio) {
        if (!btEnabled) return false;
        if (hasA2dpOrBleOutput) return true;
        if (hasVerifiedScoAudio) return true;
        return a2dpProfileConnected && matchedNonWearableAudio;
    }

    private static boolean looksLikeNothingOrCmf(String name, BluetoothDevice dev) {
        if (dev != null) {
            try {
                ParcelUuid[] uuids = dev.getUuids();
                if (uuids != null) {
                    for (ParcelUuid pu : uuids) {
                        if (pu != null && NOTHING_SPP_UUID.equals(pu.getUuid())) return true;
                    }
                }
            } catch (SecurityException ignored) { }
        }
        if (name == null) return false;
        String low = name.toLowerCase(Locale.US);
        return low.contains("cmf") || low.contains("nothing") || low.contains("ear (")
                || low.contains("ear(1)") || low.contains("ear(2)") || low.contains("ear (a)");
    }

    private static boolean looksLikeAirPods(String name) {
        if (name == null) return false;
        String low = name.toLowerCase(Locale.US);
        return low.contains("airpod") || low.contains("beats");
    }

    private static String detectBrandTag(String name, int proto) {
        if (name != null) {
            String low = name.toLowerCase(Locale.US);
            if (low.contains("cmf")) return "CMF";
            if (low.contains("nothing") || low.contains("ear (")) return "NOTHING";
            if (low.contains("sony") || low.contains("wf-") || low.contains("wh-") || low.contains("linkbuds")) return "SONY";
            if (low.contains("rail") || low.contains("skull") || low.contains("crusher") || low.contains("indy")) return "RAIL";
            if (low.contains("airpod")) return "AIRPODS";
            if (low.contains("beats")) return "BEATS";
            if (low.contains("galaxy") || low.contains("buds")) return "BUDS";
            if (low.contains("jbl")) return "JBL";
            if (low.contains("bose")) return "BOSE";
            if (low.contains("pixel")) return "PIXEL";
            if (low.contains("sennheiser") || low.contains("momentum")) return "SENN";
            if (low.contains("soundcore") || low.contains("anker")) return "ANKER";
            if (low.contains("marshall")) return "MARSHALL";
        }
        if (proto == PROTO_NOTHING_CMF) return "CMF";
        if (proto == PROTO_APPLE_AIRPODS) return "AIRPODS";
        return "BUDS";
    }

    public static State readState(Context ctx) {
        State st = new State();
        st.btPermissionGranted = hasBluetoothPermissions(ctx);

        AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
        if (am != null) {
            int max = Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
            int cur = am.getStreamVolume(AudioManager.STREAM_MUSIC);
            st.volumePct = Math.round((cur * 100f) / max);
            st.musicPlaying = am.isMusicActive();
        }

        SharedPreferences p = prefs(ctx);
        st.mainPct = p.getInt("main_pct", -1);
        st.leftPct = p.getInt("left_pct", -1);
        st.rightPct = p.getInt("right_pct", -1);
        st.casePct = p.getInt("case_pct", -1);
        st.leftCharging = p.getBoolean("left_chg", false);
        st.rightCharging = p.getBoolean("right_chg", false);
        st.caseCharging = p.getBoolean("case_chg", false);
        st.mode = p.getInt("mode", MODE_ANC);
        st.statusNote = p.getString("note", "STANDBY");
        st.updatedMs = p.getLong("updated_ms", 0L);

        long ageMs = System.currentTimeMillis() - st.updatedMs;

        BluetoothManager bm = (BluetoothManager) ctx.getSystemService(Context.BLUETOOTH_SERVICE);
        BluetoothAdapter adapter = bm != null ? bm.getAdapter() : BluetoothAdapter.getDefaultAdapter();
        st.btEnabled = adapter != null && adapter.isEnabled();

        // Detect active Bluetooth stereo audio output (A2DP / BLE Headset first; SCO only if verified audio)
        String activeAudioName = null;
        String activeAudioAddr = null;
        boolean hasA2dpOrBleOutput = false;
        String scoAudioName = null;
        String scoAudioAddr = null;
        if (am != null) {
            AudioDeviceInfo[] outs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS);
            for (AudioDeviceInfo dev : outs) {
                int type = dev.getType();
                if (type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
                        || type == AudioDeviceInfo.TYPE_BLE_HEADSET) {
                    hasA2dpOrBleOutput = true;
                    CharSequence pn = dev.getProductName();
                    if (pn != null && pn.length() > 0) activeAudioName = pn.toString().trim();
                    String addr = dev.getAddress();
                    if (addr != null && !addr.isEmpty()) activeAudioAddr = addr;
                    break;
                } else if (type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO && scoAudioName == null) {
                    CharSequence pn = dev.getProductName();
                    if (pn != null && pn.length() > 0) scoAudioName = pn.toString().trim();
                    String addr = dev.getAddress();
                    if (addr != null && !addr.isEmpty()) scoAudioAddr = addr;
                }
            }
        }

        String matchedName = null;
        String matchedAddr = null;
        int matchedProto = PROTO_GENERIC_BT;
        boolean hasVerifiedScoAudio = false;
        boolean a2dpConn = false;
        boolean matchedNonWearableAudio = false;

        if (st.btPermissionGranted && st.btEnabled && adapter != null) {
            try {
                a2dpConn = adapter.getProfileConnectionState(BluetoothProfile.A2DP)
                        == BluetoothProfile.STATE_CONNECTED;

                Set<BluetoothDevice> bonded = adapter.getBondedDevices();
                if (bonded != null) {
                    // 1) Match active A2DP/BLE audio device by exact address or product name
                    if (hasA2dpOrBleOutput) {
                        for (BluetoothDevice d : bonded) {
                            String n = d.getName();
                            String a = d.getAddress();
                            boolean addrMatch = activeAudioAddr != null && a != null && a.equalsIgnoreCase(activeAudioAddr);
                            boolean nameMatch = activeAudioName != null && n != null && n.equalsIgnoreCase(activeAudioName);
                            if (addrMatch || nameMatch) {
                                matchedName = n != null ? n : activeAudioName;
                                matchedAddr = a;
                                matchedNonWearableAudio = !isWearableOnlyDevice(d);
                                if (looksLikeNothingOrCmf(matchedName, d)) matchedProto = PROTO_NOTHING_CMF;
                                else if (looksLikeAirPods(matchedName)) matchedProto = PROTO_APPLE_AIRPODS;
                                else matchedProto = PROTO_GENERIC_BT;
                                break;
                            }
                        }
                    }
                    // 2) If no A2DP/BLE output, check SCO only if it belongs to a real non-wearable audio device
                    if (matchedAddr == null && (scoAudioAddr != null || scoAudioName != null)) {
                        for (BluetoothDevice d : bonded) {
                            if (isWearableOnlyDevice(d)) continue;
                            String n = d.getName();
                            String a = d.getAddress();
                            boolean addrMatch = scoAudioAddr != null && a != null && a.equalsIgnoreCase(scoAudioAddr);
                            boolean nameMatch = scoAudioName != null && n != null && n.equalsIgnoreCase(scoAudioName);
                            if (addrMatch || nameMatch) {
                                matchedName = n != null ? n : scoAudioName;
                                matchedAddr = a;
                                hasVerifiedScoAudio = true;
                                matchedNonWearableAudio = true;
                                if (looksLikeNothingOrCmf(matchedName, d)) matchedProto = PROTO_NOTHING_CMF;
                                else if (looksLikeAirPods(matchedName)) matchedProto = PROTO_APPLE_AIRPODS;
                                else matchedProto = PROTO_GENERIC_BT;
                                break;
                            }
                        }
                    }
                    // 3) If disconnected, display the last used paired earbuds cleanly (without marking connected!)
                    if (matchedAddr == null) {
                        String lastAddr = p.getString("addr", "");
                        for (BluetoothDevice d : bonded) {
                            if (lastAddr.equals(d.getAddress()) && d.getName() != null) {
                                matchedName = d.getName();
                                matchedAddr = d.getAddress();
                                if (looksLikeNothingOrCmf(matchedName, d)) matchedProto = PROTO_NOTHING_CMF;
                                else if (looksLikeAirPods(matchedName)) matchedProto = PROTO_APPLE_AIRPODS;
                                else matchedProto = PROTO_GENERIC_BT;
                                break;
                            }
                        }
                    }
                }
            } catch (SecurityException ignored) { }
        }

        st.connected = resolveAudioConnected(
                st.btEnabled, hasA2dpOrBleOutput, hasVerifiedScoAudio, a2dpConn, matchedNonWearableAudio);

        String prevAddr = p.getString("addr", "");
        if (matchedAddr != null && !matchedAddr.isEmpty() && !matchedAddr.equals(prevAddr)) {
            // Switched to a different pair of earbuds — clear stale split readings from previous pair
            st.leftPct = -1;
            st.rightPct = -1;
            st.casePct = -1;
            if (!matchedAddr.equals(p.getString("last_bat_addr", ""))) {
                st.mainPct = -1;
            }
            p.edit()
                    .putString("addr", matchedAddr)
                    .putInt("protocol", matchedProto)
                    .putInt("left_pct", -1).putInt("right_pct", -1).putInt("case_pct", -1)
                    .apply();
        }

        if (matchedName != null && !matchedName.isEmpty()) {
            st.deviceName = matchedName;
            st.deviceAddress = matchedAddr;
            st.protocol = matchedProto;
        } else if (activeAudioName != null && !activeAudioName.isEmpty()) {
            st.deviceName = activeAudioName;
            st.deviceAddress = activeAudioAddr != null ? activeAudioAddr : "";
            if (looksLikeNothingOrCmf(activeAudioName, null)) st.protocol = PROTO_NOTHING_CMF;
            else if (looksLikeAirPods(activeAudioName)) st.protocol = PROTO_APPLE_AIRPODS;
            else st.protocol = PROTO_GENERIC_BT;
        } else {
            String lastBatName = p.getString("last_bat_name", "");
            st.deviceName = !lastBatName.isEmpty() ? lastBatName : "NO AUDIO LINK";
            st.deviceAddress = prevAddr;
            st.protocol = p.getInt("protocol", PROTO_GENERIC_BT);
        }

        st.brandTag = detectBrandTag(st.deviceName, st.protocol);

        if (!st.btPermissionGranted) {
            st.statusNote = "GRANT BT";
        } else if (!st.btEnabled) {
            st.connected = false;
            st.mainPct = -1;
            st.leftPct = -1;
            st.rightPct = -1;
            st.casePct = -1;
            st.leftCharging = false;
            st.rightCharging = false;
            st.caseCharging = false;
            st.statusNote = "BT OFF";
        } else if (scanning) {
            st.statusNote = "SYNCING...";
        } else if (!st.connected) {
            // Never retain stale battery readings once earbuds are disconnected
            if (st.mainPct >= 0 || st.leftPct >= 0 || st.rightPct >= 0 || st.casePct >= 0) {
                clearPersistedBattery(ctx);
            }
            st.mainPct = -1;
            st.leftPct = -1;
            st.rightPct = -1;
            st.casePct = -1;
            st.leftCharging = false;
            st.rightCharging = false;
            st.caseCharging = false;
            st.statusNote = "STANDBY";
        } else {
            if (st.protocol == PROTO_NOTHING_CMF) {
                String n = p.getString("note", "NT-LINK");
                st.statusNote = (n == null || "STANDBY".equals(n) || "BT OFF".equals(n)) ? "NT-LINK" : n;
            } else if (st.protocol == PROTO_APPLE_AIRPODS) {
                st.statusNote = st.hasSplitBattery() ? "BLE LIVE" : "BT LINK";
            } else {
                st.statusNote = st.mainPct >= 0 ? "BT LIVE" : "BT LINK";
            }
        }
        return st;
    }

    public static void adjustVolume(Context ctx, int delta) {
        try {
            AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            int dir = delta > 0 ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER;
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, 0);
        } catch (Exception ignored) { }
    }

    /** Universal Play/Pause toggle working on ALL earbuds (Sony, Rail, Bose, JBL, AirPods, etc.). */
    public static void togglePlayPause(Context ctx) {
        try {
            AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            long now = SystemClock.uptimeMillis();
            am.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, 0));
            am.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, 0));
        } catch (Exception ignored) { }
    }

    /** Cycles CMF/Nothing ANC mode: ANC -> AMBIENT -> OFF -> ANC. */
    public static void cycleNothingAncMode(final Context ctx, final Runnable onDone) {
        State st = readState(ctx);
        int next;
        if (st.mode == MODE_ANC) next = MODE_TRANSPARENCY;
        else if (st.mode == MODE_TRANSPARENCY) next = MODE_OFF;
        else next = MODE_ANC;
        requestListeningMode(ctx, next, onDone);
    }

    /**
     * Universal sync dispatcher:
     * 1) CMF/Nothing connected -> RFCOMM NT-Link Battery + ANC poll
     * 2) Apple AirPods -> BLE 0x004C proximity battery scan
     * 3) Any other earbuds (Sony, Skullcandy Rail, JBL, Bose, etc.) -> Standard BLE GATT 0x180F Battery read!
     */
    public static void triggerBleScan(final Context ctx, final Runnable onDone) {
        if (!hasBluetoothPermissions(ctx)) {
            if (onDone != null) MAIN.post(onDone);
            return;
        }
        final State st = readState(ctx);
        if (!st.btEnabled) {
            if (onDone != null) MAIN.post(onDone);
            return;
        }
        if (st.protocol == PROTO_NOTHING_CMF && st.connected
                && st.deviceAddress != null && !st.deviceAddress.isEmpty()) {
            pollNothingRfcomm(ctx, st.deviceAddress, onDone);
        } else if (st.protocol == PROTO_APPLE_AIRPODS) {
            startAppleBleScan(ctx, onDone);
        } else if (st.connected && st.deviceAddress != null && !st.deviceAddress.isEmpty()) {
            readGattBattery(ctx, st.deviceAddress, onDone);
        } else {
            if (onDone != null) MAIN.post(onDone);
        }
    }

    /** Reads standard Bluetooth SIG GATT Battery Service (0x180F / 0x2A19) for Sony, Rail, Bose, JBL, etc. */
    private static void readGattBattery(final Context ctx, final String addr, final Runnable onDone) {
        if (scanning) {
            if (onDone != null) MAIN.post(onDone);
            return;
        }
        scanning = true;
        try {
            BluetoothManager bm = (BluetoothManager) ctx.getSystemService(Context.BLUETOOTH_SERVICE);
            BluetoothAdapter adapter = bm != null ? bm.getAdapter() : BluetoothAdapter.getDefaultAdapter();
            if (adapter == null) {
                scanning = false;
                if (onDone != null) MAIN.post(onDone);
                return;
            }
            BluetoothDevice dev = adapter.getRemoteDevice(addr);
            final BluetoothGatt[] holder = new BluetoothGatt[1];
            final boolean[] finished = {false};

            final Runnable finish = new Runnable() {
                @Override public void run() {
                    if (finished[0]) return;
                    finished[0] = true;
                    scanning = false;
                    if (holder[0] != null) {
                        try { holder[0].disconnect(); holder[0].close(); } catch (Exception ignored) { }
                    }
                    if (onDone != null) MAIN.post(onDone);
                }
            };

            BluetoothGattCallback cb = new BluetoothGattCallback() {
                @Override public void onConnectionStateChange(BluetoothGatt gatt, int status, int newState) {
                    if (newState == BluetoothProfile.STATE_CONNECTED) {
                        try { gatt.discoverServices(); } catch (SecurityException e) { finish.run(); }
                    } else {
                        finish.run();
                    }
                }

                @Override public void onServicesDiscovered(BluetoothGatt gatt, int status) {
                    try {
                        BluetoothGattService svc = gatt.getService(GATT_BATTERY_SERVICE);
                        if (svc != null) {
                            BluetoothGattCharacteristic ch = svc.getCharacteristic(GATT_BATTERY_LEVEL);
                            if (ch != null && gatt.readCharacteristic(ch)) return;
                        }
                    } catch (SecurityException ignored) { }
                    finish.run();
                }

                @Override public void onCharacteristicRead(BluetoothGatt gatt,
                                                           BluetoothGattCharacteristic ch, int status) {
                    if (status == BluetoothGatt.GATT_SUCCESS && ch != null) {
                        byte[] val = ch.getValue();
                        if (val != null && val.length > 0) {
                            int pct = val[0] & 0xFF;
                            if (pct <= 100) {
                                prefs(ctx).edit()
                                        .putInt("main_pct", pct)
                                        .putString("last_bat_addr", addr)
                                        .putLong("updated_ms", System.currentTimeMillis())
                                        .apply();
                            }
                        }
                    }
                    finish.run();
                }
            };

            holder[0] = dev.connectGatt(ctx.getApplicationContext(), false, cb, BluetoothDevice.TRANSPORT_LE);
            MAIN.postDelayed(finish, 3500L);
        } catch (Exception e) {
            scanning = false;
            if (onDone != null) MAIN.post(onDone);
        }
    }

    private static void pollNothingRfcomm(final Context ctx, final String addr, final Runnable onDone) {
        if (scanning) {
            if (onDone != null) MAIN.post(onDone);
            return;
        }
        scanning = true;
        new Thread(new Runnable() {
            @Override public void run() {
                synchronized (RFCOMM_LOCK) {
                    BluetoothSocket sock = null;
                    try {
                        sock = openNothingSocket(ctx, addr);
                        if (sock != null) {
                            OutputStream os = sock.getOutputStream();
                            InputStream is = sock.getInputStream();

                            os.write(buildNothingFrame(NT_CMD_READ_BATTERY, new byte[0]));
                            os.flush();
                            boolean gotBat = readNothingResponses(ctx, is, 900L);

                            os.write(buildNothingFrame(NT_CMD_READ_ANC, new byte[0]));
                            os.flush();
                            boolean gotAnc = readNothingResponses(ctx, is, 900L);

                            prefs(ctx).edit()
                                    .putString("note", (gotBat || gotAnc) ? "NT-LINK" : "BT LINK")
                                    .putLong("updated_ms", System.currentTimeMillis())
                                    .apply();
                        } else {
                            prefs(ctx).edit().putString("note", "CLOSE NOTHING X").apply();
                        }
                    } catch (Exception e) {
                        prefs(ctx).edit().putString("note", "NT BUSY").apply();
                    } finally {
                        closeQuietly(sock);
                        scanning = false;
                        if (onDone != null) MAIN.post(onDone);
                    }
                }
            }
        }).start();
    }

    private static void startAppleBleScan(final Context ctx, final Runnable onDone) {
        BluetoothManager bm = (BluetoothManager) ctx.getSystemService(Context.BLUETOOTH_SERVICE);
        BluetoothAdapter adapter = bm != null ? bm.getAdapter() : BluetoothAdapter.getDefaultAdapter();
        if (adapter == null || !adapter.isEnabled()) {
            if (onDone != null) MAIN.post(onDone);
            return;
        }
        final BluetoothLeScanner scanner = adapter.getBluetoothLeScanner();
        if (scanner == null || scanning) {
            if (onDone != null) MAIN.post(onDone);
            return;
        }

        scanning = true;
        final ScanCallback callback = new ScanCallback() {
            @Override public void onScanResult(int callbackType, ScanResult result) {
                parseAppleAdvertisement(ctx, result);
            }
        };

        try {
            ScanFilter filter = new ScanFilter.Builder()
                    .setManufacturerData(APPLE_MFR_ID, new byte[]{0x07}, new byte[]{(byte) 0xFF})
                    .build();
            ScanSettings settings = new ScanSettings.Builder()
                    .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                    .build();
            scanner.startScan(Collections.singletonList(filter), settings, callback);
        } catch (Exception e) {
            scanning = false;
            if (onDone != null) MAIN.post(onDone);
            return;
        }

        MAIN.postDelayed(new Runnable() {
            @Override public void run() {
                try { scanner.stopScan(callback); } catch (Exception ignored) { }
                scanning = false;
                if (onDone != null) onDone.run();
            }
        }, 2800L);
    }

    private static boolean parseAppleAdvertisement(Context ctx, ScanResult result) {
        if (result == null || result.getScanRecord() == null) return false;
        SparseArray<byte[]> mfr = result.getScanRecord().getManufacturerSpecificData();
        if (mfr == null) return false;
        byte[] data = mfr.get(APPLE_MFR_ID);
        if (data == null || data.length < 8 || (data[0] & 0xFF) != 0x07) return false;
        if (result.getRssi() < -82) return false;

        boolean flipped = ((data[5] & 0xFF) & 0x20) != 0;
        int b6 = data[6] & 0xFF;
        int leftRaw = flipped ? (b6 & 0x0F) : ((b6 >> 4) & 0x0F);
        int rightRaw = flipped ? ((b6 >> 4) & 0x0F) : (b6 & 0x0F);
        int b7 = data[7] & 0xFF;
        int caseRaw = b7 & 0x0F;
        int chgFlags = (b7 >> 4) & 0x0F;

        int leftPct = (leftRaw <= 10) ? leftRaw * 10 : -1;
        int rightPct = (rightRaw <= 10) ? rightRaw * 10 : -1;
        int casePct = (caseRaw <= 10) ? caseRaw * 10 : -1;

        boolean chg1 = (chgFlags & 0x01) != 0;
        boolean chg2 = (chgFlags & 0x02) != 0;
        prefs(ctx).edit()
                .putInt("protocol", PROTO_APPLE_AIRPODS)
                .putInt("left_pct", leftPct)
                .putInt("right_pct", rightPct)
                .putInt("case_pct", casePct)
                .putBoolean("left_chg", flipped ? chg2 : chg1)
                .putBoolean("right_chg", flipped ? chg1 : chg2)
                .putBoolean("case_chg", (chgFlags & 0x04) != 0)
                .putLong("updated_ms", System.currentTimeMillis())
                .apply();
        return true;
    }

    public static void requestListeningMode(final Context ctx, final int mode, final Runnable onDone) {
        prefs(ctx).edit().putInt("mode", mode).apply();
        final State st = readState(ctx);
        if (!st.btPermissionGranted || !st.btEnabled || !st.connected
                || st.deviceAddress == null || st.deviceAddress.isEmpty()) {
            if (onDone != null) MAIN.post(onDone);
            return;
        }
        if (st.protocol != PROTO_NOTHING_CMF) {
            if (onDone != null) MAIN.post(onDone);
            return;
        }
        new Thread(new Runnable() {
            @Override public void run() {
                synchronized (RFCOMM_LOCK) {
                    BluetoothSocket sock = null;
                    boolean ok = false;
                    try {
                        sock = openNothingSocket(ctx, st.deviceAddress);
                        if (sock != null) {
                            OutputStream os = sock.getOutputStream();
                            InputStream is = sock.getInputStream();
                            byte ntMode = (mode == MODE_ANC) ? (byte) 0x01
                                    : (mode == MODE_TRANSPARENCY ? (byte) 0x07 : (byte) 0x05);
                            os.write(buildNothingFrame(NT_CMD_SET_ANC, new byte[]{0x01, ntMode, 0x00}));
                            os.flush();
                            ok = true;
                            readNothingResponses(ctx, is, 400L);
                            os.write(buildNothingFrame(NT_CMD_READ_BATTERY, new byte[0]));
                            os.flush();
                            readNothingResponses(ctx, is, 600L);
                        }
                    } catch (Exception ignored) {
                        ok = false;
                    } finally {
                        closeQuietly(sock);
                    }
                    String tag = mode == MODE_ANC ? "ANC ON" : (mode == MODE_TRANSPARENCY ? "AMBIENT" : "ANC OFF");
                    prefs(ctx).edit()
                            .putString("note", ok ? tag : "CLOSE NOTHING X")
                            .putLong("updated_ms", System.currentTimeMillis())
                            .apply();
                    if (onDone != null) MAIN.post(onDone);
                }
            }
        }).start();
    }

    private static BluetoothSocket openNothingSocket(Context ctx, String addr) {
        try {
            BluetoothManager bm = (BluetoothManager) ctx.getSystemService(Context.BLUETOOTH_SERVICE);
            BluetoothAdapter adapter = bm != null ? bm.getAdapter() : BluetoothAdapter.getDefaultAdapter();
            if (adapter == null) return null;
            BluetoothDevice dev = adapter.getRemoteDevice(addr);
            try {
                BluetoothSocket s = dev.createRfcommSocketToServiceRecord(NOTHING_SPP_UUID);
                s.connect();
                return s;
            } catch (Exception first) {
                BluetoothSocket s2 = dev.createInsecureRfcommSocketToServiceRecord(NOTHING_SPP_UUID);
                s2.connect();
                return s2;
            }
        } catch (Exception e) {
            return null;
        }
    }

    static byte[] buildNothingFrame(int cmd, byte[] payload) {
        int pLen = payload == null ? 0 : payload.length;
        byte[] frame = new byte[8 + pLen + 2];
        frame[0] = 0x55;
        frame[1] = 0x60;
        frame[2] = 0x01;
        frame[3] = (byte) (cmd & 0xFF);
        frame[4] = (byte) ((cmd >> 8) & 0xFF);
        frame[5] = (byte) (pLen & 0xFF);
        frame[6] = 0x00;
        frame[7] = (byte) ((ntSeq++) & 0xFF);
        if (pLen > 0) System.arraycopy(payload, 0, frame, 8, pLen);
        int crc = crc16Modbus(frame, 0, 8 + pLen);
        frame[8 + pLen] = (byte) (crc & 0xFF);
        frame[8 + pLen + 1] = (byte) ((crc >> 8) & 0xFF);
        return frame;
    }

    static int crc16Modbus(byte[] data, int off, int len) {
        int crc = 0xFFFF;
        for (int i = off; i < off + len; i++) {
            crc ^= (data[i] & 0xFF);
            for (int b = 0; b < 8; b++) {
                crc = ((crc & 1) != 0) ? ((crc >>> 1) ^ 0xA001) : (crc >>> 1);
            }
        }
        return crc & 0xFFFF;
    }

    private static boolean readNothingResponses(Context ctx, InputStream is, long timeoutMs) {
        boolean parsedAny = false;
        byte[] buf = new byte[256];
        int total = 0;
        long deadline = System.currentTimeMillis() + timeoutMs;
        try {
            while (System.currentTimeMillis() < deadline && total < buf.length) {
                int avail = is.available();
                if (avail > 0) {
                    int n = is.read(buf, total, Math.min(avail, buf.length - total));
                    if (n > 0) {
                        total += n;
                        if (parseNothingFrames(ctx, buf, total)) {
                            parsedAny = true;
                            deadline = Math.min(deadline, System.currentTimeMillis() + 120L);
                        }
                    }
                } else {
                    Thread.sleep(25L);
                }
            }
        } catch (Exception ignored) { }
        return parsedAny;
    }

    private static boolean parseNothingFrames(Context ctx, byte[] buf, int len) {
        boolean handled = false;
        int i = 0;
        while (i + 10 <= len) {
            if ((buf[i] & 0xFF) == 0x55 && (buf[i + 1] & 0xFF) == 0x60) {
                int cmd = (buf[i + 3] & 0xFF) | ((buf[i + 4] & 0xFF) << 8);
                int pLen = buf[i + 5] & 0xFF;
                int frameLen = 8 + pLen + 2;
                if (i + frameLen > len) break;
                if (cmd == NT_RSP_BATTERY && pLen >= 3) {
                    parseNothingBatteryPayload(ctx, buf, i + 8, pLen);
                    handled = true;
                } else if (cmd == NT_RSP_ANC && pLen >= 2) {
                    parseNothingAncPayload(ctx, buf, i + 8, pLen);
                    handled = true;
                }
                i += frameLen;
            } else {
                i++;
            }
        }
        return handled;
    }

    private static void parseNothingBatteryPayload(Context ctx, byte[] buf, int off, int pLen) {
        int count = buf[off] & 0xFF;
        SharedPreferences.Editor ed = prefs(ctx).edit();
        int left = -1, right = -1, box = -1;
        boolean lChg = false, rChg = false, cChg = false;
        for (int k = 0; k < count && (1 + k * 2 + 1) < pLen; k++) {
            int devId = buf[off + 1 + k * 2] & 0xFF;
            int raw = buf[off + 2 + k * 2] & 0xFF;
            boolean chg = (raw & 0x80) != 0;
            int pct = raw & 0x7F;
            if (pct > 100) pct = -1;
            if (devId == 0x02) { left = pct; lChg = chg; }
            else if (devId == 0x03) { right = pct; rChg = chg; }
            else if (devId == 0x04) { box = pct; cChg = chg; }
        }
        if (left >= 0) ed.putInt("left_pct", left).putBoolean("left_chg", lChg);
        if (right >= 0) ed.putInt("right_pct", right).putBoolean("right_chg", rChg);
        if (box >= 0) ed.putInt("case_pct", box).putBoolean("case_chg", cChg);
        ed.putLong("updated_ms", System.currentTimeMillis()).apply();
    }

    private static void parseNothingAncPayload(Context ctx, byte[] buf, int off, int pLen) {
        int rawMode = buf[off + 1] & 0xFF;
        int mapped;
        if (rawMode == 0x05) mapped = MODE_OFF;
        else if (rawMode == 0x07) mapped = MODE_TRANSPARENCY;
        else if (rawMode >= 0x01 && rawMode <= 0x04) mapped = MODE_ANC;
        else return;
        prefs(ctx).edit().putInt("mode", mapped).apply();
    }

    private static void closeQuietly(BluetoothSocket sock) {
        if (sock != null) {
            try { sock.close(); } catch (Exception ignored) { }
        }
    }
}
