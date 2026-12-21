package io.stambeto.cyberdeck2077;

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
import android.provider.Settings;
import android.widget.RemoteViews;

public class QuickDeckWidgetProvider extends AppWidgetProvider {

    private static final String[] LABELS = {"AI", "MAIL", "MAPS", "MEDIA", "SYS"};
    private static final String[] CODES  = {"01", "02", "03", "04", "05"};
    private static final int[] ACCENTS   = {
            CyberStyle.YELLOW, CyberStyle.CYAN, CyberStyle.GREEN, CyberStyle.MAGENTA, CyberStyle.YELLOW
    };
    private static final int[] SLOT_IDS  = {R.id.slot_0, R.id.slot_1, R.id.slot_2, R.id.slot_3, R.id.slot_4};

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        updateAll(ctx, mgr, ids);
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        if ("io.stambeto.cyberdeck2077.REFRESH_ALL".equals(intent.getAction())) {
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, QuickDeckWidgetProvider.class));
            updateAll(ctx, mgr, ids);
        }
    }

    private static Intent slotIntent(Context ctx, int idx) {
        String[] pkgs;
        switch (idx) {
            case 0: pkgs = new String[]{"com.openai.chatgpt", "com.anthropic.claude", "com.google.android.apps.bard"}; break;
            case 1: pkgs = new String[]{"com.google.android.gm", "com.microsoft.office.outlook"}; break;
            case 2: pkgs = new String[]{"com.google.android.apps.maps", "com.waze"}; break;
            case 3: pkgs = new String[]{"com.google.android.apps.youtube.music", "com.google.android.youtube", "org.videolan.vlc"}; break;
            default: return new Intent(Settings.ACTION_SETTINGS);
        }
        for (String p : pkgs) {
            Intent i = ctx.getPackageManager().getLaunchIntentForPackage(p);
            if (i != null) return i;
        }
        return new Intent(ctx, MainActivity.class);
    }

    static void updateAll(Context ctx, AppWidgetManager mgr, int[] ids) {
        Bitmap bmp = render(ctx);
        for (int id : ids) {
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
        int W = 1000, H = 190;
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        CyberStyle.drawHudPanel(c, W, H, 6f, 24f, 4f);

        float padX = 22f, gap = 14f;
        float slotW = (W - padX * 2f - gap * 4f) / 5f;
        float y0 = 24f, y1 = H - 24f;

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(2.6f);

        Paint lbl = new Paint(Paint.ANTI_ALIAS_FLAG);
        lbl.setTypeface(CyberStyle.fontChakra(ctx));
        lbl.setTextSize(34f);
        lbl.setTextAlign(Paint.Align.CENTER);
        lbl.setLetterSpacing(0.08f);

        Paint code = new Paint(Paint.ANTI_ALIAS_FLAG);
        code.setTypeface(CyberStyle.fontMono(ctx));
        code.setTextSize(16f);

        for (int i = 0; i < 5; i++) {
            float x0 = padX + i * (slotW + gap);
            float x1 = x0 + slotW;
            Path sp = CyberStyle.chamferPathAsym(x0, y0, x1, y1, 18f, 18f);

            fill.setColor(0xFF0A0E18);
            c.drawPath(sp, fill);

            stroke.setColor(ACCENTS[i]);
            c.drawPath(sp, stroke);

            // Top accent notch
            fill.setColor(ACCENTS[i]);
            c.drawRect(x0 + 22f, y0 + 2f, x0 + 68f, y0 + 9f, fill);

            code.setColor(CyberStyle.MUTED);
            c.drawText("[" + CODES[i] + "]", x0 + 18f, y0 + 36f, code);

            lbl.setColor(i == 0 || i == 4 ? CyberStyle.YELLOW : CyberStyle.TEXT);
            c.drawText(LABELS[i], (x0 + x1) * 0.5f, y1 - 38f, lbl);

            // Bottom micro bar
            fill.setColor(ACCENTS[i]);
            c.drawRect(x0 + 26f, y1 - 16f, x1 - 26f, y1 - 11f, fill);
        }
        return bmp;
    }
}
