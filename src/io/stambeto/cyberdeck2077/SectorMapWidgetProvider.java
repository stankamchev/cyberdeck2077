package io.stambeto.cyberdeck2077;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.widget.RemoteViews;
import java.io.File;
import java.io.FileOutputStream;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Adaptive 2x2 -> 4x2 Cyberpunk 2077 tactical sector minimap widget with live GPS, OSRM routes & Google Maps launch. */
public final class SectorMapWidgetProvider extends AppWidgetProvider {
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static final Object CACHE_LOCK = new Object();
    private static final String CACHE_FILE = "sector_map_tiles.png";
    private static final String CACHE_TMP_FILE = "sector_map_tiles.tmp";
    private static volatile Bitmap memCachedTiles = null;
    private static volatile Viewport memCachedViewport = null;

    static final class Viewport {
        final double centerLat;
        final double centerLon;
        final int zoom;

        Viewport(double centerLat, double centerLon, int zoom) {
            this.centerLat = centerLat;
            this.centerLon = centerLon;
            this.zoom = zoom;
        }
    }

    @Override public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        updateAll(ctx, mgr, ids, true, null);
    }

    @Override public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager mgr,
                                                    int appWidgetId, Bundle newOptions) {
        super.onAppWidgetOptionsChanged(ctx, mgr, appWidgetId, newOptions);
        updateAll(ctx, mgr, new int[]{appWidgetId}, true, null);
    }

    @Override public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        String action = intent == null ? null : intent.getAction();
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, SectorMapWidgetProvider.class));

        if (SectorStore.ACTION_CYCLE.equals(action)) {
            List<SectorStore.Waypoint> list = SectorStore.loadWaypoints(ctx);
            if (!list.isEmpty()) {
                SectorStore.cycleActiveWaypoint(ctx);
            }
            updateAll(ctx, mgr, ids, true, goAsync());
        } else if (SectorStore.ACTION_NAVIGATE.equals(action)) {
            launchGoogleMaps(ctx);
        } else if (SectorStore.ACTION_REFRESH.equals(action)
                || "io.stambeto.cyberdeck2077.REFRESH_ALL".equals(action)
                || LocationManager.MODE_CHANGED_ACTION.equals(action)) {
            updateAll(ctx, mgr, ids, true, goAsync());
        }
    }

    static void launchGoogleMaps(Context ctx) {
        SectorStore.Waypoint wp = SectorStore.activeWaypoint(ctx);
        boolean alreadyThere = (wp != null && SectorStore.hasFix(ctx)
                && SectorStore.haversineMeters(SectorStore.userLat(ctx), SectorStore.userLon(ctx), wp.lat, wp.lon)
                    <= SectorStore.arrivalRadiusMeters(ctx));
        if (wp == null || alreadyThere) {
            if (!SectorGeoClient.hasLocationPermission(ctx) || !SectorStore.hasFix(ctx)) {
                Intent cfg = new Intent(ctx, SectorConfigActivity.class);
                cfg.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(cfg);
                return;
            }
            // Open Google Maps cleanly centered on live location (never triggers "You have arrived")
            Uri uri = Uri.parse(String.format(java.util.Locale.US,
                    "geo:%.6f,%.6f?z=16", SectorStore.userLat(ctx), SectorStore.userLon(ctx)));
            Intent map = new Intent(Intent.ACTION_VIEW, uri);
            map.setPackage("com.google.android.apps.maps");
            map.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                ctx.startActivity(map);
            } catch (Exception e) {
                map.setPackage(null);
                try { ctx.startActivity(map); } catch (Exception ignored) { }
            }
            return;
        }

        String modeParam = SectorStore.MODE_WALK.equals(SectorStore.travelMode(ctx)) ? "w" : "d";
        Uri navUri = Uri.parse(String.format(java.util.Locale.US,
                "google.navigation:q=%.6f,%.6f&mode=%s", wp.lat, wp.lon, modeParam));
        Intent nav = new Intent(Intent.ACTION_VIEW, navUri);
        nav.setPackage("com.google.android.apps.maps");
        nav.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            ctx.startActivity(nav);
        } catch (Exception e) {
            Uri fallback = Uri.parse(String.format(java.util.Locale.US,
                    "geo:%.6f,%.6f?q=%.6f,%.6f(%s)",
                    wp.lat, wp.lon, wp.lat, wp.lon, Uri.encode(wp.label)));
            Intent f = new Intent(Intent.ACTION_VIEW, fallback);
            f.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try { ctx.startActivity(f); } catch (Exception ignored) { }
        }
    }

    static void updateAll(final Context ctx, final AppWidgetManager mgr,
                          final int[] ids, boolean fetchNetwork) {
        updateAll(ctx, mgr, ids, fetchNetwork, null);
    }

    static void updateAll(final Context ctx, final AppWidgetManager mgr,
                          final int[] ids, boolean fetchNetwork,
                          final PendingResult pending) {
        if (ids == null || ids.length == 0) {
            if (pending != null) pending.finish();
            return;
        }

        boolean gpsEnabled = SectorGeoClient.isLocationEnabled(ctx);
        Bitmap cached = loadCachedTiles(ctx);
        Viewport cachedVp = loadCachedViewport(ctx);

        // First render immediately from cached map (never blank/empty grid!)
        for (int id : ids) {
            pushWidget(ctx, mgr, id, cached, cachedVp, false);
        }

        // When GPS is OFF, keep the dimmed cached map untouched — do NOT re-fetch or overwrite cache
        if (!fetchNetwork || !gpsEnabled) {
            if (pending != null) pending.finish();
            return;
        }

        final Context appCtx = ctx.getApplicationContext();
        EXEC.execute(new Runnable() {
            @Override public void run() {
                try {
                    refreshDataAndRedraw(appCtx, ids);
                } catch (Exception ignored) {
                } finally {
                    if (pending != null) {
                        try { pending.finish(); } catch (Exception ignored) { }
                    }
                }
            }
        });
    }

    private static void refreshDataAndRedraw(Context ctx, int[] ids) {
        if (!SectorGeoClient.isLocationEnabled(ctx)) {
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            Bitmap cached = loadCachedTiles(ctx);
            Viewport cachedVp = loadCachedViewport(ctx);
            for (int id : ids) {
                pushWidget(ctx, mgr, id, cached, cachedVp, false);
            }
            return;
        }

        // 1. Update GPS fix only when Location is ON and the fix is accurate / real movement
        Location loc = SectorGeoClient.getFreshOrBestLocation(ctx, 3500L);
        if (loc != null) {
            SectorStore.saveFixIfBetter(ctx, loc.getLatitude(), loc.getLongitude(), loc.getAccuracy());
        }

        boolean hasFix = SectorStore.hasFix(ctx);
        double uLat = SectorStore.userLat(ctx);
        double uLon = SectorStore.userLon(ctx);

        // 2. Reverse-geocode current city & street/district
        if (hasFix) {
            String prevCity = SectorStore.sectorCity(ctx);
            SectorGeoClient.ReverseResult rev = SectorGeoClient.reverseGeocode(uLat, uLon);
            if (rev != null) {
                SectorStore.savePlace(ctx, rev.city, rev.area);
                if (CyberStyle.weatherAutoGps(ctx)
                        && rev.city != null && !rev.city.isEmpty()
                        && !rev.city.equalsIgnoreCase(prevCity)) {
                    AppWidgetManager m = AppWidgetManager.getInstance(ctx);
                    WeatherWidgetProvider.updateAll(ctx, m,
                            m.getAppWidgetIds(new ComponentName(ctx, WeatherWidgetProvider.class)), true);
                    ClockCalendarWidgetProvider.updateAll(ctx, m,
                            m.getAppWidgetIds(new ComponentName(ctx, ClockCalendarWidgetProvider.class)));
                }
            }
        }

        // 3. Route to active waypoint if we have both GPS and a waypoint
        SectorStore.Waypoint wp = SectorStore.activeWaypoint(ctx);
        String mode = SectorStore.travelMode(ctx);
        if (hasFix && wp != null) {
            SectorGeoClient.RouteResult rt = SectorGeoClient.fetchRoute(uLat, uLon, wp.lat, wp.lon, mode);
            if (rt != null) {
                SectorStore.saveRoute(ctx, wp.id, mode, rt.distanceMeters, rt.etaMinutes, rt.polylineJson);
            }
        } else if (wp == null) {
            SectorStore.clearRoute(ctx);
        }

        // 4. For each widget instance, fetch crisp aspect-matched tiles and push updated live bitmap
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        for (int id : ids) {
            int[] dim = computeDimensions(mgr, id);
            int mapW = dim[0] - 28;
            int mapH = dim[1] - 96;
            Bitmap tiles = null;
            Viewport usedVp = null;
            boolean liveTiles = false;
            if (hasFix && SectorGeoClient.isLocationEnabled(ctx)) {
                Viewport vp = computeViewport(uLat, uLon, wp, mapW, mapH);
                tiles = SectorGeoClient.fetchStitchedDarkMap(vp.centerLat, vp.centerLon, vp.zoom, mapW, mapH);
                if (tiles != null) {
                    saveCachedTiles(ctx, tiles, vp.centerLat, vp.centerLon, vp.zoom);
                    usedVp = vp;
                    liveTiles = true;
                }
            }
            if (tiles == null) {
                tiles = loadCachedTiles(ctx);
                usedVp = loadCachedViewport(ctx);
                liveTiles = false;
            }
            pushWidget(ctx, mgr, id, tiles, usedVp, liveTiles);
        }
    }

    private static int[] computeDimensions(AppWidgetManager mgr, int widgetId) {
        Bundle opts = mgr.getAppWidgetOptions(widgetId);
        int minW = opts == null ? 0 : opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
        int minH = opts == null ? 0 : opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0);
        if (minW <= 0) minW = 160;
        if (minH <= 0) minH = 160;
        float ratio = Math.max(0.75f, Math.min(2.4f, (float) minW / (float) minH));
        int h = 560;
        int w = Math.round(h * ratio);
        if (w > 1020) {
            w = 1020;
            h = Math.max(420, Math.round(w / ratio));
        }
        return new int[]{w, h};
    }

    static Viewport computeViewport(double uLat, double uLon,
                                    SectorStore.Waypoint wp, int mapW, int mapH) {
        if (wp == null) {
            return new Viewport(uLat, uLon, 14);
        }
        double distM = SectorStore.haversineMeters(uLat, uLon, wp.lat, wp.lon);
        if (distM < 120.0 || distM > 35000.0) {
            return new Viewport(uLat, uLon, 14);
        }
        double midLat = (uLat + wp.lat) * 0.5;
        double midLon = (uLon + wp.lon) * 0.5;
        int chosenZoom = 11;
        for (int z = 15; z >= 10; z--) {
            double dx = Math.abs(SectorGeoClient.lonToWorldPx(uLon, z) - SectorGeoClient.lonToWorldPx(wp.lon, z));
            double dy = Math.abs(SectorGeoClient.latToWorldPx(uLat, z) - SectorGeoClient.latToWorldPx(wp.lat, z));
            if (dx <= mapW * 0.62 && dy <= mapH * 0.54) {
                chosenZoom = z;
                break;
            }
        }
        // Shift center slightly south so both pins sit comfortably above the bottom ETA gradient
        double midPxY = SectorGeoClient.latToWorldPx(midLat, chosenZoom) + mapH * 0.08;
        double shiftedLat = worldPxToLat(midPxY, chosenZoom);
        return new Viewport(shiftedLat, midLon, chosenZoom);
    }

    private static double worldPxToLat(double py, int zoom) {
        double n = Math.PI - (2.0 * Math.PI * py) / (256.0 * (1 << zoom));
        return Math.toDegrees(Math.atan(Math.sinh(n)));
    }

    private static void pushWidget(Context ctx, AppWidgetManager mgr, int widgetId,
                                   Bitmap cachedTiles, Viewport tileVp, boolean isLive) {
        int[] dim = computeDimensions(mgr, widgetId);
        Bitmap rendered = render(ctx, dim[0], dim[1], cachedTiles, tileVp, isLive);

        Intent cfg = new Intent(ctx, SectorConfigActivity.class);
        PendingIntent cfgPi = PendingIntent.getActivity(ctx, 3040, cfg,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent cycle = new Intent(ctx, SectorMapWidgetProvider.class).setAction(SectorStore.ACTION_CYCLE);
        PendingIntent cyclePi = PendingIntent.getBroadcast(ctx, 3041, cycle,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent nav = new Intent(ctx, SectorMapWidgetProvider.class).setAction(SectorStore.ACTION_NAVIGATE);
        PendingIntent navPi = PendingIntent.getBroadcast(ctx, 3042, nav,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_sector);
        rv.setImageViewBitmap(R.id.img_sector, rendered);
        rv.setOnClickPendingIntent(R.id.sector_header_tap, cfgPi);
        rv.setOnClickPendingIntent(R.id.sector_map_tap, navPi);
        rv.setOnClickPendingIntent(R.id.sector_eta_tap, cyclePi);
        rv.setOnClickPendingIntent(R.id.sector_nav_tap, navPi);
        mgr.updateAppWidget(widgetId, rv);
    }

    /** Public helper so SectorConfigActivity can render a live pixel-accurate preview. */
    static Bitmap render(Context ctx, int w, int h, Bitmap rawTiles, Viewport tileVp) {
        boolean live = SectorGeoClient.isLocationEnabled(ctx) && rawTiles != null && !rawTiles.isRecycled();
        return render(ctx, w, h, rawTiles, tileVp, live);
    }

    static Bitmap render(Context ctx, int w, int h, Bitmap rawTiles, Viewport tileVp, boolean isLive) {
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        CyberStyle.drawHudPanel(c, w, h, 8f, 24f, 4.5f);

        boolean wide = w >= 720;
        boolean hasPerm = SectorGeoClient.hasLocationPermission(ctx);
        boolean gpsEnabled = SectorGeoClient.isLocationEnabled(ctx);
        boolean hasFix = SectorStore.hasFix(ctx);
        boolean hasMapBitmap = rawTiles != null && !rawTiles.isRecycled();
        boolean actuallyLive = gpsEnabled && hasFix && isLive && hasMapBitmap;
        double uLat = SectorStore.userLat(ctx);
        double uLon = SectorStore.userLon(ctx);
        String city = SectorStore.sectorCity(ctx);
        String area = SectorStore.currentArea(ctx);
        String mode = SectorStore.travelMode(ctx);
        List<SectorStore.Waypoint> allWps = SectorStore.loadWaypoints(ctx);
        SectorStore.Waypoint activeWp = SectorStore.activeWaypoint(ctx);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        // --- MAP VIEWPORT AREA (starts below unified Weather-style header at y=68) ---
        float mx0 = 18f, my0 = 68f, mx1 = w - 18f, my1 = h - 18f;
        float mw = mx1 - mx0;
        float mh = my1 - my0;

        c.save();
        Path mapClip = CyberStyle.chamferPath(mx0, my0, mx1, my1, 12f);
        c.clipPath(mapClip);

        // Deep Night City map base
        p.setColor(0xFF060B17);
        c.drawRect(mx0, my0, mx1, my1, p);

        Viewport vp = (tileVp != null)
                ? tileVp
                : (hasFix ? computeViewport(uLat, uLon, activeWp, (int) mw, (int) mh) : null);

        if (hasMapBitmap) {
            // Keep cached map visible even while GPS is paused; dim it cleanly when paused
            Paint mapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            mapPaint.setColorFilter(new ColorMatrixColorFilter(kiroshiCyanMatrix()));
            if (!gpsEnabled) {
                mapPaint.setAlpha(135);
            }
            c.drawBitmap(rawTiles, new Rect(0, 0, rawTiles.getWidth(), rawTiles.getHeight()),
                    new RectF(mx0, my0, mx1, my1), mapPaint);
        } else {
            drawCyberRadarFallback(c, mx0, my0, mx1, my1);
        }

        // Subtle tactical grid over map
        Paint gridP = new Paint(Paint.ANTI_ALIAS_FLAG);
        gridP.setColor(gpsEnabled ? 0x1A00E5FF : 0x1000E5FF);
        gridP.setStrokeWidth(1f);
        float step = wide ? 64f : 56f;
        for (float gx = mx0 + step; gx < mx1; gx += step) c.drawLine(gx, my0, gx, my1, gridP);
        for (float gy = my0 + step; gy < my1; gy += step) c.drawLine(mx0, gy, mx1, gy, gridP);

        // Dimming veil over cached map while GPS is paused so map stays visible yet clearly paused
        if (!gpsEnabled && hasMapBitmap) {
            Paint dimP = new Paint();
            dimP.setColor(0x66050812);
            c.drawRect(mx0, my0, mx1, my1, dimP);
        }

        // Soft ambient edge glow + bottom text scrim
        Paint topScrim = new Paint();
        topScrim.setShader(new LinearGradient(0, my0, 0, my0 + 44f, 0xCC060A14, 0x00060A14, Shader.TileMode.CLAMP));
        c.drawRect(mx0, my0, mx1, my0 + 44f, topScrim);

        Paint botScrim = new Paint();
        float scrimH = Math.max(165f, mh * 0.40f);
        botScrim.setShader(new LinearGradient(0, my1 - scrimH, 0, my1, 0x00050812, 0xF2050812, Shader.TileMode.CLAMP));
        c.drawRect(mx0, my1 - scrimH, mx1, my1, botScrim);

        // --- ROUTE POLYLINE, WAYPOINTS & USER PIN ---
        if (hasFix && vp != null) {
            double centerWorldX = SectorGeoClient.lonToWorldPx(vp.centerLon, vp.zoom);
            double centerWorldY = SectorGeoClient.latToWorldPx(vp.centerLat, vp.zoom);
            float mapCenterX = mx0 + mw * 0.5f;
            float mapCenterY = my0 + mh * 0.5f;

            // Draw real OSRM dotted route polyline if matching active waypoint and not already on site
            boolean activeArrived = activeWp != null
                    && SectorStore.haversineMeters(uLat, uLon, activeWp.lat, activeWp.lon)
                        <= SectorStore.arrivalRadiusMeters(ctx);
            if (gpsEnabled && activeWp != null && !activeArrived
                    && activeWp.id.equals(SectorStore.routeWaypointId(ctx))) {
                double[][] poly = SectorStore.loadRoutePolyline(ctx);
                if (poly.length >= 2) {
                    Path routePath = new Path();
                    for (int i = 0; i < poly.length; i++) {
                        float sx = (float) (mapCenterX + (SectorGeoClient.lonToWorldPx(poly[i][1], vp.zoom) - centerWorldX));
                        float sy = (float) (mapCenterY + (SectorGeoClient.latToWorldPx(poly[i][0], vp.zoom) - centerWorldY));
                        if (i == 0) routePath.moveTo(sx, sy);
                        else routePath.lineTo(sx, sy);
                    }
                    Paint glowRoute = new Paint(Paint.ANTI_ALIAS_FLAG);
                    glowRoute.setStyle(Paint.Style.STROKE);
                    glowRoute.setStrokeWidth(9f);
                    glowRoute.setColor(0x4400E5FF);
                    glowRoute.setStrokeCap(Paint.Cap.ROUND);
                    glowRoute.setStrokeJoin(Paint.Join.ROUND);
                    c.drawPath(routePath, glowRoute);

                    Paint dashRoute = new Paint(Paint.ANTI_ALIAS_FLAG);
                    dashRoute.setStyle(Paint.Style.STROKE);
                    dashRoute.setStrokeWidth(4f);
                    dashRoute.setColor(CyberStyle.TEXT);
                    dashRoute.setStrokeCap(Paint.Cap.ROUND);
                    dashRoute.setPathEffect(new DashPathEffect(new float[]{11f, 9f}, 0f));
                    c.drawPath(routePath, dashRoute);
                }
            }

            // Draw saved waypoints visible within viewport
            for (SectorStore.Waypoint wp : allWps) {
                float wx = (float) (mapCenterX + (SectorGeoClient.lonToWorldPx(wp.lon, vp.zoom) - centerWorldX));
                float wy = (float) (mapCenterY + (SectorGeoClient.latToWorldPx(wp.lat, vp.zoom) - centerWorldY));
                if (wx >= mx0 + 18 && wx <= mx1 - 18 && wy >= my0 + 18 && wy <= my1 - 118) {
                    boolean isActive = activeWp != null && wp.id.equals(activeWp.id);
                    drawWaypointMarker(ctx, c, wx, wy, wp.label, isActive, gpsEnabled);
                }
            }

            // Draw user GPS pin (dimmed when GPS is paused)
            float ux = (float) (mapCenterX + (SectorGeoClient.lonToWorldPx(uLon, vp.zoom) - centerWorldX));
            float uy = (float) (mapCenterY + (SectorGeoClient.latToWorldPx(uLat, vp.zoom) - centerWorldY));
            ux = Math.max(mx0 + 36, Math.min(mx1 - 36, ux));
            uy = Math.max(my0 + 36, Math.min(my1 - 126, uy));
            drawUserPin(c, ux, uy, gpsEnabled);
        }

        c.restore();

        // Subtle inner cyan hairline around map frame
        Paint frameP = new Paint(Paint.ANTI_ALIAS_FLAG);
        frameP.setStyle(Paint.Style.STROKE);
        frameP.setStrokeWidth(1.5f);
        frameP.setColor(gpsEnabled ? 0x5500E5FF : 0x336B7488);
        c.drawPath(mapClip, frameP);

        // --- UNIFIED WEATHER-STYLE HEADER BAR ---
        String headerCity = !city.isEmpty() ? city.toUpperCase()
                : (hasFix ? "LOCAL" : (hasPerm && gpsEnabled ? "ACQUIRING" : "GPS OFF"));
        String modeBadge = !gpsEnabled ? "[OFF]" : (SectorStore.MODE_WALK.equals(mode) ? "[WLK]" : "[DRV]");
        CyberStyle.drawWidgetHeader(ctx, c, w,
                "SECTOR // " + headerCity,
                true, CyberStyle.RED,
                true, gpsEnabled ? CyberStyle.CYAN : CyberStyle.RED,
                modeBadge, gpsEnabled ? CyberStyle.CYAN : CyberStyle.RED,
                false);

        // --- BOTTOM TELEMETRY OVERLAY (Rajdhani Bold headlines + larger Rajdhani Medium #A9B4C8 labels) ---
        float botPadX = 32f;
        if (!hasPerm) {
            p.setTypeface(CyberStyle.fontBold(ctx));
            p.setTextSize(wide ? 42f : 34f);
            p.setColor(CyberStyle.RED);
            c.drawText("GPS OFFLINE", botPadX, h - 66f, p);

            p.setTypeface(CyberStyle.fontMedium(ctx));
            p.setTextSize(20f);
            p.setColor(CyberStyle.CYAN);
            c.drawText("TAP HEADER TO ENABLE LOCATION", botPadX, h - 34f, p);
        } else if (!gpsEnabled) {
            p.setTypeface(CyberStyle.fontBold(ctx));
            p.setTextSize(wide ? 40f : 32f);
            p.setColor(CyberStyle.RED);
            c.drawText("GPS PAUSED", botPadX, h - 66f, p);

            p.setTypeface(CyberStyle.fontMedium(ctx));
            p.setTextSize(20f);
            p.setColor(CyberStyle.MUTED);
            String lastHint = !area.isEmpty() ? ("LAST // " + area.toUpperCase()) : "LOCATION SWITCH IS OFF";
            c.drawText(clip(lastHint, p, w * 0.54f), botPadX, h - 34f, p);
        } else if (!hasFix) {
            p.setTypeface(CyberStyle.fontBold(ctx));
            p.setTextSize(wide ? 40f : 32f);
            p.setColor(CyberStyle.RED);
            c.drawText("SCANNING...", botPadX, h - 66f, p);

            p.setTypeface(CyberStyle.fontMedium(ctx));
            p.setTextSize(20f);
            p.setColor(CyberStyle.MUTED);
            c.drawText("AWAITING GPS FIX // TAP HEADER", botPadX, h - 34f, p);
        } else if (activeWp != null) {
            double directM = SectorStore.haversineMeters(uLat, uLon, activeWp.lat, activeWp.lon);
            boolean arrived = directM <= SectorStore.arrivalRadiusMeters(ctx);
            boolean routeFresh = !arrived && activeWp.id.equals(SectorStore.routeWaypointId(ctx))
                    && mode.equals(SectorStore.routeMode(ctx))
                    && SectorStore.routeEtaMinutes(ctx) > 0;
            double distM = arrived ? directM
                    : (routeFresh ? SectorStore.routeDistanceMeters(ctx) : directM);
            int etaMin = arrived ? 0
                    : (routeFresh ? SectorStore.routeEtaMinutes(ctx)
                    : Math.max(1, (int) Math.round(distM / (SectorStore.MODE_WALK.equals(mode) ? 80.0 : 550.0))));

            float leftMax = w * 0.54f - botPadX;
            String wpCount = allWps.size() > 1 ? (" // " + (SectorStore.activeIndex(ctx, allWps.size()) + 1) + "/" + allWps.size()) : "";

            p.setTypeface(CyberStyle.fontBold(ctx));
            p.setTextSize(wide ? 48f : 42f);
            p.setLetterSpacing(0.02f);
            if (arrived) {
                // Already at this saved place (e.g. HOME) -> show clean Free-Roam status without noisy drift meters
                p.setColor(CyberStyle.TEXT);
                p.setTextSize(wide ? 38f : 32f);
                c.drawText(clip(activeWp.label.toUpperCase(), p, leftMax), botPadX, h - 66f, p);

                p.setTypeface(CyberStyle.fontMedium(ctx));
                p.setTextSize(20f);
                p.setColor(CyberStyle.CYAN);
                c.drawText(clip("ON SITE // GPS LOCKED", p, leftMax), botPadX, h - 34f, p);
            } else {
                p.setColor(CyberStyle.TEXT);
                c.drawText(SectorStore.formatEta(etaMin), botPadX, h - 82f, p);

                p.setTypeface(CyberStyle.fontSemiBold(ctx));
                p.setTextSize(wide ? 22f : 19f);
                p.setLetterSpacing(0.05f);
                p.setColor(CyberStyle.TEXT);
                c.drawText(clip("TO " + activeWp.label.toUpperCase(), p, leftMax), botPadX, h - 54f, p);

                String modeWord = SectorStore.MODE_WALK.equals(mode) ? "WALK" : "DRIVE";
                p.setTypeface(CyberStyle.fontMedium(ctx));
                p.setTextSize(19f);
                p.setColor(CyberStyle.CYAN);
                c.drawText(clip(modeWord + " // " + SectorStore.formatDistance(distM) + wpCount, p, leftMax),
                        botPadX, h - 29f, p);
            }
        } else {
            // Live GPS lock, Free-Roam mode
            String spot = !area.isEmpty() ? area.toUpperCase() : "SECTOR ONLINE";
            p.setTypeface(CyberStyle.fontBold(ctx));
            p.setTextSize(wide ? 36f : 28f);
            p.setColor(CyberStyle.TEXT);
            c.drawText(clip(spot, p, w * 0.56f), botPadX, h - 66f, p);

            p.setTypeface(CyberStyle.fontMedium(ctx));
            p.setTextSize(20f);
            p.setColor(actuallyLive ? CyberStyle.CYAN : CyberStyle.MUTED);
            String hint = !actuallyLive
                    ? "RELOADING LIVE MAP..."
                    : (allWps.isEmpty()
                        ? "GPS LOCKED // TAP HEADER FOR PLACES"
                        : "GPS LOCKED // " + allWps.size() + (allWps.size() == 1 ? " PLACE PINNED" : " PLACES PINNED"));
            c.drawText(clip(hint, p, w * 0.54f), botPadX, h - 34f, p);
        }

        // Bottom-right navigation badge + crosshair icon ("LIVE MAP" ONLY when actually live!)
        boolean showNav = gpsEnabled && activeWp != null && (!hasFix
                || SectorStore.haversineMeters(uLat, uLon, activeWp.lat, activeWp.lon)
                    > SectorStore.arrivalRadiusMeters(ctx));
        drawNavBadge(ctx, c, w - 30f, h - 34f, wide, showNav, actuallyLive, gpsEnabled);

        return out;
    }

    private static ColorMatrix kiroshiCyanMatrix() {
        // Maps Esri World Dark Gray Base (water ~30, land ~70, roads ~85..105)
        // into deep OLED obsidian water, midnight cyber-navy land, and glowing #00E5FF roads
        return new ColorMatrix(new float[]{
            0.06f, 0.06f, 0.06f, 0f, -6f,
            0.88f, 0.88f, 0.88f, 0f, -142f,
            1.12f, 1.12f, 1.12f, 0f, -156f,
            0f,    0f,    0f,    1f, 0f
        });
    }

    private static void drawCyberRadarFallback(Canvas c, float x0, float y0, float x1, float y1) {
        float cx = (x0 + x1) * 0.5f;
        float cy = (y0 + y1) * 0.46f;
        float maxR = Math.min(x1 - x0, y1 - y0) * 0.44f;

        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setShader(new RadialGradient(cx, cy, maxR, 0x3300E5FF, 0x00060B17, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, maxR, glow);

        Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        ring.setStyle(Paint.Style.STROKE);
        ring.setColor(0x4400E5FF);
        ring.setStrokeWidth(2f);
        c.drawCircle(cx, cy, maxR * 0.35f, ring);
        c.drawCircle(cx, cy, maxR * 0.68f, ring);
        c.drawCircle(cx, cy, maxR, ring);
        c.drawLine(cx - maxR, cy, cx + maxR, cy, ring);
        c.drawLine(cx, cy - maxR, cx, cy + maxR, ring);
    }

    private static void drawUserPin(Canvas c, float x, float y, boolean active) {
        int alphaGlow = active ? 0x77 : 0x33;
        int alphaRing1 = active ? 0x55 : 0x26;
        int alphaRing2 = active ? 0x99 : 0x44;
        int pinCol = active ? CyberStyle.RED : 0x99FF2D55;

        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setShader(new RadialGradient(x, y, 56f, (alphaGlow << 24) | 0xFF2D55, 0x00FF2D55, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, 56f, glow);

        Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(2f);
        ring.setColor((alphaRing1 << 24) | 0xFF2D55);
        c.drawCircle(x, y, 40f, ring);
        ring.setColor((alphaRing2 << 24) | 0xFF2D55);
        c.drawCircle(x, y, 24f, ring);

        // Glowing neon-crimson pin teardrop centered above (x, y)
        Paint pin = new Paint(Paint.ANTI_ALIAS_FLAG);
        pin.setColor(pinCol);
        Path drop = new Path();
        drop.moveTo(x, y);
        drop.cubicTo(x - 16f, y - 14f, x - 18f, y - 34f, x, y - 36f);
        drop.cubicTo(x + 18f, y - 34f, x + 16f, y - 14f, x, y);
        drop.close();
        c.drawPath(drop, pin);

        pin.setColor(active ? 0xFFEBF4FA : 0x99A9B4C8);
        c.drawCircle(x, y - 22f, 6.5f, pin);
    }

    private static void drawWaypointMarker(Context ctx, Canvas c, float x, float y,
                                           String label, boolean active, boolean gpsEnabled) {
        int col = !gpsEnabled ? CyberStyle.OFF_UI : (active ? CyberStyle.MAGENTA : CyberStyle.CYAN);
        if (active && gpsEnabled) {
            Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
            halo.setShader(new RadialGradient(x, y, 30f, 0x66FF3EA5, 0x00FF3EA5, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, 30f, halo);
        }
        Path diamond = new Path();
        float r = active ? 10f : 7f;
        diamond.moveTo(x, y - r);
        diamond.lineTo(x + r, y);
        diamond.lineTo(x, y + r);
        diamond.lineTo(x - r, y);
        diamond.close();

        Paint dp = new Paint(Paint.ANTI_ALIAS_FLAG);
        dp.setColor(col);
        c.drawPath(diamond, dp);
        dp.setColor(0xFF070A12);
        c.drawCircle(x, y, active ? 3.5f : 2.5f, dp);

        // Micro HUD callout plate (Rajdhani SemiBold, larger & clearer)
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(CyberStyle.fontSemiBold(ctx));
        tp.setTextSize(17f);
        tp.setLetterSpacing(0.06f);
        String text = clip(label.toUpperCase(), tp, 150f);
        float tw = tp.measureText(text);
        float lx = x + r + 6f;
        float ly = y - 13f;
        if (lx + tw + 16f > c.getWidth() - 24f) {
            lx = x - r - tw - 20f;
        }
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(0xCC060A14);
        c.drawRoundRect(lx, ly, lx + tw + 14f, ly + 25f, 4f, 4f, bg);
        bg.setStyle(Paint.Style.STROKE);
        bg.setStrokeWidth(1.3f);
        bg.setColor(col);
        c.drawRoundRect(lx, ly, lx + tw + 14f, ly + 25f, 4f, 4f, bg);

        tp.setColor(!gpsEnabled ? CyberStyle.MUTED : (active ? CyberStyle.TEXT : CyberStyle.CYAN));
        c.drawText(text, lx + 7f, ly + 18f, tp);
    }

    private static void drawNavBadge(Context ctx, Canvas c, float rightX, float baselineY,
                                     boolean wide, boolean hasWaypoint, boolean actuallyLive, boolean gpsEnabled) {
        // Crosshair target icon on far right
        float cx = rightX - 14f;
        float cy = baselineY - 6f;
        Paint ic = new Paint(Paint.ANTI_ALIAS_FLAG);
        ic.setStyle(Paint.Style.STROKE);
        ic.setStrokeWidth(2f);
        ic.setColor(actuallyLive ? CyberStyle.CYAN : CyberStyle.OFF_UI);
        c.drawCircle(cx, cy, 11f, ic);
        c.drawLine(cx - 16f, cy, cx - 7f, cy, ic);
        c.drawLine(cx + 7f, cy, cx + 16f, cy, ic);
        c.drawLine(cx, cy - 16f, cx, cy - 7f, ic);
        c.drawLine(cx, cy + 7f, cx, cy + 16f, ic);
        ic.setStyle(Paint.Style.FILL);
        ic.setColor(actuallyLive ? CyberStyle.RED : CyberStyle.OFF_UI);
        c.drawCircle(cx, cy, 3f, ic);

        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(CyberStyle.fontMedium(ctx));
        tp.setTextSize(wide ? 19f : 17f);
        tp.setLetterSpacing(0.06f);
        tp.setTextAlign(Paint.Align.RIGHT);
        tp.setColor(actuallyLive ? CyberStyle.TEXT : CyberStyle.MUTED);
        String label;
        if (actuallyLive) {
            label = hasWaypoint
                    ? (wide ? "LIVE MAP // TAP TO NAVIGATE" : "TAP TO NAVIGATE")
                    : (wide ? "LIVE MAP // OPEN MAPS" : "OPEN MAPS");
        } else if (!gpsEnabled) {
            label = wide ? "CACHED MAP // OPEN MAPS" : "OPEN MAPS";
        } else {
            label = wide ? "SYNCING // OPEN MAPS" : "OPEN MAPS";
        }
        c.drawText(label, cx - 22f, baselineY, tp);
    }

    /** Atomic write (tmp -> rename) + in-memory mirror so concurrent refreshes can never read a truncated PNG. */
    private static void saveCachedTiles(Context ctx, Bitmap bmp, double lat, double lon, int zoom) {
        if (bmp == null || bmp.isRecycled()) return;
        synchronized (CACHE_LOCK) {
            File tmp = new File(ctx.getFilesDir(), CACHE_TMP_FILE);
            File target = new File(ctx.getFilesDir(), CACHE_FILE);
            FileOutputStream fos = null;
            try {
                fos = new FileOutputStream(tmp);
                boolean ok = bmp.compress(Bitmap.CompressFormat.PNG, 90, fos);
                fos.flush();
                fos.close();
                fos = null;
                if (ok && tmp.length() > 0) {
                    if (target.exists()) target.delete();
                    tmp.renameTo(target);
                    try {
                        memCachedTiles = bmp.copy(Bitmap.Config.ARGB_8888, false);
                    } catch (Exception ignored) {
                        memCachedTiles = null;
                    }
                    memCachedViewport = new Viewport(lat, lon, zoom);
                    SectorStore.prefs(ctx).edit()
                            .putLong("cacheLat", Double.doubleToRawLongBits(lat))
                            .putLong("cacheLon", Double.doubleToRawLongBits(lon))
                            .putInt("cacheZoom", zoom)
                            .commit();
                }
            } catch (Exception ignored) {
            } finally {
                try { if (fos != null) fos.close(); } catch (Exception ignored) { }
            }
        }
    }

    static Viewport loadCachedViewport(Context ctx) {
        synchronized (CACHE_LOCK) {
            if (memCachedViewport != null) return memCachedViewport;
            int z = SectorStore.prefs(ctx).getInt("cacheZoom", -1);
            if (z < 0) return null;
            double lat = Double.longBitsToDouble(SectorStore.prefs(ctx).getLong("cacheLat", 0L));
            double lon = Double.longBitsToDouble(SectorStore.prefs(ctx).getLong("cacheLon", 0L));
            memCachedViewport = new Viewport(lat, lon, z);
            return memCachedViewport;
        }
    }

    static Bitmap loadCachedTiles(Context ctx) {
        synchronized (CACHE_LOCK) {
            if (memCachedTiles != null && !memCachedTiles.isRecycled()) {
                return memCachedTiles;
            }
            try {
                File f = new File(ctx.getFilesDir(), CACHE_FILE);
                if (!f.exists() || f.length() == 0) return null;
                Bitmap decoded = BitmapFactory.decodeFile(f.getAbsolutePath());
                if (decoded != null) {
                    memCachedTiles = decoded;
                }
                return decoded;
            } catch (Exception e) {
                return null;
            }
        }
    }

    private static String clip(String value, Paint p, float maxWidth) {
        String s = value == null ? "" : value;
        if (p.measureText(s) <= maxWidth) return s;
        while (s.length() > 1 && p.measureText(s + "…") > maxWidth) {
            s = s.substring(0, s.length() - 1);
        }
        return s + "…";
    }
}
