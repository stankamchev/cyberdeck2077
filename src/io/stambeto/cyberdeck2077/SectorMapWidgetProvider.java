package io.stambeto.cyberdeck2077;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BlurMaskFilter;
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
import android.os.Handler;
import android.os.Looper;
import android.widget.RemoteViews;
import java.io.File;
import java.io.FileOutputStream;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/** Adaptive 2x2 -> 4x2 Cyberpunk 2077 tactical sector minimap widget with live GPS, OSRM routes & Google Maps launch. */
public final class SectorMapWidgetProvider extends AppWidgetProvider {
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final long GO_ASYNC_TIMEOUT_MS = 7500L;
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
        updateAll(ctx, mgr, ids, true, goAsync());
    }

    @Override public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager mgr,
                                                    int appWidgetId, Bundle newOptions) {
        super.onAppWidgetOptionsChanged(ctx, mgr, appWidgetId, newOptions);
        updateAll(ctx, mgr, new int[]{appWidgetId}, true, goAsync());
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
        final AtomicBoolean finished = new AtomicBoolean(false);
        final Runnable finishOnce = new Runnable() {
            @Override public void run() {
                if (pending != null && finished.compareAndSet(false, true)) {
                    try { pending.finish(); } catch (Exception ignored) { }
                }
            }
        };
        if (pending != null) {
            MAIN.postDelayed(finishOnce, GO_ASYNC_TIMEOUT_MS);
        }

        EXEC.execute(new Runnable() {
            @Override public void run() {
                try {
                    refreshDataAndRedraw(appCtx, ids);
                } catch (Exception ignored) {
                } finally {
                    MAIN.removeCallbacks(finishOnce);
                    finishOnce.run();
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
            int[] dim = computeDimensions(ctx, mgr, id);
            int mapW = Math.max(120, dim[0] - 44);
            int mapH = Math.max(120, dim[1] - 118);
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

    private static int[] computeDimensions(Context ctx, AppWidgetManager mgr, int widgetId) {
        float[] dp = CyberStyle.resolveWidgetDp(ctx, mgr.getAppWidgetOptions(widgetId), 350f, 240f);
        float ratio = Math.max(0.75f, Math.min(2.4f, dp[0] / Math.max(80f, dp[1])));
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
        int[] dim = computeDimensions(ctx, mgr, widgetId);
        Bitmap rendered = render(ctx, dim[0], dim[1], cachedTiles, tileVp, isLive);

        Intent cfg = new Intent(ctx, SectorConfigActivity.class);
        PendingIntent cfgPi = PendingIntent.getActivity(ctx, 3040, cfg,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent cycle = new Intent(ctx, SectorMapWidgetProvider.class).setAction(SectorStore.ACTION_CYCLE);
        PendingIntent cyclePi = PendingIntent.getBroadcast(ctx, 3041, cycle,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent nav = new Intent(ctx, SectorNavLaunchActivity.class)
                .setAction(SectorStore.ACTION_NAVIGATE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        PendingIntent navPi = PendingIntent.getActivity(ctx, 3042, nav,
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
        CyberStyle.drawHudPanelMk2(c, w, h, 5.5f, 22f);

        boolean wide = w >= 680;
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

        // --- MK.II HEADER BAR ([NAV // TACTICAL_RADAR] + SECTOR // CITY + stripes + [WLK]/[DRV]/[OFF]) ---
        String headerCity = !city.isEmpty() ? city.toUpperCase()
                : (hasFix ? "LOCAL" : (hasPerm && gpsEnabled ? "ACQUIRING" : "GPS OFF"));
        String modeBadge = !gpsEnabled ? "[OFF]" : (SectorStore.MODE_WALK.equals(mode) ? "[WLK]" : "[DRV]");
        drawMk2SectorHeader(ctx, c, w, wide, "SECTOR // " + headerCity, modeBadge, gpsEnabled);

        // --- INNER CHAMFERED MAP VIEWPORT ---
        float mx0 = 22f, my0 = 84f, mx1 = w - 22f, my1 = h - 34f;
        float mw = mx1 - mx0;
        float mh = my1 - my0;
        float dockH = wide ? 98f : 92f;

        c.save();
        Path mapClip = CyberStyle.chamferPath(mx0, my0, mx1, my1, 12f);
        c.clipPath(mapClip);

        // Deep Night City obsidian base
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
                mapPaint.setAlpha(142);
            }
            c.drawBitmap(rawTiles, new Rect(0, 0, rawTiles.getWidth(), rawTiles.getHeight()),
                    new RectF(mx0, my0, mx1, my1), mapPaint);
        } else {
            drawCyberRadarFallback(c, mx0, my0, mx1, my1 - dockH);
        }

        // Subtle tactical grid + crosshair intersection ticks over map
        Paint gridP = new Paint(Paint.ANTI_ALIAS_FLAG);
        gridP.setColor(gpsEnabled ? 0x185EF6FF : 0x105EF6FF);
        gridP.setStrokeWidth(1f);
        float step = wide ? 64f : 54f;
        for (float gx = mx0 + step; gx < mx1; gx += step) c.drawLine(gx, my0, gx, my1, gridP);
        for (float gy = my0 + step; gy < my1; gy += step) c.drawLine(mx0, gy, mx1, gy, gridP);

        Paint tickP = new Paint(Paint.ANTI_ALIAS_FLAG);
        tickP.setColor(gpsEnabled ? 0x445EF6FF : 0x265EF6FF);
        tickP.setStrokeWidth(1.3f);
        int colIdx = 0;
        for (float gx = mx0 + step; gx < mx1 - 12f; gx += step) {
            colIdx++;
            int rowIdx = 0;
            for (float gy = my0 + step; gy < my1 - dockH - 16f; gy += step) {
                rowIdx++;
                if ((colIdx + rowIdx) % 2 == 0) {
                    c.drawLine(gx - 6f, gy, gx + 6f, gy, tickP);
                    c.drawLine(gx, gy - 6f, gx, gy + 6f, tickP);
                }
            }
        }

        // Subtle tactical radar reticle overlay + side telemetry elevation scales
        drawTacticalMapReticle(ctx, c, mx0, my0, mx1, my1 - dockH - 8f, wide, gpsEnabled, actuallyLive, hasFix);

        // Dimming veil over cached map while GPS is paused so map stays visible yet clearly paused
        if (!gpsEnabled && hasMapBitmap) {
            Paint dimP = new Paint();
            dimP.setColor(0x5A050812);
            c.drawRect(mx0, my0, mx1, my1, dimP);
        }

        // Soft ambient top/bottom edge scrims
        Paint topScrim = new Paint();
        topScrim.setShader(new LinearGradient(0, my0, 0, my0 + 42f, 0xC8050A14, 0x00050A14, Shader.TileMode.CLAMP));
        c.drawRect(mx0, my0, mx1, my0 + 42f, topScrim);

        Paint botScrim = new Paint();
        float scrimH = Math.max(dockH + 64f, mh * 0.42f);
        botScrim.setShader(new LinearGradient(0, my1 - scrimH, 0, my1, 0x00050812, 0xEC050812, Shader.TileMode.CLAMP));
        c.drawRect(mx0, my1 - scrimH, mx1, my1, botScrim);

        // --- ROUTE POLYLINE, WAYPOINTS & USER PIN ---
        if (hasFix && vp != null) {
            double centerWorldX = SectorGeoClient.lonToWorldPx(vp.centerLon, vp.zoom);
            double centerWorldY = SectorGeoClient.latToWorldPx(vp.centerLat, vp.zoom);
            float mapCenterX = mx0 + mw * 0.5f;
            float mapCenterY = my0 + mh * 0.5f;

            // Draw real OSRM glowing dotted route polyline if matching active waypoint and not already on site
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
                    CyberStyle.drawGlowPath(c, routePath, CyberStyle.CYAN, 3.6f, 8f, 155);

                    Paint dashRoute = new Paint(Paint.ANTI_ALIAS_FLAG);
                    dashRoute.setStyle(Paint.Style.STROKE);
                    dashRoute.setStrokeWidth(3.6f);
                    dashRoute.setColor(0xFFF0FCFF);
                    dashRoute.setStrokeCap(Paint.Cap.ROUND);
                    dashRoute.setPathEffect(new DashPathEffect(new float[]{11f, 9f}, 0f));
                    c.drawPath(routePath, dashRoute);
                }
            }

            // Draw saved waypoints visible within viewport (above bottom dock)
            for (SectorStore.Waypoint wp : allWps) {
                float wx = (float) (mapCenterX + (SectorGeoClient.lonToWorldPx(wp.lon, vp.zoom) - centerWorldX));
                float wy = (float) (mapCenterY + (SectorGeoClient.latToWorldPx(wp.lat, vp.zoom) - centerWorldY));
                if (wx >= mx0 + 18f && wx <= mx1 - 18f && wy >= my0 + 18f && wy <= my1 - dockH - 22f) {
                    boolean isActive = activeWp != null && wp.id.equals(activeWp.id);
                    drawWaypointMarker(ctx, c, wx, wy, wp.label, isActive, gpsEnabled);
                }
            }

            // Draw user GPS pin (dimmed when GPS is paused)
            float ux = (float) (mapCenterX + (SectorGeoClient.lonToWorldPx(uLon, vp.zoom) - centerWorldX));
            float uy = (float) (mapCenterY + (SectorGeoClient.latToWorldPx(uLat, vp.zoom) - centerWorldY));
            ux = Math.max(mx0 + 36f, Math.min(mx1 - 36f, ux));
            uy = Math.max(my0 + 40f, Math.min(my1 - dockH - 26f, uy));
            drawUserPin(c, ux, uy, gpsEnabled);
        }

        // --- BOTTOM FROSTED OBSIDIAN COMMAND DOCK (inside viewport, aligned with bottom tap row) ---
        float dx0 = mx0 + 10f;
        float dy1 = my1 - 8f;
        float dy0 = dy1 - dockH;
        float dx1 = mx1 - 10f;

        Path dockPath = CyberStyle.chamferPath(dx0, dy0, dx1, dy1, 8f);
        Paint dockBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        dockBg.setShader(new LinearGradient(dx0, dy0, dx0, dy1, 0xDF091424, 0xEE050A14, Shader.TileMode.CLAMP));
        c.drawPath(dockPath, dockBg);

        Paint dockSt = new Paint(Paint.ANTI_ALIAS_FLAG);
        dockSt.setStyle(Paint.Style.STROKE);
        dockSt.setStrokeWidth(1.5f);
        dockSt.setColor(gpsEnabled ? 0x665EF6FF : 0x444E6888);
        c.drawPath(dockPath, dockSt);

        // Glowing top accent seam on dock
        Paint topSeam = new Paint(Paint.ANTI_ALIAS_FLAG);
        topSeam.setShader(new LinearGradient(dx0 + 20f, dy0, dx1 - 20f, dy0,
                new int[]{0x005EF6FF, gpsEnabled ? 0xAA5EF6FF : 0x77EC6458, 0x005EF6FF},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        topSeam.setStrokeWidth(2f);
        c.drawLine(dx0 + 14f, dy0 + 1f, dx1 - 14f, dy0 + 1f, topSeam);

        // Bottom-right MK.II glowing action button ("OPEN MAPS" / "NAVIGATE" + targeting crosshair)
        boolean showNav = gpsEnabled && activeWp != null && (!hasFix
                || SectorStore.haversineMeters(uLat, uLon, activeWp.lat, activeWp.lon)
                    > SectorStore.arrivalRadiusMeters(ctx));
        float btnW = wide ? 196f : Math.min(156f, (dx1 - dx0) * 0.42f);
        float btnH = wide ? 56f : 50f;
        float btnX1 = dx1 - 12f;
        float btnX0 = btnX1 - btnW;
        float btnY0 = dy0 + (dockH - btnH) * 0.5f;
        float btnY1 = btnY0 + btnH;
        drawNavActionButton(ctx, c, btnX0, btnY0, btnX1, btnY1, wide, showNav, actuallyLive, gpsEnabled);

        // Bottom-left glowing ETA / GPS status + waypoint pill
        float leftX = dx0 + 16f;
        float leftMax = Math.max(110f, btnX0 - leftX - 14f);
        float heroY = dy0 + dockH * 0.50f;
        float subY = dy0 + dockH * 0.80f;

        if (!hasPerm) {
            p.setTypeface(CyberStyle.fontBold(ctx));
            p.setTextSize(wide ? 36f : 27f);
            p.setLetterSpacing(0.04f);
            CyberStyle.drawNeonText(c, clip("GPS OFFLINE", p, leftMax), leftX, heroY, p,
                    0xFFFFD6DF, CyberStyle.RED, 8f, 2.5f, 120, 180);

            p.setTypeface(CyberStyle.fontMedium(ctx));
            p.setTextSize(wide ? 18f : 15f);
            p.setLetterSpacing(0.06f);
            CyberStyle.drawNeonText(c, clip("TAP HEADER TO ENABLE LOCATION", p, leftMax), leftX, subY, p,
                    0xFFC8F6FF, CyberStyle.CYAN, 4f, 1.5f, 70, 110);
        } else if (!gpsEnabled) {
            // Iconic Picture 11 pause bars + glowing crimson GPS PAUSED
            float barH = wide ? 26f : 20f;
            float barW = wide ? 7f : 5.5f;
            float barTop = heroY - barH + 2f;
            Paint pauseGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
            pauseGlow.setColor(0x88EC6458);
            pauseGlow.setMaskFilter(new BlurMaskFilter(7f, BlurMaskFilter.Blur.NORMAL));
            c.drawRoundRect(leftX, barTop, leftX + barW, barTop + barH, 2f, 2f, pauseGlow);
            c.drawRoundRect(leftX + barW + 5f, barTop, leftX + barW * 2f + 5f, barTop + barH, 2f, 2f, pauseGlow);
            Paint pauseCore = new Paint(Paint.ANTI_ALIAS_FLAG);
            pauseCore.setColor(0xFFFF4B6E);
            c.drawRoundRect(leftX, barTop, leftX + barW, barTop + barH, 2f, 2f, pauseCore);
            c.drawRoundRect(leftX + barW + 5f, barTop, leftX + barW * 2f + 5f, barTop + barH, 2f, 2f, pauseCore);

            float textX = leftX + barW * 2f + 15f;
            p.setTypeface(CyberStyle.fontBold(ctx));
            p.setTextSize(wide ? 36f : 26f);
            p.setLetterSpacing(0.04f);
            String pauseTxt = clip("GPS PAUSED", p, leftMax - (textX - leftX));
            CyberStyle.drawNeonText(c, pauseTxt, textX, heroY, p,
                    0xFFFF5C7D, CyberStyle.RED, 9f, 2.8f, 130, 185);

            String lastHint = !area.isEmpty() ? ("LAST // " + area.toUpperCase()) : "LOCATION SWITCH IS OFF";
            p.setTypeface(CyberStyle.fontMedium(ctx));
            p.setTextSize(wide ? 18f : 15f);
            p.setLetterSpacing(0.06f);
            p.setColor(CyberStyle.MUTED);
            c.drawText(clip(lastHint, p, leftMax), leftX, subY, p);
        } else if (!hasFix) {
            p.setTypeface(CyberStyle.fontBold(ctx));
            p.setTextSize(wide ? 36f : 27f);
            p.setLetterSpacing(0.04f);
            CyberStyle.drawNeonText(c, clip("SCANNING...", p, leftMax), leftX, heroY, p,
                    0xFFFFD6DF, CyberStyle.RED, 8f, 2.5f, 120, 175);

            p.setTypeface(CyberStyle.fontMedium(ctx));
            p.setTextSize(wide ? 18f : 15f);
            p.setLetterSpacing(0.06f);
            p.setColor(CyberStyle.MUTED);
            c.drawText(clip("AWAITING GPS FIX // TAP HEADER", p, leftMax), leftX, subY, p);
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

            String wpCount = allWps.size() > 1 ? (" " + (SectorStore.activeIndex(ctx, allWps.size()) + 1) + "/" + allWps.size()) : "";
            String wpTag = activeWp.label.toUpperCase();

            if (arrived) {
                p.setTypeface(CyberStyle.fontBold(ctx));
                p.setTextSize(wide ? 38f : 29f);
                p.setLetterSpacing(0.04f);
                String onSiteTxt = "ON SITE";
                CyberStyle.drawNeonText(c, onSiteTxt, leftX, heroY, p,
                        0xFFDDFCFF, CyberStyle.CYAN, 9f, 2.8f, 130, 185);
                float afterHero = leftX + p.measureText(onSiteTxt) + 12f;
                if (btnX0 - afterHero - 14f >= 68f) {
                    drawWaypointPill(ctx, c, afterHero, heroY - (wide ? 26f : 22f),
                            btnX0 - afterHero - 14f, wide ? 30f : 26f, wpTag, CyberStyle.CYAN);
                }

                p.setTypeface(CyberStyle.fontMedium(ctx));
                p.setTextSize(wide ? 18f : 15f);
                p.setLetterSpacing(0.06f);
                String sub = (btnX0 - afterHero - 14f >= 68f)
                        ? ("GPS LOCKED" + (wpCount.isEmpty() ? "" : (" //" + wpCount)))
                        : (wpTag + " // GPS LOCKED");
                CyberStyle.drawNeonText(c, clip(sub, p, leftMax), leftX, subY, p,
                        0xFFA8F0FF, CyberStyle.CYAN, 4f, 1.5f, 70, 110);
            } else {
                String etaTxt = SectorStore.formatEta(etaMin);
                p.setTypeface(CyberStyle.fontBold(ctx));
                p.setTextSize(wide ? 42f : 32f);
                p.setLetterSpacing(0.02f);
                CyberStyle.drawNeonText(c, etaTxt, leftX, heroY + 2f, p,
                        0xFFF4FCFF, CyberStyle.CYAN, 9f, 3f, 130, 185);

                float afterEta = leftX + p.measureText(etaTxt) + 12f;
                float pillAvail = btnX0 - afterEta - 14f;
                if (pillAvail >= 76f) {
                    drawWaypointPill(ctx, c, afterEta, heroY - (wide ? 26f : 22f),
                            pillAvail, wide ? 30f : 26f, "TO " + wpTag, CyberStyle.MAGENTA);
                }

                String modeWord = SectorStore.MODE_WALK.equals(mode) ? "WALK" : "DRIVE";
                String subLine = (pillAvail >= 76f)
                        ? (modeWord + " // " + SectorStore.formatDistance(distM) + (wpCount.isEmpty() ? "" : (" //" + wpCount)))
                        : (wpTag + " // " + SectorStore.formatDistance(distM));
                p.setTypeface(CyberStyle.fontMedium(ctx));
                p.setTextSize(wide ? 18f : 15f);
                p.setLetterSpacing(0.06f);
                CyberStyle.drawNeonText(c, clip(subLine, p, leftMax), leftX, subY, p,
                        0xFFA8F0FF, CyberStyle.CYAN, 4f, 1.5f, 70, 110);
            }
        } else {
            // Live GPS lock, Free-Roam mode
            String spot = !area.isEmpty() ? area.toUpperCase() : "SECTOR ONLINE";
            p.setTypeface(CyberStyle.fontBold(ctx));
            p.setTextSize(wide ? 32f : 24f);
            p.setLetterSpacing(0.04f);
            CyberStyle.drawNeonText(c, clip(spot, p, leftMax), leftX, heroY, p,
                    0xFFF0FAFF, CyberStyle.CYAN, 8f, 2.5f, 115, 170);

            p.setTypeface(CyberStyle.fontMedium(ctx));
            p.setTextSize(wide ? 18f : 15f);
            p.setLetterSpacing(0.06f);
            String hint = !actuallyLive
                    ? "RELOADING LIVE MAP..."
                    : (allWps.isEmpty()
                        ? "GPS LOCKED // TAP HEADER FOR PLACES"
                        : "GPS LOCKED // " + allWps.size() + (allWps.size() == 1 ? " PLACE PINNED" : " PLACES PINNED"));
            if (actuallyLive) {
                CyberStyle.drawNeonText(c, clip(hint, p, leftMax), leftX, subY, p,
                        0xFFA8F0FF, CyberStyle.CYAN, 4f, 1.5f, 70, 110);
            } else {
                p.setColor(CyberStyle.MUTED);
                c.drawText(clip(hint, p, leftMax), leftX, subY, p);
            }
        }

        c.restore();

        // Inner chamfered map border + glowing cyan corner targeting brackets
        Paint frameP = new Paint(Paint.ANTI_ALIAS_FLAG);
        frameP.setStyle(Paint.Style.STROKE);
        frameP.setStrokeWidth(1.6f);
        frameP.setColor(gpsEnabled ? 0x665EF6FF : 0x446B7488);
        c.drawPath(mapClip, frameP);
        drawViewportCornerBrackets(c, mx0, my0, mx1, my1, 12f, gpsEnabled ? CyberStyle.CYAN : 0xFF6B859E);

        // --- MK.II BOTTOM MICRO-TELEMETRY FOOTER ---
        drawMk2SectorFooter(ctx, c, w, h, wide, headerCity, showNav, actuallyLive, gpsEnabled);

        return out;
    }

    private static void drawMk2SectorHeader(Context ctx, Canvas c, float w, boolean wide,
                                            String title, String modeBadge, boolean gpsEnabled) {
        // Scale proportionally to w/1000 so physical size matches Neural Link / Cyberpsychosis / Chrono 1:1
        float sc = wide ? Math.max(0.75f, Math.min(1.05f, w / 1000f)) : 0.85f;
        float padX = 34f * sc;
        float baseY = 52f * sc + 8f;
        float divY  = 72f;
        float midY  = baseY - 7.5f * sc;
        float rightCursor = w - padX;

        // 1. Right-aligned mono mode badge ([WLK] / [DRV] / [OFF])
        int dotCol = gpsEnabled ? CyberStyle.CYAN : CyberStyle.RED;
        Paint badgeP = new Paint(Paint.ANTI_ALIAS_FLAG);
        badgeP.setTypeface(CyberStyle.fontMono(ctx));
        badgeP.setTextSize(18f * sc);
        badgeP.setLetterSpacing(0.05f);
        badgeP.setTextAlign(Paint.Align.RIGHT);
        badgeP.setColor(dotCol);
        c.drawText(modeBadge, rightCursor, baseY, badgeP);
        rightCursor -= badgeP.measureText(modeBadge) + 12f * sc;

        // 2. Glowing status dot
        CyberStyle.drawGlowDot(c, rightCursor - 4.8f * sc, midY, 4.8f * sc, dotCol, 10f * sc);
        rightCursor -= 22f * sc;

        // 3. Quiet structural hazard stripes (matching Cyberpsychosis / Chrono / Blackwall)
        float stripeW = (wide ? 84f : 56f) * sc;
        float sx0 = rightCursor - stripeW;
        if (sx0 > w * 0.44f) {
            CyberStyle.drawHazardStripes(c, sx0, midY - 5f * sc, rightCursor, midY + 5f * sc,
                    CyberStyle.quietStripeColor(), 7.5f * sc);
            rightCursor = sx0 - 14f * sc;
        }

        // 4. Left-aligned glowing Cyan SECTOR // CITY header (exact unified MK.II style)
        Paint titleP = new Paint(Paint.ANTI_ALIAS_FLAG);
        titleP.setTypeface(CyberStyle.fontBold(ctx));
        titleP.setTextSize(25.5f * sc);
        titleP.setLetterSpacing(0.06f);
        titleP.setTextAlign(Paint.Align.LEFT);
        float maxTitleW = Math.max(90f, rightCursor - padX);
        String outTitle = clip(title, titleP, maxTitleW);
        CyberStyle.drawNeonText(c, outTitle, padX, baseY, titleP,
                CyberStyle.CYAN, CyberStyle.CYAN, 11f * sc, 5f * sc, 130, 165);

        // 5. Clean hairline divider
        Paint div = new Paint();
        div.setColor(0x5550949D);
        c.drawRect(26f * sc, divY, w - 26f * sc, divY + 1.6f, div);
    }

    private static void drawTacticalMapReticle(Context ctx, Canvas c,
                                               float x0, float y0, float x1, float y1,
                                               boolean wide, boolean gpsEnabled,
                                               boolean actuallyLive, boolean hasFix) {
        float w = x1 - x0;
        float h = y1 - y0;
        float cx = x0 + w * 0.5f;
        float cy = y0 + h * 0.52f;
        float r = Math.min(w, h) * 0.34f;

        Paint ret = new Paint(Paint.ANTI_ALIAS_FLAG);
        ret.setStyle(Paint.Style.STROKE);
        ret.setStrokeWidth(1.2f);
        ret.setColor(gpsEnabled ? 0x285EF6FF : 0x165EF6FF);
        ret.setPathEffect(new DashPathEffect(new float[]{6f, 8f}, 0f));
        c.drawCircle(cx, cy, r, ret);
        ret.setPathEffect(null);
        ret.setColor(gpsEnabled ? 0x1A5EF6FF : 0x105EF6FF);
        c.drawCircle(cx, cy, r * 0.55f, ret);

        // Cardinal reticle tick marks
        ret.setColor(gpsEnabled ? 0x445EF6FF : 0x245EF6FF);
        ret.setStrokeWidth(1.4f);
        c.drawLine(cx - r - 10f, cy, cx - r + 4f, cy, ret);
        c.drawLine(cx + r - 4f, cy, cx + r + 10f, cy, ret);
        c.drawLine(cx, cy - r - 10f, cx, cy - r + 4f, ret);
        c.drawLine(cx, cy + r - 4f, cx, cy + r + 10f, ret);

        // Crisp left & right vertical HUD elevation/range scales (Picture 11)
        if (w >= 400f) {
            Paint scaleP = new Paint(Paint.ANTI_ALIAS_FLAG);
            scaleP.setColor(gpsEnabled ? 0x445EF6FF : 0x285B7B94);
            scaleP.setStrokeWidth(1.3f);
            float sy0 = y0 + h * 0.20f;
            float sy1 = y0 + h * 0.84f;
            float lx = x0 + 12f;
            float rx = x1 - 12f;
            c.drawLine(lx, sy0, lx, sy1, scaleP);
            c.drawLine(lx, sy0, lx + 8f, sy0, scaleP);
            c.drawLine(lx, sy1, lx + 8f, sy1, scaleP);
            c.drawLine(rx, sy0, rx, sy1, scaleP);
            c.drawLine(rx - 8f, sy0, rx, sy0, scaleP);
            c.drawLine(rx - 8f, sy1, rx, sy1, scaleP);
            int ticks = 10;
            for (int i = 1; i < ticks; i++) {
                float ty = sy0 + (sy1 - sy0) * i / (float) ticks;
                float tl = (i % 3 == 0) ? 7f : 4f;
                c.drawLine(lx, ty, lx + tl, ty, scaleP);
                c.drawLine(rx - tl, ty, rx, ty, scaleP);
            }
        }

        // Top-right micro radar readout inside viewport on wide layouts
        if (wide) {
            Paint info = new Paint(Paint.ANTI_ALIAS_FLAG);
            info.setTypeface(CyberStyle.fontMedium(ctx));
            info.setTextSize(13f);
            info.setLetterSpacing(0.08f);
            info.setTextAlign(Paint.Align.RIGHT);
            info.setColor(0x9990B6CC);
            c.drawText(actuallyLive ? "LIVE VECTOR MAP // SECTOR 01" : "CACHED VECTOR MAP // SECTOR 01",
                    x1 - 16f, y0 + 22f, info);
            info.setColor(gpsEnabled ? 0xBB5EF6FF : 0xBBFF5A78);
            String lockTxt = !gpsEnabled ? "SAT_LOCK: STANDBY" : (hasFix ? "SAT_LOCK: ACTIVE" : "SAT_LOCK: SCANNING");
            c.drawText(lockTxt, x1 - 16f, y0 + 38f, info);
        }
    }

    private static void drawViewportCornerBrackets(Canvas c, float x0, float y0, float x1, float y1,
                                                   float ch, int color) {
        float bl = 18f;
        Path tl = new Path();
        tl.moveTo(x0, y0 + ch + bl);
        tl.lineTo(x0, y0 + ch);
        tl.lineTo(x0 + ch, y0);
        tl.lineTo(x0 + ch + bl, y0);
        CyberStyle.drawGlowPath(c, tl, color, 2.4f, 5f, 145);

        Path tr = new Path();
        tr.moveTo(x1 - ch - bl, y0);
        tr.lineTo(x1 - ch, y0);
        tr.lineTo(x1, y0 + ch);
        tr.lineTo(x1, y0 + ch + bl);
        CyberStyle.drawGlowPath(c, tr, color, 2.4f, 5f, 145);

        Path blP = new Path();
        blP.moveTo(x0, y1 - ch - bl);
        blP.lineTo(x0, y1 - ch);
        blP.lineTo(x0 + ch, y1);
        blP.lineTo(x0 + ch + bl, y1);
        CyberStyle.drawGlowPath(c, blP, color, 2.4f, 5f, 145);

        Path br = new Path();
        br.moveTo(x1 - ch - bl, y1);
        br.lineTo(x1 - ch, y1);
        br.lineTo(x1, y1 - ch);
        br.lineTo(x1, y1 - ch - bl);
        CyberStyle.drawGlowPath(c, br, color, 2.4f, 5f, 145);
    }

    private static void drawWaypointPill(Context ctx, Canvas c, float x, float y,
                                         float maxW, float h, String label, int accentCol) {
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(CyberStyle.fontSemiBold(ctx));
        tp.setTextSize(17f);
        tp.setLetterSpacing(0.07f);
        String text = clip(label, tp, Math.max(36f, maxW - 22f));
        float pillW = Math.min(maxW, tp.measureText(text) + 22f);

        Path pill = CyberStyle.chamferPath(x, y, x + pillW, y + h, 5f);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor((accentCol & 0x00FFFFFF) | 0x22000000);
        c.drawPath(pill, bg);
        CyberStyle.drawGlowPath(c, pill, accentCol, 1.6f, 4f, 120);

        // Left luminous accent bar
        Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
        bar.setColor(accentCol);
        c.drawRect(x + 2f, y + 6f, x + 5f, y + h - 6f, bar);

        CyberStyle.drawNeonText(c, text, x + 12f, y + h * 0.72f, tp,
                0xFFF0FAFF, accentCol, 4.5f, 1.6f, 80, 125);
    }

    private static void drawNavActionButton(Context ctx, Canvas c,
                                            float x0, float y0, float x1, float y1,
                                            boolean wide, boolean showNav,
                                            boolean actuallyLive, boolean gpsEnabled) {
        int accent = actuallyLive ? CyberStyle.CYAN : (gpsEnabled ? 0xFF42C8E8 : 0xFF5D7A94);
        CyberStyle.drawMk2Button(c, x0, y0, x1, y1, 8f, actuallyLive, accent);

        float cy = (y0 + y1) * 0.5f;
        float cx = x1 - 24f;

        // Glowing targeting crosshair inside button (right side)
        Paint icGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        icGlow.setStyle(Paint.Style.STROKE);
        icGlow.setStrokeWidth(4f);
        icGlow.setColor((accent & 0x00FFFFFF) | 0x66000000);
        icGlow.setMaskFilter(new BlurMaskFilter(5f, BlurMaskFilter.Blur.NORMAL));
        c.drawCircle(cx, cy, 10f, icGlow);

        Paint ic = new Paint(Paint.ANTI_ALIAS_FLAG);
        ic.setStyle(Paint.Style.STROKE);
        ic.setStrokeWidth(1.9f);
        ic.setColor(actuallyLive ? CyberStyle.CYAN : (gpsEnabled ? 0xCC5CE2FF : 0xFF7B9AB5));
        c.drawCircle(cx, cy, 10f, ic);
        c.drawLine(cx - 14.5f, cy, cx - 6f, cy, ic);
        c.drawLine(cx + 6f, cy, cx + 14.5f, cy, ic);
        c.drawLine(cx, cy - 14.5f, cx, cy - 6f, ic);
        c.drawLine(cx, cy + 6f, cx, cy + 14.5f, ic);
        CyberStyle.drawGlowDot(c, cx, cy, 2.8f, actuallyLive ? CyberStyle.RED : accent, 6f);

        // Glowing button text
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(CyberStyle.fontBold(ctx));
        tp.setTextSize(wide ? 21f : 17.5f);
        tp.setLetterSpacing(0.07f);
        tp.setTextAlign(Paint.Align.RIGHT);
        String btnTxt = showNav ? "NAVIGATE" : "OPEN MAPS";
        CyberStyle.drawNeonText(c, btnTxt, cx - 19f, cy + (wide ? 7f : 6f), tp,
                actuallyLive ? 0xFFE8FCFF : 0xFFD0E4F2, accent, 5.5f, 2f, 95, 145);
    }

    private static void drawMk2SectorFooter(Context ctx, Canvas c, float w, float h, boolean wide,
                                            String city, boolean showNav, boolean actuallyLive,
                                            boolean gpsEnabled) {
        float y = h - 14f;
        Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);
        fp.setTypeface(CyberStyle.fontMedium(ctx));
        fp.setTextSize(wide ? 13.5f : 12.5f);
        fp.setLetterSpacing(0.08f);

        if (wide) {
            fp.setTextAlign(Paint.Align.LEFT);
            fp.setColor(0x997FA0B8);
            c.drawText("NAV MODULE // SECTOR_NET v2.77 // " + city, 26f, y, fp);
        }

        // Far-right mini crimson hazard stripes
        float rightX = w - 26f;
        float stripeW = wide ? 44f : 28f;
        CyberStyle.drawHazardStripes(c, rightX - stripeW, y - 9f, rightX, y, CyberStyle.RED, 5f);
        rightX -= stripeW + 10f;

        // Right-aligned live footer readout
        String footerLabel;
        if (actuallyLive) {
            footerLabel = showNav ? "LIVE MAP // TAP TO NAVIGATE" : "LIVE MAP // OPEN MAPS";
        } else if (!gpsEnabled) {
            footerLabel = "CACHED MAP // OPEN MAPS";
        } else {
            footerLabel = "SYNCING // OPEN MAPS";
        }
        fp.setTextAlign(Paint.Align.RIGHT);
        int fCore = actuallyLive ? 0xFFB8F4FF : 0xCCFF6B88;
        int fGlow = actuallyLive ? CyberStyle.CYAN : CyberStyle.RED;
        CyberStyle.drawNeonText(c, footerLabel, rightX, y, fp, fCore, fGlow, 4f, 1.5f, 75, 115);
    }

    private static ColorMatrix kiroshiCyanMatrix() {
        // Maps Esri World Dark Gray Base (water ~30, land ~70, roads ~85..105)
        // into deep OLED obsidian water, midnight cyber-navy land, and glowing #5EF6FF roads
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
        glow.setShader(new RadialGradient(cx, cy, maxR, 0x335EF6FF, 0x00060B17, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, maxR, glow);

        Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        ring.setStyle(Paint.Style.STROKE);
        ring.setColor(0x445EF6FF);
        ring.setStrokeWidth(2f);
        c.drawCircle(cx, cy, maxR * 0.35f, ring);
        c.drawCircle(cx, cy, maxR * 0.68f, ring);
        c.drawCircle(cx, cy, maxR, ring);
        c.drawLine(cx - maxR, cy, cx + maxR, cy, ring);
        c.drawLine(cx, cy - maxR, cx, cy + maxR, ring);
    }

    private static void drawUserPin(Canvas c, float x, float y, boolean active) {
        int alphaGlow = active ? 0x88 : 0x3D;
        int alphaRing1 = active ? 0x66 : 0x2E;
        int alphaRing2 = active ? 0xAA : 0x50;
        int pinCol = active ? CyberStyle.RED : 0xB8EC6458;

        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setShader(new RadialGradient(x, y, 58f, (alphaGlow << 24) | 0xEC6458, 0x00EC6458, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, 58f, glow);

        Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(2f);
        ring.setColor((alphaRing1 << 24) | 0xEC6458);
        c.drawCircle(x, y, 40f, ring);
        ring.setColor((alphaRing2 << 24) | 0xEC6458);
        c.drawCircle(x, y, 23f, ring);

        // Tactical diamond base under pin tip
        Path baseDiamond = new Path();
        baseDiamond.moveTo(x, y - 6f);
        baseDiamond.lineTo(x + 8f, y);
        baseDiamond.lineTo(x, y + 6f);
        baseDiamond.lineTo(x - 8f, y);
        baseDiamond.close();
        ring.setStrokeWidth(1.8f);
        ring.setColor(active ? 0xDDFF7B98 : 0x77FF5A78);
        c.drawPath(baseDiamond, ring);

        // Glowing neon-crimson pin teardrop centered above (x, y)
        Path drop = new Path();
        drop.moveTo(x, y);
        drop.cubicTo(x - 16f, y - 14f, x - 18f, y - 34f, x, y - 36f);
        drop.cubicTo(x + 18f, y - 34f, x + 16f, y - 14f, x, y);
        drop.close();

        Paint pinGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        pinGlow.setColor(active ? 0x88EC6458 : 0x44EC6458);
        pinGlow.setMaskFilter(new BlurMaskFilter(7f, BlurMaskFilter.Blur.NORMAL));
        c.drawPath(drop, pinGlow);

        Paint pin = new Paint(Paint.ANTI_ALIAS_FLAG);
        pin.setColor(pinCol);
        c.drawPath(drop, pin);

        pin.setColor(active ? 0xFFF5FAFF : 0xB8C6D4E4);
        c.drawCircle(x, y - 22f, 6.2f, pin);
    }

    private static void drawWaypointMarker(Context ctx, Canvas c, float x, float y,
                                           String label, boolean active, boolean gpsEnabled) {
        int col = !gpsEnabled ? CyberStyle.OFF_UI : (active ? CyberStyle.MAGENTA : CyberStyle.CYAN);
        if (active && gpsEnabled) {
            Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
            halo.setShader(new RadialGradient(x, y, 32f, 0x77FF3EA5, 0x00FF3EA5, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, 32f, halo);
        }
        Path diamond = new Path();
        float r = active ? 10f : 7.5f;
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

        // MK.II chamfered HUD callout plate with glowing label
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(CyberStyle.fontSemiBold(ctx));
        tp.setTextSize(17f);
        tp.setLetterSpacing(0.06f);
        String text = clip(label.toUpperCase(), tp, 150f);
        float tw = tp.measureText(text);
        float plateW = tw + 18f;
        float lx = x + r + 7f;
        float ly = y - 13f;
        if (lx + plateW > c.getWidth() - 28f) {
            lx = x - r - plateW - 7f;
        }
        Path plate = CyberStyle.chamferPath(lx, ly, lx + plateW, ly + 26f, 4.5f);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(0xD807101E);
        c.drawPath(plate, bg);
        CyberStyle.drawGlowPath(c, plate, col, 1.4f, 3.5f, gpsEnabled ? 120 : 50);

        if (gpsEnabled) {
            CyberStyle.drawNeonText(c, text, lx + 9f, ly + 18.5f, tp,
                    active ? 0xFFF4FAFF : 0xFFD2F8FF, col, 4f, 1.5f, 80, 120);
        } else {
            tp.setColor(CyberStyle.MUTED);
            c.drawText(text, lx + 9f, ly + 18.5f, tp);
        }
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
