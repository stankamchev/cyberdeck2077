package io.stambeto.cyberdeck2077;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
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
import android.widget.RemoteViews;
import java.util.Locale;

/** DOCK // CYBERDECK BAR (4x1): 5-slot neon-bloom chamfered app dock with customizable apps. */
public final class DockWidgetProvider extends AppWidgetProvider {
    static final String ACTION_LAUNCH = "io.stambeto.cyberdeck2077.DOCK_LAUNCH";
    static final String EXTRA_SLOT = "slot";

    private static final int[] SLOT_IDS = {
            R.id.dock_slot_0, R.id.dock_slot_1, R.id.dock_slot_2, R.id.dock_slot_3, R.id.dock_slot_4
    };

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
        if ("io.stambeto.cyberdeck2077.REFRESH_ALL".equals(action)) {
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, DockWidgetProvider.class));
            updateAll(ctx, mgr, ids);
        }
    }

    static void updateAll(Context ctx, AppWidgetManager mgr, int[] ids) {
        if (ids == null || ids.length == 0) return;
        for (int id : ids) {
            float[] dp = CyberStyle.resolveWidgetDp(ctx, mgr.getAppWidgetOptions(id), 350f, 72f);
            int W = 1040;
            int H = Math.max(195, Math.min(265, Math.round(W * (dp[1] / Math.max(120f, dp[0])))));
            Bitmap bmp = render(ctx, W, H);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_dock);
            rv.setImageViewBitmap(R.id.img_dock_bg, bmp);
            for (int i = 0; i < DockStore.SLOT_COUNT; i++) {
                Intent tap = new Intent(ctx, DockLaunchActivity.class)
                        .setAction(ACTION_LAUNCH + "_" + i)
                        .putExtra(EXTRA_SLOT, i)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
                PendingIntent pi = PendingIntent.getActivity(ctx, 1400 + i, tap,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                rv.setOnClickPendingIntent(SLOT_IDS[i], pi);
            }
            mgr.updateAppWidget(id, rv);
        }
    }

    static Bitmap render(Context ctx) {
        return render(ctx, 1040, 212);
    }

    static Bitmap render(Context ctx, int W, int H) {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        // Outer sleek full-fill asymmetric 45° chamfered dock housing matching active palette
        CyberStyle.drawHudPanelMk2(c, W, H, 2.0f, 26f);

        // 5 Asymmetric Chamfered App Slots filling full 4x1 bar cleanly
        int activeSlot = DockStore.activeSlot(ctx);
        float marginX = 20f;
        float gap = 12f;
        float slotW = (W - marginX * 2f - gap * (DockStore.SLOT_COUNT - 1)) / DockStore.SLOT_COUNT;
        float y0 = 16f;
        float y1 = H - 16f;

        Paint idxPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        idxPaint.setTypeface(CyberStyle.fontMedium(ctx));
        idxPaint.setTextSize(18f);
        idxPaint.setTextAlign(Paint.Align.RIGHT);

        Paint lblPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        lblPaint.setTypeface(CyberStyle.fontSemiBold(ctx));
        lblPaint.setTextAlign(Paint.Align.CENTER);
        lblPaint.setLetterSpacing(0.08f);

        for (int i = 0; i < DockStore.SLOT_COUNT; i++) {
            float x0 = marginX + i * (slotW + gap);
            float x1 = x0 + slotW;
            float cx = (x0 + x1) * 0.5f;
            boolean active = (i == activeSlot);
            String pkg = DockStore.slotPackage(ctx, i);
            String label = DockStore.slotLabel(ctx, i);

            Path tile = CyberStyle.chamferPath(x0, y0, x1, y1, 14f);

            if (active) {
                // Sheet 04 active state: double Neon Crimson outer glow + Cyber Cyan inner chamfer + radial bloom
                Paint tileFill = new Paint(Paint.ANTI_ALIAS_FLAG);
                tileFill.setShader(new LinearGradient(x0, y0, x0, y1, 0xEE111E33, 0xEE080D1A, Shader.TileMode.CLAMP));
                c.drawPath(tile, tileFill);

                c.save();
                c.clipPath(tile);
                Paint bloom = new Paint(Paint.ANTI_ALIAS_FLAG);
                bloom.setShader(new RadialGradient(cx, (y0 + y1) * 0.5f, slotW * 0.72f,
                        new int[]{0x425EF6FF, 0x22EC6458, 0x00000000},
                        new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
                c.drawRect(x0, y0, x1, y1, bloom);
                c.restore();

                // Outer Crimson neon bloom
                CyberStyle.drawGlowPath(c, tile, CyberStyle.RED, 3.2f, 11f, 195);

                // Inner crisp Cyan chamfer frame
                Path innerTile = CyberStyle.chamferPath(x0 + 5f, y0 + 5f, x1 - 5f, y1 - 5f, 11f);
                CyberStyle.drawGlowPath(c, innerTile, CyberStyle.CYAN, 1.8f, 5f, 120);

                // Subtle crimson corner accents on left/right center edges
                Paint sideTick = new Paint(Paint.ANTI_ALIAS_FLAG);
                sideTick.setColor(CyberStyle.RED);
                float midY = (y0 + y1) * 0.5f;
                c.drawRect(x0 - 2f, midY - 18f, x0 + 3f, midY + 18f, sideTick);
                c.drawRect(x1 - 3f, midY - 18f, x1 + 2f, midY + 18f, sideTick);
            } else {
                // Sleek recessed dark-glass tile with thin cyan hairline
                CyberStyle.drawGlassCard(c, x0, y0, x1, y1, 14f,
                        0xDD0B1424, 0xDD060A14, 0x665EF6FF, 1.8f, false, 0);
            }

            // Micro slot number ("01" .. "05") top-right
            idxPaint.setColor(active ? CyberStyle.RED : 0x887B91AE);
            c.drawText(String.format(Locale.US, "%02d", i + 1), x1 - 14f, y0 + 26f, idxPaint);

            // Icon centered proportionally inside tile
            float iconCy = y0 + (y1 - y0) * 0.43f;
            float iconR = Math.min(31f, (y1 - y0) * 0.175f);
            if (DockStore.isBuiltin(pkg)) {
                drawBuiltinVectorIcon(c, pkg, cx, iconCy, iconR, active);
            } else if (!drawAppIconTinted(ctx, c, pkg, cx, iconCy, iconR * 1.95f, active)) {
                drawBuiltinVectorIcon(c, DockStore.BUILTIN_SETTINGS, cx, iconCy, iconR, active);
            }

            // Label centered near bottom
            float lblSize = 23f;
            lblPaint.setTextSize(lblSize);
            while (lblPaint.measureText(label) > slotW - 22f && lblSize > 16f) {
                lblSize -= 1f;
                lblPaint.setTextSize(lblSize);
            }
            lblPaint.setColor(active ? CyberStyle.TEXT : CyberStyle.MUTED);
            c.drawText(label, cx, y1 - 24f, lblPaint);

            // Bottom micro indicator bar
            Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
            bar.setColor(active ? CyberStyle.CYAN : 0x445EF6FF);
            c.drawRect(cx - 28f, y1 - 11f, cx + 28f, y1 - 8f, bar);
        }

        return bmp;
    }

    private static void drawBuiltinVectorIcon(Canvas c, String kind, float cx, float cy, float r, boolean active) {
        int col = active ? CyberStyle.CYAN : 0xCC7ADCF0;
        float glowR = active ? 8f : 4f;
        int glowA = active ? 185 : 95;

        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setStyle(Paint.Style.STROKE);
        glow.setStrokeWidth(active ? 5.2f : 4.2f);
        glow.setStrokeCap(Paint.Cap.ROUND);
        glow.setStrokeJoin(Paint.Join.ROUND);
        glow.setColor((CyberStyle.CYAN & 0x00FFFFFF) | (glowA << 24));
        glow.setMaskFilter(new BlurMaskFilter(glowR, BlurMaskFilter.Blur.NORMAL));

        Paint core = new Paint(Paint.ANTI_ALIAS_FLAG);
        core.setStyle(Paint.Style.STROKE);
        core.setStrokeWidth(3.0f);
        core.setStrokeCap(Paint.Cap.ROUND);
        core.setStrokeJoin(Paint.Join.ROUND);
        core.setColor(col);

        if (DockStore.BUILTIN_PHONE.equals(kind)) {
            Path p = new Path();
            p.moveTo(cx - r * 0.56f, cy - r * 0.72f);
            p.lineTo(cx - r * 0.24f, cy - r * 0.72f);
            p.lineTo(cx - r * 0.12f, cy - r * 0.30f);
            p.lineTo(cx - r * 0.32f, cy - r * 0.10f);
            p.quadTo(cx - r * 0.16f, cy + r * 0.22f, cx + r * 0.14f, cy + r * 0.34f);
            p.lineTo(cx + r * 0.34f, cy + r * 0.14f);
            p.lineTo(cx + r * 0.72f, cy + r * 0.28f);
            p.lineTo(cx + r * 0.72f, cy + r * 0.58f);
            p.quadTo(cx + r * 0.70f, cy + r * 0.78f, cx + r * 0.42f, cy + r * 0.76f);
            p.quadTo(cx - r * 0.45f, cy + r * 0.62f, cx - r * 0.72f, cy - r * 0.42f);
            p.quadTo(cx - r * 0.74f, cy - r * 0.70f, cx - r * 0.56f, cy - r * 0.72f);
            p.close();
            c.drawPath(p, glow);
            c.drawPath(p, core);
        } else if (DockStore.BUILTIN_BROWSER.equals(kind)) {
            float gr = r * 0.86f;
            c.drawCircle(cx, cy, gr, glow);
            c.drawCircle(cx, cy, gr, core);
            RectF meridian = new RectF(cx - gr * 0.48f, cy - gr, cx + gr * 0.48f, cy + gr);
            c.drawOval(meridian, core);
            c.drawLine(cx - gr, cy, cx + gr, cy, core);
            c.drawLine(cx - gr * 0.86f, cy - gr * 0.44f, cx + gr * 0.86f, cy - gr * 0.44f, core);
            c.drawLine(cx - gr * 0.86f, cy + gr * 0.44f, cx + gr * 0.86f, cy + gr * 0.44f, core);
        } else if (DockStore.BUILTIN_MESSAGES.equals(kind)) {
            float w = r * 0.92f, h = r * 0.68f;
            Path p = new Path();
            p.moveTo(cx - w, cy - h);
            p.lineTo(cx + w, cy - h);
            p.lineTo(cx + w, cy + h * 0.68f);
            p.lineTo(cx - w * 0.22f, cy + h * 0.68f);
            p.lineTo(cx - w * 0.68f, cy + h * 1.15f);
            p.lineTo(cx - w * 0.58f, cy + h * 0.68f);
            p.lineTo(cx - w, cy + h * 0.68f);
            p.close();
            c.drawPath(p, glow);
            c.drawPath(p, core);
            // Message chevron lines inside
            c.drawLine(cx - w * 0.65f, cy - h * 0.55f, cx, cy + h * 0.05f, core);
            c.drawLine(cx + w * 0.65f, cy - h * 0.55f, cx, cy + h * 0.05f, core);
        } else if (DockStore.BUILTIN_CAMERA.equals(kind)) {
            float w = r * 0.94f, h = r * 0.68f;
            Path body = new Path();
            body.moveTo(cx - w, cy - h * 0.58f);
            body.lineTo(cx - w * 0.46f, cy - h * 0.58f);
            body.lineTo(cx - w * 0.30f, cy - h * 1.0f);
            body.lineTo(cx + w * 0.30f, cy - h * 1.0f);
            body.lineTo(cx + w * 0.46f, cy - h * 0.58f);
            body.lineTo(cx + w, cy - h * 0.58f);
            body.lineTo(cx + w, cy + h);
            body.lineTo(cx - w, cy + h);
            body.close();
            c.drawPath(body, glow);
            c.drawPath(body, core);
            c.drawCircle(cx, cy + h * 0.18f, r * 0.38f, glow);
            c.drawCircle(cx, cy + h * 0.18f, r * 0.38f, core);
            Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
            dot.setColor(CyberStyle.RED);
            c.drawCircle(cx + w * 0.65f, cy - h * 0.25f, 3.5f, dot);
        } else {
            // Precision cyberpunk gear icon
            float rOut = r * 0.88f, rBase = r * 0.64f, rHole = r * 0.32f;
            Path gear = new Path();
            int teeth = 8;
            for (int i = 0; i < teeth; i++) {
                double a0 = Math.toRadians(i * 45.0 - 11.0);
                double a1 = Math.toRadians(i * 45.0 + 11.0);
                double a2 = Math.toRadians(i * 45.0 + 18.0);
                double a3 = Math.toRadians((i + 1) * 45.0 - 18.0);
                float x0 = cx + (float) Math.cos(a0) * rOut;
                float y0 = cy + (float) Math.sin(a0) * rOut;
                if (i == 0) gear.moveTo(x0, y0);
                else gear.lineTo(x0, y0);
                gear.lineTo(cx + (float) Math.cos(a1) * rOut, cy + (float) Math.sin(a1) * rOut);
                gear.lineTo(cx + (float) Math.cos(a2) * rBase, cy + (float) Math.sin(a2) * rBase);
                gear.lineTo(cx + (float) Math.cos(a3) * rBase, cy + (float) Math.sin(a3) * rBase);
            }
            gear.close();
            c.drawPath(gear, glow);
            c.drawPath(gear, core);
            c.drawCircle(cx, cy, rHole, core);
        }
    }

    private static boolean drawAppIconTinted(Context ctx, Canvas c, String pkg,
                                             float cx, float cy, float size, boolean active) {
        try {
            PackageManager pm = ctx.getPackageManager();
            Drawable d = pm.getApplicationIcon(pkg);
            if (d == null) return false;
            int s = Math.max(48, Math.round(size));
            Bitmap raw = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
            Canvas ic = new Canvas(raw);
            boolean tintable = false;
            if (Build.VERSION.SDK_INT >= 26 && d instanceof AdaptiveIconDrawable) {
                AdaptiveIconDrawable aid = (AdaptiveIconDrawable) d;
                Drawable glyph = (Build.VERSION.SDK_INT >= 33 && aid.getMonochrome() != null)
                        ? aid.getMonochrome()
                        : aid.getForeground();
                if (glyph != null) {
                    int pad = Math.round(s * 0.14f);
                    glyph.setBounds(-pad, -pad, s + pad, s + pad);
                    glyph.draw(ic);
                    tintable = true;
                } else {
                    d.setBounds(0, 0, s, s);
                    d.draw(ic);
                }
            } else {
                d.setBounds(0, 0, s, s);
                d.draw(ic);
            }

            // Opaque-coverage guard: prevent full-bleed opaque icons from turning into solid cyan squares
            int[] pixels = new int[s * s];
            raw.getPixels(pixels, 0, s, 0, 0, s, s);
            int opaque = 0;
            for (int px : pixels) {
                if (((px >>> 24) & 0xFF) > 25) opaque++;
            }
            float coverage = (float) opaque / (float) pixels.length;

            if (tintable && coverage > 0.02f && coverage < 0.72f) {
                Bitmap alpha = raw.extractAlpha();
                if (active) {
                    Paint g = new Paint(Paint.ANTI_ALIAS_FLAG);
                    g.setColor(0x995EF6FF);
                    g.setMaskFilter(new BlurMaskFilter(7f, BlurMaskFilter.Blur.NORMAL));
                    c.drawBitmap(alpha, cx - s * 0.5f, cy - s * 0.5f, g);
                }
                Paint tint = new Paint(Paint.ANTI_ALIAS_FLAG);
                tint.setColorFilter(new PorterDuffColorFilter(active ? CyberStyle.CYAN : 0xCC8CE4F6, PorterDuff.Mode.SRC_IN));
                c.drawBitmap(alpha, cx - s * 0.5f, cy - s * 0.5f, tint);
                alpha.recycle();
            } else {
                // Full-bleed artwork -> draw crisp rounded icon with subtle HUD rim
                Bitmap full = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
                Canvas fc = new Canvas(full);
                d.setBounds(0, 0, s, s);
                d.draw(fc);
                float half = s * 0.5f;
                RectF dst = new RectF(cx - half, cy - half, cx + half, cy + half);
                c.save();
                Path clip = new Path();
                clip.addRoundRect(dst, s * 0.22f, s * 0.22f, Path.Direction.CW);
                c.clipPath(clip);
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
                if (!active) p.setAlpha(215);
                c.drawBitmap(full, null, dst, p);
                c.restore();
                Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
                rim.setStyle(Paint.Style.STROKE);
                rim.setStrokeWidth(active ? 2.2f : 1.4f);
                rim.setColor(active ? CyberStyle.CYAN : 0x885EF6FF);
                c.drawRoundRect(dst, s * 0.22f, s * 0.22f, rim);
                full.recycle();
            }
            raw.recycle();
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
