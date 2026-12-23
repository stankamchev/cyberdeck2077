package io.stambeto.cyberdeck2077;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.bluetooth.BluetoothA2dp;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothProfile;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.SizeF;
import android.widget.RemoteViews;
import java.util.ArrayList;
import java.util.Locale;

/**
 * AUDIO LINK // BUDS — MK.II Armored Suite (Picture 03):
 * Adaptive 4x2 / 4x3 Multi-Ring Tactical Gauges, 4x1 Minimal Strip, and 2x2 Mini.
 * Works universally with CMF/Nothing (full L/R/Case + ANC), Sony, Skullcandy Rail, AirPods, Bose & JBL.
 */
public final class AirPodsWidgetProvider extends AppWidgetProvider {
    static final String ACTION_SCAN      = "io.stambeto.cyberdeck2077.AIRPODS_SCAN";
    static final String ACTION_PRIMARY   = "io.stambeto.cyberdeck2077.AIRPODS_PRIMARY";
    static final String ACTION_MODE_ANC  = "io.stambeto.cyberdeck2077.AIRPODS_ANC";
    static final String ACTION_MODE_AMB  = "io.stambeto.cyberdeck2077.AIRPODS_TRANS";
    static final String ACTION_MODE_OFF  = "io.stambeto.cyberdeck2077.AIRPODS_OFF";
    static final String ACTION_VOL_DOWN  = "io.stambeto.cyberdeck2077.AIRPODS_VOL_DOWN";
    static final String ACTION_VOL_UP    = "io.stambeto.cyberdeck2077.AIRPODS_VOL_UP";

    private static final int COL_SAFE = 0xFF1DED83;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    @Override public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        updateAll(ctx, mgr, ids);
    }

    @Override public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager mgr,
                                                    int appWidgetId, Bundle newOptions) {
        super.onAppWidgetOptionsChanged(ctx, mgr, appWidgetId, newOptions);
        AirPodsManager.State st = AirPodsManager.readState(ctx);
        updateOne(ctx, mgr, appWidgetId, newOptions, st);
    }

    @Override public void onReceive(final Context ctx, Intent intent) {
        String action = intent == null ? null : intent.getAction();
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, AirPodsWidgetProvider.class));

        if (AppWidgetManager.ACTION_APPWIDGET_UPDATE.equals(action)) {
            super.onReceive(ctx, intent);
            if (ids != null && ids.length > 0) {
                triggerScanAndRefresh(ctx, goAsync());
            }
            return;
        }
        super.onReceive(ctx, intent);

        if (AirPodsManager.ACTION_BT_BATTERY_CHANGED.equals(action)) {
            AirPodsManager.handleSystemBatteryBroadcast(ctx, intent);
            updateAll(ctx, mgr, ids);
        } else if (ACTION_SCAN.equals(action)) {
            if (!AirPodsManager.hasBluetoothPermissions(ctx)) {
                updateAll(ctx, mgr, ids);
                return;
            }
            updateAll(ctx, mgr, ids);
            triggerScanAndRefresh(ctx, goAsync());
        } else if (ACTION_PRIMARY.equals(action)) {
            AirPodsManager.State st = AirPodsManager.readState(ctx);
            if (st.protocol == AirPodsManager.PROTO_NOTHING_CMF && st.connected) {
                PendingResult pr = goAsync();
                AirPodsManager.cycleNothingAncMode(ctx, refreshRunnable(ctx, pr));
                updateAll(ctx, mgr, ids);
            } else {
                AirPodsManager.togglePlayPause(ctx);
                updateAll(ctx, mgr, ids);
            }
        } else if (ACTION_MODE_ANC.equals(action)) {
            AirPodsManager.State st = AirPodsManager.readState(ctx);
            if (st.protocol == AirPodsManager.PROTO_NOTHING_CMF && st.connected) {
                PendingResult pr = goAsync();
                AirPodsManager.requestListeningMode(ctx, AirPodsManager.MODE_ANC, refreshRunnable(ctx, pr));
            } else {
                AirPodsManager.adjustVolume(ctx, -1);
            }
            updateAll(ctx, mgr, ids);
        } else if (ACTION_MODE_AMB.equals(action)) {
            AirPodsManager.State st = AirPodsManager.readState(ctx);
            if (st.protocol == AirPodsManager.PROTO_NOTHING_CMF && st.connected) {
                PendingResult pr = goAsync();
                AirPodsManager.requestListeningMode(ctx, AirPodsManager.MODE_TRANSPARENCY, refreshRunnable(ctx, pr));
            } else {
                AirPodsManager.togglePlayPause(ctx);
            }
            updateAll(ctx, mgr, ids);
        } else if (ACTION_MODE_OFF.equals(action)) {
            AirPodsManager.State st = AirPodsManager.readState(ctx);
            if (st.protocol == AirPodsManager.PROTO_NOTHING_CMF && st.connected) {
                PendingResult pr = goAsync();
                AirPodsManager.requestListeningMode(ctx, AirPodsManager.MODE_OFF, refreshRunnable(ctx, pr));
            } else {
                AirPodsManager.adjustVolume(ctx, 1);
            }
            updateAll(ctx, mgr, ids);
        } else if (ACTION_VOL_DOWN.equals(action)) {
            AirPodsManager.adjustVolume(ctx, -1);
            updateAll(ctx, mgr, ids);
        } else if (ACTION_VOL_UP.equals(action)) {
            AirPodsManager.adjustVolume(ctx, 1);
            updateAll(ctx, mgr, ids);
        } else if ("io.stambeto.cyberdeck2077.REFRESH_ALL".equals(action)) {
            updateAll(ctx, mgr, ids);
        } else if (BluetoothDevice.ACTION_ACL_CONNECTED.equals(action)
                || BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(action)
                || BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED.equals(action)
                || BluetoothAdapter.ACTION_STATE_CHANGED.equals(action)) {
            boolean disconnected = AirPodsManager.handleConnectionBroadcast(ctx, intent);
            updateAll(ctx, mgr, ids);
            if (disconnected) {
                scheduleDelayedRecheck(ctx, goAsync(), 1500L);
            } else if (BluetoothDevice.ACTION_ACL_CONNECTED.equals(action)
                    || (BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED.equals(action)
                        && intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1) == BluetoothProfile.STATE_CONNECTED)) {
                triggerScanAndRefresh(ctx, goAsync());
            }
        }
    }

    private static void scheduleDelayedRecheck(final Context ctx, final PendingResult pr, long delayMs) {
        final Context app = ctx.getApplicationContext();
        MAIN.postDelayed(new Runnable() {
            @Override public void run() {
                try {
                    AirPodsManager.State st = AirPodsManager.readState(app);
                    if (!st.connected) AirPodsManager.clearPersistedBattery(app);
                    AppWidgetManager m = AppWidgetManager.getInstance(app);
                    updateAll(app, m, m.getAppWidgetIds(new ComponentName(app, AirPodsWidgetProvider.class)));
                } finally {
                    if (pr != null) {
                        try { pr.finish(); } catch (Exception ignored) { }
                    }
                }
            }
        }, delayMs);
    }

    private static Runnable refreshRunnable(final Context ctx, final PendingResult pr) {
        final Context app = ctx.getApplicationContext();
        return new Runnable() {
            @Override public void run() {
                try {
                    AppWidgetManager m = AppWidgetManager.getInstance(app);
                    updateAll(app, m, m.getAppWidgetIds(new ComponentName(app, AirPodsWidgetProvider.class)));
                } finally {
                    if (pr != null) {
                        try { pr.finish(); } catch (Exception ignored) { }
                    }
                }
            }
        };
    }

    static void triggerScanAndRefresh(final Context ctx) {
        triggerScanAndRefresh(ctx, null);
    }

    static void triggerScanAndRefresh(final Context ctx, final PendingResult pr) {
        AirPodsManager.triggerBleScan(ctx.getApplicationContext(), refreshRunnable(ctx, pr));
    }

    static void updateAll(Context ctx, AppWidgetManager mgr, int[] ids) {
        if (ids == null || ids.length == 0) return;
        AirPodsManager.State st = AirPodsManager.readState(ctx);
        for (int id : ids) {
            updateOne(ctx, mgr, id, mgr.getAppWidgetOptions(id), st);
        }
    }

    private static void updateOne(Context ctx, AppWidgetManager mgr, int appWidgetId,
                                  Bundle opts, AirPodsManager.State st) {
        float[] dp = resolveWidgetDp(ctx, opts);
        float innerW = Math.max(110f, dp[0]);
        float innerH = Math.max(52f, dp[1]);

        boolean isMini  = innerW < 235f;
        boolean isStrip = !isMini && innerH < 120f;

        Intent btIntent = st.btPermissionGranted
                ? new Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                : new Intent(ctx, WidgetDetailActivity.class)
                    .putExtra(WidgetDetailActivity.EXTRA_WIDGET_ID, "buds")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent piBt = PendingIntent.getActivity(ctx, 1500, btIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        PendingIntent piScan = st.btPermissionGranted
                ? PendingIntent.getBroadcast(ctx, 1501,
                    new Intent(ctx, AirPodsWidgetProvider.class).setAction(ACTION_SCAN),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE)
                : piBt;
        PendingIntent piPrimary = PendingIntent.getBroadcast(ctx, 1502,
                new Intent(ctx, AirPodsWidgetProvider.class).setAction(ACTION_PRIMARY),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent piAnc = PendingIntent.getBroadcast(ctx, 1503,
                new Intent(ctx, AirPodsWidgetProvider.class).setAction(ACTION_MODE_ANC),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent piAmb = PendingIntent.getBroadcast(ctx, 1504,
                new Intent(ctx, AirPodsWidgetProvider.class).setAction(ACTION_MODE_AMB),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent piOff = PendingIntent.getBroadcast(ctx, 1507,
                new Intent(ctx, AirPodsWidgetProvider.class).setAction(ACTION_MODE_OFF),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent piVolDown = PendingIntent.getBroadcast(ctx, 1505,
                new Intent(ctx, AirPodsWidgetProvider.class).setAction(ACTION_VOL_DOWN),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent piVolUp = PendingIntent.getBroadcast(ctx, 1506,
                new Intent(ctx, AirPodsWidgetProvider.class).setAction(ACTION_VOL_UP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        if (isMini) {
            int W = 480;
            int H = Math.max(420, Math.min(640, Math.round(W * (innerH / innerW))));
            Bitmap bmp = renderMini2x2(ctx, st, W, H);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_airpods);
            rv.setImageViewBitmap(R.id.img_airpods_bg, bmp);
            rv.setOnClickPendingIntent(R.id.ap_zone_device, piBt);
            rv.setOnClickPendingIntent(R.id.ap_zone_scan, piScan);
            rv.setOnClickPendingIntent(R.id.ap_zone_vol_down, piVolDown);
            rv.setOnClickPendingIntent(R.id.ap_zone_primary, piPrimary);
            rv.setOnClickPendingIntent(R.id.ap_zone_vol_up, piVolUp);
            mgr.updateAppWidget(appWidgetId, rv);
        } else if (isStrip) {
            int W = 960;
            int H = Math.max(165, Math.min(265, Math.round(W * (innerH / innerW))));
            Bitmap bmp = renderStrip4x1(ctx, st, W, H);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_airpods_strip);
            rv.setImageViewBitmap(R.id.img_airpods_bg, bmp);
            rv.setOnClickPendingIntent(R.id.ap_zone_device, piBt);
            rv.setOnClickPendingIntent(R.id.ap_zone_scan, piScan);
            rv.setOnClickPendingIntent(R.id.ap_zone_primary, piPrimary);
            mgr.updateAppWidget(appWidgetId, rv);
        } else {
            int W = 960;
            int H = Math.max(410, Math.min(820, Math.round(W * (innerH / innerW))));
            Bitmap bmp = renderRings4x2(ctx, st, W, H);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_airpods_rings);
            rv.setImageViewBitmap(R.id.img_airpods_bg, bmp);
            rv.setOnClickPendingIntent(R.id.ap_zone_device, piBt);
            rv.setOnClickPendingIntent(R.id.ap_zone_scan, piScan);
            rv.setOnClickPendingIntent(R.id.ap_btn_0, piAnc);
            rv.setOnClickPendingIntent(R.id.ap_btn_1, piAmb);
            rv.setOnClickPendingIntent(R.id.ap_btn_2, piOff);
            mgr.updateAppWidget(appWidgetId, rv);
        }
    }

    private static float[] resolveWidgetDp(Context ctx, Bundle opts) {
        boolean landscape = ctx.getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        float wDp = 165f, hDp = 165f;
        if (opts != null) {
            if (Build.VERSION.SDK_INT >= 31) {
                ArrayList<SizeF> sizes = opts.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES);
                if (sizes != null && !sizes.isEmpty()) {
                    SizeF chosen = sizes.get(0);
                    for (SizeF s : sizes) {
                        if (landscape ? (s.getWidth() > chosen.getWidth()) : (s.getHeight() > chosen.getHeight())) {
                            chosen = s;
                        }
                    }
                    if (chosen.getWidth() > 40f && chosen.getHeight() > 40f) {
                        return new float[]{chosen.getWidth(), chosen.getHeight()};
                    }
                }
            }
            int minW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
            int maxW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0);
            int minH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0);
            int maxH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
            if (landscape) {
                if (maxW > 40) wDp = maxW;
                if (minH > 40) hDp = minH;
            } else {
                if (minW > 40) wDp = minW;
                if (maxH > 40) hDp = maxH;
            }
        }
        return new float[]{wDp, hDp};
    }

    // =========================================================================
    // PICTURE 03: AUDIO LINK // BUDS — MK.II MULTI-RING TACTICAL GAUGES (4x2 / 4x3)
    // =========================================================================
    static Bitmap renderRings4x2(Context ctx, AirPodsManager.State st, int W, int H) {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        // MK.II Armored HUD Frame (stepped crimson shoulders + cyan side rails + subtle grid)
        CyberStyle.drawHudPanelMk2(c, W, H, 6f, 22f);

        String brand = st.brandTag == null ? "BUDS" : st.brandTag;
        int statusCol = st.connected ? CyberStyle.CYAN : CyberStyle.RED;
        drawMk2AudioHeader(ctx, c, W, 50f, 65f, 25f,
                "AUDIO LINK // " + brand,
                st.connected ? "CONNECTED" : "STANDBY", statusCol);

        boolean roomy = H >= 580;
        float topY = 76f;
        float footY = H - 28f;

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTextAlign(Paint.Align.CENTER);

        // Optional device title when stretched tall (4x3)
        float ringsTop = topY;
        if (roomy) {
            String devName = (st.deviceName == null ? "AUDIO LINK" : st.deviceName).toUpperCase(Locale.US);
            p.setTypeface(CyberStyle.fontBold(ctx));
            p.setTextSize(34f);
            p.setLetterSpacing(0.08f);
            CyberStyle.drawNeonText(c, devName, W * 0.5f, topY + 38f, p,
                    CyberStyle.TEXT, CyberStyle.CYAN, 12f, 5f, 110, 140);
            ringsTop = topY + 56f;
        }

        // Bottom 3 Chamfered MK.II Buttons
        float btnH = roomy ? 88f : 72f;
        float btnY1 = footY - 24f;
        float btnY0 = btnY1 - btnH;

        // 3 Multi-Ring Tactical Gauges centered cleanly in the middle band
        float ringsBandH = btnY0 - ringsTop - 16f;
        float ringR = Math.min(roomy ? 104f : 80f, ringsBandH * 0.37f);
        float ringCy = ringsTop + ringsBandH * 0.45f;

        float cx0 = W * 0.21f;
        float cx1 = W * 0.50f;
        float cx2 = W * 0.79f;

        if (st.hasSplitBattery() || st.protocol == AirPodsManager.PROTO_NOTHING_CMF
                || st.protocol == AirPodsManager.PROTO_APPLE_AIRPODS) {
            drawMk2Gauge(ctx, c, cx0, ringCy, ringR, "LEFT",
                    st.leftPct < 0 ? "--%" : (st.leftPct + "%" + (st.leftCharging ? "+" : "")),
                    st.leftPct < 0 ? 0f : (st.leftPct / 100f),
                    CyberStyle.CYAN, st.leftPct >= 0);
            drawMk2Gauge(ctx, c, cx1, ringCy, ringR, "CASE",
                    st.casePct < 0 ? "--%" : (st.casePct + "%" + (st.caseCharging ? "+" : "")),
                    st.casePct < 0 ? 0f : (st.casePct / 100f),
                    CyberStyle.RED, st.casePct >= 0);
            drawMk2Gauge(ctx, c, cx2, ringCy, ringR, "RIGHT",
                    st.rightPct < 0 ? "--%" : (st.rightPct + "%" + (st.rightCharging ? "+" : "")),
                    st.rightPct < 0 ? 0f : (st.rightPct / 100f),
                    CyberStyle.CYAN, st.rightPct >= 0);
        } else {
            int bat = st.heroBatteryPct();
            drawMk2Gauge(ctx, c, cx0, ringCy, ringR, "BATTERY",
                    bat < 0 ? "--%" : (bat + "%"),
                    bat < 0 ? 0f : (bat / 100f),
                    CyberStyle.CYAN, st.connected && bat >= 0);
            drawMk2Gauge(ctx, c, cx1, ringCy, ringR, "VOLUME",
                    st.volumePct + "%",
                    st.volumePct / 100f,
                    CyberStyle.RED, st.connected);
            drawMk2Gauge(ctx, c, cx2, ringCy, ringR, "LINK",
                    st.connected ? "ON" : "OFF",
                    st.connected ? 1f : 0f,
                    st.connected ? CyberStyle.CYAN : CyberStyle.RED, st.connected);
        }

        // Bottom 3 MK.II Buttons (matching Picture 03: VOL - | ▶ PLAY | VOL +, or ANC | AMB | OFF on CMF)
        float padX = 36f, gap = 16f;
        float tileW = (W - padX * 2f - gap * 2f) / 3f;
        boolean isCmf = (st.protocol == AirPodsManager.PROTO_NOTHING_CMF && st.connected);

        if (isCmf) {
            drawMk2ControlButton(ctx, c, padX, btnY0, tileW, btnH,
                    "ANC", false, st.mode == AirPodsManager.MODE_ANC, CyberStyle.CYAN);
            drawMk2ControlButton(ctx, c, padX + tileW + gap, btnY0, tileW, btnH,
                    "AMBIENT", false, st.mode == AirPodsManager.MODE_TRANSPARENCY, CyberStyle.CYAN);
            drawMk2ControlButton(ctx, c, padX + (tileW + gap) * 2f, btnY0, tileW, btnH,
                    "OFF", false, st.mode == AirPodsManager.MODE_OFF, CyberStyle.RED);
        } else {
            drawMk2ControlButton(ctx, c, padX, btnY0, tileW, btnH,
                    "VOL -", false, false, CyberStyle.CYAN);
            drawMk2ControlButton(ctx, c, padX + tileW + gap, btnY0, tileW, btnH,
                    st.musicPlaying ? "PAUSE" : "PLAY", !st.musicPlaying, st.connected, CyberStyle.CYAN);
            drawMk2ControlButton(ctx, c, padX + (tileW + gap) * 2f, btnY0, tileW, btnH,
                    "VOL +", false, false, CyberStyle.CYAN);
        }

        // Footer
        p.setTextAlign(Paint.Align.LEFT);
        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(17f);
        p.setLetterSpacing(0.06f);
        p.setColor(CyberStyle.MUTED);
        c.drawText("LINK // " + (st.statusNote == null ? "STANDBY" : st.statusNote), 38f, footY, p);

        CyberStyle.drawHazardStripes(c, W - 114f, footY - 12f, W - 38f, footY - 1f, CyberStyle.RED, 6.5f);
        p.setTextAlign(Paint.Align.RIGHT);
        p.setColor(CyberStyle.MUTED);
        c.drawText("TAP RINGS TO SYNC", W - 126f, footY, p);

        return bmp;
    }

    private static void drawMk2Gauge(Context ctx, Canvas c, float cx, float cy, float r,
                                     String label, String valueTxt, float frac,
                                     int accentCol, boolean lit) {
        CyberStyle.drawTacticalMultiRing(c, cx, cy, r, frac, accentCol, lit);

        // Centered bold value inside ring with two-pass holographic neon glow
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(r * 0.50f);
        int valCol = "--%".equals(valueTxt) ? CyberStyle.CYAN : CyberStyle.TEXT;
        int glowCol = (lit && !"OFF".equals(valueTxt)) ? accentCol : CyberStyle.CYAN;
        CyberStyle.drawNeonText(c, valueTxt, cx, cy + r * 0.16f, p,
                valCol, glowCol, 14f, 6f, lit ? 135 : 85, lit ? 165 : 100);

        // Label cleanly positioned under open bottom notch with matching neon bloom
        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(22f);
        p.setLetterSpacing(0.09f);
        CyberStyle.drawNeonText(c, label, cx, cy + r + 17f, p,
                accentCol, accentCol, 9f, 4f, 115, 140);
    }

    private static void drawMk2AudioHeader(Context ctx, Canvas c, int w, float baselineY, float dividerY,
                                           float textSize, String title, String statusText, int statusCol) {
        Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG);
        hp.setTypeface(CyberStyle.fontBold(ctx));
        hp.setLetterSpacing(0.07f);

        float rightCursor = w - 34f;
        float midY = baselineY - textSize * 0.30f;

        if (statusText != null && !statusText.isEmpty()) {
            hp.setTextAlign(Paint.Align.RIGHT);
            hp.setTextSize(textSize - 2f);
            CyberStyle.drawNeonText(c, statusText, rightCursor, baselineY, hp,
                    statusCol, statusCol, 9f, 4f, 115, 145);
            rightCursor -= hp.measureText(statusText) + 14f;
        }
        CyberStyle.drawGlowDot(c, rightCursor - 6f, midY, 6f, statusCol, 12f);
        rightCursor -= 26f;

        float stripeW = w >= 720 ? 104f : 64f;
        if (rightCursor - stripeW > w * 0.42f) {
            CyberStyle.drawHazardStripes(c, rightCursor - stripeW, midY - 6f, rightCursor, midY + 6f, CyberStyle.RED, 8.5f);
            rightCursor -= (stripeW + 16f);
        }

        hp.setTextAlign(Paint.Align.LEFT);
        hp.setTextSize(textSize);
        CyberStyle.drawNeonText(c, title, 34f, baselineY, hp,
                CyberStyle.CYAN, CyberStyle.CYAN, 11f, 5f, 130, 165);

        Paint div = new Paint();
        div.setColor(0x665EF6FF);
        c.drawRect(32f, dividerY, w - 32f, dividerY + 1.8f, div);
    }

    private static void drawMk2ControlButton(Context ctx, Canvas c, float x0, float y0, float w, float h,
                                             String label, boolean showPlayTriangle,
                                             boolean active, int accent) {
        CyberStyle.drawMk2Button(c, x0, y0, x0 + w, y0 + h, 12f, active, accent);

        float cx = x0 + w * 0.5f;
        float cy = y0 + h * 0.5f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(28f);
        p.setLetterSpacing(0.08f);
        p.setColor(CyberStyle.TEXT);

        if (showPlayTriangle) {
            float tw = p.measureText(label);
            float triS = 11f;
            float gap = 12f;
            float left = cx - (triS * 1.4f + gap + tw) * 0.5f;

            Path tri = new Path();
            tri.moveTo(left, cy - triS);
            tri.lineTo(left + triS * 1.55f, cy);
            tri.lineTo(left, cy + triS);
            tri.close();

            Paint tg = new Paint(Paint.ANTI_ALIAS_FLAG);
            tg.setColor(0x885EF6FF);
            tg.setMaskFilter(new BlurMaskFilter(6f, BlurMaskFilter.Blur.NORMAL));
            c.drawPath(tri, tg);
            Paint tc = new Paint(Paint.ANTI_ALIAS_FLAG);
            tc.setColor(CyberStyle.CYAN);
            c.drawPath(tri, tc);

            p.setTextAlign(Paint.Align.LEFT);
            CyberStyle.drawNeonText(c, label, left + triS * 1.55f + gap, cy + 10f, p,
                    CyberStyle.TEXT, CyberStyle.CYAN, 9f, 4f, 100, 125);
        } else {
            p.setTextAlign(Paint.Align.CENTER);
            CyberStyle.drawNeonText(c, label, cx, cy + 10f, p,
                    CyberStyle.TEXT, active ? accent : CyberStyle.CYAN, 9f, 4f, active ? 120 : 85, active ? 145 : 105);
        }
    }

    // =========================================================================
    // 4x1 MINIMAL STRIP (MK.II Armored Frame + 3 Capsule Pills + ANC/Play Button)
    // =========================================================================
    static Bitmap renderStrip4x1(Context ctx, AirPodsManager.State st, int W, int H) {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        CyberStyle.drawHudPanelMk2(c, W, H, 5f, 16f);

        float cy = (H - 18f) * 0.5f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        String dev = (st.deviceName == null ? "AUDIO LINK" : st.deviceName).toUpperCase(Locale.US);
        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(28f);
        p.setColor(CyberStyle.TEXT);
        while (dev.length() > 3 && p.measureText(dev) > 215f) dev = dev.substring(0, dev.length() - 1);
        c.drawText(dev, 34f, cy - 2f, p);

        int dotCol = st.connected ? COL_SAFE : CyberStyle.RED;
        CyberStyle.drawGlowDot(c, 41f, cy + 22f, 5f, dotCol, 9f);
        p.setTypeface(CyberStyle.fontSemiBold(ctx));
        p.setTextSize(18f);
        p.setColor(dotCol);
        c.drawText(st.connected ? "CONNECTED" : (st.statusNote == null ? "STANDBY" : st.statusNote), 56f, cy + 28f, p);

        float pillsX0 = 266f;
        float btnW = 148f;
        float btnX0 = W - 30f - btnW;
        float pillsW = btnX0 - pillsX0 - 16f;
        float pGap = 12f;
        float capW = (pillsW - pGap * 2f) / 3f;
        float capH = Math.min(72f, H * 0.38f);
        float capY0 = cy - capH * 0.5f;

        if (st.hasSplitBattery() || st.protocol == AirPodsManager.PROTO_NOTHING_CMF
                || st.protocol == AirPodsManager.PROTO_APPLE_AIRPODS) {
            drawCapsulePill(ctx, c, pillsX0, capY0, capW, capH, "L", st.leftPct, st.leftCharging);
            drawCapsulePill(ctx, c, pillsX0 + (capW + pGap), capY0, capW, capH, "R", st.rightPct, st.rightCharging);
            drawCapsulePill(ctx, c, pillsX0 + (capW + pGap) * 2f, capY0, capW, capH, "C", st.casePct, st.caseCharging);
        } else {
            drawCapsulePill(ctx, c, pillsX0, capY0, capW, capH, "BAT", st.heroBatteryPct(), false);
            drawCapsulePill(ctx, c, pillsX0 + (capW + pGap), capY0, capW, capH, "VOL", st.volumePct, false);
            drawCapsulePill(ctx, c, pillsX0 + (capW + pGap) * 2f, capY0, capW, capH, "BT", st.connected ? 100 : 0, false);
        }

        boolean isCmf = (st.protocol == AirPodsManager.PROTO_NOTHING_CMF && st.connected);
        String topTxt = isCmf
                ? (st.mode == AirPodsManager.MODE_ANC ? "ANC" : (st.mode == AirPodsManager.MODE_TRANSPARENCY ? "AMB" : "OFF"))
                : (st.musicPlaying ? "PAUSE" : "PLAY");
        boolean lit = isCmf ? (st.mode != AirPodsManager.MODE_OFF) : st.connected;
        int acc = (isCmf && st.mode == AirPodsManager.MODE_TRANSPARENCY) ? CyberStyle.RED : CyberStyle.CYAN;

        float btnH = Math.min(92f, H - 52f);
        float btnY0 = cy - btnH * 0.5f;
        CyberStyle.drawMk2Button(c, btnX0, btnY0, btnX0 + btnW, btnY0 + btnH, 10f, lit, acc);

        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(28f);
        p.setColor(lit ? acc : CyberStyle.TEXT);
        c.drawText(topTxt, btnX0 + btnW * 0.5f, cy + 4f, p);
        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(15f);
        p.setColor(CyberStyle.MUTED);
        c.drawText(isCmf ? "MODE" : "MEDIA", btnX0 + btnW * 0.5f, cy + 26f, p);

        int heroPct = st.heroBatteryPct();
        float frac = heroPct >= 0 ? (heroPct / 100f) : (st.connected ? (st.volumePct / 100f) : 0f);
        CyberStyle.drawGlowingSegmentedBar(c, 34f, H - 26f, W - 68f, 7f, 24, frac,
                st.connected ? CyberStyle.CYAN : 0x55233248, 0x44233248);

        return bmp;
    }

    // =========================================================================
    // 2x2 MINI HUD (MK.II Armored Frame + Sonic Ring + 3 MK.II Buttons)
    // =========================================================================
    static Bitmap renderMini2x2(Context ctx, AirPodsManager.State st, int W, int H) {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        CyberStyle.drawHudPanelMk2(c, W, H, 6f, 20f);

        String hdr = "AUDIO // " + (st.brandTag == null ? "BUDS" : st.brandTag);
        int dotCol = st.connected ? CyberStyle.CYAN : CyberStyle.RED;
        drawMk2AudioHeader(ctx, c, W, 50f, 64f, 23f, hdr, null, dotCol);

        int heroPct = st.heroBatteryPct();
        boolean lowBat = heroPct >= 0 && heroPct <= 20;
        int accentCol = !st.connected ? CyberStyle.OFF_UI : (lowBat ? CyberStyle.RED : CyberStyle.CYAN);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        String devName = (st.deviceName == null ? "NO AUDIO" : st.deviceName).toUpperCase(Locale.US);
        p.setTypeface(CyberStyle.fontSemiBold(ctx));
        p.setTextSize(21f);
        p.setLetterSpacing(0.06f);
        p.setColor(st.connected ? CyberStyle.CYAN : CyberStyle.MUTED);
        while (devName.length() > 3 && p.measureText(devName) > 256f) {
            devName = devName.substring(0, devName.length() - 1);
        }
        c.drawText(devName, 36f, 102f, p);

        String heroTxt = !st.btEnabled ? "OFF"
                : (heroPct >= 0 ? (heroPct + "%") : (st.connected ? "LIVE" : "IDLE"));
        p.setTypeface(CyberStyle.fontBold(ctx));
        float heroSz = heroTxt.length() >= 4 ? 80f : 92f;
        p.setTextSize(heroSz);
        while (p.measureText(heroTxt) > 248f && heroSz > 56f) {
            heroSz -= 2f;
            p.setTextSize(heroSz);
        }
        CyberStyle.drawNeonText(c, heroTxt, 36f, 186f, p,
                st.connected ? (lowBat ? CyberStyle.RED : CyberStyle.TEXT) : CyberStyle.MUTED,
                st.connected ? (lowBat ? CyberStyle.RED : CyberStyle.CYAN) : CyberStyle.CYAN,
                16f, 7f, st.connected ? 130 : 85, st.connected ? 160 : 95);

        String subTxt = !st.btPermissionGranted ? "TAP TO ALLOW BT"
                : (!st.btEnabled ? "BLUETOOTH DISABLED"
                : (st.anyCharging() ? "CHARGING // ACTIVE"
                : (st.connected ? "AUDIO LINK ACTIVE" : "TAP TO CONNECT")));
        p.setTypeface(CyberStyle.fontSemiBold(ctx));
        p.setTextSize(19f);
        p.setLetterSpacing(0.05f);
        p.setColor(st.connected ? CyberStyle.MUTED : CyberStyle.RED);
        c.drawText(subTxt, 36f, 222f, p);

        float ringFrac = heroPct >= 0 ? (heroPct / 100f) : (st.connected ? (st.volumePct / 100f) : 0f);
        CyberStyle.drawTacticalMultiRing(c, 368f, 160f, 56f, ringFrac,
                st.connected ? accentCol : CyberStyle.RED, st.connected);

        // Minimal waveform inside 2x2 ring
        int waveCol = st.connected ? CyberStyle.CYAN : CyberStyle.OFF_UI;
        float[] heights = {12f, 24f, 34f, 20f, 14f};
        for (int i = 0; i < heights.length; i++) {
            float bx = 368f + (i - 2) * 10f;
            float hh = heights[i] * 0.5f;
            int col = (st.connected && i == 2) ? CyberStyle.RED : waveCol;
            CyberStyle.drawGlowLine(c, bx, 160f - hh, bx, 160f + hh, col, 3.8f, st.connected ? 5f : 0f, 140);
        }

        float stripY = H * 0.52f;
        if (st.hasSplitBattery()) {
            float x0 = 36f, totalW = W - 72f, gap = 10f;
            float pillW = (totalW - gap * 2f) / 3f;
            drawSplitPill(ctx, c, x0, stripY, pillW, 52f, "L", st.leftPct, st.leftCharging);
            drawSplitPill(ctx, c, x0 + pillW + gap, stripY, pillW, 52f, "C", st.casePct, st.caseCharging);
            drawSplitPill(ctx, c, x0 + (pillW + gap) * 2f, stripY, pillW, 52f, "R", st.rightPct, st.rightCharging);
        } else {
            p.setTypeface(CyberStyle.fontMedium(ctx));
            p.setTextSize(19f);
            p.setColor(CyberStyle.MUTED);
            c.drawText("OUTPUT VOLUME", 36f, stripY + 16f, p);
            p.setTypeface(CyberStyle.fontSemiBold(ctx));
            p.setTextAlign(Paint.Align.RIGHT);
            p.setColor(CyberStyle.TEXT);
            c.drawText(st.volumePct + "%", W - 36f, stripY + 16f, p);
            p.setTextAlign(Paint.Align.LEFT);
            CyberStyle.drawGlowingSegmentedBar(c, 36f, stripY + 28f, W - 72f, 16f, 16,
                    st.volumePct / 100f, st.connected ? CyberStyle.CYAN : CyberStyle.RED, 0x55233248);
        }

        float bx0 = 36f, bTotalW = W - 72f, bGap = 12f;
        float btnW = (bTotalW - bGap * 2f) / 3f;
        float by1 = H - 74f;
        float by0 = by1 - 80f;

        drawActionButton(ctx, c, bx0, by0, bx0 + btnW, by1, "-", "VOL", false, CyberStyle.CYAN);
        float midX0 = bx0 + btnW + bGap;
        if (st.protocol == AirPodsManager.PROTO_NOTHING_CMF && st.connected) {
            String modeTop = st.mode == AirPodsManager.MODE_ANC ? "ANC"
                    : (st.mode == AirPodsManager.MODE_TRANSPARENCY ? "AMB" : "OFF");
            drawActionButton(ctx, c, midX0, by0, midX0 + btnW, by1, modeTop, "MODE",
                    st.mode != AirPodsManager.MODE_OFF,
                    st.mode == AirPodsManager.MODE_TRANSPARENCY ? CyberStyle.RED : CyberStyle.CYAN);
        } else {
            drawActionButton(ctx, c, midX0, by0, midX0 + btnW, by1,
                    st.musicPlaying ? "PAUSE" : "PLAY", "MEDIA", st.connected, CyberStyle.CYAN);
        }
        float rx0 = bx0 + (btnW + bGap) * 2f;
        drawActionButton(ctx, c, rx0, by0, rx0 + btnW, by1, "+", "VOL", false, CyberStyle.CYAN);

        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(19f);
        p.setColor(CyberStyle.MUTED);
        c.drawText("VOL " + st.volumePct + "%  //  TAP SYNC", 36f, H - 36f, p);
        p.setTextAlign(Paint.Align.RIGHT);
        p.setColor(st.connected ? CyberStyle.CYAN : CyberStyle.RED);
        c.drawText(st.statusNote == null ? "STANDBY" : st.statusNote, W - 36f, H - 36f, p);

        return bmp;
    }

    private static void drawCapsulePill(Context ctx, Canvas c, float x0, float y0, float w, float h,
                                        String tag, int pct, boolean charging) {
        int col = pct < 0 ? CyberStyle.OFF_UI : (pct <= 20 ? CyberStyle.RED : CyberStyle.CYAN);
        CyberStyle.drawGlassCard(c, x0, y0, x0 + w, y0 + h, 10f,
                0xE00B1424, 0xE0050912, (col & 0x00FFFFFF) | 0x77000000, 1.6f, false, 0);

        float pad = 12f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(CyberStyle.fontSemiBold(ctx));
        p.setTextSize(19f);
        p.setColor(CyberStyle.MUTED);
        c.drawText(tag, x0 + pad, y0 + 27f, p);

        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(23f);
        p.setTextAlign(Paint.Align.RIGHT);
        p.setColor(pct < 0 ? CyberStyle.MUTED : CyberStyle.TEXT);
        c.drawText(pct < 0 ? "--%" : (pct + "%" + (charging ? "+" : "")), x0 + w - pad, y0 + 28f, p);
        p.setTextAlign(Paint.Align.LEFT);

        float barY = y0 + h - 22f;
        float barW = w - pad * 2f;
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(0x66233248);
        c.drawRoundRect(new RectF(x0 + pad, barY, x0 + pad + barW, barY + 11f), 5f, 5f, bg);
        if (pct > 0) {
            float fillW = Math.max(10f, barW * (pct / 100f));
            Paint fg = new Paint(Paint.ANTI_ALIAS_FLAG);
            fg.setColor(col);
            c.drawRoundRect(new RectF(x0 + pad, barY, x0 + pad + fillW, barY + 11f), 5f, 5f, fg);
        }
    }

    private static void drawSplitPill(Context ctx, Canvas c, float x0, float y0, float w, float h,
                                      String tag, int pct, boolean charging) {
        int col = pct < 0 ? CyberStyle.OFF_UI : (pct <= 20 ? CyberStyle.RED : CyberStyle.CYAN);
        CyberStyle.drawGlassCard(c, x0, y0, x0 + w, y0 + h, 8f,
                0xE00B1424, 0xE0050912, (col & 0x00FFFFFF) | 0x77000000, 1.6f, false, 0);
        Paint bar = new Paint();
        bar.setColor(col);
        c.drawRect(x0 + 1f, y0 + 10f, x0 + 5f, y0 + h - 10f, bar);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(CyberStyle.fontSemiBold(ctx));
        p.setTextSize(19f);
        p.setColor(CyberStyle.MUTED);
        c.drawText(tag, x0 + 14f, y0 + 33f, p);

        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(25f);
        p.setTextAlign(Paint.Align.RIGHT);
        p.setColor(pct < 0 ? CyberStyle.MUTED : CyberStyle.TEXT);
        c.drawText(pct < 0 ? "--" : (pct + "%" + (charging ? "+" : "")), x0 + w - 12f, y0 + 35f, p);
    }

    private static void drawActionButton(Context ctx, Canvas c, float x0, float y0, float x1, float y1,
                                         String mainText, String subText, boolean highlighted, int accent) {
        CyberStyle.drawMk2Button(c, x0, y0, x1, y1, 9f, highlighted, accent);
        float cx = (x0 + x1) * 0.5f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(mainText.length() <= 2 ? 34f : 24f);
        p.setColor(highlighted ? accent : CyberStyle.TEXT);
        c.drawText(mainText, cx, y0 + 42f, p);
        p.setTypeface(CyberStyle.fontSemiBold(ctx));
        p.setTextSize(15f);
        p.setLetterSpacing(0.08f);
        p.setColor(highlighted ? CyberStyle.TEXT : CyberStyle.MUTED);
        c.drawText(subText, cx, y1 - 13f, p);
    }
}
