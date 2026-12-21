package io.stambeto.cyberdeck2077;

import android.app.ActivityManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.BatteryManager;
import android.os.Environment;
import android.os.StatFs;
import android.widget.RemoteViews;
import java.util.Locale;

public class TelemetryWidgetProvider extends AppWidgetProvider {

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        updateAll(ctx, mgr, ids);
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, TelemetryWidgetProvider.class));
        if (ids != null && ids.length > 0) updateAll(ctx, mgr, ids);
    }

    static void updateAll(Context ctx, AppWidgetManager mgr, int[] ids) {
        Bitmap bmp = render(ctx);
        Intent refresh = new Intent(ctx, TelemetryWidgetProvider.class);
        refresh.setAction("io.stambeto.cyberdeck2077.REFRESH_ALL");
        PendingIntent pi = PendingIntent.getBroadcast(ctx, 102, refresh,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        for (int id : ids) {
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_telemetry);
            rv.setImageViewBitmap(R.id.img_telemetry, bmp);
            rv.setOnClickPendingIntent(R.id.root_telemetry, pi);
            mgr.updateAppWidget(id, rv);
        }
    }

    static Bitmap render(Context ctx) {
        int W = 480, H = 480;
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        CyberStyle.drawHudPanel(c, W, H, 8f, 34f, 4.5f);

        // Battery info
        Intent b = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int level = 0, scale = 100, temp10 = 0, voltMv = 0, status = 0;
        if (b != null) {
            level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, 0);
            scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            temp10 = b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
            voltMv = b.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
            status = b.getIntExtra(BatteryManager.EXTRA_STATUS, 0);
        }
        float battPct = Math.max(0f, Math.min(1f, level / (float) Math.max(1, scale)));
        int battInt = Math.round(battPct * 100f);
        boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING
                || status == BatteryManager.BATTERY_STATUS_FULL;
        int battColor = battInt <= 20 ? CyberStyle.RED : (battInt <= 40 ? CyberStyle.AMBER : CyberStyle.GREEN);

        // RAM info
        ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        float ramFrac = 0.5f;
        double ramUsedGb = 0, ramTotGb = 0;
        if (am != null) {
            am.getMemoryInfo(mi);
            ramTotGb = mi.totalMem / (1024.0 * 1024.0 * 1024.0);
            ramUsedGb = (mi.totalMem - mi.availMem) / (1024.0 * 1024.0 * 1024.0);
            ramFrac = (float) Math.max(0, Math.min(1, ramUsedGb / Math.max(0.1, ramTotGb)));
        }

        // Storage info
        StatFs sf = new StatFs(Environment.getDataDirectory().getPath());
        long totBytes = sf.getTotalBytes();
        long availBytes = sf.getAvailableBytes();
        double stTotGb = totBytes / (1024.0 * 1024.0 * 1024.0);
        double stUsedGb = (totBytes - availBytes) / (1024.0 * 1024.0 * 1024.0);
        float stFrac = (float) Math.max(0, Math.min(1, stUsedGb / Math.max(0.1, stTotGb)));

        // Header
        Paint hdr = new Paint(Paint.ANTI_ALIAS_FLAG);
        hdr.setTypeface(CyberStyle.fontMono(ctx));
        hdr.setTextSize(20f);
        hdr.setColor(CyberStyle.YELLOW);
        hdr.setLetterSpacing(0.10f);
        c.drawText("VITALS // A059", 36f, 52f, hdr);
        CyberStyle.drawHazardStripes(c, 315f, 34f, 444f, 48f, charging ? CyberStyle.GREEN : CyberStyle.YELLOW, 10f);

        Paint div = new Paint();
        div.setColor(CyberStyle.CONTROL);
        c.drawRect(34f, 66f, W - 34f, 69f, div);

        // Big Battery readout
        Paint big = new Paint(Paint.ANTI_ALIAS_FLAG);
        big.setTypeface(CyberStyle.fontChakra(ctx));
        big.setTextSize(88f);
        CyberStyle.drawGlitchText(c, battInt + "%", 36f, 160f, big, battColor, 2.2f);

        Paint statP = new Paint(hdr);
        statP.setTextSize(19f);
        statP.setColor(charging ? CyberStyle.GREEN : CyberStyle.MUTED);
        c.drawText(charging ? "PWR: CHG" : "PWR: BAT", 280f, 118f, statP);
        statP.setColor(CyberStyle.TEXT);
        c.drawText(String.format(Locale.US, "%.1f°C", temp10 / 10f), 280f, 148f, statP);
        statP.setColor(CyberStyle.MUTED);
        c.drawText(String.format(Locale.US, "%.2f V", voltMv / 1000f), 280f, 178f, statP);

        CyberStyle.drawSegmentedBar(c, 36f, 190f, 408f, 22f, 16, battPct, battColor);

        // RAM bar
        Paint lbl = new Paint(hdr);
        lbl.setTextSize(21f);
        lbl.setColor(CyberStyle.CYAN);
        c.drawText("RAM // MEMORY", 36f, 266f, lbl);
        lbl.setTextAlign(Paint.Align.RIGHT);
        lbl.setColor(CyberStyle.TEXT);
        c.drawText(String.format(Locale.US, "%.1f / %.0f GB", ramUsedGb, ramTotGb), W - 36f, 266f, lbl);
        CyberStyle.drawSegmentedBar(c, 36f, 282f, 408f, 20f, 16, ramFrac, CyberStyle.CYAN);

        // Storage bar
        lbl.setTextAlign(Paint.Align.LEFT);
        lbl.setColor(CyberStyle.YELLOW);
        c.drawText("ROM // STORAGE", 36f, 354f, lbl);
        lbl.setTextAlign(Paint.Align.RIGHT);
        lbl.setColor(CyberStyle.TEXT);
        c.drawText(String.format(Locale.US, "%.0f / %.0f GB", stUsedGb, stTotGb), W - 36f, 354f, lbl);
        CyberStyle.drawSegmentedBar(c, 36f, 370f, 408f, 20f, 16, stFrac, CyberStyle.YELLOW);

        // Footer
        Paint foot = new Paint(hdr);
        foot.setTextSize(17f);
        foot.setColor(CyberStyle.MUTED);
        c.drawText("TAP TO RE-SCAN", 36f, 438f, foot);
        foot.setTextAlign(Paint.Align.RIGHT);
        foot.setColor(CyberStyle.MAGENTA);
        c.drawText("HEALTH: OK", W - 36f, 438f, foot);

        return bmp;
    }
}
