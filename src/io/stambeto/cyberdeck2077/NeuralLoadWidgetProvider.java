package io.stambeto.cyberdeck2077;

import android.app.NotificationManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.SizeF;
import android.widget.RemoteViews;
import java.util.ArrayList;
import java.util.List;

/**
 * CYBERPSYCHOSIS // NEURAL LOAD — MK.II Armored Suite (Picture 04):
 * Live screen time radial gauge, segmented load bar, Top 3 neural drains, vs-yesterday delta & 1-click Focus Mode.
 */
public final class NeuralLoadWidgetProvider extends AppWidgetProvider {
    static final String ACTION_FOCUS   = "io.stambeto.cyberdeck2077.NL_LOAD_FOCUS";
    static final String ACTION_REFRESH = "io.stambeto.cyberdeck2077.NL_LOAD_REFRESH";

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
        String act = intent == null ? null : intent.getAction();
        if (act == null) return;

        if (ACTION_FOCUS.equals(act)) {
            QuickTogglesWidgetProvider.toggleFocusDnd(ctx);
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            QuickTogglesWidgetProvider.updateAll(ctx, mgr,
                    mgr.getAppWidgetIds(new ComponentName(ctx, QuickTogglesWidgetProvider.class)));
        } else if (!ACTION_REFRESH.equals(act)
                && !"io.stambeto.cyberdeck2077.REFRESH_ALL".equals(act)
                && !NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED.equals(act)
                && !Intent.ACTION_DATE_CHANGED.equals(act)) {
            return;
        }

        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        updateAll(ctx, mgr, mgr.getAppWidgetIds(new ComponentName(ctx, NeuralLoadWidgetProvider.class)));
    }

    static void updateAll(Context ctx, AppWidgetManager mgr, int[] ids) {
        if (ids == null || ids.length == 0) return;

        NeuralLoadStats.Snapshot snap = NeuralLoadStats.collect(ctx);
        boolean focusOn = QuickTogglesWidgetProvider.isFocusDndOn(ctx);

        Intent cfgIntent = new Intent(ctx, WidgetDetailActivity.class)
                .putExtra(WidgetDetailActivity.EXTRA_WIDGET_ID, "neuralload")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent cfgPi = PendingIntent.getActivity(ctx, 3501, cfgIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent usagePerm = new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS);
        PendingIntent permPi = PendingIntent.getActivity(ctx, 3502, usagePerm,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent refreshIntent = new Intent(ctx, NeuralLoadWidgetProvider.class).setAction(ACTION_REFRESH);
        PendingIntent refreshPi = PendingIntent.getBroadcast(ctx, 3503, refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        PendingIntent focusPi;
        if (QuickTogglesWidgetProvider.hasDndPolicyAccess(ctx)) {
            Intent fi = new Intent(ctx, NeuralLoadWidgetProvider.class).setAction(ACTION_FOCUS);
            focusPi = PendingIntent.getBroadcast(ctx, 3504, fi,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        } else {
            Intent bi = new Intent(ctx, QuickToggleBridgeActivity.class)
                    .putExtra(QuickToggleBridgeActivity.EXTRA_TARGET, QuickToggleBridgeActivity.TARGET_FOCUS);
            bi.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
            focusPi = PendingIntent.getActivity(ctx, 3504, bi,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        }

        for (int id : ids) {
            float[] dp = resolveWidgetDp(ctx, mgr.getAppWidgetOptions(id));
            int outW = 1000;
            int outH = Math.max(390, Math.min(760, Math.round(outW * (dp[1] / Math.max(120f, dp[0])))));
            Bitmap bmp = render(ctx, outW, outH, snap, focusOn);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_neuralload);
            rv.setImageViewBitmap(R.id.img_neuralload, bmp);
            rv.setOnClickPendingIntent(R.id.nl_load_header_tap, cfgPi);
            rv.setOnClickPendingIntent(R.id.nl_load_body_tap, snap.hasPermission ? refreshPi : permPi);
            rv.setOnClickPendingIntent(R.id.nl_load_focus_tap, focusPi);
            mgr.updateAppWidget(id, rv);
        }
    }

    private static float[] resolveWidgetDp(Context ctx, Bundle opts) {
        boolean landscape = ctx.getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        float wDp = 350f, hDp = 165f;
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
                    if (chosen.getWidth() > 80f && chosen.getHeight() > 50f) {
                        return new float[]{chosen.getWidth(), chosen.getHeight()};
                    }
                }
            }
            int minW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
            int maxW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0);
            int minH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0);
            int maxH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
            if (landscape) {
                if (maxW > 80) wDp = maxW;
                if (minH > 50) hDp = minH;
            } else {
                if (minW > 80) wDp = minW;
                if (maxH > 50) hDp = maxH;
            }
        }
        return new float[]{wDp, hDp};
    }

    // =========================================================================
    // PICTURE 04: CYBERPSYCHOSIS // NEURAL LOAD — MK.II ARMORED HUD
    // =========================================================================
    private static Bitmap render(Context ctx, int w, int h,
                                 NeuralLoadStats.Snapshot snap, boolean focusOn) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        boolean compact = h < 440;

        // 1. MK.II Armored Obsidian Chassis (tight 6px pad so glow stays crisp without wasting space)
        CyberStyle.drawHudPanelMk2(c, w, h, 6f, compact ? 18f : 22f);

        float ratio = snap.limitMs > 0 ? ((float) snap.todayTotalMs / (float) snap.limitMs) : 0f;
        boolean overLimit = snap.hasPermission && snap.todayTotalMs > snap.limitMs;
        boolean medRisk   = snap.hasPermission && !overLimit && ratio >= 0.72f;

        String riskLabel;
        String loadWord;
        int riskCol;
        if (!snap.hasPermission) {
            riskLabel = "ACCESS REQ";
            loadWord  = "LOCKED";
            riskCol   = CyberStyle.RED;
        } else if (overLimit) {
            riskLabel = "RISK: HIGH";
            loadWord  = "HIGH";
            riskCol   = CyberStyle.RED;
        } else if (medRisk) {
            riskLabel = "RISK: MED";
            loadWord  = "MED";
            riskCol   = CyberStyle.TEXT;
        } else {
            riskLabel = "RISK: LOW";
            loadWord  = "LOW";
            riskCol   = CyberStyle.CYAN;
        }

        // 2. MK.II Header: [SYS // NEURAL_MONITOR] micro-tag + CYBERPSYCHOSIS // NEURAL LOAD + hazard + RISK
        Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG);
        float microY = compact ? 29f : 33f;
        hp.setTypeface(CyberStyle.fontMedium(ctx));
        hp.setTextSize(13f);
        hp.setLetterSpacing(0.08f);
        hp.setColor(0xFF7D90A8);
        c.drawText("[SYS // NEURAL_MONITOR]", 30f, microY, hp);

        float hdrBase = compact ? 55f : 61f;
        float hdrDiv  = compact ? 67f : 74f;
        drawMk2Header(ctx, c, w, hdrBase, hdrDiv, "CYBERPSYCHOSIS // NEURAL LOAD", riskLabel, riskCol);

        float bodyTop = hdrDiv + 10f;
        float bodyBot = h - (compact ? 36f : 42f);
        float bodyH   = Math.max(240f, bodyBot - bodyTop);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        // Column X bounds
        float c1x0 = 30f, c1x1 = 334f, c1w = c1x1 - c1x0;
        float c2x0 = 356f, c2x1 = 700f;
        float c3x0 = 722f, c3x1 = w - 30f, c3cx = (c3x0 + c3x1) * 0.5f;

        // =====================================================================
        // COLUMN 1: RADIAL MULTI-RING GAUGE + NEURAL LOAD BAR + REMAINING PILL
        // =====================================================================
        float pillH  = Math.min(60f, Math.max(46f, bodyH * 0.165f));
        float pillY0 = bodyBot - pillH;
        float barH   = compact ? 12f : 14f;
        float barY0  = pillY0 - (compact ? 22f : 26f);
        float barLblY = barY0 - 9f;

        float gaugeTop = bodyTop + 4f;
        float gaugeBot = barLblY - 18f;
        float gaugeAvailH = Math.max(120f, gaugeBot - gaugeTop);
        float gaugeR = Math.min(92f, Math.min(c1w * 0.37f, gaugeAvailH * 0.43f));
        float gcx = (c1x0 + c1x1) * 0.5f;
        float gcy = (gaugeTop + gaugeBot) * 0.5f;

        int gaugeAccent = (!snap.hasPermission || overLimit) ? CyberStyle.RED : CyberStyle.CYAN;
        float gaugeFrac = !snap.hasPermission ? 0f : Math.min(1f, ratio);
        drawNeuralRadialGauge(c, gcx, gcy, gaugeR, gaugeFrac, gaugeAccent, overLimit);

        // Center text inside radial gauge
        int limH = NeuralLoadStats.dailyLimitHours(ctx);
        String heroText = snap.hasPermission ? NeuralLoadStats.formatDuration(snap.todayTotalMs) : "--m";
        String subText  = snap.hasPermission ? ("OF " + limH + "H LIMIT") : "ACCESS REQ";

        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(CyberStyle.fontBold(ctx));
        float rCore = Math.max(38f, gaugeR - 20f);
        float heroSz = heroText.length() >= 6 ? Math.min(38f, rCore * 0.56f) : Math.min(50f, rCore * 0.72f);
        p.setTextSize(heroSz);
        while (p.measureText(heroText) > rCore * 1.66f && heroSz > 24f) {
            heroSz -= 2f;
            p.setTextSize(heroSz);
        }
        int heroCol = overLimit ? CyberStyle.RED : CyberStyle.CYAN;
        CyberStyle.drawNeonText(c, heroText, gcx, gcy + heroSz * 0.22f, p,
                heroCol, heroCol, 16f, 7f, 135, 165);

        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(Math.max(13f, Math.min(16.5f, rCore * 0.23f)));
        p.setLetterSpacing(0.06f);
        p.setColor(0xFFA9B4C8);
        c.drawText(subText, gcx, gcy + heroSz * 0.22f + 22f, p);

        // "NEURAL LOAD: LOW/MED/HIGH" centered above segmented bar
        p.setTextAlign(Paint.Align.LEFT);
        p.setTypeface(CyberStyle.fontSemiBold(ctx));
        p.setTextSize(16.5f);
        p.setLetterSpacing(0.06f);
        String prefix = "NEURAL LOAD: ";
        float prefW = p.measureText(prefix);
        Paint wp = new Paint(p);
        wp.setTypeface(CyberStyle.fontBold(ctx));
        wp.setColor(riskCol);
        float wordW = wp.measureText(loadWord);
        float lblX0 = gcx - (prefW + wordW) * 0.5f;
        p.setColor(0xFFA9B4C8);
        c.drawText(prefix, lblX0, barLblY, p);
        CyberStyle.drawNeonText(c, loadWord, lblX0 + prefW, barLblY, wp, riskCol, riskCol, 8f, 3.5f, 115, 145);

        // Recessed cyan-bordered segmented load bar (cyan safe segments + crimson danger tail)
        drawMk2LoadBar(c, c1x0, barY0, c1w, barH, 16, gaugeFrac, overLimit);

        // Bottom chamfered status pill ("5h 36m LEFT" / "OVER BY ..." / "GRANT ACCESS >")
        if (!snap.hasPermission) {
            drawMk2StatusPill(ctx, c, c1x0, pillY0, c1x1, bodyBot, "GRANT ACCESS >", CyberStyle.RED, true);
        } else if (overLimit) {
            long overMs = snap.todayTotalMs - snap.limitMs;
            drawMk2StatusPill(ctx, c, c1x0, pillY0, c1x1, bodyBot,
                    "OVER BY " + NeuralLoadStats.formatDuration(overMs), CyberStyle.RED, true);
        } else {
            long leftMs = Math.max(0L, snap.limitMs - snap.todayTotalMs);
            drawMk2StatusPill(ctx, c, c1x0, pillY0, c1x1, bodyBot,
                    NeuralLoadStats.formatDuration(leftMs) + " LEFT", CyberStyle.CYAN, false);
        }

        // Subtle column divider 1 -> 2
        Paint vdiv = new Paint();
        vdiv.setColor(0x443B5778);
        c.drawRect(344f, bodyTop + 4f, 346f, bodyBot - 2f, vdiv);

        // =====================================================================
        // COLUMN 2: | TOP // NEURAL DRAINS + MINI EQUALIZER + TOP 3 APPS
        // =====================================================================
        Paint accentBar = new Paint(Paint.ANTI_ALIAS_FLAG);
        accentBar.setColor(CyberStyle.CYAN);
        c.drawRect(c2x0, bodyTop + 4f, c2x0 + 4.5f, bodyTop + 26f, accentBar);

        p.setTextAlign(Paint.Align.LEFT);
        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(21f);
        p.setLetterSpacing(0.07f);
        CyberStyle.drawNeonText(c, "TOP // NEURAL DRAINS", c2x0 + 13f, bodyTop + 23f, p,
                CyberStyle.CYAN, CyberStyle.CYAN, 10f, 4.5f, 120, 150);

        // Mini decorative equalizer bars on right of column 2 header
        drawMiniEqualizer(c, c2x1 - 56f, bodyTop + 6f, 54f, 18f);

        Paint uLine = new Paint();
        uLine.setColor(0x553A5778);
        c.drawRect(c2x0, bodyTop + 34f, c2x1, bodyTop + 36f, uLine);

        // Subtle corner framing brackets around the 3-app list
        float rowsTop = bodyTop + 44f;
        float rowsBot = bodyBot - 2f;
        drawSubtleCorners(c, c2x0 - 2f, rowsTop - 2f, c2x1 + 2f, rowsBot + 2f, 10f);

        List<NeuralLoadStats.AppUsage> apps = snap.topApps;
        float rowSlotH = (rowsBot - rowsTop) / 3f;
        long maxAppMs = (apps != null && !apps.isEmpty()) ? Math.max(1L, apps.get(0).durationMs) : 1L;

        if (!snap.hasPermission) {
            p.setTypeface(CyberStyle.fontMedium(ctx));
            p.setTextSize(19.5f);
            p.setLetterSpacing(0.04f);
            p.setColor(0xFFA9B4C8);
            c.drawText("TAP WIDGET TO ENABLE", c2x0 + 12f, rowsTop + 62f, p);
            c.drawText("ANDROID USAGE ACCESS", c2x0 + 12f, rowsTop + 90f, p);
        } else if (apps == null || apps.isEmpty()) {
            p.setTypeface(CyberStyle.fontMedium(ctx));
            p.setTextSize(19.5f);
            p.setLetterSpacing(0.04f);
            p.setColor(0xFFA9B4C8);
            c.drawText("NO APP ACTIVITY TODAY", c2x0 + 12f, rowsTop + 66f, p);
        } else {
            for (int i = 0; i < Math.min(3, apps.size()); i++) {
                NeuralLoadStats.AppUsage au = apps.get(i);
                float ry0 = rowsTop + i * rowSlotH;
                drawTopAppRowMk2(ctx, c, c2x0 + 4f, ry0, c2x1 - 4f, ry0 + rowSlotH, au, maxAppMs);
                if (i < 2) {
                    Paint rowSep = new Paint();
                    rowSep.setColor(0x333B5778);
                    c.drawRect(c2x0 + 6f, ry0 + rowSlotH - 1f, c2x1 - 6f, ry0 + rowSlotH + 0.5f, rowSep);
                }
            }
        }

        // Subtle column divider 2 -> 3
        c.drawRect(710f, bodyTop + 4f, 712f, bodyBot - 2f, vdiv);

        // =====================================================================
        // COLUMN 3: VS YESTERDAY + BOLD DELTA + DUAL-GLOW FOCUS MODE > BUTTON
        // =====================================================================
        p.setTextAlign(Paint.Align.LEFT);
        p.setTypeface(CyberStyle.fontSemiBold(ctx));
        p.setTextSize(20f);
        p.setLetterSpacing(0.07f);
        p.setColor(0xFFB5C4D8);
        c.drawText("VS YESTERDAY", c3x0, bodyTop + 23f, p);
        c.drawRect(c3x0, bodyTop + 34f, c3x1, bodyTop + 36f, uLine);

        float btnH  = Math.min(72f, Math.max(56f, bodyH * 0.20f));
        float btnY0 = bodyBot - btnH;
        float deltaMidY = (bodyTop + 36f + btnY0) * 0.5f;

        if (!snap.hasPermission || snap.vsYesterdayPct == Integer.MIN_VALUE) {
            p.setTextAlign(Paint.Align.CENTER);
            p.setTypeface(CyberStyle.fontBold(ctx));
            p.setTextSize(46f);
            p.setColor(0xFF7D90A8);
            c.drawText("--%", c3cx, deltaMidY + 6f, p);
            p.setTypeface(CyberStyle.fontMedium(ctx));
            p.setTextSize(17f);
            p.setLetterSpacing(0.06f);
            c.drawText(snap.hasPermission ? "BASELINE SYNC" : "LOCKED", c3cx, deltaMidY + 38f, p);
        } else {
            int pct = snap.vsYesterdayPct;
            boolean up = pct > 0;
            boolean down = pct < 0;
            int col = up ? CyberStyle.RED : (down ? CyberStyle.CYAN : CyberStyle.TEXT);
            String numStr = (up ? "+" : "") + pct + "%";

            p.setTextAlign(Paint.Align.LEFT);
            p.setTypeface(CyberStyle.fontBold(ctx));
            float sz = numStr.length() >= 5 ? 46f : 54f;
            p.setTextSize(sz);
            float triW = (up || down) ? 28f : 0f;
            float triGap = (up || down) ? 12f : 0f;
            while (triW + triGap + p.measureText(numStr) > (c3x1 - c3x0 - 8f) && sz > 32f) {
                sz -= 2f;
                p.setTextSize(sz);
            }
            float numW = p.measureText(numStr);
            float groupW = triW + triGap + numW;
            float gx0 = c3cx - groupW * 0.5f;
            float baseY = deltaMidY + 8f;

            // Draw bold glowing triangle icon
            if (up || down) {
                float tcx = gx0 + triW * 0.5f;
                float tcy = baseY - sz * 0.34f;
                float th = sz * 0.29f;
                Path tri = new Path();
                if (up) {
                    tri.moveTo(tcx, tcy - th);
                    tri.lineTo(tcx + triW * 0.5f, tcy + th);
                    tri.lineTo(tcx - triW * 0.5f, tcy + th);
                } else {
                    tri.moveTo(tcx - triW * 0.5f, tcy - th);
                    tri.lineTo(tcx + triW * 0.5f, tcy - th);
                    tri.lineTo(tcx, tcy + th);
                }
                tri.close();
                Paint tg = new Paint(Paint.ANTI_ALIAS_FLAG);
                tg.setColor((col & 0x00FFFFFF) | 0x77000000);
                tg.setMaskFilter(new BlurMaskFilter(7f, BlurMaskFilter.Blur.NORMAL));
                c.drawPath(tri, tg);
                Paint tf = new Paint(Paint.ANTI_ALIAS_FLAG);
                tf.setColor(col);
                c.drawPath(tri, tf);
            }

            // Draw dual-pass glowing percentage number
            CyberStyle.drawNeonText(c, numStr, gx0 + triW + triGap, baseY, p,
                    col, col, 16f, 7f, 140, 175);

            p.setTextAlign(Paint.Align.CENTER);
            p.setTypeface(CyberStyle.fontMedium(ctx));
            p.setTextSize(17.5f);
            p.setLetterSpacing(0.06f);
            p.setColor(0xFFA9B4C8);
            c.drawText(up ? "HIGHER LOAD" : (down ? "LOWER LOAD" : "SAME PACE"), c3cx, baseY + 34f, p);
        }

        // Signature MK.II Dual-Glow FOCUS MODE > button
        drawFocusButtonMk2(ctx, c, c3x0, btnY0, c3x1, bodyBot, focusOn);

        // =====================================================================
        // FOOTER STRIP
        // =====================================================================
        float footY = h - (compact ? 17f : 20f);
        Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);
        fp.setTypeface(CyberStyle.fontMedium(ctx));
        fp.setTextSize(13f);
        fp.setLetterSpacing(0.06f);
        fp.setColor(0xFF7D90A8);
        c.drawText("NEURAL TELEMETRY // BUFF_BUFFER v2.07", 30f, footY, fp);

        float rightEnd = w - 30f;
        float hStripeW = 54f;
        CyberStyle.drawHazardStripes(c, rightEnd - hStripeW, footY - 10f, rightEnd, footY - 1f, CyberStyle.RED, 5.5f);
        fp.setTextAlign(Paint.Align.RIGHT);
        c.drawText("TAP FOR DETAILED NEURAL DIAGNOSTICS", rightEnd - hStripeW - 10f, footY, fp);

        return bmp;
    }

    private static void drawMk2Header(Context ctx, Canvas c, int w, float baselineY, float dividerY,
                                      String title, String statusText, int statusCol) {
        Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG);
        hp.setTypeface(CyberStyle.fontBold(ctx));
        hp.setLetterSpacing(0.07f);

        float rightCursor = w - 30f;
        float midY = baselineY - 8f;

        // Right status label
        hp.setTextAlign(Paint.Align.RIGHT);
        hp.setTextSize(22f);
        CyberStyle.drawNeonText(c, statusText, rightCursor, baselineY, hp,
                statusCol, statusCol, 9f, 4f, 115, 145);
        rightCursor -= hp.measureText(statusText) + 14f;

        // Glowing status dot
        CyberStyle.drawGlowDot(c, rightCursor - 5.5f, midY, 5.5f, statusCol, 11f);
        rightCursor -= 25f;

        // Crimson hazard stripes
        float stripeW = 96f;
        CyberStyle.drawHazardStripes(c, rightCursor - stripeW, midY - 6f, rightCursor, midY + 6f, CyberStyle.RED, 8.5f);
        rightCursor -= (stripeW + 18f);

        // Left glowing cyan title
        hp.setTextAlign(Paint.Align.LEFT);
        hp.setTextSize(25f);
        float maxW = Math.max(120f, rightCursor - 30f);
        String out = clip(title, hp, maxW);
        CyberStyle.drawNeonText(c, out, 30f, baselineY, hp,
                CyberStyle.CYAN, CyberStyle.CYAN, 11f, 5f, 130, 165);

        // Crisp header divider with cyan highlight
        Paint div = new Paint();
        div.setColor(0x6600E5FF);
        c.drawRect(28f, dividerY, w - 28f, dividerY + 1.8f, div);
    }

    /** Picture 04 signature circular radial gauge: targeting brackets, cyan progress arc + crimson high-risk zone + inner tick ring. */
    private static void drawNeuralRadialGauge(Canvas c, float cx, float cy, float r,
                                              float frac, int accentCol, boolean overLimit) {
        // 1. Corner targeting brackets
        float bx = r + 16f, by = r + 10f, bl = Math.max(10f, r * 0.16f);
        Paint brk = new Paint(Paint.ANTI_ALIAS_FLAG);
        brk.setStyle(Paint.Style.STROKE);
        brk.setStrokeWidth(1.6f);
        brk.setColor(0x664F6C8C);
        c.drawLine(cx - bx, cy - by + bl, cx - bx, cy - by, brk); c.drawLine(cx - bx, cy - by, cx - bx + bl, cy - by, brk);
        c.drawLine(cx + bx - bl, cy - by, cx + bx, cy - by, brk); c.drawLine(cx + bx, cy - by, cx + bx, cy - by + bl, brk);
        c.drawLine(cx - bx, cy + by - bl, cx - bx, cy + by, brk); c.drawLine(cx - bx, cy + by, cx - bx + bl, cy + by, brk);
        c.drawLine(cx + bx - bl, cy + by, cx + bx, cy + by, brk); c.drawLine(cx + bx, cy + by, cx + bx, cy + by - bl, brk);

        // 2. Ambient radial glow
        Paint amb = new Paint(Paint.ANTI_ALIAS_FLAG);
        amb.setShader(new RadialGradient(cx, cy, r + 14f,
                new int[]{(accentCol & 0x00FFFFFF) | 0x26000000, 0x00000000},
                new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r + 14f, amb);

        // 3. Outer thin metallic housing ring
        Paint outerBezel = new Paint(Paint.ANTI_ALIAS_FLAG);
        outerBezel.setStyle(Paint.Style.STROKE);
        outerBezel.setStrokeWidth(2.2f);
        outerBezel.setColor(0x99385575);
        c.drawCircle(cx, cy, r + 6f, outerBezel);

        // 4. Main dark circular track
        RectF ringOval = new RectF(cx - r, cy - r, cx + r, cy + r);
        Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
        track.setStyle(Paint.Style.STROKE);
        track.setStrokeWidth(10f);
        track.setColor(0xFF1A2A40);
        c.drawCircle(cx, cy, r, track);

        // 5. High-load crimson warning zone arc in upper-right quadrant (-90 to -20 deg, like Picture 04)
        Paint dangerGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        dangerGlow.setStyle(Paint.Style.STROKE);
        dangerGlow.setStrokeWidth(13f);
        dangerGlow.setStrokeCap(Paint.Cap.BUTT);
        dangerGlow.setColor(overLimit ? 0xBBFF2D55 : 0x66FF2D55);
        dangerGlow.setMaskFilter(new BlurMaskFilter(7f, BlurMaskFilter.Blur.NORMAL));
        c.drawArc(ringOval, -90f, 68f, false, dangerGlow);

        Paint dangerArc = new Paint(Paint.ANTI_ALIAS_FLAG);
        dangerArc.setStyle(Paint.Style.STROKE);
        dangerArc.setStrokeWidth(9.5f);
        dangerArc.setStrokeCap(Paint.Cap.BUTT);
        dangerArc.setColor(overLimit ? CyberStyle.RED : 0xDDFF2D55);
        c.drawArc(ringOval, -90f, 68f, false, dangerArc);

        // 6. Active glowing cyan (or crimson if over limit) progress arc sweeping smoothly from left-bottom / top
        // Keep a crisp minimum visible arc when usage > 0 so the ring reads immediately as active telemetry
        float safeFrac = Math.max(0f, Math.min(1f, frac));
        float sweep = safeFrac > 0.005f ? Math.max(46f, 290f * safeFrac) : 24f;
        float startAngle = 135f;
        int arcCol = overLimit ? CyberStyle.RED : CyberStyle.CYAN;

        Paint activeGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        activeGlow.setStyle(Paint.Style.STROKE);
        activeGlow.setStrokeWidth(15f);
        activeGlow.setStrokeCap(Paint.Cap.BUTT);
        activeGlow.setColor((arcCol & 0x00FFFFFF) | 0x77000000);
        activeGlow.setMaskFilter(new BlurMaskFilter(9f, BlurMaskFilter.Blur.NORMAL));
        c.drawArc(ringOval, startAngle, sweep, false, activeGlow);

        Paint activeArc = new Paint(Paint.ANTI_ALIAS_FLAG);
        activeArc.setStyle(Paint.Style.STROKE);
        activeArc.setStrokeWidth(10f);
        activeArc.setStrokeCap(Paint.Cap.BUTT);
        activeArc.setColor(arcCol);
        c.drawArc(ringOval, startAngle, sweep, false, activeArc);

        // 7. Inner dark disc + fine radial precision tick marks inside the ring (cyan on left, crimson on right)
        float rInner = r - 11f;
        Paint disc = new Paint(Paint.ANTI_ALIAS_FLAG);
        disc.setColor(0xEE070D19);
        c.drawCircle(cx, cy, rInner, disc);

        Paint tick = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int i = 0; i < 40; i++) {
            double deg = -90.0 + (360.0 * i / 40.0);
            double rad = Math.toRadians(deg);
            boolean major = (i % 5 == 0);
            float tOut = rInner - 2f;
            float tIn  = rInner - (major ? 12f : 7f);
            boolean redZone = (i < 16); // right half crimson ticks like Picture 04
            tick.setStrokeWidth(major ? 2.2f : 1.3f);
            tick.setColor(redZone ? (major ? 0xDDFF2D55 : 0x66FF2D55) : (major ? 0xDD00E5FF : 0x6600E5FF));
            c.drawLine(cx + (float) Math.cos(rad) * tIn, cy + (float) Math.sin(rad) * tIn,
                    cx + (float) Math.cos(rad) * tOut, cy + (float) Math.sin(rad) * tOut, tick);
        }

        // Inner thin ring border
        Paint innerRing = new Paint(Paint.ANTI_ALIAS_FLAG);
        innerRing.setStyle(Paint.Style.STROKE);
        innerRing.setStrokeWidth(1.5f);
        innerRing.setColor(0x5500E5FF);
        c.drawCircle(cx, cy, rInner, innerRing);
    }

    /** Segmented horizontal load bar inside a sleek recessed cyan-framed tray. */
    private static void drawMk2LoadBar(Canvas c, float x0, float y0, float w, float h,
                                       int segs, float frac, boolean overLimit) {
        // Outer recessed tray
        RectF tray = new RectF(x0, y0 - 3f, x0 + w, y0 + h + 3f);
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(0xDD070E1A);
        c.drawRoundRect(tray, 3f, 3f, tp);
        tp.setStyle(Paint.Style.STROKE);
        tp.setStrokeWidth(1.4f);
        tp.setColor(0x7700E5FF);
        c.drawRoundRect(tray, 3f, 3f, tp);

        float padX = 4f;
        float gap = 3.2f;
        float sw = (w - padX * 2f - gap * (segs - 1)) / segs;
        int filled = Math.max(frac > 0.005f ? 1 : 0, Math.round(Math.max(0f, Math.min(1f, frac)) * segs));

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setMaskFilter(new BlurMaskFilter(5f, BlurMaskFilter.Blur.NORMAL));

        for (int i = 0; i < segs; i++) {
            float sx = x0 + padX + i * (sw + gap);
            boolean isOn = i < filled;
            boolean tailRed = (i >= segs - 4);
            if (isOn) {
                int col = (overLimit || tailRed) ? CyberStyle.RED : CyberStyle.CYAN;
                glow.setColor((col & 0x00FFFFFF) | 0x66000000);
                c.drawRoundRect(sx, y0, sx + sw, y0 + h, 1.8f, 1.8f, glow);
                p.setColor(col);
            } else {
                // Subtle red indicator segments at the far right danger threshold even when low, matching Picture 04
                p.setColor((i == segs - 4 || i == segs - 3) ? 0x99FF2D55 : 0xFF1D2D44);
            }
            c.drawRoundRect(sx, y0, sx + sw, y0 + h, 1.8f, 1.8f, p);
        }
    }

    /** MK.II Chamfered bottom status pill ("5h 36m LEFT" or "OVER BY ..."). */
    private static void drawMk2StatusPill(Context ctx, Canvas c,
                                          float x0, float y0, float x1, float y1,
                                          String label, int accent, boolean warningIcon) {
        CyberStyle.drawMk2Button(c, x0, y0, x1, y1, 12f, true, accent);

        float cy = (y0 + y1) * 0.5f;
        float textCenterX = (x0 + x1) * 0.5f;
        if (warningIcon) {
            float tx = x0 + 28f;
            Path tri = new Path();
            tri.moveTo(tx, cy - 11f);
            tri.lineTo(tx + 12f, cy + 10f);
            tri.lineTo(tx - 12f, cy + 10f);
            tri.close();
            Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
            tp.setStyle(Paint.Style.STROKE);
            tp.setStrokeWidth(2.4f);
            tp.setColor(accent);
            c.drawPath(tri, tp);
            tp.setStyle(Paint.Style.FILL);
            c.drawRect(tx - 1.4f, cy - 4f, tx + 1.4f, cy + 2.5f, tp);
            c.drawCircle(tx, cy + 6.5f, 1.7f, tp);
            textCenterX += 12f;
        }

        Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
        lp.setTextAlign(Paint.Align.CENTER);
        lp.setTypeface(CyberStyle.fontBold(ctx));
        float sz = 25f;
        lp.setTextSize(sz);
        lp.setLetterSpacing(0.05f);
        float maxW = (x1 - x0) - (warningIcon ? 58f : 26f);
        while (lp.measureText(label) > maxW && sz > 17f) {
            sz -= 1f;
            lp.setTextSize(sz);
        }
        CyberStyle.drawNeonText(c, label, textCenterX, cy + 8.5f, lp,
                warningIcon ? CyberStyle.TEXT : accent, accent, 11f, 5f, 125, 155);
    }

    /** Top 3 neural drain row with chamfered cyan icon bay and 5-block segmented glowing cyan bar. */
    private static void drawTopAppRowMk2(Context ctx, Canvas c,
                                         float x0, float y0, float x1, float y1,
                                         NeuralLoadStats.AppUsage au, long maxMs) {
        float rowH = y1 - y0;
        float iconSz = Math.min(58f, Math.max(40f, rowH - 22f));
        float iy0 = y0 + (rowH - iconSz) * 0.5f;
        RectF iconBox = new RectF(x0, iy0, x0 + iconSz, iy0 + iconSz);

        // Chamfered dark-glass icon bay with cyan glow border
        Path boxP = CyberStyle.chamferPath(iconBox.left, iconBox.top, iconBox.right, iconBox.bottom, 8f);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setShader(new LinearGradient(iconBox.left, iconBox.top, iconBox.left, iconBox.bottom,
                0xEE0D1A2D, 0xEE060C16, Shader.TileMode.CLAMP));
        c.drawPath(boxP, bg);
        CyberStyle.drawGlowPath(c, boxP, 0xBB00E5FF, 1.8f, 4f, 110);

        drawTintedAppIcon(ctx, c, iconBox, au.pkg);

        // App name + duration
        float tx0 = iconBox.right + 14f;
        float tx1 = x1;
        String dur = NeuralLoadStats.formatDuration(au.durationMs);

        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(CyberStyle.fontSemiBold(ctx));
        tp.setTextSize(21f);
        tp.setLetterSpacing(0.04f);
        tp.setTextAlign(Paint.Align.RIGHT);
        float durW = tp.measureText(dur);
        float textY = iy0 + iconSz * 0.42f;
        CyberStyle.drawNeonText(c, dur, tx1, textY, tp, CyberStyle.CYAN, CyberStyle.CYAN, 8f, 3.5f, 110, 140);

        tp.setTextAlign(Paint.Align.LEFT);
        CyberStyle.drawNeonText(c, clip(au.label, tp, Math.max(40f, (tx1 - tx0) - durW - 10f)),
                tx0, textY, tp, CyberStyle.TEXT, CyberStyle.CYAN, 7f, 0f, 80, 0);

        // 5-block segmented glowing cyan bar (with proportional fill across blocks, matching Picture 04)
        float barY = iy0 + iconSz * 0.65f;
        float barH = 12f;
        float barW = tx1 - tx0;
        float frac = Math.max(0.10f, Math.min(1f, (float) au.durationMs / (float) maxMs));
        drawSegmentedDrainBar(c, tx0, barY, barW, barH, 5, frac);
    }

    private static void drawSegmentedDrainBar(Canvas c, float x0, float y0, float w, float h, int blocks, float frac) {
        // Dark base track
        Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
        track.setColor(0xFF1A2A40);
        c.drawRoundRect(x0, y0, x0 + w, y0 + h, 3f, 3f, track);

        float gap = 5f;
        float bw = (w - gap * (blocks - 1)) / blocks;
        float activeBlocks = frac * blocks;

        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setColor(0x6600E5FF);
        glow.setMaskFilter(new BlurMaskFilter(6f, BlurMaskFilter.Blur.NORMAL));
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(CyberStyle.CYAN);

        for (int i = 0; i < blocks; i++) {
            float fillAmt = Math.max(0f, Math.min(1f, activeBlocks - i));
            if (fillAmt <= 0.02f) break;
            float bx = x0 + i * (bw + gap);
            float fw = Math.max(6f, bw * fillAmt);
            c.drawRoundRect(bx, y0, bx + fw, y0 + h, 3f, 3f, glow);
            c.drawRoundRect(bx, y0, bx + fw, y0 + h, 3f, 3f, fill);
        }
    }

    /** Signature Picture 04 Dual-Glow MK.II FOCUS MODE > button (Cyan + Neon Crimson armored framing). */
    private static void drawFocusButtonMk2(Context ctx, Canvas c,
                                           float x0, float y0, float x1, float y1, boolean focusOn) {
        float ch = 12f;
        Path inner = CyberStyle.chamferPath(x0 + 4f, y0 + 4f, x1 - 4f, y1 - 4f, ch - 2f);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setShader(new LinearGradient(x0, y0, x0, y1,
                focusOn ? 0xEE2B0E1D : 0xEE0D2234,
                focusOn ? 0xEE14060D : 0xEE06101B,
                Shader.TileMode.CLAMP));
        c.drawPath(inner, bg);

        int mainCol = focusOn ? CyberStyle.RED : CyberStyle.CYAN;
        CyberStyle.drawGlowPath(c, inner, mainCol, 2.4f, 6f, 155);

        // Outer crimson armored bracket rails (TL + BR) matching Picture 04's iconic double-framed button
        int outerCol = focusOn ? CyberStyle.CYAN : CyberStyle.RED;
        float bl = Math.min(34f, (x1 - x0) * 0.24f);
        Path tl = new Path();
        tl.moveTo(x0, y0 + ch + 14f);
        tl.lineTo(x0, y0 + ch);
        tl.lineTo(x0 + ch, y0);
        tl.lineTo(x0 + ch + bl, y0);
        CyberStyle.drawGlowPath(c, tl, outerCol, 3.0f, 6f, 170);

        Path br = new Path();
        br.moveTo(x1 - ch - bl, y1);
        br.lineTo(x1 - ch, y1);
        br.lineTo(x1, y1 - ch);
        br.lineTo(x1, y1 - ch - 14f);
        CyberStyle.drawGlowPath(c, br, outerCol, 3.0f, 6f, 170);

        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTypeface(CyberStyle.fontBold(ctx));
        float sz = 23f;
        tp.setTextSize(sz);
        tp.setLetterSpacing(0.06f);
        String label = focusOn ? "FOCUS // ON" : "FOCUS MODE >";
        while (tp.measureText(label) > (x1 - x0 - 24f) && sz > 16f) {
            sz -= 1f;
            tp.setTextSize(sz);
        }
        CyberStyle.drawNeonText(c, label, (x0 + x1) * 0.5f, (y0 + y1) * 0.5f + sz * 0.34f, tp,
                focusOn ? CyberStyle.RED : CyberStyle.TEXT, focusOn ? CyberStyle.RED : CyberStyle.CYAN,
                10f, 4.5f, 115, 145);
    }

    private static void drawMiniEqualizer(Canvas c, float x0, float y0, float w, float h) {
        float[] heights = new float[]{0.35f, 0.72f, 0.48f, 0.92f, 0.58f, 0.80f, 0.42f, 0.66f};
        float gap = 2.5f;
        float bw = (w - gap * (heights.length - 1)) / heights.length;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int i = 0; i < heights.length; i++) {
            float bh = h * heights[i];
            float bx = x0 + i * (bw + gap);
            p.setColor(i % 2 == 0 ? 0xCC00E5FF : 0x775A7B9E);
            c.drawRect(bx, y0 + h - bh, bx + bw, y0 + h, p);
        }
    }

    private static void drawSubtleCorners(Canvas c, float x0, float y0, float x1, float y1, float len) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.4f);
        p.setColor(0x554E6B8C);
        c.drawLine(x0, y0 + len, x0, y0, p); c.drawLine(x0, y0, x0 + len, y0, p);
        c.drawLine(x1 - len, y0, x1, y0, p); c.drawLine(x1, y0, x1, y0 + len, p);
        c.drawLine(x0, y1 - len, x0, y1, p); c.drawLine(x0, y1, x0 + len, y1, p);
        c.drawLine(x1 - len, y1, x1, y1, p); c.drawLine(x1, y1, x1, y1 - len, p);
    }

    private static void drawTintedAppIcon(Context ctx, Canvas c, RectF box, String pkg) {
        try {
            PackageManager pm = ctx.getPackageManager();
            Drawable d = pm.getApplicationIcon(pkg);
            int sz = Math.max(32, Math.round(box.width() - 14f));
            Bitmap tmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888);
            Canvas tc = new Canvas(tmp);

            boolean isMono = false;
            if (Build.VERSION.SDK_INT >= 33 && d instanceof AdaptiveIconDrawable) {
                Drawable mono = ((AdaptiveIconDrawable) d).getMonochrome();
                if (mono != null) {
                    int inset = Math.round(sz * 0.24f);
                    mono.setBounds(-inset, -inset, sz + inset, sz + inset);
                    mono.draw(tc);
                    isMono = true;
                }
            }
            if (!isMono) {
                d.setBounds(0, 0, sz, sz);
                d.draw(tc);
            }

            Paint ip = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            if (isMono) {
                ip.setColorFilter(new PorterDuffColorFilter(CyberStyle.CYAN, PorterDuff.Mode.SRC_IN));
            } else {
                ip.setColorFilter(new ColorMatrixColorFilter(new ColorMatrix(new float[]{
                    0.06f, 0.06f, 0.06f, 0f, 0f,
                    0.40f, 0.45f, 0.35f, 0f, 40f,
                    0.45f, 0.50f, 0.45f, 0f, 65f,
                    0f,    0f,    0f,    1f, 0f
                })));
            }
            float pad = (box.width() - sz) * 0.5f;
            c.drawBitmap(tmp, box.left + pad, box.top + pad, ip);
            tmp.recycle();
        } catch (Exception e) {
            Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);
            fp.setStyle(Paint.Style.STROKE);
            fp.setStrokeWidth(2.4f);
            fp.setColor(CyberStyle.CYAN);
            c.drawCircle(box.centerX(), box.centerY(), box.width() * 0.24f, fp);
        }
    }

    private static String clip(String value, Paint p, float maxWidth) {
        String s = value == null ? "" : value;
        if (p.measureText(s) <= maxWidth) return s;
        while (s.length() > 1 && p.measureText(s + "…") > maxWidth) {
            s = s.substring(0, s.length() - 1);
        }
        return s + "…";
    }
}
