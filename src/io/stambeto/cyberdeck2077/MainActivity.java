package io.stambeto.cyberdeck2077;

import android.Manifest;
import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Setup, profile, city weather/chrono configuration, and overview screen for Cyberdeck 2077. */
public final class MainActivity extends Activity {
    private static final int REQ_STEPS = 2077;
    private static final int REQ_GPS_WEATHER = 2078;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private TextView stepAccess;
    private EditText callsignInput;
    private EditText cityInput;
    private Button autoGpsBtn;
    private Button setCityBtn;
    private TextView profileFeedback;
    private TextView cityModeLabel;
    private TextView sysThemeStatus;
    private Button themeCyberCyanBtn;
    private Button themeCyberCrimsonBtn;
    private Button themeOsMonoBtn;
    private Button themeOsWallBtn;
    private TextView sysThemeNote;

    private int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    private GradientDrawable panel(int fill, int stroke) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fill);
        bg.setStroke(dp(1), stroke);
        bg.setCornerRadius(dp(4));
        return bg;
    }

    private EditText makeInput(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(CyberStyle.MUTED);
        e.setTextColor(CyberStyle.TEXT);
        e.setTextSize(15);
        e.setSingleLine(true);
        e.setTypeface(CyberStyle.fontMedium(this));
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        e.setBackground(panel(0xFF070A12, CyberStyle.CONTROL));
        return e;
    }

    private Button makeBtn(String label, int textColor, int fillColor, int borderColor) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(13);
        b.setTextColor(textColor);
        b.setTypeface(CyberStyle.fontSemiBold(this));
        b.setAllCaps(false);
        b.setPadding(dp(10), dp(6), dp(10), dp(6));
        b.setBackground(panel(fillColor, borderColor));
        return b;
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(CyberStyle.BG_DEEP);
        getWindow().setNavigationBarColor(CyberStyle.BG_DEEP);
        getWindow().getDecorView().setSystemUiVisibility(0);

        final ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(CyberStyle.BG_DEEP);
        final LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(24), dp(20), dp(28));
        scroll.addView(page);

        scroll.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int top = insets.getInsets(WindowInsets.Type.systemBars()).top;
                int sysBottom = insets.getInsets(WindowInsets.Type.systemBars()).bottom;
                int imeBottom = insets.getInsets(WindowInsets.Type.ime()).bottom;
                page.setPadding(dp(20), top + dp(16), dp(20), Math.max(sysBottom, imeBottom) + dp(28));
                return insets;
            }
        });

        TextView tag = text("NIGHT CITY // PERSONAL SYSTEM  •  " + CyberStyle.deviceTag(), 12, CyberStyle.CYAN, true);
        tag.setLetterSpacing(0.10f);
        page.addView(tag);

        TextView title = text("CYBERDECK\n2077", 42, CyberStyle.TEXT, true);
        title.setTypeface(CyberStyle.fontBold(this));
        title.setLineSpacing(-dp(3), 1f);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(-1, -2);
        titleLp.topMargin = dp(6);
        page.addView(title, titleLp);

        TextView intro = text("A custom Cyberpunk 2077 icon pack and eleven live home-screen HUD widgets for any Android 12+ phone.", 15, CyberStyle.TEXT, false);
        intro.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams introLp = new LinearLayout.LayoutParams(-1, -2);
        introLp.topMargin = dp(8);
        page.addView(intro, introLp);

        // --- 01 // PROFILE & WEATHER SECTOR OPTIONS ---
        section(page, "01 // NETRUNNER PROFILE & WEATHER SECTOR");
        LinearLayout profileCard = new LinearLayout(this);
        profileCard.setOrientation(LinearLayout.VERTICAL);
        profileCard.setPadding(dp(14), dp(14), dp(14), dp(14));
        profileCard.setBackground(panel(0xFF0C101B, 0x66FF2D55));
        page.addView(profileCard);

        TextView csLbl = text("CALLSIGN (SHOWN ON ID BANNER WIDGET)", 12, CyberStyle.MUTED, true);
        profileCard.addView(csLbl);

        LinearLayout csRow = new LinearLayout(this);
        csRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams csrLp = new LinearLayout.LayoutParams(-1, -2);
        csrLp.topMargin = dp(6);
        profileCard.addView(csRow, csrLp);

        callsignInput = makeInput("Callsign (e.g. V, NETRUNNER, JOHNNY)");
        callsignInput.setText(CyberStyle.callsign(this));
        csRow.addView(callsignInput, new LinearLayout.LayoutParams(0, -2, 1f));

        Button saveCsBtn = makeBtn("SAVE", CyberStyle.TEXT, 0xFF210E16, CyberStyle.RED);
        saveCsBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { saveCallsign(); }
        });
        LinearLayout.LayoutParams sbLp = new LinearLayout.LayoutParams(dp(78), dp(44));
        sbLp.leftMargin = dp(8);
        csRow.addView(saveCsBtn, sbLp);

        // Weather & Chrono City control
        cityModeLabel = text("", 12, CyberStyle.CYAN, true);
        LinearLayout.LayoutParams cmLp = new LinearLayout.LayoutParams(-1, -2);
        cmLp.topMargin = dp(14);
        profileCard.addView(cityModeLabel, cmLp);

        LinearLayout cityRow = new LinearLayout(this);
        cityRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams crLp = new LinearLayout.LayoutParams(-1, -2);
        crLp.topMargin = dp(6);
        profileCard.addView(cityRow, crLp);

        cityInput = makeInput("Custom city (e.g. Tokyo, London, Burgas)");
        cityRow.addView(cityInput, new LinearLayout.LayoutParams(0, -2, 1f));

        setCityBtn = makeBtn("SET CITY", CyberStyle.CYAN, 0xFF0E1B28, CyberStyle.CYAN);
        setCityBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { searchAndSetCity(); }
        });
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(dp(92), dp(44));
        scLp.leftMargin = dp(8);
        cityRow.addView(setCityBtn, scLp);

        autoGpsBtn = makeBtn("AUTO-DETECT CITY FROM LIVE GPS", CyberStyle.CYAN, 0xFF0E1B28, CyberStyle.CYAN);
        autoGpsBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { enableAutoGpsCity(); }
        });
        LinearLayout.LayoutParams agLp = new LinearLayout.LayoutParams(-1, dp(42));
        agLp.topMargin = dp(8);
        profileCard.addView(autoGpsBtn, agLp);

        profileFeedback = text("", 13, CyberStyle.CYAN, true);
        LinearLayout.LayoutParams pfLp = new LinearLayout.LayoutParams(-1, -2);
        pfLp.topMargin = dp(8);
        profileCard.addView(profileFeedback, pfLp);

        // --- 02 // SYSTEM THEME SWITCHER (CYBERDECK FIRST, THEN OS DEFAULTS) ---
        section(page, "02 // SYSTEM THEME (CYBERDECK / OS)");
        LinearLayout themeCard = new LinearLayout(this);
        themeCard.setOrientation(LinearLayout.VERTICAL);
        themeCard.setPadding(dp(14), dp(14), dp(14), dp(14));
        themeCard.setBackground(panel(0xFF0C101B, 0x6600E5FF));
        page.addView(themeCard);

        sysThemeStatus = text("ACTIVE SYSTEM THEME // CHECKING...", 12, CyberStyle.CYAN, true);
        themeCard.addView(sysThemeStatus);

        TextView cyberGroupLbl = text("CYBERDECK THEMES", 11, CyberStyle.MUTED, true);
        LinearLayout.LayoutParams cgLp = new LinearLayout.LayoutParams(-1, -2);
        cgLp.topMargin = dp(10);
        cgLp.bottomMargin = dp(6);
        themeCard.addView(cyberGroupLbl, cgLp);

        LinearLayout cyberThemeRow = new LinearLayout(this);
        cyberThemeRow.setOrientation(LinearLayout.HORIZONTAL);
        themeCard.addView(cyberThemeRow, new LinearLayout.LayoutParams(-1, dp(44)));

        themeCyberCyanBtn = makeBtn("CYBERDECK // CYAN", CyberStyle.CYAN, 0xFF0E1B28, CyberStyle.CYAN);
        themeCyberCyanBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { onSelectSystemTheme(SystemThemeManager.ID_CYBER_CYAN); }
        });
        LinearLayout.LayoutParams tcL = new LinearLayout.LayoutParams(0, -1, 1f);
        tcL.rightMargin = dp(8);
        cyberThemeRow.addView(themeCyberCyanBtn, tcL);

        themeCyberCrimsonBtn = makeBtn("CYBERDECK // CRIMSON", CyberStyle.RED, 0xFF210E16, CyberStyle.RED);
        themeCyberCrimsonBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { onSelectSystemTheme(SystemThemeManager.ID_CYBER_CRIMSON); }
        });
        cyberThemeRow.addView(themeCyberCrimsonBtn, new LinearLayout.LayoutParams(0, -1, 1f));

        TextView osGroupLbl = text("OS DEFAULT THEMES (NOTHING OS / ANDROID)", 11, CyberStyle.MUTED, true);
        LinearLayout.LayoutParams ogLp = new LinearLayout.LayoutParams(-1, -2);
        ogLp.topMargin = dp(12);
        ogLp.bottomMargin = dp(6);
        themeCard.addView(osGroupLbl, ogLp);

        LinearLayout osThemeRow = new LinearLayout(this);
        osThemeRow.setOrientation(LinearLayout.HORIZONTAL);
        themeCard.addView(osThemeRow, new LinearLayout.LayoutParams(-1, dp(44)));

        themeOsMonoBtn = makeBtn("OS // BLACK & WHITE", CyberStyle.TEXT, 0xFF141822, CyberStyle.CONTROL);
        themeOsMonoBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { onSelectSystemTheme(SystemThemeManager.ID_OS_MONO); }
        });
        LinearLayout.LayoutParams toL = new LinearLayout.LayoutParams(0, -1, 1f);
        toL.rightMargin = dp(8);
        osThemeRow.addView(themeOsMonoBtn, toL);

        themeOsWallBtn = makeBtn("OS // WALLPAPER", CyberStyle.MUTED, 0xFF0B0F18, CyberStyle.CONTROL);
        themeOsWallBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { onSelectSystemTheme(SystemThemeManager.ID_OS_WALLPAPER); }
        });
        osThemeRow.addView(themeOsWallBtn, new LinearLayout.LayoutParams(0, -1, 1f));

        sysThemeNote = text("", 12, CyberStyle.MUTED, false);
        LinearLayout.LayoutParams snLp = new LinearLayout.LayoutParams(-1, -2);
        snLp.topMargin = dp(10);
        themeCard.addView(sysThemeNote, snLp);

        // --- 03 // QUICK CONFIG SHORTCUTS ---
        section(page, "03 // WIDGET CONFIGURATION & PERMISSIONS");

        TextView sectorBtn = text("CONFIGURE SECTOR // MAP WAYPOINTS", 14, CyberStyle.RED, true);
        sectorBtn.setPadding(dp(13), dp(12), dp(13), dp(12));
        sectorBtn.setBackground(panel(0xFF1F0C14, CyberStyle.RED));
        sectorBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, SectorConfigActivity.class)); }
        });
        page.addView(sectorBtn, new LinearLayout.LayoutParams(-1, -2));

        TextView qrBtn = text("CONFIGURE DATA SHARD // HOTSPOT & WI-FI QR", 14, CyberStyle.CYAN, true);
        qrBtn.setPadding(dp(13), dp(12), dp(13), dp(12));
        qrBtn.setBackground(panel(0xFF0E1B28, CyberStyle.CYAN));
        qrBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, QrShardConfigActivity.class)); }
        });
        LinearLayout.LayoutParams qrLp = new LinearLayout.LayoutParams(-1, -2);
        qrLp.topMargin = dp(10);
        page.addView(qrBtn, qrLp);

        stepAccess = text("ENABLE STEP COUNTER ACCESS", 14, CyberStyle.CYAN, true);
        stepAccess.setPadding(dp(13), dp(12), dp(13), dp(12));
        stepAccess.setBackground(panel(0xFF111521, CyberStyle.CYAN));
        stepAccess.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED) {
                    stepAccess.setText("STEP COUNTER ACCESS ENABLED");
                } else {
                    requestPermissions(new String[]{Manifest.permission.ACTIVITY_RECOGNITION}, REQ_STEPS);
                }
            }
        });
        LinearLayout.LayoutParams accessLp = new LinearLayout.LayoutParams(-1, -2);
        accessLp.topMargin = dp(10);
        page.addView(stepAccess, accessLp);

        // --- 04 // HOME SCREEN WIDGETS ---
        section(page, "04 // HOME SCREEN WIDGETS");
        card(page, "ID BANNER", "4 × 1   •   Customizable callsign, device tag, and status strip");
        card(page, "NIGHT CITY CHRONO", "4 × 2   •   Rajdhani clock, date line, and live monthly calendar");
        card(page, "CYBERWARE VITALS", "2 × 2   •   Battery, temperature, voltage, RAM, and storage");
        card(page, "SECTOR WEATHER", "2 × 2   •   Live weather via Auto GPS or any custom city worldwide");
        card(page, "CYBERWARE // QUICK TOGGLES", "4 × 2   •   Torch, Focus (DND), 5G/Wi-Fi, and Location (GPS) HUD switches");
        card(page, "SECTOR // MAP", "2 × 2 → 4 × 2   •   Live GPS Kiroshi minimap, waypoints, drive/walk ETA & Google Maps");
        card(page, "NEURAL LINK // SELECT AI", "4 × 3 → 4 × 4   •   Perplexity, Gemini, Claude, ChatGPT, Muse & Grok launcher");
        card(page, "DATA SHARD // QR", "4 × 2   •   Scannable Hotspot & Wi-Fi QR code with privacy auto-hide & fullscreen scan");
        card(page, "RADIO // NIGHT FM", "4 × 2   •   All 15 Cyberpunk 2077 radio stations with live animated EQ");
        card(page, "STEP COUNTER", "2 × 2   •   Daily steps from the phone motion sensor");
        card(page, "NETRUNNER QUICK DECK", "4 × 1   •   AI, mail, maps, media and settings");

        section(page, "05 // ADD A WIDGET & CUSTOM ICONS");
        TextView how = text("Long-press an empty area on your home screen → Widgets → Cyberdeck 2077, then drag any panel onto the page. The pack also ships 64 matching icons in standard ADW/Nova format.", 15, CyberStyle.TEXT, false);
        how.setLineSpacing(dp(5), 1f);
        page.addView(how);

        TextView footer = text("NEURAL LINK THEME  //  #FF2D55 • #00E5FF  •  " + CyberStyle.osTag(), 11, CyberStyle.MUTED, true);
        footer.setLetterSpacing(0.04f);
        LinearLayout.LayoutParams footLp = new LinearLayout.LayoutParams(-1, -2);
        footLp.topMargin = dp(24);
        page.addView(footer, footLp);

        setContentView(scroll);
        refreshProfileStatus();
        refreshSystemThemeUi();
        if (checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED) {
            stepAccess.setText("STEP COUNTER ACCESS ENABLED");
        }
    }

    @Override protected void onResume() {
        super.onResume();
        refreshProfileStatus();
        refreshSystemThemeUi();
    }

    private void onSelectSystemTheme(String themeId) {
        if (!SystemThemeManager.canApplySystemTheme(this)) {
            sysThemeNote.setTextColor(CyberStyle.RED);
            sysThemeNote.setText("Grant WRITE_SECURE_SETTINGS via ADB for 1-tap system theme switching, or use Android's Wallpaper & Style settings.");
            SystemThemeManager.openSystemWallpaperStyleSettings(this);
            return;
        }
        boolean ok = SystemThemeManager.applyTheme(this, themeId);
        refreshSystemThemeUi();
        if (ok) {
            sysThemeNote.setTextColor(CyberStyle.CYAN);
            sysThemeNote.setText("APPLIED // " + SystemThemeManager.displayName(themeId)
                    + " — Quick Settings, switches & Material You apps updated.");
        } else {
            sysThemeNote.setTextColor(CyberStyle.RED);
            sysThemeNote.setText("Could not update system theme on this ROM.");
        }
    }

    private void refreshSystemThemeUi() {
        String active = SystemThemeManager.detectActiveTheme(this);
        sysThemeStatus.setText("ACTIVE SYSTEM THEME  //  " + SystemThemeManager.displayName(active));

        styleThemeBtn(themeCyberCyanBtn, SystemThemeManager.ID_CYBER_CYAN.equals(active), CyberStyle.CYAN, 0xFF0E2333);
        styleThemeBtn(themeCyberCrimsonBtn, SystemThemeManager.ID_CYBER_CRIMSON.equals(active), CyberStyle.RED, 0xFF290F1A);
        styleThemeBtn(themeOsMonoBtn, SystemThemeManager.ID_OS_MONO.equals(active), CyberStyle.TEXT, 0xFF1F2430);
        styleThemeBtn(themeOsWallBtn, SystemThemeManager.ID_OS_WALLPAPER.equals(active), CyberStyle.TEXT, 0xFF1A202D);

        if (!SystemThemeManager.canApplySystemTheme(this)) {
            sysThemeNote.setTextColor(CyberStyle.MUTED);
            sysThemeNote.setText("One-time ADB unlock needed for 1-tap system theme switching: adb shell pm grant io.stambeto.cyberdeck2077 android.permission.WRITE_SECURE_SETTINGS");
        } else if (sysThemeNote.getText().length() == 0) {
            sysThemeNote.setTextColor(CyberStyle.MUTED);
            sysThemeNote.setText("1-tap system palette unlocked. Switch anytime between Cyberdeck Cyan/Crimson and stock OS Black & White or Dynamic Wallpaper.");
        }
    }

    private void styleThemeBtn(Button b, boolean selected, int accent, int activeFill) {
        b.setTextColor(selected ? accent : CyberStyle.MUTED);
        b.setBackground(panel(selected ? activeFill : 0xFF0B0F18, selected ? accent : CyberStyle.CONTROL));
    }

    private void saveCallsign() {
        String val = callsignInput.getText().toString().trim();
        if (val.isEmpty()) {
            profileFeedback.setTextColor(CyberStyle.RED);
            profileFeedback.setText("Enter a callsign (e.g. V or NETRUNNER).");
            return;
        }
        CyberStyle.setCallsign(this, val);
        callsignInput.setText(CyberStyle.callsign(this));
        AppWidgetManager mgr = AppWidgetManager.getInstance(this);
        NameplateWidgetProvider.updateAll(this, mgr,
                mgr.getAppWidgetIds(new ComponentName(this, NameplateWidgetProvider.class)));
        profileFeedback.setTextColor(CyberStyle.CYAN);
        profileFeedback.setText("CALLSIGN UPDATED // " + CyberStyle.callsign(this));
    }

    private void enableAutoGpsCity() {
        if (!SectorGeoClient.hasLocationPermission(this)) {
            requestPermissions(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            }, REQ_GPS_WEATHER);
            return;
        }
        CyberStyle.setWeatherAutoGps(this, true);
        profileFeedback.setTextColor(CyberStyle.CYAN);
        profileFeedback.setText("DETECTING SECTOR FROM GPS...");
        refreshProfileStatus();

        new Thread(new Runnable() {
            @Override public void run() {
                Location loc = SectorGeoClient.getFreshOrBestLocation(MainActivity.this, 3500L);
                if (loc != null) {
                    SectorStore.saveFixIfBetter(MainActivity.this, loc.getLatitude(), loc.getLongitude(), loc.getAccuracy());
                }
                if (SectorStore.hasFix(MainActivity.this)) {
                    SectorGeoClient.ReverseResult rev = SectorGeoClient.reverseGeocode(
                            SectorStore.userLat(MainActivity.this), SectorStore.userLon(MainActivity.this));
                    if (rev != null) SectorStore.savePlace(MainActivity.this, rev.city, rev.area);
                }
                mainHandler.post(new Runnable() {
                    @Override public void run() {
                        refreshCityWidgets();
                        refreshProfileStatus();
                        profileFeedback.setTextColor(CyberStyle.CYAN);
                        profileFeedback.setText("AUTO GPS ACTIVE // SECTOR: " + CyberStyle.city(MainActivity.this));
                    }
                });
            }
        }).start();
    }

    private void searchAndSetCity() {
        final String query = cityInput.getText().toString().trim();
        if (query.isEmpty()) {
            profileFeedback.setTextColor(CyberStyle.RED);
            profileFeedback.setText("Type any city name (e.g. Tokyo, Berlin, New York).");
            return;
        }
        profileFeedback.setTextColor(CyberStyle.CYAN);
        profileFeedback.setText("SEARCHING CITY // " + query.toUpperCase() + "...");

        new Thread(new Runnable() {
            @Override public void run() {
                final SectorGeoClient.PlaceResult res = SectorGeoClient.searchPlace(query, false, 0, 0);
                mainHandler.post(new Runnable() {
                    @Override public void run() {
                        if (res == null) {
                            profileFeedback.setTextColor(CyberStyle.RED);
                            profileFeedback.setText("CITY NOT FOUND // Try adding country (e.g. 'Sofia, Bulgaria').");
                            return;
                        }
                        String cityName = res.name.isEmpty() ? query : res.name;
                        CyberStyle.setCustomCity(MainActivity.this, cityName, res.lat, res.lon);
                        cityInput.setText("");
                        refreshCityWidgets();
                        refreshProfileStatus();
                        profileFeedback.setTextColor(CyberStyle.CYAN);
                        profileFeedback.setText("CITY SET // " + CyberStyle.city(MainActivity.this) + " (WEATHER & CHRONO SYNCED)");
                    }
                });
            }
        }).start();
    }

    private void refreshCityWidgets() {
        AppWidgetManager mgr = AppWidgetManager.getInstance(this);
        WeatherWidgetProvider.updateAll(this, mgr,
                mgr.getAppWidgetIds(new ComponentName(this, WeatherWidgetProvider.class)), true);
        ClockCalendarWidgetProvider.updateAll(this, mgr,
                mgr.getAppWidgetIds(new ComponentName(this, ClockCalendarWidgetProvider.class)));
    }

    private void refreshProfileStatus() {
        boolean auto = CyberStyle.weatherAutoGps(this);
        String city = CyberStyle.city(this);
        cityModeLabel.setText("WEATHER & CHRONO CITY  //  " + city + (auto ? " (AUTO GPS)" : " (CUSTOM)"));
        autoGpsBtn.setTextColor(auto ? CyberStyle.CYAN : CyberStyle.MUTED);
        autoGpsBtn.setBackground(panel(auto ? 0xFF0E1B28 : 0xFF0B0F18, auto ? CyberStyle.CYAN : CyberStyle.CONTROL));
    }

    private TextView text(String value, int size, int color, boolean heading) {
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setTypeface(heading ? CyberStyle.fontSemiBold(this) : CyberStyle.fontMedium(this));
        return v;
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        boolean granted = results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED;
        if (requestCode == REQ_STEPS && stepAccess != null) {
            stepAccess.setText(granted ? "STEP COUNTER ACCESS ENABLED" : "ENABLE STEP COUNTER ACCESS");
            if (granted) {
                sendBroadcast(new Intent(this, StepsWidgetProvider.class)
                        .setAction("io.stambeto.cyberdeck2077.REFRESH_STEPS"));
            }
        } else if (requestCode == REQ_GPS_WEATHER) {
            if (granted) {
                enableAutoGpsCity();
            } else {
                profileFeedback.setTextColor(CyberStyle.RED);
                profileFeedback.setText("GPS denied — enter any custom city above instead.");
            }
        }
    }

    private void section(LinearLayout parent, String label) {
        TextView t = text(label, 13, CyberStyle.RED, true);
        t.setLetterSpacing(0.06f);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(24);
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
        LinearLayout.LayoutParams lpD = new LinearLayout.LayoutParams(-1, -2);
        lpD.topMargin = dp(3);
        box.addView(d, lpD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(7);
        parent.addView(box, lp);
    }
}
