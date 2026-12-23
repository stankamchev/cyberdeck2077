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
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.RemoteViews;

public class QuickDeckWidgetProvider extends AppWidgetProvider {

    private static final String[] LABELS = {"AI", "MAIL", "MAPS", "MEDIA", "SYS"};
    private static final String[] CODES  = {"01", "02", "03", "04", "05"};
    private static final int[] SLOT_IDS  = {R.id.slot_0, R.id.slot_1, R.id.slot_2, R.id.slot_3, R.id.slot_4};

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
        String action = intent == null ? null : intent.getAction();
        if ("io.stambeto.cyberdeck2077.REFRESH_ALL".equals(action)) {
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, QuickDeckWidgetProvider.class));
            updateAll(ctx, mgr, ids);
        }
    }

    private static Intent slotIntent(Context ctx, int idx) {
        PackageManager pm = ctx.getPackageManager();
        String[] pkgs;
        String categoryFallback = null;
        switch (idx) {
            case 0:
                pkgs = new String[]{
                        "ai.perplexity.app.android", "com.google.android.apps.bard",
                        "com.anthropic.claude", "com.openai.chatgpt",
                        "ai.x.grok", "com.facebook.aura"
                };
                break;
            case 1:
                pkgs = new String[]{
                        "com.google.android.gm", "com.microsoft.office.outlook",
                        "ch.protonmail.android", "net.thunderbird.android",
                        "com.samsung.android.email.provider"
                };
                categoryFallback = Intent.CATEGORY_APP_EMAIL;
                break;
            case 2:
                pkgs = new String[]{"com.google.android.apps.maps", "com.waze"};
                categoryFallback = Intent.CATEGORY_APP_MAPS;
                break;
            case 3:
                pkgs = new String[]{
                        "com.spotify.music", "com.google.android.apps.youtube.music",
                        "com.apple.android.music", "com.google.android.youtube", "org.videolan.vlc"
                };
                categoryFallback = Intent.CATEGORY_APP_MUSIC;
                break;
            default:
                return new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        }
        for (String p : pkgs) {
            Intent i = pm.getLaunchIntentForPackage(p);
            if (i != null) {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                return i;
            }
        }
        if (categoryFallback != null) {
            Intent cat = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, categoryFallback);
            cat.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (cat.resolveActivity(pm) != null) return cat;
        }
        return new Intent(ctx, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    static void updateAll(Context ctx, AppWidgetManager mgr, int[] ids) {
        if (ids == null || ids.length == 0) return;
        for (int id : ids) {
            float[] dp = CyberStyle.resolveWidgetDp(ctx, mgr.getAppWidgetOptions(id), 350f, 72f);
            int W = 1000;
            int H = Math.max(185, Math.min(270, Math.round(W * (dp[1] / Math.max(120f, dp[0])))));
            Bitmap bmp = render(ctx, W, H);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_quickdeck);
            rv.setImageViewBitmap(R.id.img_quickdeck_bg, bmp);
            for (int i = 0; i < 5; i++) {
                Intent launch = slotIntent(ctx, i);
                PendingIntent pi = PendingIntent.getActivity(ctx, 200 + i, launch,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                rv.setOnClickPendingIntent(SLOT_IDS[i], pi);
            }
            mgr.updateAppWidget(id, rv);
        }
    }

    static Bitmap render(Context ctx) {
        return render(ctx, 1000, 190);
    }

    static Bitmap render(Context ctx, int W, int H) {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        CyberStyle.drawHudPanelMk2(c, W, H, 4f, 22f);

        float padX = 22f, gap = 14f;
        float slotW = (W - padX * 2f - gap * 4f) / 5f;
        float y0 = 20f, y1 = H - 20f;

        int frameCol = CyberStyle.frameBorderColor();
        int accentCol = CyberStyle.frameCornerAccentColor();
        int notchCol = CyberStyle.isJournalPalette() ? CyberStyle.activeHighlightColor() : CyberStyle.CYAN;

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(2.0f);

        Paint lbl = new Paint(Paint.ANTI_ALIAS_FLAG);
        lbl.setTypeface(CyberStyle.fontBold(ctx));
        lbl.setTextSize(Math.min(38f, (y1 - y0) * 0.27f));
        lbl.setTextAlign(Paint.Align.CENTER);
        lbl.setLetterSpacing(0.08f);

        Paint code = new Paint(Paint.ANTI_ALIAS_FLAG);
        code.setTypeface(CyberStyle.fontMedium(ctx));
        code.setTextSize(20f);

        for (int i = 0; i < 5; i++) {
            float x0 = padX + i * (slotW + gap);
            float x1 = x0 + slotW;
            Path sp = CyberStyle.chamferPathAsym(x0, y0, x1, y1, 16f, 16f);

            fill.setColor(0xDD0A101D);
            c.drawPath(sp, fill);

            stroke.setColor((i % 2 == 0) ? frameCol : accentCol);
            c.drawPath(sp, stroke);

            // Top accent notch aligned with calm Kiroshi/Journal palette
            fill.setColor((i % 2 == 0) ? notchCol : accentCol);
            c.drawRect(x0 + 22f, y0 + 2f, x0 + 64f, y0 + 7f, fill);

            code.setColor(CyberStyle.MUTED);
            c.drawText("[" + CODES[i] + "]", x0 + 18f, y0 + 34f, code);

            lbl.setColor(CyberStyle.TEXT);
            c.drawText(LABELS[i], (x0 + x1) * 0.5f, y1 - 32f, lbl);

            // Bottom micro bar
            fill.setColor((i % 2 == 0) ? notchCol : frameCol);
            c.drawRect(x0 + 26f, y1 - 14f, x1 - 26f, y1 - 10f, fill);
        }
        return bmp;
    }
}
