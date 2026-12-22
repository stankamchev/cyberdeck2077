package io.stambeto.cyberdeck2077;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Bundle;
import android.widget.RemoteViews;

/**
 * NETRUNNER ID // NC 2077 — MK.II Armored Suite (Picture 14):
 * Armored obsidian identity banner with crimson/cyan tech accent rail, glowing security core badge,
 * two-pass neon chromatic callsign, and hardware/OS credential strip.
 */
public class NameplateWidgetProvider extends AppWidgetProvider {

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
    public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        if (intent != null && "io.stambeto.cyberdeck2077.REFRESH_ALL".equals(intent.getAction())) {
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, NameplateWidgetProvider.class));
            updateAll(ctx, mgr, ids);
        }
    }

    static void updateAll(Context ctx, AppWidgetManager mgr, int[] ids) {
        if (ids == null || ids.length == 0) return;
        Intent launch = new Intent(ctx, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(ctx, 100, launch,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        for (int id : ids) {
            float[] dp = CyberStyle.resolveWidgetDp(ctx, mgr.getAppWidgetOptions(id), 350f, 72f);
            int W = 1000;
            int H = Math.max(185, Math.min(265, Math.round(W * (dp[1] / Math.max(120f, dp[0])))));
            Bitmap bmp = render(ctx, W, H);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_nameplate);
            rv.setImageViewBitmap(R.id.img_nameplate, bmp);
            rv.setOnClickPendingIntent(R.id.root_nameplate, pi);
            mgr.updateAppWidget(id, rv);
        }
    }

    static Bitmap render(Context ctx) {
        return render(ctx, 1000, 212);
    }

    static Bitmap render(Context ctx, int W, int H) {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        // 1. MK.II Armored Obsidian Chassis
        CyberStyle.drawHudPanelMk2(c, W, H, 5.5f, 20f);

        // Subtle top & bottom glowing Cyber Cyan accent rails (Picture 14 signature)
        drawTopBottomCyanRails(c, W, H);

        // 2. Compact MK.II Header
        float hdrBase = Math.max(36f, Math.min(44f, H * 0.19f));
        float hdrDiv = hdrBase + 10f;
        drawMk2IdHeader(ctx, c, W, hdrBase, hdrDiv);

        float footDivY = H - Math.max(39f, Math.min(44f, H * 0.18f));
        float footY = H - 18f;
        float stageTop = hdrDiv + 6f;
        float stageBot = footDivY - 6f;
        float stageH = Math.max(78f, stageBot - stageTop);

        // 3. Tactical background corner brackets & right circular HUD reticle (Picture 14)
        drawStageDecor(c, 28f, stageTop + 2f, W - 28f, stageBot - 2f);

        // 4. Left [SECURE_CORE] crimson warning triangle module
        float secCx = 84f;
        float secCy = (stageTop + stageBot) * 0.5f;
        drawSecureCoreBadge(ctx, c, secCx, secCy, stageH);

        // 5. Central Armored Obsidian Callsign Banner Plate
        float plateX0 = 144f;
        float plateX1 = W - 40f;
        float plateY0 = stageTop + Math.max(4f, stageH * 0.05f);
        float plateY1 = stageBot - Math.max(4f, stageH * 0.05f);
        float plateH = plateY1 - plateY0;

        CyberStyle.drawGlassCard(c, plateX0, plateY0, plateX1, plateY1, 12f,
                0xE60B1626, 0xEE050A14, 0x993E6A8F, 1.8f, true, CyberStyle.CYAN);

        // Iconic Left Glowing Crimson & Cyan Tech Accent Bar on banner edge
        float barX0 = plateX0 + 3f;
        float barX1 = plateX0 + 11.5f;
        float barY0 = plateY0 + 10f;
        float barY1 = plateY1 - 10f;
        float splitY = barY0 + (barY1 - barY0) * 0.72f;

        Paint redGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        redGlow.setColor(0xAAFF2D55);
        redGlow.setMaskFilter(new BlurMaskFilter(7f, BlurMaskFilter.Blur.NORMAL));
        c.drawRect(barX0 - 1f, barY0, barX1 + 1f, splitY - 4f, redGlow);
        Paint barCore = new Paint(Paint.ANTI_ALIAS_FLAG);
        barCore.setColor(CyberStyle.RED);
        c.drawRect(barX0, barY0, barX1, splitY - 4f, barCore);

        Paint cyanGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        cyanGlow.setColor(0xAA00E5FF);
        cyanGlow.setMaskFilter(new BlurMaskFilter(6f, BlurMaskFilter.Blur.NORMAL));
        c.drawRect(barX0 - 1f, splitY + 2f, barX1 + 1f, barY1, cyanGlow);
        barCore.setColor(CyberStyle.CYAN);
        c.drawRect(barX0, splitY + 2f, barX1, barY1, barCore);

        // Subtle right interior diagonal micro-stripes inside callsign plate
        if (plateH >= 74f) {
            CyberStyle.drawHazardStripes(c, plateX1 - 66f, plateY0 + 9f, plateX1 - 16f, plateY0 + 16f,
                    0x8800E5FF, 5.5f);
        }

        // Giant Glowing Cyberpunk Callsign (chromatic edge + dual-pass holographic neon glow)
        String name = CyberStyle.callsign(ctx);
        Paint title = new Paint(Paint.ANTI_ALIAS_FLAG);
        title.setTypeface(CyberStyle.fontBold(ctx));
        float targetSz = Math.min(plateH * 0.94f, name.length() > 10 ? 84f : 108f);
        title.setTextSize(targetSz);
        title.setLetterSpacing(0.14f);
        float maxNameW = (plateX1 - plateX0) - 62f;
        while (title.measureText(name) > maxNameW && targetSz > 38f) {
            targetSz -= 2f;
            title.setTextSize(targetSz);
        }
        float textW = title.measureText(name);
        float tx = plateX0 + 24f + Math.max(0f, ((plateX1 - plateX0 - 36f) - textW) * 0.5f);
        float ty = (plateY0 + plateY1) * 0.5f + targetSz * 0.34f;

        // Subtle Picture-14 crimson chromatic right shadow + cyan left edge behind dual-pass neon white text
        Paint chrom = new Paint(title);
        chrom.setColor(0xAAFF2D55);
        c.drawText(name, tx + 2.8f, ty + 1.2f, chrom);
        chrom.setColor(0x8800E5FF);
        c.drawText(name, tx - 2.2f, ty - 0.6f, chrom);
        CyberStyle.drawNeonText(c, name, tx, ty, title,
                0xFFFFFFFF, CyberStyle.CYAN, 18f, 7f, 120, 155);

        // 6. Bottom Identity Metadata Footer Strip
        Paint div = new Paint();
        div.setColor(0x6600E5FF);
        c.drawRect(28f, footDivY, W - 28f, footDivY + 1.6f, div);

        Paint foot = new Paint(Paint.ANTI_ALIAS_FLAG);
        foot.setTypeface(CyberStyle.fontSemiBold(ctx));
        foot.setTextSize(17.5f);
        foot.setLetterSpacing(0.07f);

        String devTag = "[ " + CyberStyle.deviceTag() + " ]";
        CyberStyle.drawNeonText(c, devTag, 32f, footY, foot,
                CyberStyle.CYAN, CyberStyle.CYAN, 8f, 3f, 95, 125);
        float leftEnd = 32f + foot.measureText(devTag);

        float rightEnd = W - 32f;
        float hStripeW = 54f;
        CyberStyle.drawHazardStripes(c, rightEnd - hStripeW, footY - 10.5f, rightEnd, footY - 1.5f,
                CyberStyle.RED, 5.5f);

        String osStr = CyberStyle.osTag();
        foot.setTextAlign(Paint.Align.RIGHT);
        CyberStyle.drawNeonText(c, osStr, rightEnd - hStripeW - 12f, footY, foot,
                0xFFB5D6EC, CyberStyle.CYAN, 7f, 0f, 80, 0);
        float rightStart = (rightEnd - hStripeW - 12f) - foot.measureText(osStr);

        // Center micro-status badge when horizontal clearance is ample (zero collision)
        String accessTag = "ACCESS GRANTED // LEVEL 04";
        Paint accP = new Paint(Paint.ANTI_ALIAS_FLAG);
        accP.setTypeface(CyberStyle.fontSemiBold(ctx));
        accP.setTextSize(16f);
        accP.setLetterSpacing(0.08f);
        accP.setTextAlign(Paint.Align.CENTER);
        float accessW = accP.measureText(accessTag);
        if (rightStart - leftEnd > accessW + 44f) {
            float midCx = (leftEnd + rightStart) * 0.5f;
            CyberStyle.drawNeonText(c, accessTag, midCx, footY, accP,
                    0xFF39FFB6, 0xFF00E5FF, 7f, 3f, 90, 115);
        }

        return bmp;
    }

    private static void drawTopBottomCyanRails(Canvas c, int W, int H) {
        float p = 5.5f;
        float rw = W * 0.22f;
        float rx0 = (W - rw) * 0.5f;
        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setColor(0x9900E5FF);
        glow.setMaskFilter(new BlurMaskFilter(6f, BlurMaskFilter.Blur.NORMAL));
        Paint core = new Paint(Paint.ANTI_ALIAS_FLAG);
        core.setColor(CyberStyle.CYAN);

        c.drawRect(rx0, p - 1.5f, rx0 + rw, p + 4.5f, glow);
        c.drawRect(rx0, p - 1f, rx0 + rw, p + 3.5f, core);

        c.drawRect(rx0, H - p - 4.5f, rx0 + rw, H - p + 1.5f, glow);
        c.drawRect(rx0, H - p - 3.5f, rx0 + rw, H - p + 1f, core);
    }

    private static void drawMk2IdHeader(Context ctx, Canvas c, int w, float baselineY, float dividerY) {
        Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG);
        hp.setTypeface(CyberStyle.fontBold(ctx));
        hp.setLetterSpacing(0.07f);

        float rightCursor = w - 30f;
        float midY = baselineY - 7f;

        // Right-aligned glowing SYS.ONLINE + glowing dot + crimson hazard stripes
        hp.setTextAlign(Paint.Align.RIGHT);
        hp.setTextSize(19.5f);
        String statusText = "SYS.ONLINE";
        CyberStyle.drawNeonText(c, statusText, rightCursor, baselineY, hp,
                CyberStyle.CYAN, CyberStyle.CYAN, 9f, 4f, 110, 145);
        rightCursor -= hp.measureText(statusText) + 12f;

        CyberStyle.drawGlowDot(c, rightCursor - 5f, midY, 5f, CyberStyle.CYAN, 10f);
        rightCursor -= 22f;

        float stripeW = 92f;
        CyberStyle.drawHazardStripes(c, rightCursor - stripeW, midY - 5.5f, rightCursor, midY + 5.5f,
                CyberStyle.RED, 7.5f);
        rightCursor -= (stripeW + 18f);

        // Left-aligned glowing title + inline [CREDENTIALS // SYS_IDENTITY] micro-tag
        hp.setTextAlign(Paint.Align.LEFT);
        hp.setTextSize(22f);
        String title = "NETRUNNER ID // NC 2077";
        CyberStyle.drawNeonText(c, title, 30f, baselineY, hp,
                CyberStyle.CYAN, CyberStyle.CYAN, 10f, 4.5f, 125, 160);

        float afterTitle = 30f + hp.measureText(title) + 16f;
        Paint tag = new Paint(Paint.ANTI_ALIAS_FLAG);
        tag.setTypeface(CyberStyle.fontMedium(ctx));
        tag.setTextSize(13f);
        tag.setLetterSpacing(0.07f);
        tag.setColor(0xFF7D90A8);
        String credTag = "[CREDENTIALS // SYS_IDENTITY]";
        if (afterTitle + tag.measureText(credTag) < rightCursor - 10f) {
            c.drawText(credTag, afterTitle, baselineY - 2f, tag);
        }

        Paint div = new Paint();
        div.setColor(0x6600E5FF);
        c.drawRect(28f, dividerY, w - 28f, dividerY + 1.6f, div);
    }

    private static void drawStageDecor(Canvas c, float x0, float y0, float x1, float y1) {
        // Glowing Cyan tactical corner targeting brackets
        float bl = 13f;
        Paint brk = new Paint(Paint.ANTI_ALIAS_FLAG);
        brk.setStyle(Paint.Style.STROKE);
        brk.setStrokeWidth(2.0f);
        brk.setColor(0xBB00E5FF);
        c.drawLine(x0, y0 + bl, x0, y0, brk); c.drawLine(x0, y0, x0 + bl, y0, brk);
        c.drawLine(x1 - bl, y0, x1, y0, brk); c.drawLine(x1, y0, x1, y0 + bl, brk);
        c.drawLine(x0, y1 - bl, x0, y1, brk); c.drawLine(x0, y1, x0 + bl, y1, brk);
        c.drawLine(x1 - bl, y1, x1, y1, brk); c.drawLine(x1, y1, x1, y1 - bl, brk);

        // Subtle circular HUD reticle arcs peeking at upper-right (Picture 14 motif)
        float rCx = x1 - 76f;
        float rCy = (y0 + y1) * 0.5f;
        float r1 = Math.min(44f, (y1 - y0) * 0.44f);
        Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
        arc.setStyle(Paint.Style.STROKE);
        arc.setStrokeWidth(2.2f);
        arc.setColor(0x3800E5FF);
        c.drawArc(new RectF(rCx - r1, rCy - r1, rCx + r1, rCy + r1), -75f, 150f, false, arc);
        arc.setStrokeWidth(1.3f);
        arc.setColor(0x2800E5FF);
        c.drawArc(new RectF(rCx - r1 - 9f, rCy - r1 - 9f, rCx + r1 + 9f, rCy + r1 + 9f), -50f, 110f, false, arc);
    }

    private static void drawSecureCoreBadge(Context ctx, Canvas c, float cx, float cy, float stageH) {
        float triH = Math.max(26f, Math.min(40f, stageH * 0.34f));
        float triHalfW = triH * 0.62f;
        float triCy = stageH >= 96f ? (cy - 10f) : cy;

        Path tri = new Path();
        tri.moveTo(cx, triCy - triH * 0.56f);
        tri.lineTo(cx + triHalfW, triCy + triH * 0.46f);
        tri.lineTo(cx - triHalfW, triCy + triH * 0.46f);
        tri.close();

        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setColor(0x99FF2D55);
        glow.setMaskFilter(new BlurMaskFilter(9f, BlurMaskFilter.Blur.NORMAL));
        c.drawPath(tri, glow);

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(CyberStyle.RED);
        c.drawPath(tri, fill);

        // Crisp dark exclamation glyph inside crimson warning triangle
        Paint ex = new Paint(Paint.ANTI_ALIAS_FLAG);
        ex.setTypeface(CyberStyle.fontBold(ctx));
        ex.setTextSize(triH * 0.72f);
        ex.setTextAlign(Paint.Align.CENTER);
        ex.setColor(0xFF070C16);
        c.drawText("!", cx, triCy + triH * 0.31f, ex);

        if (stageH >= 92f) {
            Paint tag = new Paint(Paint.ANTI_ALIAS_FLAG);
            tag.setTypeface(CyberStyle.fontSemiBold(ctx));
            tag.setTextSize(12.5f);
            tag.setLetterSpacing(0.05f);
            tag.setTextAlign(Paint.Align.CENTER);
            CyberStyle.drawNeonText(c, "[SECURE_CORE]", cx, triCy + triH * 0.46f + 18f, tag,
                    CyberStyle.RED, CyberStyle.RED, 6f, 0f, 95, 0);
        }
    }
}
