package io.stambeto.cyberdeck2077;

import android.app.Activity;
import android.content.Intent;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;

/** Translucent 1-shot bridge activity to request Android's official VPN consent for Blackwall Net Kill. */
public final class BlackwallVpnActivity extends Activity {
    private static final int REQ_VPN = 20779;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Intent prep = VpnService.prepare(this);
        if (prep == null) {
            startTunnelService();
            finish();
        } else {
            try {
                startActivityForResult(prep, REQ_VPN);
            } catch (Exception e) {
                finish();
            }
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_VPN && resultCode == RESULT_OK) {
            startTunnelService();
        }
        finish();
    }

    private void startTunnelService() {
        Intent svc = new Intent(this, BlackwallVpnService.class).setAction(BlackwallVpnService.ACTION_START);
        if (Build.VERSION.SDK_INT >= 26) {
            startForegroundService(svc);
        } else {
            startService(svc);
        }
    }
}
