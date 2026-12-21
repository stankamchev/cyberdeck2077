package io.stambeto.cyberdeck2077;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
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
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.RemoteViews;

/** NEURAL LINK // SELECT AI (4x3 -> 4x4): 6-slot Cyberpunk AI launcher that flashes yellow on click. */
public final class NeuralLinkWidgetProvider extends AppWidgetProvider {
    static final String ACTION_LAUNCH = "io.stambeto.cyberdeck2077.NL_LAUNCH";
    static final String EXTRA_SLOT = "slot";

    private static final int W = 1000;
    private static final int H = 1040;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static final class AiSlot {
        final String name;
        final String role;
        final String pkg;
        final String webFallback;

        AiSlot(String name, String role, String pkg, String webFallback) {
            this.name = name;
            this.role = role;
            this.pkg = pkg;
            this.webFallback = webFallback;
        }
    }

    private static final AiSlot[] SLOTS = {
        new AiSlot("PERPLEXITY", "SEARCH",  "ai.perplexity.app.android", "https://www.perplexity.ai/"),
        new AiSlot("GEMINI",     "GOOGLE",  "com.google.android.apps.bard", "https://gemini.google.com/"),
        new AiSlot("CLAUDE",     "WRITE",   "com.anthropic.claude", "https://claude.ai/new"),
        new AiSlot("CHATGPT",    "GENERAL", "com.openai.chatgpt", "https://chatgpt.com/"),
        new AiSlot("MUSE",       "META",    "com.facebook.aura", "https://www.meta.ai/"),
        new AiSlot("GROK",       "LIVE",    "ai.x.grok", "https://grok.com/")
    };

    private static final int[] SLOT_VIEW_IDS = {
        R.id.nl_slot_0, R.id.nl_slot_1, R.id.nl_slot_2,
        R.id.nl_slot_3, R.id.nl_slot_4, R.id.nl_slot_5
    };

    @Override public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        updateAll(ctx, mgr, ids, -1);
    }

    @Override public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager mgr,
                                                    int appWidgetId, Bundle newOptions) {
        super.onAppWidgetOptionsChanged(ctx, mgr, appWidgetId, newOptions);
        updateAll(ctx, mgr, new int[]{appWidgetId}, -1);
    }

    @Override public void onReceive(final Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        String action = intent == null ? null : intent.getAction();
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        final int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, NeuralLinkWidgetProvider.class));

        if (ACTION_LAUNCH.equals(action)) {
            int slot = intent.getIntExtra(EXTRA_SLOT, -1);
            if (slot >= 0 && slot < SLOTS.length) {
                // Flash clicked card glowing electric yellow as it launches!
                updateAll(ctx, mgr, ids, slot);
                launchAiApp(ctx, SLOTS[slot]);

                final Context app = ctx.getApplicationContext();
                MAIN.postDelayed(new Runnable() {
                    @Override public void run() {
                        AppWidgetManager m = AppWidgetManager.getInstance(app);
                        updateAll(app, m,
                                m.getAppWidgetIds(new ComponentName(app, NeuralLinkWidgetProvider.class)), -1);
                    }
                }, 1600L);
            }
        } else if ("io.stambeto.cyberdeck2077.REFRESH_ALL".equals(action)) {
            updateAll(ctx, mgr, ids, -1);
        }
    }

    static int slotCount() {
        return SLOTS.length;
    }

    static void launchSlot(Context ctx, int slot) {
        if (slot >= 0 && slot < SLOTS.length) {
            launchAiApp(ctx, SLOTS[slot]);
        }
    }

    static void launchAiApp(Context ctx, AiSlot slot) {
        try {
            PackageManager pm = ctx.getPackageManager();
            Intent launch = pm.getLaunchIntentForPackage(slot.pkg);
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                ctx.startActivity(launch);
                return;
            }
        } catch (Exception ignored) { }

        try {
            Intent web = new Intent(Intent.ACTION_VIEW, Uri.parse(slot.webFallback));
            web.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(web);
        } catch (Exception ignored) { }
    }

    static void updateAll(Context ctx, AppWidgetManager mgr, int[] ids, int activeSlot) {
        if (ids == null || ids.length == 0) return;

        for (int id : ids) {
            int[] dim = computeDimensions(mgr, id);
            Bitmap panel = render(ctx, dim[0], dim[1], activeSlot);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_neurallink);
            rv.setImageViewBitmap(R.id.img_neurallink, panel);
            for (int i = 0; i < SLOTS.length; i++) {
                Intent act = new Intent(ctx, NeuralLinkLaunchActivity.class)
                        .putExtra(EXTRA_SLOT, i);
                act.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
                PendingIntent pi = PendingIntent.getActivity(ctx, 3300 + i, act,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                rv.setOnClickPendingIntent(SLOT_VIEW_IDS[i], pi);
            }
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
        int outH = Math.max(480, Math.min(1260, Math.round(outW * ratio)));
        return new int[]{outW, outH};
    }

    private static Bitmap render(Context ctx, int w, int h, int activeSlot) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        boolean compact = h < 660;
        float sy = (float) h / (float) H;

        // Clean single-border Neon Crimson outer frame (no thin inner outline)
        CyberStyle.drawHudPanel(c, w, h, 8f, compact ? 18f : 24f, 4.5f);

        // Unified Weather-style header: title at left (x=36), red stripes + cyan dot + [ 01 ] on right
        float headerBase = compact ? 44f : CyberStyle.HDR_BASELINE_Y;
        float headerDiv = compact ? 56f : CyberStyle.HDR_DIVIDER_Y;
        CyberStyle.drawWidgetHeaderAt(ctx, c, w, headerBase, headerDiv, CyberStyle.HDR_TEXT_SIZE,
                "NEURAL LINK // SELECT AI",
                true, CyberStyle.RED,
                true, CyberStyle.CYAN,
                "[ 01 ]", CyberStyle.MUTED,
                true);

        // --- 3 x 2 GRID OF 6 AI CARDS (proportional match to widget_neurallink.xml, never overlapping header) ---
        float[] colX = {34f, 351f, 668f};
        float cardW = 298f;
        float topY = Math.max(headerDiv + 14f, 108f * sy);
        float gapY = compact ? 14f : 20f;
        float botPad = 24f;
        float cardH = (h - topY - botPad - gapY) * 0.5f;
        float[] rowY = {topY, topY + cardH + gapY};

        for (int i = 0; i < SLOTS.length; i++) {
            int col = i % 3;
            int row = i / 3;
            boolean highlighted = (i == activeSlot);
            drawAiCard(ctx, c, colX[col], rowY[row], colX[col] + cardW, rowY[row] + cardH,
                    i, SLOTS[i], highlighted, compact);
        }

        return bmp;
    }

    private static void drawAiCard(Context ctx, Canvas c,
                                   float x0, float y0, float x1, float y1,
                                   int index, AiSlot slot, boolean activeYellow, boolean compact) {
        int accent = activeYellow ? CyberStyle.YELLOW : CyberStyle.CYAN;
        float ch = y1 - y0;
        Path card = CyberStyle.chamferPath(x0, y0, x1, y1, compact ? 12f : 16f);

        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setShader(new LinearGradient(x0, y0, x0, y1,
                activeYellow ? 0xE6221C0A : 0xE00C1524,
                activeYellow ? 0xEB110E05 : 0xEB070D17,
                Shader.TileMode.CLAMP));
        c.drawPath(card, bg);

        float cx = (x0 + x1) * 0.5f;
        float logoY = compact ? (y0 + ch * 0.30f) : (y0 + ch * 0.30f);
        float glowR = compact ? 74f : 114f;

        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setShader(new RadialGradient(cx, logoY, glowR,
                (accent & 0x00FFFFFF) | (activeYellow ? 0x44000000 : 0x2A000000),
                0x00000000, Shader.TileMode.CLAMP));
        c.save();
        c.clipPath(card);
        c.drawCircle(cx, logoY, glowR, glow);
        c.restore();

        Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG);
        bp.setStyle(Paint.Style.STROKE);
        bp.setStrokeWidth(activeYellow ? 3.8f : 2.2f);
        bp.setColor(activeYellow ? CyberStyle.YELLOW : 0xAA00C8E6);
        c.drawPath(card, bp);

        Paint rail = new Paint(Paint.ANTI_ALIAS_FLAG);
        rail.setColor(activeYellow ? CyberStyle.YELLOW : 0xCC00E5FF);
        c.drawRect(x0 - 2f, y0 + ch * 0.36f, x0 + 5f, y0 + ch * 0.64f, rail);
        c.drawRect(x1 - 5f, y0 + ch * 0.36f, x1 + 2f, y0 + ch * 0.64f, rail);

        if (activeYellow && !compact) {
            RectF badge = new RectF(x1 - 126f, y0 + 12f, x1 - 14f, y0 + 40f);
            Paint bFill = new Paint(Paint.ANTI_ALIAS_FLAG);
            bFill.setColor(0xCC241E08);
            c.drawRoundRect(badge, 4f, 4f, bFill);
            bFill.setStyle(Paint.Style.STROKE);
            bFill.setStrokeWidth(1.5f);
            bFill.setColor(CyberStyle.YELLOW);
            c.drawRoundRect(badge, 4f, 4f, bFill);

            Paint bt = new Paint(Paint.ANTI_ALIAS_FLAG);
            bt.setTypeface(CyberStyle.fontSemiBold(ctx));
            bt.setTextSize(17f);
            bt.setLetterSpacing(0.06f);
            bt.setTextAlign(Paint.Align.CENTER);
            bt.setColor(CyberStyle.YELLOW);
            c.drawText("• LINKING", badge.centerX(), badge.centerY() + 6f, bt);
        }

        // --- AI LOGO (scaled cleanly for compact 4x2 vs full 4x3/4x4) ---
        float logoScale = compact ? Math.max(0.56f, ch / 380f) : Math.min(1.05f, ch / 430f);
        c.save();
        c.translate(cx, logoY);
        c.scale(logoScale, logoScale);
        drawAiLogo(ctx, c, 0f, 0f, index, slot.pkg, activeYellow ? CyberStyle.YELLOW : 0xFF7CEEFF);
        c.restore();

        // --- AI TITLE & ROLE (Rajdhani Bold + Rajdhani Medium #A9B4C8) ---
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTypeface(CyberStyle.fontBold(ctx));
        float titleSize = compact
                ? (slot.name.length() >= 9 ? 25f : 28f)
                : (slot.name.length() >= 9 ? 33f : 37f);
        tp.setTextSize(titleSize);
        tp.setLetterSpacing(0.05f);
        tp.setColor(activeYellow ? CyberStyle.YELLOW : CyberStyle.TEXT);
        c.drawText(slot.name, cx, compact ? (y0 + ch * 0.65f) : (y0 + ch * 0.60f), tp);

        tp.setTypeface(CyberStyle.fontMedium(ctx));
        tp.setTextSize(compact ? 17f : 21f);
        tp.setLetterSpacing(0.10f);
        tp.setColor(activeYellow ? 0xFFD9C97A : CyberStyle.MUTED);
        if (!compact) {
            c.drawText(slot.role, cx, y0 + ch * 0.69f, tp);
        }

        // --- BOTTOM "+ NEW CHAT >" FOOTER BAR ---
        float footH = compact ? Math.max(44f, ch * 0.24f) : 74f;
        float fy0 = y1 - footH;
        Paint fDiv = new Paint();
        fDiv.setColor(activeYellow ? 0x66F2E600 : 0x4400E5FF);
        c.drawRect(x0 + 16f, fy0, x1 - 16f, fy0 + 1.5f, fDiv);

        float rowCy = fy0 + footH * 0.5f;
        float plusR = compact ? 11f : 15f;
        RectF plusBox = new RectF(x0 + 22f, rowCy - plusR, x0 + 22f + plusR * 2f, rowCy + plusR);
        Paint pb = new Paint(Paint.ANTI_ALIAS_FLAG);
        pb.setStyle(Paint.Style.STROKE);
        pb.setStrokeWidth(1.8f);
        pb.setColor(activeYellow ? CyberStyle.YELLOW : 0xAA00E5FF);
        c.drawRoundRect(plusBox, 4f, 4f, pb);

        pb.setStrokeWidth(2.2f);
        float pArm = compact ? 5f : 7f;
        c.drawLine(plusBox.centerX() - pArm, plusBox.centerY(), plusBox.centerX() + pArm, plusBox.centerY(), pb);
        c.drawLine(plusBox.centerX(), plusBox.centerY() - pArm, plusBox.centerX(), plusBox.centerY() + pArm, pb);

        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTypeface(CyberStyle.fontSemiBold(ctx));
        tp.setTextSize(compact ? 17f : 21f);
        tp.setLetterSpacing(0.08f);
        tp.setColor(activeYellow ? CyberStyle.YELLOW : CyberStyle.TEXT);
        c.drawText("NEW CHAT", cx + 6f, rowCy + (compact ? 6f : 7f), tp);

        Paint chev = new Paint(Paint.ANTI_ALIAS_FLAG);
        chev.setStyle(Paint.Style.STROKE);
        chev.setStrokeWidth(2.2f);
        chev.setStrokeCap(Paint.Cap.ROUND);
        chev.setStrokeJoin(Paint.Join.ROUND);
        chev.setColor(activeYellow ? CyberStyle.YELLOW : 0xAA00E5FF);
        float chSz = compact ? 6f : 8f;
        Path chP = new Path();
        chP.moveTo(x1 - 32f, rowCy - chSz);
        chP.lineTo(x1 - 24f, rowCy);
        chP.lineTo(x1 - 32f, rowCy + chSz);
        c.drawPath(chP, chev);
    }

    private static void drawAiLogo(Context ctx, Canvas c, float cx, float cy,
                                   int index, String pkg, int color) {
        if (index == 4) {
            // MUSE (Meta): draw the ACTUAL Muse app icon straight from the user's phone, tinted in crisp neon!
            if (drawInstalledAppMonochromeIcon(ctx, c, cx, cy, 118, pkg, color)) {
                return;
            }
        }

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);

        if (index == 0) {
            // PERPLEXITY geometric prism
            p.setStrokeWidth(4.2f);
            float r = 46f;
            c.drawRect(cx - r * 0.72f, cy - r * 0.72f, cx + r * 0.72f, cy + r * 0.72f, p);
            Path d = new Path();
            d.moveTo(cx, cy - r);
            d.lineTo(cx + r, cy);
            d.lineTo(cx, cy + r);
            d.lineTo(cx - r, cy);
            d.close();
            c.drawPath(d, p);
            c.drawLine(cx, cy - r, cx, cy + r, p);
            c.drawLine(cx - r * 0.72f, cy - r * 0.2f, cx + r * 0.72f, cy + r * 0.2f, p);
            c.drawLine(cx - r * 0.72f, cy + r * 0.2f, cx + r * 0.72f, cy - r * 0.2f, p);
        } else if (index == 1) {
            // GEMINI sleek 4-point star
            Path star = new Path();
            float r = 54f;
            star.moveTo(cx, cy - r);
            star.quadTo(cx + 6f, cy - 6f, cx + r, cy);
            star.quadTo(cx + 6f, cy + 6f, cx, cy + r);
            star.quadTo(cx - 6f, cy + 6f, cx - r, cy);
            star.quadTo(cx - 6f, cy - 6f, cx, cy - r);
            star.close();
            p.setStyle(Paint.Style.FILL);
            p.setColor((color & 0x00FFFFFF) | 0x30000000);
            c.drawPath(star, p);
            p.setStyle(Paint.Style.STROKE);
            p.setColor(color);
            p.setStrokeWidth(4.5f);
            c.drawPath(star, p);
        } else if (index == 2) {
            // CLAUDE iconic 12-ray starburst
            p.setStyle(Paint.Style.FILL);
            for (int i = 0; i < 12; i++) {
                double ang = Math.toRadians(i * 30.0 - 15.0);
                c.save();
                c.translate(cx, cy);
                c.rotate((float) Math.toDegrees(ang));
                Path ray = new Path();
                ray.moveTo(14f, -3.5f);
                ray.lineTo(52f, -6.5f);
                ray.lineTo(52f, 6.5f);
                ray.lineTo(14f, 3.5f);
                ray.close();
                c.drawPath(ray, p);
                c.restore();
            }
        } else if (index == 3) {
            // CHATGPT hexagonal interlocking bloom knot
            p.setStrokeWidth(5.5f);
            float orbit = 21f;
            float petalR = 23f;
            for (int i = 0; i < 6; i++) {
                double ang = Math.toRadians(i * 60.0 - 30.0);
                float px = cx + (float) (Math.cos(ang) * orbit);
                float py = cy + (float) (Math.sin(ang) * orbit);
                c.drawArc(px - petalR, py - petalR, px + petalR, py + petalR,
                        (float) (i * 60.0 - 105.0), 215f, false, p);
            }
        } else if (index == 4) {
            // Fallback Meta Muse infinity-ring if app ever uninstalled
            p.setStrokeWidth(7.5f);
            c.drawCircle(cx, cy, 42f, p);
            p.setStrokeWidth(3.5f);
            c.drawCircle(cx, cy, 24f, p);
        } else {
            // GROK iconic bold slash-X mark
            p.setStyle(Paint.Style.FILL);
            Path s1 = new Path();
            s1.moveTo(cx - 44f, cy - 38f);
            s1.lineTo(cx - 20f, cy - 38f);
            s1.lineTo(cx + 44f, cy + 40f);
            s1.lineTo(cx + 20f, cy + 40f);
            s1.close();
            c.drawPath(s1, p);

            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(6.5f);
            c.drawLine(cx - 42f, cy + 38f, cx + 44f, cy - 44f, p);
            c.drawArc(cx - 46f, cy - 42f, cx + 46f, cy + 44f, -15f, 125f, false, p);
        }
    }

    /** Loads the real installed app icon (e.g. Meta Muse) from PackageManager and tints its foreground in Cyberpunk neon. */
    private static boolean drawInstalledAppMonochromeIcon(Context ctx, Canvas c,
                                                          float cx, float cy, int sizePx,
                                                          String pkg, int tintColor) {
        try {
            Drawable icon = ctx.getPackageManager().getApplicationIcon(pkg);
            Drawable glyph = icon;
            boolean tintable = false;

            if (icon instanceof AdaptiveIconDrawable) {
                AdaptiveIconDrawable aid = (AdaptiveIconDrawable) icon;
                if (Build.VERSION.SDK_INT >= 33 && aid.getMonochrome() != null) {
                    glyph = aid.getMonochrome();
                    tintable = true;
                } else if (aid.getForeground() != null) {
                    glyph = aid.getForeground();
                    tintable = true;
                }
            }

            // Render glyph into an offscreen bitmap so we can inspect transparency & scale cleanly
            int rawSize = 192;
            Bitmap tmp = Bitmap.createBitmap(rawSize, rawSize, Bitmap.Config.ARGB_8888);
            Canvas tc = new Canvas(tmp);
            // AdaptiveIconDrawable foregrounds use 108dp canvas with 72dp safe zone -> expand bounds 1.35x so logo fills nicely
            int pad = (icon instanceof AdaptiveIconDrawable) ? -34 : 12;
            glyph.setBounds(pad, pad, rawSize - pad, rawSize - pad);
            glyph.draw(tc);

            // Count transparent vs opaque pixels so we don't accidentally tint a solid opaque square into a solid block
            int[] pixels = new int[rawSize * rawSize];
            tmp.getPixels(pixels, 0, rawSize, 0, 0, rawSize, rawSize);
            int opaque = 0;
            for (int px : pixels) {
                if (((px >>> 24) & 0xFF) > 25) opaque++;
            }
            float coverage = (float) opaque / (float) pixels.length;

            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            if (tintable && coverage > 0.02f && coverage < 0.72f) {
                // Crisp vector/transparent foreground -> neon tint!
                p.setColorFilter(new PorterDuffColorFilter(tintColor, PorterDuff.Mode.SRC_IN));
            } else {
                // Full-bleed artwork -> draw crisp rounded icon with subtle neon rim instead of solid tint
                Bitmap full = Bitmap.createBitmap(rawSize, rawSize, Bitmap.Config.ARGB_8888);
                Canvas fc = new Canvas(full);
                icon.setBounds(0, 0, rawSize, rawSize);
                icon.draw(fc);
                tmp.recycle();
                tmp = full;
            }

            float half = sizePx * 0.5f;
            RectF dst = new RectF(cx - half, cy - half, cx + half, cy + half);
            c.save();
            Path clip = new Path();
            clip.addRoundRect(dst, 24f, 24f, Path.Direction.CW);
            c.clipPath(clip);
            c.drawBitmap(tmp, null, dst, p);
            c.restore();
            tmp.recycle();
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
