package io.stambeto.cyberdeck2077;

import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Configuration screen to assign any installed app to the 5 slots of DOCK // CYBERDECK BAR. */
public final class DockConfigActivity extends Activity {
    private LinearLayout slotsContainer;
    private TextView statusLabel;

    private int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    private GradientDrawable panel(int fill, int stroke) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fill);
        bg.setStroke(dp(1), stroke);
        bg.setCornerRadius(dp(4));
        return bg;
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(CyberStyle.BG_DEEP);
        getWindow().setNavigationBarColor(CyberStyle.BG_DEEP);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(CyberStyle.BG_DEEP);

        final LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(24), dp(20), dp(28));
        scroll.addView(page);

        scroll.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int top = insets.getInsets(WindowInsets.Type.systemBars()).top;
                int bot = insets.getInsets(WindowInsets.Type.systemBars()).bottom;
                page.setPadding(dp(20), top + dp(16), dp(20), bot + dp(28));
                return insets;
            }
        });

        TextView tag = label("CYBERDECK 2077  //  4x1 LAUNCHER DOCK", 12, CyberStyle.CYAN, true);
        page.addView(tag);

        TextView title = label("DOCK // CYBERDECK BAR", 28, CyberStyle.TEXT, true);
        title.setTypeface(CyberStyle.fontBold(this));
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(-1, -2);
        tLp.topMargin = dp(4);
        page.addView(title, tLp);

        TextView sub = label("Tap any slot below to assign any installed app, or reset back to the default Phone / Browser / Messages / Camera / Settings bar.", 14, CyberStyle.MUTED, false);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(-1, -2);
        sLp.topMargin = dp(6);
        sLp.bottomMargin = dp(16);
        page.addView(sub, sLp);

        slotsContainer = new LinearLayout(this);
        slotsContainer.setOrientation(LinearLayout.VERTICAL);
        page.addView(slotsContainer);

        Button resetBtn = new Button(this);
        resetBtn.setText("RESET TO DEFAULT 5 SLOTS");
        resetBtn.setTextColor(CyberStyle.RED);
        resetBtn.setTypeface(CyberStyle.fontSemiBold(this));
        resetBtn.setBackground(panel(0xFF210E16, CyberStyle.RED));
        resetBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                DockStore.resetDefaults(DockConfigActivity.this);
                refreshAll();
                statusLabel.setText("RESET COMPLETE // DEFAULT 5 SLOTS RESTORED");
            }
        });
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(-1, dp(46));
        rLp.topMargin = dp(12);
        page.addView(resetBtn, rLp);

        statusLabel = label("", 13, CyberStyle.CYAN, true);
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(-1, -2);
        stLp.topMargin = dp(12);
        page.addView(statusLabel, stLp);

        setContentView(scroll);
        rebuildSlots();
    }

    private void rebuildSlots() {
        slotsContainer.removeAllViews();
        for (int i = 0; i < DockStore.SLOT_COUNT; i++) {
            final int slotIdx = i;
            String lbl = DockStore.slotLabel(this, i);
            String pkg = DockStore.slotPackage(this, i);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(dp(14), dp(12), dp(14), dp(12));
            row.setBackground(panel(0xFF0C1220, 0x6600E5FF));
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showAppPicker(slotIdx); }
            });

            LinearLayout left = new LinearLayout(this);
            left.setOrientation(LinearLayout.VERTICAL);
            left.addView(label(String.format(Locale.US, "SLOT %02d  //  %s", i + 1, lbl), 16, CyberStyle.TEXT, true));
            left.addView(label(DockStore.isBuiltin(pkg) ? "CYBERDECK VECTOR PRESET" : pkg, 12, CyberStyle.MUTED, false));
            row.addView(left, new LinearLayout.LayoutParams(0, -2, 1f));

            TextView change = label("CHANGE >", 13, CyberStyle.CYAN, true);
            row.addView(change);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = dp(8);
            slotsContainer.addView(row, lp);
        }
    }

    private void showAppPicker(final int slotIdx) {
        PackageManager pm = getPackageManager();
        Intent query = new Intent(Intent.ACTION_MAIN, null);
        query.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> resolved = pm.queryIntentActivities(query, 0);

        final List<String> names = new ArrayList<>();
        final List<String> pkgs = new ArrayList<>();

        // Presets at top
        names.add("[PRESET] PHONE");    pkgs.add(DockStore.BUILTIN_PHONE);
        names.add("[PRESET] BROWSER");  pkgs.add(DockStore.BUILTIN_BROWSER);
        names.add("[PRESET] MESSAGES"); pkgs.add(DockStore.BUILTIN_MESSAGES);
        names.add("[PRESET] CAMERA");   pkgs.add(DockStore.BUILTIN_CAMERA);
        names.add("[PRESET] SETTINGS"); pkgs.add(DockStore.BUILTIN_SETTINGS);

        Collections.sort(resolved, new Comparator<ResolveInfo>() {
            @Override public int compare(ResolveInfo a, ResolveInfo b) {
                String na = String.valueOf(a.loadLabel(pm));
                String nb = String.valueOf(b.loadLabel(pm));
                return na.compareToIgnoreCase(nb);
            }
        });

        for (ResolveInfo ri : resolved) {
            if (ri.activityInfo == null) continue;
            String p = ri.activityInfo.packageName;
            if (pkgs.contains(p)) continue;
            String n = String.valueOf(ri.loadLabel(pm)).trim();
            if (n.isEmpty()) n = p;
            names.add(n);
            pkgs.add(p);
        }

        final String[] items = names.toArray(new String[0]);
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(String.format(Locale.US, "ASSIGN SLOT %02d", slotIdx + 1))
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        String chosenPkg = pkgs.get(which);
                        String chosenName = names.get(which).replace("[PRESET] ", "");
                        DockStore.setSlot(DockConfigActivity.this, slotIdx, chosenPkg, chosenName);
                        refreshAll();
                        statusLabel.setText(String.format(Locale.US,
                                "SLOT %02d UPDATED // %s", slotIdx + 1, chosenName.toUpperCase(Locale.US)));
                    }
                })
                .setNegativeButton("CANCEL", null)
                .show();
    }

    private void refreshAll() {
        rebuildSlots();
        AppWidgetManager mgr = AppWidgetManager.getInstance(this);
        DockWidgetProvider.updateAll(this, mgr,
                mgr.getAppWidgetIds(new ComponentName(this, DockWidgetProvider.class)));
    }

    private TextView label(String text, int sp, int color, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(sp);
        tv.setTextColor(color);
        tv.setTypeface(bold ? CyberStyle.fontSemiBold(this) : CyberStyle.fontMedium(this));
        return tv;
    }
}
