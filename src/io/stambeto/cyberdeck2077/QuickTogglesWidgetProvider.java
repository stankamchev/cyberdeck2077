package io.stambeto.cyberdeck2077;

import android.Manifest;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.location.LocationManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.RemoteViews;

/** CYBERWARE // QUICK TOGGLES (4x2): Spacious 4-card HUD for Torch, Focus (DND), 5G/Wi-Fi, and Location. */
public final class QuickTogglesWidgetProvider extends AppWidgetProvider {
    static final String ACTION_TORCH = "io.stambeto.cyberdeck2077.QT_TORCH";
    static final String ACTION_FOCUS = "io.stambeto.cyberdeck2077.QT_FOCUS";
    static final String ACTION_WIFI = "io.stambeto.cyberdeck2077.QT_WIFI";
    static final String ACTION_LOCATION = "io.stambeto.cyberdeck2077.QT_LOCATION";

    private static final String PREFS = "cyberdeck_qt";
    private static final String KEY_TORCH = "torchOn";
    private static final int W = 1000;
    private static final int H = 500;

    @Override public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        updateAll(ctx, mgr, ids);
    }

    @Override public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager mgr,
                                                    int appWidgetId, Bundle newOptions) {
        super.onAppWidgetOptionsChanged(ctx, mgr, appWidgetId, newOptions);
        updateAll(ctx, mgr, new int[]{appWidgetId});
    }

    @Override public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        String action = intent == null ? null : intent.getAction();
        if (action == null) return;

        if (ACTION_TORCH.equals(action)) {
            toggleTorch(ctx);
        } else if (ACTION_FOCUS.equals(action)) {
            toggleFocusDnd(ctx);
        } else if (ACTION_WIFI.equals(action)) {
            openWifiPanel(ctx);
        } else if (ACTION_LOCATION.equals(action)) {
            toggleOrOpenLocation(ctx);
        } else if (LocationManager.MODE_CHANGED_ACTION.equals(action)) {
            AppWidgetManager smgr = AppWidgetManager.getInstance(ctx);
            SectorMapWidgetProvider.updateAll(ctx, smgr,
                    smgr.getAppWidgetIds(new ComponentName(ctx, SectorMapWidgetProvider.class)), true);
        } else if (!"io.stambeto.cyberdeck2077.REFRESH_ALL".equals(action)
                && !NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED.equals(action)
                && !WifiManager.WIFI_STATE_CHANGED_ACTION.equals(action)) {
            return;
        }

        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        updateAll(ctx, mgr, mgr.getAppWidgetIds(new ComponentName(ctx, QuickTogglesWidgetProvider.class)));
    }

    static boolean setTorchKnownState(Context ctx, boolean enabled) {
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        boolean prev = p.getBoolean(KEY_TORCH, false);
        if (prev == enabled) return false;
        p.edit().putBoolean(KEY_TORCH, enabled).apply();
        return true;
    }

    private static void toggleTorch(Context ctx) {
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        boolean next = !p.getBoolean(KEY_TORCH, false);
        try {
            CameraManager cm = (CameraManager) ctx.getSystemService(Context.CAMERA_SERVICE);
            if (cm == null) return;
            String rearId = findFlashCamera(cm);
            if (rearId == null) return;
            cm.setTorchMode(rearId, next);
            p.edit().putBoolean(KEY_TORCH, next).apply();
        } catch (Exception ignored) { }
    }

    static String findFlashCamera(CameraManager cm) {
        try {
            for (String id : cm.getCameraIdList()) {
                CameraCharacteristics cc = cm.getCameraCharacteristics(id);
                Boolean hasFlash = cc.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                Integer facing = cc.get(CameraCharacteristics.LENS_FACING);
                if (Boolean.TRUE.equals(hasFlash)
                        && (facing == null || facing == CameraCharacteristics.LENS_FACING_BACK)) {
                    return id;
                }
            }
        } catch (Exception ignored) { }
        return null;
    }

    private static boolean hasDndPolicyAccess(Context ctx) {
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            return nm != null && nm.isNotificationPolicyAccessGranted();
        } catch (Exception e) {
            return false;
        }
    }

    private static void toggleFocusDnd(Context ctx) {
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (!nm.isNotificationPolicyAccessGranted()) {
                launchBridge(ctx, QuickToggleBridgeActivity.TARGET_FOCUS);
                return;
            }
            boolean currentlyOn = isFocusDndOn(ctx);
            nm.setInterruptionFilter(currentlyOn
                    ? NotificationManager.INTERRUPTION_FILTER_ALL
                    : NotificationManager.INTERRUPTION_FILTER_PRIORITY);
        } catch (Exception ignored) { }
    }

    private static void openWifiPanel(Context ctx) {
        launchBridge(ctx, QuickToggleBridgeActivity.TARGET_UPLINK);
    }

    private static boolean hasSecureSettingsPermission(Context ctx) {
        return ctx.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS)
                == PackageManager.PERMISSION_GRANTED;
    }

    private static void toggleOrOpenLocation(Context ctx) {
        if (hasSecureSettingsPermission(ctx)) {
            try {
                boolean currentlyOn = isLocationEnabled(ctx);
                int nextMode = currentlyOn ? Settings.Secure.LOCATION_MODE_OFF : Settings.Secure.LOCATION_MODE_HIGH_ACCURACY;
                Settings.Secure.putInt(ctx.getContentResolver(), Settings.Secure.LOCATION_MODE, nextMode);
                final Context appCtx = ctx.getApplicationContext();
                new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                    @Override public void run() {
                        appCtx.sendBroadcast(new Intent(appCtx, SectorMapWidgetProvider.class)
                                .setAction(SectorStore.ACTION_REFRESH));
                    }
                }, 250L);
                return;
            } catch (Exception ignored) { }
        }
        launchBridge(ctx, QuickToggleBridgeActivity.TARGET_LOCATION);
    }

    private static void launchBridge(Context ctx, String target) {
        Intent i = new Intent(ctx, QuickToggleBridgeActivity.class)
                .putExtra(QuickToggleBridgeActivity.EXTRA_TARGET, target);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        try {
            ctx.startActivity(i);
        } catch (Exception ignored) { }
    }

    private static boolean isFocusDndOn(Context ctx) {
        try {
            int zen = Settings.Global.getInt(ctx.getContentResolver(), "zen_mode", -1);
            if (zen >= 0) return zen != 0;
        } catch (Exception ignored) { }
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            return nm != null && nm.getCurrentInterruptionFilter() != NotificationManager.INTERRUPTION_FILTER_ALL;
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean isWifiEnabled(Context ctx) {
        try {
            // WifiManager.isWifiEnabled() accurately ignores background Location ScanOnlyModeState
            WifiManager wm = (WifiManager) ctx.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm != null) return wm.isWifiEnabled();
        } catch (Exception ignored) { }
        try {
            return Settings.Global.getInt(ctx.getContentResolver(), Settings.Global.WIFI_ON, 0) == 1;
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean isWifiConnected(Context ctx) {
        try {
            ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            Network net = cm.getActiveNetwork();
            if (net != null) {
                NetworkCapabilities caps = cm.getNetworkCapabilities(net);
                if (caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                        && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                    return true;
                }
            }
            for (Network n : cm.getAllNetworks()) {
                NetworkCapabilities caps = cm.getNetworkCapabilities(n);
                if (caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                        && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                    return true;
                }
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean isCellularConnected(Context ctx) {
        try {
            if (Settings.Global.getInt(ctx.getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 0) != 0) {
                return false;
            }
        } catch (Exception ignored) { }
        try {
            ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                Network active = cm.getActiveNetwork();
                if (active != null) {
                    NetworkCapabilities caps = cm.getNetworkCapabilities(active);
                    if (caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                            && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                        return true;
                    }
                }
                for (Network n : cm.getAllNetworks()) {
                    NetworkCapabilities caps = cm.getNetworkCapabilities(n);
                    if (caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                            && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                        return true;
                    }
                }
            }
        } catch (Exception ignored) { }
        try {
            return Settings.Global.getInt(ctx.getContentResolver(), "mobile_data", 0) == 1;
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean isLocationEnabled(Context ctx) {
        try {
            LocationManager lm = (LocationManager) ctx.getSystemService(Context.LOCATION_SERVICE);
            return lm != null && lm.isLocationEnabled();
        } catch (Exception e) {
            return false;
        }
    }

    private static PendingIntent actionPi(Context ctx, String action, int code) {
        Intent i = new Intent(ctx, QuickTogglesWidgetProvider.class).setAction(action);
        return PendingIntent.getBroadcast(ctx, code, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void updateAll(Context ctx, AppWidgetManager mgr, int[] ids) {
        if (ids == null || ids.length == 0) return;

        boolean torchOn = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_TORCH, false);
        boolean focusOn = isFocusDndOn(ctx);
        boolean wifiOn = isWifiEnabled(ctx);
        boolean wifiConn = wifiOn && isWifiConnected(ctx);
        boolean cellConn = !wifiConn && isCellularConnected(ctx);
        boolean locOn = isLocationEnabled(ctx);

        PendingIntent pRefresh = actionPi(ctx, "io.stambeto.cyberdeck2077.REFRESH_ALL", 3100);
        PendingIntent pTorch = actionPi(ctx, ACTION_TORCH, 3101);
        PendingIntent pFocus = hasDndPolicyAccess(ctx)
                ? actionPi(ctx, ACTION_FOCUS, 3102)
                : bridgePi(ctx, QuickToggleBridgeActivity.TARGET_FOCUS, 3102);
        PendingIntent pWifi = bridgePi(ctx, QuickToggleBridgeActivity.TARGET_UPLINK, 3103);
        PendingIntent pLoc = hasSecureSettingsPermission(ctx)
                ? actionPi(ctx, ACTION_LOCATION, 3104)
                : bridgePi(ctx, QuickToggleBridgeActivity.TARGET_LOCATION, 3104);

        for (int id : ids) {
            int[] dim = computeDimensions(mgr, id);
            Bitmap bmp = render(ctx, dim[0], dim[1], torchOn, focusOn, wifiOn, wifiConn, cellConn, locOn);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_quicktoggles);
            rv.setImageViewBitmap(R.id.img_quicktoggles, bmp);
            rv.setOnClickPendingIntent(R.id.root_quicktoggles, pRefresh);
            rv.setOnClickPendingIntent(R.id.qt_torch, pTorch);
            rv.setOnClickPendingIntent(R.id.qt_focus, pFocus);
            rv.setOnClickPendingIntent(R.id.qt_wifi, pWifi);
            rv.setOnClickPendingIntent(R.id.qt_location, pLoc);
            mgr.updateAppWidget(id, rv);
        }
    }

    private static int[] computeDimensions(AppWidgetManager mgr, int widgetId) {
        Bundle opts = mgr.getAppWidgetOptions(widgetId);
        int minW = opts == null ? 0 : opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
        int minH = opts == null ? 0 : opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0);
        if (minW <= 0 || minH <= 0) return new int[]{W, H};
        float ratio = (float) minH / (float) minW;
        int outW = 1000;
        int outH = Math.max(300, Math.min(920, Math.round(outW * ratio)));
        return new int[]{outW, outH};
    }

    private static PendingIntent bridgePi(Context ctx, String target, int code) {
        Intent i = new Intent(ctx, QuickToggleBridgeActivity.class)
                .putExtra(QuickToggleBridgeActivity.EXTRA_TARGET, target);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        return PendingIntent.getActivity(ctx, code, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static Bitmap render(Context ctx, int w, int h, boolean torchOn, boolean focusOn,
                                 boolean wifiOn, boolean wifiConn, boolean cellConn, boolean locOn) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        boolean compact = h < 420;

        // Clean single-border Neon Crimson outer frame
        CyberStyle.drawHudPanel(c, w, h, 8f, compact ? 16f : 24f, 4.5f);

        // Unified Weather-style header: title at left (x=36), red stripes + [ 01 ] on right
        float headerH = h * 0.150f;
        float headerBase = compact ? 44f : CyberStyle.HDR_BASELINE_Y;
        float headerDiv = Math.min(headerH - 2f, compact ? 56f : CyberStyle.HDR_DIVIDER_Y);
        CyberStyle.drawWidgetHeaderAt(ctx, c, w, headerBase, headerDiv, CyberStyle.HDR_TEXT_SIZE,
                "CYBERWARE // QUICK TOGGLES",
                true, CyberStyle.RED,
                true, CyberStyle.CYAN,
                "[ 01 ]", CyberStyle.MUTED,
                true);

        // 4 full-width Cyberware module cards with pill switches & telemetry (150 / 730 / 120)
        float cardsTop = headerDiv + 10f;
        float footerTop = h * 0.880f;
        float cardsBot = footerTop - 8f;

        drawModuleCard(ctx, c, 24f, cardsTop, 252f, cardsBot,
                "TORCH", "FLASHLIGHT", torchOn ? "LUMEN // HIGH" : "LUMEN // IDLE",
                torchOn, CyberStyle.TEXT, 0);

        drawModuleCard(ctx, c, 265f, cardsTop, 493f, cardsBot,
                "FOCUS", "DND MODE", focusOn ? "MUTE // ACTIVE" : "MUTE // READY",
                focusOn, CyberStyle.RED, 1);

        boolean netOn = wifiConn || wifiOn || cellConn;
        String netTitle = (wifiConn || wifiOn) ? "WI-FI" : (cellConn ? "5G NET" : "NET");
        String netSub = (wifiConn || wifiOn) ? "NET // UPLINK" : (cellConn ? "MOBILE // 5G" : "NET // UPLINK");
        String netFooter = wifiConn ? "WIFI // LOCKED"
                : (wifiOn ? "WIFI // SCAN" : (cellConn ? "5G // ACTIVE" : "NET // OFFLINE"));
        drawModuleCard(ctx, c, 507f, cardsTop, 735f, cardsBot,
                netTitle, netSub, netFooter,
                netOn, CyberStyle.CYAN, 2);

        drawModuleCard(ctx, c, 748f, cardsTop, 976f, cardsBot,
                "LOCATION", "GPS // SAT", locOn ? "SAT // LOCKED" : "SAT // OFFLINE",
                locOn, CyberStyle.RED, 3);

        // Footer telemetry strip
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(CyberStyle.CONTROL);
        c.drawRect(34f, footerTop, w - 34f, footerTop + 2f, p);

        float fMid = footerTop + (h - 10f - footerTop) * 0.56f;
        int activeCount = (torchOn ? 1 : 0) + (focusOn ? 1 : 0) + (netOn ? 1 : 0) + (locOn ? 1 : 0);
        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(compact ? 18f : 20f);
        p.setLetterSpacing(0.08f);
        p.setColor(CyberStyle.CYAN);
        c.drawText("ACTIVE MODULES // ", 36f, fMid + 6f, p);
        float amW = p.measureText("ACTIVE MODULES // ");
        p.setTypeface(CyberStyle.fontSemiBold(ctx));
        p.setColor(CyberStyle.TEXT);
        c.drawText("0" + activeCount + " / 04", 36f + amW, fMid + 6f, p);

        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextAlign(Paint.Align.RIGHT);
        p.setColor(CyberStyle.MUTED);
        c.drawText("TAP TO TOGGLE", w - 126f, fMid + 6f, p);
        p.setTextAlign(Paint.Align.LEFT);
        CyberStyle.drawHazardStripes(c, w - 112f, fMid - 5.5f, w - 36f, fMid + 5.5f, CyberStyle.RED, 7.5f);

        return bmp;
    }

    private static void drawModuleCard(Context ctx, Canvas c,
                                       float x0, float y0, float x1, float y1,
                                       String title, String subtitle, String footer,
                                       boolean on, int accent, int iconType) {
        float cw = x1 - x0;
        float ch = y1 - y0;
        float cx = (x0 + x1) * 0.5f;
        boolean shortCard = ch < 250f;
        boolean tallCard = ch > 370f;

        Path card = CyberStyle.chamferPath(x0, y0, x1, y1, shortCard ? 10f : 14f);

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setShader(new LinearGradient(0, y0, 0, y1,
                on ? 0xEC111D32 : 0xDE0B111E,
                on ? 0xEC09101D : 0xE6070B14,
                Shader.TileMode.CLAMP));
        c.drawPath(card, fill);

        if (on) {
            Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
            float gy = y0 + ch * 0.26f;
            float gr = Math.min(cw * 0.62f, ch * 0.44f);
            glow.setShader(new RadialGradient(cx, gy, gr,
                    (accent & 0x00FFFFFF) | 0x36000000, 0x00000000, Shader.TileMode.CLAMP));
            c.save();
            c.clipPath(card);
            c.drawCircle(cx, gy, gr, glow);
            c.restore();
        }

        // Single card border + Neural Link side accent rails when ON
        Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(on ? 2.6f : 1.6f);
        border.setColor(on ? accent : 0x6600C8E6);
        c.drawPath(card, border);

        if (on) {
            Paint rail = new Paint(Paint.ANTI_ALIAS_FLAG);
            rail.setColor(accent);
            float rH = ch * 0.24f;
            float rMid = y0 + ch * 0.50f;
            c.drawRect(x0 - 1f, rMid - rH * 0.5f, x0 + 3.5f, rMid + rH * 0.5f, rail);
            c.drawRect(x1 - 3.5f, rMid - rH * 0.5f, x1 + 1f, rMid + rH * 0.5f, rail);
        }

        // Crisp proportional vector icon
        float iconScale = Math.max(0.72f, Math.min(1.18f, ch / 315f));
        float iconY = y0 + ch * (shortCard ? 0.22f : 0.20f);
        drawModuleIcon(c, cx, iconY, iconScale, iconType,
                on ? accent : ((accent & 0x00FFFFFF) | 0xAA000000));

        // Rajdhani Bold title (auto-clamped so it never crowds card edges)
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTypeface(CyberStyle.fontBold(ctx));
        float titleSize = Math.max(24f, Math.min(32f, ch * 0.095f));
        tp.setTextSize(titleSize);
        tp.setLetterSpacing(0.05f);
        float maxTextW = cw - 22f;
        while (tp.measureText(title) > maxTextW && titleSize > 18f) {
            titleSize -= 1f;
            tp.setTextSize(titleSize);
        }
        tp.setColor(on ? CyberStyle.TEXT : CyberStyle.MUTED);
        c.drawText(title, cx, y0 + ch * (shortCard ? 0.49f : 0.43f), tp);

        // Brighter Rajdhani Medium subtitle
        if (!shortCard) {
            tp.setTypeface(CyberStyle.fontMedium(ctx));
            tp.setTextSize(tallCard ? 18f : 16.5f);
            tp.setLetterSpacing(0.05f);
            tp.setColor(CyberStyle.MUTED);
            c.drawText(subtitle, cx, y0 + ch * 0.53f, tp);
        }

        // Crisp wide pill toggle switch (circular thumb, zero distortion)
        float ph = Math.max(34f, Math.min(48f, ch * 0.145f));
        float pw = Math.min(cw - 44f, ph * 3.05f);
        float pillCy = y0 + ch * (shortCard ? 0.74f : 0.71f);
        float px0 = cx - pw * 0.5f;
        float py0 = pillCy - ph * 0.5f;
        float px1 = cx + pw * 0.5f;
        float py1 = pillCy + ph * 0.5f;
        RectF pill = new RectF(px0, py0, px1, py1);

        Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
        float thumbR = ph * 0.34f;
        if (on) {
            sp.setStyle(Paint.Style.FILL);
            sp.setColor(accent);
            c.drawRoundRect(pill, ph * 0.5f, ph * 0.5f, sp);

            sp.setColor(0xFF070A12);
            c.drawCircle(px1 - ph * 0.5f, pillCy, thumbR, sp);

            tp.setTypeface(CyberStyle.fontBold(ctx));
            tp.setTextSize(ph * 0.46f);
            tp.setLetterSpacing(0.04f);
            tp.setColor(0xFF070A12);
            c.drawText("ON", px0 + (pw - ph) * 0.48f, pillCy + ph * 0.16f, tp);
        } else {
            sp.setStyle(Paint.Style.FILL);
            sp.setColor(0xFF070B14);
            c.drawRoundRect(pill, ph * 0.5f, ph * 0.5f, sp);

            sp.setStyle(Paint.Style.STROKE);
            sp.setStrokeWidth(2.0f);
            sp.setColor(0x8800C8E6);
            c.drawRoundRect(pill, ph * 0.5f, ph * 0.5f, sp);

            c.drawCircle(px0 + ph * 0.5f, pillCy, thumbR - 1f, sp);

            tp.setTypeface(CyberStyle.fontSemiBold(ctx));
            tp.setTextSize(ph * 0.42f);
            tp.setLetterSpacing(0.04f);
            tp.setColor(CyberStyle.MUTED);
            c.drawText("OFF", px1 - (pw - ph) * 0.48f, pillCy + ph * 0.15f, tp);
        }

        // Bottom micro-telemetry (Rajdhani Medium, crisp & readable)
        if (!shortCard) {
            tp.setTypeface(CyberStyle.fontMedium(ctx));
            tp.setTextSize(tallCard ? 17.5f : 16f);
            tp.setLetterSpacing(0.05f);
            tp.setColor(on ? accent : CyberStyle.MUTED);
            c.drawText(footer, cx, y1 - ch * 0.08f, tp);
        }
    }

    private static void drawModuleIcon(Canvas c, float cx, float cy, float scale, int type, int color) {
        c.save();
        c.translate(cx, cy);
        c.scale(scale, scale);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3.6f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);

        if (type == 0) {
            // Angled Flashlight / Torch
            c.rotate(-42f);
            c.drawRoundRect(-28f, -9f, 7f, 9f, 3f, 3f, p);
            Path head = new Path();
            head.moveTo(7f, -11f);
            head.lineTo(22f, -17f);
            head.lineTo(22f, 17f);
            head.lineTo(7f, 11f);
            head.close();
            c.drawPath(head, p);
            c.drawLine(28f, -8f, 36f, -12f, p);
            c.drawLine(29f, 0f, 38f, 0f, p);
            c.drawLine(28f, 8f, 36f, 12f, p);
        } else if (type == 1) {
            // Focus / Do Not Disturb target reticle
            c.drawCircle(0f, 0f, 21f, p);
            c.drawCircle(0f, 0f, 8.5f, p);
            c.drawLine(-29f, 0f, -14f, 0f, p);
            c.drawLine(14f, 0f, 29f, 0f, p);
            c.drawLine(0f, -29f, 0f, -14f, p);
            c.drawLine(0f, 14f, 0f, 29f, p);
        } else if (type == 2) {
            // Wi-Fi arcs
            p.setStrokeWidth(3.8f);
            c.drawArc(-30f, -15f, 30f, 45f, -135f, 90f, false, p);
            c.drawArc(-20f, -5f, 20f, 35f, -135f, 90f, false, p);
            c.drawArc(-10f, 5f, 10f, 25f, -135f, 90f, false, p);
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(0f, 22f, 4.2f, p);
        } else {
            // GPS Location Pin
            Path pin = new Path();
            pin.moveTo(0f, 25f);
            pin.cubicTo(-21f, 6f, -23f, -23f, 0f, -25f);
            pin.cubicTo(23f, -23f, 21f, 6f, 0f, 25f);
            pin.close();
            c.drawPath(pin, p);
            c.drawCircle(0f, -5f, 7.5f, p);
        }
        c.restore();
    }
}
