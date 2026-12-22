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

/**
 * Local zero-traffic Blackwall Kill Switch VpnService (100% public Android API, no root).
 * Routes IPv4 & IPv6 into a local sink TUN interface so zero app/background packets leave the phone,
 * while posting a clear notification with a 1-tap Disengage button.
 */
public final class BlackwallVpnService extends VpnService {
    public static final String ACTION_START = "io.stambeto.cyberdeck2077.BW_VPN_START";
    public static final String ACTION_STOP  = "io.stambeto.cyberdeck2077.BW_VPN_STOP";
    private static final String CHANNEL_ID  = "blackwall_killswitch";
    private static final int NOTIF_ID       = 20779;

    private static volatile boolean running = false;
    private ParcelFileDescriptor tunInterface;
    private Thread sinkThread;

    public static boolean isRunning() {
        return running;
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_START : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            stopBlackwallTunnel();
            return START_NOT_STICKY;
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
            ensureChannel();
            startForeground(NOTIF_ID, buildNotification());

            Builder builder = new Builder();
            builder.setSession("BLACKWALL // NET KILL");
            builder.setMtu(1500);
            builder.addAddress("10.77.0.2", 32);
            builder.addRoute("0.0.0.0", 0);
            try {
                builder.addAddress("fd77:2077::2", 128);
                builder.addRoute("::", 0);
            } catch (Exception ignored) { }

            tunInterface = builder.establish();
            if (tunInterface == null) {
                running = false;
                stopForeground(true);
                stopSelf();
                broadcastRefresh();
                return;
            }
            running = true;

            final ParcelFileDescriptor pfd = tunInterface;
            sinkThread = new Thread(new Runnable() {
                @Override public void run() {
                    byte[] discard = new byte[4096];
                    try (FileInputStream in = new FileInputStream(pfd.getFileDescriptor())) {
                        while (running && !Thread.currentThread().isInterrupted()) {
                            int n = in.read(discard);
                            if (n < 0) break;
                            // Intentionally drop all packets (true local Blackwall air-gap)
                        }
                    } catch (Exception ignored) { }
                }
            }, "BlackwallSink");
            sinkThread.start();
            broadcastRefresh();
        } catch (Exception e) {
            stopBlackwallTunnel();
        }
    }

    private void stopBlackwallTunnel() {
        running = false;
        if (sinkThread != null) {
            sinkThread.interrupt();
            sinkThread = null;
        }
        if (tunInterface != null) {
            try { tunInterface.close(); } catch (Exception ignored) { }
            tunInterface = null;
        }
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
                        CHANNEL_ID, "Blackwall Net Kill Switch", NotificationManager.IMPORTANCE_LOW);
                ch.setDescription("Active while Cyberdeck Blackwall network air-gap is blocking all traffic.");
                nm.createNotificationChannel(ch);
            }
        }
    }

    private Notification buildNotification() {
        Intent stopIntent = new Intent(this, BlackwallVpnService.class).setAction(ACTION_STOP);
        PendingIntent piStop = PendingIntent.getService(this, 20771, stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Intent openApp = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent piOpen = PendingIntent.getActivity(this, 20772, openApp,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder nb = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        return nb.setSmallIcon(R.drawable.ic_cp_cyberdeck)
                .setContentTitle("BLACKWALL // NET KILL ACTIVE")
                .setContentText("All app internet traffic is blocked. Tap DISENGAGE to restore.")
                .setOngoing(true)
                .setContentIntent(piOpen)
                .addAction(new Notification.Action.Builder(null, "DISENGAGE", piStop).build())
                .build();
    }
}
