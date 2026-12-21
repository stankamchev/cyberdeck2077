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
import android.widget.RemoteViews;

public class NameplateWidgetProvider extends AppWidgetProvider {

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        updateAll(ctx, mgr, ids);
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        if ("io.stambeto.cyberdeck2077.REFRESH_ALL".equals(intent.getAction())) {
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, NameplateWidgetProvider.class));
            updateAll(ctx, mgr, ids);
        }
    }

    static void updateAll(Context ctx, AppWidgetManager mgr, int[] ids) {
        Bitmap bmp = render(ctx);
        Intent launch = new Intent(ctx, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(ctx, 100, launch,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        for (int id : ids) {
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_nameplate);
            rv.setImageViewBitmap(R.id.img_nameplate, bmp);
            rv.setOnClickPendingIntent(R.id.root_nameplate, pi);
            mgr.updateAppWidget(id, rv);
        }
    }

    static Bitmap render(Context ctx) {
        int W = 1000, H = 220;
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        CyberStyle.drawHudPanel(c, W, H, 8f, 34f, 4.5f);

        // Top hazard bar left + telemetry tag right
        CyberStyle.drawHazardStripes(c, 58f, 18f, 238f, 32f, CyberStyle.YELLOW, 12f);

        Paint meta = new Paint(Paint.ANTI_ALIAS_FLAG);
        meta.setTypeface(CyberStyle.fontMono(ctx));
        meta.setTextSize(20f);
        meta.setColor(CyberStyle.MUTED);
        meta.setLetterSpacing(0.10f);
        c.drawText("NC // 2077.05   NETRUNNER ID", 256f, 33f, meta);

        // Online green dot + tag
        Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
        dot.setColor(CyberStyle.GREEN);
        c.drawCircle(805f, 26f, 6.5f, dot);
        Paint onTxt = new Paint(meta);
        onTxt.setColor(CyberStyle.GREEN);
        c.drawText("SYS.ONLINE", 820f, 33f, onTxt);

        // Left vertical electric-yellow bar
        Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
        bar.setColor(CyberStyle.YELLOW);
        c.drawRect(34f, 54f, 46f, 174f, bar);
        bar.setColor(CyberStyle.CYAN);
        c.drawRect(34f, 180f, 46f, 196f, bar);

        // Giant Cyberpunk callsign with subtle chromatic glitch edges
        String name = CyberStyle.callsign(ctx);
        Paint title = new Paint(Paint.ANTI_ALIAS_FLAG);
        title.setTypeface(CyberStyle.fontChakra(ctx));
        title.setTextSize(name.length() > 10 ? 78f : 104f);
        title.setLetterSpacing(0.14f);
        float textW = title.measureText(name);
        float tx = Math.max(70f, (W - textW) * 0.5f);
        CyberStyle.drawGlitchText(c, name, tx, 152f, title, CyberStyle.YELLOW, 3.2f);

        // Subtle horizontal divider & bottom micro-code
        Paint div = new Paint();
        div.setColor(CyberStyle.CONTROL);
        c.drawRect(68f, 174f, W - 48f, 176f, div);

        Paint foot = new Paint(meta);
        foot.setTextSize(18f);
        foot.setColor(CyberStyle.CYAN);
        c.drawText("A059 // ASTEROIDS", 68f, 198f, foot);
        foot.setColor(CyberStyle.MUTED);
        foot.setTextAlign(Paint.Align.RIGHT);
        c.drawText("OS.5.0  ::  CYBERDECK HUD", W - 52f, 198f, foot);

        // Bottom-right hazard micro strip
        CyberStyle.drawHazardStripes(c, 420f, 186f, 590f, 196f, CyberStyle.RED, 10f);

        return bmp;
    }
}
