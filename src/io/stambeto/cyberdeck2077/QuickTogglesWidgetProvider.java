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
import android.graphics.BlurMaskFilter;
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

    static boolean hasDndPolicyAccess(Context ctx) {
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            return nm != null && nm.isNotificationPolicyAccessGranted();
        } catch (Exception e) {
            return false;
        }
    }

    static void toggleFocusDnd(Context ctx) {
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

    static boolean isFocusDndOn(Context ctx) {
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
            int[] dim = computeDimensions(ctx, mgr, id);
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

    private static int[] computeDimensions(Context ctx, AppWidgetManager mgr, int widgetId) {
        float[] dp = CyberStyle.resolveWidgetDp(ctx, mgr.getAppWidgetOptions(widgetId), 350f, 165f);
        int outW = 1000;
        int outH = Math.max(320, Math.min(820, Math.round(outW * (dp[1] / Math.max(120f, dp[0])))));
        return new int[]{outW, outH};
    }

    private static PendingIntent bridgePi(Context ctx, String target, int code) {
        Intent i = new Intent(ctx, QuickToggleBridgeActivity.class)
                .putExtra(QuickToggleBridgeActivity.EXTRA_TARGET, target);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        return PendingIntent.getActivity(ctx, code, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    // =========================================================================
    // PICTURE 07: CYBERWARE // QUICK TOGGLES — MK.II ARMORED MODULE BAY
    // =========================================================================
    private static Bitmap render(Context ctx, int w, int h, boolean torchOn, boolean focusOn,
                                 boolean wifiOn, boolean wifiConn, boolean cellConn, boolean locOn) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        boolean compact = h < 420;

        // 1. MK.II Armored Obsidian Chassis
        CyberStyle.drawHudPanelMk2(c, w, h, 5.5f, compact ? 18f : 22f);

        boolean netOn = wifiConn || wifiOn || cellConn;
        int activeCount = (torchOn ? 1 : 0) + (focusOn ? 1 : 0) + (netOn ? 1 : 0) + (locOn ? 1 : 0);

        // 2. MK.II Header: [CYBERWARE // HUD_TOGGLES] + CYBERWARE // QUICK TOGGLES + STATUS: ACTIVE // [ 01 ]
        Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG);
        hp.setTypeface(CyberStyle.fontMedium(ctx));
        hp.setTextSize(13f);
        hp.setLetterSpacing(0.08f);
        hp.setColor(0xFF7D90A8);
        c.drawText("[CYBERWARE // HUD_TOGGLES]", 28f, compact ? 27f : 31f, hp);

        float hdrBase = compact ? 52f : 58f;
        float hdrDiv  = compact ? 63f : 70f;
        String statusStr = (activeCount > 0 ? "STATUS: ACTIVE // [ 0" : "STATUS: IDLE // [ 0") + activeCount + " ]";
        drawMk2Header(ctx, c, w, hdrBase, hdrDiv, "CYBERWARE // QUICK TOGGLES",
                statusStr, activeCount > 0 ? CyberStyle.CYAN : CyberStyle.MUTED);

        // 3. 4 Full-Width MK.II Module Cards (exact match to XML hitboxes: 24..252, 265..493, 507..735, 748..976)
        float cardsTop = hdrDiv + 10f;
        float footY    = h - (compact ? 17f : 19f);
        float cardsBot = h - (compact ? 36f : 42f);

        drawModuleCardMk2(ctx, c, 24f, cardsTop, 252f, cardsBot,
                "TORCH", "FLASHLIGHT", torchOn ? "LUMEN // HIGH" : "LUMEN // IDLE",
                torchOn, 0);

        drawModuleCardMk2(ctx, c, 265f, cardsTop, 493f, cardsBot,
                "FOCUS", "DND MODE", focusOn ? "MUTE // ACTIVE" : "MUTE // READY",
                focusOn, 1);

        String netTitle = (wifiConn || wifiOn) ? "WI-FI" : (cellConn ? "5G NET" : "NET");
        String netSub = (wifiConn || wifiOn) ? "NET // UPLINK" : (cellConn ? "MOBILE // 5G" : "NET // UPLINK");
        String netFooter = wifiConn ? "WIFI // LOCKED"
                : (wifiOn ? "WIFI // SCAN" : (cellConn ? "5G // ACTIVE" : "NET // OFFLINE"));
        drawModuleCardMk2(ctx, c, 507f, cardsTop, 735f, cardsBot,
                netTitle, netSub, netFooter,
                netOn, (wifiConn || wifiOn) ? 4 : 2);

        drawModuleCardMk2(ctx, c, 748f, cardsTop, 976f, cardsBot,
                "LOCATION", "GPS // SAT", locOn ? "SAT // LOCKED" : "SAT // OFFLINE",
                locOn, 3);

        // 4. Footer Telemetry Strip
        Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);
        fp.setTypeface(CyberStyle.fontSemiBold(ctx));
        fp.setTextSize(compact ? 16f : 17.5f);
        fp.setLetterSpacing(0.07f);
        String amLabel = "ACTIVE MODULES // ";
        CyberStyle.drawNeonText(c, amLabel, 28f, footY, fp, CyberStyle.CYAN, CyberStyle.CYAN, 8f, 3.5f, 110, 140);
        float amW = fp.measureText(amLabel);
        fp.setTypeface(CyberStyle.fontBold(ctx));
        CyberStyle.drawNeonText(c, "0" + activeCount + " / 04", 28f + amW, footY, fp,
                CyberStyle.TEXT, CyberStyle.CYAN, 8f, 3.5f, 95, 125);

        float rightEnd = w - 28f;
        float hStripeW = 68f;
        CyberStyle.drawHazardStripes(c, rightEnd - hStripeW, footY - 11f, rightEnd, footY - 1f, CyberStyle.RED, 6.5f);
        fp.setTypeface(CyberStyle.fontMedium(ctx));
        fp.setTextSize(compact ? 15f : 16f);
        fp.setTextAlign(Paint.Align.RIGHT);
        fp.setColor(0xFF9EB0C8);
        c.drawText("TAP TO TOGGLE MODULES", rightEnd - hStripeW - 12f, footY, fp);

        return bmp;
    }

    private static void drawMk2Header(Context ctx, Canvas c, int w, float baselineY, float dividerY,
                                      String title, String statusText, int statusCol) {
        Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG);
        hp.setTypeface(CyberStyle.fontBold(ctx));
        hp.setLetterSpacing(0.06f);

        float rightCursor = w - 28f;
        float midY = baselineY - 8f;

        hp.setTextAlign(Paint.Align.RIGHT);
        hp.setTextSize(20f);
        CyberStyle.drawNeonText(c, statusText, rightCursor, baselineY, hp,
                statusCol, CyberStyle.CYAN, 9f, 4f, 100, 130);
        rightCursor -= hp.measureText(statusText) + 12f;

        CyberStyle.drawGlowDot(c, rightCursor - 5.5f, midY, 5.5f, statusCol, 11f);
        rightCursor -= 24f;

        float stripeW = 92f;
        CyberStyle.drawHazardStripes(c, rightCursor - stripeW, midY - 6f, rightCursor, midY + 6f, CyberStyle.RED, 8f);
        rightCursor -= (stripeW + 16f);

        hp.setTextAlign(Paint.Align.LEFT);
        hp.setTextSize(25f);
        CyberStyle.drawNeonText(c, title, 28f, baselineY, hp,
                CyberStyle.CYAN, CyberStyle.CYAN, 11f, 5f, 130, 165);

        Paint div = new Paint();
        div.setColor(0x6600E5FF);
        c.drawRect(26f, dividerY, w - 26f, dividerY + 1.8f, div);
    }

    private static void drawModuleCardMk2(Context ctx, Canvas c,
                                          float x0, float y0, float x1, float y1,
                                          String title, String subtitle, String footer,
                                          boolean on, int iconType) {
        float cw = x1 - x0;
        float ch = y1 - y0;
        float cx = (x0 + x1) * 0.5f;
        boolean shortCard = ch < 260f;
        boolean tallCard  = ch > 370f;

        Path card = CyberStyle.chamferPath(x0, y0, x1, y1, shortCard ? 10f : 14f);

        // 1. Dark glass card fill + rich Cyan radial ambient bloom when ON (Picture 07)
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setShader(new LinearGradient(0, y0, 0, y1,
                on ? 0xEE0D263A : 0xDE0B121F,
                on ? 0xEE071320 : 0xE6060A13,
                Shader.TileMode.CLAMP));
        c.drawPath(card, fill);

        if (on) {
            Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
            float gy = y0 + ch * 0.44f;
            float gr = Math.max(cw * 0.72f, ch * 0.56f);
            glow.setShader(new RadialGradient(cx, gy, gr,
                    new int[]{0x4800E5FF, 0x1600E5FF, 0x00000000},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            c.save();
            c.clipPath(card);
            c.drawRect(x0, y0, x1, y1, glow);
            c.restore();
        }

        // 2. Outer chamfered border (intense glowing Cyber Cyan when ON, crisp steel-slate when OFF)
        if (on) {
            CyberStyle.drawGlowPath(c, card, CyberStyle.CYAN, 2.8f, 10f, 195);
            // Thick glowing vertical cyan side accent rails on active card (Picture 07 signature!)
            float rH = ch * 0.28f;
            float rMid = y0 + ch * 0.50f;
            Paint railGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
            railGlow.setColor(0x9900E5FF);
            railGlow.setMaskFilter(new BlurMaskFilter(6f, BlurMaskFilter.Blur.NORMAL));
            Paint railCore = new Paint(Paint.ANTI_ALIAS_FLAG);
            railCore.setColor(CyberStyle.CYAN);
            c.drawRect(x0 - 2f, rMid - rH * 0.5f, x0 + 4.5f, rMid + rH * 0.5f, railGlow);
            c.drawRect(x0 - 1.5f, rMid - rH * 0.5f, x0 + 3.5f, rMid + rH * 0.5f, railCore);
            c.drawRect(x1 - 4.5f, rMid - rH * 0.5f, x1 + 2f, rMid + rH * 0.5f, railGlow);
            c.drawRect(x1 - 3.5f, rMid - rH * 0.5f, x1 + 1.5f, rMid + rH * 0.5f, railCore);
        } else {
            Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
            border.setStyle(Paint.Style.STROKE);
            border.setStrokeWidth(1.7f);
            border.setColor(0x774C6684);
            c.drawPath(card, border);
        }

        // Subtle inner corner micro-brackets on each card (crimson on OFF bottom-right, cyan on ON)
        drawCardCornerTicks(c, x0 + 10f, y0 + 10f, x1 - 10f, y1 - 10f, 11f, on);

        // 3. TOP: Glowing Cyber Cyan Title + Subtitle (Picture 07 layout: Title -> Subtitle -> Icon Bay -> Pill -> Footer)
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTypeface(CyberStyle.fontBold(ctx));
        float titleSize = Math.max(24f, Math.min(31f, ch * 0.095f));
        tp.setTextSize(titleSize);
        tp.setLetterSpacing(0.05f);
        float maxTextW = cw - 24f;
        while (tp.measureText(title) > maxTextW && titleSize > 18f) {
            titleSize -= 1f;
            tp.setTextSize(titleSize);
        }
        float titleY = y0 + ch * 0.145f;
        CyberStyle.drawNeonText(c, title, cx, titleY, tp,
                on ? CyberStyle.CYAN : 0xFFD0ECFA, CyberStyle.CYAN,
                on ? 12f : 8f, on ? 5f : 3.5f, on ? 145 : 85, on ? 175 : 100);

        if (!shortCard) {
            tp.setTypeface(CyberStyle.fontMedium(ctx));
            tp.setTextSize(tallCard ? 18f : 16f);
            tp.setLetterSpacing(0.06f);
            tp.setColor(on ? 0xFFAAD6EB : 0xFF8396AE);
            c.drawText(subtitle, cx, y0 + ch * 0.225f, tp);
        }

        // 4. CENTER: Chamfered Icon Bay + Glowing Tactical Vector Icon (Picture 07 signature!)
        float baySize = Math.min(cw * 0.56f, ch * 0.34f);
        float bayCy = y0 + ch * (shortCard ? 0.45f : 0.465f);
        float bx0 = cx - baySize * 0.5f, by0 = bayCy - baySize * 0.5f;
        float bx1 = cx + baySize * 0.5f, by1 = bayCy + baySize * 0.5f;

        Path bay = CyberStyle.chamferPath(bx0, by0, bx1, by1, 10f);
        Paint bayBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bayBg.setColor(on ? 0xBB071B2A : 0xAA080E19);
        c.drawPath(bay, bayBg);
        if (on) {
            CyberStyle.drawGlowPath(c, bay, CyberStyle.CYAN, 2.2f, 8f, 175);
        } else {
            Paint baySt = new Paint(Paint.ANTI_ALIAS_FLAG);
            baySt.setStyle(Paint.Style.STROKE);
            baySt.setStrokeWidth(1.7f);
            baySt.setColor(0x88526B88);
            c.drawPath(bay, baySt);
        }

        float iconScale = (baySize / 98f);
        drawModuleIconMk2(c, cx, bayCy, iconScale, iconType, on);

        // 5. SLEEK MK.II PILL SWITCH (Picture 07: glowing cyan outline + ON + bright glowing capsule thumb)
        float ph = Math.max(36f, Math.min(48f, ch * 0.145f));
        float pw = Math.min(cw - 44f, ph * 3.10f);
        float pillCy = y0 + ch * (shortCard ? 0.78f : 0.775f);
        float px0 = cx - pw * 0.5f, py0 = pillCy - ph * 0.5f;
        float px1 = cx + pw * 0.5f, py1 = pillCy + ph * 0.5f;
        RectF pill = new RectF(px0, py0, px1, py1);

        Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
        if (on) {
            // Glowing cyan pill frame with dark luminous core
            sp.setStyle(Paint.Style.FILL);
            sp.setColor(0xDD071D2E);
            c.drawRoundRect(pill, ph * 0.5f, ph * 0.5f, sp);

            Paint pg = new Paint(Paint.ANTI_ALIAS_FLAG);
            pg.setStyle(Paint.Style.STROKE);
            pg.setStrokeWidth(5f);
            pg.setColor(0x8800E5FF);
            pg.setMaskFilter(new BlurMaskFilter(7f, BlurMaskFilter.Blur.NORMAL));
            c.drawRoundRect(pill, ph * 0.5f, ph * 0.5f, pg);

            sp.setStyle(Paint.Style.STROKE);
            sp.setStrokeWidth(2.4f);
            sp.setColor(CyberStyle.CYAN);
            c.drawRoundRect(pill, ph * 0.5f, ph * 0.5f, sp);

            // Bright glowing cyan-white elongated capsule thumb on right (Picture 07!)
            float thumbPad = 5f;
            float thumbH = ph - thumbPad * 2f;
            float thumbW = Math.max(thumbH * 1.45f, pw * 0.42f);
            RectF thumb = new RectF(px1 - thumbPad - thumbW, py0 + thumbPad, px1 - thumbPad, py1 - thumbPad);

            Paint tg = new Paint(Paint.ANTI_ALIAS_FLAG);
            tg.setColor(0x9900E5FF);
            tg.setMaskFilter(new BlurMaskFilter(8f, BlurMaskFilter.Blur.NORMAL));
            c.drawRoundRect(thumb, thumbH * 0.5f, thumbH * 0.5f, tg);

            Paint tf = new Paint(Paint.ANTI_ALIAS_FLAG);
            tf.setShader(new LinearGradient(thumb.left, thumb.top, thumb.right, thumb.top,
                    CyberStyle.CYAN, 0xFFE6FCFF, Shader.TileMode.CLAMP));
            c.drawRoundRect(thumb, thumbH * 0.5f, thumbH * 0.5f, tf);

            // Glowing "ON" on left side of pill
            tp.setTypeface(CyberStyle.fontBold(ctx));
            tp.setTextSize(ph * 0.48f);
            tp.setLetterSpacing(0.05f);
            float onCx = px0 + (thumb.left - px0) * 0.54f;
            CyberStyle.drawNeonText(c, "ON", onCx, pillCy + ph * 0.17f, tp,
                    CyberStyle.CYAN, CyberStyle.CYAN, 8f, 3.5f, 125, 155);
        } else {
            // Sleek recessed OFF pill with capsule thumb on left
            sp.setStyle(Paint.Style.FILL);
            sp.setColor(0xDD070C16);
            c.drawRoundRect(pill, ph * 0.5f, ph * 0.5f, sp);

            sp.setStyle(Paint.Style.STROKE);
            sp.setStrokeWidth(1.8f);
            sp.setColor(0x884F6884);
            c.drawRoundRect(pill, ph * 0.5f, ph * 0.5f, sp);

            float thumbPad = 5f;
            float thumbH = ph - thumbPad * 2f;
            float thumbW = Math.max(thumbH * 1.35f, pw * 0.38f);
            RectF thumb = new RectF(px0 + thumbPad, py0 + thumbPad, px0 + thumbPad + thumbW, py1 - thumbPad);
            Paint tf = new Paint(Paint.ANTI_ALIAS_FLAG);
            tf.setShader(new LinearGradient(thumb.left, thumb.top, thumb.right, thumb.top,
                    0xFF6B8098, 0xFF3E5066, Shader.TileMode.CLAMP));
            c.drawRoundRect(thumb, thumbH * 0.5f, thumbH * 0.5f, tf);

            tp.setTypeface(CyberStyle.fontSemiBold(ctx));
            tp.setTextSize(ph * 0.45f);
            tp.setLetterSpacing(0.05f);
            tp.setColor(0xFF7D92AC);
            float offCx = thumb.right + (px1 - thumb.right) * 0.48f;
            c.drawText("OFF", offCx, pillCy + ph * 0.16f, tp);
        }

        // 6. Bottom micro-telemetry
        if (!shortCard) {
            tp.setTypeface(CyberStyle.fontMedium(ctx));
            tp.setTextSize(tallCard ? 17.5f : 16f);
            tp.setLetterSpacing(0.06f);
            if (on) {
                CyberStyle.drawNeonText(c, footer, cx, y1 - ch * 0.065f, tp,
                        CyberStyle.CYAN, CyberStyle.CYAN, 8f, 3.5f, 110, 135);
            } else {
                tp.setColor(0xFF7A8FA8);
                c.drawText(footer, cx, y1 - ch * 0.065f, tp);
            }
        }
    }

    private static void drawCardCornerTicks(Canvas c, float x0, float y0, float x1, float y1, float len, boolean on) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.5f);
        p.setColor(on ? 0xAA00E5FF : 0x66516B88);
        c.drawLine(x0, y0 + len, x0, y0, p); c.drawLine(x0, y0, x0 + len, y0, p);
        c.drawLine(x0, y1 - len, x0, y1, p); c.drawLine(x0, y1, x0 + len, y1, p);
        // Right corners subtle crimson when OFF (matching Picture 07!) or cyan when ON
        p.setColor(on ? 0xAA00E5FF : 0x88FF2D55);
        c.drawLine(x1 - len, y0, x1, y0, p); c.drawLine(x1, y0, x1, y0 + len, p);
        c.drawLine(x1 - len, y1, x1, y1, p); c.drawLine(x1, y1, x1, y1 - len, p);
    }

    private static void drawModuleIconMk2(Canvas c, float cx, float cy, float scale, int type, boolean on) {
        int col = on ? CyberStyle.CYAN : 0xFF7A94B0;
        if (on) {
            // Soft neon halo pass behind active vector glyph
            drawModuleIconPass(c, cx, cy, scale, type, 0x8800E5FF, 6.2f, 7f);
        }
        drawModuleIconPass(c, cx, cy, scale, type, col, 3.2f, 0f);
    }

    private static void drawModuleIconPass(Canvas c, float cx, float cy, float scale, int type,
                                           int color, float strokeW, float blur) {
        c.save();
        c.translate(cx, cy);
        c.scale(scale, scale);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(strokeW);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        if (blur > 0.5f) {
            p.setMaskFilter(new BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL));
        }

        if (type == 0) {
            // Angled Flashlight / Torch
            c.rotate(-42f);
            c.drawRoundRect(-27f, -8.5f, 7f, 8.5f, 3f, 3f, p);
            Path head = new Path();
            head.moveTo(7f, -10.5f);
            head.lineTo(21f, -16.5f);
            head.lineTo(21f, 16.5f);
            head.lineTo(7f, 10.5f);
            head.close();
            c.drawPath(head, p);
            c.drawLine(27f, -8f, 35f, -12f, p);
            c.drawLine(28f, 0f, 37f, 0f, p);
            c.drawLine(27f, 8f, 35f, 12f, p);
        } else if (type == 1) {
            // Focus / Do Not Disturb tactical target reticle
            c.drawCircle(0f, 0f, 22f, p);
            c.drawCircle(0f, 0f, 10f, p);
            c.drawLine(-30f, 0f, -13f, 0f, p);
            c.drawLine(13f, 0f, 30f, 0f, p);
            c.drawLine(0f, -30f, 0f, -13f, p);
            c.drawLine(0f, 13f, 0f, 30f, p);
        } else if (type == 2) {
            // 5G Broadcast Antenna Tower + Dual Radio Waves (Picture 07 signature!)
            c.drawLine(0f, -6f, 0f, 26f, p);
            c.drawLine(-6f, 26f, 6f, 26f, p);
            c.drawCircle(0f, -9f, 3.6f, p);
            c.drawArc(-16f, -24f, 16f, 8f, -45f, 90f, false, p);
            c.drawArc(-16f, -24f, 16f, 8f, 135f, 90f, false, p);
            c.drawArc(-27f, -34f, 27f, 18f, -48f, 96f, false, p);
            c.drawArc(-27f, -34f, 27f, 18f, 132f, 96f, false, p);
        } else if (type == 4) {
            // Wi-Fi arcs when connected to Wi-Fi
            c.drawArc(-29f, -14f, 29f, 44f, -135f, 90f, false, p);
            c.drawArc(-19f, -4f, 19f, 34f, -135f, 90f, false, p);
            c.drawArc(-9f, 6f, 9f, 24f, -135f, 90f, false, p);
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(0f, 22f, 4.0f, p);
        } else {
            // GPS Location Pin + subtle crosshair ticks (Picture 07!)
            Path pin = new Path();
            pin.moveTo(0f, 25f);
            pin.cubicTo(-20f, 6f, -22f, -22f, 0f, -24f);
            pin.cubicTo(22f, -22f, 20f, 6f, 0f, 25f);
            pin.close();
            c.drawPath(pin, p);
            c.drawCircle(0f, -5f, 7.5f, p);
            c.drawLine(-28f, -5f, -20f, -5f, p);
            c.drawLine(20f, -5f, 28f, -5f, p);
        }
        c.restore();
    }
}
