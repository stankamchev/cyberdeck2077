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

        CyberStyle.drawHudPanel(c, W, H, 8f, 24f, 4.5f);

        // Unified Weather-style header: title at left (x=36), red stripes + SYS.ONLINE dot on right
        CyberStyle.drawWidgetHeaderAt(ctx, c, W, 46f, 58f, CyberStyle.HDR_TEXT_SIZE,
                "NETRUNNER ID // NC 2077",
                true, CyberStyle.RED,
                true, CyberStyle.CYAN,
                "SYS.ONLINE", CyberStyle.CYAN,
                true);

        // Left vertical crimson & cyan accent bar
        Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
        bar.setColor(CyberStyle.RED);
        c.drawRect(36f, 70f, 46f, 152f, bar);
        bar.setColor(CyberStyle.CYAN);
        c.drawRect(36f, 158f, 46f, 170f, bar);

        // Giant Cyberpunk callsign in Rajdhani Bold with subtle chromatic glitch edges
        String name = CyberStyle.callsign(ctx);
        Paint title = new Paint(Paint.ANTI_ALIAS_FLAG);
        title.setTypeface(CyberStyle.fontBold(ctx));
        title.setTextSize(name.length() > 10 ? 84f : 112f);
        title.setLetterSpacing(0.14f);
        float textW = title.measureText(name);
        float tx = Math.max(70f, (W - textW) * 0.5f);
        CyberStyle.drawGlitchText(c, name, tx, 150f, title, CyberStyle.TEXT, 3.0f);

        // Subtle horizontal divider & larger brighter Rajdhani Medium footer
        Paint div = new Paint();
        div.setColor(CyberStyle.CONTROL);
        c.drawRect(36f, 168f, W - 36f, 170f, div);

        Paint foot = new Paint(Paint.ANTI_ALIAS_FLAG);
        foot.setTypeface(CyberStyle.fontMedium(ctx));
        foot.setTextSize(22f);
        foot.setLetterSpacing(0.08f);
        foot.setColor(CyberStyle.CYAN);
        c.drawText("A059 // ASTEROIDS", 36f, 198f, foot);
        foot.setColor(CyberStyle.MUTED);
        foot.setTextAlign(Paint.Align.RIGHT);
        c.drawText("OS.5.0  ::  CYBERDECK HUD", W - 36f, 198f, foot);

        return bmp;
    }
}
