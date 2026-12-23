package io.stambeto.cyberdeck2077;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.admin.DevicePolicyManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.location.LocationManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.VpnService;
import android.os.Build;
import android.provider.Settings;
import android.view.accessibility.AccessibilityManager;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * BLACKWALL MK.III // REAL ANDROID SECURITY & PRIVACY ENGINE (no root required).
 *
 * Manages 4 genuine defense-in-depth Android security modules:
 * 1) STEALTH    : Cuts GPS Location + hidden background Wi-Fi scanning + background BLE beacon scanning
 * 2) DNS ICE    : Encrypted Private DNS-over-TLS threat blocker (Quad9 / AdGuard / Cloudflare Security)
 * 3) VAULT LOCK : Wipes clipboard, hides sensitive lock-screen notifications (2FA), tightens auto-lock
 *                 timeout to 30s, and optionally triggers instant hard screen lock via Device Admin
 * 4) FIREWALL   : Local VpnService per-app Whitelist Firewall (blocks all non-trusted apps) OR Airgap
 *
 * Plus a real 6-point live Security Audit driving Exposure Level honestly.
 */
public final class BlackwallManager {
    private static final String PREFS = "cyber_blackwall_prefs";

    public static final String DNS_QUAD9      = "dns.quad9.net";
    public static final String DNS_ADGUARD    = "dns.adguard-dns.com";
    public static final String DNS_CLOUDFLARE = "security.cloudflare-dns.com";

    public static final int FW_MODE_WHITELIST = 0;
    public static final int FW_MODE_AIRGAP    = 1;

    public static final class AuditItem {
        public final String id;
        public final String title;
        public final String detail;
        public final boolean safe;
        public final String fixLabel;

        AuditItem(String id, String title, String detail, boolean safe, String fixLabel) {
            this.id = id;
            this.title = title;
            this.detail = detail;
            this.safe = safe;
            this.fixLabel = fixLabel;
        }
    }

    public static final class State {
        public boolean engaged;
        public long engagedSinceMs;
        public long lastLockdownEndMs;

        // 1) STEALTH (Location + background Wi-Fi/BLE scanning)
        public boolean locationOn;
        public boolean wifiScanOn;
        public boolean bleScanOn;
        public boolean stealthActive;

        // 2) DNS ICE (Threat-blocking Private DNS-over-TLS)
        public boolean dnsShieldOn;
        public boolean dnsFiltering; // true if using a known malware/ad/tracker filtering resolver
        public String dnsHost;

        // 3) VAULT LOCK (Lockscreen privacy + short timeout + clipboard hygiene)
        public boolean lockNotifsHidden;
        public int screenTimeoutSec;
        public boolean vaultHardened;
        public boolean deviceAdminActive;

        // 4) FIREWALL / VPN
        public boolean externalVpnOn;
        public boolean localFirewallOn;
        public int firewallMode;
        public int whitelistCount;
        public long blockedPackets;

        // Real 6-point security audit
        public int thirdPartyAccessibilityCount;
        public String thirdPartyAccessibilityName;
        public int auditRisks; // 0..6

        public boolean vpnProtected() {
            return externalVpnOn || localFirewallOn;
        }

        /** Counts how many of the 4 Blackwall modules are currently protecting the phone (0..4). */
        public int shieldedCount() {
            int s = 0;
            if (stealthActive) s++;
            if (dnsFiltering) s++;
            if (vaultHardened) s++;
            if (vpnProtected()) s++;
            return s;
        }

        /** Real Exposure Tier derived from live 6-point Security Audit: 0=LOW, 1=MED, 2=HIGH. */
        public int exposureTier() {
            if (auditRisks <= 1) return 0; // LOW
            if (auditRisks <= 3) return 1; // MED
            return 2;                      // HIGH
        }
    }

    private BlackwallManager() {}

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static String dnsProviderHost(Context ctx) {
        String h = prefs(ctx).getString("dns_provider", DNS_QUAD9);
        if ("one.one.one.one".equalsIgnoreCase(h)) return DNS_CLOUDFLARE;
        return h;
    }

    public static String dnsProviderLabel(String host) {
        if (host == null) return "QUAD9";
        String h = host.toLowerCase(Locale.US);
        if (h.contains("quad9")) return "QUAD9";
        if (h.contains("adguard")) return "ADGUARD";
        if (h.contains("security.cloudflare")) return "CF SEC";
        if (h.contains("one.one.one.one")) return "1.1.1.1";
        return "CUSTOM";
    }

    public static boolean isThreatFilteringHost(String host) {
        if (host == null || host.trim().isEmpty()) return false;
        String h = host.toLowerCase(Locale.US);
        return h.contains("quad9") || h.contains("adguard") || h.contains("security.cloudflare")
                || h.contains("family.cloudflare") || h.contains("nextdns") || h.contains("mullvad")
                || h.contains("controld") || h.contains("cleanbrowsing");
    }

    public static void setDnsProviderHost(Context ctx, String host) {
        prefs(ctx).edit().putString("dns_provider", host).apply();
        // If DNS shield is already active, apply new provider immediately
        if (readState(ctx).dnsShieldOn) {
            setPrivateDnsShield(ctx, true);
        }
    }

    public static int firewallMode(Context ctx) {
        return prefs(ctx).getInt("fw_mode", FW_MODE_WHITELIST);
    }

    public static void setFirewallMode(Context ctx, int mode) {
        int clean = (mode == FW_MODE_AIRGAP) ? FW_MODE_AIRGAP : FW_MODE_WHITELIST;
        prefs(ctx).edit().putInt("fw_mode", clean).apply();
        if (BlackwallVpnService.isRunning()) {
            restartLocalFirewall(ctx);
        }
    }

    public static boolean includeFirewallOnEngage(Context ctx) {
        return prefs(ctx).getBoolean("kill_on_engage", true);
    }

    public static void setIncludeFirewallOnEngage(Context ctx, boolean enabled) {
        prefs(ctx).edit().putBoolean("kill_on_engage", enabled).apply();
    }

    public static boolean lockScreenOnVaultTap(Context ctx) {
        return prefs(ctx).getBoolean("lock_on_vault", false);
    }

    public static void setLockScreenOnVaultTap(Context ctx, boolean enabled) {
        prefs(ctx).edit().putBoolean("lock_on_vault", enabled).apply();
    }

    public static Set<String> getFirewallWhitelist(Context ctx) {
        SharedPreferences p = prefs(ctx);
        if (!p.getBoolean("fw_whitelist_init", false)) {
            Set<String> defaults = buildDefaultWhitelist(ctx);
            p.edit().putStringSet("fw_whitelist", defaults).putBoolean("fw_whitelist_init", true).apply();
            return new HashSet<String>(defaults);
        }
        Set<String> saved = p.getStringSet("fw_whitelist", null);
        return saved == null ? new HashSet<String>() : new HashSet<String>(saved);
    }

    public static void toggleWhitelistApp(Context ctx, String pkg) {
        if (pkg == null || pkg.isEmpty()) return;
        Set<String> cur = getFirewallWhitelist(ctx);
        if (cur.contains(pkg)) cur.remove(pkg);
        else cur.add(pkg);
        prefs(ctx).edit().putStringSet("fw_whitelist", cur).putBoolean("fw_whitelist_init", true).apply();
        if (BlackwallVpnService.isRunning() && firewallMode(ctx) == FW_MODE_WHITELIST) {
            restartLocalFirewall(ctx);
        }
    }

    private static Set<String> buildDefaultWhitelist(Context ctx) {
        Set<String> out = new HashSet<String>();
        out.add(ctx.getPackageName());
        List<String> common = Arrays.asList(
                "com.google.android.dialer",
                "com.android.dialer",
                "com.google.android.apps.messaging",
                "org.thoughtcrime.securesms",  // Signal
                "com.whatsapp",
                "com.viber.voip",
                "ch.protonmail.android",
                "com.brave.browser",
                "org.mozilla.firefox",
                "com.android.chrome"
        );
        PackageManager pm = ctx.getPackageManager();
        for (String pkg : common) {
            try {
                pm.getApplicationInfo(pkg, 0);
                out.add(pkg);
            } catch (Exception ignored) { }
        }
        return out;
    }

    public static boolean canWriteSecureSettings(Context ctx) {
        return ctx.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS")
                == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean isDeviceAdminActive(Context ctx) {
        try {
            DevicePolicyManager dpm = (DevicePolicyManager) ctx.getSystemService(Context.DEVICE_POLICY_SERVICE);
            return dpm != null && dpm.isAdminActive(new ComponentName(ctx, BlackwallDeviceAdminReceiver.class));
        } catch (Exception e) {
            return false;
        }
    }

    public static Intent buildDeviceAdminIntent(Context ctx) {
        Intent i = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
        i.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN,
                new ComponentName(ctx, BlackwallDeviceAdminReceiver.class));
        i.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Allows Blackwall Vault Lock to hard-lock your screen immediately in 1 tap (lock only, never wipes data).");
        return i;
    }

    public static State readState(Context ctx) {
        State st = new State();
        SharedPreferences p = prefs(ctx);
        st.engaged = p.getBoolean("engaged", false);
        st.engagedSinceMs = p.getLong("engaged_since_ms", 0L);
        st.lastLockdownEndMs = p.getLong("last_end_ms", 0L);

        // 1) STEALTH (GPS + Background Wi-Fi scan + Background BLE scan)
        st.locationOn = isLocationEnabled(ctx);
        st.wifiScanOn = getGlobalInt(ctx, "wifi_scan_always_enabled", 1) != 0;
        st.bleScanOn  = getGlobalInt(ctx, "ble_scan_always_enabled", 1) != 0;
        st.stealthActive = !st.locationOn && !st.wifiScanOn && !st.bleScanOn;

        // 2) DNS ICE
        String dnsMode = "";
        String dnsSpec = "";
        try {
            dnsMode = Settings.Global.getString(ctx.getContentResolver(), "private_dns_mode");
            dnsSpec = Settings.Global.getString(ctx.getContentResolver(), "private_dns_specifier");
        } catch (Exception ignored) { }
        st.dnsHost = dnsSpec == null ? "" : dnsSpec.trim();
        st.dnsShieldOn = "hostname".equalsIgnoreCase(dnsMode) && !st.dnsHost.isEmpty();
        st.dnsFiltering = st.dnsShieldOn && isThreatFilteringHost(st.dnsHost);

        // 3) VAULT LOCK
        st.lockNotifsHidden = getSecureInt(ctx, "lock_screen_allow_private_notifications", 1) == 0;
        int timeoutMs = getSystemInt(ctx, Settings.System.SCREEN_OFF_TIMEOUT, 60000);
        st.screenTimeoutSec = Math.max(5, Math.round(timeoutMs / 1000f));
        st.vaultHardened = st.lockNotifsHidden && st.screenTimeoutSec <= 60;
        st.deviceAdminActive = isDeviceAdminActive(ctx);

        // 4) FIREWALL / VPN
        st.localFirewallOn = BlackwallVpnService.isRunning();
        st.blockedPackets = BlackwallVpnService.getBlockedPackets();
        st.firewallMode = firewallMode(ctx);
        st.whitelistCount = getFirewallWhitelist(ctx).size();
        boolean anyVpn = isAnyVpnTransportActive(ctx);
        st.externalVpnOn = anyVpn && !st.localFirewallOn;

        // 5) Third-party Accessibility spyware audit
        scanThirdPartyAccessibility(ctx, st);

        // 6) Compute real 6-point risk count
        int risks = 0;
        if (!st.stealthActive) risks++;
        if (!st.dnsFiltering) risks++;
        if (st.screenTimeoutSec > 60) risks++;
        if (!st.lockNotifsHidden) risks++;
        if (!st.vpnProtected()) risks++;
        if (st.thirdPartyAccessibilityCount > 0) risks++;
        st.auditRisks = risks;

        if (st.engaged && st.engagedSinceMs <= 0L) {
            st.engagedSinceMs = System.currentTimeMillis();
        }
        return st;
    }

    /** Returns the full 6-point live Security Audit for the Cyberdeck Blackwall dashboard. */
    public static List<AuditItem> runAudit(Context ctx) {
        State st = readState(ctx);
        List<AuditItem> list = new ArrayList<AuditItem>();

        // 1. Hidden Radio Scanning
        String stealthDetail;
        if (st.stealthActive) {
            stealthDetail = "GPS, Wi-Fi scanning, and Bluetooth LE beacon scanning are all cut off.";
        } else {
            List<String> leaks = new ArrayList<String>();
            if (st.locationOn) leaks.add("GPS");
            if (st.wifiScanOn) leaks.add("Wi-Fi background scan");
            if (st.bleScanOn) leaks.add("BLE beacon scan");
            stealthDetail = "Active leaks: " + join(leaks) + ".";
        }
        list.add(new AuditItem("stealth", "Stealth Radio Hardening", stealthDetail,
                st.stealthActive, "CUT ALL"));

        // 2. Threat-blocking Private DNS
        String dnsDetail = st.dnsFiltering
                ? ("Encrypted DNS active via " + dnsProviderLabel(st.dnsHost) + " (" + st.dnsHost + ").")
                : (st.dnsShieldOn
                    ? ("Private DNS (" + st.dnsHost + ") encrypts traffic but does not block malware/phishing.")
                    : "No encrypted threat-blocking DNS active.");
        list.add(new AuditItem("dns", "Malware & Phishing DNS ICE", dnsDetail,
                st.dnsFiltering, "ENABLE " + dnsProviderLabel(dnsProviderHost(ctx))));

        // 3. Auto-Lock Timeout
        String timeDetail = st.screenTimeoutSec <= 60
                ? ("Screen auto-locks quickly (" + formatTimeout(st.screenTimeoutSec) + ").")
                : ("Screen stays unlocked for " + formatTimeout(st.screenTimeoutSec) + " — tighten to 30s.");
        list.add(new AuditItem("timeout", "Screen Auto-Lock Speed", timeDetail,
                st.screenTimeoutSec <= 60, "SET 30s"));

        // 4. Lock-Screen Private Notifications (2FA protection)
        String notifDetail = st.lockNotifsHidden
                ? "Sensitive messages & 2FA codes are hidden while locked."
                : "Messages and SMS 2FA codes are visible on your lock screen.";
        list.add(new AuditItem("notifs", "Lock-Screen 2FA Privacy", notifDetail,
                st.lockNotifsHidden, "HIDE NOW"));

        // 5. Firewall / VPN Protection
        String fwDetail;
        if (st.localFirewallOn) {
            fwDetail = (st.firewallMode == FW_MODE_AIRGAP)
                    ? "Airgap Kill Switch blocking 100% of apps (" + st.blockedPackets + " packets dropped)."
                    : "Whitelist Firewall active (" + st.whitelistCount + " trusted apps allowed, " + st.blockedPackets + " packets blocked).";
        } else if (st.externalVpnOn) {
            fwDetail = "External VPN tunnel is active and encrypting traffic.";
        } else {
            fwDetail = "No firewall or VPN active — all installed apps can phone home freely.";
        }
        list.add(new AuditItem("firewall", "App Firewall / VPN Shield", fwDetail,
                st.vpnProtected(), "START"));

        // 6. Accessibility Spyware Watchdog
        String accDetail = (st.thirdPartyAccessibilityCount == 0)
                ? "Zero third-party Accessibility services detected."
                : (st.thirdPartyAccessibilityCount + " third-party app(s) have Accessibility screen-reading access"
                   + (st.thirdPartyAccessibilityName != null ? " (" + st.thirdPartyAccessibilityName + ")" : "") + ".");
        list.add(new AuditItem("accessibility", "Accessibility Spyware Check", accDetail,
                st.thirdPartyAccessibilityCount == 0, "INSPECT"));

        return list;
    }

    // =========================================================================
    // FULL LOCKDOWN ENGAGE / DISENGAGE (SAVES & RESTORES BASELINE CLEANLY)
    // =========================================================================
    public static boolean engage(Context ctx) {
        State before = readState(ctx);
        boolean anyApplied = engageAvailableShields(ctx);

        // 4) Firewall: Engage Whitelist/Airgap Firewall if enabled and no external VPN
        if (includeFirewallOnEngage(ctx) && !before.externalVpnOn) {
            if (startLocalFirewall(ctx)) {
                anyApplied = true;
            }
        }

        if (anyApplied || readState(ctx).shieldedCount() > 0) {
            markEngaged(ctx);
            return true;
        }
        return false;
    }

    /** Applies all non-VPN system shields that current permissions allow; returns true if >=1 shield engaged. */
    public static boolean engageAvailableShields(Context ctx) {
        SharedPreferences p = prefs(ctx);
        State before = readState(ctx);

        if (!before.engaged) {
            int prevLocMode = getSecureInt(ctx, "location_mode", 3);
            int prevWifiScan = getGlobalInt(ctx, "wifi_scan_always_enabled", 1);
            int prevBleScan = getGlobalInt(ctx, "ble_scan_always_enabled", 1);
            int prevLockNotif = getSecureInt(ctx, "lock_screen_allow_private_notifications", 1);
            int prevTimeout = getSystemInt(ctx, Settings.System.SCREEN_OFF_TIMEOUT, 60000);
            String prevDnsMode = "opportunistic";
            String prevDnsSpec = "";
            try {
                String m = Settings.Global.getString(ctx.getContentResolver(), "private_dns_mode");
                String s = Settings.Global.getString(ctx.getContentResolver(), "private_dns_specifier");
                if (m != null) prevDnsMode = m;
                if (s != null) prevDnsSpec = s;
            } catch (Exception ignored) { }

            p.edit()
                    .putInt("prev_loc_mode", prevLocMode)
                    .putInt("prev_wifi_scan", prevWifiScan)
                    .putInt("prev_ble_scan", prevBleScan)
                    .putInt("prev_lock_notif", prevLockNotif)
                    .putInt("prev_timeout_ms", prevTimeout)
                    .putString("prev_dns_mode", prevDnsMode)
                    .putString("prev_dns_spec", prevDnsSpec)
                    .apply();
        }

        boolean s1 = setStealthEnabled(ctx, true);
        boolean s2 = setPrivateDnsShield(ctx, true);
        wipeClipboard(ctx);
        boolean s3 = setVaultHardened(ctx, true);
        return s1 || s2 || s3;
    }

    public static void markEngaged(Context ctx) {
        prefs(ctx).edit()
                .putBoolean("engaged", true)
                .putLong("engaged_since_ms", System.currentTimeMillis())
                .apply();
    }

    public static void disengage(Context ctx) {
        SharedPreferences p = prefs(ctx);

        // 1) Stop Firewall if running
        stopLocalFirewall(ctx);

        // 2) Restore Stealth radios to pre-lockdown state
        int prevLoc = p.getInt("prev_loc_mode", 0);
        int prevWifiScan = p.getInt("prev_wifi_scan", 0);
        int prevBleScan = p.getInt("prev_ble_scan", 0);
        setLocationEnabled(ctx, prevLoc != 0);
        putGlobalInt(ctx, "wifi_scan_always_enabled", prevWifiScan);
        putGlobalInt(ctx, "ble_scan_always_enabled", prevBleScan);

        // 3) Restore Private DNS
        String prevDnsMode = p.getString("prev_dns_mode", "opportunistic");
        String prevDnsSpec = p.getString("prev_dns_spec", "");
        restorePrivateDns(ctx, prevDnsMode, prevDnsSpec);

        // 4) Restore Vault Lock settings
        int prevLockNotif = p.getInt("prev_lock_notif", 0);
        int prevTimeout = p.getInt("prev_timeout_ms", 60000);
        putSecureInt(ctx, "lock_screen_allow_private_notifications", prevLockNotif);
        putSystemInt(ctx, Settings.System.SCREEN_OFF_TIMEOUT, prevTimeout);

        p.edit()
                .putBoolean("engaged", false)
                .putLong("last_end_ms", System.currentTimeMillis())
                .apply();
    }

    public static void toggleEngage(Context ctx) {
        if (readState(ctx).engaged) disengage(ctx);
        else engage(ctx);
    }

    // =========================================================================
    // INDIVIDUAL MODULE TOGGLES (WIDGET TILES & AUDIT 1-TAP FIXES)
    // =========================================================================
    public static void toggleStealth(Context ctx) {
        State st = readState(ctx);
        if (!setStealthEnabled(ctx, !st.stealthActive)) {
            openSettingsFallback(ctx, Settings.ACTION_LOCATION_SOURCE_SETTINGS);
        }
    }

    public static boolean setStealthEnabled(Context ctx, boolean enableStealth) {
        if (!canWriteSecureSettings(ctx)) return false;
        SharedPreferences p = prefs(ctx);
        if (enableStealth) {
            p.edit()
                    .putInt("tile_prev_loc", getSecureInt(ctx, "location_mode", 3))
                    .putInt("tile_prev_wscan", getGlobalInt(ctx, "wifi_scan_always_enabled", 1))
                    .putInt("tile_prev_bscan", getGlobalInt(ctx, "ble_scan_always_enabled", 1))
                    .apply();
            boolean ok1 = setLocationEnabled(ctx, false);
            boolean ok2 = putGlobalInt(ctx, "wifi_scan_always_enabled", 0);
            boolean ok3 = putGlobalInt(ctx, "ble_scan_always_enabled", 0);
            return ok1 || ok2 || ok3;
        } else {
            // Restore saved tile_prev_loc (never force GPS ON if it was OFF before Stealth)
            int prevLoc = p.getInt("tile_prev_loc", 3);
            if (prevLoc != 0) {
                return setLocationEnabled(ctx, true);
            }
            // GPS was originally off (only background scans were active): restore prior scan flags
            int prevW = p.getInt("tile_prev_wscan", 1);
            int prevB = p.getInt("tile_prev_bscan", 1);
            boolean ok1 = putGlobalInt(ctx, "wifi_scan_always_enabled", prevW);
            boolean ok2 = putGlobalInt(ctx, "ble_scan_always_enabled", prevB);
            return ok1 || ok2;
        }
    }

    public static void toggleDnsShield(Context ctx) {
        State st = readState(ctx);
        if (!st.dnsFiltering) {
            if (!setPrivateDnsShield(ctx, true)) {
                openSettingsFallback(ctx, Settings.ACTION_WIRELESS_SETTINGS);
            }
        } else {
            if (!setPrivateDnsShield(ctx, false)) {
                openSettingsFallback(ctx, Settings.ACTION_WIRELESS_SETTINGS);
            }
        }
    }

    public static void toggleVaultLock(Context ctx) {
        State st = readState(ctx);
        wipeClipboard(ctx);
        if (!st.vaultHardened) {
            boolean ok = setVaultHardened(ctx, true);
            if (lockScreenOnVaultTap(ctx)) {
                lockScreenNow(ctx);
            }
            if (!ok) {
                openSettingsFallback(ctx, Settings.ACTION_DISPLAY_SETTINGS);
            }
        } else {
            if (lockScreenOnVaultTap(ctx) && st.deviceAdminActive) {
                lockScreenNow(ctx);
            } else if (!setVaultHardened(ctx, false)) {
                openSettingsFallback(ctx, Settings.ACTION_DISPLAY_SETTINGS);
            }
        }
    }

    public static boolean setVaultHardened(Context ctx, boolean harden) {
        SharedPreferences p = prefs(ctx);
        if (harden) {
            int curTimeout = getSystemInt(ctx, Settings.System.SCREEN_OFF_TIMEOUT, 60000);
            int curNotif = getSecureInt(ctx, "lock_screen_allow_private_notifications", 1);
            if (curTimeout > 60000) p.edit().putInt("tile_prev_timeout", curTimeout).apply();
            p.edit().putInt("tile_prev_lock_notif", curNotif).apply();
            boolean okNotif = putSecureInt(ctx, "lock_screen_allow_private_notifications", 0);
            boolean okTime = curTimeout <= 30000 || putSystemInt(ctx, Settings.System.SCREEN_OFF_TIMEOUT, 30000);
            return okNotif || (curTimeout > 30000 && okTime);
        } else {
            int prevTimeout = p.getInt("tile_prev_timeout", 120000);
            int prevNotif = p.getInt("tile_prev_lock_notif", 1);
            boolean okNotif = putSecureInt(ctx, "lock_screen_allow_private_notifications", prevNotif);
            boolean okTime = putSystemInt(ctx, Settings.System.SCREEN_OFF_TIMEOUT, prevTimeout);
            return okNotif || okTime;
        }
    }

    public static boolean fixScreenTimeout30s(Context ctx) {
        return putSystemInt(ctx, Settings.System.SCREEN_OFF_TIMEOUT, 30000);
    }

    public static boolean fixHideLockNotifs(Context ctx) {
        return putSecureInt(ctx, "lock_screen_allow_private_notifications", 0);
    }

    public static boolean wipeClipboard(Context ctx) {
        try {
            ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null) return false;
            if (Build.VERSION.SDK_INT >= 28) {
                cm.clearPrimaryClip();
            } else {
                cm.setPrimaryClip(ClipData.newPlainText("", ""));
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean lockScreenNow(Context ctx) {
        try {
            DevicePolicyManager dpm = (DevicePolicyManager) ctx.getSystemService(Context.DEVICE_POLICY_SERVICE);
            ComponentName admin = new ComponentName(ctx, BlackwallDeviceAdminReceiver.class);
            if (dpm != null && dpm.isAdminActive(admin)) {
                dpm.lockNow();
                return true;
            }
        } catch (Exception ignored) { }
        return false;
    }

    public static void toggleFirewall(Context ctx) {
        State st = readState(ctx);
        if (st.localFirewallOn) {
            stopLocalFirewall(ctx);
        } else if (st.externalVpnOn) {
            openSettingsFallback(ctx, "android.net.vpn.SETTINGS");
        } else {
            startLocalFirewall(ctx);
        }
    }

    public static boolean startLocalFirewall(Context ctx) {
        try {
            Intent prep = VpnService.prepare(ctx);
            if (prep == null) {
                Intent svc = new Intent(ctx, BlackwallVpnService.class).setAction(BlackwallVpnService.ACTION_START);
                if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(svc);
                else ctx.startService(svc);
                return true;
            } else {
                Intent bridge = new Intent(ctx, BlackwallVpnActivity.class);
                bridge.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(bridge);
                return false;
            }
        } catch (Exception ignored) {
            return false;
        }
    }

    public static void restartLocalFirewall(Context ctx) {
        try {
            Intent svc = new Intent(ctx, BlackwallVpnService.class).setAction(BlackwallVpnService.ACTION_RESTART);
            if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(svc);
            else ctx.startService(svc);
        } catch (Exception ignored) { }
    }

    public static void stopLocalFirewall(Context ctx) {
        if (!BlackwallVpnService.isRunning()) return;
        try {
            Intent svc = new Intent(ctx, BlackwallVpnService.class).setAction(BlackwallVpnService.ACTION_STOP);
            ctx.startService(svc);
        } catch (Exception ignored) { }
    }

    // =========================================================================
    // LOW-LEVEL SETTINGS & AUDIT HELPERS
    // =========================================================================
    private static void scanThirdPartyAccessibility(Context ctx, State st) {
        try {
            AccessibilityManager am = (AccessibilityManager) ctx.getSystemService(Context.ACCESSIBILITY_SERVICE);
            if (am == null) return;
            List<AccessibilityServiceInfo> list = am.getEnabledAccessibilityServiceList(
                    AccessibilityServiceInfo.FEEDBACK_ALL_MASK);
            if (list == null) return;
            PackageManager pm = ctx.getPackageManager();
            int count = 0;
            String firstName = null;
            for (AccessibilityServiceInfo info : list) {
                if (info == null || info.getResolveInfo() == null || info.getResolveInfo().serviceInfo == null) continue;
                String pkg = info.getResolveInfo().serviceInfo.packageName;
                if (pkg == null) continue;
                // Read ApplicationInfo directly from ServiceInfo so Android 11+ package visibility
                // never hides headless (no-launcher) spyware services.
                ApplicationInfo ai = info.getResolveInfo().serviceInfo.applicationInfo;
                if (ai == null) {
                    try { ai = pm.getApplicationInfo(pkg, 0); } catch (Exception ignored) { }
                }
                if (ai != null) {
                    boolean isSystem = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0
                            || (ai.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0;
                    if (!isSystem) {
                        count++;
                        if (firstName == null) {
                            CharSequence lbl = pm.getApplicationLabel(ai);
                            firstName = lbl == null ? pkg : lbl.toString();
                        }
                    }
                } else {
                    // Conservatively flag unresolved services rather than silently dropping them
                    count++;
                    if (firstName == null) firstName = pkg;
                }
            }
            st.thirdPartyAccessibilityCount = count;
            st.thirdPartyAccessibilityName = firstName;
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

    public static boolean setPrivateDnsShield(Context ctx, boolean enable) {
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

    private static int getGlobalInt(Context ctx, String key, int def) {
        try { return Settings.Global.getInt(ctx.getContentResolver(), key, def); }
        catch (Exception e) { return def; }
    }

    private static boolean putGlobalInt(Context ctx, String key, int val) {
        if (!canWriteSecureSettings(ctx)) return false;
        try { return Settings.Global.putInt(ctx.getContentResolver(), key, val); }
        catch (Exception e) { return false; }
    }

    private static int getSecureInt(Context ctx, String key, int def) {
        try { return Settings.Secure.getInt(ctx.getContentResolver(), key, def); }
        catch (Exception e) { return def; }
    }

    private static boolean putSecureInt(Context ctx, String key, int val) {
        if (!canWriteSecureSettings(ctx)) return false;
        try { return Settings.Secure.putInt(ctx.getContentResolver(), key, val); }
        catch (Exception e) { return false; }
    }

    private static int getSystemInt(Context ctx, String key, int def) {
        try { return Settings.System.getInt(ctx.getContentResolver(), key, def); }
        catch (Exception e) { return def; }
    }

    private static boolean putSystemInt(Context ctx, String key, int val) {
        try {
            if (Settings.System.canWrite(ctx)) {
                return Settings.System.putInt(ctx.getContentResolver(), key, val);
            }
            // WRITE_SECURE_SETTINGS also allows writing screen_off_timeout via Settings.System on many builds
            if (canWriteSecureSettings(ctx)) {
                return Settings.System.putInt(ctx.getContentResolver(), key, val);
            }
        } catch (Exception ignored) { }
        return false;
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

    public static void openSettingsFallback(Context ctx, String action) {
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

    public static String formatTimeout(int sec) {
        if (sec < 60) return sec + "s";
        int m = Math.round(sec / 60f);
        return m + " min";
    }

    private static String join(List<String> items) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(items.get(i));
        }
        return sb.toString();
    }

    public static String formatElapsed(long sinceMs) {
        if (sinceMs <= 0L) return "00H 00M";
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
