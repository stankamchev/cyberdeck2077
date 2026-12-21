package io.stambeto.cyberdeck2077;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Bundle;
import android.widget.RemoteViews;
import java.util.List;

/** DATA SHARD // QR (4x2): Real scannable Hotspot & Wi-Fi QR widget with privacy auto-hide & fullscreen scan. */
public final class QrShardWidgetProvider extends AppWidgetProvider {
    private static final int W = 1000;
    private static final int H = 470;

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
        boolean revealed = hasShard && QrShardStore.isRevealed(ctx, active);

        for (int id : ids) {
            int[] dim = computeDimensions(mgr, id);
            Bitmap bmp = render(ctx, dim[0], dim[1], active, activeIdx, list.size());
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_qrshard);
            rv.setImageViewBitmap(R.id.img_qrshard, bmp);
            rv.setOnClickPendingIntent(R.id.qr_header_tap, cfgPi);
            rv.setOnClickPendingIntent(R.id.qr_code_tap, hasShard ? scanPi : cfgPi);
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

    private static int[] computeDimensions(AppWidgetManager mgr, int widgetId) {
        Bundle opts = mgr.getAppWidgetOptions(widgetId);
        int minW = opts == null ? 0 : opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
        int minH = opts == null ? 0 : opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0);
        if (minW <= 0 || minH <= 0) return new int[]{W, H};
        float ratio = (float) minH / (float) minW;
        int outW = 1000;
        int outH = Math.max(380, Math.min(720, Math.round(outW * ratio)));
        return new int[]{outW, outH};
    }

    /** Public render helper also used by QrShardConfigActivity for live preview. */
    static Bitmap render(Context ctx, int w, int h,
                         QrShardStore.Shard shard, int activeIdx, int totalShards) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        boolean compact = h < 420;

        // Clean single-border Neon Crimson outer frame
        CyberStyle.drawHudPanel(c, w, h, 8f, compact ? 16f : 24f, 4.5f);

        boolean hasShard = shard != null;
        boolean revealed = hasShard && QrShardStore.isRevealed(ctx, shard);
        String badge = !hasShard ? "SETUP" : shard.kind;
        int dotCol = !hasShard ? CyberStyle.OFF_UI : (revealed ? CyberStyle.CYAN : CyberStyle.RED);

        // Unified Weather-style header
        float headerBase = compact ? 44f : CyberStyle.HDR_BASELINE_Y;
        float headerDiv = compact ? 56f : CyberStyle.HDR_DIVIDER_Y;
        CyberStyle.drawWidgetHeaderAt(ctx, c, w, headerBase, headerDiv, CyberStyle.HDR_TEXT_SIZE,
                "DATA SHARD // QR",
                true, CyberStyle.RED,
                true, dotCol,
                badge, revealed ? CyberStyle.CYAN : CyberStyle.MUTED,
                true);

        float bodyTop = headerDiv + 16f;
        float footerY = h - 22f;
        float bodyBot = footerY - 28f;
        float bodyH = bodyBot - bodyTop;

        // --- LEFT QR FRAME WITH CRIMSON TARGET BRACKETS ---
        float qrBoxSize = Math.min(326f, bodyH - 6f);
        float qrLeft = 40f;
        float qrTop = bodyTop + (bodyH - qrBoxSize) * 0.5f;
        float qrRight = qrLeft + qrBoxSize;
        float qrBot = qrTop + qrBoxSize;

        drawQrBrackets(c, qrLeft, qrTop, qrRight, qrBot);

        float innerPad = 14f;
        RectF qrRect = new RectF(qrLeft + innerPad, qrTop + innerPad, qrRight - innerPad, qrBot - innerPad);
        if (!hasShard) {
            drawEmptyQrPlaceholder(ctx, c, qrRect);
        } else if (!revealed) {
            drawMaskedQrPlaceholder(ctx, c, qrRect);
        } else {
            boolean[][] mat = QrMatrixEncoder.encode(shard.toWifiQrPayload());
            if (mat != null) {
                drawCyberQrMatrix(c, qrRect, mat, CyberStyle.CYAN, 0xFF050912);
            } else {
                drawEmptyQrPlaceholder(ctx, c, qrRect);
            }
        }

        // --- RIGHT TELEMETRY & ACTION COLUMN ---
        float rx0 = qrRight + 38f;
        float rx1 = w - 36f;
        float rw = rx1 - rx0;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        if (!hasShard) {
            p.setTypeface(CyberStyle.fontBold(ctx));
            p.setTextSize(46f);
            p.setColor(CyberStyle.TEXT);
            c.drawText("SHARE HOTSPOT / WI-FI", rx0, bodyTop + 48f, p);

            p.setTypeface(CyberStyle.fontMedium(ctx));
            p.setTextSize(23f);
            p.setColor(CyberStyle.MUTED);
            c.drawText("NO SHARD CONFIGURED YET", rx0, bodyTop + 86f, p);
            c.drawText("ADD YOUR HOTSPOT OR WI-FI TO GENERATE A SCANNABLE QR.", rx0, bodyTop + 120f, p);

            drawActionButton(ctx, c, rx0, bodyBot - 64f, rx1, bodyBot, "SETUP DATA SHARD", true);
        } else {
            // Headline: SHARE HOTSPOT / SHARE WI-FI
            p.setTypeface(CyberStyle.fontBold(ctx));
            p.setTextSize(compact ? 42f : 48f);
            p.setLetterSpacing(0.03f);
            p.setColor(CyberStyle.TEXT);
            c.drawText(shard.displayHeadline(), rx0, bodyTop + 42f, p);

            // Multi-shard switcher indicator (e.g. 1 / 2)
            if (totalShards > 1) {
                p.setTypeface(CyberStyle.fontSemiBold(ctx));
                p.setTextSize(21f);
                p.setTextAlign(Paint.Align.RIGHT);
                p.setColor(CyberStyle.MUTED);
                c.drawText((activeIdx + 1) + " / " + totalShards + "  ↻", rx1, bodyTop + 36f, p);
                p.setTextAlign(Paint.Align.LEFT);
            }

            // Network caption + SSID
            p.setTypeface(CyberStyle.fontMedium(ctx));
            p.setTextSize(20f);
            p.setLetterSpacing(0.07f);
            p.setColor(CyberStyle.MUTED);
            c.drawText(shard.networkCaption(), rx0, bodyTop + 78f, p);

            p.setTypeface(CyberStyle.fontSemiBold(ctx));
            p.setTextSize(32f);
            p.setLetterSpacing(0.03f);
            p.setColor(CyberStyle.CYAN);
            c.drawText(clip(shard.ssid, p, rw), rx0, bodyTop + 114f, p);

            Paint div = new Paint();
            div.setColor(CyberStyle.CONTROL);
            c.drawRect(rx0, bodyTop + 128f, rx1, bodyTop + 130f, div);

            // Privacy / Countdown / Encryption status row
            float statusTop = bodyTop + 158f;
            float barY = statusTop + 42f;
            float barW = rw - 138f;

            if (shard.autoHideMin > 0 && revealed) {
                long rem = Math.max(0L, QrShardStore.revealedUntilMs(ctx) - System.currentTimeMillis());
                long dur = Math.max(1L, QrShardStore.revealedDurationMs(ctx));
                float frac = Math.max(0.05f, Math.min(1f, (float) rem / (float) dur));

                p.setTypeface(CyberStyle.fontMedium(ctx));
                p.setTextSize(19f);
                p.setColor(CyberStyle.MUTED);
                c.drawText("AUTO-HIDE ACTIVE", rx0, statusTop, p);

                p.setTypeface(CyberStyle.fontBold(ctx));
                p.setTextSize(30f);
                p.setColor(CyberStyle.TEXT);
                c.drawText("~" + QrShardStore.formatCountdown(rem), rx0, statusTop + 32f, p);

                CyberStyle.drawSegmentedBar(c, rx0, barY, barW, 13f, 14, frac, CyberStyle.CYAN);
                drawAutoHideTag(ctx, c, rx1, statusTop + 26f, "AUTO-HIDE", CyberStyle.RED);
            } else if (shard.autoHideMin > 0) {
                p.setTypeface(CyberStyle.fontMedium(ctx));
                p.setTextSize(19f);
                p.setColor(CyberStyle.MUTED);
                c.drawText("PRIVACY SHIELD", rx0, statusTop, p);

                p.setTypeface(CyberStyle.fontBold(ctx));
                p.setTextSize(29f);
                p.setColor(CyberStyle.RED);
                c.drawText("MASKED // " + shard.autoHideMin + " MIN TIMER", rx0, statusTop + 32f, p);

                CyberStyle.drawSegmentedBar(c, rx0, barY, barW, 13f, 14, 0f, CyberStyle.CONTROL);
                drawAutoHideTag(ctx, c, rx1, statusTop + 26f, "LOCKED", CyberStyle.MUTED);
            } else {
                p.setTypeface(CyberStyle.fontMedium(ctx));
                p.setTextSize(19f);
                p.setColor(CyberStyle.MUTED);
                c.drawText("SIGNAL READY", rx0, statusTop, p);

                p.setTypeface(CyberStyle.fontBold(ctx));
                p.setTextSize(29f);
                p.setColor(CyberStyle.TEXT);
                c.drawText("LIVE QR // READY TO SCAN", rx0, statusTop + 32f, p);

                CyberStyle.drawSegmentedBar(c, rx0, barY, barW, 13f, 14, 1f, CyberStyle.CYAN);
                drawAutoHideTag(ctx, c, rx1, statusTop + 26f, "VISIBLE", CyberStyle.CYAN);
            }

            // Wide bottom action button
            String btnText;
            boolean highlight;
            if (shard.autoHideMin > 0) {
                btnText = revealed ? "HIDE QR SHARD" : "TAP TO SHOW";
                highlight = !revealed;
            } else {
                btnText = "FULLSCREEN SCAN";
                highlight = true;
            }
            drawActionButton(ctx, c, rx0, bodyBot - 62f, rx1, bodyBot, btnText, highlight);
        }

        // --- BOTTOM MICRO FOOTER ---
        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(19f);
        p.setLetterSpacing(0.06f);
        p.setColor(CyberStyle.MUTED);
        String enc = hasShard ? ("ENCRYPTION // " + shard.encryptionLabel()) : "LOCAL ONLY // OFFLINE QR";
        c.drawText(enc, 36f, footerY, p);

        p.setTextAlign(Paint.Align.RIGHT);
        p.setColor(CyberStyle.CYAN);
        String rightFoot = !hasShard
                ? "TAP TO CONFIGURE"
                : (totalShards > 1 ? "TAP QR TO SCAN  •  TAP NAME TO SWITCH" : "TAP QR FOR FULLSCREEN SCAN");
        c.drawText(rightFoot, w - 36f, footerY, p);
        p.setTextAlign(Paint.Align.LEFT);

        return bmp;
    }

    private static void drawQrBrackets(Canvas c, float x0, float y0, float x1, float y1) {
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(0xE8050912);
        c.drawRoundRect(x0 + 4f, y0 + 4f, x1 - 4f, y1 - 4f, 6f, 6f, bg);

        Paint br = new Paint(Paint.ANTI_ALIAS_FLAG);
        br.setStyle(Paint.Style.STROKE);
        br.setStrokeWidth(4.5f);
        br.setColor(CyberStyle.RED);
        float len = 34f;
        // Top-left
        c.drawLine(x0, y0 + len, x0, y0, br);
        c.drawLine(x0, y0, x0 + len, y0, br);
        // Top-right
        c.drawLine(x1 - len, y0, x1, y0, br);
        c.drawLine(x1, y0, x1, y0 + len, br);
        // Bottom-left
        c.drawLine(x0, y1 - len, x0, y1, br);
        c.drawLine(x0, y1, x0 + len, y1, br);
        // Bottom-right
        c.drawLine(x1 - len, y1, x1, y1, br);
        c.drawLine(x1, y1, x1, y1 - len, br);
    }

    /** Draws a sharp, standards-compliant QR matrix with full 2-module quiet zone for instant scanning. */
    static void drawCyberQrMatrix(Canvas c, RectF rect, boolean[][] mat, int fgColor, int bgColor) {
        int n = mat.length;
        int quiet = 2;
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

    private static void drawMaskedQrPlaceholder(Context ctx, Canvas c, RectF r) {
        Paint cellP = new Paint();
        int grid = 15;
        float step = r.width() / grid;
        for (int y = 0; y < grid; y++) {
            for (int x = 0; x < grid; x++) {
                boolean finder = (x < 4 && y < 4) || (x >= grid - 4 && y < 4) || (x < 4 && y >= grid - 4);
                boolean lit = finder || (((x * 17 + y * 31 + x * y) & 3) == 0);
                if (!lit) continue;
                cellP.setColor(finder ? 0x5500E5FF : 0x336B7488);
                c.drawRect(r.left + x * step + 2f, r.top + y * step + 2f,
                        r.left + (x + 1) * step - 2f, r.top + (y + 1) * step - 2f, cellP);
            }
        }
        // Centered shield / lock badge
        float cx = r.centerX(), cy = r.centerY();
        Path shield = CyberStyle.chamferPath(cx - 58f, cy - 42f, cx + 58f, cy + 42f, 10f);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(0xEE080E1B);
        c.drawPath(shield, bg);
        bg.setStyle(Paint.Style.STROKE);
        bg.setStrokeWidth(2.4f);
        bg.setColor(CyberStyle.CYAN);
        c.drawPath(shield, bg);

        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTypeface(CyberStyle.fontBold(ctx));
        tp.setTextSize(26f);
        tp.setLetterSpacing(0.08f);
        tp.setColor(CyberStyle.CYAN);
        c.drawText("LOCKED", cx, cy + 2f, tp);

        tp.setTypeface(CyberStyle.fontMedium(ctx));
        tp.setTextSize(17f);
        tp.setColor(CyberStyle.MUTED);
        c.drawText("TAP TO SHOW", cx, cy + 26f, tp);
    }

    private static void drawEmptyQrPlaceholder(Context ctx, Canvas c, RectF r) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2f);
        p.setColor(0x5500E5FF);
        c.drawRect(r.left + 12f, r.top + 12f, r.right - 12f, r.bottom - 12f, p);

        p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(28f);
        p.setColor(CyberStyle.CYAN);
        c.drawText("QR SHARD", r.centerX(), r.centerY() - 4f, p);
        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(19f);
        p.setColor(CyberStyle.MUTED);
        c.drawText("TAP TO SETUP", r.centerX(), r.centerY() + 26f, p);
    }

    private static void drawAutoHideTag(Context ctx, Canvas c, float rightX, float baselineY,
                                        String text, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(CyberStyle.fontSemiBold(ctx));
        p.setTextSize(19f);
        p.setLetterSpacing(0.06f);
        p.setTextAlign(Paint.Align.RIGHT);
        p.setColor(color);
        c.drawText(text, rightX, baselineY, p);
    }

    private static void drawActionButton(Context ctx, Canvas c,
                                         float x0, float y0, float x1, float y1,
                                         String label, boolean primaryCyan) {
        Path btn = CyberStyle.chamferPath(x0, y0, x1, y1, 10f);
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(primaryCyan ? 0x2600E5FF : 0x24FF2D55);
        c.drawPath(btn, fill);

        Paint st = new Paint(Paint.ANTI_ALIAS_FLAG);
        st.setStyle(Paint.Style.STROKE);
        st.setStrokeWidth(2.4f);
        st.setColor(primaryCyan ? CyberStyle.CYAN : CyberStyle.RED);
        c.drawPath(btn, st);

        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTypeface(CyberStyle.fontBold(ctx));
        tp.setTextSize(26f);
        tp.setLetterSpacing(0.10f);
        tp.setColor(primaryCyan ? CyberStyle.TEXT : CyberStyle.RED);
        c.drawText(label, (x0 + x1) * 0.5f, (y0 + y1) * 0.5f + 9f, tp);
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
