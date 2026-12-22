package io.stambeto.cyberdeck2077;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Per-widget Control & Plain-English Guide screen launched from the Cyberdeck Admin Dashboard.
 * Gives every widget its own dedicated settings, permissions, refresh button, and simple how-to guide.
 */
public final class WidgetDetailActivity extends Activity {
    public static final String EXTRA_WIDGET_ID = "widget_id";

    private static final int REQ_PERM = 3010;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private WidgetRegistry.Entry entry;
    private LinearLayout settingsHost;
    private TextView feedbackBanner;
    private TextView statusPill;

    private int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    private GradientDrawable panel(int fill, int stroke) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fill);
        bg.setStroke(dp(1), stroke);
        bg.setCornerRadius(dp(6));
        return bg;
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(CyberStyle.BG_DEEP);
        getWindow().setNavigationBarColor(CyberStyle.BG_DEEP);

        String id = getIntent() == null ? "nameplate" : getIntent().getStringExtra(EXTRA_WIDGET_ID);
        entry = WidgetRegistry.findById(id);

        final ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(CyberStyle.BG_DEEP);

        final LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(14), dp(20), dp(32));
        scroll.addView(page);

        final LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(CyberStyle.BG_DEEP);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, -1));

        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int top = insets.getInsets(WindowInsets.Type.systemBars()).top;
                int bot = Math.max(insets.getInsets(WindowInsets.Type.systemBars()).bottom,
                        insets.getInsets(WindowInsets.Type.ime()).bottom);
                root.setPadding(0, top, 0, bot);
                return insets;
            }
        });

        // Top nav row: Back button + Live status pill
        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        page.addView(topRow);

        Button backBtn = makeBtn("< BACK TO DASHBOARD", CyberStyle.CYAN, 0xFF0E1B28, CyberStyle.CYAN);
        backBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        topRow.addView(backBtn, new LinearLayout.LayoutParams(-2, dp(40)));

        View spacer = new View(this);
        topRow.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        statusPill = text("", 12, CyberStyle.CYAN, true);
        statusPill.setPadding(dp(10), dp(8), dp(10), dp(8));
        topRow.addView(statusPill, new LinearLayout.LayoutParams(-2, -2));

        // Title & basic info
        TextView title = text(entry.title, 30, CyberStyle.TEXT, true);
        title.setTypeface(CyberStyle.fontBold(this));
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(-1, -2);
        tLp.topMargin = dp(14);
        page.addView(title, tLp);

        TextView meta = text("Widget picker name: " + entry.pickerName + "\nBest size: " + entry.sizes, 14, CyberStyle.CYAN, false);
        meta.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(-1, -2);
        mLp.topMargin = dp(4);
        page.addView(meta, mLp);

        // Feedback banner
        feedbackBanner = text("", 14, CyberStyle.CYAN, true);
        LinearLayout.LayoutParams fbLp = new LinearLayout.LayoutParams(-1, -2);
        fbLp.topMargin = dp(10);
        page.addView(feedbackBanner, fbLp);

        // --- SECTION 1: SETTINGS & CONTROLS ---
        sectionHeader(page, "SETTINGS & CONTROLS");
        settingsHost = new LinearLayout(this);
        settingsHost.setOrientation(LinearLayout.VERTICAL);
        settingsHost.setPadding(dp(14), dp(14), dp(14), dp(14));
        settingsHost.setBackground(panel(0xFF0C1220, 0x6600E5FF));
        page.addView(settingsHost);

        // Refresh this widget button
        Button refreshBtn = makeBtn("REFRESH THIS WIDGET NOW", CyberStyle.TEXT, 0xFF142136, CyberStyle.CYAN);
        refreshBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                WidgetRegistry.refreshWidget(WidgetDetailActivity.this, entry);
                showFeedback("Widget updated on your home screen!", CyberStyle.CYAN);
            }
        });
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(-1, dp(46));
        rLp.topMargin = dp(12);
        page.addView(refreshBtn, rLp);

        // --- SECTION 2: WHAT IT DOES ---
        sectionHeader(page, "WHAT IT DOES");
        page.addView(infoBox(entry.whatItDoes));

        // --- SECTION 3: HOW TO USE IT ---
        sectionHeader(page, "HOW TO USE IT");
        page.addView(infoBox(entry.howToUse));

        // --- SECTION 4: HOW TO ADD OR RESIZE IT ---
        sectionHeader(page, "HOW TO ADD OR RESIZE IT");
        page.addView(infoBox("1. Long-press any empty space on your home screen and tap Widgets.\n"
                + "2. Open Cyberdeck 2077 and drag \"" + entry.pickerName + "\" onto your screen.\n"
                + "3. To resize it, long-press the widget, tap Resize, and drag the edges."));

        setContentView(root);
        rebuildDynamicSection();
    }

    @Override protected void onResume() {
        super.onResume();
        rebuildDynamicSection();
    }

    private void rebuildDynamicSection() {
        int placed = WidgetRegistry.placedCount(this, entry);
        String needed = WidgetRegistry.setupNeededReason(this, entry);
        if (needed != null) {
            statusPill.setText("SETUP NEEDED");
            statusPill.setTextColor(CyberStyle.RED);
            statusPill.setBackground(panel(0xFF210E16, CyberStyle.RED));
        } else if (placed > 0) {
            statusPill.setText(placed > 1 ? ("ON HOME SCREEN (" + placed + ")") : "ON HOME SCREEN");
            statusPill.setTextColor(CyberStyle.CYAN);
            statusPill.setBackground(panel(0xFF0E1B28, CyberStyle.CYAN));
        } else {
            statusPill.setText("NOT ADDED YET");
            statusPill.setTextColor(CyberStyle.MUTED);
            statusPill.setBackground(panel(0xFF121826, CyberStyle.CONTROL));
        }

        settingsHost.removeAllViews();
        switch (entry.id) {
            case "nameplate":  buildNameplateControls(); break;
            case "weather":
            case "clock":      buildCityControls(); break;
            case "blackwall":  buildBlackwallControls(); break;
            case "signal":     buildSignalControls(); break;
            case "buds":       buildBudsControls(); break;
            case "neuralload": buildNeuralLoadControls(); break;
            case "dock":       buildLaunchConfigControl("Choose Your 5 Dock Apps",
                    "Pick any 5 installed apps for your glowing dock bar.", DockConfigActivity.class); break;
            case "sector":     buildSectorControls(); break;
            case "qr":         buildLaunchConfigControl("Edit Hotspot & Wi-Fi QR Codes",
                    "Set up your hotspot or Wi-Fi name and password so friends can scan to join.", QrShardConfigActivity.class); break;
            case "toggles":    buildQuickTogglesControls(); break;
            case "steps":      buildStepsControls(); break;
            default:
                settingsHost.addView(text("No extra setup needed — this widget works right out of the box.", 14, CyberStyle.TEXT, false));
                break;
        }
    }

    private void buildNameplateControls() {
        settingsHost.addView(text("Name shown on your banner:", 14, CyberStyle.TEXT, true));
        final EditText input = makeInput("Type your name or callsign");
        input.setText(CyberStyle.callsign(this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(8);
        settingsHost.addView(input, lp);

        Button save = makeBtn("SAVE NAME", CyberStyle.TEXT, 0xFF210E16, CyberStyle.RED);
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String val = input.getText().toString().trim();
                if (val.isEmpty()) {
                    showFeedback("Please type a name first.", CyberStyle.RED);
                    return;
                }
                CyberStyle.setCallsign(WidgetDetailActivity.this, val);
                WidgetRegistry.refreshWidget(WidgetDetailActivity.this, entry);
                showFeedback("Banner updated to: " + CyberStyle.callsign(WidgetDetailActivity.this), CyberStyle.CYAN);
            }
        });
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(-1, dp(44));
        bLp.topMargin = dp(10);
        settingsHost.addView(save, bLp);
    }

    private void buildCityControls() {
        boolean auto = CyberStyle.weatherAutoGps(this);
        settingsHost.addView(text("Current city: " + CyberStyle.city(this)
                + (auto ? " (Automatic GPS)" : " (Fixed City)"), 14, CyberStyle.CYAN, true));

        final EditText cityIn = makeInput("Type any city (e.g. Tokyo, London, Burgas)");
        LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(-1, -2);
        iLp.topMargin = dp(8);
        settingsHost.addView(cityIn, iLp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(-1, dp(44));
        rLp.topMargin = dp(8);
        settingsHost.addView(row, rLp);

        Button setBtn = makeBtn("USE THIS CITY", CyberStyle.CYAN, 0xFF0E1B28, CyberStyle.CYAN);
        setBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                final String q = cityIn.getText().toString().trim();
                if (q.isEmpty()) {
                    showFeedback("Type a city name above first.", CyberStyle.RED);
                    return;
                }
                showFeedback("Looking up " + q + "...", CyberStyle.CYAN);
                new Thread(new Runnable() {
                    @Override public void run() {
                        final SectorGeoClient.PlaceResult res = SectorGeoClient.searchPlace(q, false, 0, 0);
                        mainHandler.post(new Runnable() {
                            @Override public void run() {
                                if (res == null) {
                                    showFeedback("Couldn't find that city. Try adding the country name.", CyberStyle.RED);
                                    return;
                                }
                                CyberStyle.setCustomCity(WidgetDetailActivity.this,
                                        res.name.isEmpty() ? q : res.name, res.lat, res.lon);
                                refreshCityWidgets();
                                rebuildDynamicSection();
                                showFeedback("City set to " + CyberStyle.city(WidgetDetailActivity.this) + "!", CyberStyle.CYAN);
                            }
                        });
                    }
                }).start();
            }
        });
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, -1, 1f);
        l1.rightMargin = dp(8);
        row.addView(setBtn, l1);

        Button gpsBtn = makeBtn("USE MY GPS", auto ? CyberStyle.CYAN : CyberStyle.TEXT,
                auto ? 0xFF0E2333 : 0xFF141822, auto ? CyberStyle.CYAN : CyberStyle.CONTROL);
        gpsBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!SectorGeoClient.hasLocationPermission(WidgetDetailActivity.this)) {
                    requestPermissions(new String[]{
                            Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION
                    }, REQ_PERM);
                    return;
                }
                CyberStyle.setWeatherAutoGps(WidgetDetailActivity.this, true);
                showFeedback("Finding your city from GPS...", CyberStyle.CYAN);
                new Thread(new Runnable() {
                    @Override public void run() {
                        Location loc = SectorGeoClient.getFreshOrBestLocation(WidgetDetailActivity.this, 3500L);
                        if (loc != null) SectorStore.saveFixIfBetter(WidgetDetailActivity.this, loc.getLatitude(), loc.getLongitude(), loc.getAccuracy());
                        if (SectorStore.hasFix(WidgetDetailActivity.this)) {
                            SectorGeoClient.ReverseResult rev = SectorGeoClient.reverseGeocode(
                                    SectorStore.userLat(WidgetDetailActivity.this), SectorStore.userLon(WidgetDetailActivity.this));
                            if (rev != null) SectorStore.savePlace(WidgetDetailActivity.this, rev.city, rev.area);
                        }
                        mainHandler.post(new Runnable() {
                            @Override public void run() {
                                refreshCityWidgets();
                                rebuildDynamicSection();
                                showFeedback("Automatic GPS city active: " + CyberStyle.city(WidgetDetailActivity.this), CyberStyle.CYAN);
                            }
                        });
                    }
                }).start();
            }
        });
        row.addView(gpsBtn, new LinearLayout.LayoutParams(0, -1, 1f));
    }

    private void refreshCityWidgets() {
        AppWidgetManager mgr = AppWidgetManager.getInstance(this);
        WeatherWidgetProvider.updateAll(this, mgr, mgr.getAppWidgetIds(new ComponentName(this, WeatherWidgetProvider.class)), true);
        ClockCalendarWidgetProvider.updateAll(this, mgr, mgr.getAppWidgetIds(new ComponentName(this, ClockCalendarWidgetProvider.class)));
        SignalWidgetProvider.updateAll(this, mgr, mgr.getAppWidgetIds(new ComponentName(this, SignalWidgetProvider.class)), false);
    }

    private void buildBlackwallControls() {
        settingsHost.addView(text("Choose which ad & tracker blocker to use when Privacy Shield is ON:", 14, CyberStyle.TEXT, false));

        final String[] hosts = {BlackwallManager.DNS_ADGUARD, BlackwallManager.DNS_QUAD9, BlackwallManager.DNS_CLOUDFLARE};
        final String[] names = {"AdGuard", "Quad9", "Cloudflare"};
        String current = BlackwallManager.dnsProviderHost(this);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(-1, dp(42));
        rLp.topMargin = dp(8);
        settingsHost.addView(row, rLp);

        for (int i = 0; i < hosts.length; i++) {
            final String h = hosts[i];
            boolean sel = h.equalsIgnoreCase(current);
            Button b = makeBtn(names[i], sel ? CyberStyle.CYAN : CyberStyle.MUTED,
                    sel ? 0xFF0E2333 : 0xFF0B0F18, sel ? CyberStyle.CYAN : CyberStyle.CONTROL);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    BlackwallManager.setDnsProviderHost(WidgetDetailActivity.this, h);
                    WidgetRegistry.refreshWidget(WidgetDetailActivity.this, entry);
                    rebuildDynamicSection();
                    showFeedback("Ad & tracker blocker set to " + BlackwallManager.dnsProviderLabel(h), CyberStyle.CYAN);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1f);
            if (i < hosts.length - 1) lp.rightMargin = dp(6);
            row.addView(b, lp);
        }

        final boolean killOn = BlackwallManager.includeKillSwitchOnEngage(this);
        Button killBtn = makeBtn(killOn
                        ? "Block All Internet When Engaged: ON (Total Blackout)"
                        : "Block All Internet When Engaged: OFF (Keep Internet)",
                killOn ? CyberStyle.RED : CyberStyle.CYAN,
                killOn ? 0xFF210E16 : 0xFF0E1B28,
                killOn ? CyberStyle.RED : CyberStyle.CYAN);
        killBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                BlackwallManager.setIncludeKillSwitchOnEngage(WidgetDetailActivity.this, !killOn);
                rebuildDynamicSection();
            }
        });
        LinearLayout.LayoutParams kLp = new LinearLayout.LayoutParams(-1, dp(46));
        kLp.topMargin = dp(10);
        settingsHost.addView(killBtn, kLp);

        final BlackwallManager.State st = BlackwallManager.readState(this);
        Button toggleNow = makeBtn(st.engaged ? "TURN PRIVACY SHIELD OFF NOW" : "TURN PRIVACY SHIELD ON NOW",
                st.engaged ? CyberStyle.TEXT : CyberStyle.CYAN,
                st.engaged ? 0xFF210E16 : 0xFF0E2333,
                st.engaged ? CyberStyle.RED : CyberStyle.CYAN);
        toggleNow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                BlackwallManager.toggleEngage(WidgetDetailActivity.this);
                BootAndRefreshReceiver.refreshAllWidgets(WidgetDetailActivity.this);
                rebuildDynamicSection();
                showFeedback(BlackwallManager.readState(WidgetDetailActivity.this).engaged
                        ? "Privacy Shield is now ON." : "Privacy Shield turned OFF and settings restored.", CyberStyle.CYAN);
            }
        });
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(-1, dp(46));
        tLp.topMargin = dp(10);
        settingsHost.addView(toggleNow, tLp);
    }

    private void buildSignalControls() {
        settingsHost.addView(text("Choose your monthly mobile data plan so the usage bar is accurate:", 14, CyberStyle.TEXT, false));
        final int[] caps = {20, 50, 100, 200, 0};
        int cur = SignalDiagnosticsManager.monthlyPlanGb(this);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(-1, dp(42));
        rLp.topMargin = dp(8);
        settingsHost.addView(row, rLp);

        for (int i = 0; i < caps.length; i++) {
            final int gb = caps[i];
            boolean sel = (gb == cur);
            Button b = makeBtn(gb == 0 ? "Unlim" : (gb + " GB"), sel ? CyberStyle.CYAN : CyberStyle.MUTED,
                    sel ? 0xFF0E2333 : 0xFF0B0F18, sel ? CyberStyle.CYAN : CyberStyle.CONTROL);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    SignalDiagnosticsManager.setMonthlyPlanGb(WidgetDetailActivity.this, gb);
                    WidgetRegistry.refreshWidget(WidgetDetailActivity.this, entry);
                    rebuildDynamicSection();
                    showFeedback("Monthly plan updated.", CyberStyle.CYAN);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1f);
            if (i < caps.length - 1) lp.rightMargin = dp(5);
            row.addView(b, lp);
        }

        if (!NeuralLoadStats.hasUsageStatsPermission(this)) {
            Button allow = makeBtn("ALLOW DATA USAGE ACCESS", CyberStyle.RED, 0xFF210E16, CyberStyle.RED);
            allow.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try { startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)); } catch (Exception ignored) { }
                }
            });
            LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(-1, dp(44));
            aLp.topMargin = dp(10);
            settingsHost.addView(allow, aLp);
        }
    }

    private void buildBudsControls() {
        boolean ok = AirPodsManager.hasBluetoothPermissions(this);
        if (ok) {
            settingsHost.addView(text("Bluetooth access is ON — works with CMF, Nothing, Sony, Skullcandy Rail, AirPods, and other Bluetooth earbuds.", 14, CyberStyle.CYAN, true));
            Button scan = makeBtn("SCAN FOR EARBUDS NOW", CyberStyle.CYAN, 0xFF0E1B28, CyberStyle.CYAN);
            scan.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    WidgetRegistry.refreshWidget(WidgetDetailActivity.this, entry);
                    showFeedback("Scanning for connected earbuds...", CyberStyle.CYAN);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(44));
            lp.topMargin = dp(10);
            settingsHost.addView(scan, lp);
        } else {
            settingsHost.addView(text("Allow Bluetooth access so the widget can read your earbuds' battery and switch ANC modes.", 14, CyberStyle.TEXT, false));
            Button allow = makeBtn("ALLOW BLUETOOTH ACCESS", CyberStyle.RED, 0xFF210E16, CyberStyle.RED);
            allow.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    requestPermissions(new String[]{
                            Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN
                    }, REQ_PERM);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(44));
            lp.topMargin = dp(10);
            settingsHost.addView(allow, lp);
        }
    }

    private void buildNeuralLoadControls() {
        int cur = NeuralLoadStats.dailyLimitHours(this);
        settingsHost.addView(text("Choose your daily screen-time goal (currently " + cur + " hours):", 14, CyberStyle.TEXT, false));
        final int[] hours = {2, 3, 4, 5, 6, 8};

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(-1, dp(42));
        rLp.topMargin = dp(8);
        settingsHost.addView(row, rLp);

        for (int i = 0; i < hours.length; i++) {
            final int h = hours[i];
            boolean sel = (h == cur);
            Button b = makeBtn(h + "h", sel ? CyberStyle.CYAN : CyberStyle.MUTED,
                    sel ? 0xFF0E2333 : 0xFF0B0F18, sel ? CyberStyle.CYAN : CyberStyle.CONTROL);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    NeuralLoadStats.setDailyLimitHours(WidgetDetailActivity.this, h);
                    WidgetRegistry.refreshWidget(WidgetDetailActivity.this, entry);
                    rebuildDynamicSection();
                    showFeedback("Daily screen-time limit set to " + h + " hours.", CyberStyle.CYAN);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1f);
            if (i < hours.length - 1) lp.rightMargin = dp(5);
            row.addView(b, lp);
        }

        boolean granted = NeuralLoadStats.hasUsageStatsPermission(this);
        Button usageBtn = makeBtn(granted ? "Screen Time Access: ON" : "ALLOW SCREEN TIME ACCESS",
                granted ? CyberStyle.CYAN : CyberStyle.RED,
                granted ? 0xFF0E1B28 : 0xFF210E16,
                granted ? CyberStyle.CYAN : CyberStyle.RED);
        usageBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)); } catch (Exception ignored) { }
            }
        });
        LinearLayout.LayoutParams uLp = new LinearLayout.LayoutParams(-1, dp(44));
        uLp.topMargin = dp(10);
        settingsHost.addView(usageBtn, uLp);
    }

    private void buildSectorControls() {
        buildLaunchConfigControl("Manage Saved Places & Home",
                "Add or edit your saved places (like Home, Work, or Gym) shown on the minimap.", SectorConfigActivity.class);
        if (!SectorGeoClient.hasLocationPermission(this)) {
            Button allow = makeBtn("ALLOW LOCATION ACCESS", CyberStyle.RED, 0xFF210E16, CyberStyle.RED);
            allow.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    requestPermissions(new String[]{
                            Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION
                    }, REQ_PERM);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(44));
            lp.topMargin = dp(10);
            settingsHost.addView(allow, lp);
        }
    }

    private void buildQuickTogglesControls() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        boolean dndOk = nm != null && nm.isNotificationPolicyAccessGranted();
        settingsHost.addView(text(dndOk
                ? "All switches (Flashlight, Do Not Disturb, Internet, Location) are ready."
                : "Allow Do Not Disturb access below so the Focus button works in one tap.", 14,
                dndOk ? CyberStyle.CYAN : CyberStyle.TEXT, false));
        if (!dndOk) {
            Button allow = makeBtn("ALLOW DO NOT DISTURB ACCESS", CyberStyle.RED, 0xFF210E16, CyberStyle.RED);
            allow.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try { startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)); } catch (Exception ignored) { }
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(44));
            lp.topMargin = dp(10);
            settingsHost.addView(allow, lp);
        }
    }

    private void buildStepsControls() {
        boolean ok = checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED;
        if (ok) {
            settingsHost.addView(text("Step counter access is ON — your daily steps update automatically.", 14, CyberStyle.CYAN, true));
        } else {
            settingsHost.addView(text("Allow Step Counter access so the widget can count your steps today.", 14, CyberStyle.TEXT, false));
            Button allow = makeBtn("ALLOW STEP COUNTER ACCESS", CyberStyle.RED, 0xFF210E16, CyberStyle.RED);
            allow.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    requestPermissions(new String[]{Manifest.permission.ACTIVITY_RECOGNITION}, REQ_PERM);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(44));
            lp.topMargin = dp(10);
            settingsHost.addView(allow, lp);
        }
    }

    private void buildLaunchConfigControl(String btnTitle, String desc, final Class<?> targetActivity) {
        settingsHost.addView(text(desc, 14, CyberStyle.TEXT, false));
        Button b = makeBtn(btnTitle.toUpperCase(), CyberStyle.CYAN, 0xFF0E1B28, CyberStyle.CYAN);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(WidgetDetailActivity.this, targetActivity)); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(46));
        lp.topMargin = dp(10);
        settingsHost.addView(b, lp);
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        WidgetRegistry.refreshWidget(this, entry);
        rebuildDynamicSection();
    }

    private void showFeedback(String msg, int color) {
        feedbackBanner.setTextColor(color);
        feedbackBanner.setText(msg);
    }

    private LinearLayout infoBox(String body) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(12), dp(14), dp(12));
        box.setBackground(panel(0xFF0A0E18, 0x55233248));
        TextView tv = text(body, 15, CyberStyle.TEXT, false);
        tv.setLineSpacing(dp(4), 1f);
        box.addView(tv);
        return box;
    }

    private void sectionHeader(LinearLayout parent, String label) {
        TextView t = text(label, 13, CyberStyle.RED, true);
        t.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(20);
        lp.bottomMargin = dp(8);
        parent.addView(t, lp);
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

    private TextView text(String value, int size, int color, boolean heading) {
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setTypeface(heading ? CyberStyle.fontSemiBold(this) : CyberStyle.fontMedium(this));
        return v;
    }
}
