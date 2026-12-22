package io.stambeto.cyberdeck2077;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.location.LocationManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.VpnService;
import android.os.Build;
import android.provider.Settings;
import java.util.Locale;

/**
 * BLACKWALL // PRIVACY MODE controller.
 * Manages 4 real defense-in-depth Android privacy modules:
 * 1) LOCATION   : System GPS cut-off via WRITE_SECURE_SETTINGS (saves/restores previous mode)
 * 2) DNS SHIELD : System Private DNS over TLS tracker/malware blocker (AdGuard / Quad9 / Cloudflare)
 * 3) BG SYNC    : Android Master Background Account Sync OFF (ContentResolver.setMasterSyncAutomatically)
 * 4) VPN / KILL : Detects active external VPN OR engages local Blackwall VpnService internet kill switch
 */
public final class BlackwallManager {
    private static final String PREFS = "cyber_blackwall_prefs";

    public static final String DNS_ADGUARD    = "dns.adguard-dns.com";
    public static final String DNS_QUAD9      = "dns.quad9.net";
    public static final String DNS_CLOUDFLARE = "one.one.one.one";

    public static final class State {
        public boolean engaged;
        public long engagedSinceMs;
        public long lastLockdownEndMs;

        // Raw module states
        public boolean locationOn;         // true = exposed (GPS ON), false = shielded (GPS OFF)
        public boolean dnsShieldOn;        // true = shielded (Private DNS hostname/opportunistic active)
        public String dnsHost;             // active private DNS specifier
        public boolean bgSyncOn;           // true = exposed (Master Sync ON), false = shielded (Sync OFF)
        public boolean externalVpnOn;      // true = external VPN active (Proton/Mullvad/etc.)
        public boolean localKillSwitchOn;  // true = Cyberdeck BlackwallVpnService active

        public boolean vpnProtected() {
            return externalVpnOn || localKillSwitchOn;
        }

        /** Counts how many of the 4 privacy shields are currently protecting the user (0..4). */
        public int shieldedCount() {
            int s = 0;
            if (!locationOn) s++;
            if (dnsShieldOn) s++;
            if (!bgSyncOn) s++;
            if (vpnProtected()) s++;
            return s;
        }

        /** Exposure level: 0 = LOW (safe), 1 = MED, 2 = HIGH (exposed). */
        public int exposureTier() {
            int s = shieldedCount();
            if (s >= 3) return 0; // LOW
            if (s == 2) return 1; // MED
            return 2;             // HIGH
        }
    }

    private BlackwallManager() {}

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static String dnsProviderHost(Context ctx) {
        return prefs(ctx).getString("dns_provider", DNS_ADGUARD);
    }

    public static String dnsProviderLabel(String host) {
        if (DNS_QUAD9.equalsIgnoreCase(host)) return "QUAD9";
        if (DNS_CLOUDFLARE.equalsIgnoreCase(host)) return "1.1.1.1";
        return "ADGUARD";
    }

    public static void setDnsProviderHost(Context ctx, String host) {
        prefs(ctx).edit().putString("dns_provider", host).apply();
    }

    public static boolean includeKillSwitchOnEngage(Context ctx) {
        return prefs(ctx).getBoolean("kill_on_engage", false);
    }

    public static void setIncludeKillSwitchOnEngage(Context ctx, boolean enabled) {
        prefs(ctx).edit().putBoolean("kill_on_engage", enabled).apply();
    }

    public static boolean canWriteSecureSettings(Context ctx) {
        return ctx.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS")
                == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    public static State readState(Context ctx) {
        State st = new State();
        SharedPreferences p = prefs(ctx);
        st.engaged = p.getBoolean("engaged", false);
        st.engagedSinceMs = p.getLong("engaged_since_ms", 0L);
        st.lastLockdownEndMs = p.getLong("last_end_ms", 0L);

        // 1. Location
        st.locationOn = isLocationEnabled(ctx);

        // 2. Private DNS Shield
        String dnsMode = "";
        String dnsSpec = "";
        try {
            dnsMode = Settings.Global.getString(ctx.getContentResolver(), "private_dns_mode");
            dnsSpec = Settings.Global.getString(ctx.getContentResolver(), "private_dns_specifier");
        } catch (Exception ignored) { }
        st.dnsHost = dnsSpec == null ? "" : dnsSpec.trim();
        st.dnsShieldOn = "hostname".equalsIgnoreCase(dnsMode) && !st.dnsHost.isEmpty();

        // 3. Background Account Sync
        try {
            st.bgSyncOn = ContentResolver.getMasterSyncAutomatically();
        } catch (Exception e) {
            st.bgSyncOn = true;
        }

        // 4. Local Blackwall Kill Switch + External VPN
        st.localKillSwitchOn = BlackwallVpnService.isRunning();
        boolean anyVpn = isAnyVpnTransportActive(ctx);
        st.externalVpnOn = anyVpn && !st.localKillSwitchOn;

        // If user manually turned off all protections while engaged, keep engaged synced cleanly
        if (st.engaged && st.engagedSinceMs <= 0L) {
            st.engagedSinceMs = System.currentTimeMillis();
        }
        return st;
    }

    /** Engages full Blackwall Privacy Lockdown (saving previous states for clean restore). */
    public static void engage(Context ctx) {
        SharedPreferences p = prefs(ctx);
        State before = readState(ctx);

        // Save pre-lockdown baseline only if transitioning from OFFLINE -> ENGAGED
        if (!before.engaged) {
            int prevLocMode = 3;
            String prevDnsMode = "opportunistic";
            String prevDnsSpec = "";
            try {
                prevLocMode = Settings.Secure.getInt(ctx.getContentResolver(), "location_mode", 3);
            } catch (Exception ignored) { }
            try {
                String m = Settings.Global.getString(ctx.getContentResolver(), "private_dns_mode");
                String s = Settings.Global.getString(ctx.getContentResolver(), "private_dns_specifier");
                if (m != null) prevDnsMode = m;
                if (s != null) prevDnsSpec = s;
            } catch (Exception ignored) { }

            p.edit()
                    .putInt("prev_loc_mode", prevLocMode)
                    .putString("prev_dns_mode", prevDnsMode)
                    .putString("prev_dns_spec", prevDnsSpec)
                    .putBoolean("prev_bg_sync", before.bgSyncOn)
                    .apply();
        }

        // 1) Cut GPS Location OFF
        setLocationEnabled(ctx, false);

        // 2) Turn Encrypted Private DNS Shield ON
        setPrivateDnsShield(ctx, true);

        // 3) Cut Background Sync OFF
        setBgSyncEnabled(false);

        // 4) Optionally engage Total Internet Kill Switch if enabled in Cyberdeck settings (and no external VPN)
        if (includeKillSwitchOnEngage(ctx) && !before.externalVpnOn) {
            startLocalKillSwitch(ctx);
        }

        p.edit()
                .putBoolean("engaged", true)
                .putLong("engaged_since_ms", System.currentTimeMillis())
                .apply();
    }

    /** Disengages Blackwall Lockdown and restores saved pre-lockdown settings. */
    public static void disengage(Context ctx) {
        SharedPreferences p = prefs(ctx);

        // 1) Stop Local Kill Switch if running
        stopLocalKillSwitch(ctx);

        // 2) Restore Location if it was ON before lockdown
        int prevLoc = p.getInt("prev_loc_mode", 3);
        if (prevLoc != 0) {
            setLocationEnabled(ctx, true);
        }

        // 3) Restore Private DNS to pre-lockdown state
        String prevDnsMode = p.getString("prev_dns_mode", "opportunistic");
        String prevDnsSpec = p.getString("prev_dns_spec", "");
        restorePrivateDns(ctx, prevDnsMode, prevDnsSpec);

        // 4) Restore Background Sync
        boolean prevSync = p.getBoolean("prev_bg_sync", true);
        setBgSyncEnabled(prevSync);

        p.edit()
                .putBoolean("engaged", false)
                .putLong("last_end_ms", System.currentTimeMillis())
                .apply();
    }

    public static void toggleEngage(Context ctx) {
        if (readState(ctx).engaged) disengage(ctx);
        else engage(ctx);
    }

    public static void toggleLocation(Context ctx) {
        boolean on = isLocationEnabled(ctx);
        if (!setLocationEnabled(ctx, !on)) {
            openSettingsFallback(ctx, Settings.ACTION_LOCATION_SOURCE_SETTINGS);
        }
    }

    public static void toggleDnsShield(Context ctx) {
        State st = readState(ctx);
        if (!setPrivateDnsShield(ctx, !st.dnsShieldOn)) {
            openSettingsFallback(ctx, Settings.ACTION_WIRELESS_SETTINGS);
        }
    }

    public static void toggleBgSync(Context ctx) {
        State st = readState(ctx);
        setBgSyncEnabled(!st.bgSyncOn);
    }

    public static void toggleVpnKillSwitch(Context ctx) {
        State st = readState(ctx);
        if (st.localKillSwitchOn) {
            stopLocalKillSwitch(ctx);
        } else if (st.externalVpnOn) {
            // User already has an external VPN active — open system VPN settings so they can inspect/toggle it
            openSettingsFallback(ctx, "android.net.vpn.SETTINGS");
        } else {
            startLocalKillSwitch(ctx);
        }
    }

    public static void startLocalKillSwitch(Context ctx) {
        try {
            Intent prep = VpnService.prepare(ctx);
            if (prep == null) {
                Intent svc = new Intent(ctx, BlackwallVpnService.class).setAction(BlackwallVpnService.ACTION_START);
                if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(svc);
                else ctx.startService(svc);
            } else {
                Intent bridge = new Intent(ctx, BlackwallVpnActivity.class);
                bridge.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(bridge);
            }
        } catch (Exception ignored) { }
    }

    public static void stopLocalKillSwitch(Context ctx) {
        if (!BlackwallVpnService.isRunning()) return;
        try {
            Intent svc = new Intent(ctx, BlackwallVpnService.class).setAction(BlackwallVpnService.ACTION_STOP);
            ctx.startService(svc);
        } catch (Exception ignored) { }
    }

    private static boolean isLocationEnabled(Context ctx) {
        try {
            LocationManager lm = (LocationManager) ctx.getSystemService(Context.LOCATION_SERVICE);
            return lm != null && lm.isLocationEnabled();
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean setLocationEnabled(Context ctx, boolean enable) {
        if (!canWriteSecureSettings(ctx)) return false;
        try {
            return Settings.Secure.putInt(ctx.getContentResolver(), "location_mode", enable ? 3 : 0);
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean setPrivateDnsShield(Context ctx, boolean enable) {
        if (!canWriteSecureSettings(ctx)) return false;
        try {
            if (enable) {
                String host = dnsProviderHost(ctx);
                Settings.Global.putString(ctx.getContentResolver(), "private_dns_specifier", host);
                return Settings.Global.putString(ctx.getContentResolver(), "private_dns_mode", "hostname");
            } else {
                return Settings.Global.putString(ctx.getContentResolver(), "private_dns_mode", "opportunistic");
            }
        } catch (Exception e) {
            return false;
        }
    }

    private static void restorePrivateDns(Context ctx, String mode, String spec) {
        if (!canWriteSecureSettings(ctx)) return;
        try {
            if ("hostname".equalsIgnoreCase(mode) && spec != null && !spec.isEmpty()) {
                Settings.Global.putString(ctx.getContentResolver(), "private_dns_specifier", spec);
                Settings.Global.putString(ctx.getContentResolver(), "private_dns_mode", "hostname");
            } else if ("off".equalsIgnoreCase(mode)) {
                Settings.Global.putString(ctx.getContentResolver(), "private_dns_mode", "off");
            } else {
                Settings.Global.putString(ctx.getContentResolver(), "private_dns_mode", "opportunistic");
            }
        } catch (Exception ignored) { }
    }

    private static void setBgSyncEnabled(boolean enable) {
        try {
            ContentResolver.setMasterSyncAutomatically(enable);
        } catch (Exception ignored) { }
    }

    private static boolean isAnyVpnTransportActive(Context ctx) {
        try {
            ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            Network[] nets = cm.getAllNetworks();
            for (Network n : nets) {
                NetworkCapabilities caps = cm.getNetworkCapabilities(n);
                if (caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                    return true;
                }
            }
        } catch (Exception ignored) { }
        return false;
    }

    private static void openSettingsFallback(Context ctx, String action) {
        try {
            Intent i = new Intent(action);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Exception e) {
            try {
                ctx.startActivity(new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception ignored) { }
        }
    }

    public static String formatElapsed(long sinceMs) {
        if (sinceMs <= 0L) return "00:00";
        long diffMin = Math.max(0L, (System.currentTimeMillis() - sinceMs) / 60_000L);
        long hrs = diffMin / 60L;
        long mins = diffMin % 60L;
        return String.format(Locale.US, "%02dH %02dM", hrs, mins);
    }

    public static String formatTimeAgo(long pastMs) {
        if (pastMs <= 0L) return "NEVER";
        long diffMin = Math.max(0L, (System.currentTimeMillis() - pastMs) / 60_000L);
        if (diffMin < 1L) return "JUST NOW";
        if (diffMin < 60L) return diffMin + "M AGO";
        long hrs = diffMin / 60L;
        if (hrs < 24L) return hrs + "H AGO";
        long days = hrs / 24L;
        return days + "D AGO";
    }
}
