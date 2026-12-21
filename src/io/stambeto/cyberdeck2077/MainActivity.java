package io.stambeto.cyberdeck2077;

import android.app.Activity;
import android.Manifest;
import android.content.pm.PackageManager;
import android.content.Intent;
import android.os.Bundle;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Setup and preview screen for the Cyberdeck 2077 widgets and icon pack. */
public final class MainActivity extends Activity {
    private TextView stepAccess;
    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(CyberStyle.BG_DEEP);
        getWindow().setNavigationBarColor(CyberStyle.BG_DEEP);
        getWindow().getDecorView().setSystemUiVisibility(0);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(CyberStyle.BG_DEEP);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(28), dp(20), dp(28));
        scroll.addView(page);

        TextView tag = text("NIGHT CITY // PERSONAL SYSTEM", 12, CyberStyle.CYAN, true);
        tag.setLetterSpacing(0.12f);
        page.addView(tag);
        TextView title = text("CYBERDECK\n2077", 42, CyberStyle.TEXT, true);
        title.setTypeface(CyberStyle.fontChakra(this));
        title.setLineSpacing(-dp(3), 1f);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(-1, -2);
        titleLp.topMargin = dp(7);
        page.addView(title, titleLp);
        TextView intro = text("A custom icon pack and eleven live home-screen HUD widgets for your Nothing Phone.", 16, CyberStyle.TEXT, false);
        intro.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams introLp = new LinearLayout.LayoutParams(-1, -2);
        introLp.topMargin = dp(10);
        page.addView(intro, introLp);

        section(page, "01 // HOME SCREEN WIDGETS");
        card(page, "ID BANNER", "4 × 1   •   Callsign and status strip");
        card(page, "NIGHT CITY CHRONO", "4 × 2   •   Clock and calendar");
        card(page, "CYBERWARE VITALS", "2 × 2   •   Battery, memory and storage");
        card(page, "SECTOR WEATHER", "2 × 2   •   Current weather for Burgas");
        card(page, "NETRUNNER QUICK DECK", "4 × 1   •   AI, mail, maps, media and settings");
        card(page, "STEP COUNTER", "2 × 2   •   Daily steps from the phone motion sensor");
        card(page, "RADIO // NIGHT FM", "4 × 2   •   All 15 Cyberpunk 2077 radio stations with live animated EQ");
        card(page, "SECTOR // MAP", "2 × 2 → 4 × 2   •   Live GPS Kiroshi minimap, waypoints, drive/walk ETA & Google Maps");
        card(page, "CYBERWARE // QUICK TOGGLES", "4 × 2   •   Torch, Focus (DND), 5G/Wi-Fi and Location (GPS) HUD switches");
        card(page, "NEURAL LINK // SELECT AI", "4 × 3 → 4 × 4   •   Perplexity, Gemini, Claude, ChatGPT, Muse & Grok launcher");
        card(page, "DATA SHARD // QR", "4 × 2   •   Scannable Hotspot & Wi-Fi QR code with privacy auto-hide & fullscreen scan");

        section(page, "02 // ADD A WIDGET");
        TextView how = text("Long-press an empty area on the home screen → Widgets → Cyberdeck 2077. Drag a panel onto the page. Tap the weather or vitals panel to refresh it.", 15, CyberStyle.TEXT, false);
        how.setLineSpacing(dp(5), 1f);
        page.addView(how);

        stepAccess = text("ENABLE STEP COUNTER ACCESS", 14, CyberStyle.CYAN, true);
        stepAccess.setPadding(dp(13), dp(12), dp(13), dp(12));
        GradientDrawable accessBg = new GradientDrawable();
        accessBg.setColor(0xff111521);
        accessBg.setStroke(dp(1), CyberStyle.CYAN);
        accessBg.setCornerRadius(dp(3));
        stepAccess.setBackground(accessBg);
        stepAccess.setOnClickListener(v -> {
            if (checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED) {
                stepAccess.setText("STEP COUNTER ACCESS ENABLED");
            } else {
                requestPermissions(new String[]{Manifest.permission.ACTIVITY_RECOGNITION}, 2077);
            }
        });
        LinearLayout.LayoutParams accessLp = new LinearLayout.LayoutParams(-1, -2);
        accessLp.topMargin = dp(12);
        page.addView(stepAccess, accessLp);

        TextView sectorBtn = text("CONFIGURE SECTOR // MAP WAYPOINTS", 14, CyberStyle.RED, true);
        sectorBtn.setPadding(dp(13), dp(12), dp(13), dp(12));
        GradientDrawable sectorBg = new GradientDrawable();
        sectorBg.setColor(0xff1f0c14);
        sectorBg.setStroke(dp(1), CyberStyle.RED);
        sectorBg.setCornerRadius(dp(3));
        sectorBtn.setBackground(sectorBg);
        sectorBtn.setOnClickListener(v -> startActivity(new Intent(this, SectorConfigActivity.class)));
        LinearLayout.LayoutParams secLp = new LinearLayout.LayoutParams(-1, -2);
        secLp.topMargin = dp(10);
        page.addView(sectorBtn, secLp);

        TextView qrBtn = text("CONFIGURE DATA SHARD // HOTSPOT & WI-FI QR", 14, CyberStyle.CYAN, true);
        qrBtn.setPadding(dp(13), dp(12), dp(13), dp(12));
        GradientDrawable qrBg = new GradientDrawable();
        qrBg.setColor(0xff0e1b28);
        qrBg.setStroke(dp(1), CyberStyle.CYAN);
        qrBg.setCornerRadius(dp(3));
        qrBtn.setBackground(qrBg);
        qrBtn.setOnClickListener(v -> startActivity(new Intent(this, QrShardConfigActivity.class)));
        LinearLayout.LayoutParams qrLp = new LinearLayout.LayoutParams(-1, -2);
        qrLp.topMargin = dp(10);
        page.addView(qrBtn, qrLp);

        section(page, "03 // CUSTOM ICONS");
        TextView icons = text("The pack includes 63 matching app icons. Nothing OS 5's Add button sent this pack to a Play Store search, so the launcher did not apply it. The pack remains available to launchers that support the ADW/Nova icon-pack format.", 15, CyberStyle.TEXT, false);
        icons.setLineSpacing(dp(5), 1f);
        page.addView(icons);

        TextView footer = text("NEURAL LINK THEME  //  #FF2D55 • #00E5FF  •  NIGHT CITY", 11, CyberStyle.MUTED, true);
        footer.setLetterSpacing(0.04f);
        LinearLayout.LayoutParams footLp = new LinearLayout.LayoutParams(-1, -2);
        footLp.topMargin = dp(30);
        page.addView(footer, footLp);
        setContentView(scroll);
        if (checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED) {
            stepAccess.setText("STEP COUNTER ACCESS ENABLED");
        }
    }

    private TextView text(String value, int size, int color, boolean mono) {
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setTypeface(mono ? CyberStyle.fontSemiBold(this) : CyberStyle.fontMedium(this));
        return v;
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == 2077 && stepAccess != null) {
            boolean granted = results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED;
            stepAccess.setText(granted ? "STEP COUNTER ACCESS ENABLED" : "ENABLE STEP COUNTER ACCESS");
            if (granted) {
                sendBroadcast(new Intent(this, StepsWidgetProvider.class)
                        .setAction("io.stambeto.cyberdeck2077.REFRESH_STEPS"));
            }
        }
    }

    private void section(LinearLayout parent, String label) {
        TextView t = text(label, 13, CyberStyle.RED, true);
        t.setLetterSpacing(0.06f);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(28);
        p.bottomMargin = dp(10);
        parent.addView(t, p);
    }

    private void card(LinearLayout parent, String heading, String detail) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(11), dp(14), dp(11));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff111521, 0xff090b12});
        bg.setStroke(dp(1), 0x55ff2d55);
        bg.setCornerRadius(dp(3));
        box.setBackground(bg);
        TextView h = text(heading, 14, CyberStyle.CYAN, true);
        h.setLetterSpacing(0.04f);
        box.addView(h);
        TextView d = text(detail, 13, CyberStyle.MUTED, false);
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(-1, -2);
        dp.topMargin = dp(3);
        box.addView(d, dp);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(7);
        parent.addView(box, lp);
    }
}
