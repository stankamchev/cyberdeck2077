package io.stambeto.cyberdeck2077;

import android.app.ActivityManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.widget.RemoteViews;
import java.util.Locale;

/**
 * HOLO // CHASSIS <DEVICE> — Ripperdoc Holographic Device Diagnostics (4x2 default, resizable 2x2..4x3).
 *
 * Projects a true 3D-rotated isometric wireframe smartphone floating over a glowing cyan
 * holographic emitter ring with upward scanlines, RGB chromatic-aberration split, internal x-ray
 * subsystems (Battery Core, Neural RAM SoC, 5G RF Antenna, Storage NAND), and live angular callouts.
 * Tapping the center hologram rotates the 3D chassis through 4 inspection angles.
 */
public final class HoloChassisWidgetProvider extends AppWidgetProvider {

    public static final String ACTION_ROTATE  = "io.stambeto.cyberdeck2077.HOLO_CHASSIS_ROTATE";
    public static final String ACTION_REFRESH = "io.stambeto.cyberdeck2077.HOLO_CHASSIS_REFRESH";

    private static final String PREFS = "cyber_holo_chassis_prefs";
    private static final String KEY_ANGLE = "angle_idx";

    // 4 Ripperdoc 3D inspection angles: { yawDeg, pitchDeg, rollDeg }
    // (In screen coords +Y down, positive roll tilts the phone top toward upper-right like Concept 3)
    private static final float[][] ANGLES = {
            { -26f,  16f,  24f },  // 0: Hero Concept tilt (tilted sleekly upper-right)
            {  26f,  15f, -20f },  // 1: Opposite 3/4 isometric tilt
            {  -8f,  26f,   8f },  // 2: Deep low-angle blueprint hover
            { 154f,  16f,  22f }   // 3: Rear X-Ray / Triple-Optics & Glyph view
    };

    private static final String[] ANGLE_LABELS = {
            "DIAGNOSTICS v2.0",
            "ISOMETRIC // 02",
            "BLUEPRINT // 03",
            "REAR X-RAY // 04"
    };

    private static final class Telemetry {
        int battPct;
        float tempC;
        boolean charging;
        boolean lowBatt;
        boolean hot;
        double ramUsedGb;
        double ramTotGb;
        float ramFrac;
        double stFreeGb;
        double stTotGb;
        float stUsedFrac;
        String netLabel;
        int dbm;
        int bars;
        boolean online;
    }

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        updateAll(ctx, mgr, ids);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager mgr,
                                          int appWidgetId, Bundle newOptions) {
        super.onAppWidgetOptionsChanged(ctx, mgr, appWidgetId, newOptions);
        updateAll(ctx, mgr, new int[]{appWidgetId});
    }

    @Override
    public void onDeleted(Context ctx, int[] appWidgetIds) {
        super.onDeleted(ctx, appWidgetIds);
        if (appWidgetIds == null) return;
        SharedPreferences.Editor ed = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
        for (int id : appWidgetIds) ed.remove(KEY_ANGLE + "_" + id);
        ed.apply();
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        String action = intent == null ? "" : intent.getAction();
        if (ACTION_ROTATE.equals(action)) {
            int wid = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
            if (wid != AppWidgetManager.INVALID_APPWIDGET_ID) {
                int next = (getAngleIdx(ctx, wid) + 1) % ANGLES.length;
                setAngleIdx(ctx, wid, next);
                AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
                updateAll(ctx, mgr, new int[]{wid});
                return;
            } else {
                int next = (getAngleIdx(ctx) + 1) % ANGLES.length;
                setAngleIdx(ctx, next);
            }
        }
        if (ACTION_ROTATE.equals(action)
                || ACTION_REFRESH.equals(action)
                || "io.stambeto.cyberdeck2077.REFRESH_ALL".equals(action)
                || Intent.ACTION_POWER_CONNECTED.equals(action)
                || Intent.ACTION_POWER_DISCONNECTED.equals(action)) {
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, HoloChassisWidgetProvider.class));
            if (ids != null && ids.length > 0) updateAll(ctx, mgr, ids);
        }
    }

    public static int getAngleIdx(Context ctx) {
        return getAngleIdx(ctx, AppWidgetManager.INVALID_APPWIDGET_ID);
    }

    public static int getAngleIdx(Context ctx, int appWidgetId) {
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int def = p.getInt(KEY_ANGLE, 0);
        int idx = appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID
                ? def
                : p.getInt(KEY_ANGLE + "_" + appWidgetId, def);
        return (idx >= 0 && idx < ANGLES.length) ? idx : 0;
    }

    public static void setAngleIdx(Context ctx, int idx) {
        setAngleIdx(ctx, AppWidgetManager.INVALID_APPWIDGET_ID, idx);
    }

    public static void setAngleIdx(Context ctx, int appWidgetId, int idx) {
        int safe = ((idx % ANGLES.length) + ANGLES.length) % ANGLES.length;
        String key = appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID
                ? KEY_ANGLE
                : (KEY_ANGLE + "_" + appWidgetId);
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(key, safe).apply();
    }

    static void updateAll(Context ctx, AppWidgetManager mgr, int[] ids) {
        if (ids == null || ids.length == 0) return;
        Telemetry t = readTelemetry(ctx);

        PendingIntent refreshPi = PendingIntent.getBroadcast(
                ctx, 2102,
                new Intent(ctx, HoloChassisWidgetProvider.class).setAction(ACTION_REFRESH),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        for (int id : ids) {
            int angleIdx = getAngleIdx(ctx, id);
            PendingIntent rotatePi = PendingIntent.getBroadcast(
                    ctx, 21000 + (id & 0x3FFF),
                    new Intent(ctx, HoloChassisWidgetProvider.class)
                            .setAction(ACTION_ROTATE)
                            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

            float[] dp = CyberStyle.resolveWidgetDp(ctx, mgr.getAppWidgetOptions(id), 340f, 175f);
            float wDp = Math.max(120f, dp[0]);
            float hDp = Math.max(120f, dp[1]);
            boolean mini = wDp < 235f;

            Bitmap bmp;
            if (mini) {
                int W = 540;
                int H = Math.max(460, Math.min(680, Math.round(W * (hDp / wDp))));
                bmp = renderMini(ctx, t, angleIdx, W, H);
            } else {
                int W = 1040;
                int H = Math.max(460, Math.min(820, Math.round(W * (hDp / wDp))));
                bmp = renderWide(ctx, t, angleIdx, W, H);
            }

            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_holo_chassis);
            rv.setImageViewBitmap(R.id.img_holo_chassis, bmp);
            rv.setOnClickPendingIntent(R.id.holo_tap_center, rotatePi);
            rv.setOnClickPendingIntent(R.id.holo_tap_left, refreshPi);
            rv.setOnClickPendingIntent(R.id.holo_tap_right, refreshPi);
            mgr.updateAppWidget(id, rv);
        }
    }

    private static Telemetry readTelemetry(Context ctx) {
        Telemetry t = new Telemetry();

        // Battery
        Intent b = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int level = 0, scale = 100, temp10 = 0, status = 0;
        if (b != null) {
            level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, 0);
            scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            temp10 = b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
            status = b.getIntExtra(BatteryManager.EXTRA_STATUS, 0);
        }
        t.battPct = Math.max(0, Math.min(100, Math.round(level * 100f / Math.max(1, scale))));
        t.tempC = temp10 / 10f;
        t.charging = status == BatteryManager.BATTERY_STATUS_CHARGING
                || status == BatteryManager.BATTERY_STATUS_FULL;
        t.lowBatt = t.battPct <= 20;
        t.hot = temp10 >= 410;

        // RAM
        ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
        if (am != null) {
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            t.ramTotGb = mi.totalMem / (1024.0 * 1024.0 * 1024.0);
            t.ramUsedGb = (mi.totalMem - mi.availMem) / (1024.0 * 1024.0 * 1024.0);
            t.ramFrac = (float) Math.max(0.0, Math.min(1.0, t.ramUsedGb / Math.max(0.1, t.ramTotGb)));
        }

        // Storage
        try {
            StatFs sf = new StatFs(Environment.getDataDirectory().getPath());
            long tot = sf.getTotalBytes();
            long avail = sf.getAvailableBytes();
            t.stTotGb = tot / (1024.0 * 1024.0 * 1024.0);
            t.stFreeGb = avail / (1024.0 * 1024.0 * 1024.0);
            t.stUsedFrac = (float) Math.max(0.0, Math.min(1.0, (tot - avail) / (double) Math.max(1L, tot)));
        } catch (Exception ignored) { }

        // Signal (5G / 4G / WI-FI)
        try {
            SignalDiagnosticsManager.Snapshot sig = SignalDiagnosticsManager.readSnapshot(ctx);
            t.online = sig.online;
            t.netLabel = sig.online ? (sig.netHero + " UPLINK") : "UPLINK";
            t.dbm = sig.dbm;
            t.bars = sig.bars;
        } catch (Exception e) {
            t.online = false;
            t.netLabel = "UPLINK";
            t.dbm = 0;
            t.bars = 0;
        }

        return t;
    }

    // =========================================================================
    // 3D WIREFRAME PROJECTION ENGINE
    // =========================================================================
    private static final class Proj3D {
        final float cx, cy, scale, dist;
        final float cyaw, syaw, cpitch, spitch, croll, sroll;

        Proj3D(float cx, float cy, float scale, float yawDeg, float pitchDeg, float rollDeg) {
            this.cx = cx;
            this.cy = cy;
            this.scale = scale;
            this.dist = 5.4f;
            double yr = Math.toRadians(yawDeg);
            double pr = Math.toRadians(pitchDeg);
            double rr = Math.toRadians(rollDeg);
            this.cyaw = (float) Math.cos(yr);
            this.syaw = (float) Math.sin(yr);
            this.cpitch = (float) Math.cos(pr);
            this.spitch = (float) Math.sin(pr);
            this.croll = (float) Math.cos(rr);
            this.sroll = (float) Math.sin(rr);
        }

        void map(float x, float y, float z, float[] out) {
            // 1. Yaw around Y
            float x1 = x * cyaw + z * syaw;
            float z1 = -x * syaw + z * cyaw;
            float y1 = y;
            // 2. Pitch around X
            float y2 = y1 * cpitch - z1 * spitch;
            float z2 = y1 * spitch + z1 * cpitch;
            float x2 = x1;
            // 3. Roll around Z (tilts the floating phone diagonally like the concept)
            float x3 = x2 * croll - y2 * sroll;
            float y3 = x2 * sroll + y2 * croll;
            float z3 = z2;

            float persp = dist / Math.max(1.5f, dist - z3);
            out[0] = cx + x3 * scale * persp;
            out[1] = cy + y3 * scale * persp;
            out[2] = z3;
        }
    }

    // =========================================================================
    // WIDE 4x2 / 4x3 RIPPERDOC HOLOGRAM LAYOUT
    // =========================================================================
    static Bitmap renderWide(Context ctx, Telemetry t, int angleIdx, int W, int H) {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        // 1. MK.II Armored Obsidian Chassis
        CyberStyle.drawHudPanelMk2(c, W, H, 5.5f, 22f);

        boolean warn = t.lowBatt || t.hot;
        int holoCol = warn ? 0xFF38E8FF : CyberStyle.CYAN;
        int statusCol = warn ? CyberStyle.RED : 0xFF28F5A8;
        String statusTxt = t.hot ? "THERMAL WARN" : (t.lowBatt ? "PWR.CRITICAL" : "SYS.OPTIMAL");

        // 2. Unified MK.II Glowing Cyan Header Bar
        float hdrY = 58f;
        float hdrDivY = 74f;
        drawHoloHeader(ctx, c, W, hdrY, hdrDivY, statusTxt, statusCol);

        // 3. Inner Blueprint Frame Brackets + Midpoint Crimson Pointers
        float bodyTop = hdrDivY + 12f;
        float bodyBot = H - 34f;
        float bodyH = bodyBot - bodyTop;
        drawBlueprintReticles(c, 34f, bodyTop, W - 34f, bodyBot);

        // 4. Center Holographic Emitter Ring + Upward Beam Cone
        float holoCx = W * 0.50f;
        float emitterCy = bodyBot - Math.max(44f, bodyH * 0.13f);
        float emitterRx = Math.min(148f, W * 0.144f);
        float emitterRy = emitterRx * 0.285f;
        float phoneCy = bodyTop + bodyH * 0.388f;
        float phoneScale = Math.min(bodyH * 0.32f, W * 0.125f);

        drawHoloEmitterAndBeam(c, holoCx, emitterCy, emitterRx, emitterRy, bodyTop + 10f, holoCol, warn);

        // 5. True 3D Wireframe Smartphone Chassis + Internal Subsystems
        float[] ang = ANGLES[angleIdx];
        Proj3D proj = new Proj3D(holoCx, phoneCy, phoneScale, ang[0], ang[1], ang[2]);
        float[][] anchors = drawWireframePhone3D(c, proj, t, angleIdx == 3);

        // 6. Four Ripperdoc Angular Callout Telemetry Panels
        drawWideCallouts(ctx, c, W, bodyTop, bodyBot, holoCx, phoneScale, t, anchors);

        // 7. Subtle holographic horizontal scanlines overlay across center beam
        drawBeamScanlines(c, holoCx - emitterRx * 1.15f, bodyTop + 6f,
                holoCx + emitterRx * 1.15f, emitterCy + emitterRy * 0.6f);

        // 8. Clean mono footer strip (view angle + quiet stripes)
        Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);
        fp.setTypeface(CyberStyle.fontMono(ctx));
        fp.setTextSize(13f);
        fp.setLetterSpacing(0.04f);
        fp.setColor(0xFF6E8899);
        c.drawText("HOLO // " + ANGLE_LABELS[angleIdx] + "  ::  TAP CENTER TO ROTATE", 36f, H - 14f, fp);
        CyberStyle.drawHazardStripes(c, W - 96f, H - 23f, W - 44f, H - 15f, CyberStyle.quietStripeColor(), 5.5f);

        return bmp;
    }

    // =========================================================================
    // COMPACT 2x2 MINI HOLOGRAM LAYOUT
    // =========================================================================
    static Bitmap renderMini(Context ctx, Telemetry t, int angleIdx, int W, int H) {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        CyberStyle.drawHudPanelMk2(c, W, H, 5.5f, 18f);

        boolean warn = t.lowBatt || t.hot;
        int statusCol = warn ? CyberStyle.RED : 0xFF28F5A8;

        // Compact unified MK.II glowing Cyan header
        Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG);
        hp.setTypeface(CyberStyle.fontBold(ctx));
        hp.setTextSize(25f);
        hp.setLetterSpacing(0.06f);
        CyberStyle.drawNeonText(c, "HOLO // " + CyberStyle.deviceCode(), 32f, 52f, hp,
                CyberStyle.CYAN, CyberStyle.CYAN, 11f, 5f, 130, 165);

        CyberStyle.drawGlowDot(c, W - 36f, 44f, 4.8f, statusCol, 10f);

        Paint div = new Paint();
        div.setColor(0x5550949D);
        c.drawRect(28f, 68f, W - 28f, 69.6f, div);

        // Emitter + 3D phone centered cleanly
        float bodyTop = 78f;
        float stripTop = H - 86f;
        float bodyH = stripTop - bodyTop;
        float holoCx = W * 0.50f;
        float emitterCy = stripTop - Math.max(30f, bodyH * 0.13f);
        float emitterRx = Math.min(126f, W * 0.25f);
        float emitterRy = emitterRx * 0.29f;
        float phoneCy = bodyTop + bodyH * 0.44f;
        float phoneScale = Math.min(bodyH * 0.37f, W * 0.24f);

        drawHoloEmitterAndBeam(c, holoCx, emitterCy, emitterRx, emitterRy, bodyTop + 4f, CyberStyle.CYAN, warn);
        float[] ang = ANGLES[angleIdx];
        Proj3D proj = new Proj3D(holoCx, phoneCy, phoneScale, ang[0], ang[1], ang[2]);
        drawWireframePhone3D(c, proj, t, angleIdx == 3);
        drawBeamScanlines(c, holoCx - emitterRx, bodyTop, holoCx + emitterRx, emitterCy + emitterRy * 0.5f);

        // Compact 4-stat bottom strip
        float padX = 24f;
        float cellW = (W - padX * 2f) / 4f;
        String[] labels = { "PWR", "RAM", t.online ? (t.netLabel.startsWith("WI") ? "WI-FI" : t.netLabel.split(" ")[0]) : "NET", "FREE" };
        String[] vals = {
                t.battPct + "%",
                String.format(Locale.US, "%.1fG", t.ramUsedGb),
                (t.online && t.dbm < 0) ? (t.dbm + "") : (t.online ? "OK" : "OFF"),
                Math.round(t.stFreeGb) + "G"
        };
        int[] cols = {
                t.lowBatt ? CyberStyle.RED : CyberStyle.CYAN,
                t.ramFrac > 0.85f ? CyberStyle.RED : CyberStyle.CYAN,
                t.online ? CyberStyle.CYAN : CyberStyle.OFF_UI,
                t.stFreeGb < 15.0 ? CyberStyle.RED : CyberStyle.CYAN
        };

        Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
        lp.setTypeface(CyberStyle.fontSemiBold(ctx));
        lp.setTextSize(17f);
        lp.setTextAlign(Paint.Align.CENTER);
        lp.setColor(CyberStyle.MUTED);

        Paint vp = new Paint(Paint.ANTI_ALIAS_FLAG);
        vp.setTypeface(CyberStyle.fontBold(ctx));
        vp.setTextSize(24f);
        vp.setTextAlign(Paint.Align.CENTER);

        for (int i = 0; i < 4; i++) {
            float cx = padX + cellW * (i + 0.5f);
            c.drawText(labels[i], cx, stripTop + 26f, lp);
            CyberStyle.drawNeonText(c, vals[i], cx, stripTop + 56f, vp, cols[i], cols[i], 9f, 0f, 110, 0);
        }

        return bmp;
    }

    // =========================================================================
    // HEADER & RETICLE CHROME
    // =========================================================================
    private static void drawHoloHeader(Context ctx, Canvas c, int W, float titleY, float divY,
                                       String statusTxt, int statusCol) {
        float sc = W / 1000f;
        float rightCursor = W - 36f;
        float midY = titleY - 8f;

        // 1. Right-aligned mono status text (matching Chrono / Blackwall / Signal / Cyberpsychosis)
        Paint stP = new Paint(Paint.ANTI_ALIAS_FLAG);
        stP.setTypeface(CyberStyle.fontMono(ctx));
        stP.setTextSize(18f * sc);
        stP.setLetterSpacing(0.05f);
        stP.setTextAlign(Paint.Align.RIGHT);
        stP.setColor(statusCol);
        c.drawText(statusTxt, rightCursor, titleY, stP);
        rightCursor -= stP.measureText(statusTxt) + 12f;

        // 2. Glowing status dot
        CyberStyle.drawGlowDot(c, rightCursor - 5f, midY, 5f, statusCol, 10f);
        rightCursor -= 24f;

        // 3. Quiet structural hazard stripes
        float hazW = 88f;
        CyberStyle.drawHazardStripes(c, rightCursor - hazW, midY - 5.2f, rightCursor, midY + 5.2f,
                CyberStyle.quietStripeColor(), 7.5f);

        // 4. Left-aligned unified glowing Cyan Rajdhani Bold title
        Paint titleP = new Paint(Paint.ANTI_ALIAS_FLAG);
        titleP.setTypeface(CyberStyle.fontBold(ctx));
        titleP.setTextSize(25.5f * sc);
        titleP.setLetterSpacing(0.06f);
        CyberStyle.drawNeonText(c, "HOLO // CHASSIS " + CyberStyle.deviceCode(), 36f, titleY, titleP,
                CyberStyle.CYAN, CyberStyle.CYAN, 11f, 5f, 130, 165);

        // 5. Clean hairline divider
        Paint div = new Paint();
        div.setColor(0x5550949D);
        c.drawRect(32f, divY, W - 32f, divY + 1.6f, div);
    }

    private static void drawCrimsonHazardStripes(Canvas c, float x0, float y0, float x1, float y1) {
        c.save();
        c.clipRect(x0, y0, x1, y1);
        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setColor(0x66EC6458);
        glow.setMaskFilter(new BlurMaskFilter(5f, BlurMaskFilter.Blur.NORMAL));
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(CyberStyle.RED);
        float h = y1 - y0;
        for (float x = x0 - h; x < x1 + h; x += 15f) {
            Path bar = new Path();
            bar.moveTo(x, y1);
            bar.lineTo(x + 8f, y1);
            bar.lineTo(x + 8f + h * 0.75f, y0);
            bar.lineTo(x + h * 0.75f, y0);
            bar.close();
            c.drawPath(bar, glow);
            c.drawPath(bar, p);
        }
        c.restore();
    }

    private static void drawBlueprintReticles(Canvas c, float x0, float y0, float x1, float y1) {
        Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG);
        bp.setStyle(Paint.Style.STROKE);
        bp.setStrokeWidth(1.8f);
        bp.setColor(0x66587898);
        float bl = 16f;
        // 4 corner reticles
        c.drawLine(x0, y0 + bl, x0, y0, bp); c.drawLine(x0, y0, x0 + bl, y0, bp);
        c.drawLine(x1 - bl, y0, x1, y0, bp); c.drawLine(x1, y0, x1, y0 + bl, bp);
        c.drawLine(x0, y1 - bl, x0, y1, bp); c.drawLine(x0, y1, x0 + bl, y1, bp);
        c.drawLine(x1 - bl, y1, x1, y1, bp); c.drawLine(x1, y1, x1, y1 - bl, bp);

        // Left & right mid structural pointer triangles in quiet palette tone
        float midY = (y0 + y1) * 0.5f;
        Path lt = new Path();
        lt.moveTo(x0 - 2f, midY - 9f);
        lt.lineTo(x0 + 10f, midY);
        lt.lineTo(x0 - 2f, midY + 9f);
        lt.close();
        Path rt = new Path();
        rt.moveTo(x1 + 2f, midY - 9f);
        rt.lineTo(x1 - 10f, midY);
        rt.lineTo(x1 + 2f, midY + 9f);
        rt.close();
        Paint triP = new Paint(Paint.ANTI_ALIAS_FLAG);
        triP.setStyle(Paint.Style.STROKE);
        triP.setStrokeWidth(1.6f);
        triP.setColor(CyberStyle.frameBorderColor());
        c.drawPath(lt, triP);
        c.drawPath(rt, triP);
    }

    // =========================================================================
    // HOLOGRAPHIC EMITTER RING + UPWARD PROJECTOR BEAM
    // =========================================================================
    private static void drawHoloEmitterAndBeam(Canvas c, float cx, float cy, float rx, float ry,
                                               float beamTopY, int col, boolean warn) {
        // 1. Soft radial ambient glow around emitter pad
        Paint amb = new Paint(Paint.ANTI_ALIAS_FLAG);
        amb.setShader(new RadialGradient(cx, cy, rx * 1.45f,
                new int[]{0x4A5EF6FF, 0x1600A8CC, 0x00000000},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.save();
        c.scale(1f, 0.45f, cx, cy);
        c.drawCircle(cx, cy, rx * 1.45f, amb);
        c.restore();

        // 2. Upward volumetric light beam cone
        Path cone = new Path();
        cone.moveTo(cx - rx * 0.68f, cy);
        cone.lineTo(cx - rx * 1.10f, beamTopY);
        cone.lineTo(cx + rx * 1.10f, beamTopY);
        cone.lineTo(cx + rx * 0.68f, cy);
        cone.close();
        Paint coneP = new Paint(Paint.ANTI_ALIAS_FLAG);
        coneP.setShader(new LinearGradient(cx, cy, cx, beamTopY,
                new int[]{0x425EF6FF, 0x1C5EF6FF, 0x045EF6FF, 0x005EF6FF},
                new float[]{0f, 0.35f, 0.78f, 1f}, Shader.TileMode.CLAMP));
        c.drawPath(cone, coneP);

        // Vertical light streaks rising from the emitter ring
        Paint rayP = new Paint(Paint.ANTI_ALIAS_FLAG);
        rayP.setStrokeWidth(1.5f);
        float[] rayOffsets = { -0.58f, -0.34f, -0.10f, 0.14f, 0.38f, 0.58f };
        for (int i = 0; i < rayOffsets.length; i++) {
            float ox = cx + rx * rayOffsets[i];
            float topY = beamTopY + (i % 2 == 0 ? 18f : 42f);
            rayP.setShader(new LinearGradient(ox, cy, ox, topY,
                    0x555EF6FF, 0x005EF6FF, Shader.TileMode.CLAMP));
            c.drawLine(ox, cy, ox + rayOffsets[i] * 26f, topY, rayP);
        }

        // 3. Concentric holographic emitter ellipses + chromatic RGB edge split
        RectF outer = new RectF(cx - rx, cy - ry, cx + rx, cy + ry);
        RectF mid   = new RectF(cx - rx * 0.76f, cy - ry * 0.76f, cx + rx * 0.76f, cy + ry * 0.76f);
        RectF inner = new RectF(cx - rx * 0.52f, cy - ry * 0.52f, cx + rx * 0.52f, cy + ry * 0.52f);

        // Subtle crimson chromatic split offset on outer ring
        Paint rgbRed = new Paint(Paint.ANTI_ALIAS_FLAG);
        rgbRed.setStyle(Paint.Style.STROKE);
        rgbRed.setStrokeWidth(2.0f);
        rgbRed.setColor(0x55EC6458);
        RectF outerShift = new RectF(outer);
        outerShift.offset(-2.5f, 1.2f);
        c.drawArc(outerShift, 15f, 150f, false, rgbRed);
        c.drawArc(outerShift, 195f, 145f, false, rgbRed);

        // Outer technical segmented ring
        Paint segP = new Paint(Paint.ANTI_ALIAS_FLAG);
        segP.setStyle(Paint.Style.STROKE);
        segP.setStrokeWidth(2.0f);
        segP.setColor(0x882E7DA3);
        c.drawOval(outer, segP);

        // Radial tick marks around outer ellipse
        Paint tickP = new Paint(Paint.ANTI_ALIAS_FLAG);
        tickP.setStrokeWidth(1.5f);
        tickP.setColor(0x995EF6FF);
        for (int i = 0; i < 24; i++) {
            double rad = Math.toRadians(i * 15.0);
            float cos = (float) Math.cos(rad);
            float sin = (float) Math.sin(rad);
            float f0 = (i % 3 == 0) ? 0.86f : 0.92f;
            c.drawLine(cx + cos * rx * f0, cy + sin * ry * f0,
                    cx + cos * rx * 1.03f, cy + sin * ry * 1.03f, tickP);
        }

        // Middle bright glowing arc segments
        Paint midGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        midGlow.setStyle(Paint.Style.STROKE);
        midGlow.setStrokeWidth(7.5f);
        midGlow.setColor(warn ? 0x66EC6458 : 0x775EF6FF);
        midGlow.setMaskFilter(new BlurMaskFilter(7f, BlurMaskFilter.Blur.NORMAL));
        c.drawArc(mid, -20f, 145f, false, midGlow);
        c.drawArc(mid, 155f, 145f, false, midGlow);

        Paint midCore = new Paint(Paint.ANTI_ALIAS_FLAG);
        midCore.setStyle(Paint.Style.STROKE);
        midCore.setStrokeWidth(3.0f);
        midCore.setColor(col);
        c.drawArc(mid, -20f, 145f, false, midCore);
        c.drawArc(mid, 155f, 145f, false, midCore);

        // Inner bright white-cyan core emitter ring
        Paint inGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        inGlow.setStyle(Paint.Style.STROKE);
        inGlow.setStrokeWidth(6f);
        inGlow.setColor(0x995EF6FF);
        inGlow.setMaskFilter(new BlurMaskFilter(6f, BlurMaskFilter.Blur.NORMAL));
        c.drawOval(inner, inGlow);

        Paint inCore = new Paint(Paint.ANTI_ALIAS_FLAG);
        inCore.setStyle(Paint.Style.STROKE);
        inCore.setStrokeWidth(2.4f);
        inCore.setColor(0xFFD6FBFF);
        c.drawOval(inner, inCore);

        // Floating holo motes inside the beam
        Paint mote = new Paint(Paint.ANTI_ALIAS_FLAG);
        float[][] motes = {
                {-0.62f, 0.25f, 2.2f}, {-0.38f, 0.65f, 1.8f}, {-0.75f, 0.55f, 1.5f},
                { 0.58f, 0.30f, 2.0f}, { 0.72f, 0.62f, 1.6f}, { 0.25f, 0.85f, 1.8f},
                {-0.18f, 0.88f, 1.4f}, { 0.42f, 0.14f, 2.2f}
        };
        float spanH = Math.max(40f, cy - beamTopY);
        for (float[] m : motes) {
            mote.setColor(0xAA8EF7FF);
            c.drawCircle(cx + m[0] * rx * 1.15f, cy - m[1] * spanH, m[2], mote);
        }
    }

    // =========================================================================
    // TRUE 3D WIREFRAME SMARTPHONE + INTERNAL X-RAY SUBSYSTEMS
    // Returns 4 anchor points [4][2]: { battery, ram, signal, storage }
    // =========================================================================
    private static float[][] drawWireframePhone3D(Canvas c, Proj3D p, Telemetry t, boolean rearView) {
        // Normalized phone dimensions (aspect ~ 1 : 2.08 : 0.14)
        final float hw = 0.54f;
        final float hh = 1.08f;
        final float hd = 0.085f;
        final float r  = 0.14f;

        // Build front & back rounded-rectangle perimeter points (28 pts)
        float[][] front = buildRoundedRect3D(hw, hh, r,  hd);
        float[][] back  = buildRoundedRect3D(hw, hh, r, -hd);
        float[][] screen = buildRoundedRect3D(hw - 0.055f, hh - 0.065f, r * 0.65f, hd + 0.005f);

        Path frontPath  = projectLoop(p, front);
        Path backPath   = projectLoop(p, back);
        Path screenPath = projectLoop(p, screen);

        // Translucent hologram glass body fill (front face)
        Paint bodyFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        bodyFill.setShader(new LinearGradient(
                p.cx - p.scale * 0.7f, p.cy - p.scale * 1.0f,
                p.cx + p.scale * 0.7f, p.cy + p.scale * 1.0f,
                new int[]{0x385EF6FF, 0x1A006B94, 0x305EF6FF},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        c.drawPath(backPath, bodyFill);
        c.drawPath(frontPath, bodyFill);

        // Build full wireframe stroke path (outer edges + side ribs + buttons + USB-C)
        Path outerWire = new Path();
        outerWire.addPath(backPath);
        outerWire.addPath(frontPath);

        // Side depth ribs connecting front & back corners
        float[] a = new float[3], b = new float[3];
        int[] ribIdx = { 0, 3, 7, 10, 14, 17, 21, 24 };
        for (int idx : ribIdx) {
            if (idx < front.length) {
                p.map(front[idx][0], front[idx][1], front[idx][2], a);
                p.map(back[idx][0],  back[idx][1],  back[idx][2],  b);
                outerWire.moveTo(a[0], a[1]);
                outerWire.lineTo(b[0], b[1]);
            }
        }

        // Physical side buttons (Power on right, Volume on left)
        addRect3D(outerWire, p, hw + 0.015f, -0.22f, hw + 0.015f,  0.02f, -0.025f, 0.025f);
        addRect3D(outerWire, p, -hw - 0.015f, -0.42f, -hw - 0.015f, -0.18f, -0.025f, 0.025f);
        addRect3D(outerWire, p, -hw - 0.015f, -0.10f, -hw - 0.015f,  0.14f, -0.025f, 0.025f);

        // Internal X-Ray Subsystems (all drawn in true 3D coordinates inside the chassis!)
        Path internalWire = new Path();
        internalWire.addPath(screenPath);

        // 1) BATTERY CORE (large central-lower-left internal lithium cell)
        float bx0 = -0.36f, bx1 = 0.14f, by0 = -0.14f, by1 = 0.72f;
        Path battCell = projectQuad(p, bx0, by0, bx1, by1, 0f);
        Paint battFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        int battAccent = (t.lowBatt || t.hot) ? CyberStyle.RED : CyberStyle.CYAN;
        battFill.setColor((battAccent & 0x00FFFFFF) | 0x26000000);
        c.drawPath(battCell, battFill);

        // Filled battery level inside the 3D lithium cell
        float fillFrac = Math.max(0.08f, t.battPct / 100f);
        float bFillTop = by1 - (by1 - by0) * fillFrac;
        Path battLevel = projectQuad(p, bx0 + 0.03f, bFillTop, bx1 - 0.03f, by1 - 0.03f, 0.01f);
        Paint battLvFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        battLvFill.setColor((battAccent & 0x00FFFFFF) | 0x42000000);
        c.drawPath(battLevel, battLvFill);
        internalWire.addPath(battCell);
        // Battery connector tab + cell ribs
        internalWire.addPath(projectQuad(p, bx0 + 0.05f, by0 + 0.05f, bx1 - 0.05f, by1 - 0.05f, 0.01f));
        for (int i = 1; i <= 3; i++) {
            float ly = by0 + (by1 - by0) * (i / 4f);
            addLine3D(internalWire, p, bx0 + 0.04f, ly, 0.01f, bx1 - 0.04f, ly, 0.01f);
        }

        // 2) NEURAL RAM / SOC PROCESSOR DIE (upper-center PCB block + radiating traces)
        float sx0 = -0.12f, sx1 = 0.28f, sy0 = -0.62f, sy1 = -0.24f;
        Path socDie = projectQuad(p, sx0, sy0, sx1, sy1, 0.015f);
        Paint socFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        int ramAccent = t.ramFrac > 0.85f ? CyberStyle.RED : CyberStyle.CYAN;
        socFill.setColor((ramAccent & 0x00FFFFFF) | 0x38000000);
        c.drawPath(socDie, socFill);
        internalWire.addPath(socDie);
        internalWire.addPath(projectQuad(p, sx0 + 0.07f, sy0 + 0.07f, sx1 - 0.07f, sy1 - 0.07f, 0.02f));
        // PCB traces coming off SoC
        addLine3D(internalWire, p, sx0, -0.52f, 0.015f, -0.40f, -0.52f, 0.015f);
        addLine3D(internalWire, p, sx0, -0.36f, 0.015f, -0.34f, -0.36f, 0.015f);
        addLine3D(internalWire, p, sx1, -0.48f, 0.015f,  0.42f, -0.48f, 0.015f);
        addLine3D(internalWire, p, sx1, -0.34f, 0.015f,  0.42f, -0.34f, 0.015f);

        // 3) OPTICS / CAMERA MODULE (top bar — Nothing Phone 3a triple horizontal lenses on rear!)
        if (rearView) {
            // Iconic Nothing 3a horizontal pill camera bar + Glyph arc traces
            internalWire.addPath(projectQuad(p, -0.36f, -0.88f, 0.36f, -0.66f, -0.02f));
            addCircle3D(internalWire, p, -0.20f, -0.77f, -0.025f, 0.075f);
            addCircle3D(internalWire, p,  0.00f, -0.77f, -0.025f, 0.075f);
            addCircle3D(internalWire, p,  0.20f, -0.77f, -0.025f, 0.075f);
            // Glyph C-arc accents around center coil
            addCircle3D(internalWire, p, 0.0f, 0.04f, -0.02f, 0.30f);
        } else {
            // Front X-ray camera lenses top-left + upper speaker slit
            internalWire.addPath(projectQuad(p, -0.40f, -0.94f, -0.16f, -0.68f, -0.01f));
            addCircle3D(internalWire, p, -0.28f, -0.81f, -0.01f, 0.075f);
            addLine3D(internalWire, p, -0.10f, -0.94f, 0.02f, 0.14f, -0.94f, 0.02f);
        }

        // 4) 5G RF UPLINK MODULE (top-right antenna waveguide)
        float rfX0 = 0.22f, rfX1 = 0.42f, rfY0 = -0.90f, rfY1 = -0.68f;
        Path rfBox = projectQuad(p, rfX0, rfY0, rfX1, rfY1, 0.01f);
        internalWire.addPath(rfBox);
        addLine3D(internalWire, p, rfX0 + 0.04f, rfY0 + 0.06f, 0.01f, rfX1 - 0.04f, rfY0 + 0.06f, 0.01f);
        addLine3D(internalWire, p, rfX0 + 0.04f, rfY0 + 0.12f, 0.01f, rfX1 - 0.04f, rfY0 + 0.12f, 0.01f);
        addLine3D(internalWire, p, rfX0 + 0.04f, rfY0 + 0.18f, 0.01f, rfX1 - 0.04f, rfY0 + 0.18f, 0.01f);

        // 5) STORAGE NAND SHARD (lower-right memory chip)
        float stX0 = 0.20f, stX1 = 0.42f, stY0 = 0.04f, stY1 = 0.56f;
        Path stBox = projectQuad(p, stX0, stY0, stX1, stY1, 0.01f);
        Paint stFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        stFill.setColor(0x285EF6FF);
        c.drawPath(stBox, stFill);
        internalWire.addPath(stBox);
        internalWire.addPath(projectQuad(p, stX0 + 0.04f, stY0 + 0.06f, stX1 - 0.04f, stY0 + 0.24f, 0.015f));
        internalWire.addPath(projectQuad(p, stX0 + 0.04f, stY0 + 0.30f, stX1 - 0.04f, stY1 - 0.06f, 0.015f));

        // 6) USB-C bottom port + haptic engine block
        internalWire.addPath(projectQuad(p, -0.14f, 0.84f, 0.14f, 0.96f, 0.01f));
        addLine3D(internalWire, p, -0.09f, hh, 0f, 0.09f, hh, 0f);

        // --- MULTI-PASS HOLOGRAM RENDERING (RGB SPLIT + BLOOM + RAZOR CORE) ---
        // Pass A: Subtle crimson RGB chromatic aberration offset (-2.5px, +1.5px)
        c.save();
        c.translate(-2.4f, 1.4f);
        Paint rgbP = new Paint(Paint.ANTI_ALIAS_FLAG);
        rgbP.setStyle(Paint.Style.STROKE);
        rgbP.setStrokeWidth(2.0f);
        rgbP.setColor(0x4AEC6458);
        c.drawPath(outerWire, rgbP);
        c.restore();

        // Pass B: Internal X-Ray blueprint lines (medium cyan glow)
        Paint inGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        inGlow.setStyle(Paint.Style.STROKE);
        inGlow.setStrokeWidth(3.2f);
        inGlow.setColor(0x555EF6FF);
        inGlow.setMaskFilter(new BlurMaskFilter(4f, BlurMaskFilter.Blur.NORMAL));
        c.drawPath(internalWire, inGlow);

        Paint inCore = new Paint(Paint.ANTI_ALIAS_FLAG);
        inCore.setStyle(Paint.Style.STROKE);
        inCore.setStrokeWidth(1.45f);
        inCore.setColor(0xCC6CF4FF);
        c.drawPath(internalWire, inCore);

        // Pass C: Outer 3D chassis neon bloom + crisp ice-cyan highlight
        Paint outBloom = new Paint(Paint.ANTI_ALIAS_FLAG);
        outBloom.setStyle(Paint.Style.STROKE);
        outBloom.setStrokeWidth(6.5f);
        outBloom.setColor(0x885EF6FF);
        outBloom.setMaskFilter(new BlurMaskFilter(8f, BlurMaskFilter.Blur.NORMAL));
        c.drawPath(outerWire, outBloom);

        Paint outCore = new Paint(Paint.ANTI_ALIAS_FLAG);
        outCore.setStyle(Paint.Style.STROKE);
        outCore.setStrokeWidth(2.3f);
        outCore.setColor(0xFFD8FCFF);
        c.drawPath(outerWire, outCore);

        // Highlight critical subsystem in crimson if warning
        if (t.lowBatt || t.hot) {
            CyberStyle.drawGlowPath(c, battCell, CyberStyle.RED, 2.4f, 6f, 175);
        }

        // Compute exact projected 2D anchor points for the 4 callout leader lines (zero crossing in all 4 angles!)
        float sx = rearView ? -1f : 1f;
        float[] ptBatt = new float[3], ptRam = new float[3], ptSig = new float[3], ptSt = new float[3];
        p.map(sx * -0.14f, -0.04f, 0.02f, ptBatt); // Upper-left Battery Core
        p.map(sx * -0.24f,  0.54f, 0.02f, ptRam);  // Lower-left Neural RAM / PCB bus
        p.map(sx *  0.30f, -0.72f, 0.02f, ptSig);  // Upper-right 5G RF module
        p.map(sx *  0.30f,  0.34f, 0.02f, ptSt);   // Lower-right Storage NAND shard

        return new float[][] {
                { ptBatt[0], ptBatt[1] },
                { ptRam[0],  ptRam[1]  },
                { ptSig[0],  ptSig[1]  },
                { ptSt[0],   ptSt[1]   }
        };
    }

    // =========================================================================
    // FOUR ANGULAR RIPPERDOC CALLOUTS (LEFT & RIGHT OF HOLOGRAM)
    // =========================================================================
    private static void drawWideCallouts(Context ctx, Canvas c, int W, float bodyTop, float bodyBot,
                                         float holoCx, float phoneScale, Telemetry t, float[][] anchors) {
        float bodyH = bodyBot - bodyTop;
        float leftX = 48f;
        float rightEdgeX = W - 48f;
        float leftLimitX = holoCx - phoneScale * 1.05f - 18f;
        float rightMinX = holoCx + phoneScale * 1.05f + 18f;

        float topRowY = bodyTop + bodyH * 0.25f;
        float botRowY = bodyTop + bodyH * 0.69f;

        Paint lblP = new Paint(Paint.ANTI_ALIAS_FLAG);
        lblP.setTypeface(CyberStyle.fontSemiBold(ctx));
        lblP.setTextSize(23.5f);
        lblP.setLetterSpacing(0.04f);

        Paint valP = new Paint(Paint.ANTI_ALIAS_FLAG);
        valP.setTypeface(CyberStyle.fontBold(ctx));
        valP.setTextSize(24.5f);
        valP.setLetterSpacing(0.03f);

        // --- 1. TOP-LEFT: BATTERY CORE // 84% • 31°C + Glowing 14-segment LED bar ---
        int battCol = (t.lowBatt || t.hot) ? CyberStyle.RED : CyberStyle.CYAN;
        String battTag = "BATTERY CORE // ";
        String battVal = t.battPct + "%" + (t.charging ? " ⚡" : "") + String.format(Locale.US, " • %.0f°C", t.tempC);
        float bw1 = lblP.measureText(battTag);
        float bw2 = valP.measureText(battVal);
        float bScale = (leftX + bw1 + bw2 > leftLimitX - 10f) ? ((leftLimitX - 10f - leftX) / (bw1 + bw2)) : 1f;
        if (bScale < 1f) {
            lblP.setTextSize(23.5f * bScale);
            valP.setTextSize(24.5f * bScale);
            bw1 = lblP.measureText(battTag);
            bw2 = valP.measureText(battVal);
        }
        CyberStyle.drawNeonText(c, battTag, leftX, topRowY, lblP, CyberStyle.TEXT, CyberStyle.CYAN, 6f, 0f, 55, 0);
        CyberStyle.drawNeonText(c, battVal, leftX + bw1, topRowY, valP, battCol, battCol, 11f, 0f, 125, 0);
        float battEnd = leftX + bw1 + bw2;
        lblP.setTextSize(23.5f);
        valP.setTextSize(24.5f);

        float ledW = Math.max(150f, Math.min(242f, leftLimitX - leftX - 24f));
        RectF tray = new RectF(leftX, topRowY + 12f, leftX + ledW, topRowY + 34f);
        Paint traySt = new Paint(Paint.ANTI_ALIAS_FLAG);
        traySt.setStyle(Paint.Style.STROKE);
        traySt.setStrokeWidth(1.4f);
        traySt.setColor(0x664A7296);
        c.drawRect(tray, traySt);
        CyberStyle.drawGlowingSegmentedBar(c, leftX + 4f, topRowY + 16f, ledW - 8f, 14f,
                14, t.battPct / 100f, battCol, 0xFF152538);

        drawCalloutLeader(c, Math.min(battEnd + 14f, leftLimitX), topRowY - 7f,
                anchors[0][0], anchors[0][1], true, battCol);

        // --- 2. BOTTOM-LEFT: NEURAL RAM // 6.2 / 12 GB + sleek bar ---
        int ramCol = t.ramFrac > 0.85f ? CyberStyle.RED : CyberStyle.CYAN;
        String ramTag = "NEURAL RAM // ";
        String ramVal = String.format(Locale.US, "%.1f / %.0f GB", t.ramUsedGb, t.ramTotGb);
        float rw1 = lblP.measureText(ramTag);
        float rw2 = valP.measureText(ramVal);
        float maxLeftW = Math.max(120f, leftLimitX - 10f - leftX);
        float rScale = (rw1 + rw2 > maxLeftW) ? (maxLeftW / (rw1 + rw2)) : 1f;
        if (rScale < 1f) {
            lblP.setTextSize(23.5f * rScale);
            valP.setTextSize(24.5f * rScale);
            rw1 = lblP.measureText(ramTag);
            rw2 = valP.measureText(ramVal);
        }
        CyberStyle.drawNeonText(c, ramTag, leftX, botRowY, lblP, CyberStyle.TEXT, CyberStyle.CYAN, 6f, 0f, 55, 0);
        CyberStyle.drawNeonText(c, ramVal, leftX + rw1, botRowY, valP, ramCol, ramCol, 10f, 0f, 115, 0);
        float ramEnd = leftX + rw1 + rw2;
        lblP.setTextSize(23.5f);
        valP.setTextSize(24.5f);

        drawThinHoloBar(c, leftX, botRowY + 13f, ledW * 0.88f, 6f, t.ramFrac, ramCol);
        drawCalloutLeader(c, Math.min(ramEnd + 14f, leftLimitX), botRowY - 7f,
                anchors[1][0], anchors[1][1], true, ramCol);

        // --- 3. TOP-RIGHT: 5G UPLINK // -78 dBm + 4 glowing signal bars ---
        float maxRightW = Math.max(120f, rightEdgeX - rightMinX);
        int sigCol = t.online ? CyberStyle.CYAN : CyberStyle.RED;
        String sigTag = t.netLabel + " // ";
        String sigVal = (t.online && t.dbm < 0) ? (t.dbm + " dBm") : (t.online ? "ONLINE" : "OFFLINE");
        float sw1 = lblP.measureText(sigTag);
        float sw2 = valP.measureText(sigVal);
        float sScale = (sw1 + sw2 > maxRightW) ? (maxRightW / (sw1 + sw2)) : 1f;
        if (sScale < 1f) {
            lblP.setTextSize(23.5f * sScale);
            valP.setTextSize(24.5f * sScale);
            sw1 = lblP.measureText(sigTag);
            sw2 = valP.measureText(sigVal);
        }
        float sigStart = Math.max(rightMinX, rightEdgeX - (sw1 + sw2));
        CyberStyle.drawNeonText(c, sigTag, sigStart, topRowY, lblP, CyberStyle.TEXT, CyberStyle.CYAN, 6f, 0f, 55, 0);
        CyberStyle.drawNeonText(c, sigVal, sigStart + sw1, topRowY, valP, sigCol, sigCol, 11f, 0f, 125, 0);
        lblP.setTextSize(23.5f);
        valP.setTextSize(24.5f);

        drawSignalBars(c, sigStart, topRowY + 14f, t.online ? t.bars : 0, sigCol);
        drawCalloutLeader(c, sigStart - 14f, topRowY - 7f, anchors[2][0], anchors[2][1], false, sigCol);

        // --- 4. BOTTOM-RIGHT: STORAGE // 192 GB FREE + sleek bar ---
        int stCol = t.stFreeGb < 15.0 ? CyberStyle.RED : CyberStyle.CYAN;
        String stTag = "STORAGE // ";
        String stVal = Math.round(t.stFreeGb) + " GB FREE";
        float stw1 = lblP.measureText(stTag);
        float stw2 = valP.measureText(stVal);
        float stScale = (stw1 + stw2 > maxRightW) ? (maxRightW / (stw1 + stw2)) : 1f;
        if (stScale < 1f) {
            lblP.setTextSize(23.5f * stScale);
            valP.setTextSize(24.5f * stScale);
            stw1 = lblP.measureText(stTag);
            stw2 = valP.measureText(stVal);
        }
        float stStart = Math.max(rightMinX, rightEdgeX - (stw1 + stw2));
        CyberStyle.drawNeonText(c, stTag, stStart, botRowY, lblP, CyberStyle.TEXT, CyberStyle.CYAN, 6f, 0f, 55, 0);
        CyberStyle.drawNeonText(c, stVal, stStart + stw1, botRowY, valP, stCol, stCol, 10f, 0f, 115, 0);
        lblP.setTextSize(23.5f);
        valP.setTextSize(24.5f);

        float stFreeFrac = (float) Math.max(0.0, Math.min(1.0, t.stFreeGb / Math.max(1.0, t.stTotGb)));
        drawThinHoloBar(c, stStart, botRowY + 13f, Math.min(230f, rightEdgeX - stStart), 6.5f, stFreeFrac, stCol);
        drawCalloutLeader(c, stStart - 14f, botRowY - 7f, anchors[3][0], anchors[3][1], false, stCol);
    }

    private static void drawCalloutLeader(Canvas c, float startX, float startY,
                                          float targetX, float targetY, boolean fromLeft, int accentCol) {
        // Horizontal elbow into 45-deg diagonal straight to the 3D subsystem anchor
        float dx = Math.abs(targetX - startX);
        float dy = Math.abs(targetY - startY);
        float elbowOffset = Math.max(16f, Math.min(dx * 0.55f, dx - dy * 0.65f));
        float elbowX = fromLeft ? (startX + elbowOffset) : (startX - elbowOffset);

        Path line = new Path();
        line.moveTo(startX, startY);
        line.lineTo(elbowX, startY);
        line.lineTo(targetX, targetY);

        Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
        lp.setStyle(Paint.Style.STROKE);
        lp.setStrokeWidth(2.0f);
        lp.setColor(0xBB62CCE8);
        c.drawPath(line, lp);

        // Glowing terminal node dot at callout start + small reticle dot on 3D subsystem
        Paint dotGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        dotGlow.setColor((accentCol & 0x00FFFFFF) | 0x88000000);
        dotGlow.setMaskFilter(new BlurMaskFilter(5f, BlurMaskFilter.Blur.NORMAL));
        c.drawCircle(startX, startY, 5.5f, dotGlow);
        c.drawCircle(targetX, targetY, 4.5f, dotGlow);

        Paint dotCore = new Paint(Paint.ANTI_ALIAS_FLAG);
        dotCore.setColor(0xFFD8FCFF);
        c.drawCircle(startX, startY, 3.2f, dotCore);
        c.drawCircle(targetX, targetY, 2.6f, dotCore);
    }

    private static void drawThinHoloBar(Canvas c, float x, float y, float w, float h, float frac, int col) {
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(0xFF142234);
        c.drawRect(x, y, x + w, y + h, bg);

        float fw = Math.max(4f, w * Math.max(0f, Math.min(1f, frac)));
        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setColor((col & 0x00FFFFFF) | 0x66000000);
        glow.setMaskFilter(new BlurMaskFilter(5f, BlurMaskFilter.Blur.NORMAL));
        c.drawRect(x, y, x + fw, y + h, glow);

        Paint fg = new Paint(Paint.ANTI_ALIAS_FLAG);
        fg.setColor(col);
        c.drawRect(x, y, x + fw, y + h, fg);
    }

    private static void drawSignalBars(Canvas c, float x, float y, int bars, int col) {
        float bw = 7f, gap = 5f, maxH = 22f;
        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setColor((col & 0x00FFFFFF) | 0x66000000);
        glow.setMaskFilter(new BlurMaskFilter(4f, BlurMaskFilter.Blur.NORMAL));
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int i = 0; i < 4; i++) {
            float bh = maxH * (0.36f + i * 0.21f);
            float bx = x + i * (bw + gap);
            float by = y + (maxH - bh);
            boolean on = i < bars;
            if (on) c.drawRect(bx, by, bx + bw, y + maxH, glow);
            p.setColor(on ? col : 0xFF1E3248);
            c.drawRect(bx, by, bx + bw, y + maxH, p);
        }
    }

    private static void drawBeamScanlines(Canvas c, float x0, float y0, float x1, float y1) {
        Paint sc = new Paint();
        sc.setColor(0x145EF6FF);
        for (float y = y0; y < y1; y += 6f) {
            c.drawRect(x0, y, x1, y + 1.2f, sc);
        }
    }

    // =========================================================================
    // 3D GEOMETRY HELPERS
    // =========================================================================
    private static float[][] buildRoundedRect3D(float hw, float hh, float r, float z) {
        int seg = 6;
        float[][] pts = new float[(seg + 1) * 4][3];
        int k = 0;
        float[][] centers = {
                {  hw - r, -hh + r, -90f }, // TR
                {  hw - r,  hh - r,   0f }, // BR
                { -hw + r,  hh - r,  90f }, // BL
                { -hw + r, -hh + r, 180f }  // TL
        };
        for (float[] cc : centers) {
            for (int i = 0; i <= seg; i++) {
                double rad = Math.toRadians(cc[2] + (90.0 * i / seg));
                pts[k][0] = cc[0] + (float) Math.cos(rad) * r;
                pts[k][1] = cc[1] + (float) Math.sin(rad) * r;
                pts[k][2] = z;
                k++;
            }
        }
        return pts;
    }

    private static Path projectLoop(Proj3D p, float[][] pts) {
        Path path = new Path();
        float[] out = new float[3];
        for (int i = 0; i < pts.length; i++) {
            p.map(pts[i][0], pts[i][1], pts[i][2], out);
            if (i == 0) path.moveTo(out[0], out[1]);
            else path.lineTo(out[0], out[1]);
        }
        path.close();
        return path;
    }

    private static Path projectQuad(Proj3D p, float x0, float y0, float x1, float y1, float z) {
        float[][] q = {
                { x0, y0, z }, { x1, y0, z }, { x1, y1, z }, { x0, y1, z }
        };
        return projectLoop(p, q);
    }

    private static void addLine3D(Path path, Proj3D p,
                                  float x0, float y0, float z0,
                                  float x1, float y1, float z1) {
        float[] a = new float[3], b = new float[3];
        p.map(x0, y0, z0, a);
        p.map(x1, y1, z1, b);
        path.moveTo(a[0], a[1]);
        path.lineTo(b[0], b[1]);
    }

    private static void addRect3D(Path path, Proj3D p,
                                  float x0, float y0, float x1, float y1, float z0, float z1) {
        float[][] q = {
                { x0, y0, z0 }, { x1, y1, z0 }, { x1, y1, z1 }, { x0, y0, z1 }
        };
        path.addPath(projectLoop(p, q));
    }

    private static void addCircle3D(Path path, Proj3D p, float cx, float cy, float z, float r) {
        int n = 16;
        float[] out = new float[3];
        for (int i = 0; i <= n; i++) {
            double rad = Math.PI * 2.0 * i / n;
            p.map(cx + (float) Math.cos(rad) * r, cy + (float) Math.sin(rad) * r, z, out);
            if (i == 0) path.moveTo(out[0], out[1]);
            else path.lineTo(out[0], out[1]);
        }
        path.close();
    }
}
