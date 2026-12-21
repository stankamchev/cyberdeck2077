package io.stambeto.cyberdeck2077;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** High-contrast, screen-brightened fullscreen QR viewer for instant Android/iPhone Wi-Fi & Hotspot scanning. */
public final class QrShardScanActivity extends Activity {

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(CyberStyle.BG_DEEP);
        getWindow().setNavigationBarColor(CyberStyle.BG_DEEP);

        // Temporarily boost window brightness for reliable camera scanning (auto-restored when closed)
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.screenBrightness = 0.88f;
        getWindow().setAttributes(lp);

        QrShardStore.Shard shard = QrShardStore.activeShard(this);
        if (shard == null) {
            startActivity(new Intent(this, QrShardConfigActivity.class));
            finish();
            return;
        }

        final LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundColor(CyberStyle.BG_DEEP);
        root.setPadding(dp(20), dp(24), dp(20), dp(24));

        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int top = insets.getInsets(WindowInsets.Type.systemBars()).top;
                int bot = insets.getInsets(WindowInsets.Type.systemBars()).bottom;
                root.setPadding(dp(20), top + dp(18), dp(20), bot + dp(20));
                return insets;
            }
        });

        TextView tag = label("DATA SHARD // " + shard.kind + " SCANNER", 14, CyberStyle.CYAN, true);
        tag.setLetterSpacing(0.10f);
        root.addView(tag);

        TextView headline = label(shard.displayHeadline(), 32, CyberStyle.TEXT, true);
        headline.setTypeface(CyberStyle.fontBold(this));
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(-2, -2);
        hLp.topMargin = dp(4);
        root.addView(headline, hLp);

        TextView ssidView = label(shard.ssid, 22, CyberStyle.CYAN, true);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(-2, -2);
        sLp.topMargin = dp(2);
        root.addView(ssidView, sLp);

        // High-contrast crisp QR card (pure dark modules on crisp ice-white card inside crimson frame
        // so even older phone cameras scan instantaneously in any lighting)
        LinearLayout qrFrame = new LinearLayout(this);
        qrFrame.setPadding(dp(14), dp(14), dp(14), dp(14));
        qrFrame.setGravity(Gravity.CENTER);
        qrFrame.setBackground(panel(0xFF0A0F1C, CyberStyle.RED, dp(2)));
        LinearLayout.LayoutParams qfLp = new LinearLayout.LayoutParams(dp(300), dp(300));
        qfLp.topMargin = dp(20);
        root.addView(qrFrame, qfLp);

        ImageView qrImg = new ImageView(this);
        qrImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
        boolean[][] mat = QrMatrixEncoder.encode(shard.toWifiQrPayload());
        if (mat != null) {
            Bitmap bmp = Bitmap.createBitmap(720, 720, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            QrShardWidgetProvider.drawCyberQrMatrix(c, new RectF(0, 0, 720, 720),
                    mat, 0xFF04070E, 0xFFF2F7FC);
            qrImg.setImageBitmap(bmp);
        }
        qrFrame.addView(qrImg, new LinearLayout.LayoutParams(-1, -1));

        TextView hint = label("POINT ANY PHONE CAMERA TO JOIN AUTOMATICALLY", 13, CyberStyle.MUTED, false);
        hint.setLetterSpacing(0.06f);
        LinearLayout.LayoutParams hiLp = new LinearLayout.LayoutParams(-2, -2);
        hiLp.topMargin = dp(16);
        root.addView(hint, hiLp);

        TextView enc = label("ENCRYPTION // " + shard.encryptionLabel(), 13, CyberStyle.MUTED, true);
        LinearLayout.LayoutParams enLp = new LinearLayout.LayoutParams(-2, -2);
        enLp.topMargin = dp(4);
        root.addView(enc, enLp);

        // Action row: HOTSPOT SETTINGS | EDIT SHARDS
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(-1, dp(44));
        aLp.topMargin = dp(24);
        root.addView(actions, aLp);

        Button hsBtn = makeBtn("HOTSPOT SETTINGS", CyberStyle.CYAN, 0xFF0E1B28, CyberStyle.CYAN);
        hsBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { QrShardConfigActivity.openHotspotSettings(QrShardScanActivity.this); }
        });
        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, -1, 1f);
        b1.rightMargin = dp(8);
        actions.addView(hsBtn, b1);

        Button editBtn = makeBtn("MANAGE SHARDS", CyberStyle.MUTED, 0xFF0C101B, CyberStyle.CONTROL);
        editBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(QrShardScanActivity.this, QrShardConfigActivity.class));
                finish();
            }
        });
        actions.addView(editBtn, new LinearLayout.LayoutParams(0, -1, 1f));

        Button closeBtn = makeBtn("CLOSE SCANNER", CyberStyle.TEXT, 0xFF210E16, CyberStyle.RED);
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(-1, dp(46));
        cLp.topMargin = dp(10);
        root.addView(closeBtn, cLp);

        setContentView(root);
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable panel(int fillColor, int strokeColor, int strokePx) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fillColor);
        bg.setStroke(strokePx, strokeColor);
        bg.setCornerRadius(dp(6));
        return bg;
    }

    private TextView label(String s, int size, int col, boolean semiBold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(col);
        t.setTypeface(semiBold ? CyberStyle.fontSemiBold(this) : CyberStyle.fontMedium(this));
        return t;
    }

    private Button makeBtn(String s, int col, int fill, int border) {
        Button b = new Button(this);
        b.setText(s);
        b.setTextSize(13);
        b.setTextColor(col);
        b.setTypeface(CyberStyle.fontSemiBold(this));
        b.setAllCaps(false);
        b.setBackground(panel(fill, border, dp(1)));
        return b;
    }
}
