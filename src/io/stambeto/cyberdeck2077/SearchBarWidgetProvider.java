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
import android.graphics.RectF;
import android.graphics.Shader;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.speech.RecognizerIntent;
import android.widget.RemoteViews;

/**
 * NETRUNNER // SEARCH — MK.II Armored Suite (Picture 15, 4x1):
 * Single-housing sleek obsidian + Neon Crimson + Cyber Cyan search bar with Voice Mic, Visual Lens & ONLINE LED.
 */
public final class SearchBarWidgetProvider extends AppWidgetProvider {
    static final String ACTION_SEARCH = "io.stambeto.cyberdeck2077.SEARCH_QUERY";
    static final String ACTION_VOICE  = "io.stambeto.cyberdeck2077.SEARCH_VOICE";
    static final String ACTION_LENS   = "io.stambeto.cyberdeck2077.SEARCH_LENS";

    private static final int COL_ONLINE = 0xFF2EFF9A;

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

        if (ACTION_SEARCH.equals(act)) {
            launchSearch(ctx);
        } else if (ACTION_VOICE.equals(act)) {
            launchVoice(ctx);
        } else if (ACTION_LENS.equals(act)) {
            launchLens(ctx);
        } else if ("io.stambeto.cyberdeck2077.REFRESH_ALL".equals(act)) {
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            updateAll(ctx, mgr, mgr.getAppWidgetIds(new ComponentName(ctx, SearchBarWidgetProvider.class)));
        }
    }

    static void updateAll(Context ctx, AppWidgetManager mgr, int[] ids) {
        if (ids == null || ids.length == 0) return;

        PendingIntent searchPi = PendingIntent.getBroadcast(ctx, 3601,
                new Intent(ctx, SearchBarWidgetProvider.class).setAction(ACTION_SEARCH),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent voicePi = PendingIntent.getBroadcast(ctx, 3602,
                new Intent(ctx, SearchBarWidgetProvider.class).setAction(ACTION_VOICE),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent lensPi = PendingIntent.getBroadcast(ctx, 3603,
                new Intent(ctx, SearchBarWidgetProvider.class).setAction(ACTION_LENS),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        for (int id : ids) {
            float[] dp = CyberStyle.resolveWidgetDp(ctx, mgr.getAppWidgetOptions(id), 350f, 72f);
            int W = 1040;
            int H = Math.max(185, Math.min(275, Math.round(W * (dp[1] / Math.max(120f, dp[0])))));
            Bitmap bmp = render(ctx, W, H);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_search_bar);
            rv.setImageViewBitmap(R.id.img_search_bar, bmp);
            rv.setOnClickPendingIntent(R.id.search_bar_query_tap, searchPi);
            rv.setOnClickPendingIntent(R.id.search_bar_voice_tap, voicePi);
            rv.setOnClickPendingIntent(R.id.search_bar_lens_tap, lensPi);
            mgr.updateAppWidget(id, rv);
        }
    }

    static Bitmap render(Context ctx) {
        return render(ctx, 1040, 212);
    }

    // =========================================================================
    // PICTURE 15: NETRUNNER // SEARCH BAR — SINGLE-HOUSING MK.II ARMORED BAR
    // =========================================================================
    static Bitmap render(Context ctx, int W, int H) {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        // 1. Sleek Single-Housing MK.II Crimson + Cyan Armored Bar (Picture 15!)
        float topPad = 24f;
        float botPad = 24f;
        float sidePad = 8f;
        float x0 = sidePad, y0 = topPad, x1 = W - sidePad, y1 = H - botPad;
        float barH = y1 - y0;
        float midY = (y0 + y1) * 0.5f;

        Path outer = CyberStyle.chamferPath(x0, y0, x1, y1, 20f);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setShader(new LinearGradient(x0, y0, x1, y1, 0xF50B1626, 0xF8060B15, Shader.TileMode.CLAMP));
        c.drawPath(outer, bg);

        // Tactical grid + scanlines inside bar
        c.save();
        c.clipPath(outer);
        Paint grid = new Paint();
        grid.setColor(0x1400E5FF);
        grid.setStrokeWidth(1f);
        for (float gx = x0 + 24f; gx < x1; gx += 26f) c.drawLine(gx, y0, gx, y1, grid);
        for (float gy = y0 + 22f; gy < y1; gy += 26f) c.drawLine(x0, gy, x1, gy, grid);
        Paint scan = new Paint();
        scan.setColor(0x09FFFFFF);
        for (float sy = y0; sy < y1; sy += 5f) c.drawRect(x0, sy, x1, sy + 1.1f, scan);
        c.restore();

        // Outer Neon Crimson stepped armor chassis + top/bottom thick crimson rails
        CyberStyle.drawGlowPath(c, outer, CyberStyle.RED, 3.6f, 9f, 180);
        Paint rail = new Paint(Paint.ANTI_ALIAS_FLAG);
        rail.setColor(CyberStyle.RED);
        c.drawRect(W * 0.34f, y0 - 2f, W * 0.66f, y0 + 5f, rail);
        c.drawRect(W * 0.34f, y1 - 5f, W * 0.66f, y1 + 2f, rail);

        // Inner crisp glowing Cyber Cyan chamber frame (1px inset like Picture 15)
        Path inner = CyberStyle.chamferPath(x0 + 10f, y0 + 9f, x1 - 10f, y1 - 9f, 14f);
        CyberStyle.drawGlowPath(c, inner, CyberStyle.CYAN, 2.0f, 6f, 155);

        // Glowing Cyber Cyan vertical side rails on left & right shoulders
        Paint cRail = new Paint(Paint.ANTI_ALIAS_FLAG);
        cRail.setColor(CyberStyle.CYAN);
        float srH = barH * 0.42f;
        c.drawRect(x0 - 1.5f, midY - srH * 0.5f, x0 + 4f, midY + srH * 0.5f, cRail);
        c.drawRect(x1 - 4f, midY - srH * 0.5f, x1 + 1.5f, midY + srH * 0.5f, cRail);

        // 2. Top & Bottom Micro-Tags inset cleanly inside launcher rounded-corner safe area
        Paint micro = new Paint(Paint.ANTI_ALIAS_FLAG);
        micro.setTypeface(CyberStyle.fontMedium(ctx));
        micro.setTextSize(13f);
        micro.setLetterSpacing(0.08f);
        micro.setColor(0xBB89ACC9);
        c.drawText("[NC-NET // SEARCH_UPLINK]", 46f, y0 - 7f, micro);
        CyberStyle.drawHazardStripes(c, W - 360f, y0 - 16f, W - 270f, y0 - 8f, 0x88FF2D55, 6f);

        c.drawText("NETRUNNER TERMINAL // NC_WEB_INDEX v4.26", 46f, H - 6f, micro);
        CyberStyle.drawHazardStripes(c, W - 104f, H - 15f, W - 44f, H - 7f, CyberStyle.RED, 6f);
        micro.setTextAlign(Paint.Align.RIGHT);
        micro.setColor(0xCC9AB8D4);
        c.drawText("TAP TO INITIALIZE NET SEARCH", W - 114f, H - 6f, micro);

        // 3. Left Glowing Magnifying Glass inside bold Cyan C-Brackets (Picture 15!)
        float retSz = Math.min(84f, barH - 34f);
        float retX0 = x0 + 30f;
        float retY0 = midY - retSz * 0.5f;
        drawSearchReticleGlyph(c, retX0, retY0, retX0 + retSz, retY0 + retSz);

        // 4. Right Controls: VOICE Button + SCAN Button + ● ONLINE LED (Picture 15!)
        float btnH = Math.min(92f, barH - 34f);
        float btnY0 = midY - btnH * 0.5f;
        float btnY1 = midY + btnH * 0.5f;

        // ONLINE LED on far right inside the bar
        Paint onP = new Paint(Paint.ANTI_ALIAS_FLAG);
        onP.setTypeface(CyberStyle.fontSemiBold(ctx));
        onP.setTextSize(15f);
        onP.setLetterSpacing(0.07f);
        onP.setTextAlign(Paint.Align.RIGHT);
        CyberStyle.drawNeonText(c, "ONLINE", x1 - 24f, midY + 5f, onP, COL_ONLINE, COL_ONLINE, 6f, 2.5f, 115, 165);
        float onW = onP.measureText("ONLINE");
        CyberStyle.drawGlowDot(c, x1 - 24f - onW - 10f, midY, 4.2f, COL_ONLINE, 10f);

        // SCAN button (x = 804 .. 906)
        float lx1 = x1 - 24f - onW - 26f;
        float lx0 = lx1 - 98f;
        drawMiniActionBox(c, lx0, btnY0, lx1, btnY1);
        drawLensButtonContent(ctx, c, lx0, btnY0, lx1, btnY1, btnH);

        // VOICE button (x = 694 .. 792)
        float vx1 = lx0 - 12f;
        float vx0 = vx1 - 98f;
        drawMiniActionBox(c, vx0, btnY0, vx1, btnY1);
        drawVoiceButtonContent(ctx, c, vx0, btnY0, vx1, btnY1, btnH);

        // 5. Center Glowing Search Prompt + Cursor Bar: "SEARCH NET // NC-NETRUNNER_77|"
        float textX = retX0 + retSz + 22f;
        float maxPromptW = (vx0 - 20f) - textX;
        String call = CyberStyle.callsign(ctx);
        String prompt = "SEARCH NET // " + call + "_77";
        Paint promptP = new Paint(Paint.ANTI_ALIAS_FLAG);
        promptP.setTypeface(CyberStyle.fontSemiBold(ctx));
        promptP.setLetterSpacing(0.06f);
        float tSz = Math.min(35f, Math.max(24f, barH * 0.25f));
        promptP.setTextSize(tSz);
        while (promptP.measureText(prompt) > maxPromptW - 14f && tSz > 20f) {
            tSz -= 1f;
            promptP.setTextSize(tSz);
        }
        CyberStyle.drawNeonText(c, prompt, textX, midY + tSz * 0.34f, promptP,
                0xFFE4FCFF, CyberStyle.CYAN, 12f, 4.5f, 130, 185);

        float curX = textX + promptP.measureText(prompt) + 6f;
        if (curX < vx0 - 10f) {
            CyberStyle.drawGlowLine(c, curX, midY - tSz * 0.48f, curX, midY + tSz * 0.42f,
                    CyberStyle.CYAN, 3.2f, 7f, 185);
        }

        // Subtle bottom-center encrypted sector tag right along bottom inner bevel
        micro.setTextAlign(Paint.Align.CENTER);
        micro.setTextSize(11.5f);
        micro.setColor(0x997FA2C0);
        c.drawText("NET_SYS // ENCRYPTED // SECTOR: " + CyberStyle.city(ctx), W * 0.47f, y1 - 14f, micro);

        return bmp;
    }

    private static void drawMiniActionBox(Canvas c, float x0, float y0, float x1, float y1) {
        Path p = CyberStyle.chamferPath(x0, y0, x1, y1, 8f);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(0xCC091829);
        c.drawPath(p, bg);
        Paint st = new Paint(Paint.ANTI_ALIAS_FLAG);
        st.setStyle(Paint.Style.STROKE);
        st.setStrokeWidth(1.6f);
        st.setColor(0x8838628A);
        c.drawPath(p, st);
    }

    private static void drawSearchReticleGlyph(Canvas c, float x0, float y0, float x1, float y1) {
        float cx = (x0 + x1) * 0.5f;
        float cy = (y0 + y1) * 0.5f;
        float size = x1 - x0;
        float bl = size * 0.28f;

        Path leftBr = new Path();
        leftBr.moveTo(x0 + bl, y0);
        leftBr.lineTo(x0 + 6f, y0);
        leftBr.lineTo(x0, y0 + 6f);
        leftBr.lineTo(x0, y1 - 6f);
        leftBr.lineTo(x0 + 6f, y1);
        leftBr.lineTo(x0 + bl, y1);
        CyberStyle.drawGlowPath(c, leftBr, CyberStyle.CYAN, 3.8f, 8f, 190);

        Path rightBr = new Path();
        rightBr.moveTo(x1 - bl * 0.85f, y0);
        rightBr.lineTo(x1, y0);
        rightBr.lineTo(x1, y0 + bl * 0.85f);
        rightBr.moveTo(x1 - bl * 0.85f, y1);
        rightBr.lineTo(x1, y1);
        rightBr.lineTo(x1, y1 - bl * 0.85f);
        CyberStyle.drawGlowPath(c, rightBr, 0xAA00E5FF, 2.0f, 4f, 115);

        float r = size * 0.22f;
        float gx = cx - size * 0.06f;
        float gy = cy - size * 0.06f;

        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setStyle(Paint.Style.STROKE);
        glow.setStrokeWidth(7.5f);
        glow.setStrokeCap(Paint.Cap.ROUND);
        glow.setColor(0xAA00E5FF);
        glow.setMaskFilter(new BlurMaskFilter(8f, BlurMaskFilter.Blur.NORMAL));

        Paint core = new Paint(Paint.ANTI_ALIAS_FLAG);
        core.setStyle(Paint.Style.STROKE);
        core.setStrokeWidth(4.2f);
        core.setStrokeCap(Paint.Cap.ROUND);
        core.setColor(0xFFE6FCFF);

        c.drawCircle(gx, gy, r, glow);
        c.drawCircle(gx, gy, r, core);

        float diag = (float) (r * 0.72);
        c.drawLine(gx + diag, gy + diag, gx + r * 1.65f, gy + r * 1.65f, glow);
        c.drawLine(gx + diag, gy + diag, gx + r * 1.65f, gy + r * 1.65f, core);
    }

    private static void drawVoiceButtonContent(Context ctx, Canvas c,
                                               float x0, float y0, float x1, float y1, float h) {
        float cx = (x0 + x1) * 0.5f;
        float iconCy = y0 + h * 0.39f;
        float s = Math.min(22f, h * 0.24f);

        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setStyle(Paint.Style.STROKE);
        glow.setStrokeWidth(5f);
        glow.setStrokeCap(Paint.Cap.ROUND);
        glow.setColor(0x9900E5FF);
        glow.setMaskFilter(new BlurMaskFilter(6f, BlurMaskFilter.Blur.NORMAL));

        Paint core = new Paint(Paint.ANTI_ALIAS_FLAG);
        core.setStyle(Paint.Style.STROKE);
        core.setStrokeWidth(2.6f);
        core.setStrokeCap(Paint.Cap.ROUND);
        core.setColor(0xFFE4FCFF);

        RectF cap = new RectF(cx - s * 0.34f, iconCy - s * 0.78f, cx + s * 0.34f, iconCy + s * 0.22f);
        c.drawRoundRect(cap, s * 0.34f, s * 0.34f, glow);
        c.drawRoundRect(cap, s * 0.34f, s * 0.34f, core);

        RectF cup = new RectF(cx - s * 0.62f, iconCy - s * 0.25f, cx + s * 0.62f, iconCy + s * 0.52f);
        c.drawArc(cup, 0f, 180f, false, glow);
        c.drawArc(cup, 0f, 180f, false, core);
        c.drawLine(cx, iconCy + s * 0.52f, cx, iconCy + s * 0.88f, core);
        c.drawLine(cx - s * 0.40f, iconCy + s * 0.88f, cx + s * 0.40f, iconCy + s * 0.88f, core);

        Paint wave = new Paint(Paint.ANTI_ALIAS_FLAG);
        wave.setStrokeCap(Paint.Cap.ROUND);
        wave.setStrokeWidth(2.4f);
        wave.setColor(CyberStyle.CYAN);
        float[] dx = {s * 0.96f, s * 1.28f, s * 1.58f};
        float[] hh = {s * 0.30f, s * 0.52f, s * 0.22f};
        for (int i = 0; i < dx.length; i++) {
            c.drawLine(cx - dx[i], iconCy - hh[i], cx - dx[i], iconCy + hh[i], wave);
            c.drawLine(cx + dx[i], iconCy - hh[i], cx + dx[i], iconCy + hh[i], wave);
        }

        Paint lbl = new Paint(Paint.ANTI_ALIAS_FLAG);
        lbl.setTypeface(CyberStyle.fontSemiBold(ctx));
        lbl.setTextSize(15f);
        lbl.setLetterSpacing(0.08f);
        lbl.setTextAlign(Paint.Align.CENTER);
        CyberStyle.drawNeonText(c, "VOICE", cx, y1 - 8f, lbl,
                0xFFDDFBFF, CyberStyle.CYAN, 6f, 2f, 95, 165);
    }

    private static void drawLensButtonContent(Context ctx, Canvas c,
                                              float x0, float y0, float x1, float y1, float h) {
        float cx = (x0 + x1) * 0.5f;
        float iconCy = y0 + h * 0.39f;
        float s = Math.min(22f, h * 0.24f);

        float bx = s * 1.18f, by = s * 0.86f, bl = s * 0.46f;
        Path brk = new Path();
        brk.moveTo(cx - bx, iconCy - by + bl); brk.lineTo(cx - bx, iconCy - by); brk.lineTo(cx - bx + bl, iconCy - by);
        brk.moveTo(cx + bx - bl, iconCy - by); brk.lineTo(cx + bx, iconCy - by); brk.lineTo(cx + bx, iconCy - by + bl);
        brk.moveTo(cx - bx, iconCy + by - bl); brk.lineTo(cx - bx, iconCy + by); brk.lineTo(cx - bx + bl, iconCy + by);
        brk.moveTo(cx + bx - bl, iconCy + by); brk.lineTo(cx + bx, iconCy + by); brk.lineTo(cx + bx, iconCy + by - bl);
        CyberStyle.drawGlowPath(c, brk, CyberStyle.RED, 2.8f, 6f, 175);

        float ew = s * 0.96f, eh = s * 0.68f;
        Path eye = new Path();
        eye.moveTo(cx - ew, iconCy);
        eye.quadTo(cx, iconCy - eh * 1.45f, cx + ew, iconCy);
        eye.quadTo(cx, iconCy + eh * 1.45f, cx - ew, iconCy);
        eye.close();
        CyberStyle.drawGlowPath(c, eye, CyberStyle.CYAN, 2.6f, 6f, 170);

        Paint iris = new Paint(Paint.ANTI_ALIAS_FLAG);
        iris.setStyle(Paint.Style.STROKE);
        iris.setStrokeWidth(2.4f);
        iris.setColor(0xFFE4FCFF);
        c.drawCircle(cx, iconCy, s * 0.36f, iris);
        CyberStyle.drawGlowDot(c, cx, iconCy, s * 0.16f, CyberStyle.RED, 6f);

        Paint lbl = new Paint(Paint.ANTI_ALIAS_FLAG);
        lbl.setTypeface(CyberStyle.fontSemiBold(ctx));
        lbl.setTextSize(15f);
        lbl.setLetterSpacing(0.08f);
        lbl.setTextAlign(Paint.Align.CENTER);
        CyberStyle.drawNeonText(c, "SCAN", cx, y1 - 8f, lbl,
                0xFFDDFBFF, CyberStyle.CYAN, 6f, 2f, 95, 165);
    }

    private static void launchSearch(Context ctx) {
        PackageManager pm = ctx.getPackageManager();
        Intent googleLaunch = null;
        try {
            googleLaunch = pm.getLaunchIntentForPackage("com.google.android.googlequicksearchbox");
        } catch (Exception ignored) { }

        Intent[] tries = new Intent[]{
                new Intent("android.search.action.GLOBAL_SEARCH")
                        .setPackage("com.google.android.googlequicksearchbox"),
                new Intent(Intent.ACTION_WEB_SEARCH)
                        .setPackage("com.google.android.googlequicksearchbox"),
                new Intent(Intent.ACTION_WEB_SEARCH),
                googleLaunch,
                new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")),
                new Intent(ctx, MainActivity.class)
        };
        launchFirstWorking(ctx, tries);
    }

    private static void launchVoice(Context ctx) {
        Intent[] tries = new Intent[]{
                new Intent(RecognizerIntent.ACTION_VOICE_SEARCH_HANDS_FREE)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH),
                new Intent(RecognizerIntent.ACTION_WEB_SEARCH)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH),
                new Intent("android.intent.action.VOICE_ASSIST"),
                new Intent(Intent.ACTION_VOICE_COMMAND),
                new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        };
        if (!launchFirstWorking(ctx, tries)) launchSearch(ctx);
    }

    private static void launchLens(Context ctx) {
        PackageManager pm = ctx.getPackageManager();
        Intent lensApp = null;
        try {
            lensApp = pm.getLaunchIntentForPackage("com.google.ar.lens");
        } catch (Exception ignored) { }

        Intent[] tries = new Intent[]{
                lensApp,
                new Intent(Intent.ACTION_VIEW, Uri.parse("googleapp://lens"))
                        .setPackage("com.google.android.googlequicksearchbox"),
                new Intent().setComponent(new ComponentName(
                        "com.google.android.googlequicksearchbox",
                        "com.google.android.apps.search.lens.LensActivity")),
                new Intent("com.google.android.gms.actions.SEARCH_ACTION"),
                new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        };
        if (!launchFirstWorking(ctx, tries)) launchSearch(ctx);
    }

    private static boolean launchFirstWorking(Context ctx, Intent[] candidates) {
        for (Intent i : candidates) {
            if (i == null) continue;
            try {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(i);
                return true;
            } catch (Exception ignored) { }
        }
        return false;
    }
}
