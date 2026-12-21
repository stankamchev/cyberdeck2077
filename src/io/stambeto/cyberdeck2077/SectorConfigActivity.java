package io.stambeto.cyberdeck2077;

import android.Manifest;
import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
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
import java.util.Locale;

/** Configuration screen for CYBER // Sector Map: GPS permissions, Drive/Walk mode, and editable waypoints. */
public final class SectorConfigActivity extends Activity {
    private static final int REQ_LOCATION = 3044;
    private static final int REQ_BG_LOCATION = 3045;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private ImageView livePreview;
    private TextView gpsStatusText;
    private TextView gpsDetailText;
    private TextView searchFeedback;
    private Button gpsPermBtn;
    private Button bgPermBtn;
    private Button driveBtn;
    private Button walkBtn;
    private EditText labelInput;
    private EditText queryInput;
    private LinearLayout waypointList;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(CyberStyle.BG_DEEP);
        getWindow().setNavigationBarColor(CyberStyle.BG_DEEP);
        buildPage();
        refreshState(true);
    }

    @Override protected void onResume() {
        super.onResume();
        refreshState(false);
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
        t.setTypeface(mono ? CyberStyle.fontSemiBold(this) : CyberStyle.fontMedium(this));
        return t;
    }

    private Button makeBtn(String label, int textColor, int fillColor, int borderColor) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(12);
        b.setTextColor(textColor);
        b.setTypeface(CyberStyle.fontMono(this));
        b.setAllCaps(false);
        b.setPadding(dp(10), dp(6), dp(10), dp(6));
        b.setBackground(panel(fillColor, borderColor));
        return b;
    }

    private EditText makeInput(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(CyberStyle.MUTED);
        e.setTextColor(CyberStyle.TEXT);
        e.setTextSize(14);
        e.setSingleLine(true);
        e.setTypeface(CyberStyle.fontMono(this));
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
                                scroll.smoothScrollTo(0, Math.max(0, focused.getTop() + dp(180)));
                            }
                        });
                    }
                }
                return insets;
            }
        });

        TextView tag = text("KIROSHI TACTICAL UPLINK  //  LIVE MAP", 11, CyberStyle.CYAN, true);
        tag.setLetterSpacing(0.10f);
        page.addView(tag);

        TextView title = text("SECTOR // MAP", 30, CyberStyle.TEXT, true);
        title.setTypeface(CyberStyle.fontChakra(this));
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(-1, -2);
        tLp.topMargin = dp(4);
        page.addView(title, tLp);

        // Live 4x2 widget preview directly inside setup screen
        livePreview = new ImageView(this);
        livePreview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        livePreview.setAdjustViewBounds(true);
        LinearLayout.LayoutParams pvLp = new LinearLayout.LayoutParams(-1, dp(196));
        pvLp.topMargin = dp(10);
        page.addView(livePreview, pvLp);

        // --- GPS TELEMETRY CARD ---
        LinearLayout gpsCard = new LinearLayout(this);
        gpsCard.setOrientation(LinearLayout.VERTICAL);
        gpsCard.setPadding(dp(14), dp(12), dp(14), dp(12));
        gpsCard.setBackground(panel(0xFF0E1320, CyberStyle.RED));
        LinearLayout.LayoutParams gcLp = new LinearLayout.LayoutParams(-1, -2);
        gcLp.topMargin = dp(12);
        page.addView(gpsCard, gcLp);

        gpsStatusText = text("GPS // CHECKING...", 14, CyberStyle.CYAN, true);
        gpsStatusText.setTypeface(CyberStyle.fontChakra(this));
        gpsCard.addView(gpsStatusText);

        gpsDetailText = text("No location locked yet.", 12, CyberStyle.MUTED, false);
        LinearLayout.LayoutParams gdLp = new LinearLayout.LayoutParams(-1, -2);
        gdLp.topMargin = dp(4);
        gpsCard.addView(gpsDetailText, gdLp);

        LinearLayout gpsActions = new LinearLayout(this);
        gpsActions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams gaLp = new LinearLayout.LayoutParams(-1, dp(42));
        gaLp.topMargin = dp(10);
        gpsCard.addView(gpsActions, gaLp);

        gpsPermBtn = makeBtn("ENABLE GPS", CyberStyle.CYAN, 0xFF111829, CyberStyle.CYAN);
        gpsPermBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!SectorGeoClient.hasLocationPermission(SectorConfigActivity.this)) {
                    requestPermissions(new String[]{
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                    }, REQ_LOCATION);
                } else {
                    refreshState(true);
                }
            }
        });
        LinearLayout.LayoutParams btnLeft = new LinearLayout.LayoutParams(0, -1, 1f);
        btnLeft.rightMargin = dp(8);
        gpsActions.addView(gpsPermBtn, btnLeft);

        Button navNowBtn = makeBtn("OPEN GOOGLE MAPS", CyberStyle.RED, 0xFF1F0C14, CyberStyle.RED);
        navNowBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                SectorMapWidgetProvider.launchGoogleMaps(SectorConfigActivity.this);
            }
        });
        gpsActions.addView(navNowBtn, new LinearLayout.LayoutParams(0, -1, 1f));

        bgPermBtn = makeBtn("OPTIONAL: ALLOW BACKGROUND GPS UPDATES", CyberStyle.MUTED, 0xFF0A0E18, CyberStyle.CONTROL);
        bgPermBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                requestPermissions(new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION}, REQ_BG_LOCATION);
            }
        });
        LinearLayout.LayoutParams bgLp = new LinearLayout.LayoutParams(-1, dp(38));
        bgLp.topMargin = dp(8);
        gpsCard.addView(bgPermBtn, bgLp);

        // --- TRAVEL MODE TOGGLE ---
        section(page, "01 // ROUTING PROFILE");
        LinearLayout modeRow = new LinearLayout(this);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams mrLp = new LinearLayout.LayoutParams(-1, dp(44));
        page.addView(modeRow, mrLp);

        driveBtn = makeBtn("DRIVE MODE", CyberStyle.CYAN, 0xFF111829, CyberStyle.CYAN);
        driveBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                SectorStore.setTravelMode(SectorConfigActivity.this, SectorStore.MODE_DRIVE);
                triggerWidgetRefresh();
                renderUi();
            }
        });
        LinearLayout.LayoutParams mLeft = new LinearLayout.LayoutParams(0, -1, 1f);
        mLeft.rightMargin = dp(8);
        modeRow.addView(driveBtn, mLeft);

        walkBtn = makeBtn("WALK MODE", CyberStyle.MUTED, 0xFF0B0F18, CyberStyle.CONTROL);
        walkBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                SectorStore.setTravelMode(SectorConfigActivity.this, SectorStore.MODE_WALK);
                triggerWidgetRefresh();
                renderUi();
            }
        });
        modeRow.addView(walkBtn, new LinearLayout.LayoutParams(0, -1, 1f));

        // --- ADD WAYPOINT CARD ---
        section(page, "02 // ADD WAYPOINT (NO HARDCODED SPOTS)");
        LinearLayout addCard = new LinearLayout(this);
        addCard.setOrientation(LinearLayout.VERTICAL);
        addCard.setPadding(dp(14), dp(12), dp(14), dp(12));
        addCard.setBackground(panel(0xFF0C101B, CyberStyle.CONTROL));
        page.addView(addCard);

        labelInput = makeInput("Label (e.g. HOME, WORK, STATION, GYM)");
        addCard.addView(labelInput, new LinearLayout.LayoutParams(-1, -2));

        queryInput = makeInput("Search place or address (optional for GPS pin)");
        LinearLayout.LayoutParams qLp = new LinearLayout.LayoutParams(-1, -2);
        qLp.topMargin = dp(8);
        addCard.addView(queryInput, qLp);

        View.OnFocusChangeListener keepVisible = new View.OnFocusChangeListener() {
            @Override public void onFocusChange(final View v, boolean hasFocus) {
                if (!hasFocus) return;
                scroll.postDelayed(new Runnable() {
                    @Override public void run() {
                        int[] cardLoc = new int[2];
                        addCard.getLocationInWindow(cardLoc);
                        scroll.smoothScrollBy(0, Math.max(0, cardLoc[1] - dp(140)));
                    }
                }, 220);
            }
        };
        labelInput.setOnFocusChangeListener(keepVisible);
        queryInput.setOnFocusChangeListener(keepVisible);

        Button searchBtn = makeBtn("SEARCH PLACE & ADD WAYPOINT", CyberStyle.CYAN, 0xFF101929, CyberStyle.CYAN);
        searchBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { performPlaceSearch(); }
        });
        LinearLayout.LayoutParams sbLp = new LinearLayout.LayoutParams(-1, dp(42));
        sbLp.topMargin = dp(10);
        addCard.addView(searchBtn, sbLp);

        LinearLayout quickPins = new LinearLayout(this);
        quickPins.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams qpLp = new LinearLayout.LayoutParams(-1, dp(40));
        qpLp.topMargin = dp(8);
        addCard.addView(quickPins, qpLp);

        Button saveHereBtn = makeBtn("+ SAVE CURRENT GPS", CyberStyle.CYAN, 0xFF0E1B24, CyberStyle.CYAN);
        saveHereBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { saveCurrentLocationWaypoint(false); }
        });
        LinearLayout.LayoutParams qLeft = new LinearLayout.LayoutParams(0, -1, 1f);
        qLeft.rightMargin = dp(8);
        quickPins.addView(saveHereBtn, qLeft);

        Button parkBtn = makeBtn("+ PARKING PIN", CyberStyle.RED, 0xFF1F0C14, CyberStyle.RED);
        parkBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { saveCurrentLocationWaypoint(true); }
        });
        quickPins.addView(parkBtn, new LinearLayout.LayoutParams(0, -1, 1f));

        searchFeedback = text("", 12, CyberStyle.CYAN, true);
        LinearLayout.LayoutParams fbLp = new LinearLayout.LayoutParams(-1, -2);
        fbLp.topMargin = dp(8);
        addCard.addView(searchFeedback, fbLp);

        // --- SAVED WAYPOINTS LIST ---
        section(page, "03 // SAVED WAYPOINTS (TAP ETA ON WIDGET TO CYCLE)");
        waypointList = new LinearLayout(this);
        waypointList.setOrientation(LinearLayout.VERTICAL);
        page.addView(waypointList);

        setContentView(scroll);
    }

    private void section(LinearLayout parent, String label) {
        TextView t = text(label, 12, CyberStyle.RED, true);
        t.setLetterSpacing(0.06f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(20);
        lp.bottomMargin = dp(8);
        parent.addView(t, lp);
    }

    private void refreshState(boolean fetchGeo) {
        if (SectorGeoClient.hasLocationPermission(this)) {
            Location loc = SectorGeoClient.getBestLastLocation(this);
            if (loc != null) {
                SectorStore.saveFixIfBetter(this, loc.getLatitude(), loc.getLongitude(), loc.getAccuracy());
            }
        }
        renderUi();
        if (fetchGeo) {
            triggerWidgetRefresh();
            if (SectorStore.hasFix(this)) {
                final double lat = SectorStore.userLat(this);
                final double lon = SectorStore.userLon(this);
                new Thread(new Runnable() {
                    @Override public void run() {
                        final SectorGeoClient.ReverseResult r = SectorGeoClient.reverseGeocode(lat, lon);
                        if (r != null) {
                            SectorStore.savePlace(SectorConfigActivity.this, r.city, r.area);
                            mainHandler.post(new Runnable() {
                                @Override public void run() { renderUi(); }
                            });
                        }
                    }
                }).start();
            }
        }
    }

    private void saveCurrentLocationWaypoint(boolean parkingPin) {
        if (!SectorGeoClient.hasLocationPermission(this)) {
            searchFeedback.setTextColor(CyberStyle.RED);
            searchFeedback.setText("Grant GPS access first to save your current location.");
            return;
        }
        Location loc = SectorGeoClient.getBestLastLocation(this);
        if (loc != null) SectorStore.saveFixIfBetter(this, loc.getLatitude(), loc.getLongitude(), loc.getAccuracy());
        if (!SectorStore.hasFix(this)) {
            searchFeedback.setTextColor(CyberStyle.AMBER);
            searchFeedback.setText("No GPS fix yet — open Maps briefly or wait a moment.");
            return;
        }
        String customLabel = labelInput.getText().toString().trim();
        String label = parkingPin ? "PARKING" : (customLabel.isEmpty() ? "SAVED SPOT" : customLabel.toUpperCase());
        String id = parkingPin ? "wp_parking" : "";
        String sub = SectorStore.currentArea(this);
        if (sub.isEmpty()) sub = SectorStore.sectorCity(this);
        SectorStore.addOrUpdateWaypoint(this, id, label, sub,
                SectorStore.userLat(this), SectorStore.userLon(this), false);
        labelInput.setText("");
        searchFeedback.setTextColor(CyberStyle.GREEN);
        searchFeedback.setText("SAVED // " + label + " AT CURRENT GPS");
        triggerWidgetRefresh();
        renderUi();
    }

    private void performPlaceSearch() {
        final String query = queryInput.getText().toString().trim();
        final String customLabel = labelInput.getText().toString().trim();
        if (query.isEmpty()) {
            searchFeedback.setTextColor(CyberStyle.AMBER);
            searchFeedback.setText("Type a place or address to search (or tap + SAVE CURRENT GPS).");
            return;
        }
        searchFeedback.setTextColor(CyberStyle.CYAN);
        searchFeedback.setText("SEARCHING // " + query.toUpperCase() + "...");

        final boolean hasBias = SectorStore.hasFix(this);
        final double bLat = SectorStore.userLat(this);
        final double bLon = SectorStore.userLon(this);

        new Thread(new Runnable() {
            @Override public void run() {
                final SectorGeoClient.PlaceResult res = SectorGeoClient.searchPlace(query, hasBias, bLat, bLon);
                mainHandler.post(new Runnable() {
                    @Override public void run() {
                        if (res == null) {
                            searchFeedback.setTextColor(CyberStyle.RED);
                            searchFeedback.setText("NO MATCH // Try adding city name (e.g. 'Central Station Burgas')");
                            return;
                        }
                        String label = customLabel.isEmpty()
                                ? (res.name.isEmpty() ? query : res.name)
                                : customLabel;
                        boolean autoTarget = !SectorStore.hasFix(SectorConfigActivity.this)
                                || SectorStore.haversineMeters(SectorStore.userLat(SectorConfigActivity.this),
                                        SectorStore.userLon(SectorConfigActivity.this), res.lat, res.lon) > 75.0;
                        SectorStore.addOrUpdateWaypoint(SectorConfigActivity.this, "",
                                label.toUpperCase(), res.display, res.lat, res.lon, autoTarget);
                        labelInput.setText("");
                        queryInput.setText("");
                        searchFeedback.setTextColor(CyberStyle.GREEN);
                        searchFeedback.setText("ADDED // " + label.toUpperCase());
                        triggerWidgetRefresh();
                        renderUi();
                    }
                });
            }
        }).start();
    }

    private void renderUi() {
        boolean hasPerm = SectorGeoClient.hasLocationPermission(this);
        boolean hasBg = SectorGeoClient.hasBackgroundLocationPermission(this);
        boolean hasFix = SectorStore.hasFix(this);

        if (!hasPerm) {
            gpsStatusText.setText("GPS // PERMISSION REQUIRED");
            gpsStatusText.setTextColor(CyberStyle.MAGENTA);
            gpsDetailText.setText("Tap ENABLE GPS so the map automatically follows your real sector anywhere you go.");
            gpsPermBtn.setText("ENABLE GPS");
            bgPermBtn.setVisibility(View.GONE);
        } else if (!hasFix) {
            gpsStatusText.setText("GPS // WAITING FOR LOCK");
            gpsStatusText.setTextColor(CyberStyle.AMBER);
            gpsDetailText.setText("Permission granted. Waiting for Android's latest GPS/network fix.");
            gpsPermBtn.setText("REFRESH GPS");
            bgPermBtn.setVisibility(hasBg ? View.GONE : View.VISIBLE);
        } else {
            String city = SectorStore.sectorCity(this);
            String area = SectorStore.currentArea(this);
            gpsStatusText.setText("SECTOR // " + (city.isEmpty() ? "LOCKED" : city.toUpperCase()));
            gpsStatusText.setTextColor(CyberStyle.GREEN);
            String coords = String.format(Locale.US, "%.5f, %.5f",
                    SectorStore.userLat(this), SectorStore.userLon(this));
            gpsDetailText.setText((area.isEmpty() ? "" : area + "  •  ") + coords);
            gpsPermBtn.setText("REFRESH NOW");
            bgPermBtn.setVisibility(hasBg ? View.GONE : View.VISIBLE);
        }

        boolean walk = SectorStore.MODE_WALK.equals(SectorStore.travelMode(this));
        driveBtn.setTextColor(walk ? CyberStyle.MUTED : CyberStyle.RED);
        driveBtn.setBackground(panel(walk ? 0xFF0B0F18 : 0xFF1F0C14, walk ? CyberStyle.CONTROL : CyberStyle.RED));
        walkBtn.setTextColor(walk ? CyberStyle.CYAN : CyberStyle.MUTED);
        walkBtn.setBackground(panel(walk ? 0xFF0E1B24 : 0xFF0B0F18, walk ? CyberStyle.CYAN : CyberStyle.CONTROL));

        // Render instant preview from cache
        if (livePreview != null) {
            livePreview.setImageBitmap(SectorMapWidgetProvider.render(
                    this, 920, 480,
                    SectorMapWidgetProvider.loadCachedTiles(this),
                    SectorMapWidgetProvider.loadCachedViewport(this)));
        }

        // Render saved waypoints
        waypointList.removeAllViews();
        List<SectorStore.Waypoint> list = SectorStore.loadWaypoints(this);
        if (list.isEmpty()) {
            TextView empty = text("No saved waypoints yet. Search a place above or tap + SAVE CURRENT GPS.",
                    13, CyberStyle.MUTED, false);
            empty.setPadding(dp(12), dp(12), dp(12), dp(12));
            empty.setBackground(panel(0xFF0A0D16, CyberStyle.CONTROL));
            waypointList.addView(empty);
            return;
        }

        int activeIdx = SectorStore.activeIndex(this, list.size());
        for (int i = 0; i < list.size(); i++) {
            final int idx = i;
            SectorStore.Waypoint w = list.get(i);
            boolean isActive = (i == activeIdx);

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(12), dp(10), dp(10), dp(10));
            card.setBackground(panel(isActive ? 0xFF141B2B : 0xFF0B0F18,
                    isActive ? CyberStyle.CYAN : CyberStyle.CONTROL));
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(-1, -2);
            cLp.bottomMargin = dp(8);
            waypointList.addView(card, cLp);

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            card.addView(info, new LinearLayout.LayoutParams(0, -2, 1f));

            String distStr = hasFix
                    ? ("  •  " + SectorStore.formatDistance(
                        SectorStore.haversineMeters(SectorStore.userLat(this), SectorStore.userLon(this), w.lat, w.lon)))
                    : "";
            TextView name = text((isActive ? "◈ " : "") + w.label.toUpperCase() + distStr, 14,
                    isActive ? CyberStyle.CYAN : CyberStyle.TEXT, true);
            name.setTypeface(CyberStyle.fontChakra(this));
            info.addView(name);

            String sub = w.subtitle.isEmpty()
                    ? String.format(Locale.US, "%.4f, %.4f", w.lat, w.lon)
                    : w.subtitle;
            TextView subV = text(sub, 11, CyberStyle.MUTED, false);
            subV.setMaxLines(2);
            LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(-1, -2);
            sLp.topMargin = dp(2);
            info.addView(subV, sLp);

            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    int cur = SectorStore.activeIndex(SectorConfigActivity.this, list.size());
                    // Tap active waypoint again to clear active target (keeps it pinned on the map)
                    SectorStore.setActiveIndex(SectorConfigActivity.this, cur == idx ? -1 : idx);
                    triggerWidgetRefresh();
                    renderUi();
                }
            });

            Button navBtn = makeBtn("NAV", CyberStyle.CYAN, 0xFF0E1726, CyberStyle.CYAN);
            navBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    SectorStore.setActiveIndex(SectorConfigActivity.this, idx);
                    triggerWidgetRefresh();
                    SectorMapWidgetProvider.launchGoogleMaps(SectorConfigActivity.this);
                }
            });
            LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(dp(56), dp(38));
            nLp.leftMargin = dp(6);
            card.addView(navBtn, nLp);

            Button delBtn = makeBtn("×", CyberStyle.RED, 0xFF1F0C12, CyberStyle.CONTROL);
            delBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    SectorStore.deleteWaypoint(SectorConfigActivity.this, idx);
                    triggerWidgetRefresh();
                    renderUi();
                }
            });
            LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(dp(38), dp(38));
            dLp.leftMargin = dp(6);
            card.addView(delBtn, dLp);
        }
    }

    private void triggerWidgetRefresh() {
        AppWidgetManager mgr = AppWidgetManager.getInstance(this);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(this, SectorMapWidgetProvider.class));
        SectorMapWidgetProvider.updateAll(this, mgr, ids, true);

        // Also update the live preview with fresh tiles + OSRM route
        if (!SectorStore.hasFix(this)) return;
        final double uLat = SectorStore.userLat(this);
        final double uLon = SectorStore.userLon(this);
        final SectorStore.Waypoint wp = SectorStore.activeWaypoint(this);
        final String mode = SectorStore.travelMode(this);
        new Thread(new Runnable() {
            @Override public void run() {
                if (wp != null) {
                    SectorGeoClient.RouteResult rt = SectorGeoClient.fetchRoute(uLat, uLon, wp.lat, wp.lon, mode);
                    if (rt != null) {
                        SectorStore.saveRoute(SectorConfigActivity.this, wp.id, mode,
                                rt.distanceMeters, rt.etaMinutes, rt.polylineJson);
                    }
                }
                final int pw = 920, ph = 480;
                final SectorMapWidgetProvider.Viewport vp =
                        SectorMapWidgetProvider.computeViewport(uLat, uLon, wp, pw - 28, ph - 80);
                final android.graphics.Bitmap tiles =
                        SectorGeoClient.fetchStitchedDarkMap(vp.centerLat, vp.centerLon, vp.zoom, pw - 28, ph - 80);
                final android.graphics.Bitmap preview =
                        SectorMapWidgetProvider.render(SectorConfigActivity.this, pw, ph, tiles, vp);
                mainHandler.post(new Runnable() {
                    @Override public void run() {
                        if (livePreview != null) livePreview.setImageBitmap(preview);
                    }
                });
            }
        }).start();
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_LOCATION || requestCode == REQ_BG_LOCATION) {
            boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            if (granted) {
                refreshState(true);
            } else {
                renderUi();
            }
        }
    }
}
