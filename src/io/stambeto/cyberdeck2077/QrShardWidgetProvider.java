package io.stambeto.cyberdeck2077;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Bundle;
import android.widget.RemoteViews;
import java.util.List;

/** DATA SHARD // QR (4x2 MK.II): Real scannable Hotspot & Wi-Fi QR widget with privacy auto-hide & fullscreen scan. */
public final class QrShardWidgetProvider extends AppWidgetProvider {
    private static final int W = 1000;
    private static final int H = 470;
    private static final int COL_SECURE = 0xFF2EFF9A;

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

        if (QrShardStore.ACTION_TOGGLE_SHOW.equals(act)) {
            QrShardStore.Shard s = QrShardStore.activeShard(ctx);
            if (s != null) {
                if (s.autoHideMin > 0) {
                    if (QrShardStore.isRevealed(ctx, s)) {
                        QrShardStore.hideNow(ctx);
                        cancelAutoHideAlarm(ctx);
                    } else {
                        QrShardStore.revealFor(ctx, s.autoHideMin);
                        scheduleAutoHideAlarm(ctx, QrShardStore.revealedUntilMs(ctx));
                    }
                }
            }
        } else if (QrShardStore.ACTION_CYCLE.equals(act)) {
            QrShardStore.cycleActiveShard(ctx);
            cancelAutoHideAlarm(ctx);
        } else if (QrShardStore.ACTION_AUTO_HIDE.equals(act)) {
            QrShardStore.hideNow(ctx);
        } else if (!"io.stambeto.cyberdeck2077.REFRESH_ALL".equals(act)) {
            return;
        }

        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        updateAll(ctx, mgr, mgr.getAppWidgetIds(new ComponentName(ctx, QrShardWidgetProvider.class)));
    }

    static void scheduleAutoHideAlarm(Context ctx, long triggerAtMs) {
        try {
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            Intent i = new Intent(ctx, QrShardWidgetProvider.class).setAction(QrShardStore.ACTION_AUTO_HIDE);
            PendingIntent pi = PendingIntent.getBroadcast(ctx, 3499, i,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs + 500L, pi);
        } catch (Exception ignored) { }
    }

    static void cancelAutoHideAlarm(Context ctx) {
        try {
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            Intent i = new Intent(ctx, QrShardWidgetProvider.class).setAction(QrShardStore.ACTION_AUTO_HIDE);
            PendingIntent pi = PendingIntent.getBroadcast(ctx, 3499, i,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            am.cancel(pi);
        } catch (Exception ignored) { }
    }

    static void updateAll(Context ctx, AppWidgetManager mgr, int[] ids) {
        if (ids == null || ids.length == 0) return;

        List<QrShardStore.Shard> list = QrShardStore.loadShards(ctx);
        QrShardStore.Shard active = QrShardStore.activeShard(ctx);
        int activeIdx = QrShardStore.activeIndex(ctx, list.size());

        Intent cfgIntent = new Intent(ctx, QrShardConfigActivity.class);
        PendingIntent cfgPi = PendingIntent.getActivity(ctx, 3401, cfgIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent scanIntent = new Intent(ctx, QrShardScanActivity.class);
        PendingIntent scanPi = PendingIntent.getActivity(ctx, 3402, scanIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent toggleIntent = new Intent(ctx, QrShardWidgetProvider.class)
                .setAction(QrShardStore.ACTION_TOGGLE_SHOW);
        PendingIntent togglePi = PendingIntent.getBroadcast(ctx, 3403, toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent cycleIntent = new Intent(ctx, QrShardWidgetProvider.class)
                .setAction(QrShardStore.ACTION_CYCLE);
        PendingIntent cyclePi = PendingIntent.getBroadcast(ctx, 3404, cycleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        boolean hasShard = active != null;
        // Clear expired reveal state so CyberdeckApp stops per-minute polling once auto-hide elapses
        long untilMs = QrShardStore.revealedUntilMs(ctx);
        if (untilMs > 0L && System.currentTimeMillis() >= untilMs) {
            QrShardStore.hideNow(ctx);
        }
        boolean revealed = hasShard && QrShardStore.isRevealed(ctx, active);

        for (int id : ids) {
            int[] dim = computeDimensions(ctx, mgr, id);
            Bitmap bmp = render(ctx, dim[0], dim[1], active, activeIdx, list.size());
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_qrshard);
            rv.setImageViewBitmap(R.id.img_qrshard, bmp);
            rv.setOnClickPendingIntent(R.id.qr_header_tap, cfgPi);
            // When locked with autoHideMin > 0, tapping QR reveals in-place instead of bypassing to fullscreen
            PendingIntent qrTapPi;
            if (!hasShard) {
                qrTapPi = cfgPi;
            } else if (active.autoHideMin > 0 && !revealed) {
                qrTapPi = togglePi;
            } else {
                qrTapPi = scanPi;
            }
            rv.setOnClickPendingIntent(R.id.qr_code_tap, qrTapPi);
            rv.setOnClickPendingIntent(R.id.qr_info_tap, list.size() > 1 ? cyclePi : cfgPi);
            // Bottom action button:
            // - No shard -> Setup
            // - Auto-hide shard & masked -> reveal right on widget
            // - Auto-hide shard & revealed -> hide right away
            // - Always-visible shard -> open bright fullscreen scanner
            PendingIntent btnPi;
            if (!hasShard) {
                btnPi = cfgPi;
            } else if (active.autoHideMin > 0) {
                btnPi = togglePi;
            } else {
                btnPi = scanPi;
            }
            rv.setOnClickPendingIntent(R.id.qr_action_tap, btnPi);
            mgr.updateAppWidget(id, rv);
        }
    }

    private static int[] computeDimensions(Context ctx, AppWidgetManager mgr, int widgetId) {
        float[] dp = CyberStyle.resolveWidgetDp(ctx, mgr.getAppWidgetOptions(widgetId), 350f, 165f);
        int outW = W;
        int outH = Math.max(380, Math.min(720, Math.round(outW * (dp[1] / Math.max(120f, dp[0])))));
        return new int[]{outW, outH};
    }

    /** Public render helper also used by QrShardConfigActivity for live preview. */
    static Bitmap render(Context ctx, int w, int h,
                         QrShardStore.Shard shard, int activeIdx, int totalShards) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        boolean compact = h < 430;

        // MK.II Armored Cyberdeck HUD Frame
        CyberStyle.drawHudPanelMk2(c, w, h, 5.5f, compact ? 16f : 22f);

        boolean hasShard = shard != null;
        boolean revealed = hasShard && QrShardStore.isRevealed(ctx, shard);
        String statusBadge = !hasShard ? "SETUP" : (revealed ? (shard.kind + ": ACTIVE") : shard.kind);
        int dotCol = !hasShard ? CyberStyle.OFF_UI : (revealed ? CyberStyle.CYAN : CyberStyle.RED);

        // --- UNIFIED MK.II HEADER: Glowing Cyan DATA SHARD // QR + Quiet Stripes + Status ---
        float titleY = compact ? 50f : 56f;
        float headerDiv = compact ? 64f : 70f;
        float midY = titleY - 8f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Paint titleP = new Paint(Paint.ANTI_ALIAS_FLAG);
        titleP.setTypeface(CyberStyle.fontBold(ctx));
        titleP.setTextSize(compact ? 24f : 25.5f);
        titleP.setLetterSpacing(0.06f);
        CyberStyle.drawNeonText(c, "DATA SHARD // QR", 34f, titleY, titleP,
                CyberStyle.CYAN, CyberStyle.CYAN, 11f, 5f, 130, 165);

        // Right-aligned mono status badge + glowing dot + quiet hazard stripes
        float rightCursor = w - 34f;
        Paint badgeP = new Paint(Paint.ANTI_ALIAS_FLAG);
        badgeP.setTypeface(CyberStyle.fontMono(ctx));
        badgeP.setTextSize(18f);
        badgeP.setLetterSpacing(0.05f);
        badgeP.setTextAlign(Paint.Align.RIGHT);
        badgeP.setColor(!hasShard ? CyberStyle.MUTED : (revealed ? CyberStyle.CYAN : CyberStyle.RED));
        c.drawText(statusBadge, rightCursor, titleY, badgeP);
        rightCursor -= badgeP.measureText(statusBadge) + 12f;

        // Glowing LED dot
        CyberStyle.drawGlowDot(c, rightCursor - 4.8f, midY, 4.8f, dotCol, 10f);
        rightCursor -= 22f;

        // Quiet structural hazard stripes
        float stripeW = 84f;
        float sx0 = rightCursor - stripeW;
        if (sx0 > w * 0.44f) {
            CyberStyle.drawHazardStripes(c, sx0, midY - 5f, rightCursor, midY + 5f,
                    CyberStyle.quietStripeColor(), 7.5f);
        }

        // Clean hairline header divider
        Paint divP = new Paint();
        divP.setColor(0x5550949D);
        c.drawRect(32f, headerDiv, w - 32f, headerDiv + 1.6f, divP);

        float bodyTop = headerDiv + (compact ? 11f : 14f);
        float footerY = h - (compact ? 19f : 22f);
        float footerDivY = footerY - (compact ? 22f : 24f);
        float bodyBot = footerDivY - (compact ? 8f : 10f);
        float bodyH = bodyBot - bodyTop;

        // --- LEFT QR VAULT WITH GLOWING CRIMSON + CYAN CORNER FRAMING BRACKETS ---
        float qrBoxSize = Math.min(324f, bodyH - 2f);
        float qrLeft = 36f;
        float qrTop = bodyTop + (bodyH - qrBoxSize) * 0.5f;
        float qrRight = qrLeft + qrBoxSize;
        float qrBot = qrTop + qrBoxSize;

        drawQrBracketsMk2(c, qrLeft, qrTop, qrRight, qrBot, revealed);

        float innerPad = 14f;
        RectF qrRect = new RectF(qrLeft + innerPad, qrTop + innerPad, qrRight - innerPad, qrBot - innerPad);
        if (!hasShard) {
            drawEmptyQrPlaceholder(ctx, c, qrRect);
        } else if (!revealed) {
            drawMaskedQrPlaceholder(ctx, c, qrRect);
        } else {
            boolean[][] mat = QrMatrixEncoder.encode(shard.toWifiQrPayload());
            if (mat != null) {
                // Positive polarity (dark modules on light ice card) for universal iOS & Android scanning
                drawCyberQrMatrix(c, qrRect, mat, 0xFF04070E, 0xFFE8F8FF);
            } else {
                drawEmptyQrPlaceholder(ctx, c, qrRect);
            }
        }

        // --- RIGHT TELEMETRY & ACTION COLUMN ---
        float rx0 = qrRight + 32f;
        float rx1 = w - 34f;
        float rw = rx1 - rx0;
        float btnH = compact ? 60f : 70f;
        float btnBot = bodyBot;
        float btnTop = btnBot - btnH;

        if (!hasShard) {
            Paint headP = new Paint(Paint.ANTI_ALIAS_FLAG);
            headP.setTypeface(CyberStyle.fontBold(ctx));
            headP.setTextSize(compact ? 38f : 44f);
            headP.setLetterSpacing(0.04f);
            CyberStyle.drawNeonText(c, "SHARE HOTSPOT / WI-FI", rx0, bodyTop + (compact ? 36f : 42f),
                    headP, 0xFFE6FCFF, CyberStyle.CYAN, 12f, 4f, 110, 180);

            float cardTop = bodyTop + (compact ? 50f : 60f);
            float cardBot = btnTop - (compact ? 12f : 16f);
            CyberStyle.drawGlassCard(c, rx0, cardTop, rx1, cardBot, 10f,
                    0xDC0C1829, 0xE6060C16, 0x665EF6FF, 1.6f, false, 0);

            p.setTypeface(CyberStyle.fontSemiBold(ctx));
            p.setTextSize(compact ? 21f : 23f);
            p.setLetterSpacing(0.06f);
            CyberStyle.drawNeonText(c, "NO SHARD CONFIGURED YET", rx0 + 18f, cardTop + (compact ? 34f : 40f),
                    p, CyberStyle.RED, CyberStyle.RED, 8f, 2.5f, 95, 160);

            p.setTypeface(CyberStyle.fontMedium(ctx));
            p.setTextSize(compact ? 18f : 20f);
            p.setLetterSpacing(0.03f);
            p.setColor(CyberStyle.MUTED);
            c.drawText("ADD YOUR HOTSPOT OR WI-FI TO", rx0 + 18f, cardTop + (compact ? 64f : 74f), p);
            c.drawText("GENERATE AN OFFLINE SCANNABLE QR.", rx0 + 18f, cardTop + (compact ? 88f : 100f), p);

            drawActionButtonMk2(ctx, c, rx0, btnTop, rx1, btnBot, "SETUP DATA SHARD", true, true);
        } else {
            // 1. Glowing Headline: SHARE HOTSPOT / SHARE WI-FI
            float headBase = bodyTop + (compact ? 33f : 39f);
            Paint headP = new Paint(Paint.ANTI_ALIAS_FLAG);
            headP.setTypeface(CyberStyle.fontBold(ctx));
            headP.setTextSize(compact ? 40f : 47f);
            headP.setLetterSpacing(0.04f);
            CyberStyle.drawNeonText(c, shard.displayHeadline(), rx0, headBase,
                    headP, 0xFFE6FCFF, CyberStyle.CYAN, 14f, 4.5f, 125, 200);

            // Multi-shard switcher indicator (e.g. 1 / 2 ↻)
            if (totalShards > 1) {
                Paint swP = new Paint(Paint.ANTI_ALIAS_FLAG);
                swP.setTypeface(CyberStyle.fontSemiBold(ctx));
                swP.setTextSize(compact ? 19f : 21f);
                swP.setTextAlign(Paint.Align.RIGHT);
                CyberStyle.drawNeonText(c, (activeIdx + 1) + " / " + totalShards + "  ↻",
                        rx1, headBase - 4f, swP, CyberStyle.CYAN, CyberStyle.CYAN, 7f, 2.5f, 90, 150);
            }

            // 2. Sleek Recessed MOBILE HOTSPOT / WI-FI NETWORK Panel
            float ssidTop = headBase + (compact ? 10f : 12f);
            float ssidH = compact ? 42f : 50f;
            float ssidBot = ssidTop + ssidH;
            CyberStyle.drawGlassCard(c, rx0, ssidTop, rx1, ssidBot, 8f,
                    0xDC0C1A2C, 0xE6060D18, 0x665EF6FF, 1.5f, false, 0);

            // Left cyan accent pip inside SSID panel
            Paint pip = new Paint(Paint.ANTI_ALIAS_FLAG);
            pip.setColor(CyberStyle.CYAN);
            c.drawRect(rx0 + 4f, ssidTop + 10f, rx0 + 7.5f, ssidBot - 10f, pip);

            float ssidMidBase = ssidTop + ssidH * 0.66f;
            Paint capP = new Paint(Paint.ANTI_ALIAS_FLAG);
            capP.setTypeface(CyberStyle.fontMedium(ctx));
            capP.setTextSize(compact ? 17f : 19f);
            capP.setLetterSpacing(0.06f);
            capP.setColor(CyberStyle.MUTED);
            String capTxt = shard.networkCaption() + ": ";
            c.drawText(capTxt, rx0 + 16f, ssidMidBase, capP);

            float ssidX = rx0 + 16f + capP.measureText(capTxt);
            float maxSsidW = Math.max(80f, rx1 - 14f - ssidX);
            Paint ssidP = new Paint(Paint.ANTI_ALIAS_FLAG);
            ssidP.setTypeface(CyberStyle.fontBold(ctx));
            ssidP.setTextSize(compact ? 24f : 28f);
            ssidP.setLetterSpacing(0.03f);
            String clippedSsid = clip(shard.ssid, ssidP, maxSsidW);
            CyberStyle.drawNeonText(c, clippedSsid, ssidX, ssidMidBase, ssidP,
                    0xFFDFFBFF, CyberStyle.CYAN, 9f, 3f, 105, 175);

            // 3. Sleek Recessed PRIVACY SHIELD / Countdown Panel
            float privTop = ssidBot + (compact ? 8f : 10f);
            float privBot = btnTop - (compact ? 10f : 12f);
            float privH = privBot - privTop;
            boolean maskedState = (shard.autoHideMin > 0 && !revealed);
            int privBorder = maskedState ? 0x77EC6458 : 0x775EF6FF;
            CyberStyle.drawGlassCard(c, rx0, privTop, rx1, privBot, 10f,
                    maskedState ? 0xDC1B0D18 : 0xDC0B1A2A,
                    0xE8060B14, privBorder, 1.6f, false, 0);

            float padX = 16f;
            float lblBase = privTop + (compact ? 22f : Math.min(28f, privH * 0.24f));
            float statusBase = lblBase + (compact ? 27f : Math.min(34f, privH * 0.31f));
            float barY = statusBase + (compact ? 12f : Math.min(18f, privH * 0.16f));
            float barH = compact ? 12f : 15f;
            float barW = rw - padX * 2f - 134f;

            Paint subLbl = new Paint(Paint.ANTI_ALIAS_FLAG);
            subLbl.setTypeface(CyberStyle.fontMedium(ctx));
            subLbl.setTextSize(compact ? 16.5f : 18.5f);
            subLbl.setLetterSpacing(0.08f);
            subLbl.setColor(CyberStyle.MUTED);

            Paint stP = new Paint(Paint.ANTI_ALIAS_FLAG);
            stP.setTypeface(CyberStyle.fontBold(ctx));
            stP.setTextSize(compact ? 25f : 29f);
            stP.setLetterSpacing(0.05f);

            if (shard.autoHideMin > 0 && revealed) {
                long rem = Math.max(0L, QrShardStore.revealedUntilMs(ctx) - System.currentTimeMillis());
                long dur = Math.max(1L, QrShardStore.revealedDurationMs(ctx));
                float frac = Math.max(0.06f, Math.min(1f, (float) rem / (float) dur));

                c.drawText("AUTO-HIDE ACTIVE", rx0 + padX, lblBase, subLbl);
                CyberStyle.drawNeonText(c, "LIVE // ~" + QrShardStore.formatCountdown(rem),
                        rx0 + padX, statusBase, stP, 0xFFE6FCFF, CyberStyle.CYAN, 10f, 3.5f, 110, 185);
                drawSlantedGlowBar(c, rx0 + padX, barY, barW, barH, 12, frac, CyberStyle.CYAN);
                drawStatusBadgeWithLock(ctx, c, rx1 - padX, statusBase - 2f, "AUTO-HIDE", CyberStyle.RED, false);
            } else if (shard.autoHideMin > 0) {
                c.drawText("PRIVACY SHIELD", rx0 + padX, lblBase, subLbl);
                CyberStyle.drawNeonText(c, "MASKED // " + shard.autoHideMin + " MIN TIMER",
                        rx0 + padX, statusBase, stP, 0xFFFF6685, CyberStyle.RED, 11f, 3.5f, 125, 200);
                // Slanted crimson shield gauge (matching Picture 13's iconic red hazard meter)
                drawSlantedGlowBar(c, rx0 + padX, barY, barW, barH, 12, 0.65f, CyberStyle.RED);
                drawStatusBadgeWithLock(ctx, c, rx1 - padX, statusBase - 2f, "LOCKED", CyberStyle.RED, true);
            } else {
                c.drawText("SIGNAL READY", rx0 + padX, lblBase, subLbl);
                CyberStyle.drawNeonText(c, "LIVE QR // READY TO SCAN",
                        rx0 + padX, statusBase, stP, 0xFFE6FCFF, CyberStyle.CYAN, 10f, 3.5f, 110, 185);
                drawSlantedGlowBar(c, rx0 + padX, barY, barW, barH, 12, 1f, CyberStyle.CYAN);
                drawStatusBadgeWithLock(ctx, c, rx1 - padX, statusBase - 2f, "VISIBLE", CyberStyle.CYAN, false);
            }

            // 4. Dual-Glow MK.II Bottom Action Button
            String btnText;
            boolean primaryCyan;
            boolean showKeyIcon;
            if (shard.autoHideMin > 0) {
                btnText = revealed ? "HIDE QR" : "TAP TO SHOW";
                primaryCyan = !revealed;
                showKeyIcon = !revealed;
            } else {
                btnText = "FULLSCREEN SCAN";
                primaryCyan = true;
                showKeyIcon = true;
            }
            drawActionButtonMk2(ctx, c, rx0, btnTop, rx1, btnBot, btnText, primaryCyan, showKeyIcon);
        }

        // --- BOTTOM MICRO FOOTER ---
        Paint fDiv = new Paint(Paint.ANTI_ALIAS_FLAG);
        fDiv.setColor(0x385EF6FF);
        c.drawRect(32f, footerDivY, w - 32f, footerDivY + 1.5f, fDiv);

        Paint footP = new Paint(Paint.ANTI_ALIAS_FLAG);
        footP.setTypeface(CyberStyle.fontMedium(ctx));
        footP.setTextSize(compact ? 16.5f : 18f);
        footP.setLetterSpacing(0.06f);
        footP.setColor(CyberStyle.MUTED);
        if (!hasShard) {
            c.drawText("LOCAL ONLY // OFFLINE QR", 34f, footerY, footP);
        } else {
            String encPrefix = "ENCRYPTION // " + shard.encryptionLabel() + " // ";
            c.drawText(encPrefix, 34f, footerY, footP);
            float secX = 34f + footP.measureText(encPrefix);
            boolean isOpen = QrShardStore.SEC_OPEN.equals(shard.security);
            Paint secP = new Paint(footP);
            secP.setTypeface(CyberStyle.fontSemiBold(ctx));
            String secWord = isOpen ? "OPEN" : "SECURE";
            int secCol = isOpen ? CyberStyle.RED : COL_SECURE;
            CyberStyle.drawNeonText(c, secWord, secX, footerY, secP, secCol, secCol, 6f, 2f, 90, 150);
        }

        // Right footer text + micro crimson hazard stripes (Picture 13)
        float footStripesW = 54f;
        float footRightX = w - 34f;
        CyberStyle.drawHazardStripes(c, footRightX - footStripesW, footerY - 12f,
                footRightX, footerY - 2f, CyberStyle.RED, 6f);

        footP.setTextAlign(Paint.Align.RIGHT);
        footP.setColor(CyberStyle.CYAN);
        String rightFoot = !hasShard
                ? "TAP TO CONFIGURE"
                : (totalShards > 1 ? "TAP QR TO SCAN  •  TAP INFO TO SWITCH" : "TAP QR FOR FULLSCREEN SCAN");
        c.drawText(rightFoot, footRightX - footStripesW - 14f, footerY, footP);
        footP.setTextAlign(Paint.Align.LEFT);

        return bmp;
    }

    /** MK.II QR Vault with dark-glass backing, ambient glow, outer Crimson brackets, and glowing Cyan target frame. */
    private static void drawQrBracketsMk2(Canvas c, float x0, float y0, float x1, float y1, boolean revealed) {
        Path vault = CyberStyle.chamferPath(x0 + 4f, y0 + 4f, x1 - 4f, y1 - 4f, 10f);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setShader(new LinearGradient(x0, y0, x0, y1, 0xEE07111F, 0xF5040810, Shader.TileMode.CLAMP));
        c.drawPath(vault, bg);

        // Soft ambient radial backlight inside QR vault
        c.save();
        c.clipPath(vault);
        Paint bloom = new Paint(Paint.ANTI_ALIAS_FLAG);
        bloom.setShader(new RadialGradient((x0 + x1) * 0.5f, (y0 + y1) * 0.5f, (x1 - x0) * 0.62f,
                new int[]{revealed ? 0x265EF6FF : 0x1E5EF6FF, 0x00000000},
                new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(x0, y0, x1, y1, bloom);
        c.restore();

        Paint innerHair = new Paint(Paint.ANTI_ALIAS_FLAG);
        innerHair.setStyle(Paint.Style.STROKE);
        innerHair.setStrokeWidth(1.4f);
        innerHair.setColor(0x555EF6FF);
        c.drawPath(vault, innerHair);

        // Outer Neon Crimson corner framing accent brackets
        float clen = 26f;
        float out = 3.5f;
        Path redBrackets = new Path();
        // Top-left
        redBrackets.moveTo(x0 - out, y0 - out + clen);
        redBrackets.lineTo(x0 - out, y0 - out);
        redBrackets.lineTo(x0 - out + clen, y0 - out);
        // Top-right
        redBrackets.moveTo(x1 + out - clen, y0 - out);
        redBrackets.lineTo(x1 + out, y0 - out);
        redBrackets.lineTo(x1 + out, y0 - out + clen);
        // Bottom-left
        redBrackets.moveTo(x0 - out, y1 + out - clen);
        redBrackets.lineTo(x0 - out, y1 + out);
        redBrackets.lineTo(x0 - out + clen, y1 + out);
        // Bottom-right
        redBrackets.moveTo(x1 + out - clen, y1 + out);
        redBrackets.lineTo(x1 + out, y1 + out);
        redBrackets.lineTo(x1 + out, y1 + out - clen);
        CyberStyle.drawGlowPath(c, redBrackets, CyberStyle.RED, 2.8f, 7f, 165);

        // Primary glowing Cyber Cyan corner target brackets (Picture 13)
        float len = 42f;
        float in = 2f;
        Path cyanBrackets = new Path();
        // Top-left
        cyanBrackets.moveTo(x0 + in, y0 + in + len);
        cyanBrackets.lineTo(x0 + in, y0 + in);
        cyanBrackets.lineTo(x0 + in + len, y0 + in);
        // Top-right
        cyanBrackets.moveTo(x1 - in - len, y0 + in);
        cyanBrackets.lineTo(x1 - in, y0 + in);
        cyanBrackets.lineTo(x1 - in, y0 + in + len);
        // Bottom-left
        cyanBrackets.moveTo(x0 + in, y1 - in - len);
        cyanBrackets.lineTo(x0 + in, y1 - in);
        cyanBrackets.lineTo(x0 + in + len, y1 - in);
        // Bottom-right
        cyanBrackets.moveTo(x1 - in - len, y1 - in);
        cyanBrackets.lineTo(x1 - in, y1 - in);
        cyanBrackets.lineTo(x1 - in, y1 - in - len);
        CyberStyle.drawGlowPath(c, cyanBrackets, CyberStyle.CYAN, 4.0f, 8.5f, 185);
    }

    /** Draws a sharp, ISO/IEC 18004 standards-compliant QR matrix with full 4-module quiet zone for instant scanning. */
    static void drawCyberQrMatrix(Canvas c, RectF rect, boolean[][] mat, int fgColor, int bgColor) {
        int n = mat.length;
        int quiet = 4;
        int total = n + quiet * 2;
        float cell = Math.min(rect.width(), rect.height()) / (float) total;
        float drawnSize = cell * total;
        float ox = rect.left + (rect.width() - drawnSize) * 0.5f;
        float oy = rect.top + (rect.height() - drawnSize) * 0.5f;

        Paint bg = new Paint();
        bg.setColor(bgColor);
        c.drawRect(ox, oy, ox + drawnSize, oy + drawnSize, bg);

        Paint fg = new Paint();
        fg.setColor(fgColor);
        fg.setAntiAlias(false);
        for (int y = 0; y < n; y++) {
            float top = oy + (y + quiet) * cell;
            float bot = oy + (y + quiet + 1) * cell + 0.35f;
            for (int x = 0; x < n; x++) {
                if (!mat[y][x]) continue;
                float left = ox + (x + quiet) * cell;
                float right = ox + (x + quiet + 1) * cell + 0.35f;
                c.drawRect(left, top, right, bot, fg);
            }
        }
    }

    /** MK.II Masked QR placeholder matching Picture 13's luminous holographic finder squares + lock reticle. */
    private static void drawMaskedQrPlaceholder(Context ctx, Canvas c, RectF r) {
        Paint cellP = new Paint(Paint.ANTI_ALIAS_FLAG);
        int grid = 15;
        float step = r.width() / grid;

        // Subtle holographic masked matrix cells
        for (int y = 0; y < grid; y++) {
            for (int x = 0; x < grid; x++) {
                boolean inFinderZone = (x < 4 && y < 4) || (x >= grid - 4 && y < 4) || (x < 4 && y >= grid - 4);
                if (inFinderZone) continue;
                boolean lit = (((x * 19 + y * 37 + x * y) & 3) == 0);
                if (!lit) continue;
                cellP.setColor((((x + y) & 1) == 0) ? 0x3D5EF6FF : 0x264B7B99);
                c.drawRect(r.left + x * step + 2f, r.top + y * step + 2f,
                        r.left + (x + 1) * step - 2f, r.top + (y + 1) * step - 2f, cellP);
            }
        }

        // Three glowing cyan holographic QR finder squares (TL, TR, BL)
        float fSize = step * 3.8f;
        drawHoloFinder(c, r.left + 3f, r.top + 3f, fSize);
        drawHoloFinder(c, r.right - fSize - 3f, r.top + 3f, fSize);
        drawHoloFinder(c, r.left + 3f, r.bottom - fSize - 3f, fSize);

        // Subtle cyan targeting crosshairs
        float cx = r.centerX(), cy = r.centerY();
        Paint cross = new Paint(Paint.ANTI_ALIAS_FLAG);
        cross.setColor(0x445EF6FF);
        cross.setStrokeWidth(1.5f);
        c.drawLine(r.left + 10f, cy, r.right - 10f, cy, cross);
        c.drawLine(cx, r.top + 10f, cx, r.bottom - 10f, cross);

        // Centered glowing dark-glass LOCKED / TAP TO SHOW badge
        float bw = Math.min(r.width() * 0.62f, 152f);
        float bh = Math.min(r.height() * 0.38f, 92f);
        CyberStyle.drawGlassCard(c, cx - bw * 0.5f, cy - bh * 0.5f, cx + bw * 0.5f, cy + bh * 0.5f,
                10f, 0xF00B1C2D, 0xF5050C16, CyberStyle.CYAN, 2.2f, true, CyberStyle.CYAN);

        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTypeface(CyberStyle.fontBold(ctx));
        tp.setTextSize(25f);
        tp.setLetterSpacing(0.08f);
        CyberStyle.drawNeonText(c, "LOCKED", cx, cy + 2f, tp,
                0xFFE4FCFF, CyberStyle.CYAN, 9f, 3f, 110, 180);

        tp.setTypeface(CyberStyle.fontMedium(ctx));
        tp.setTextSize(15.5f);
        tp.setLetterSpacing(0.06f);
        tp.setColor(CyberStyle.MUTED);
        c.drawText("TAP TO SHOW", cx, cy + 25f, tp);
    }

    private static void drawHoloFinder(Canvas c, float x, float y, float size) {
        Paint outer = new Paint(Paint.ANTI_ALIAS_FLAG);
        outer.setStyle(Paint.Style.STROKE);
        outer.setStrokeWidth(4.5f);
        outer.setColor(0xAA5EF6FF);
        c.drawRect(x + 2f, y + 2f, x + size - 2f, y + size - 2f, outer);

        float pad = size * 0.28f;
        Paint inner = new Paint(Paint.ANTI_ALIAS_FLAG);
        inner.setColor(0x665EF6FF);
        c.drawRect(x + pad, y + pad, x + size - pad, y + size - pad, inner);
    }

    private static void drawEmptyQrPlaceholder(Context ctx, Canvas c, RectF r) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.8f);
        p.setColor(0x555EF6FF);
        c.drawRect(r.left + 12f, r.top + 12f, r.right - 12f, r.bottom - 12f, p);

        p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(28f);
        p.setLetterSpacing(0.08f);
        CyberStyle.drawNeonText(c, "QR SHARD", r.centerX(), r.centerY() - 4f, p,
                0xFFE4FCFF, CyberStyle.CYAN, 9f, 3f, 105, 175);

        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(18f);
        p.setColor(CyberStyle.MUTED);
        c.drawText("TAP TO SETUP", r.centerX(), r.centerY() + 26f, p);
    }

    private static void drawSlantedGlowBar(Canvas c, float x0, float y0, float w, float h,
                                           int segments, float fraction, int activeColor) {
        if (w <= 20f) return;
        float gap = 4.5f;
        float sw = (w - gap * (segments - 1)) / segments;
        int filled = Math.round(Math.max(0f, Math.min(1f, fraction)) * segments);
        float slant = h * 0.30f;

        if (filled > 0) {
            Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
            glow.setColor((activeColor & 0x00FFFFFF) | 0x66000000);
            glow.setMaskFilter(new BlurMaskFilter(7f, BlurMaskFilter.Blur.NORMAL));
            float activeW = filled * sw + (filled - 1) * gap;
            c.drawRect(x0, y0, x0 + activeW, y0 + h, glow);
        }

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint emptySt = new Paint(Paint.ANTI_ALIAS_FLAG);
        emptySt.setStyle(Paint.Style.STROKE);
        emptySt.setStrokeWidth(1.3f);
        emptySt.setColor((activeColor & 0x00FFFFFF) | 0x55000000);

        for (int i = 0; i < segments; i++) {
            float sx = x0 + i * (sw + gap);
            Path sp = new Path();
            sp.moveTo(sx + slant, y0);
            sp.lineTo(sx + sw + slant, y0);
            sp.lineTo(sx + sw, y0 + h);
            sp.lineTo(sx, y0 + h);
            sp.close();
            if (i < filled) {
                fill.setColor(activeColor);
                c.drawPath(sp, fill);
            } else {
                fill.setColor(0x66162235);
                c.drawPath(sp, fill);
                c.drawPath(sp, emptySt);
            }
        }
    }

    private static void drawStatusBadgeWithLock(Context ctx, Canvas c, float rightX, float baselineY,
                                                String text, int color, boolean drawPadlock) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(CyberStyle.fontSemiBold(ctx));
        p.setTextSize(18.5f);
        p.setLetterSpacing(0.06f);
        p.setTextAlign(Paint.Align.RIGHT);
        CyberStyle.drawNeonText(c, text, rightX, baselineY, p, color, color, 7f, 2.5f, 95, 160);

        if (drawPadlock) {
            float tw = p.measureText(text);
            float lx = rightX - tw - 18f;
            float ly = baselineY - 9f;
            Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
            lp.setStyle(Paint.Style.STROKE);
            lp.setStrokeWidth(2.2f);
            lp.setColor(color);
            c.drawArc(new RectF(lx - 5f, ly - 10f, lx + 5f, ly), 180f, 180f, false, lp);
            lp.setStyle(Paint.Style.FILL);
            c.drawRoundRect(new RectF(lx - 7f, ly - 3f, lx + 7f, ly + 8f), 2.5f, 2.5f, lp);
        }
    }

    /** Dual-glow MK.II action button (CyberStyle.drawMk2Button + ambient halo + glyph + neon text). */
    private static void drawActionButtonMk2(Context ctx, Canvas c,
                                            float x0, float y0, float x1, float y1,
                                            String label, boolean primaryCyan, boolean showKeyGlyph) {
        int accent = primaryCyan ? CyberStyle.CYAN : CyberStyle.RED;
        CyberStyle.drawMk2Button(c, x0, y0, x1, y1, 12f, true, accent);

        // Soft interior dual-glow radial halo
        Path btnClip = CyberStyle.chamferPath(x0, y0, x1, y1, 12f);
        c.save();
        c.clipPath(btnClip);
        float cx = (x0 + x1) * 0.5f;
        float cy = (y0 + y1) * 0.5f;
        Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
        halo.setShader(new RadialGradient(cx, cy, (x1 - x0) * 0.55f,
                new int[]{(accent & 0x00FFFFFF) | 0x36000000, 0x00000000},
                new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(x0, y0, x1, y1, halo);
        c.restore();

        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(CyberStyle.fontBold(ctx));
        tp.setTextSize((y1 - y0) < 64f ? 25f : 28f);
        tp.setLetterSpacing(0.10f);
        tp.setTextAlign(Paint.Align.LEFT);

        float textW = tp.measureText(label);
        float iconW = 34f;
        float gap = 12f;
        float totalW = iconW + gap + textW;
        float startX = cx - totalW * 0.5f;

        // Draw crisp glowing key/wifi or shield-hide glyph left of text
        int coreCol = primaryCyan ? 0xFFE8FDFF : 0xFFFFB8C6;
        drawButtonGlyph(c, startX + iconW * 0.5f, cy, accent, coreCol, showKeyGlyph);

        CyberStyle.drawNeonText(c, label, startX + iconW + gap, cy + tp.getTextSize() * 0.34f,
                tp, coreCol, accent, 10f, 3.5f, 120, 195);
    }

    private static void drawButtonGlyph(Canvas c, float cx, float cy, int glowCol, int coreCol, boolean keyGlyph) {
        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setStyle(Paint.Style.STROKE);
        glow.setStrokeWidth(4.5f);
        glow.setStrokeCap(Paint.Cap.ROUND);
        glow.setColor((glowCol & 0x00FFFFFF) | 0x99000000);
        glow.setMaskFilter(new BlurMaskFilter(5f, BlurMaskFilter.Blur.NORMAL));

        Paint core = new Paint(Paint.ANTI_ALIAS_FLAG);
        core.setStyle(Paint.Style.STROKE);
        core.setStrokeWidth(2.6f);
        core.setStrokeCap(Paint.Cap.ROUND);
        core.setColor(coreCol);

        if (keyGlyph) {
            // Key ring + stem + teeth + subtle Wi-Fi signal arc above (Picture 13)
            c.drawCircle(cx - 7f, cy + 2f, 5.5f, glow);
            c.drawCircle(cx - 7f, cy + 2f, 5.5f, core);
            c.drawLine(cx - 1.5f, cy + 2f, cx + 12f, cy + 2f, glow);
            c.drawLine(cx - 1.5f, cy + 2f, cx + 12f, cy + 2f, core);
            c.drawLine(cx + 6f, cy + 2f, cx + 6f, cy + 7.5f, core);
            c.drawLine(cx + 11f, cy + 2f, cx + 11f, cy + 7.5f, core);
            c.drawArc(new RectF(cx - 7f, cy - 13f, cx + 11f, cy + 1f), 220f, 100f, false, core);
        } else {
            // Shield / eye-slash hide icon
            c.drawArc(new RectF(cx - 12f, cy - 8f, cx + 12f, cy + 8f), 0f, 360f, false, glow);
            c.drawArc(new RectF(cx - 12f, cy - 8f, cx + 12f, cy + 8f), 0f, 360f, false, core);
            c.drawLine(cx - 11f, cy + 9f, cx + 11f, cy - 9f, glow);
            c.drawLine(cx - 11f, cy + 9f, cx + 11f, cy - 9f, core);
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
