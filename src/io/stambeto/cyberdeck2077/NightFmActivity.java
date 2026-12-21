package io.stambeto.cyberdeck2077;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Official Cyberpunk 2077 15-station tuner synced with YouTube Music in-game soundtrack playlists. */
public final class NightFmActivity extends Activity {
    private ImageView heroArt;
    private TextView heroStation;
    private TextView heroTrack;
    private TextView heroStatus;
    private TextView syncBanner;
    private Button heroPrev;
    private Button heroToggle;
    private Button heroNext;
    private CyberVisualizerView heroVisualizer;
    private LinearLayout stationList;

    private final BroadcastReceiver stateReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            refreshUi();
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(CyberStyle.BG_DEEP);
        getWindow().setNavigationBarColor(CyberStyle.BG_DEEP);
        buildPage();
        refreshUi();
    }

    @Override protected void onResume() {
        super.onResume();
        IntentFilter filter = new IntentFilter(RadioContract.ACTION_STATE);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(stateReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(stateReceiver, filter);
        }
        refreshUi();
    }

    @Override protected void onPause() {
        try { unregisterReceiver(stateReceiver); } catch (Exception ignored) { }
        if (heroVisualizer != null) heroVisualizer.setMode(RadioContract.STATE_IDLE);
        super.onPause();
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

    private TextView text(String value, int size, int color, boolean mono) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(mono ? CyberStyle.fontMono(this) : Typeface.DEFAULT);
        return t;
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
                int bottom = insets.getInsets(WindowInsets.Type.systemBars()).bottom;
                page.setPadding(dp(16), top + dp(14), dp(16), bottom + dp(24));
                return insets;
            }
        });

        TextView masthead = text("NIGHT CITY  //  2077 OFFICIAL OST RADIO", 11, CyberStyle.CYAN, true);
        masthead.setLetterSpacing(0.10f);
        page.addView(masthead);

        TextView title = text("RADIO // NIGHT FM", 30, CyberStyle.YELLOW, true);
        title.setTypeface(CyberStyle.fontChakra(this));
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(-1, -2);
        titleLp.topMargin = dp(4);
        page.addView(title, titleLp);

        // Now-playing Cyberdeck console
        LinearLayout deck = new LinearLayout(this);
        deck.setOrientation(LinearLayout.VERTICAL);
        deck.setPadding(dp(14), dp(14), dp(14), dp(14));
        deck.setBackground(panel(0xFF0E1320, CyberStyle.CYAN));
        LinearLayout.LayoutParams deckLp = new LinearLayout.LayoutParams(-1, -2);
        deckLp.topMargin = dp(12);
        page.addView(deck, deckLp);

        LinearLayout heroRow = new LinearLayout(this);
        heroRow.setOrientation(LinearLayout.HORIZONTAL);
        heroRow.setGravity(Gravity.CENTER_VERTICAL);
        deck.addView(heroRow);

        heroArt = new ImageView(this);
        heroArt.setScaleType(ImageView.ScaleType.FIT_CENTER);
        heroArt.setPadding(dp(2), dp(2), dp(2), dp(2));
        heroArt.setBackground(panel(0xFF070A12, CyberStyle.CYAN));
        LinearLayout.LayoutParams artLp = new LinearLayout.LayoutParams(dp(84), dp(84));
        artLp.rightMargin = dp(12);
        heroRow.addView(heroArt, artLp);

        LinearLayout heroInfo = new LinearLayout(this);
        heroInfo.setOrientation(LinearLayout.VERTICAL);
        heroRow.addView(heroInfo, new LinearLayout.LayoutParams(0, -2, 1f));

        heroStation = text("88.9 PACIFIC DREAMS", 18, CyberStyle.YELLOW, true);
        heroStation.setTypeface(CyberStyle.fontChakra(this));
        heroInfo.addView(heroStation);

        heroTrack = text("Chill lounge and instrumental atmospheres.", 13, CyberStyle.TEXT, false);
        LinearLayout.LayoutParams trkLp = new LinearLayout.LayoutParams(-1, -2);
        trkLp.topMargin = dp(3);
        heroInfo.addView(heroTrack, trkLp);

        heroStatus = text("TAP PLAY TO TUNE IN", 11, CyberStyle.YELLOW, true);
        heroStatus.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(-1, -2);
        stLp.topMargin = dp(6);
        heroInfo.addView(heroStatus, stLp);

        // Live animated blue/pink equalizer
        heroVisualizer = new CyberVisualizerView(this);
        heroVisualizer.setBackground(panel(0xFF060912, CyberStyle.CONTROL));
        LinearLayout.LayoutParams vizLp = new LinearLayout.LayoutParams(-1, dp(48));
        vizLp.topMargin = dp(12);
        deck.addView(heroVisualizer, vizLp);

        // Transport controls row: PREV | PLAY/PAUSE (including while loading!) | NEXT
        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams ctrlLp = new LinearLayout.LayoutParams(-1, dp(44));
        ctrlLp.topMargin = dp(10);
        deck.addView(controls, ctrlLp);

        heroPrev = makeDeckButton("|◀  PREV", CyberStyle.YELLOW, CyberStyle.CONTROL);
        heroPrev.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                RadioMediaListenerService.handleControl(NightFmActivity.this, RadioContract.ACTION_PREVIOUS);
            }
        });
        LinearLayout.LayoutParams bLeft = new LinearLayout.LayoutParams(0, -1, 1f);
        bLeft.rightMargin = dp(6);
        controls.addView(heroPrev, bLeft);

        heroToggle = makeDeckButton("▶  PLAY", CyberStyle.CYAN, CyberStyle.CYAN);
        heroToggle.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                RadioMediaListenerService.handleControl(NightFmActivity.this, RadioContract.ACTION_TOGGLE);
            }
        });
        LinearLayout.LayoutParams bMid = new LinearLayout.LayoutParams(0, -1, 1.35f);
        bMid.rightMargin = dp(6);
        controls.addView(heroToggle, bMid);

        heroNext = makeDeckButton("NEXT  ▶|", CyberStyle.YELLOW, CyberStyle.CONTROL);
        heroNext.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                RadioMediaListenerService.handleControl(NightFmActivity.this, RadioContract.ACTION_NEXT);
            }
        });
        controls.addView(heroNext, new LinearLayout.LayoutParams(0, -1, 1f));

        // Widget Now Playing sync status banner (one tap to grant Notification Access for YouTube Music sync)
        syncBanner = text("YOUTUBE MUSIC SYNC // TAP TO ENABLE WIDGET LIVE TRACKS", 11, CyberStyle.MAGENTA, true);
        syncBanner.setLetterSpacing(0.05f);
        syncBanner.setPadding(dp(12), dp(10), dp(12), dp(10));
        syncBanner.setBackground(panel(0xFF170D19, CyberStyle.MAGENTA));
        syncBanner.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
                } catch (Exception ignored) { }
            }
        });
        LinearLayout.LayoutParams syncLp = new LinearLayout.LayoutParams(-1, -2);
        syncLp.topMargin = dp(10);
        page.addView(syncBanner, syncLp);

        // 15 Official Cyberpunk 2077 Stations Section
        TextView heading = text("CYBERPUNK 2077 FREQUENCIES  //  15 STATIONS", 12, CyberStyle.YELLOW, true);
        heading.setLetterSpacing(0.06f);
        LinearLayout.LayoutParams headLp = new LinearLayout.LayoutParams(-1, -2);
        headLp.topMargin = dp(18);
        headLp.bottomMargin = dp(10);
        page.addView(heading, headLp);

        stationList = new LinearLayout(this);
        stationList.setOrientation(LinearLayout.VERTICAL);
        page.addView(stationList);

        setContentView(scroll);
    }

    private Button makeDeckButton(String label, int textColor, int borderColor) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(12);
        b.setTextColor(textColor);
        b.setTypeface(CyberStyle.fontMono(this));
        b.setAllCaps(false);
        b.setPadding(dp(6), 0, dp(6), 0);
        b.setBackground(panel(0xFF111829, borderColor));
        return b;
    }

    private void refreshUi() {
        SharedPreferences p = getSharedPreferences(RadioContract.PREFS, MODE_PRIVATE);
        int selected = CyberpunkRadioStations.clamp(p.getInt(RadioContract.KEY_STATION_INDEX, 0));
        int state = p.getInt(RadioContract.KEY_STATE, RadioContract.STATE_IDLE);
        String title = p.getString(RadioContract.KEY_TITLE, "");
        String artist = p.getString(RadioContract.KEY_ARTIST, "");

        boolean syncOn = RadioMediaListenerService.isListenerEnabled(this);
        if (syncOn) {
            syncBanner.setText("YOUTUBE MUSIC SYNC  //  LINKED (LIVE SONG + CONTROLS ACTIVE)");
            syncBanner.setTextColor(CyberStyle.GREEN);
            syncBanner.setBackground(panel(0xFF0D1A12, CyberStyle.GREEN));
        } else {
            syncBanner.setText("YOUTUBE MUSIC SYNC  //  TAP TO ENABLE LIVE WIDGET CONTROLS");
            syncBanner.setTextColor(CyberStyle.MAGENTA);
            syncBanner.setBackground(panel(0xFF1A0D18, CyberStyle.MAGENTA));
        }

        CyberpunkRadioStations.Station s = CyberpunkRadioStations.get(selected);
        heroArt.setImageResource(s.artRes);
        heroStation.setText(s.displayTitle().toUpperCase());

        if (state == RadioContract.STATE_LOADING) {
            heroTrack.setText("Loading " + s.name + " OST playlist in YouTube Music...");
            heroStatus.setText("STREAM // CONNECTING...");
            heroStatus.setTextColor(CyberStyle.AMBER);
            heroToggle.setText("Ⅱ  PAUSE");
            heroToggle.setTextColor(CyberStyle.AMBER);
            heroToggle.setBackground(panel(0xFF1F1A12, CyberStyle.AMBER));
        } else if (state == RadioContract.STATE_PLAYING) {
            String line = title.isEmpty()
                    ? s.genre + " • Cyberpunk 2077 OST"
                    : (artist.isEmpty() ? title : title + "  •  " + artist);
            heroTrack.setText(line);
            heroStatus.setText("STREAM // CONNECTED");
            heroStatus.setTextColor(CyberStyle.GREEN);
            heroToggle.setText("Ⅱ  PAUSE");
            heroToggle.setTextColor(CyberStyle.MAGENTA);
            heroToggle.setBackground(panel(0xFF211120, CyberStyle.MAGENTA));
        } else {
            heroTrack.setText(s.description);
            heroStatus.setText("TAP PLAY TO TUNE IN");
            heroStatus.setTextColor(CyberStyle.YELLOW);
            heroToggle.setText("▶  PLAY");
            heroToggle.setTextColor(CyberStyle.CYAN);
            heroToggle.setBackground(panel(0xFF111829, CyberStyle.CYAN));
        }

        heroVisualizer.setMode(state);
        populateStations(selected, state);
    }

    private void populateStations(int selected, int state) {
        stationList.removeAllViews();
        for (int i = 0; i < CyberpunkRadioStations.ALL.length; i++) {
            final int index = i;
            CyberpunkRadioStations.Station s = CyberpunkRadioStations.ALL[i];
            boolean isCurrent = (i == selected);
            boolean isLoadingHere = isCurrent && state == RadioContract.STATE_LOADING;
            boolean isPlayingHere = isCurrent && state == RadioContract.STATE_PLAYING;

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(10), dp(10), dp(10), dp(10));
            int border = isPlayingHere ? CyberStyle.CYAN
                    : (isLoadingHere ? CyberStyle.AMBER
                    : (isCurrent ? CyberStyle.YELLOW : CyberStyle.CONTROL));
            card.setBackground(panel(isCurrent ? 0xFF131928 : 0xFF0B0F18, border));
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(-1, -2);
            cardLp.bottomMargin = dp(8);
            stationList.addView(card, cardLp);

            // Actual station logo picture
            ImageView logo = new ImageView(this);
            logo.setImageResource(s.artRes);
            logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
            logo.setPadding(dp(1), dp(1), dp(1), dp(1));
            logo.setBackground(panel(0xFF060912, border));
            LinearLayout.LayoutParams logoLp = new LinearLayout.LayoutParams(dp(58), dp(58));
            logoLp.rightMargin = dp(11);
            card.addView(logo, logoLp);

            // Station text block
            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            card.addView(info, new LinearLayout.LayoutParams(0, -2, 1f));

            TextView nameView = text(s.displayTitle().toUpperCase(), 14,
                    isCurrent ? CyberStyle.YELLOW : CyberStyle.TEXT, true);
            nameView.setTypeface(CyberStyle.fontChakra(this));
            info.addView(nameView);

            TextView genreView = text(s.genre.toUpperCase(), 10, CyberStyle.MAGENTA, true);
            genreView.setLetterSpacing(0.05f);
            LinearLayout.LayoutParams gLp = new LinearLayout.LayoutParams(-1, -2);
            gLp.topMargin = dp(2);
            info.addView(genreView, gLp);

            TextView descView = text(s.description, 12, CyberStyle.MUTED, false);
            LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(-1, -2);
            dLp.topMargin = dp(2);
            info.addView(descView, dLp);

            Button btn = new Button(this);
            if (isLoadingHere) {
                btn.setText("Ⅱ");
                btn.setTextColor(CyberStyle.AMBER);
                btn.setBackground(panel(0xFF1F1A12, CyberStyle.AMBER));
            } else if (isPlayingHere) {
                btn.setText("Ⅱ");
                btn.setTextColor(CyberStyle.MAGENTA);
                btn.setBackground(panel(0xFF211120, CyberStyle.MAGENTA));
            } else {
                btn.setText("▶");
                btn.setTextColor(CyberStyle.CYAN);
                btn.setBackground(panel(0xFF111829, CyberStyle.CONTROL));
            }
            btn.setTextSize(15);
            btn.setTypeface(CyberStyle.fontChakra(this));
            btn.setPadding(0, 0, 0, 0);
            btn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { onStationTap(index, isCurrent, state); }
            });
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(dp(46), dp(42));
            bLp.leftMargin = dp(8);
            card.addView(btn, bLp);

            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { onStationTap(index, isCurrent, state); }
            });
        }
    }

    private void onStationTap(int index, boolean isCurrent, int state) {
        if (isCurrent && (state == RadioContract.STATE_PLAYING || state == RadioContract.STATE_LOADING)) {
            RadioMediaListenerService.handleControl(this, RadioContract.ACTION_TOGGLE);
        } else {
            RadioMediaListenerService.tuneStation(this, index);
        }
    }

    /** Live 60fps animated blue/pink Cyberpunk frequency bar visualizer. */
    private static final class CyberVisualizerView extends View {
        private static final int BARS = 36;
        private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint capPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float[] levels = new float[BARS];
        private final float[] peaks = new float[BARS];
        private int mode = RadioContract.STATE_IDLE;
        private boolean animating = false;

        CyberVisualizerView(Context ctx) {
            super(ctx);
        }

        void setMode(int newMode) {
            this.mode = newMode;
            boolean shouldAnimate = (newMode == RadioContract.STATE_PLAYING
                    || newMode == RadioContract.STATE_LOADING);
            if (shouldAnimate && !animating) {
                animating = true;
                postInvalidateOnAnimation();
            } else if (!shouldAnimate) {
                animating = false;
                for (int i = 0; i < BARS; i++) {
                    levels[i] = 0.12f;
                    peaks[i] = 0.12f;
                }
                invalidate();
            }
        }

        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            float padX = w * 0.025f;
            float padY = h * 0.14f;
            float usableW = w - padX * 2f;
            float usableH = h - padY * 2f;
            float gap = Math.max(2f, usableW / (BARS * 3.8f));
            float bw = (usableW - gap * (BARS - 1)) / BARS;
            double t = SystemClock.uptimeMillis() / 1000.0;

            for (int i = 0; i < BARS; i++) {
                float target;
                if (mode == RadioContract.STATE_PLAYING) {
                    double wave1 = Math.sin(t * 7.2 + i * 0.48);
                    double wave2 = Math.cos(t * 11.4 - i * 0.82);
                    double wave3 = Math.sin(t * 4.1 + i * 1.35);
                    double beat = 0.5 + 0.5 * Math.sin(t * 4.4);
                    float env = 0.72f + 0.28f * (float) Math.sin((i + 1.0) / (BARS + 1.0) * Math.PI);
                    target = (float) ((0.42 + 0.25 * wave1 + 0.17 * wave2 + 0.14 * wave3) * env * (0.76 + 0.24 * beat));
                    target = Math.max(0.14f, Math.min(0.98f, target));
                } else if (mode == RadioContract.STATE_LOADING) {
                    double center = (t * 24.0) % BARS;
                    double dist = Math.min(Math.abs(i - center),
                            Math.min(Math.abs(i - center + BARS), Math.abs(i - center - BARS)));
                    float pulse = (float) Math.max(0.0, 1.0 - dist / 4.8);
                    target = 0.14f + pulse * 0.76f;
                } else {
                    target = 0.12f + (i % 3 == 0 ? 0.05f : 0f);
                }

                if (target > levels[i]) {
                    levels[i] += (target - levels[i]) * 0.42f;
                } else {
                    levels[i] += (target - levels[i]) * 0.20f;
                }
                if (levels[i] > peaks[i]) {
                    peaks[i] = levels[i];
                } else {
                    peaks[i] = Math.max(levels[i], peaks[i] - 0.015f);
                }

                boolean isPink = (i % 4 == 1) || (i % 7 == 0);
                float x = padX + i * (bw + gap);
                float bh = Math.max(4f, levels[i] * usableH);
                float top = padY + (usableH - bh) * 0.5f;
                float bot = top + bh;

                if (mode == RadioContract.STATE_IDLE) {
                    barPaint.setColor(isPink ? 0xFF5E2346 : 0xFF1E4B5E);
                } else {
                    barPaint.setColor(isPink ? CyberStyle.MAGENTA : CyberStyle.CYAN);
                }
                c.drawRoundRect(x, top, x + bw, bot, 2f, 2f, barPaint);

                if (mode != RadioContract.STATE_IDLE) {
                    float capY = padY + (usableH - peaks[i] * usableH) * 0.5f;
                    capPaint.setColor(isPink ? 0xFFFFD6EC : 0xFFB8F7FF);
                    c.drawRoundRect(x, capY, x + bw, capY + 3f, 1f, 1f, capPaint);
                }
            }

            if (animating) {
                postInvalidateOnAnimation();
            }
        }
    }
}
