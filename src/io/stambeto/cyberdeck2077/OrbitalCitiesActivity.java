package io.stambeto.cyberdeck2077;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Clean Cyberdeck picker for ORBITAL // WORLD SYNC's 3 pinned world clock & orbital arc slots.
 */
public final class OrbitalCitiesActivity extends Activity {

    private int activeSlot = 0;
    private TextView[] slotTabs = new TextView[3];
    private LinearLayout cityListBox;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        CyberStyle.syncPalette(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF060910);
        int pad = dp(16);
        root.setPadding(pad, dp(42), pad, pad);

        // Header row
        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText("ORBITAL // PINNED CITIES");
        title.setTextColor(CyberStyle.CYAN);
        title.setTextSize(20f);
        title.setTypeface(CyberStyle.fontBold(this));
        title.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        hdr.addView(title);

        TextView done = makePill("DONE", CyberStyle.CYAN, 0xFF0A2434);
        done.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        hdr.addView(done);
        root.addView(hdr);

        TextView sub = new TextView(this);
        sub.setText("Pick which 3 world cities appear on your 3D globe orbital arcs and live world clock cards.");
        sub.setTextColor(0xFF8EA8BC);
        sub.setTextSize(13f);
        sub.setPadding(0, dp(6), 0, dp(14));
        root.addView(sub);

        // 3 Slot Selector Tabs
        LinearLayout tabRow = new LinearLayout(this);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < 3; i++) {
            final int slot = i;
            TextView t = new TextView(this);
            t.setGravity(Gravity.CENTER);
            t.setTextSize(13f);
            t.setTypeface(CyberStyle.fontBold(this));
            t.setPadding(dp(8), dp(10), dp(8), dp(10));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = dp(8);
            t.setLayoutParams(lp);
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    activeSlot = slot;
                    refreshUi();
                }
            });
            slotTabs[i] = t;
            tabRow.addView(t);
        }
        root.addView(tabRow);

        ScrollView sv = new ScrollView(this);
        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        svLp.topMargin = dp(14);
        sv.setLayoutParams(svLp);

        cityListBox = new LinearLayout(this);
        cityListBox.setOrientation(LinearLayout.VERTICAL);
        sv.addView(cityListBox);
        root.addView(sv);

        setContentView(root);
        refreshUi();
    }

    private void refreshUi() {
        String[] pins = OrbitalWorldWidgetProvider.getPinnedCityIds(this);
        for (int i = 0; i < 3; i++) {
            OrbitalEarthGeo.WorldCity c = OrbitalEarthGeo.findCity(pins[i]);
            boolean sel = (i == activeSlot);
            slotTabs[i].setText("SLOT " + (i + 1) + "\n" + c.name);
            slotTabs[i].setTextColor(sel ? 0xFFFFFFFF : 0xFF9EB6C9);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(8));
            bg.setColor(sel ? 0xFF0E2D40 : 0xFF0C1422);
            bg.setStroke(dp(1), sel ? CyberStyle.CYAN : 0xFF284254);
            slotTabs[i].setBackground(bg);
        }

        cityListBox.removeAllViews();
        long now = System.currentTimeMillis();
        String curId = pins[activeSlot];

        for (final OrbitalEarthGeo.WorldCity city : OrbitalEarthGeo.CATALOG) {
            boolean chosen = city.id.equals(curId);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(12), dp(14), dp(12));
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = dp(8);
            row.setLayoutParams(rlp);

            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(8));
            bg.setColor(chosen ? 0xFF0E2C3E : 0xFF0B121F);
            bg.setStroke(dp(1), chosen ? CyberStyle.CYAN : 0xFF223647);
            row.setBackground(bg);

            TextView nameTv = new TextView(this);
            nameTv.setText(city.name + (chosen ? "  ●" : ""));
            nameTv.setTextColor(chosen ? CyberStyle.CYAN : CyberStyle.TEXT);
            nameTv.setTextSize(16f);
            nameTv.setTypeface(CyberStyle.fontBold(this));
            nameTv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(nameTv);

            TimeZone tz = TimeZone.getTimeZone(city.tzId);
            SimpleDateFormat tf = new SimpleDateFormat("HH:mm", Locale.US);
            tf.setTimeZone(tz);
            String tzShort = tz.getDisplayName(tz.inDaylightTime(new Date(now)), TimeZone.SHORT, Locale.US);

            TextView timeTv = new TextView(this);
            timeTv.setText(tf.format(new Date(now)) + "  " + tzShort);
            timeTv.setTextColor(0xFF9EB6C9);
            timeTv.setTextSize(14f);
            timeTv.setTypeface(CyberStyle.fontMono(this));
            row.addView(timeTv);

            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    OrbitalWorldWidgetProvider.setPinnedCityId(OrbitalCitiesActivity.this, activeSlot, city.id);
                    refreshUi();
                }
            });
            cityListBox.addView(row);
        }
    }

    private TextView makePill(String txt, int strokeCol, int fillCol) {
        TextView tv = new TextView(this);
        tv.setText(txt);
        tv.setTextColor(strokeCol);
        tv.setTextSize(13f);
        tv.setTypeface(CyberStyle.fontBold(this));
        tv.setPadding(dp(14), dp(7), dp(14), dp(7));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(6));
        bg.setColor(fillCol);
        bg.setStroke(dp(1), strokeCol);
        tv.setBackground(bg);
        return tv;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
