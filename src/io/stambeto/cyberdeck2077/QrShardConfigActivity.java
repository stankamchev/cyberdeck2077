package io.stambeto.cyberdeck2077;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.List;

/** Setup screen for DATA SHARD // QR: manage Hotspot & Wi-Fi shards, auto-hide timer, and Hotspot shortcut. */
public final class QrShardConfigActivity extends Activity {
    private ImageView livePreview;
    private Button kindHotspotBtn;
    private Button kindWifiBtn;
    private Button secWpaBtn;
    private Button secOpenBtn;
    private Button hideOffBtn;
    private Button hide1Btn;
    private Button hide5Btn;
    private Button hide15Btn;
    private EditText ssidInput;
    private EditText passInput;
    private LinearLayout passRow;
    private TextView feedback;
    private LinearLayout shardList;

    private String selectedKind = QrShardStore.KIND_HOTSPOT;
    private String selectedSec = QrShardStore.SEC_WPA;
    private int selectedHideMin = 5;
    private boolean showPass = false;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(CyberStyle.BG_DEEP);
        getWindow().setNavigationBarColor(CyberStyle.BG_DEEP);
        buildPage();
        renderUi();
    }

    @Override protected void onResume() {
        super.onResume();
        renderUi();
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable panel(int fillColor, int strokeColor) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fillColor);
        bg.setStroke(dp(1), strokeColor);
        bg.setCornerRadius(dp(4));
        return bg;
    }

    private TextView text(String value, int size, int color, boolean heading) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(heading ? CyberStyle.fontSemiBold(this) : CyberStyle.fontMedium(this));
        return t;
    }

    private Button makeBtn(String label, int textColor, int fillColor, int borderColor) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(13);
        b.setTextColor(textColor);
        b.setTypeface(CyberStyle.fontSemiBold(this));
        b.setAllCaps(false);
        b.setPadding(dp(8), dp(6), dp(8), dp(6));
        b.setBackground(panel(fillColor, borderColor));
        return b;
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

    private void buildPage() {
        final ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(CyberStyle.BG_DEEP);

        final LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(16), dp(20), dp(16), dp(28));
        scroll.addView(page);

        scroll.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int top = insets.getInsets(WindowInsets.Type.systemBars()).top;
                int sysBottom = insets.getInsets(WindowInsets.Type.systemBars()).bottom;
                int imeBottom = insets.getInsets(WindowInsets.Type.ime()).bottom;
                int bottom = Math.max(sysBottom, imeBottom);
                page.setPadding(dp(16), top + dp(14), dp(16), bottom + dp(32));
                if (imeBottom > 0) {
                    final View focused = getCurrentFocus();
                    if (focused != null) {
                        scroll.post(new Runnable() {
                            @Override public void run() {
                                scroll.smoothScrollTo(0, Math.max(0, focused.getTop() + dp(160)));
                            }
                        });
                    }
                }
                return insets;
            }
        });

        TextView tag = text("LOCAL ENCRYPTED UPLINK  //  HOTSPOT & WI-FI", 12, CyberStyle.CYAN, true);
        tag.setLetterSpacing(0.08f);
        page.addView(tag);

        TextView title = text("DATA SHARD // QR", 32, CyberStyle.TEXT, true);
        title.setTypeface(CyberStyle.fontBold(this));
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(-1, -2);
        tLp.topMargin = dp(2);
        page.addView(title, tLp);

        livePreview = new ImageView(this);
        livePreview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        livePreview.setAdjustViewBounds(true);
        LinearLayout.LayoutParams pvLp = new LinearLayout.LayoutParams(-1, dp(194));
        pvLp.topMargin = dp(10);
        page.addView(livePreview, pvLp);

        // Quick shortcut to Android Hotspot & Tethering settings
        Button hotspotSettingsBtn = makeBtn("OPEN PHONE HOTSPOT SETTINGS", CyberStyle.CYAN, 0xFF0E1B28, CyberStyle.CYAN);
        hotspotSettingsBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openHotspotSettings(QrShardConfigActivity.this); }
        });
        LinearLayout.LayoutParams hsLp = new LinearLayout.LayoutParams(-1, dp(42));
        hsLp.topMargin = dp(10);
        page.addView(hotspotSettingsBtn, hsLp);

        // --- ADD NEW SHARD FORM ---
        section(page, "01 // ADD HOTSPOT OR WI-FI SHARD");
        final LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(14), dp(12), dp(14), dp(12));
        form.setBackground(panel(0xFF0C101B, 0x66FF2D55));
        page.addView(form);

        // Type row: HOTSPOT | WI-FI
        LinearLayout kindRow = new LinearLayout(this);
        kindRow.setOrientation(LinearLayout.HORIZONTAL);
        form.addView(kindRow, new LinearLayout.LayoutParams(-1, dp(40)));

        kindHotspotBtn = makeBtn("HOTSPOT", CyberStyle.CYAN, 0xFF0E1B28, CyberStyle.CYAN);
        kindHotspotBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { selectedKind = QrShardStore.KIND_HOTSPOT; updateToggleStyles(); }
        });
        LinearLayout.LayoutParams kL = new LinearLayout.LayoutParams(0, -1, 1f);
        kL.rightMargin = dp(8);
        kindRow.addView(kindHotspotBtn, kL);

        kindWifiBtn = makeBtn("WI-FI", CyberStyle.MUTED, 0xFF0B0F18, CyberStyle.CONTROL);
        kindWifiBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { selectedKind = QrShardStore.KIND_WIFI; updateToggleStyles(); }
        });
        kindRow.addView(kindWifiBtn, new LinearLayout.LayoutParams(0, -1, 1f));

        // Network Name (SSID)
        ssidInput = makeInput("Network / Hotspot Name (SSID)");
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(-1, -2);
        sLp.topMargin = dp(10);
        form.addView(ssidInput, sLp);

        // Password + Show/Hide toggle
        passRow = new LinearLayout(this);
        passRow.setOrientation(LinearLayout.HORIZONTAL);
        passRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(-1, -2);
        pLp.topMargin = dp(8);
        form.addView(passRow, pLp);

        passInput = makeInput("Password (stored locally on phone only)");
        passInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        passInput.setTypeface(CyberStyle.fontMedium(this));
        passRow.addView(passInput, new LinearLayout.LayoutParams(0, -2, 1f));

        final Button eyeBtn = makeBtn("SHOW", CyberStyle.MUTED, 0xFF0B0F18, CyberStyle.CONTROL);
        eyeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                showPass = !showPass;
                passInput.setInputType(showPass
                        ? (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
                        : (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD));
                passInput.setTypeface(CyberStyle.fontMedium(QrShardConfigActivity.this));
                passInput.setSelection(passInput.getText().length());
                eyeBtn.setText(showPass ? "HIDE" : "SHOW");
            }
        });
        LinearLayout.LayoutParams eLp = new LinearLayout.LayoutParams(dp(64), dp(42));
        eLp.leftMargin = dp(8);
        passRow.addView(eyeBtn, eLp);

        View.OnFocusChangeListener keepVisible = new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean hasFocus) {
                if (!hasFocus) return;
                scroll.postDelayed(new Runnable() {
                    @Override public void run() {
                        int[] loc = new int[2];
                        form.getLocationInWindow(loc);
                        scroll.smoothScrollBy(0, Math.max(0, loc[1] - dp(120)));
                    }
                }, 220);
            }
        };
        ssidInput.setOnFocusChangeListener(keepVisible);
        passInput.setOnFocusChangeListener(keepVisible);

        // Security row: WPA2/WPA3 | OPEN
        LinearLayout secRow = new LinearLayout(this);
        secRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams secLp = new LinearLayout.LayoutParams(-1, dp(38));
        secLp.topMargin = dp(10);
        form.addView(secRow, secLp);

        secWpaBtn = makeBtn("WPA2 / WPA3", CyberStyle.CYAN, 0xFF0E1B28, CyberStyle.CYAN);
        secWpaBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { selectedSec = QrShardStore.SEC_WPA; updateToggleStyles(); }
        });
        LinearLayout.LayoutParams sL = new LinearLayout.LayoutParams(0, -1, 1f);
        sL.rightMargin = dp(8);
        secRow.addView(secWpaBtn, sL);

        secOpenBtn = makeBtn("OPEN (NO PASS)", CyberStyle.MUTED, 0xFF0B0F18, CyberStyle.CONTROL);
        secOpenBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { selectedSec = QrShardStore.SEC_OPEN; updateToggleStyles(); }
        });
        secRow.addView(secOpenBtn, new LinearLayout.LayoutParams(0, -1, 1f));

        // Privacy Auto-Hide timer row
        TextView ahLbl = text("PRIVACY AUTO-HIDE TIMER ON HOME SCREEN", 12, CyberStyle.MUTED, true);
        LinearLayout.LayoutParams ahLp = new LinearLayout.LayoutParams(-1, -2);
        ahLp.topMargin = dp(12);
        ahLp.bottomMargin = dp(6);
        form.addView(ahLbl, ahLp);

        LinearLayout hideRow = new LinearLayout(this);
        hideRow.setOrientation(LinearLayout.HORIZONTAL);
        form.addView(hideRow, new LinearLayout.LayoutParams(-1, dp(38)));

        hideOffBtn = makeHideBtn("ALWAYS ON", 0);
        hide1Btn = makeHideBtn("1 MIN", 1);
        hide5Btn = makeHideBtn("5 MIN", 5);
        hide15Btn = makeHideBtn("15 MIN", 15);
        addWeighted(hideRow, hideOffBtn, true);
        addWeighted(hideRow, hide1Btn, true);
        addWeighted(hideRow, hide5Btn, true);
        addWeighted(hideRow, hide15Btn, false);

        // Save Shard CTA
        Button saveBtn = makeBtn("+ SAVE QR DATA SHARD", CyberStyle.TEXT, 0xFF210E16, CyberStyle.RED);
        saveBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { saveNewShard(); }
        });
        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(-1, dp(44));
        svLp.topMargin = dp(12);
        form.addView(saveBtn, svLp);

        feedback = text("", 13, CyberStyle.CYAN, true);
        LinearLayout.LayoutParams fbLp = new LinearLayout.LayoutParams(-1, -2);
        fbLp.topMargin = dp(8);
        form.addView(feedback, fbLp);

        // --- SAVED SHARDS LIST ---
        section(page, "02 // SAVED SHARDS (TAP TO ACTIVATE ON WIDGET)");
        shardList = new LinearLayout(this);
        shardList.setOrientation(LinearLayout.VERTICAL);
        page.addView(shardList);

        setContentView(scroll);
    }

    private Button makeHideBtn(String label, final int minutes) {
        Button b = makeBtn(label, CyberStyle.MUTED, 0xFF0B0F18, CyberStyle.CONTROL);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                selectedHideMin = minutes;
                updateToggleStyles();
            }
        });
        return b;
    }

    private void addWeighted(LinearLayout row, View v, boolean marginRight) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1f);
        if (marginRight) lp.rightMargin = dp(6);
        row.addView(v, lp);
    }

    private void section(LinearLayout parent, String label) {
        TextView t = text(label, 13, CyberStyle.RED, true);
        t.setLetterSpacing(0.06f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(18);
        lp.bottomMargin = dp(8);
        parent.addView(t, lp);
    }

    private void saveNewShard() {
        String ssid = ssidInput.getText().toString().trim();
        String pass = passInput.getText().toString();
        if (ssid.isEmpty()) {
            feedback.setTextColor(CyberStyle.RED);
            feedback.setText("Enter your Hotspot or Wi-Fi network name (SSID).");
            return;
        }
        if (QrShardStore.SEC_WPA.equals(selectedSec) && pass.length() < 8) {
            feedback.setTextColor(CyberStyle.RED);
            feedback.setText("WPA2/WPA3 password must be at least 8 characters (or pick OPEN).");
            return;
        }
        QrShardStore.addShard(this, selectedKind, ssid, pass, selectedSec, selectedHideMin);
        ssidInput.setText("");
        passInput.setText("");
        feedback.setTextColor(CyberStyle.CYAN);
        feedback.setText("SAVED // " + selectedKind + " (" + ssid + ") READY ON WIDGET");
        refreshWidget();
        renderUi();
    }

    private void updateToggleStyles() {
        boolean isHotspot = QrShardStore.KIND_HOTSPOT.equals(selectedKind);
        styleChoice(kindHotspotBtn, isHotspot, CyberStyle.CYAN);
        styleChoice(kindWifiBtn, !isHotspot, CyberStyle.CYAN);

        boolean isWpa = QrShardStore.SEC_WPA.equals(selectedSec);
        styleChoice(secWpaBtn, isWpa, CyberStyle.CYAN);
        styleChoice(secOpenBtn, !isWpa, CyberStyle.CYAN);
        if (passRow != null) {
            passRow.setVisibility(isWpa ? View.VISIBLE : View.GONE);
        }

        styleChoice(hideOffBtn, selectedHideMin == 0, CyberStyle.CYAN);
        styleChoice(hide1Btn, selectedHideMin == 1, CyberStyle.RED);
        styleChoice(hide5Btn, selectedHideMin == 5, CyberStyle.RED);
        styleChoice(hide15Btn, selectedHideMin == 15, CyberStyle.RED);
    }

    private void styleChoice(Button b, boolean active, int accent) {
        b.setTextColor(active ? accent : CyberStyle.MUTED);
        int fill = active ? (accent == CyberStyle.RED ? 0xFF210E16 : 0xFF0E1B28) : 0xFF0B0F18;
        b.setBackground(panel(fill, active ? accent : CyberStyle.CONTROL));
    }

    private void renderUi() {
        updateToggleStyles();

        List<QrShardStore.Shard> list = QrShardStore.loadShards(this);
        int activeIdx = QrShardStore.activeIndex(this, list.size());
        QrShardStore.Shard active = QrShardStore.activeShard(this);

        if (livePreview != null) {
            livePreview.setImageBitmap(QrShardWidgetProvider.render(this, 1000, 470, active, activeIdx, list.size()));
        }

        shardList.removeAllViews();
        if (list.isEmpty()) {
            TextView empty = text("No Hotspot or Wi-Fi shards saved yet. Add one above — nothing is sent online.",
                    13, CyberStyle.MUTED, false);
            empty.setPadding(dp(12), dp(12), dp(12), dp(12));
            empty.setBackground(panel(0xFF0A0D16, CyberStyle.CONTROL));
            shardList.addView(empty);
            return;
        }

        for (int i = 0; i < list.size(); i++) {
            final int idx = i;
            QrShardStore.Shard s = list.get(i);
            boolean isActive = (i == activeIdx);

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(12), dp(10), dp(10), dp(10));
            card.setBackground(panel(isActive ? 0xFF121C2D : 0xFF0B0F18,
                    isActive ? CyberStyle.CYAN : CyberStyle.CONTROL));
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(-1, -2);
            cLp.bottomMargin = dp(8);
            shardList.addView(card, cLp);

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            card.addView(info, new LinearLayout.LayoutParams(0, -2, 1f));

            TextView name = text((isActive ? "◈ " : "") + s.kind + "  //  " + s.ssid, 15,
                    isActive ? CyberStyle.CYAN : CyberStyle.TEXT, true);
            info.addView(name);

            String meta = s.encryptionLabel() + "  •  "
                    + (s.autoHideMin > 0 ? ("AUTO-HIDE " + s.autoHideMin + " MIN") : "ALWAYS VISIBLE");
            TextView sub = text(meta, 12, CyberStyle.MUTED, false);
            LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(-1, -2);
            sLp.topMargin = dp(2);
            info.addView(sub, sLp);

            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    QrShardStore.setActiveIndex(QrShardConfigActivity.this, idx);
                    QrShardStore.hideNow(QrShardConfigActivity.this);
                    refreshWidget();
                    renderUi();
                }
            });

            Button scanBtn = makeBtn("SCAN", CyberStyle.CYAN, 0xFF0E1B28, CyberStyle.CYAN);
            scanBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    QrShardStore.setActiveIndex(QrShardConfigActivity.this, idx);
                    refreshWidget();
                    startActivity(new Intent(QrShardConfigActivity.this, QrShardScanActivity.class));
                }
            });
            LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(dp(60), dp(38));
            scLp.leftMargin = dp(6);
            card.addView(scanBtn, scLp);

            Button delBtn = makeBtn("×", CyberStyle.RED, 0xFF1F0C12, CyberStyle.CONTROL);
            delBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    QrShardStore.deleteShard(QrShardConfigActivity.this, idx);
                    refreshWidget();
                    renderUi();
                }
            });
            LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(dp(38), dp(38));
            dLp.leftMargin = dp(6);
            card.addView(delBtn, dLp);
        }
    }

    private void refreshWidget() {
        AppWidgetManager mgr = AppWidgetManager.getInstance(this);
        QrShardWidgetProvider.updateAll(this, mgr,
                mgr.getAppWidgetIds(new ComponentName(this, QrShardWidgetProvider.class)));
    }

    static void openHotspotSettings(Activity act) {
        Intent[] tries = {
            new Intent().setClassName("com.android.settings", "com.android.settings.TetherSettings"),
            new Intent(Settings.ACTION_WIRELESS_SETTINGS),
            new Intent(Settings.ACTION_SETTINGS)
        };
        for (Intent i : tries) {
            try {
                act.startActivity(i);
                return;
            } catch (Exception ignored) { }
        }
    }
}
