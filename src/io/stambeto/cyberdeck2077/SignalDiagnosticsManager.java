package io.stambeto.cyberdeck2077;

import android.Manifest;
import android.app.usage.NetworkStats;
import android.app.usage.NetworkStatsManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.TrafficStats;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.telephony.CellSignalStrength;
import android.telephony.CellSignalStrengthLte;
import android.telephony.CellSignalStrengthNr;
import android.telephony.SignalStrength;
import android.telephony.TelephonyCallback;
import android.telephony.TelephonyDisplayInfo;
import android.telephony.TelephonyManager;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Real-time network diagnostics collector for SIGNAL // <CITY>:
 * - Network type (5G NR / 4G LTE / WI-FI) & real dBm (RSRP or Wi-Fi RSSI) + 0..4 signal bars
 * - Honest live throughput via TrafficStats deltas + 16-sample rolling history for graph
 * - Real TCP probe ping + jitter to 8.8.8.8:53 (3 probes, median + jitter)
 * - Real mobile data used today & this month via NetworkStatsManager (with configurable GB plan cap)
 */
public final class SignalDiagnosticsManager {
    private static final String PREFS = "cyber_signal_prefs";
    private static final int HIST_LEN = 16;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile boolean pinging = false;
    private static volatile boolean displayListenerRegistered = false;
    private static volatile int cachedDisplayNet = -1;
    private static volatile int cachedDisplayOverride = -1;

    public static final class Snapshot {
        public boolean online;
        public boolean isWifi;
        public String netHero;      // "5G", "4G", "WI-FI", "OFF"
        public String netSub;       // "5G NR // SA", "4G LTE", "WI-FI 5GHZ", "NO UPLINK"
        public int dbm;             // e.g. -78 (0 if unavailable)
        public String dbmKind;      // "RSRP", "RSSI", "SIG"
        public int bars;            // 0..4
        public float downKbps;      // live KB/s downstream
        public float upKbps;        // live KB/s upstream
        public float[] historyKbps; // 16-point rolling total traffic history (KB/s)
        public int pingMs;          // -1 if untested/offline
        public int jitterMs;        // 0+
        public boolean pingOk;
        public long todayBytes;     // -1 if no Usage Access
        public long monthBytes;     // -1 if no Usage Access
        public boolean dataIsWifi;  // true if todayBytes/monthBytes reflect Wi-Fi rather than Mobile plan
        public int planGb;          // 0 = Unlimited, else 20/50/100/200
        public boolean diagnosing;
    }

    private SignalDiagnosticsManager() {}

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static int monthlyPlanGb(Context ctx) {
        return prefs(ctx).getInt("plan_gb", 100);
    }

    public static void setMonthlyPlanGb(Context ctx, int gb) {
        prefs(ctx).edit().putInt("plan_gb", Math.max(0, gb)).apply();
    }

    /** Samples live TrafficStats, signal strength, and cached ping/data into a clean Snapshot. */
    public static Snapshot readSnapshot(Context ctx) {
        Snapshot s = new Snapshot();
        SharedPreferences p = prefs(ctx);
        s.planGb = monthlyPlanGb(ctx);
        s.diagnosing = pinging;

        // 1) Active network & transport detection
        ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
        Network active = cm == null ? null : cm.getActiveNetwork();
        NetworkCapabilities caps = (cm == null || active == null) ? null : cm.getNetworkCapabilities(active);

        boolean hasNet = caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
        s.online = hasNet;
        s.isWifi = hasNet && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
        boolean isCell = hasNet && caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR);

        if (s.isWifi) {
            s.netHero = "WI-FI";
            s.dbmKind = "RSSI";
            readWifiRadio(ctx, s);
        } else if (isCell) {
            s.dbmKind = "RSRP";
            readCellularRadio(ctx, s);
        } else {
            s.netHero = "OFF";
            s.netSub = "NO UPLINK";
            s.dbmKind = "SIG";
            s.dbm = 0;
            s.bars = 0;
        }

        // 2) Honest live throughput from TrafficStats deltas
        long now = System.currentTimeMillis();
        long rx = TrafficStats.getTotalRxBytes();
        long tx = TrafficStats.getTotalTxBytes();
        long lastMs = p.getLong("last_ts", 0L);
        long lastRx = p.getLong("last_rx", -1L);
        long lastTx = p.getLong("last_tx", -1L);

        float downKbps = p.getFloat("last_down_kbps", 0f);
        float upKbps = p.getFloat("last_up_kbps", 0f);

        if (rx >= 0 && tx >= 0 && lastMs > 0L && lastRx >= 0 && lastTx >= 0) {
            long dtMs = now - lastMs;
            if (dtMs >= 800L && dtMs <= 300_000L) {
                long dRx = Math.max(0L, rx - lastRx);
                long dTx = Math.max(0L, tx - lastTx);
                float sec = dtMs / 1000f;
                downKbps = (dRx / 1024f) / sec;
                upKbps = (dTx / 1024f) / sec;
                pushHistorySample(p, downKbps + upKbps);
                p.edit()
                        .putLong("last_ts", now)
                        .putLong("last_rx", rx)
                        .putLong("last_tx", tx)
                        .putFloat("last_down_kbps", downKbps)
                        .putFloat("last_up_kbps", upKbps)
                        .apply();
            } else if (dtMs > 300_000L) {
                // Reset stale throughput after >5 min idle instead of carrying over old speeds
                downKbps = 0f;
                upKbps = 0f;
                p.edit()
                        .putLong("last_ts", now)
                        .putLong("last_rx", rx)
                        .putLong("last_tx", tx)
                        .putFloat("last_down_kbps", 0f)
                        .putFloat("last_up_kbps", 0f)
                        .apply();
            }
        } else if (rx >= 0 && tx >= 0) {
            p.edit().putLong("last_ts", now).putLong("last_rx", rx).putLong("last_tx", tx).apply();
        }
        s.downKbps = s.online ? downKbps : 0f;
        s.upKbps = s.online ? upKbps : 0f;
        s.historyKbps = loadHistory(p);

        // 3) Cached Ping + Jitter
        s.pingMs = p.getInt("ping_ms", -1);
        s.jitterMs = p.getInt("jitter_ms", 0);
        s.pingOk = s.online && s.pingMs > 0 && s.pingMs < 400;

        // 4) Real Data Today & This Month (requires Usage Access — already granted for Neural Load!)
        if (NeuralLoadStats.hasUsageStatsPermission(ctx)) {
            long[] usage = queryDataUsage(ctx, s.isWifi);
            s.todayBytes = usage[0];
            s.monthBytes = usage[1];
            s.dataIsWifi = usage.length > 2 && usage[2] == 1L;
        } else {
            s.todayBytes = -1L;
            s.monthBytes = -1L;
            s.dataIsWifi = false;
        }
        return s;
    }

    private static void readWifiRadio(Context ctx, Snapshot s) {
        try {
            WifiManager wm = (WifiManager) ctx.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            WifiInfo info = wm == null ? null : wm.getConnectionInfo();
            if (info != null) {
                int rssi = info.getRssi();
                if (rssi < 0 && rssi > -127) {
                    s.dbm = rssi;
                    s.bars = rssi >= -55 ? 4 : (rssi >= -67 ? 3 : (rssi >= -78 ? 2 : 1));
                } else {
                    s.bars = 3;
                }
                int freq = info.getFrequency();
                String band = freq >= 5900 ? "6GHZ" : (freq >= 4900 ? "5GHZ" : "2.4GHZ");
                int spd = info.getLinkSpeed();
                s.netSub = spd > 0 ? ("WI-FI " + band + " // " + spd + "M") : ("WI-FI // " + band);
                return;
            }
        } catch (Exception ignored) { }
        s.netSub = "WI-FI // ACTIVE";
        s.bars = 3;
    }

    /** Registers Android 12+ TelephonyDisplayInfo listener (exact same 5G NSA/SA source as status bar). */
    public static void ensureDisplayInfoListener(final Context ctx) {
        if (displayListenerRegistered || Build.VERSION.SDK_INT < 31) return;
        try {
            final Context app = ctx.getApplicationContext();
            TelephonyManager tm = (TelephonyManager) app.getSystemService(Context.TELEPHONY_SERVICE);
            if (tm == null) return;
            displayListenerRegistered = true;
            DisplayInfoCb cb = new DisplayInfoCb(app);
            tm.registerTelephonyCallback(app.getMainExecutor(), cb);
        } catch (Exception e) {
            displayListenerRegistered = false;
        }
    }

    @android.annotation.TargetApi(31)
    private static final class DisplayInfoCb extends TelephonyCallback
            implements TelephonyCallback.DisplayInfoListener {
        private final Context app;
        DisplayInfoCb(Context app) { this.app = app; }

        @Override public void onDisplayInfoChanged(TelephonyDisplayInfo info) {
            if (info == null) return;
            int net = info.getNetworkType();
            int ovr = info.getOverrideNetworkType();
            boolean changed = (net != cachedDisplayNet || ovr != cachedDisplayOverride);
            cachedDisplayNet = net;
            cachedDisplayOverride = ovr;
            prefs(app).edit()
                    .putInt("disp_net", net)
                    .putInt("disp_ovr", ovr)
                    .apply();
            if (changed) {
                try {
                    android.appwidget.AppWidgetManager mgr = android.appwidget.AppWidgetManager.getInstance(app);
                    int[] ids = mgr.getAppWidgetIds(new android.content.ComponentName(app, SignalWidgetProvider.class));
                    if (ids != null && ids.length > 0) {
                        SignalWidgetProvider.updateAll(app, mgr, ids, false);
                    }
                } catch (Exception ignored) { }
            }
        }
    }

    private static void readCellularRadio(Context ctx, Snapshot s) {
        ensureDisplayInfoListener(ctx);
        s.netHero = "CELL";
        s.netSub = "CELL // ACTIVE";
        s.bars = 3;
        boolean foundNrStrength = false;
        try {
            TelephonyManager tm = (TelephonyManager) ctx.getSystemService(Context.TELEPHONY_SERVICE);
            if (tm == null) return;

            SignalStrength ss = tm.getSignalStrength();
            if (ss != null) {
                s.bars = Math.max(0, Math.min(4, ss.getLevel()));
                List<CellSignalStrength> list = ss.getCellSignalStrengths();
                if (list != null) {
                    for (CellSignalStrength cs : list) {
                        if (cs instanceof CellSignalStrengthNr) {
                            int rsrp = ((CellSignalStrengthNr) cs).getSsRsrp();
                            if (rsrp != Integer.MAX_VALUE && rsrp < 0) s.dbm = rsrp;
                            else if (cs.getDbm() < 0) s.dbm = cs.getDbm();
                            s.netHero = "5G";
                            s.netSub = "5G NR // SA";
                            s.dbmKind = "RSRP";
                            foundNrStrength = true;
                            break;
                        }
                    }
                    if (!foundNrStrength) {
                        for (CellSignalStrength cs : list) {
                            if (cs instanceof CellSignalStrengthLte) {
                                int rsrp = ((CellSignalStrengthLte) cs).getRsrp();
                                if (rsrp != Integer.MAX_VALUE && rsrp < 0) s.dbm = rsrp;
                                else if (cs.getDbm() < 0) s.dbm = cs.getDbm();
                                s.netHero = "4G";
                                s.netSub = "4G LTE";
                                s.dbmKind = "RSRP";
                                break;
                            }
                        }
                    }
                    if (s.dbm == 0 && !list.isEmpty()) {
                        int d = list.get(0).getDbm();
                        if (d < 0 && d > -150) s.dbm = d;
                    }
                }
            }

            // Apply TelephonyDisplayInfo (handles 5G NSA where LTE is anchor cell and status bar shows 5G)
            SharedPreferences p = prefs(ctx);
            int dispNet = cachedDisplayNet >= 0 ? cachedDisplayNet : p.getInt("disp_net", -1);
            int dispOvr = cachedDisplayOverride >= 0 ? cachedDisplayOverride : p.getInt("disp_ovr", -1);
            if (Build.VERSION.SDK_INT >= 30 && (dispNet >= 0 || dispOvr >= 0)) {
                if (dispOvr == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA) {
                    s.netHero = "5G";
                    s.netSub = "5G NR // NSA";
                } else if (dispOvr == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_ADVANCED
                        || dispOvr == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA_MMWAVE) {
                    s.netHero = "5G";
                    s.netSub = "5G NR // ADV";
                } else if (dispNet == TelephonyManager.NETWORK_TYPE_NR || foundNrStrength) {
                    s.netHero = "5G";
                    s.netSub = "5G NR // SA";
                } else if (dispOvr == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_LTE_ADVANCED_PRO
                        || dispOvr == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_LTE_CA) {
                    s.netHero = "4G+";
                    s.netSub = "4G+ LTE-A";
                } else if (dispNet == TelephonyManager.NETWORK_TYPE_LTE) {
                    s.netHero = "4G";
                    s.netSub = "4G LTE";
                } else if (dispNet == TelephonyManager.NETWORK_TYPE_HSPAP
                        || dispNet == TelephonyManager.NETWORK_TYPE_HSPA
                        || dispNet == TelephonyManager.NETWORK_TYPE_UMTS) {
                    s.netHero = "3G";
                    s.netSub = "3G HSPA";
                }
            } else if (!foundNrStrength
                    && ctx.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED) {
                int nt = tm.getDataNetworkType();
                if (nt == TelephonyManager.NETWORK_TYPE_NR) {
                    s.netHero = "5G";
                    s.netSub = "5G NR";
                } else if (nt == TelephonyManager.NETWORK_TYPE_LTE) {
                    s.netHero = "4G";
                    s.netSub = "4G LTE";
                } else if (nt == TelephonyManager.NETWORK_TYPE_HSPAP
                        || nt == TelephonyManager.NETWORK_TYPE_HSPA
                        || nt == TelephonyManager.NETWORK_TYPE_UMTS) {
                    s.netHero = "3G";
                    s.netSub = "3G HSPA";
                }
            }
        } catch (Exception ignored) { }
    }

    private static long[] queryDataUsage(Context ctx, boolean preferWifi) {
        try {
            NetworkStatsManager nsm = (NetworkStatsManager) ctx.getSystemService(Context.NETWORK_STATS_SERVICE);
            if (nsm == null) return new long[]{-1L, -1L};
            long now = System.currentTimeMillis();

            Calendar todayCal = Calendar.getInstance();
            todayCal.set(Calendar.HOUR_OF_DAY, 0);
            todayCal.set(Calendar.MINUTE, 0);
            todayCal.set(Calendar.SECOND, 0);
            todayCal.set(Calendar.MILLISECOND, 0);
            long startToday = todayCal.getTimeInMillis();

            Calendar monthCal = Calendar.getInstance();
            monthCal.set(Calendar.DAY_OF_MONTH, 1);
            monthCal.set(Calendar.HOUR_OF_DAY, 0);
            monthCal.set(Calendar.MINUTE, 0);
            monthCal.set(Calendar.SECOND, 0);
            monthCal.set(Calendar.MILLISECOND, 0);
            long startMonth = monthCal.getTimeInMillis();

            // Query mobile data first; if user is strictly on Wi-Fi with 0 mobile, combine/fallback cleanly
            long mobToday = queryBucketBytes(nsm, ConnectivityManager.TYPE_MOBILE, startToday, now);
            long mobMonth = queryBucketBytes(nsm, ConnectivityManager.TYPE_MOBILE, startMonth, now);
            long wifiToday = queryBucketBytes(nsm, ConnectivityManager.TYPE_WIFI, startToday, now);
            long wifiMonth = queryBucketBytes(nsm, ConnectivityManager.TYPE_WIFI, startMonth, now);

            if (preferWifi && mobToday == 0 && wifiToday > 0) {
                return new long[]{wifiToday, wifiMonth, 1L};
            }
            return new long[]{Math.max(0L, mobToday), Math.max(0L, mobMonth), 0L};
        } catch (Exception e) {
            return new long[]{-1L, -1L, 0L};
        }
    }

    private static long queryBucketBytes(NetworkStatsManager nsm, int type, long start, long end) {
        try {
            NetworkStats.Bucket b = nsm.querySummaryForDevice(type, null, start, end);
            if (b != null) {
                return Math.max(0L, b.getRxBytes() + b.getTxBytes());
            }
        } catch (Exception ignored) { }
        return 0L;
    }

    private static boolean hasInternetConnectivity(Context ctx) {
        try {
            ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            Network active = cm == null ? null : cm.getActiveNetwork();
            NetworkCapabilities caps = (cm == null || active == null) ? null : cm.getNetworkCapabilities(active);
            return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
        } catch (Exception ignored) {
            return false;
        }
    }

    /** Runs 3 quick TCP probes to 8.8.8.8:53 on a background thread and updates ping + jitter. Returns true if a probe started. */
    public static boolean runPingDiagnose(final Context ctx, final boolean force, final Runnable onDone) {
        SharedPreferences p = prefs(ctx);
        if (!hasInternetConnectivity(ctx)) {
            p.edit().putInt("ping_ms", -1).putInt("jitter_ms", 0).apply();
            if (onDone != null) MAIN.post(onDone);
            return false;
        }
        long lastPingMs = p.getLong("last_ping_ts", 0L);
        if (!force && (System.currentTimeMillis() - lastPingMs < 90_000L)) {
            if (onDone != null) MAIN.post(onDone);
            return false;
        }
        if (pinging) {
            if (onDone != null) MAIN.post(onDone);
            return false;
        }
        pinging = true;

        new Thread(new Runnable() {
            @Override public void run() {
                int[] samples = new int[3];
                int count = 0;
                for (int i = 0; i < 3; i++) {
                    long t0 = System.nanoTime();
                    Socket sock = null;
                    try {
                        sock = new Socket();
                        sock.connect(new InetSocketAddress("8.8.8.8", 53), 1800);
                        int ms = (int) Math.max(1L, Math.round((System.nanoTime() - t0) / 1_000_000.0));
                        samples[count++] = ms;
                    } catch (Exception ignored) {
                    } finally {
                        if (sock != null) {
                            try { sock.close(); } catch (Exception ignored) { }
                        }
                    }
                    try { Thread.sleep(120L); } catch (InterruptedException ignored) { }
                }

                SharedPreferences.Editor ed = prefs(ctx).edit();
                ed.putLong("last_ping_ts", System.currentTimeMillis());
                if (count > 0) {
                    int sum = 0;
                    int min = samples[0], max = samples[0];
                    for (int i = 0; i < count; i++) {
                        sum += samples[i];
                        if (samples[i] < min) min = samples[i];
                        if (samples[i] > max) max = samples[i];
                    }
                    int avg = Math.round(sum / (float) count);
                    int jitter = Math.max(0, (max - min) / 2);
                    ed.putInt("ping_ms", avg).putInt("jitter_ms", jitter);
                } else {
                    ed.putInt("ping_ms", -1).putInt("jitter_ms", 0);
                }
                ed.apply();
                pinging = false;
                if (onDone != null) MAIN.post(onDone);
            }
        }, "SignalPing").start();
        return true;
    }

    private static void pushHistorySample(SharedPreferences p, float totalKbps) {
        float[] cur = loadHistory(p);
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i < HIST_LEN; i++) {
            sb.append(String.format(Locale.US, "%.2f,", cur[i]));
        }
        sb.append(String.format(Locale.US, "%.2f", Math.max(0f, totalKbps)));
        p.edit().putString("hist_csv", sb.toString()).apply();
    }

    private static float[] loadHistory(SharedPreferences p) {
        float[] out = new float[HIST_LEN];
        String csv = p.getString("hist_csv", "");
        if (csv != null && !csv.isEmpty()) {
            String[] parts = csv.split(",");
            int start = Math.max(0, HIST_LEN - parts.length);
            for (int i = 0; i < parts.length && (start + i) < HIST_LEN; i++) {
                try { out[start + i] = Float.parseFloat(parts[i].trim()); }
                catch (Exception ignored) { }
            }
        }
        return out;
    }

    public static String formatRateValue(float kbps) {
        if (kbps >= 1024f) return String.format(Locale.US, "%.1f", kbps / 1024f);
        if (kbps >= 100f)  return String.format(Locale.US, "%.0f", kbps);
        if (kbps >= 10f)   return String.format(Locale.US, "%.1f", kbps);
        return String.format(Locale.US, "%.2f", kbps);
    }

    public static String formatRateUnit(float kbps) {
        return kbps >= 1024f ? "MB/s" : "KB/s";
    }

    /** Formats a rate pair without mixing MB/s and KB/s under a single misleading unit. Returns {line1, line2}. */
    public static String[] formatTileRatePair(float downKbps, float upKbps) {
        boolean downMb = downKbps >= 1024f;
        boolean upMb = upKbps >= 1024f;
        if (downMb == upMb) {
            return new String[]{
                    formatRateValue(downKbps) + " / " + formatRateValue(upKbps),
                    downMb ? "MB/s" : "KB/s"
            };
        }
        String dStr = formatRateValue(downKbps) + (downMb ? "M" : "K");
        String uStr = formatRateValue(upKbps) + (upMb ? "M" : "K");
        return new String[]{dStr + " / " + uStr, "DOWN / UP"};
    }

    public static String formatBytesShort(long bytes) {
        if (bytes < 0L) return "--";
        double gb = bytes / (1024.0 * 1024.0 * 1024.0);
        if (gb >= 10.0) return String.format(Locale.US, "%.1f GB", gb);
        if (gb >= 1.0)  return String.format(Locale.US, "%.2f GB", gb);
        double mb = bytes / (1024.0 * 1024.0);
        return String.format(Locale.US, "%.0f MB", mb);
    }
}
