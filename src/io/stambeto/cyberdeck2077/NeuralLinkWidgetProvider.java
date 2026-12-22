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
            int[] dim = computeDimensions(ctx, mgr, id);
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

    private static int[] computeDimensions(Context ctx, AppWidgetManager mgr, int widgetId) {
        float[] dp = CyberStyle.resolveWidgetDp(ctx, mgr.getAppWidgetOptions(widgetId), 350f, 350f);
        int outW = 1000;
        int outH = Math.max(480, Math.min(1260, Math.round(outW * (dp[1] / Math.max(120f, dp[0])))));
        return new int[]{outW, outH};
    }

    private static Bitmap render(Context ctx, int w, int h, int activeSlot) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        boolean compact = h < 660;
        float sy = (float) h / (float) H;

        // MK.II Armored Obsidian Chassis (glowing crimson shoulder rails + cyan side rails + tactical grid)
        CyberStyle.drawHudPanelMk2(c, w, h, 5.5f, compact ? 18f : 22f);

        // MK.II Header: [NEURAL // AI_MATRIX] micro-tag + glowing NEURAL LINK // SELECT AI + hazard stripes + [ 01 ]
        float headerDiv = compact ? 63f : 77f;
        drawMk2Header(ctx, c, w, compact, headerDiv);

        // --- 3 x 2 GRID OF 6 ARMORED MK.II AI CARDS (exact alignment to widget_neurallink.xml) ---
        float[] colX = {34f, 351f, 668f};
        float cardW = 298f;
        float topY = Math.max(headerDiv + 11f, 108f * sy);
        float gapY = compact ? 14f : Math.max(16f, 22f * sy);
        float botPad = compact ? 22f : Math.max(30f, 36f * sy);
        float cardH = (h - topY - botPad - gapY) * 0.5f;
        float[] rowY = {topY, topY + cardH + gapY};

        for (int i = 0; i < SLOTS.length; i++) {
            int col = i % 3;
            int row = i / 3;
            boolean highlighted = (i == activeSlot);
            drawAiCard(ctx, c, colX[col], rowY[row], colX[col] + cardW, rowY[row] + cardH,
                    i, SLOTS[i], highlighted, compact);
        }

        // Bottom MK.II micro-telemetry strip on 4x3 / tall sizes
        if (!compact) {
            drawMk2Footer(ctx, c, w, h);
        }

        return bmp;
    }

    private static void drawMk2Header(Context ctx, Canvas c, float w, boolean compact, float dividerY) {
        Paint micro = new Paint(Paint.ANTI_ALIAS_FLAG);
        micro.setTypeface(CyberStyle.fontMedium(ctx));
        micro.setTextSize(compact ? 12.5f : 15f);
        micro.setLetterSpacing(0.11f);
        micro.setColor(0xBB89A4BD);
        c.drawText("[NEURAL // AI_MATRIX]", 34f, compact ? 25f : 31f, micro);

        float baseY = compact ? 52f : 63f;
        float midY = baseY - (compact ? 7.5f : 9f);
        float rightCursor = w - 34f;

        // 1. Right-aligned glowing [ 01 ] slot badge
        Paint badgeP = new Paint(Paint.ANTI_ALIAS_FLAG);
        badgeP.setTypeface(CyberStyle.fontSemiBold(ctx));
        badgeP.setTextSize(compact ? 21f : 24f);
        badgeP.setLetterSpacing(0.08f);
        badgeP.setTextAlign(Paint.Align.RIGHT);
        CyberStyle.drawNeonText(c, "[ 01 ]", rightCursor, baseY, badgeP,
                0xFFD9FCFF, CyberStyle.CYAN, 6f, 2f, 110, 170);
        rightCursor -= badgeP.measureText("[ 01 ]") + 15f;

        // 2. Glowing cyan status dot
        CyberStyle.drawGlowDot(c, rightCursor - 5.5f, midY, 5.5f, CyberStyle.CYAN, 12f);
        rightCursor -= 26f;

        // 3. Glowing crimson hazard stripes
        float stripeW = 114f;
        float sx0 = rightCursor - stripeW;
        Paint sGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        sGlow.setColor(0x44FF2D55);
        sGlow.setMaskFilter(new BlurMaskFilter(7f, BlurMaskFilter.Blur.NORMAL));
        c.drawRect(sx0, midY - 6f, rightCursor, midY + 6f, sGlow);
        CyberStyle.drawHazardStripes(c, sx0, midY - 6.5f, rightCursor, midY + 6.5f, CyberStyle.RED, 8.5f);

        // 4. Glowing NEURAL LINK // SELECT AI title
        Paint titleP = new Paint(Paint.ANTI_ALIAS_FLAG);
        titleP.setTypeface(CyberStyle.fontBold(ctx));
        titleP.setTextSize(compact ? 25f : 29f);
        titleP.setLetterSpacing(0.07f);
        titleP.setTextAlign(Paint.Align.LEFT);
        CyberStyle.drawNeonText(c, "NEURAL LINK // SELECT AI", 34f, baseY, titleP,
                0xFFDDFCFF, CyberStyle.CYAN, 8.5f, 2.8f, 125, 185);

        // 5. Sleek glowing cyan gradient divider
        Paint div = new Paint(Paint.ANTI_ALIAS_FLAG);
        div.setShader(new LinearGradient(30f, dividerY, w - 30f, dividerY,
                new int[]{0x2200E5FF, 0x9900E5FF, 0x6600E5FF, 0x2200E5FF},
                new float[]{0f, 0.25f, 0.75f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(30f, dividerY - 1f, w - 30f, dividerY + 1.2f, div);
    }

    private static void drawMk2Footer(Context ctx, Canvas c, float w, float h) {
        float y = h - 14f;
        Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);
        fp.setTypeface(CyberStyle.fontMedium(ctx));
        fp.setTextSize(13.5f);
        fp.setLetterSpacing(0.09f);
        fp.setTextAlign(Paint.Align.LEFT);
        fp.setColor(0x997FA0B8);
        c.drawText("COGNITIVE MATRIX // NEURAL_LINK_v2.77 // CORES: 06", 34f, y, fp);

        float rightX = w - 34f;
        float stripeW = 48f;
        CyberStyle.drawHazardStripes(c, rightX - stripeW, y - 9f, rightX, y, CyberStyle.RED, 5f);
        rightX -= stripeW + 10f;

        fp.setTextAlign(Paint.Align.RIGHT);
        CyberStyle.drawNeonText(c, "TAP TO INITIATE COGNITIVE SESSION", rightX, y, fp,
                0xDDFF6B88, CyberStyle.RED, 4f, 1.5f, 70, 105);
    }

    private static void drawAiCard(Context ctx, Canvas c,
                                   float x0, float y0, float x1, float y1,
                                   int index, AiSlot slot, boolean activeYellow, boolean compact) {
        int accent = activeYellow ? CyberStyle.YELLOW : CyberStyle.CYAN;
        float ch = y1 - y0;
        float corner = compact ? 12f : 15f;
        Path card = CyberStyle.chamferPath(x0, y0, x1, y1, corner);

        // 1. Armored dark-glass fill
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setShader(new LinearGradient(x0, y0, x0, y1,
                activeYellow ? 0xEE261E08 : 0xEB0D1A2B,
                activeYellow ? 0xF2120E04 : 0xF0060C17,
                Shader.TileMode.CLAMP));
        c.drawPath(card, bg);

        float cx = (x0 + x1) * 0.5f;
        float logoY = compact ? (y0 + ch * 0.25f) : (y0 + ch * 0.27f);
        float glowR = compact ? 74f : 118f;

        c.save();
        c.clipPath(card);

        // Subtle glass sheen along top edge
        Paint sheen = new Paint(Paint.ANTI_ALIAS_FLAG);
        sheen.setShader(new LinearGradient(x0, y0, x0, y0 + ch * 0.28f,
                activeYellow ? 0x22FFF044 : 0x1A6EEEFF, 0x00000000, Shader.TileMode.CLAMP));
        c.drawRect(x0, y0, x1, y0 + ch * 0.28f, sheen);

        // Ambient radial cyan/gold bloom behind AI icon
        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setShader(new RadialGradient(cx, logoY, glowR,
                new int[]{(accent & 0x00FFFFFF) | (activeYellow ? 0x55000000 : 0x3A000000), 0x00000000},
                new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, logoY, glowR, glow);

        // Subtle recessed sensor bay behind AI icon
        float bayHalfW = compact ? 42f : 62f;
        float bayHalfH = compact ? 33f : 54f;
        Path bay = CyberStyle.chamferPath(cx - bayHalfW, logoY - bayHalfH, cx + bayHalfW, logoY + bayHalfH,
                compact ? 7f : 10f);
        Paint bayBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bayBg.setColor(0x4A040A14);
        c.drawPath(bay, bayBg);
        Paint baySt = new Paint(Paint.ANTI_ALIAS_FLAG);
        baySt.setStyle(Paint.Style.STROKE);
        baySt.setStrokeWidth(1.2f);
        baySt.setColor(activeYellow ? 0x44FFF044 : 0x3300E5FF);
        c.drawPath(bay, baySt);

        c.restore();

        // 2. Crisp card outline + glowing MK.II corner accent brackets
        Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG);
        bp.setStyle(Paint.Style.STROKE);
        bp.setStrokeWidth(activeYellow ? 3.2f : 1.8f);
        bp.setColor(activeYellow ? CyberStyle.YELLOW : 0x99236C88);
        c.drawPath(card, bp);

        float bl = compact ? 12f : 16f;
        Path tl = new Path();
        tl.moveTo(x0, y0 + corner + bl);
        tl.lineTo(x0, y0 + corner);
        tl.lineTo(x0 + corner, y0);
        tl.lineTo(x0 + corner + bl, y0);
        CyberStyle.drawGlowPath(c, tl, accent, 2.4f, 5f, 145);

        Path tr = new Path();
        tr.moveTo(x1 - corner - bl, y0);
        tr.lineTo(x1 - corner, y0);
        tr.lineTo(x1, y0 + corner);
        tr.lineTo(x1, y0 + corner + bl);
        CyberStyle.drawGlowPath(c, tr, accent, 2.4f, 5f, 145);

        Path blP = new Path();
        blP.moveTo(x0, y1 - corner - bl);
        blP.lineTo(x0, y1 - corner);
        blP.lineTo(x0 + corner, y1);
        blP.lineTo(x0 + corner + bl, y1);
        CyberStyle.drawGlowPath(c, blP, accent, 2.4f, 5f, 145);

        Path br = new Path();
        br.moveTo(x1 - corner - bl, y1);
        br.lineTo(x1 - corner, y1);
        br.lineTo(x1, y1 - corner);
        br.lineTo(x1, y1 - corner - bl);
        CyberStyle.drawGlowPath(c, br, accent, 2.4f, 5f, 145);

        // 3. Glowing vertical cyan/gold side rails (Picture 12 signature armor accent)
        float railTop = y0 + ch * 0.28f;
        float railBot = y0 + ch * 0.58f;
        drawCardSideRail(c, x0, railTop, railBot, true, accent);
        drawCardSideRail(c, x1, railTop, railBot, false, accent);

        // Active linking indicator pill when tapped
        if (activeYellow && !compact) {
            Path badge = CyberStyle.chamferPath(x1 - 122f, y0 + 11f, x1 - 13f, y0 + 37f, 4f);
            Paint bFill = new Paint(Paint.ANTI_ALIAS_FLAG);
            bFill.setColor(0xD8241E08);
            c.drawPath(badge, bFill);
            CyberStyle.drawGlowPath(c, badge, CyberStyle.YELLOW, 1.5f, 4f, 140);

            Paint bt = new Paint(Paint.ANTI_ALIAS_FLAG);
            bt.setTypeface(CyberStyle.fontSemiBold(ctx));
            bt.setTextSize(16f);
            bt.setLetterSpacing(0.07f);
            bt.setTextAlign(Paint.Align.CENTER);
            CyberStyle.drawNeonText(c, "• LINKING", x1 - 67.5f, y0 + 29.5f, bt,
                    CyberStyle.YELLOW, CyberStyle.YELLOW, 5f, 2f, 100, 160);
        }

        // 4. Glowing AI logo inside recessed bay
        float logoScale = compact
                ? Math.max(0.46f, Math.min(0.60f, ch / 380f))
                : Math.min(1.02f, ch / 415f);
        c.save();
        c.translate(cx, logoY);
        c.scale(logoScale, logoScale);
        drawAiLogo(ctx, c, 0f, 0f, index, slot.pkg, activeYellow ? CyberStyle.YELLOW : 0xFF7CEEFF, accent);
        c.restore();

        // 5. Glowing white AI title + crisp cyan-slate subtitle
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTypeface(CyberStyle.fontBold(ctx));
        float titleSize = compact
                ? (slot.name.length() >= 9 ? 24f : 27f)
                : (slot.name.length() >= 9 ? 33f : 37f);
        tp.setTextSize(titleSize);
        tp.setLetterSpacing(0.06f);
        float titleY = compact ? (y0 + ch * 0.57f) : (y0 + ch * 0.58f);
        CyberStyle.drawNeonText(c, slot.name, cx, titleY, tp,
                activeYellow ? CyberStyle.YELLOW : 0xFFF2FAFF,
                accent, 7f, 2.4f, 105, 165);

        tp.setTypeface(CyberStyle.fontMedium(ctx));
        tp.setTextSize(compact ? 14f : 19f);
        tp.setLetterSpacing(0.14f);
        tp.setColor(activeYellow ? 0xFFE8D87A : 0xFF7CB4CC);
        float roleY = compact ? (y0 + ch * 0.675f) : (y0 + ch * 0.665f);
        c.drawText(slot.role, cx, roleY, tp);

        // 6. Sleek MK.II "+ NEW CHAT >" bottom action bar with glowing corner brackets (Picture 12)
        float barH = compact ? Math.max(36f, ch * 0.20f) : Math.max(52f, ch * 0.165f);
        float by1 = y1 - (compact ? 10f : 14f);
        float by0 = by1 - barH;
        float bx0 = x0 + 14f;
        float bx1 = x1 - 14f;
        drawNewChatBar(ctx, c, bx0, by0, bx1, by1, cx, activeYellow, accent, compact);
    }

    private static void drawCardSideRail(Canvas c, float edgeX, float y0, float y1,
                                         boolean leftSide, int color) {
        Path rail = new Path();
        float bevel = 7f;
        if (leftSide) {
            rail.moveTo(edgeX - 1.5f, y0);
            rail.lineTo(edgeX + 4.5f, y0 + bevel);
            rail.lineTo(edgeX + 4.5f, y1 - bevel);
            rail.lineTo(edgeX - 1.5f, y1);
        } else {
            rail.moveTo(edgeX + 1.5f, y0);
            rail.lineTo(edgeX - 4.5f, y0 + bevel);
            rail.lineTo(edgeX - 4.5f, y1 - bevel);
            rail.lineTo(edgeX + 1.5f, y1);
        }
        rail.close();

        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setColor((color & 0x00FFFFFF) | 0x99000000);
        glow.setMaskFilter(new BlurMaskFilter(7f, BlurMaskFilter.Blur.NORMAL));
        c.drawPath(rail, glow);

        Paint core = new Paint(Paint.ANTI_ALIAS_FLAG);
        core.setColor(color);
        c.drawPath(rail, core);
    }

    private static void drawNewChatBar(Context ctx, Canvas c,
                                       float x0, float y0, float x1, float y1,
                                       float cx, boolean activeYellow, int accent, boolean compact) {
        // Recessed dark cyan-glass bar fill
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setShader(new LinearGradient(x0, y0, x0, y1,
                activeYellow ? 0xD8241C07 : 0xCC091829,
                activeYellow ? 0xE2161104 : 0xDD06101C,
                Shader.TileMode.CLAMP));
        c.drawRect(x0, y0, x1, y1, bg);

        Paint st = new Paint(Paint.ANTI_ALIAS_FLAG);
        st.setStyle(Paint.Style.STROKE);
        st.setStrokeWidth(1.3f);
        st.setColor(activeYellow ? 0xAAFFF044 : 0x66276884);
        c.drawRect(x0, y0, x1, y1, st);

        // 4 glowing cyan/gold corner L-brackets framing the action bar
        float bl = compact ? 8f : 11f;
        Path brks = new Path();
        brks.moveTo(x0, y0 + bl); brks.lineTo(x0, y0); brks.lineTo(x0 + bl, y0);
        brks.moveTo(x1 - bl, y0); brks.lineTo(x1, y0); brks.lineTo(x1, y0 + bl);
        brks.moveTo(x0, y1 - bl); brks.lineTo(x0, y1); brks.lineTo(x0 + bl, y1);
        brks.moveTo(x1 - bl, y1); brks.lineTo(x1, y1); brks.lineTo(x1, y1 - bl);
        CyberStyle.drawGlowPath(c, brks, accent, 2.0f, 4.5f, 145);

        float rowCy = (y0 + y1) * 0.5f;
        float plusR = compact ? 9.5f : 12.5f;
        RectF plusBox = new RectF(x0 + 11f, rowCy - plusR, x0 + 11f + plusR * 2f, rowCy + plusR);
        Paint pb = new Paint(Paint.ANTI_ALIAS_FLAG);
        pb.setStyle(Paint.Style.STROKE);
        pb.setStrokeWidth(1.6f);
        pb.setColor(activeYellow ? CyberStyle.YELLOW : 0xCC00E5FF);
        c.drawRoundRect(plusBox, 3.5f, 3.5f, pb);

        pb.setStrokeWidth(2.0f);
        float pArm = compact ? 4.5f : 6f;
        c.drawLine(plusBox.centerX() - pArm, plusBox.centerY(), plusBox.centerX() + pArm, plusBox.centerY(), pb);
        c.drawLine(plusBox.centerX(), plusBox.centerY() - pArm, plusBox.centerX(), plusBox.centerY() + pArm, pb);

        // Glowing NEW CHAT label
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTypeface(CyberStyle.fontSemiBold(ctx));
        tp.setTextSize(compact ? 16.5f : 20f);
        tp.setLetterSpacing(0.09f);
        CyberStyle.drawNeonText(c, "NEW CHAT", cx + 4f, rowCy + (compact ? 5.5f : 7f), tp,
                activeYellow ? CyberStyle.YELLOW : 0xFFEBF8FF,
                accent, 5.5f, 2f, 95, 150);

        // Glowing right chevron >
        float chSz = compact ? 5.5f : 7.5f;
        Path chP = new Path();
        chP.moveTo(x1 - 21f, rowCy - chSz);
        chP.lineTo(x1 - 14f, rowCy);
        chP.lineTo(x1 - 21f, rowCy + chSz);
        CyberStyle.drawGlowPath(c, chP, activeYellow ? CyberStyle.YELLOW : CyberStyle.CYAN, 2.1f, 4f, 130);
    }

    private static void drawAiLogo(Context ctx, Canvas c, float cx, float cy,
                                   int index, String pkg, int color, int glowCol) {
        if (index == 4) {
            // MUSE (Meta): draw the ACTUAL Muse app icon straight from the user's phone, tinted in crisp neon with bloom!
            if (drawInstalledAppMonochromeIcon(ctx, c, cx, cy, 118, pkg, color, glowCol)) {
                return;
            }
        }

        // Two-pass neon vector logo (pass 0 = soft outer neon bloom, pass 1 = crisp luminous core)
        for (int pass = 0; pass < 2; pass++) {
            boolean isGlow = (pass == 0);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(isGlow ? ((glowCol & 0x00FFFFFF) | 0x99000000) : color);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            if (isGlow) {
                p.setMaskFilter(new BlurMaskFilter(11f, BlurMaskFilter.Blur.NORMAL));
            }

            if (index == 0) {
                // PERPLEXITY geometric prism
                p.setStrokeWidth(isGlow ? 7.5f : 4.2f);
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
                if (!isGlow) {
                    p.setStyle(Paint.Style.FILL);
                    p.setColor((color & 0x00FFFFFF) | 0x36000000);
                    c.drawPath(star, p);
                    p.setStyle(Paint.Style.STROKE);
                    p.setColor(color);
                }
                p.setStrokeWidth(isGlow ? 8f : 4.5f);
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
                p.setStrokeWidth(isGlow ? 9.5f : 5.5f);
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
                p.setStrokeWidth(isGlow ? 11.5f : 7.5f);
                c.drawCircle(cx, cy, 42f, p);
                p.setStrokeWidth(isGlow ? 6.5f : 3.5f);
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
                p.setStrokeWidth(isGlow ? 10.5f : 6.5f);
                c.drawLine(cx - 42f, cy + 38f, cx + 44f, cy - 44f, p);
                c.drawArc(cx - 46f, cy - 42f, cx + 46f, cy + 44f, -15f, 125f, false, p);
            }
        }
    }

    /** Loads the real installed app icon (e.g. Meta Muse) from PackageManager and tints its foreground in Cyberpunk neon. */
    private static boolean drawInstalledAppMonochromeIcon(Context ctx, Canvas c,
                                                          float cx, float cy, int sizePx,
                                                          String pkg, int tintColor, int glowCol) {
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
            boolean useTint = tintable && coverage > 0.02f && coverage < 0.72f;
            if (useTint) {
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
            if (useTint) {
                Bitmap alpha = tmp.extractAlpha();
                if (alpha != null) {
                    Paint glowP = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
                    glowP.setColor((glowCol & 0x00FFFFFF) | 0xAA000000);
                    glowP.setMaskFilter(new BlurMaskFilter(10f, BlurMaskFilter.Blur.NORMAL));
                    c.drawBitmap(alpha, null, dst, glowP);
                    alpha.recycle();
                }
            }
            c.drawBitmap(tmp, null, dst, p);
            c.restore();
            tmp.recycle();
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
