package io.stambeto.cyberdeck2077;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.VpnService;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import java.io.FileInputStream;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Local Blackwall MK.III Per-App Firewall & Airgap VpnService (100% public Android API, zero root).
 *
 * - FW_MODE_WHITELIST: Bypasses trusted user-selected apps via addDisallowedApplication(pkg) while
 *   sinking all other apps' IPv4/IPv6 packets into a local TUN drop sink.
 * - FW_MODE_AIRGAP: Routes 100% of apps into the drop sink for emergency zero-leak airgap.
 */
public final class BlackwallVpnService extends VpnService {
    public static final String ACTION_START   = "io.stambeto.cyberdeck2077.BW_VPN_START";
    public static final String ACTION_STOP    = "io.stambeto.cyberdeck2077.BW_VPN_STOP";
    public static final String ACTION_RESTART = "io.stambeto.cyberdeck2077.BW_VPN_RESTART";
    private static final String CHANNEL_ID    = "blackwall_killswitch";
    private static final int NOTIF_ID         = 20779;

    private static volatile boolean running = false;
    private static final AtomicLong blockedPackets = new AtomicLong(0L);
    private ParcelFileDescriptor tunInterface;
    private Thread sinkThread;

    public static boolean isRunning() {
        return running;
    }

    public static long getBlockedPackets() {
        return blockedPackets.get();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_START : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            stopBlackwallTunnel();
            return START_NOT_STICKY;
        }
        if (ACTION_RESTART.equals(action)) {
            teardownTunOnly();
        }
        startBlackwallTunnel();
        return START_STICKY;
    }

    private void startBlackwallTunnel() {
        if (running && tunInterface != null) {
            broadcastRefresh();
            return;
        }
        try {
            int mode = BlackwallManager.firewallMode(this);
            Set<String> whitelist = BlackwallManager.getFirewallWhitelist(this);
            ensureChannel();
            startForeground(NOTIF_ID, buildNotification(mode, whitelist.size()));

            Builder builder = new Builder();
            builder.setSession(mode == BlackwallManager.FW_MODE_AIRGAP
                    ? "BLACKWALL // AIRGAP"
                    : "BLACKWALL // FIREWALL");
            builder.setMtu(1500);
            builder.addAddress("10.77.0.2", 32);
            builder.addRoute("0.0.0.0", 0);
            try {
                builder.addAddress("fd77:2077::2", 128);
                builder.addRoute("::", 0);
            } catch (Exception ignored) { }

            if (mode == BlackwallManager.FW_MODE_WHITELIST) {
                for (String pkg : whitelist) {
                    try {
                        builder.addDisallowedApplication(pkg);
                    } catch (Exception ignored) { }
                }
            }

            tunInterface = builder.establish();
            if (tunInterface == null) {
                running = false;
                stopForeground(true);
                stopSelf();
                broadcastRefresh();
                return;
            }
            running = true;
            blockedPackets.set(0L);

            final ParcelFileDescriptor pfd = tunInterface;
            sinkThread = new Thread(new Runnable() {
                @Override public void run() {
                    byte[] discard = new byte[4096];
                    try (FileInputStream in = new FileInputStream(pfd.getFileDescriptor())) {
                        while (running && !Thread.currentThread().isInterrupted()) {
                            int n = in.read(discard);
                            if (n < 0) break;
                            if (n > 0) blockedPackets.incrementAndGet();
                        }
                    } catch (Exception ignored) { }
                }
            }, "BlackwallFirewallSink");
            sinkThread.start();
            broadcastRefresh();
        } catch (Exception e) {
            stopBlackwallTunnel();
        }
    }

    private void teardownTunOnly() {
        running = false;
        if (sinkThread != null) {
            sinkThread.interrupt();
            sinkThread = null;
        }
        if (tunInterface != null) {
            try { tunInterface.close(); } catch (Exception ignored) { }
            tunInterface = null;
        }
    }

    private void stopBlackwallTunnel() {
        teardownTunOnly();
        try { stopForeground(true); } catch (Exception ignored) { }
        stopSelf();
        broadcastRefresh();
    }

    @Override public void onRevoke() {
        stopBlackwallTunnel();
        super.onRevoke();
    }

    @Override public void onDestroy() {
        stopBlackwallTunnel();
        super.onDestroy();
    }

    private void broadcastRefresh() {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(this);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(this, BlackwallWidgetProvider.class));
            BlackwallWidgetProvider.updateAll(this, mgr, ids);
        } catch (Exception ignored) { }
    }

    private void ensureChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                NotificationChannel ch = new NotificationChannel(
                        CHANNEL_ID, "Blackwall Firewall", NotificationManager.IMPORTANCE_LOW);
                ch.setDescription("Active while Cyberdeck Blackwall Firewall or Airgap is protecting your phone.");
                nm.createNotificationChannel(ch);
            }
        }
    }

    private Notification buildNotification(int mode, int trustedCount) {
        Intent stopIntent = new Intent(this, BlackwallVpnService.class).setAction(ACTION_STOP);
        PendingIntent piStop = PendingIntent.getService(this, 20771, stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Intent openDetail = new Intent(this, WidgetDetailActivity.class)
                .putExtra(WidgetDetailActivity.EXTRA_WIDGET_ID, "blackwall")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent piOpen = PendingIntent.getActivity(this, 20772, openDetail,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        boolean airgap = mode == BlackwallManager.FW_MODE_AIRGAP;
        Notification.Builder nb = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        return nb.setSmallIcon(R.drawable.ic_cp_cyberdeck)
                .setContentTitle(airgap ? "BLACKWALL // AIRGAP ACTIVE" : "BLACKWALL // FIREWALL ACTIVE")
                .setContentText(airgap
                        ? "All internet traffic blocked. Tap STOP to restore."
                        : ("Only " + trustedCount + " trusted apps allowed online. Tap to manage."))
                .setOngoing(true)
                .setContentIntent(piOpen)
                .addAction(new Notification.Action.Builder(null, "STOP", piStop).build())
                .build();
    }
}
