package io.stambeto.cyberdeck2077;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.Toast;

/**
 * Translucent BAL-safe bridge activity for BLACKWALL // SECURITY widget tiles.
 * Handles Android 14/15 VPN consent dialogs and Settings fallbacks from foreground Activity context.
 */
public final class BlackwallBridgeActivity extends Activity {
    static final String EXTRA_ACTION = "bw_action";
    static final String ACT_ENGAGE   = "engage";
    static final String ACT_STEALTH  = "stealth";
    static final String ACT_DNS      = "dns";
    static final String ACT_VAULT    = "vault";
    static final String ACT_FIREWALL = "firewall";

    private static final int REQ_VPN      = 20781;
    private static final int REQ_SETTINGS = 20782;

    private String action = "";
    private boolean markEngagedAfterVpn = false;
    private boolean waitingForResult = false;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        action = getIntent() == null ? "" : getIntent().getStringExtra(EXTRA_ACTION);
        if (action == null) action = "";

        if (ACT_ENGAGE.equals(action)) {
            handleEngage();
        } else if (ACT_STEALTH.equals(action)) {
            handleStealth();
        } else if (ACT_DNS.equals(action)) {
            handleDns();
        } else if (ACT_VAULT.equals(action)) {
            handleVault();
        } else if (ACT_FIREWALL.equals(action)) {
            handleFirewall();
        }

        if (!waitingForResult) {
            refreshAllAndFinish();
        }
    }

    private void handleEngage() {
        BlackwallManager.State st = BlackwallManager.readState(this);
        if (st.engaged) {
            BlackwallManager.disengage(this);
            return;
        }
        // Apply whatever system shields are permitted first
        boolean anyApplied = BlackwallManager.engageAvailableShields(this);
        boolean wantFw = BlackwallManager.includeFirewallOnEngage(this) && !st.externalVpnOn;
        if (wantFw) {
            Intent prep = VpnService.prepare(this);
            if (prep == null) {
                startFirewallService();
                anyApplied = true;
            } else {
                markEngagedAfterVpn = true;
                try {
                    waitingForResult = true;
                    startActivityForResult(prep, REQ_VPN);
                    return;
                } catch (Exception ignored) {
                    waitingForResult = false;
                }
            }
        }
        if (anyApplied) {
            BlackwallManager.markEngaged(this);
        } else {
            Toast.makeText(this, "Blackwall needs ADB permission or Firewall VPN approval", Toast.LENGTH_SHORT).show();
            openBlackwallSetup();
        }
    }

    private void handleStealth() {
        BlackwallManager.State st = BlackwallManager.readState(this);
        if (!BlackwallManager.setStealthEnabled(this, !st.stealthActive)) {
            openSettingsForResult(Settings.ACTION_LOCATION_SOURCE_SETTINGS);
        }
    }

    private void handleDns() {
        BlackwallManager.State st = BlackwallManager.readState(this);
        if (!BlackwallManager.setPrivateDnsShield(this, !st.dnsFiltering)) {
            openSettingsForResult(Settings.ACTION_WIRELESS_SETTINGS);
        }
    }

    private void handleVault() {
        BlackwallManager.State st = BlackwallManager.readState(this);
        boolean wiped = BlackwallManager.wipeClipboard(this);
        if (!st.vaultHardened) {
            boolean ok = BlackwallManager.setVaultHardened(this, true);
            if (BlackwallManager.lockScreenOnVaultTap(this)) {
                BlackwallManager.lockScreenNow(this);
            }
            if (!ok) {
                Toast.makeText(this,
                        wiped ? "Clipboard wiped — open Display settings for auto-lock"
                              : "Grant Write Settings for Vault auto-lock",
                        Toast.LENGTH_SHORT).show();
                openSettingsForResult(Settings.ACTION_DISPLAY_SETTINGS);
            }
        } else {
            if (BlackwallManager.lockScreenOnVaultTap(this) && st.deviceAdminActive) {
                BlackwallManager.lockScreenNow(this);
            } else if (!BlackwallManager.setVaultHardened(this, false)) {
                openSettingsForResult(Settings.ACTION_DISPLAY_SETTINGS);
            }
        }
    }

    private void handleFirewall() {
        BlackwallManager.State st = BlackwallManager.readState(this);
        if (st.localFirewallOn) {
            BlackwallManager.stopLocalFirewall(this);
            return;
        }
        if (st.externalVpnOn) {
            openSettingsForResult("android.net.vpn.SETTINGS");
            return;
        }
        Intent prep = VpnService.prepare(this);
        if (prep == null) {
            startFirewallService();
        } else {
            try {
                waitingForResult = true;
                startActivityForResult(prep, REQ_VPN);
            } catch (Exception ignored) {
                waitingForResult = false;
            }
        }
    }

    private void openBlackwallSetup() {
        try {
            Intent i = new Intent(this, WidgetDetailActivity.class)
                    .putExtra(WidgetDetailActivity.EXTRA_WIDGET_ID, "blackwall")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(i);
        } catch (Exception ignored) { }
    }

    private void openSettingsForResult(String settingsAction) {
        try {
            waitingForResult = true;
            startActivityForResult(new Intent(settingsAction), REQ_SETTINGS);
        } catch (Exception e) {
            try {
                startActivityForResult(new Intent(Settings.ACTION_SETTINGS), REQ_SETTINGS);
            } catch (Exception ignored) {
                waitingForResult = false;
            }
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_VPN) {
            if (resultCode == RESULT_OK) {
                startFirewallService();
                if (markEngagedAfterVpn) {
                    BlackwallManager.markEngaged(this);
                }
            } else if (markEngagedAfterVpn) {
                // Only mark engaged if at least one non-VPN shield actually engaged
                if (BlackwallManager.readState(this).shieldedCount() > 0) {
                    BlackwallManager.markEngaged(this);
                }
            }
        }
        refreshAllAndFinish();
    }

    @Override protected void onDestroy() {
        refreshWidgets(getApplicationContext());
        super.onDestroy();
    }

    private void startFirewallService() {
        try {
            Intent svc = new Intent(this, BlackwallVpnService.class).setAction(BlackwallVpnService.ACTION_START);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(svc);
            else startService(svc);
        } catch (Exception ignored) { }
    }

    private void refreshAllAndFinish() {
        final Context app = getApplicationContext();
        refreshWidgets(app);
        Handler h = new Handler(Looper.getMainLooper());
        h.postDelayed(new Runnable() {
            @Override public void run() { refreshWidgets(app); }
        }, 650L);
        finish();
        overridePendingTransition(0, 0);
    }

    private static void refreshWidgets(Context ctx) {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            BlackwallWidgetProvider.updateAll(ctx, mgr,
                    mgr.getAppWidgetIds(new ComponentName(ctx, BlackwallWidgetProvider.class)));
            QuickTogglesWidgetProvider.updateAll(ctx, mgr,
                    mgr.getAppWidgetIds(new ComponentName(ctx, QuickTogglesWidgetProvider.class)));
            SectorMapWidgetProvider.updateAll(ctx, mgr,
                    mgr.getAppWidgetIds(new ComponentName(ctx, SectorMapWidgetProvider.class)), false);
        } catch (Exception ignored) { }
    }
}
