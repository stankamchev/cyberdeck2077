package io.stambeto.cyberdeck2077;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.net.Uri;
import android.os.Bundle;
import android.widget.RemoteViews;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * SONIC // SHARD (2x2): Pure Brand-Free Cyberdeck Audio Scanner.
 * Glowing 56-bar radial acoustic equalizer core with 7-bar central waveform,
 * subtle 1-line last-scan timestamp readout, and full-width chamfered ID TRACK trigger
 * launching instant song recognition (Shazam primary -> Google Song Search fallback).
 */
public final class SonicShardWidgetProvider extends AppWidgetProvider {

    static final String EXTRA_MODE   = "sonic_mode";
    static final int MODE_SCAN       = 0;
    static final int MODE_HISTORY    = 1;

    private static final String PREFS         = "sonic_shard_prefs";
    private static final String KEY_LAST_SCAN = "last_scan_ms";
    private static final String KEY_SCAN_CNT  = "scan_count";

    private static final String PKG_SHAZAM        = "com.shazam.android";
    private static final String PKG_SHAZAM_ENCORE = "com.shazam.encore.android";
    private static final String ACT_SHAZAM_TAG    = "com.shazam.android.intent.actions.START_TAGGING";
    private static final String ACT_GOOGLE_SONG   = "com.google.android.googlequicksearchbox.MUSIC_SEARCH";

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        updateAll(ctx, mgr, ids, false);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager mgr, int id, Bundle newOptions) {
        super.onAppWidgetOptionsChanged(ctx, mgr, id, newOptions);
        updateAll(ctx, mgr, new int[]{id}, false);
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        String action = intent == null ? null : intent.getAction();
        if ("io.stambeto.cyberdeck2077.REFRESH_ALL".equals(action)) {
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            updateAll(ctx, mgr, mgr.getAppWidgetIds(new ComponentName(ctx, SonicShardWidgetProvider.class)), false);
        }
    }

    static void updateAll(Context ctx, AppWidgetManager mgr, int[] ids) {
        updateAll(ctx, mgr, ids, false);
    }

    static void updateAll(Context ctx, AppWidgetManager mgr, int[] ids, boolean scanning) {
        if (ids == null || ids.length == 0) return;

        Intent scanIntent = new Intent(ctx, SonicShardLaunchActivity.class)
                .putExtra(EXTRA_MODE, MODE_SCAN)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        PendingIntent scanPi = PendingIntent.getActivity(ctx, 2201, scanIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent histIntent = new Intent(ctx, SonicShardLaunchActivity.class)
                .putExtra(EXTRA_MODE, MODE_HISTORY)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        PendingIntent histPi = PendingIntent.getActivity(ctx, 2202, histIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        for (int id : ids) {
            float[] dp = CyberStyle.resolveWidgetDp(ctx, mgr.getAppWidgetOptions(id), 170f, 175f);
            int W = 540;
            int H = Math.max(470, Math.min(720, Math.round(W * (dp[1] / Math.max(100f, dp[0])))));
            Bitmap bmp = render(ctx, W, H, scanning);

            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_sonic_shard);
            rv.setImageViewBitmap(R.id.img_sonic_shard, bmp);
            rv.setOnClickPendingIntent(R.id.sonic_core_tap, scanPi);
            rv.setOnClickPendingIntent(R.id.sonic_history_tap, histPi);
            rv.setOnClickPendingIntent(R.id.sonic_btn_tap, scanPi);
            mgr.updateAppWidget(id, rv);
        }
    }

    static void recordScanNow(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int cnt = sp.getInt(KEY_SCAN_CNT, 0) + 1;
        sp.edit()
                .putLong(KEY_LAST_SCAN, System.currentTimeMillis())
                .putInt(KEY_SCAN_CNT, cnt)
                .apply();
    }

    static long lastScanMs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_LAST_SCAN, 0L);
    }

    static int scanCount(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_SCAN_CNT, 0);
    }

    /** Launches instant audio song identification (Shazam instant tag -> deep link -> Google Song Search -> Store).
     *  Returns true only if a real audio recognizer launched (not the Play Store fallback). */
    static boolean launchAudioScan(Context ctx) {
        // 1. Official Shazam instant-tagging broadcast/activity action (starts listening immediately)
        if (tryStart(ctx, new Intent(ACT_SHAZAM_TAG).setPackage(PKG_SHAZAM))) return true;
        if (tryStart(ctx, new Intent(ACT_SHAZAM_TAG).setPackage(PKG_SHAZAM_ENCORE))) return true;
        if (tryStart(ctx, new Intent(ACT_SHAZAM_TAG))) return true;

        // 2. Shazam deep link URI
        if (tryStart(ctx, new Intent(Intent.ACTION_VIEW, Uri.parse("shazam://starttagging")).setPackage(PKG_SHAZAM))) return true;
        if (tryStart(ctx, new Intent(Intent.ACTION_VIEW, Uri.parse("shazam://starttagging")))) return true;

        // 3. Direct Shazam launcher activity
        if (tryLaunchPackage(ctx, PKG_SHAZAM)) return true;
        if (tryLaunchPackage(ctx, PKG_SHAZAM_ENCORE)) return true;

        // 4. Fallback: Google Song Search (works out of the box on Android phones without Shazam)
        if (tryStart(ctx, new Intent(ACT_GOOGLE_SONG))) return true;

        // 5. Final fallback: Play Store Shazam listing (not a live scan)
        if (!tryStart(ctx, new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + PKG_SHAZAM)))) {
            tryStart(ctx, new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://play.google.com/store/apps/details?id=" + PKG_SHAZAM)));
        }
        Toast.makeText(ctx, "Install Shazam for 1-tap audio ID", Toast.LENGTH_SHORT).show();
        return false;
    }

    /** Opens the song recognition app library to view previously identified tracks. */
    static void launchHistory(Context ctx) {
        if (tryStart(ctx, new Intent(Intent.ACTION_VIEW, Uri.parse("shazam://library")).setPackage(PKG_SHAZAM))) return;
        if (tryLaunchPackage(ctx, PKG_SHAZAM)) return;
        if (tryLaunchPackage(ctx, PKG_SHAZAM_ENCORE)) return;
        launchAudioScan(ctx);
    }

    private static boolean tryStart(Context ctx, Intent intent) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (intent.resolveActivity(ctx.getPackageManager()) != null) {
                ctx.startActivity(intent);
                return true;
            }
        } catch (Exception ignored) { }
        return false;
    }

    private static boolean tryLaunchPackage(Context ctx, String pkg) {
        try {
            Intent launch = ctx.getPackageManager().getLaunchIntentForPackage(pkg);
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(launch);
                return true;
            }
        } catch (Exception ignored) { }
        return false;
    }

    // =========================================================================
    // BRAND-FREE B3 (2x2) RENDERER — PURE CYBERDECK AUDIO SCANNER
    // =========================================================================
    static Bitmap render(Context ctx) {
        return render(ctx, 540, 560, false);
    }

    static Bitmap render(Context ctx, int W, int H, boolean scanning) {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        // 1. Unified MK.II Full-Bleed Obsidian Glass Frame (respects active palette!)
        CyberStyle.drawHudPanelMk2(c, W, H, 5.5f, 20f);

        // 2. Unified Glowing Cyan Header (matches WX // BURGAS & VITALS // A059)
        String statusTxt = scanning ? "SCANNING" : "SONAR READY";
        int statusCol = scanning ? CyberStyle.CYAN : CyberStyle.GREEN;
        drawSonicHeader(ctx, c, W, statusTxt, statusCol);

        float hdrDivY = 74f;
        float btnH    = Math.max(82f, Math.min(104f, H * 0.178f));
        float btnY1   = H - 24f;
        float btnY0   = btnY1 - btnH;
        float tickerY = btnY0 - 20f;

        // 3. Centered Hero Glowing Acoustic Equalizer Ring (strictly circular, never stretched!)
        float coreTop = hdrDivY + 12f;
        float coreBot = tickerY - 28f;
        float availH  = Math.max(150f, coreBot - coreTop);
        float availW  = W - 76f;
        float cx = W * 0.5f;
        float cy = coreTop + availH * 0.5f;
        float R  = Math.min(availW * 0.455f, availH * 0.465f);

        drawAcousticCoreRing(ctx, c, cx, cy, R, scanning);

        // 4. Subtle 1-Line Last-Scan Monospace Ticker (zero boxy cards)
        drawLastScanTicker(ctx, c, W, tickerY, scanning);

        // 5. Full-Width Asymmetric-Chamfered Glowing ID TRACK Trigger
        drawIdTriggerButton(ctx, c, 28f, btnY0, W - 28f, btnY1, scanning);

        return bmp;
    }

    private static void drawSonicHeader(Context ctx, Canvas c, int W, String statusTxt, int statusCol) {
        float leftEdge = 34f;
        float rightEdge = W - 28f;

        // Quiet top-right structural hazard stripes
        float stripeW = 68f;
        CyberStyle.drawHazardStripes(c, rightEdge - stripeW, 24f, rightEdge, 35f,
                CyberStyle.quietStripeColor(), 6.5f);

        // Sub-right glowing status dot + monospace badge
        Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
        sp.setTypeface(CyberStyle.fontMono(ctx));
        sp.setTextSize(13.5f);
        sp.setLetterSpacing(0.04f);
        sp.setTextAlign(Paint.Align.RIGHT);
        sp.setColor(statusCol);
        c.drawText(statusTxt, rightEdge, 62f, sp);
        float stW = sp.measureText(statusTxt);
        CyberStyle.drawGlowDot(c, rightEdge - stW - 10f, 57f, 3.8f, statusCol, 8f);

        // Left glowing Cyan Rajdhani Bold title
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(CyberStyle.fontBold(ctx));
        tp.setTextSize(26f);
        tp.setLetterSpacing(0.06f);
        CyberStyle.drawNeonText(c, "SONIC // SHARD", leftEdge, 52f, tp,
                CyberStyle.CYAN, CyberStyle.CYAN, 11f, 5f, 130, 165);

        // Clean hairline divider
        Paint div = new Paint();
        div.setColor(0x5550949D);
        c.drawRect(28f, 72f, W - 28f, 73.6f, div);
    }

    private static void drawAcousticCoreRing(Context ctx, Canvas c, float cx, float cy,
                                             float R, boolean scanning) {
        int col = CyberStyle.CYAN;

        // 1. Kiroshi corner optical targeting brackets framing the core
        float b = R * 1.03f;
        float bl = Math.max(14f, R * 0.14f);
        Paint brk = new Paint(Paint.ANTI_ALIAS_FLAG);
        brk.setStyle(Paint.Style.STROKE);
        brk.setStrokeWidth(1.6f);
        brk.setColor(0x7050949D);
        // TL
        c.drawLine(cx - b, cy - b + bl, cx - b, cy - b, brk);
        c.drawLine(cx - b, cy - b, cx - b + bl, cy - b, brk);
        // TR
        c.drawLine(cx + b - bl, cy - b, cx + b, cy - b, brk);
        c.drawLine(cx + b, cy - b, cx + b, cy - b + bl, brk);
        // BL
        c.drawLine(cx - b, cy + b - bl, cx - b, cy + b, brk);
        c.drawLine(cx - b, cy + b, cx - b + bl, cy + b, brk);
        // BR
        c.drawLine(cx + b - bl, cy + b, cx + b, cy + b, brk);
        c.drawLine(cx + b, cy + b, cx + b, cy + b - bl, brk);

        // 2. Ambient radial cyan aura
        Paint aura = new Paint(Paint.ANTI_ALIAS_FLAG);
        aura.setShader(new RadialGradient(cx, cy, R * 1.18f,
                new int[]{scanning ? 0x525EF6FF : 0x305EF6FF, 0x0E5EF6FF, 0x00000000},
                new float[]{0f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, R * 1.18f, aura);

        // 3. Outer dashed precision ring
        Paint dash = new Paint(Paint.ANTI_ALIAS_FLAG);
        dash.setStyle(Paint.Style.STROKE);
        dash.setStrokeWidth(1.4f);
        dash.setColor(0x6650949D);
        dash.setPathEffect(new DashPathEffect(new float[]{5f, 7f}, 0f));
        c.drawCircle(cx, cy, R * 0.97f, dash);

        // 4. 56 glowing radial neon equalizer bars
        int segs = 56;
        float rBase = R * 0.65f;
        Paint barGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        barGlow.setStyle(Paint.Style.STROKE);
        barGlow.setStrokeCap(Paint.Cap.ROUND);
        barGlow.setStrokeWidth(Math.max(3.6f, R * 0.042f));
        barGlow.setColor(scanning ? 0x775EF6FF : 0x445EF6FF);
        barGlow.setMaskFilter(new BlurMaskFilter(scanning ? 8f : 5f, BlurMaskFilter.Blur.NORMAL));

        Paint barCore = new Paint(Paint.ANTI_ALIAS_FLAG);
        barCore.setStyle(Paint.Style.STROKE);
        barCore.setStrokeCap(Paint.Cap.ROUND);
        barCore.setStrokeWidth(Math.max(2.2f, R * 0.026f));

        for (int i = 0; i < segs; i++) {
            double a = (i / (double) segs) * Math.PI * 2.0 - Math.PI * 0.5;
            double s1 = Math.sin(i * 0.52 + (scanning ? 1.7 : 0.6));
            double c1 = Math.cos(i * 1.25 + (scanning ? 0.9 : 0.0));
            float wave = (float) (scanning
                    ? (0.34 + 0.56 * Math.abs(s1 * c1) + 0.14 * s1 * s1)
                    : (0.22 + 0.42 * s1 * s1 + 0.16 * c1));
            float len = R * (0.09f + Math.max(0.04f, wave) * 0.25f);
            float cos = (float) Math.cos(a);
            float sin = (float) Math.sin(a);
            float x0 = cx + cos * rBase;
            float y0 = cy + sin * rBase;
            float x1 = cx + cos * (rBase + len);
            float y1 = cy + sin * (rBase + len);

            c.drawLine(x0, y0, x1, y1, barGlow);
            barCore.setColor((i % 7 == 0) ? 0xFFE8FEFF : col);
            c.drawLine(x0, y0, x1, y1, barCore);
        }

        // 5. Inner deep obsidian core disc + luminous cyan rim
        float rDisc = R * 0.57f;
        Paint disc = new Paint(Paint.ANTI_ALIAS_FLAG);
        disc.setShader(new RadialGradient(cx, cy - rDisc * 0.25f, rDisc * 1.1f,
                new int[]{0xFF102234, 0xFF050911},
                new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, rDisc, disc);

        Paint rimGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        rimGlow.setStyle(Paint.Style.STROKE);
        rimGlow.setStrokeWidth(5.5f);
        rimGlow.setColor(scanning ? 0x995EF6FF : 0x665EF6FF);
        rimGlow.setMaskFilter(new BlurMaskFilter(9f, BlurMaskFilter.Blur.NORMAL));
        c.drawCircle(cx, cy, rDisc, rimGlow);

        Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(2.6f);
        rim.setColor(scanning ? 0xFFE8FEFF : col);
        c.drawCircle(cx, cy, rDisc, rim);

        // 6. Iconic 7-bar glowing acoustic waveform core (brand-free!)
        int bars = 7;
        float bw = R * 0.056f;
        float gap = R * 0.050f;
        float totW = bars * bw + (bars - 1) * gap;
        float wfCenterY = cy - R * 0.12f;

        Paint wfGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        wfGlow.setColor(scanning ? 0x885EF6FF : 0x555EF6FF);
        wfGlow.setMaskFilter(new BlurMaskFilter(7f, BlurMaskFilter.Blur.NORMAL));

        Paint wfCore = new Paint(Paint.ANTI_ALIAS_FLAG);

        for (int i = 0; i < bars; i++) {
            float k = 1f - Math.abs(i - 3) / 3.4f;
            float amp = scanning
                    ? (0.34f + 0.62f * (float) Math.abs(Math.sin(i * 1.15 + 0.8)) * (0.65f + 0.35f * k))
                    : (0.28f + 0.56f * k);
            float bh = R * 0.43f * amp;
            float bx0 = cx - totW * 0.5f + i * (bw + gap);
            RectF rect = new RectF(bx0, wfCenterY - bh * 0.5f, bx0 + bw, wfCenterY + bh * 0.5f);
            float rad = bw * 0.45f;
            c.drawRoundRect(rect, rad, rad, wfGlow);
            wfCore.setColor((i == 3 || scanning) ? 0xFFE8FEFF : col);
            c.drawRoundRect(rect, rad, rad, wfCore);
        }

        // 7. Inner disc label — strictly clamped inside the circle chord with generous padding!
        String innerLbl = scanning ? "LISTENING" : "AUDIO CORE";
        float labelY = cy + R * 0.31f;
        // Chord width at offset dy = 0.31R inside circle of radius 0.57R -> 2 * sqrt(0.57^2 - 0.31^2) * R
        float maxChordW = (float) (2.0 * Math.sqrt(Math.max(0.01, rDisc * rDisc - (R * 0.31f) * (R * 0.31f)))) * 0.78f;

        Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
        lp.setTypeface(CyberStyle.fontMono(ctx));
        lp.setTextAlign(Paint.Align.CENTER);
        lp.setLetterSpacing(0.05f);
        float lSz = Math.max(11f, R * 0.105f);
        lp.setTextSize(lSz);
        while (lp.measureText(innerLbl) > maxChordW && lSz > 9.5f) {
            lSz -= 0.7f;
            lp.setTextSize(lSz);
        }
        lp.setColor(scanning ? 0xFFE8FEFF : 0xFF8BB3C9);
        c.drawText(innerLbl, cx, labelY, lp);
    }

    private static void drawLastScanTicker(Context ctx, Canvas c, int W, float baselineY, boolean scanning) {
        String prefix;
        String value;
        if (scanning) {
            prefix = "LINK // ";
            value = "CAPTURING ACOUSTIC SIGNATURE";
        } else {
            long lastMs = lastScanMs(ctx);
            int cnt = scanCount(ctx);
            if (lastMs > 0L) {
                String timeStr = new SimpleDateFormat("HH:mm · dd MMM", Locale.US)
                        .format(new Date(lastMs)).toUpperCase(Locale.US);
                prefix = "LAST SCAN // ";
                value = timeStr + (cnt > 1 ? (" · #" + cnt) : "");
            } else {
                prefix = "SONAR // ";
                value = "READY · TAP TO IDENTIFY";
            }
        }

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(CyberStyle.fontMono(ctx));
        p.setLetterSpacing(0.03f);
        float maxW = W - 64f;
        float sz = 14f;
        p.setTextSize(sz);
        while (p.measureText(prefix + value) > maxW && sz > 10.5f) {
            sz -= 0.6f;
            p.setTextSize(sz);
        }
        float w1 = p.measureText(prefix);
        float w2 = p.measureText(value);
        float startX = (W - (w1 + w2)) * 0.5f;

        p.setTextAlign(Paint.Align.LEFT);
        p.setColor(0xFF7D97A8);
        c.drawText(prefix, startX, baselineY, p);
        p.setColor(scanning ? CyberStyle.CYAN : CyberStyle.TEXT);
        c.drawText(value, startX + w1, baselineY, p);
    }

    private static void drawIdTriggerButton(Context ctx, Canvas c,
                                            float x0, float y0, float x1, float y1,
                                            boolean scanning) {
        int borderCol = CyberStyle.CYAN;
        float ch = 12f;

        CyberStyle.drawGlassCard(c, x0, y0, x1, y1, ch,
                scanning ? 0xEE113A4D : 0xEE0A1E2E,
                scanning ? 0xEE082433 : 0xEE050A12,
                borderCol, scanning ? 2.8f : 2.2f, true, borderCol);

        // Crisp glowing chamfered corner accents on button (matching Blackwall CTA)
        float bl = Math.min(20f, (y1 - y0) * 0.28f);
        Path tl = new Path();
        tl.moveTo(x0, y0 + ch + bl * 0.5f);
        tl.lineTo(x0, y0 + ch);
        tl.lineTo(x0 + ch, y0);
        tl.lineTo(x0 + ch + bl, y0);
        CyberStyle.drawGlowPath(c, tl, borderCol, 2.8f, 5f, 175);

        Path br = new Path();
        br.moveTo(x1 - ch - bl, y1);
        br.lineTo(x1 - ch, y1);
        br.lineTo(x1, y1 - ch);
        br.lineTo(x1, y1 - ch - bl * 0.5f);
        CyberStyle.drawGlowPath(c, br, borderCol, 2.8f, 5f, 175);

        float cx = (x0 + x1) * 0.5f;
        float cy = (y0 + y1) * 0.5f;

        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(CyberStyle.fontBold(ctx));
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTextSize(scanning ? 24f : 27f);
        tp.setLetterSpacing(0.10f);
        String mainLbl = scanning ? "LISTENING TO AUDIO..." : "ID TRACK  >";
        CyberStyle.drawNeonText(c, mainLbl, cx, cy - 2f, tp,
                scanning ? 0xFFFFFFFF : CyberStyle.CYAN, borderCol, 12f, 5f, 130, 170);

        Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
        sp.setTypeface(CyberStyle.fontMono(ctx));
        sp.setTextAlign(Paint.Align.CENTER);
        sp.setTextSize(13f);
        sp.setLetterSpacing(0.06f);
        sp.setColor(0xFF8EA8BC);
        c.drawText(scanning ? "AUDIO FINGERPRINT // ACTIVE" : "1-TAP AUDIO SCAN", cx, cy + 21f, sp);
    }
}
