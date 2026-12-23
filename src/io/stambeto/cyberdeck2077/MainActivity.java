package io.stambeto.cyberdeck2077;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.List;

/**
 * Cyberdeck 2077 Widget Admin Dashboard:
 * Plain-English control center showing all 18 widgets, live status, quick setup checklist,
 * phone color theme switcher, and 1-tap access to each widget's settings & simple guide.
 */
public final class MainActivity extends Activity {
    private static final int REQ_PERM = 2090;

    private TextView summaryBanner;
    private LinearLayout checklistHost;
    private LinearLayout widgetsHost;
    private TextView sysThemeStatus;
    private TextView sysThemeNote;
    private Button themeCyberCyanBtn;
    private Button themeCyberCrimsonBtn;
    private Button themeOsMonoBtn;
    private Button themeOsWallBtn;
    private Button palKiroshiBtn;
    private Button palJournalBtn;
    private TextView palStatusTv;
    private TextView updateStatusTv;
    private TextView updateNotesTv;
    private Button updateActionBtn;
    private CyberUpdater.ReleaseInfo latestRelease;
    private boolean updateBusy = false;

    private int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    private GradientDrawable panel(int fill, int stroke) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fill);
        bg.setStroke(dp(1), stroke);
        bg.setCornerRadius(dp(6));
        return bg;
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

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(CyberStyle.BG_DEEP);
        getWindow().setNavigationBarColor(CyberStyle.BG_DEEP);
        getWindow().getDecorView().setSystemUiVisibility(0);

        final ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(CyberStyle.BG_DEEP);
        scroll.setClipToPadding(false);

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

        // Header
        TextView tag = text("CYBERDECK 2077  •  WIDGET ADMIN DASHBOARD", 12, CyberStyle.CYAN, true);
        tag.setLetterSpacing(0.08f);
        page.addView(tag);

        TextView title = text("Your Widgets", 36, CyberStyle.TEXT, true);
        title.setTypeface(CyberStyle.fontBold(this));
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(-1, -2);
        tLp.topMargin = dp(4);
        page.addView(title, tLp);

        TextView intro = text("Tap any widget below to change its settings, unlock permissions, or see a simple guide on how it works.", 15, CyberStyle.MUTED, false);
        intro.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(-1, -2);
        iLp.topMargin = dp(4);
        page.addView(intro, iLp);

        // Live Summary + Refresh All row
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setPadding(dp(12), dp(10), dp(12), dp(10));
        topBar.setBackground(panel(0xFF0C1220, 0x6600E5FF));
        LinearLayout.LayoutParams tbLp = new LinearLayout.LayoutParams(-1, -2);
        tbLp.topMargin = dp(14);
        page.addView(topBar, tbLp);

        summaryBanner = text("Checking widgets...", 14, CyberStyle.TEXT, true);
        topBar.addView(summaryBanner, new LinearLayout.LayoutParams(0, -2, 1f));

        Button refreshAllBtn = makeBtn("REFRESH ALL", CyberStyle.CYAN, 0xFF0E2333, CyberStyle.CYAN);
        refreshAllBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                BootAndRefreshReceiver.refreshAllWidgets(MainActivity.this);
                refreshDashboard();
                summaryBanner.setText("All widgets refreshed!");
            }
        });
        topBar.addView(refreshAllBtn, new LinearLayout.LayoutParams(-2, dp(36)));

        // --- 1-TAP GITHUB APP UPDATE CARD ---
        LinearLayout updCard = new LinearLayout(this);
        updCard.setOrientation(LinearLayout.VERTICAL);
        updCard.setPadding(dp(14), dp(12), dp(14), dp(12));
        updCard.setBackground(panel(0xFF0C1220, 0x8850949D));
        LinearLayout.LayoutParams uLp = new LinearLayout.LayoutParams(-1, -2);
        uLp.topMargin = dp(10);
        page.addView(updCard, uLp);

        LinearLayout updRow = new LinearLayout(this);
        updRow.setOrientation(LinearLayout.HORIZONTAL);
        updCard.addView(updRow);

        updateStatusTv = text("GITHUB SYNC  •  v" + CyberUpdater.installedVersion(this), 13, CyberStyle.CYAN, true);
        updRow.addView(updateStatusTv, new LinearLayout.LayoutParams(0, -2, 1f));

        updateActionBtn = makeBtn("CHECK UPDATES", CyberStyle.CYAN, 0xFF0E2333, CyberStyle.CYAN);
        updateActionBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { onUpdateButtonClick(); }
        });
        updRow.addView(updateActionBtn, new LinearLayout.LayoutParams(-2, dp(36)));

        updateNotesTv = text("Pulls the latest signed APK straight from GitHub Releases in 1 tap.", 12, CyberStyle.MUTED, false);
        LinearLayout.LayoutParams unLp = new LinearLayout.LayoutParams(-1, -2);
        unLp.topMargin = dp(6);
        updCard.addView(updateNotesTv, unLp);

        checkUpdatesAsync(true);

        // --- QUICK SETUP CHECKLIST (only shows missing permissions, or clean Ready bar) ---
        section(page, "QUICK SETUP CHECKLIST");
        checklistHost = new LinearLayout(this);
        checklistHost.setOrientation(LinearLayout.VERTICAL);
        page.addView(checklistHost);

        // --- WIDGET COLOR PALETTE (ANTI-FATIGUE AUTHENTIC CP2077) ---
        section(page, "WIDGET COLOR PALETTE");
        LinearLayout palCard = new LinearLayout(this);
        palCard.setOrientation(LinearLayout.VERTICAL);
        palCard.setPadding(dp(14), dp(12), dp(14), dp(12));
        palCard.setBackground(panel(0xFF0C101B, 0x8850949D));
        page.addView(palCard);

        palStatusTv = text("Active palette: Kiroshi Optic Slate", 13, CyberStyle.CYAN, true);
        palCard.addView(palStatusTv);

        LinearLayout palRow = new LinearLayout(this);
        palRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams prLp = new LinearLayout.LayoutParams(-1, dp(46));
        prLp.topMargin = dp(8);
        palCard.addView(palRow, prLp);

        palKiroshiBtn = makeBtn("Kiroshi Optic Slate", CyberStyle.CYAN, 0xFF0E1B24, CyberStyle.TEAL_FRAME);
        palKiroshiBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { onSelectWidgetPalette(CyberStyle.PALETTE_KIROSHI); }
        });
        LinearLayout.LayoutParams pkL = new LinearLayout.LayoutParams(0, -1, 1f);
        pkL.rightMargin = dp(8);
        palRow.addView(palKiroshiBtn, pkL);

        palJournalBtn = makeBtn("V's Journal Maroon", CyberStyle.RED, 0xFF1B0E12, CyberStyle.MAROON_FRAME);
        palJournalBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { onSelectWidgetPalette(CyberStyle.PALETTE_JOURNAL); }
        });
        palRow.addView(palJournalBtn, new LinearLayout.LayoutParams(0, -1, 1f));

        TextView palNote = text("Calm authentic Cyberpunk 2077 palettes with thin asymmetric chamfered borders — zero harsh neon red/cyan clash.", 12, CyberStyle.MUTED, false);
        LinearLayout.LayoutParams pnLp = new LinearLayout.LayoutParams(-1, -2);
        pnLp.topMargin = dp(8);
        palCard.addView(palNote, pnLp);

        // --- PHONE COLORS (SYSTEM THEME) ---
        section(page, "PHONE COLORS (SYSTEM THEME)");
        LinearLayout themeCard = new LinearLayout(this);
        themeCard.setOrientation(LinearLayout.VERTICAL);
        themeCard.setPadding(dp(14), dp(12), dp(14), dp(12));
        themeCard.setBackground(panel(0xFF0C101B, 0x5500E5FF));
        page.addView(themeCard);

        sysThemeStatus = text("Active theme: ...", 13, CyberStyle.CYAN, true);
        themeCard.addView(sysThemeStatus);

        LinearLayout cyberRow = new LinearLayout(this);
        cyberRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams crLp = new LinearLayout.LayoutParams(-1, dp(42));
        crLp.topMargin = dp(8);
        themeCard.addView(cyberRow, crLp);

        themeCyberCyanBtn = makeBtn("Cyber Cyan", CyberStyle.CYAN, 0xFF0E1B28, CyberStyle.CYAN);
        themeCyberCyanBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { onSelectTheme(SystemThemeManager.ID_CYBER_CYAN); }
        });
        LinearLayout.LayoutParams cL = new LinearLayout.LayoutParams(0, -1, 1f);
        cL.rightMargin = dp(8);
        cyberRow.addView(themeCyberCyanBtn, cL);

        themeCyberCrimsonBtn = makeBtn("Cyber Crimson", CyberStyle.RED, 0xFF210E16, CyberStyle.RED);
        themeCyberCrimsonBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { onSelectTheme(SystemThemeManager.ID_CYBER_CRIMSON); }
        });
        cyberRow.addView(themeCyberCrimsonBtn, new LinearLayout.LayoutParams(0, -1, 1f));

        LinearLayout osRow = new LinearLayout(this);
        osRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams orLp = new LinearLayout.LayoutParams(-1, dp(42));
        orLp.topMargin = dp(8);
        themeCard.addView(osRow, orLp);

        themeOsMonoBtn = makeBtn("OS Black & White", CyberStyle.TEXT, 0xFF141822, CyberStyle.CONTROL);
        themeOsMonoBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { onSelectTheme(SystemThemeManager.ID_OS_MONO); }
        });
        LinearLayout.LayoutParams oL = new LinearLayout.LayoutParams(0, -1, 1f);
        oL.rightMargin = dp(8);
        osRow.addView(themeOsMonoBtn, oL);

        themeOsWallBtn = makeBtn("OS Wallpaper", CyberStyle.MUTED, 0xFF0B0F18, CyberStyle.CONTROL);
        themeOsWallBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { onSelectTheme(SystemThemeManager.ID_OS_WALLPAPER); }
        });
        osRow.addView(themeOsWallBtn, new LinearLayout.LayoutParams(0, -1, 1f));

        sysThemeNote = text("Switch your phone's menus and Quick Settings between Cyberdeck colors and default OS colors.", 12, CyberStyle.MUTED, false);
        LinearLayout.LayoutParams snLp = new LinearLayout.LayoutParams(-1, -2);
        snLp.topMargin = dp(8);
        themeCard.addView(sysThemeNote, snLp);

        // --- ALL 18 WIDGETS DASHBOARD ---
        widgetsHost = new LinearLayout(this);
        widgetsHost.setOrientation(LinearLayout.VERTICAL);
        page.addView(widgetsHost);

        // Simple footer
        TextView foot = text("How to add a widget: Long-press empty home screen space → Widgets → Cyberdeck 2077.", 13, CyberStyle.MUTED, false);
        LinearLayout.LayoutParams fLp = new LinearLayout.LayoutParams(-1, -2);
        fLp.topMargin = dp(20);
        page.addView(foot, fLp);

        setContentView(root);
        refreshDashboard();
    }

    @Override protected void onResume() {
        super.onResume();
        refreshDashboard();
    }

    private void refreshDashboard() {
        int placed = WidgetRegistry.totalPlacedWidgets(this);
        summaryBanner.setText(placed + " active on home screen  •  " + WidgetRegistry.all().length + " widgets total");

        rebuildChecklist();
        refreshPaletteUi();
        refreshThemeUi();
        rebuildWidgetCards();
    }

    private void onSelectWidgetPalette(int paletteId) {
        CyberStyle.setWidgetPalette(this, paletteId);
        BootAndRefreshReceiver.refreshAllWidgets(this);
        refreshPaletteUi();
        summaryBanner.setText("Widget palette switched to "
                + (paletteId == CyberStyle.PALETTE_JOURNAL ? "V's Journal Maroon" : "Kiroshi Optic Slate") + "!");
    }

    private void refreshPaletteUi() {
        if (palStatusTv == null) return;
        int cur = CyberStyle.getWidgetPalette(this);
        boolean isJournal = (cur == CyberStyle.PALETTE_JOURNAL);
        palStatusTv.setText("Active palette: " + (isJournal ? "V's Journal Maroon (#7C2626)" : "Kiroshi Optic Slate (#50949D)"));
        styleThemeBtn(palKiroshiBtn, !isJournal, CyberStyle.CYAN, 0xFF0E232C);
        styleThemeBtn(palJournalBtn, isJournal, CyberStyle.RED, 0xFF261015);
    }

    private void rebuildChecklist() {
        checklistHost.removeAllViews();
        int missing = 0;

        if (!AirPodsManager.hasBluetoothPermissions(this)) {
            missing++;
            addSetupRow("Allow Bluetooth", "Needed for Earbuds battery & ANC controls", new View.OnClickListener() {
                @Override public void onClick(View v) {
                    requestPermissions(new String[]{
                            Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN
                    }, REQ_PERM);
                }
            });
        }
        if (!NeuralLoadStats.hasUsageStatsPermission(this)) {
            missing++;
            addSetupRow("Allow Screen Time & Data", "Needed for Screen Time & Signal data usage", new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try { startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)); } catch (Exception ignored) { }
                }
            });
        }
        if (checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED) {
            missing++;
            addSetupRow("Allow Step Counter", "Needed to count your daily steps", new View.OnClickListener() {
                @Override public void onClick(View v) {
                    requestPermissions(new String[]{Manifest.permission.ACTIVITY_RECOGNITION}, REQ_PERM);
                }
            });
        }

        if (missing == 0) {
            LinearLayout okBox = new LinearLayout(this);
            okBox.setPadding(dp(14), dp(12), dp(14), dp(12));
            okBox.setBackground(panel(0xFF0A1D26, CyberStyle.CYAN));
            okBox.addView(text("All widget permissions are ready!", 14, CyberStyle.CYAN, true));
            checklistHost.addView(okBox);
        }
    }

    private void addSetupRow(String title, String why, View.OnClickListener action) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        row.setBackground(panel(0xFF1F0C14, CyberStyle.RED));
        row.setOnClickListener(action);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.addView(text(title, 15, CyberStyle.TEXT, true));
        left.addView(text(why, 12, CyberStyle.MUTED, false));
        row.addView(left, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView fix = text("ALLOW >", 13, CyberStyle.RED, true);
        row.addView(fix);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(8);
        checklistHost.addView(row, lp);
    }

    private void rebuildWidgetCards() {
        widgetsHost.removeAllViews();
        String[] cats = {
                WidgetRegistry.CAT_ESSENTIALS,
                WidgetRegistry.CAT_PRIVACY,
                WidgetRegistry.CAT_MEDIA,
                WidgetRegistry.CAT_SHORTCUTS
        };
        for (String cat : cats) {
            section(widgetsHost, cat);
            List<WidgetRegistry.Entry> items = WidgetRegistry.byCategory(cat);
            for (final WidgetRegistry.Entry e : items) {
                addWidgetRow(e);
            }
        }
    }

    private void addWidgetRow(final WidgetRegistry.Entry e) {
        int placed = WidgetRegistry.placedCount(this, e);
        String setupNeeded = WidgetRegistry.setupNeededReason(this, e);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        int borderCol = setupNeeded != null ? 0xAAFF2D55 : (placed > 0 ? 0x8800E5FF : 0x55283850);
        card.setBackground(panel(0xFF0B101D, borderCol));
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(MainActivity.this, WidgetDetailActivity.class);
                i.putExtra(WidgetDetailActivity.EXTRA_WIDGET_ID, e.id);
                startActivity(i);
            }
        });

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        card.addView(top);

        TextView name = text(e.title, 16, CyberStyle.TEXT, true);
        top.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));

        String badgeText;
        int badgeCol;
        if (setupNeeded != null) {
            badgeText = setupNeeded.toUpperCase();
            badgeCol = CyberStyle.RED;
        } else if (placed > 0) {
            badgeText = placed > 1 ? ("ON SCREEN (" + placed + ")") : "ON SCREEN";
            badgeCol = CyberStyle.CYAN;
        } else {
            badgeText = "NOT ADDED";
            badgeCol = CyberStyle.MUTED;
        }
        TextView badge = text(badgeText, 11, badgeCol, true);
        top.addView(badge);

        TextView desc = text(e.summary, 13, CyberStyle.MUTED, false);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(-1, -2);
        dLp.topMargin = dp(4);
        card.addView(desc, dLp);

        LinearLayout foot = new LinearLayout(this);
        foot.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams fLp = new LinearLayout.LayoutParams(-1, -2);
        fLp.topMargin = dp(8);
        card.addView(foot, fLp);

        TextView sizeLbl = text("Size: " + e.sizes, 12, 0xFF7D90AC, false);
        foot.addView(sizeLbl, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView openLbl = text("SETTINGS & GUIDE >", 12, CyberStyle.CYAN, true);
        foot.addView(openLbl);

        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(-1, -2);
        cLp.bottomMargin = dp(8);
        widgetsHost.addView(card, cLp);
    }

    private void onSelectTheme(String themeId) {
        if (!SystemThemeManager.canApplySystemTheme(this)) {
            SystemThemeManager.openSystemWallpaperStyleSettings(this);
            return;
        }
        boolean ok = SystemThemeManager.applyTheme(this, themeId);
        refreshThemeUi();
        if (ok) {
            sysThemeNote.setTextColor(CyberStyle.CYAN);
            sysThemeNote.setText("Applied: " + SystemThemeManager.displayName(themeId));
        }
    }

    private void refreshThemeUi() {
        String active = SystemThemeManager.detectActiveTheme(this);
        sysThemeStatus.setText("Active phone theme: " + SystemThemeManager.displayName(active));
        styleThemeBtn(themeCyberCyanBtn, SystemThemeManager.ID_CYBER_CYAN.equals(active), CyberStyle.CYAN, 0xFF0E2333);
        styleThemeBtn(themeCyberCrimsonBtn, SystemThemeManager.ID_CYBER_CRIMSON.equals(active), CyberStyle.RED, 0xFF290F1A);
        styleThemeBtn(themeOsMonoBtn, SystemThemeManager.ID_OS_MONO.equals(active), CyberStyle.TEXT, 0xFF1F2430);
        styleThemeBtn(themeOsWallBtn, SystemThemeManager.ID_OS_WALLPAPER.equals(active), CyberStyle.TEXT, 0xFF1A202D);
    }

    private void styleThemeBtn(Button b, boolean selected, int accent, int activeFill) {
        b.setTextColor(selected ? accent : CyberStyle.MUTED);
        b.setBackground(panel(selected ? activeFill : 0xFF0B0F18, selected ? accent : CyberStyle.CONTROL));
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        BootAndRefreshReceiver.refreshAllWidgets(this);
        refreshDashboard();
    }

    private void checkUpdatesAsync(final boolean silent) {
        if (updateBusy) return;
        updateBusy = true;
        final String cur = CyberUpdater.installedVersion(this);
        if (!silent) {
            updateStatusTv.setTextColor(CyberStyle.CYAN);
            updateStatusTv.setText("GITHUB SYNC  •  Checking...");
            updateActionBtn.setText("CHECKING...");
        }
        CyberUpdater.checkLatest(this, new CyberUpdater.CheckCallback() {
            @Override public void onResult(CyberUpdater.ReleaseInfo info, String error) {
                updateBusy = false;
                if (error != null || info == null) {
                    updateStatusTv.setTextColor(CyberStyle.MUTED);
                    updateStatusTv.setText("GITHUB SYNC  •  v" + cur);
                    updateActionBtn.setText("CHECK UPDATES");
                    if (!silent && error != null) {
                        updateNotesTv.setText("Could not reach GitHub: " + error);
                    }
                    return;
                }
                latestRelease = info;
                if (info.updateAvailable) {
                    updateStatusTv.setTextColor(CyberStyle.GREEN);
                    updateStatusTv.setText("UPDATE READY  •  " + info.tagName + " (installed v" + cur + ")");
                    updateActionBtn.setText("INSTALL " + info.tagName);
                    updateActionBtn.setTextColor(0xFF060910);
                    updateActionBtn.setBackground(panel(CyberStyle.CYAN, CyberStyle.CYAN));
                    String sizeMb = info.apkSizeBytes > 0
                            ? String.format(java.util.Locale.US, " (%.1f MB)", info.apkSizeBytes / (1024f * 1024f))
                            : "";
                    updateNotesTv.setText("Tap INSTALL to download & update in-place" + sizeMb + " — all widgets and settings stay intact.");
                } else {
                    updateStatusTv.setTextColor(CyberStyle.GREEN);
                    updateStatusTv.setText("UP TO DATE  •  v" + cur);
                    updateActionBtn.setText("CHECK UPDATES");
                    updateActionBtn.setTextColor(CyberStyle.CYAN);
                    updateActionBtn.setBackground(panel(0xFF0E2333, CyberStyle.CYAN));
                    updateNotesTv.setText("Running the latest GitHub release (" + info.tagName + ").");
                }
            }
        });
    }

    private void onUpdateButtonClick() {
        if (updateBusy) return;
        if (latestRelease != null && latestRelease.updateAvailable) {
            if (!CyberUpdater.canInstallPackages(this)) {
                updateStatusTv.setTextColor(CyberStyle.RED);
                updateStatusTv.setText("ALLOW INSTALLS ONCE");
                updateNotesTv.setText("Enable 'Allow from this source' in Settings, then return and tap INSTALL again.");
                CyberUpdater.openInstallPermissionSettings(this);
                return;
            }
            updateBusy = true;
            updateActionBtn.setText("DOWNLOADING...");
            updateStatusTv.setTextColor(CyberStyle.CYAN);
            updateStatusTv.setText("DOWNLOADING  •  " + latestRelease.tagName);
            CyberUpdater.downloadAndInstall(this, latestRelease, new CyberUpdater.DownloadCallback() {
                @Override public void onProgress(int percent, String statusText) {
                    updateNotesTv.setText(statusText);
                    updateActionBtn.setText(percent < 100 ? (percent + "%") : "INSTALLING");
                }

                @Override public void onReadyForInstall() {
                    updateBusy = false;
                    updateStatusTv.setTextColor(CyberStyle.GREEN);
                    updateStatusTv.setText("READY  •  Confirm system Update dialog");
                    updateActionBtn.setText("INSTALL " + latestRelease.tagName);
                }

                @Override public void onError(String message) {
                    updateBusy = false;
                    updateStatusTv.setTextColor(CyberStyle.RED);
                    updateStatusTv.setText("UPDATE FAILED");
                    updateNotesTv.setText(message);
                    updateActionBtn.setText("RETRY");
                }
            });
        } else {
            checkUpdatesAsync(false);
        }
    }

    private void section(LinearLayout parent, String label) {
        TextView t = text(label, 13, CyberStyle.RED, true);
        t.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(22);
        p.bottomMargin = dp(8);
        parent.addView(t, p);
    }
}
