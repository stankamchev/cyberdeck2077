package io.stambeto.cyberdeck2077;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Bundle;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * ORBITAL // WORLD SYNC (4x3, resizable 4x2..4x4):
 * True 3D holographic Earth globe with live astronomical Day/Night solar terminator,
 * golden night-side city lights, curved great-circle arcs to 3 customizable world cities,
 * real Solar Daylight Arc + Moon Phase telemetry, and interactive Rotate / Cities / Solar-Moon tabs.
 */
public final class OrbitalWorldWidgetProvider extends AppWidgetProvider {

    static final String ACTION_ROTATE     = "io.stambeto.cyberdeck2077.ORBITAL_ROTATE";
    static final String ACTION_SOLAR_MODE = "io.stambeto.cyberdeck2077.ORBITAL_SOLAR_MODE";
    static final String ACTION_REFRESH    = "io.stambeto.cyberdeck2077.ORBITAL_REFRESH";

    private static final String PREFS          = "orbital_world_prefs";
    private static final String KEY_VIEW_IDX   = "view_idx";
    private static final String KEY_SOLAR_MODE = "solar_detail_mode";
    private static final String KEY_CITY_0     = "pinned_city_0";
    private static final String KEY_CITY_1     = "pinned_city_1";
    private static final String KEY_CITY_2     = "pinned_city_2";

    private static final int COL_SOLAR_GOLD = 0xFFF5C842;
    private static final int COL_SOLAR_GLOW = 0xFFFCEE0A;

    private static int[] cachedMapPx;
    private static int cachedMapW, cachedMapH;
    private static int[] cachedLightPx;
    private static int cachedLightW, cachedLightH;

    // Cached 3D raytraced Earth sphere bitmap so ACTION_TIME_TICK doesn't re-raytrace 200k px every minute
    private static Bitmap cachedSphereBmp;
    private static int cachedSphereSize = -1;
    private static double cachedSphereCamLat = Double.NaN;
    private static double cachedSphereCamLon = Double.NaN;
    private static long cachedSphereTimeMs = 0L;
    private static final long SPHERE_CACHE_TTL_MS = 600_000L; // 10 min (~2.5 deg sun shift)

    private static synchronized void ensureTexturesLoaded(Context ctx) {
        if (cachedMapPx != null && cachedLightPx != null) return;
        try {
            Bitmap mb = BitmapFactory.decodeStream(ctx.getAssets().open("textures/earth_holo_map.png"));
            if (mb != null) {
                cachedMapW = mb.getWidth();
                cachedMapH = mb.getHeight();
                cachedMapPx = new int[cachedMapW * cachedMapH];
                mb.getPixels(cachedMapPx, 0, cachedMapW, 0, 0, cachedMapW, cachedMapH);
                mb.recycle();
            }
        } catch (Exception ignored) { }
        try {
            Bitmap lb = BitmapFactory.decodeStream(ctx.getAssets().open("textures/earth_night_lights.png"));
            if (lb != null) {
                cachedLightW = lb.getWidth();
                cachedLightH = lb.getHeight();
                cachedLightPx = new int[cachedLightW * cachedLightH];
                lb.getPixels(cachedLightPx, 0, cachedLightW, 0, 0, cachedLightW, cachedLightH);
                lb.recycle();
            }
        } catch (Exception ignored) { }
    }

    private static final String[] VIEW_NAMES = {
            "HOME SECTOR",
            "AMERICAS",
            "ASIA-PACIFIC",
            "SOLAR DAYSIDE",
            "NIGHT LIGHTS"
    };

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        updateAll(ctx, mgr, ids);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager mgr, int id, Bundle newOptions) {
        super.onAppWidgetOptionsChanged(ctx, mgr, id, newOptions);
        updateAll(ctx, mgr, new int[]{id});
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        String act = intent == null ? null : intent.getAction();
        if (ACTION_ROTATE.equals(act)) {
            int next = (getViewIdx(ctx) + 1) % VIEW_NAMES.length;
            prefs(ctx).edit().putInt(KEY_VIEW_IDX, next).apply();
            refreshAll(ctx);
        } else if (ACTION_SOLAR_MODE.equals(act)) {
            boolean cur = isSolarDetailMode(ctx);
            prefs(ctx).edit().putBoolean(KEY_SOLAR_MODE, !cur).apply();
            refreshAll(ctx);
        } else if (ACTION_REFRESH.equals(act)
                || "io.stambeto.cyberdeck2077.REFRESH_ALL".equals(act)
                || Intent.ACTION_TIME_CHANGED.equals(act)
                || Intent.ACTION_DATE_CHANGED.equals(act)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(act)) {
            refreshAll(ctx);
        }
    }

    static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static int getViewIdx(Context ctx) {
        return Math.max(0, prefs(ctx).getInt(KEY_VIEW_IDX, 0) % VIEW_NAMES.length);
    }

    static boolean isSolarDetailMode(Context ctx) {
        return prefs(ctx).getBoolean(KEY_SOLAR_MODE, false);
    }

    public static String[] getPinnedCityIds(Context ctx) {
        SharedPreferences sp = prefs(ctx);
        return new String[]{
                sp.getString(KEY_CITY_0, "london"),
                sp.getString(KEY_CITY_1, "tokyo"),
                sp.getString(KEY_CITY_2, "newyork")
        };
    }

    public static void setPinnedCityId(Context ctx, int slot, String cityId) {
        String key = slot == 0 ? KEY_CITY_0 : (slot == 1 ? KEY_CITY_1 : KEY_CITY_2);
        prefs(ctx).edit().putString(key, cityId).apply();
        refreshAll(ctx);
    }

    static void refreshAll(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        updateAll(ctx, mgr, mgr.getAppWidgetIds(new ComponentName(ctx, OrbitalWorldWidgetProvider.class)));
    }

    static void updateAll(Context ctx, AppWidgetManager mgr, int[] ids) {
        if (ids == null || ids.length == 0) return;

        PendingIntent rotPi = PendingIntent.getBroadcast(ctx, 2301,
                new Intent(ctx, OrbitalWorldWidgetProvider.class).setAction(ACTION_ROTATE),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        PendingIntent citiesPi = PendingIntent.getActivity(ctx, 2302,
                new Intent(ctx, OrbitalCitiesActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        PendingIntent solarPi = PendingIntent.getBroadcast(ctx, 2303,
                new Intent(ctx, OrbitalWorldWidgetProvider.class).setAction(ACTION_SOLAR_MODE),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        for (int id : ids) {
            float[] dp = CyberStyle.resolveWidgetDp(ctx, mgr.getAppWidgetOptions(id), 350f, 290f);
            int W = 1040;
            int H = Math.max(580, Math.min(1120, Math.round(W * (dp[1] / Math.max(120f, dp[0])))));
            Bitmap bmp = render(ctx, W, H);

            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_orbital_world);
            rv.setImageViewBitmap(R.id.img_orbital_world, bmp);
            rv.setOnClickPendingIntent(R.id.orbital_globe_tap, rotPi);
            rv.setOnClickPendingIntent(R.id.orbital_solar_tap, solarPi);
            rv.setOnClickPendingIntent(R.id.orbital_cities_tap, citiesPi);
            rv.setOnClickPendingIntent(R.id.orbital_btn_rotate, rotPi);
            rv.setOnClickPendingIntent(R.id.orbital_btn_cities, citiesPi);
            rv.setOnClickPendingIntent(R.id.orbital_btn_solar, solarPi);
            mgr.updateAppWidget(id, rv);
        }
        ClockTickScheduler.scheduleNextMinuteIfInteractive(ctx);
    }

    // =========================================================================
    // 3D ORTHOGRAPHIC SPHERE PROJECTION
    // =========================================================================
    private static final class GlobeProj {
        final float cx, cy, R;
        final double lat0, lon0;
        final double sinLat0, cosLat0;

        GlobeProj(float cx, float cy, float R, double centerLatDeg, double centerLonDeg) {
            this.cx = cx;
            this.cy = cy;
            this.R = R;
            this.lat0 = Math.toRadians(centerLatDeg);
            this.lon0 = Math.toRadians(centerLonDeg);
            this.sinLat0 = Math.sin(lat0);
            this.cosLat0 = Math.cos(lat0);
        }

        /** Projects (latDeg, lonDeg, altScale) into out[0]=sx, out[1]=sy, out[2]=cosC (>0 front). */
        void project(double latDeg, double lonDeg, float altScale, float[] out) {
            double lat = Math.toRadians(latDeg);
            double dLon = Math.toRadians(lonDeg) - lon0;
            double sinLat = Math.sin(lat);
            double cosLat = Math.cos(lat);
            double cosDLon = Math.cos(dLon);
            double sinDLon = Math.sin(dLon);

            double x = cosLat * sinDLon;
            double y = cosLat0 * sinLat - sinLat0 * cosLat * cosDLon;
            double z = sinLat0 * sinLat + cosLat0 * cosLat * cosDLon;

            float rad = R * altScale;
            out[0] = cx + (float) (x * rad);
            out[1] = cy - (float) (y * rad);
            out[2] = (float) z;
        }
    }

    // =========================================================================
    // MAIN 4x3 RENDERER — ORBITAL // WORLD SYNC
    // =========================================================================
    static Bitmap render(Context ctx) {
        return render(ctx, 1040, 860);
    }

    static Bitmap render(Context ctx, int W, int H) {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        // 1. Unified MK.II Full-Bleed Obsidian Chassis
        CyberStyle.drawHudPanelMk2(c, W, H, 5.5f, 22f);

        long nowMs = System.currentTimeMillis();
        TimeZone localTz = TimeZone.getDefault();

        // Resolve user's real sector coordinates (GPS fix -> saved weather coords -> Burgas fallback)
        double homeLat = 42.5048;
        double homeLon = 27.4626;
        if (SectorStore.hasFix(ctx)) {
            homeLat = SectorStore.userLat(ctx);
            homeLon = SectorStore.userLon(ctx);
        } else {
            SharedPreferences sp = CyberStyle.prefs(ctx);
            try {
                String sLat = sp.getString(CyberStyle.KEY_LAT, "");
                String sLon = sp.getString(CyberStyle.KEY_LON, "");
                if (!sLat.isEmpty() && !sLon.isEmpty()) {
                    homeLat = Double.parseDouble(sLat);
                    homeLon = Double.parseDouble(sLon);
                }
            } catch (Exception ignored) { }
        }
        String homeCity = CyberStyle.city(ctx);

        OrbitalAstronomy.SolarInfo solar = OrbitalAstronomy.computeSolar(nowMs, homeLat, homeLon, localTz);
        OrbitalAstronomy.MoonInfo moon = OrbitalAstronomy.computeMoon(nowMs);

        // Camera angle for 3D globe
        int viewIdx = getViewIdx(ctx);
        double camLat = Math.max(-45.0, Math.min(52.0, homeLat * 0.72));
        double camLon = homeLon;
        if (viewIdx == 1) { // AMERICAS
            camLat = 24.0; camLon = -84.0;
        } else if (viewIdx == 2) { // ASIA-PACIFIC
            camLat = 22.0; camLon = 118.0;
        } else if (viewIdx == 3) { // SOLAR DAYSIDE
            camLat = solar.subSolarLatDeg; camLon = solar.subSolarLonDeg;
        } else if (viewIdx == 4) { // NIGHT LIGHTS
            camLat = -solar.subSolarLatDeg * 0.4 + 22.0;
            camLon = solar.subSolarLonDeg + 180.0;
            if (camLon > 180.0) camLon -= 360.0;
        }

        // 2. Unified Glowing Cyan MK.II Header (UTC HH:mm live on right)
        SimpleDateFormat utcFmt = new SimpleDateFormat("HH:mm", Locale.US);
        utcFmt.setTimeZone(TimeZone.getTimeZone("UTC"));
        String utcTxt = "UTC " + utcFmt.format(new Date(nowMs));
        drawOrbitalHeader(ctx, c, W, utcTxt);

        boolean compact = H < 680;
        float hdrDivY = 74f;
        float btnH = compact ? 54f : 64f;
        float btnY1 = H - 24f;
        float btnY0 = btnY1 - btnH;
        float bodyTop = hdrDivY + 14f;
        float bodyBot = btnY0 - 16f;
        float bodyH = Math.max(300f, bodyBot - bodyTop);

        // Split Left 58% Globe Viewport | Right 42% Telemetry Column
        float vpX0 = 28f;
        float vpX1 = W * 0.595f;
        float rightX0 = vpX1 + 18f;
        float rightX1 = W - 28f;

        // Resolve 3 pinned world cities
        String[] pinIds = getPinnedCityIds(ctx);
        OrbitalEarthGeo.WorldCity[] pins = new OrbitalEarthGeo.WorldCity[]{
                OrbitalEarthGeo.findCity(pinIds[0]),
                OrbitalEarthGeo.findCity(pinIds[1]),
                OrbitalEarthGeo.findCity(pinIds[2])
        };

        // 3. LEFT VIEWPORT: 3D HOLOGRAPHIC EARTH + SOLAR TERMINATOR + CITY LIGHTS + ARCS
        drawGlobeViewport(ctx, c, vpX0, bodyTop, vpX1, bodyBot,
                camLat, camLon, homeLat, homeLon, homeCity, solar, pins, viewIdx);

        // 4. RIGHT COLUMN: SOLAR // DAYLIGHT CARD + 3 WORLD CLOCK CARDS
        boolean detailMode = isSolarDetailMode(ctx);
        float gap = compact ? 10f : 14f;
        float solarH = Math.max(150f, bodyH * 0.425f);
        float solarY1 = bodyTop + solarH;
        drawSolarCard(ctx, c, rightX0, bodyTop, rightX1, solarY1, solar, moon, detailMode);

        float clocksTop = solarY1 + gap;
        float clockCardH = (bodyBot - clocksTop - gap * 2f) / 3f;
        for (int i = 0; i < 3; i++) {
            float cy0 = clocksTop + i * (clockCardH + gap);
            drawWorldClockCard(ctx, c, rightX0, cy0, rightX1, cy0 + clockCardH,
                    pins[i], nowMs, solar.subSolarLatDeg, solar.subSolarLonDeg);
        }

        // 5. BOTTOM 3 INTERACTIVE CHAMFERED HUD BUTTONS
        float bGap = 14f;
        float bw = (W - 56f - bGap * 2f) / 3f;
        drawActionButton(ctx, c, 28f, btnY0, 28f + bw, btnY1,
                "ROTATE VIEW", 0, true);
        drawActionButton(ctx, c, 28f + bw + bGap, btnY0, 28f + bw * 2f + bGap, btnY1,
                "PINNED CITIES", 1, false);
        drawActionButton(ctx, c, 28f + (bw + bGap) * 2f, btnY0, W - 28f, btnY1,
                detailMode ? "SOLAR ARC" : "SOLAR / MOON", 2, detailMode);

        return bmp;
    }

    // =========================================================================
    // UNIFIED GLOWING CYAN MK.II HEADER
    // =========================================================================
    private static void drawOrbitalHeader(Context ctx, Canvas c, int W, String utcTxt) {
        float sc = W / 1000f;
        float baseY = 56f;
        float midY = baseY - 8f;
        float rightCursor = W - 34f;

        Paint stP = new Paint(Paint.ANTI_ALIAS_FLAG);
        stP.setTypeface(CyberStyle.fontMono(ctx));
        stP.setTextSize(18f * sc);
        stP.setLetterSpacing(0.05f);
        stP.setTextAlign(Paint.Align.RIGHT);
        stP.setColor(CyberStyle.TEXT);
        c.drawText(utcTxt, rightCursor, baseY, stP);
        rightCursor -= stP.measureText(utcTxt) + 12f;

        CyberStyle.drawGlowDot(c, rightCursor - 5f, midY, 5f, CyberStyle.GREEN, 10f);
        rightCursor -= 24f;

        float stripeW = 92f;
        CyberStyle.drawHazardStripes(c, rightCursor - stripeW, midY - 5.2f, rightCursor, midY + 5.2f,
                CyberStyle.quietStripeColor(), 7.5f);

        Paint titleP = new Paint(Paint.ANTI_ALIAS_FLAG);
        titleP.setTypeface(CyberStyle.fontBold(ctx));
        titleP.setTextSize(25.5f * sc);
        titleP.setLetterSpacing(0.06f);
        CyberStyle.drawNeonText(c, "ORBITAL // WORLD SYNC", 34f, baseY, titleP,
                CyberStyle.CYAN, CyberStyle.CYAN, 11f, 5f, 130, 165);

        Paint div = new Paint();
        div.setColor(0x5550949D);
        c.drawRect(32f, 72f, W - 32f, 73.6f, div);

        // Signature Concept-1 glowing cyan underline accent bar beneath title
        Paint accGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        accGlow.setColor(0x775EF6FF);
        accGlow.setMaskFilter(new BlurMaskFilter(6f, BlurMaskFilter.Blur.NORMAL));
        c.drawRect(34f, 70f, 260f, 75.5f, accGlow);
        Paint acc = new Paint();
        acc.setColor(CyberStyle.CYAN);
        c.drawRect(34f, 71.2f, 260f, 74.8f, acc);
    }

    // =========================================================================
    // 3D HOLOGRAPHIC EARTH VIEWPORT
    // =========================================================================
    private static void drawGlobeViewport(Context ctx, Canvas c,
                                          float x0, float y0, float x1, float y1,
                                          double camLat, double camLon,
                                          double homeLat, double homeLon, String homeCity,
                                          OrbitalAstronomy.SolarInfo solar,
                                          OrbitalEarthGeo.WorldCity[] pins,
                                          int viewIdx) {
        float w = x1 - x0;
        float h = y1 - y0;

        // Subtle dark viewport recess + corner L-brackets
        Paint vpBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        vpBg.setColor(0x66040811);
        c.drawRect(x0, y0, x1, y1, vpBg);

        Paint brk = new Paint(Paint.ANTI_ALIAS_FLAG);
        brk.setStyle(Paint.Style.STROKE);
        brk.setStrokeWidth(2.0f);
        brk.setColor(0x7750949D);
        float bl = 22f;
        c.drawLine(x0, y0 + bl, x0, y0, brk); c.drawLine(x0, y0, x0 + bl, y0, brk);
        c.drawLine(x1 - bl, y0, x1, y0, brk); c.drawLine(x1, y0, x1, y0 + bl, brk);
        c.drawLine(x0, y1 - bl, x0, y1, brk); c.drawLine(x0, y1, x0 + bl, y1, brk);
        c.drawLine(x1 - bl, y1, x1, y1, brk); c.drawLine(x1, y1, x1, y1 - bl, brk);

        // Compute strictly circular globe center & radius with room for emitter rings below
        float R = Math.min(w * 0.39f, h * 0.385f);
        float cx = x0 + w * 0.485f;
        float cy = y0 + h * 0.475f;

        // 1. Concentric holographic emitter base rings beneath the floating Earth
        drawEmitterBase(c, cx, cy + R * 0.94f, R * 0.88f, R * 0.21f);

        // 2. Outer atmospheric cyan halo glow
        Paint atmGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        atmGlow.setShader(new RadialGradient(cx, cy, R * 1.24f,
                new int[]{0x265EF6FF, 0x165EF6FF, 0x00000000},
                new float[]{0.68f, 0.84f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, R * 1.24f, atmGlow);

        GlobeProj proj = new GlobeProj(cx, cy, R, camLat, camLon);

        // 3. Real Cartographic 3D Per-Pixel Holographic Earth Sphere (Natural Earth + Night Lights + Fresnel)
        ensureTexturesLoaded(ctx);
        c.save();
        Path sphereClip = new Path();
        sphereClip.addCircle(cx, cy, R, Path.Direction.CW);
        c.clipPath(sphereClip);

        if (cachedMapPx != null) {
            int texSz = Math.max(300, Math.min(440, Math.round(R * 1.9f)));
            Bitmap globeBmp = getOrRenderTexturedSphere(texSz, camLat, camLon,
                    solar.subSolarLatDeg, solar.subSolarLonDeg, System.currentTimeMillis());
            Paint gp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            c.drawBitmap(globeBmp, null, new RectF(cx - R, cy - R, cx + R, cy + R), gp);
            // Subtle crisp holographic latitude/longitude graticule over cartography
            drawGraticule(c, proj);
        } else {
            // Fallback vector renderer if assets unavailable
            Paint ocean = new Paint(Paint.ANTI_ALIAS_FLAG);
            ocean.setShader(new RadialGradient(cx - R * 0.28f, cy - R * 0.26f, R * 1.35f,
                    new int[]{0xFF13334B, 0xFF0A1D30, 0xFF050C18},
                    new float[]{0f, 0.58f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, R, ocean);
            drawGraticule(c, proj);
            drawContinents(c, proj);
            Bitmap nightMask = buildTerminatorMask(140, camLat, camLon, solar.subSolarLatDeg, solar.subSolarLonDeg);
            Paint maskP = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            c.drawBitmap(nightMask, null, new RectF(cx - R, cy - R, cx + R, cy + R), maskP);
            nightMask.recycle();
            drawNightCityLights(c, proj, solar.subSolarLatDeg, solar.subSolarLonDeg);
        }

        // Subtle holographic horizontal scanlines across sphere
        Paint scan = new Paint();
        scan.setColor(0x0B5EF6FF);
        scan.setStrokeWidth(1f);
        for (float sy = cy - R; sy <= cy + R; sy += 6f) {
            c.drawLine(cx - R, sy, cx + R, sy, scan);
        }

        c.restore();

        // 8. Crisp glowing outer sphere rim
        Paint rimGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        rimGlow.setStyle(Paint.Style.STROKE);
        rimGlow.setStrokeWidth(7f);
        rimGlow.setColor(0x775EF6FF);
        rimGlow.setMaskFilter(new BlurMaskFilter(11f, BlurMaskFilter.Blur.NORMAL));
        c.drawCircle(cx, cy, R, rimGlow);

        Paint rimLine = new Paint(Paint.ANTI_ALIAS_FLAG);
        rimLine.setStyle(Paint.Style.STROKE);
        rimLine.setStrokeWidth(2.0f);
        rimLine.setColor(0xCC6CF7FF);
        c.drawCircle(cx, cy, R, rimLine);

        // 9. Elevated 3D Great-Circle Orbital Flight Arcs from Home to Pinned Cities
        float[] hp = new float[3];
        proj.project(homeLat, homeLon, 1.0f, hp);
        for (OrbitalEarthGeo.WorldCity city : pins) {
            drawGreatCircleArc(c, proj, homeLat, homeLon, city.lat, city.lon);
        }

        // 10. Pinned City Markers & Labels (visible front hemisphere)
        Paint pinLbl = new Paint(Paint.ANTI_ALIAS_FLAG);
        pinLbl.setTypeface(CyberStyle.fontMono(ctx));
        pinLbl.setTextSize(13f);
        pinLbl.setLetterSpacing(0.04f);

        float[] cp = new float[3];
        for (OrbitalEarthGeo.WorldCity city : pins) {
            proj.project(city.lat, city.lon, 1.0f, cp);
            if (cp[2] > 0.05f) {
                CyberStyle.drawGlowDot(c, cp[0], cp[1], 4.2f, CyberStyle.CYAN, 9f);
                boolean placeLeft = cp[0] < cx;
                pinLbl.setTextAlign(placeLeft ? Paint.Align.RIGHT : Paint.Align.LEFT);
                pinLbl.setColor(0xD8DDF7FF);
                float lx = placeLeft ? (cp[0] - 9f) : (cp[0] + 9f);
                float ly = cp[1] + 4f;
                // Keep inside viewport bounds
                if (placeLeft && lx - pinLbl.measureText(city.name) < x0 + 8f) {
                    pinLbl.setTextAlign(Paint.Align.LEFT);
                    lx = cp[0] + 9f;
                } else if (!placeLeft && lx + pinLbl.measureText(city.name) > x1 - 8f) {
                    pinLbl.setTextAlign(Paint.Align.RIGHT);
                    lx = cp[0] - 9f;
                }
                c.drawText(city.name, lx, ly, pinLbl);
            }
        }

        // 11. Pulsing Target Lock Reticle + Leader Callout on Home Sector
        if (hp[2] > 0.02f) {
            Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeWidth(1.8f);
            ring.setColor(0x995EF6FF);
            c.drawCircle(hp[0], hp[1], 18f, ring);
            ring.setColor(0xDD5EF6FF);
            c.drawCircle(hp[0], hp[1], 10f, ring);
            CyberStyle.drawGlowDot(c, hp[0], hp[1], 4.5f, 0xFFFFFFFF, 10f);

            // Clean leader line to open top-right corner of viewport (never collides with globe rim)
            float callY = y0 + 20f;
            float kneeX = Math.max(cx + R * 0.52f, x1 - 168f);
            float kneeY = callY + 4f;
            Paint lead = new Paint(Paint.ANTI_ALIAS_FLAG);
            lead.setStyle(Paint.Style.STROKE);
            lead.setStrokeWidth(1.5f);
            lead.setColor(0xAA5EF6FF);
            c.drawLine(hp[0] + 8f, hp[1] - 8f, kneeX, kneeY, lead);
            c.drawLine(kneeX, kneeY, kneeX + 14f, kneeY, lead);

            Paint locP = new Paint(Paint.ANTI_ALIAS_FLAG);
            locP.setTypeface(CyberStyle.fontBold(ctx));
            locP.setTextSize(16.5f);
            locP.setLetterSpacing(0.05f);
            locP.setTextAlign(Paint.Align.LEFT);
            CyberStyle.drawNeonText(c, "LOC // " + homeCity, kneeX + 18f, callY + 6f, locP,
                    CyberStyle.CYAN, CyberStyle.CYAN, 7f, 0f, 95, 0);

            String coordStr = String.format(Locale.US, "%.1f°%s %.1f°%s",
                    Math.abs(homeLat), homeLat >= 0 ? "N" : "S",
                    Math.abs(homeLon), homeLon >= 0 ? "E" : "W");
            Paint coordP = new Paint(Paint.ANTI_ALIAS_FLAG);
            coordP.setTypeface(CyberStyle.fontMono(ctx));
            coordP.setTextSize(12.5f);
            coordP.setColor(0xFF9EB6C9);
            c.drawText(coordStr, kneeX + 18f, callY + 23f, coordP);
        }

        // Subtle bottom-left view angle tag inside viewport
        Paint vTag = new Paint(Paint.ANTI_ALIAS_FLAG);
        vTag.setTypeface(CyberStyle.fontMono(ctx));
        vTag.setTextSize(12.5f);
        vTag.setLetterSpacing(0.05f);
        vTag.setColor(0x887D97A8);
        c.drawText("VIEW // " + VIEW_NAMES[viewIdx], x0 + 14f, y1 - 12f, vTag);
    }

    private static void drawEmitterBase(Canvas c, float cx, float cy, float rx, float ry) {
        Paint pool = new Paint(Paint.ANTI_ALIAS_FLAG);
        pool.setShader(new RadialGradient(cx, cy, rx * 1.15f,
                new int[]{0x385EF6FF, 0x105EF6FF, 0x00000000},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.save();
        c.scale(1f, ry / Math.max(1f, rx), cx, cy);
        c.drawCircle(cx, cy, rx * 1.15f, pool);
        c.restore();

        Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(1.5f);
        ring.setColor(0x6650949D);
        c.drawOval(new RectF(cx - rx, cy - ry, cx + rx, cy + ry), ring);

        ring.setStrokeWidth(1.8f);
        ring.setColor(0x995EF6FF);
        c.drawOval(new RectF(cx - rx * 0.72f, cy - ry * 0.72f, cx + rx * 0.72f, cy + ry * 0.72f), ring);

        ring.setStrokeWidth(1.2f);
        ring.setColor(0x555EF6FF);
        c.drawOval(new RectF(cx - rx * 0.44f, cy - ry * 0.44f, cx + rx * 0.44f, cy + ry * 0.44f), ring);

        // Subtle radial calibration ticks along outer emitter ring
        Paint tick = new Paint(Paint.ANTI_ALIAS_FLAG);
        tick.setColor(0x665EF6FF);
        tick.setStrokeWidth(1.2f);
        for (int i = 0; i < 36; i++) {
            double a = i * (Math.PI * 2.0 / 36.0);
            float cos = (float) Math.cos(a);
            float sin = (float) Math.sin(a);
            c.drawLine(cx + cos * rx * 0.94f, cy + sin * ry * 0.94f,
                    cx + cos * rx * 1.03f, cy + sin * ry * 1.03f, tick);
        }
    }

    private static void drawGraticule(Canvas c, GlobeProj proj) {
        Paint gp = new Paint(Paint.ANTI_ALIAS_FLAG);
        gp.setStyle(Paint.Style.STROKE);
        gp.setStrokeWidth(1.0f);
        gp.setColor(0x2A5EF6FF);

        float[] pt = new float[3];
        // Parallels (-60, -30, 0, 30, 60)
        for (int lat = -60; lat <= 60; lat += 30) {
            Path p = new Path();
            boolean pen = false;
            for (int lon = -180; lon <= 180; lon += 6) {
                proj.project(lat, lon, 1.0f, pt);
                if (pt[2] >= 0f) {
                    if (!pen) { p.moveTo(pt[0], pt[1]); pen = true; }
                    else p.lineTo(pt[0], pt[1]);
                } else {
                    pen = false;
                }
            }
            gp.setColor(lat == 0 ? 0x425EF6FF : 0x245EF6FF);
            c.drawPath(p, gp);
        }
        // Meridians every 30°
        gp.setColor(0x245EF6FF);
        for (int lon = -180; lon < 180; lon += 30) {
            Path p = new Path();
            boolean pen = false;
            for (int lat = -84; lat <= 84; lat += 6) {
                proj.project(lat, lon, 1.0f, pt);
                if (pt[2] >= 0f) {
                    if (!pen) { p.moveTo(pt[0], pt[1]); pen = true; }
                    else p.lineTo(pt[0], pt[1]);
                } else {
                    pen = false;
                }
            }
            c.drawPath(p, gp);
        }
    }

    private static void drawContinents(Canvas c, GlobeProj proj) {
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(0x3643B8CF);

        Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.5f);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        stroke.setColor(0xBB5EF6FF);

        float[] pt = new float[3];
        for (float[] poly : OrbitalEarthGeo.LANDMASSES) {
            int n = poly.length / 2;
            if (n < 3) continue;

            // Project vertices, clamping rear-hemisphere vertices cleanly to the horizon limb
            // so fills stay closed while strokes only draw on the front hemisphere!
            Path fillPath = new Path();
            Path strokePath = new Path();
            boolean hasVisible = false;
            boolean strokePen = false;

            for (int i = 0; i <= n; i++) {
                int idx = (i % n) * 2;
                double lat = poly[idx];
                double lon = poly[idx + 1];
                proj.project(lat, lon, 1.0f, pt);

                float px = pt[0], py = pt[1];
                boolean vis = pt[2] >= 0f;
                if (vis) hasVisible = true;

                // Clamp rear points radially onto the sphere limb for clean polygon closure
                if (!vis) {
                    float dx = px - proj.cx;
                    float dy = py - proj.cy;
                    float d = (float) Math.hypot(dx, dy);
                    if (d > 0.001f) {
                        px = proj.cx + (dx / d) * proj.R;
                        py = proj.cy + (dy / d) * proj.R;
                    }
                }
                if (i == 0) fillPath.moveTo(px, py);
                else fillPath.lineTo(px, py);

                if (vis) {
                    if (!strokePen) { strokePath.moveTo(pt[0], pt[1]); strokePen = true; }
                    else strokePath.lineTo(pt[0], pt[1]);
                } else {
                    strokePen = false;
                }
            }
            if (hasVisible) {
                fillPath.close();
                c.drawPath(fillPath, fill);
                c.drawPath(strokePath, stroke);
            }
        }
    }

    private static synchronized Bitmap getOrRenderTexturedSphere(int size, double camLatDeg, double camLonDeg,
                                                                 double sunLatDeg, double sunLonDeg, long nowMs) {
        if (cachedSphereBmp != null && !cachedSphereBmp.isRecycled()
                && cachedSphereSize == size
                && Math.abs(cachedSphereCamLat - camLatDeg) < 0.25
                && Math.abs(cachedSphereCamLon - camLonDeg) < 0.25
                && Math.abs(nowMs - cachedSphereTimeMs) < SPHERE_CACHE_TTL_MS) {
            return cachedSphereBmp;
        }
        Bitmap fresh = renderTexturedSphere(size, camLatDeg, camLonDeg, sunLatDeg, sunLonDeg);
        if (cachedSphereBmp != null && !cachedSphereBmp.isRecycled()) {
            cachedSphereBmp.recycle();
        }
        cachedSphereBmp = fresh;
        cachedSphereSize = size;
        cachedSphereCamLat = camLatDeg;
        cachedSphereCamLon = camLonDeg;
        cachedSphereTimeMs = nowMs;
        return fresh;
    }

    /** Per-pixel 3D orthographic projection of Natural Earth cartography + astronomical Day/Night + golden night lights + Fresnel cyan rim. */
    private static Bitmap renderTexturedSphere(int size, double camLatDeg, double camLonDeg,
                                               double sunLatDeg, double sunLonDeg) {
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        int[] dst = new int[size * size];

        double lat0 = Math.toRadians(camLatDeg);
        double lon0 = Math.toRadians(camLonDeg);
        double sinLat0 = Math.sin(lat0);
        double cosLat0 = Math.cos(lat0);

        double sLat = Math.toRadians(sunLatDeg);
        double sLon = Math.toRadians(sunLonDeg);
        double sx = Math.cos(sLat) * Math.sin(sLon - lon0);
        double sy = cosLat0 * Math.sin(sLat) - sinLat0 * Math.cos(sLat) * Math.cos(sLon - lon0);
        double sz = sinLat0 * Math.sin(sLat) + cosLat0 * Math.cos(sLat) * Math.cos(sLon - lon0);

        int mw = cachedMapW, mh = cachedMapH;
        int[] mapPx = cachedMapPx;
        int lw = cachedLightW, lh = cachedLightH;
        int[] lightPx = cachedLightPx;
        boolean hasLights = lightPx != null && lw > 0 && lh > 0;

        double invHalf = 2.0 / size;
        double invTwoPi = 1.0 / (2.0 * Math.PI);
        double invPi = 1.0 / Math.PI;
        double halfPi = Math.PI * 0.5;

        for (int iy = 0; iy < size; iy++) {
            double ny = 1.0 - (iy + 0.5) * invHalf;
            int rowOff = iy * size;
            for (int ix = 0; ix < size; ix++) {
                double nx = (ix + 0.5) * invHalf - 1.0;
                double r2 = nx * nx + ny * ny;
                if (r2 > 1.0) continue;

                double nz = Math.sqrt(1.0 - r2);

                // Inverse orthographic sphere -> (lat, lon)
                double sinLat = ny * cosLat0 + nz * sinLat0;
                if (sinLat > 1.0) sinLat = 1.0;
                if (sinLat < -1.0) sinLat = -1.0;
                double lat = Math.asin(sinLat);
                double lon = lon0 + Math.atan2(nx, nz * cosLat0 - ny * sinLat0);
                if (lon > Math.PI) lon -= 2.0 * Math.PI;
                else if (lon < -Math.PI) lon += 2.0 * Math.PI;

                // Map texture coordinates (bilinear sample for razor-sharp coastlines!)
                double u = (lon + Math.PI) * invTwoPi;
                double v = (halfPi - lat) * invPi;

                int cMap = sampleBilinear(mapPx, mw, mh, u, v);
                int mr = (cMap >> 16) & 0xFF;
                int mg = (cMap >> 8) & 0xFF;
                int mb = cMap & 0xFF;

                // Real astronomical Day / Night solar shading
                double sunDot = nx * sx + ny * sy + nz * sz;
                double tDay = Math.max(0.0, Math.min(1.0, (sunDot + 0.20) / 0.42));
                tDay = tDay * tDay * (3.0 - 2.0 * tDay);
                double tNight = 1.0 - tDay;

                // Subtle 3D spherical lighting + holographic cyan tint
                double shade = (0.34 + 0.82 * tDay) * (0.72 + 0.34 * nz);
                double fr = mr * shade;
                double fg = mg * shade;
                double fb = mb * shade;

                // Deep midnight blue tint on night side
                if (tNight > 0.01) {
                    fr = fr * (1.0 - tNight * 0.25) + 4.0 * tNight;
                    fg = fg * (1.0 - tNight * 0.18) + 12.0 * tNight;
                    fb = fb * (1.0 - tNight * 0.10) + 28.0 * tNight;

                    // Additive golden NASA-style satellite city lights on night side!
                    if (hasLights) {
                        int cL = sampleBilinear(lightPx, lw, lh, u, v);
                        int lr = (cL >> 16) & 0xFF;
                        int lg = (cL >> 8) & 0xFF;
                        int lb = cL & 0xFF;
                        if (lr > 6 || lg > 6) {
                            double boost = tNight * 1.55;
                            fr += lr * boost;
                            fg += lg * boost;
                            fb += lb * boost;
                        }
                    }
                }

                // Glowing Kiroshi cyan Fresnel atmospheric rim halo
                double limb = 1.0 - nz;
                double fresnel = limb * limb * limb * 0.65;
                fr += 78.0 * fresnel;
                fg += 238.0 * fresnel;
                fb += 255.0 * fresnel;

                int r = Math.max(0, Math.min(255, (int) fr));
                int g = Math.max(0, Math.min(255, (int) fg));
                int b = Math.max(0, Math.min(255, (int) fb));
                dst[rowOff + ix] = 0xFF000000 | (r << 16) | (g << 8) | b;
            }
        }
        out.setPixels(dst, 0, size, 0, 0, size, size);
        return out;
    }

    private static int sampleBilinear(int[] px, int w, int h, double u, double v) {
        double fx = u * w - 0.5;
        double fy = v * h - 0.5;
        int x0 = (int) Math.floor(fx);
        int y0 = (int) Math.floor(fy);
        double tx = fx - x0;
        double ty = fy - y0;

        int x0w = ((x0 % w) + w) % w;
        int x1w = (x0w + 1) % w;
        int y0c = Math.max(0, Math.min(h - 1, y0));
        int y1c = Math.max(0, Math.min(h - 1, y0 + 1));

        int c00 = px[y0c * w + x0w];
        int c10 = px[y0c * w + x1w];
        int c01 = px[y1c * w + x0w];
        int c11 = px[y1c * w + x1w];

        double w00 = (1.0 - tx) * (1.0 - ty);
        double w10 = tx * (1.0 - ty);
        double w01 = (1.0 - tx) * ty;
        double w11 = tx * ty;

        int r = (int) (((c00 >> 16) & 0xFF) * w00 + ((c10 >> 16) & 0xFF) * w10
                + ((c01 >> 16) & 0xFF) * w01 + ((c11 >> 16) & 0xFF) * w11);
        int g = (int) (((c00 >> 8) & 0xFF) * w00 + ((c10 >> 8) & 0xFF) * w10
                + ((c01 >> 8) & 0xFF) * w01 + ((c11 >> 8) & 0xFF) * w11);
        int b = (int) ((c00 & 0xFF) * w00 + (c10 & 0xFF) * w10
                + (c01 & 0xFF) * w01 + (c11 & 0xFF) * w11);
        return (r << 16) | (g << 8) | b;
    }

    /** Generates a silky curved Day/Night terminator shade bitmap in <4ms. */
    private static Bitmap buildTerminatorMask(int size, double camLatDeg, double camLonDeg,
                                              double sunLatDeg, double sunLonDeg) {
        Bitmap mask = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        int[] px = new int[size * size];

        double lat0 = Math.toRadians(camLatDeg);
        double lon0 = Math.toRadians(camLonDeg);
        double sinLat0 = Math.sin(lat0);
        double cosLat0 = Math.cos(lat0);

        double sLat = Math.toRadians(sunLatDeg);
        double sLon = Math.toRadians(sunLonDeg);
        double sx = Math.cos(sLat) * Math.sin(sLon - lon0);
        double sy = cosLat0 * Math.sin(sLat) - sinLat0 * Math.cos(sLat) * Math.cos(sLon - lon0);
        double sz = sinLat0 * Math.sin(sLat) + cosLat0 * Math.cos(sLat) * Math.cos(sLon - lon0);

        float half = size * 0.5f;
        for (int iy = 0; iy < size; iy++) {
            double ny = (half - (iy + 0.5)) / half;
            for (int ix = 0; ix < size; ix++) {
                double nx = ((ix + 0.5) - half) / half;
                double r2 = nx * nx + ny * ny;
                if (r2 > 1.0) continue;
                double nz = Math.sqrt(1.0 - r2);
                double dot = nx * sx + ny * sy + nz * sz;
                if (dot < 0.14) {
                    // Smooth twilight ramp from +0.14 (day edge) to -0.22 (deep night)
                    double t = Math.max(0.0, Math.min(1.0, (0.14 - dot) / 0.36));
                    t = t * t * (3.0 - 2.0 * t); // smoothstep
                    int alpha = (int) Math.round(t * 172.0);
                    px[iy * size + ix] = (alpha << 24) | 0x00040915;
                }
            }
        }
        mask.setPixels(px, 0, size, 0, 0, size, size);
        return mask;
    }

    /** Illuminates real world urban hubs in warm golden-amber when on the night hemisphere. */
    private static void drawNightCityLights(Canvas c, GlobeProj proj, double sunLatDeg, double sunLonDeg) {
        Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint core = new Paint(Paint.ANTI_ALIAS_FLAG);
        float[] pt = new float[3];

        for (float[] city : OrbitalEarthGeo.NIGHT_LIGHTS) {
            double lat = city[0];
            double lon = city[1];
            float wt = city[2];
            double cosZ = OrbitalAstronomy.solarCosZenith(lat, lon, sunLatDeg, sunLonDeg);
            if (cosZ > 0.05) continue; // Sunlit side — city lights stay off

            proj.project(lat, lon, 1.0f, pt);
            if (pt[2] < 0.05f) continue;

            float nightStrength = (float) Math.max(0.25, Math.min(1.0, (0.05 - cosZ) / 0.25));
            float rHalo = (5.5f + 4.5f * wt) * nightStrength;
            int aHalo = (int) (95 * nightStrength);
            int aCore = (int) (235 * nightStrength);

            halo.setShader(new RadialGradient(pt[0], pt[1], rHalo,
                    new int[]{(aHalo << 24) | 0x00FFB84A, 0x00FFB84A},
                    new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(pt[0], pt[1], rHalo, halo);

            core.setColor((aCore << 24) | 0x00FFE89A);
            c.drawCircle(pt[0], pt[1], 1.5f + wt * 0.9f, core);
        }
    }

    /** Draws a glowing elevated 3D great-circle orbital flight arc between two coordinates. */
    private static void drawGreatCircleArc(Canvas c, GlobeProj proj,
                                           double lat1Deg, double lon1Deg,
                                           double lat2Deg, double lon2Deg) {
        double lat1 = Math.toRadians(lat1Deg), lon1 = Math.toRadians(lon1Deg);
        double lat2 = Math.toRadians(lat2Deg), lon2 = Math.toRadians(lon2Deg);
        double x1 = Math.cos(lat1) * Math.cos(lon1), y1 = Math.cos(lat1) * Math.sin(lon1), z1 = Math.sin(lat1);
        double x2 = Math.cos(lat2) * Math.cos(lon2), y2 = Math.cos(lat2) * Math.sin(lon2), z2 = Math.sin(lat2);

        double dot = Math.max(-1.0, Math.min(1.0, x1 * x2 + y1 * y2 + z1 * z2));
        double omega = Math.acos(dot);
        if (omega < 0.03) return;
        double sinOmega = Math.sin(omega);

        Path arc = new Path();
        boolean pen = false;
        float[] pt = new float[3];
        int steps = 28;
        float peakLift = (float) Math.min(0.20, 0.06 + (omega / Math.PI) * 0.16);

        for (int i = 0; i <= steps; i++) {
            double f = i / (double) steps;
            double a = Math.sin((1.0 - f) * omega) / sinOmega;
            double b = Math.sin(f * omega) / sinOmega;
            double x = a * x1 + b * x2;
            double y = a * y1 + b * y2;
            double z = a * z1 + b * z2;

            double lat = Math.toDegrees(Math.atan2(z, Math.hypot(x, y)));
            double lon = Math.toDegrees(Math.atan2(y, x));
            float alt = 1.0f + (float) Math.sin(f * Math.PI) * peakLift;

            proj.project(lat, lon, alt, pt);
            if (pt[2] > -0.10f) {
                if (!pen) { arc.moveTo(pt[0], pt[1]); pen = true; }
                else arc.lineTo(pt[0], pt[1]);
            } else {
                pen = false;
            }
        }
        CyberStyle.drawGlowPath(c, arc, CyberStyle.CYAN, 2.0f, 5f, 150);
    }

    // =========================================================================
    // RIGHT COLUMN: SOLAR // DAYLIGHT CARD + 3 LIVE WORLD CLOCK CARDS
    // =========================================================================
    private static void drawSolarCard(Context ctx, Canvas c,
                                      float x0, float y0, float x1, float y1,
                                      OrbitalAstronomy.SolarInfo solar,
                                      OrbitalAstronomy.MoonInfo moon,
                                      boolean detailMode) {
        CyberStyle.drawGlassCard(c, x0, y0, x1, y1, 12f,
                0xD40B1424, 0xE2060B14, 0x6650949D, 1.5f, false, CyberStyle.TEAL_FRAME);

        float w = x1 - x0;
        float h = y1 - y0;
        float cx = x0 + w * 0.5f;

        Paint lbl = new Paint(Paint.ANTI_ALIAS_FLAG);
        lbl.setTypeface(CyberStyle.fontMono(ctx));
        lbl.setTextSize(15f);
        lbl.setLetterSpacing(0.05f);
        lbl.setColor(0xFF8AA8BC);
        c.drawText(detailMode ? "SOLAR // MOON TELEMETRY" : "SOLAR // DAYLIGHT", x0 + 18f, y0 + 30f, lbl);

        if (!detailMode) {
            // 1. Curved Golden Daylight Progress Arc (responsive to both 4x2 compact and 4x3/4x4 tall!)
            boolean tightCard = h < 210f;
            float divY = y1 - (tightCard ? 34f : 44f);
            float arcTop = y0 + (tightCard ? 36f : 44f);
            float arcAvailH = Math.max(60f, (divY - 8f) - arcTop);
            float arcR = Math.min(w * 0.31f, arcAvailH * (tightCard ? 0.86f : 0.72f));
            float arcCy = arcTop + arcR + 2f;
            RectF oval = new RectF(cx - arcR, arcCy - arcR, cx + arcR, arcCy + arcR);

            // Track arc (170° clean arch from 185° up and over to 355°)
            Paint trk = new Paint(Paint.ANTI_ALIAS_FLAG);
            trk.setStyle(Paint.Style.STROKE);
            trk.setStrokeWidth(tightCard ? 5.5f : 7f);
            trk.setStrokeCap(Paint.Cap.ROUND);
            trk.setColor(0x44395264);
            c.drawArc(oval, 185f, 170f, false, trk);

            float prog = solar.isDaytime
                    ? Math.max(0.05f, Math.min(0.98f, solar.daylightProgress))
                    : (solar.daylightProgress > 1f ? 1f : 0.05f);

            Paint gArc = new Paint(Paint.ANTI_ALIAS_FLAG);
            gArc.setStyle(Paint.Style.STROKE);
            gArc.setStrokeWidth(tightCard ? 9f : 11f);
            gArc.setStrokeCap(Paint.Cap.ROUND);
            gArc.setColor(0x55FCEE0A);
            gArc.setMaskFilter(new BlurMaskFilter(8f, BlurMaskFilter.Blur.NORMAL));
            c.drawArc(oval, 185f, 170f * prog, false, gArc);

            Paint aCore = new Paint(Paint.ANTI_ALIAS_FLAG);
            aCore.setStyle(Paint.Style.STROKE);
            aCore.setStrokeWidth(tightCard ? 5.5f : 6.5f);
            aCore.setStrokeCap(Paint.Cap.ROUND);
            aCore.setColor(COL_SOLAR_GOLD);
            c.drawArc(oval, 185f, 170f * prog, false, aCore);

            // Live Sun Dot on arc
            double sunAngle = Math.toRadians(185.0 + 170.0 * prog);
            float sx = cx + (float) Math.cos(sunAngle) * arcR;
            float sy = arcCy + (float) Math.sin(sunAngle) * arcR;
            CyberStyle.drawGlowDot(c, sx, sy, tightCard ? 5.5f : 6.8f, 0xFFFFF4A8, 11f);

            // Center readouts cleanly scaled to arcAvailH so zero overlap at 4x2 or 4x3!
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setTextAlign(Paint.Align.CENTER);
            if (tightCard) {
                p.setTypeface(CyberStyle.fontMono(ctx));
                p.setTextSize(13.5f);
                p.setColor(CyberStyle.TEXT);
                c.drawText((solar.isDaytime ? "SET " : "RISE ") + (solar.isDaytime ? solar.sunsetStr : solar.sunriseStr),
                        cx, arcCy - arcR * 0.24f, p);

                p.setTypeface(CyberStyle.fontBold(ctx));
                p.setTextSize(22f);
                CyberStyle.drawNeonText(c, solar.daylightStr, cx, Math.min(divY - 9f, arcCy + arcR * 0.14f), p,
                        COL_SOLAR_GOLD, COL_SOLAR_GLOW, 8f, 0f, 85, 0);
            } else {
                p.setTypeface(CyberStyle.fontMono(ctx));
                p.setTextSize(12.5f);
                p.setColor(0xFF9EB6C9);
                c.drawText(solar.isDaytime ? "SUNSET" : "SUNRISE", cx, arcCy - arcR * 0.44f, p);

                p.setTypeface(CyberStyle.fontMono(ctx));
                p.setTextSize(19.5f);
                p.setColor(CyberStyle.TEXT);
                c.drawText(solar.isDaytime ? solar.sunsetStr : solar.sunriseStr, cx, arcCy - arcR * 0.16f, p);

                p.setTypeface(CyberStyle.fontBold(ctx));
                p.setTextSize(26f);
                CyberStyle.drawNeonText(c, solar.daylightStr, cx, arcCy + arcR * 0.16f, p,
                        COL_SOLAR_GOLD, COL_SOLAR_GLOW, 9f, 0f, 90, 0);

                p.setTypeface(CyberStyle.fontMono(ctx));
                p.setTextSize(12f);
                p.setColor(0xFF7D97A8);
                c.drawText("DAYLIGHT", cx, Math.min(divY - 10f, arcCy + arcR * 0.34f), p);
            }

            // Divider + bottom Moon Phase strip
            Paint div = new Paint();
            div.setColor(0x3350949D);
            c.drawRect(x0 + 16f, divY, x1 - 16f, divY + 1.4f, div);

            float moonCy = (divY + y1) * 0.5f;
            float moonR = tightCard ? 8.5f : 10.5f;
            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            mp.setTypeface(CyberStyle.fontMono(ctx));
            mp.setTextSize(tightCard ? 13.5f : 15f);
            mp.setColor(CyberStyle.TEXT);
            float txtW = mp.measureText(moon.phaseLabel);
            float groupLeft = cx - (moonR * 2f + 9f + txtW) * 0.5f;
            drawMoonPhaseIcon(c, groupLeft + moonR, moonCy, moonR, moon.phase01);
            c.drawText(moon.phaseLabel, groupLeft + moonR * 2f + 9f, moonCy + (tightCard ? 4.5f : 5.5f), mp);
        } else {
            // Detailed Solar / Moon Breakdown Mode (proportional layout — zero overlap in 4x2 tightCard)
            boolean tightCard = h < 210f;
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            float col1 = x0 + (tightCard ? 16f : 20f);
            float col2 = x0 + w * 0.53f;

            float divY = y1 - (tightCard ? 46f : 72f);
            float statsTop = y0 + (tightCard ? 40f : 56f);
            float statsAvail = Math.max(60f, (divY - 6f) - statsTop);
            float row1Y = statsTop + (tightCard ? 6f : 12f);
            float row2Y = statsTop + statsAvail * 0.54f + (tightCard ? 6f : 12f);
            float lblSz = tightCard ? 10.5f : 12.5f;
            float valSz = tightCard ? 19f : 26f;
            float valDy = tightCard ? 19f : 27f;

            drawMiniStat(ctx, c, col1, row1Y, "SUNRISE", solar.sunriseStr, COL_SOLAR_GOLD, lblSz, valSz, valDy);
            drawMiniStat(ctx, c, col2, row1Y, "SUNSET", solar.sunsetStr, CyberStyle.CYAN, lblSz, valSz, valDy);
            drawMiniStat(ctx, c, col1, row2Y, "SOLAR NOON", solar.noonStr, CyberStyle.TEXT, lblSz, valSz, valDy);
            drawMiniStat(ctx, c, col2, row2Y, "DAYLIGHT", solar.daylightStr, COL_SOLAR_GOLD, lblSz, valSz, valDy);

            Paint div = new Paint();
            div.setColor(0x3350949D);
            c.drawRect(x0 + 16f, divY, x1 - 16f, divY + 1.4f, div);

            float moonCy = (divY + y1) * 0.5f;
            float moonR = tightCard ? 12f : 18f;
            float moonCx = x0 + (tightCard ? 32f : 40f);
            float moonTxtX = moonCx + moonR + (tightCard ? 12f : 14f);
            drawMoonPhaseIcon(c, moonCx, moonCy, moonR, moon.phase01);

            p.setTypeface(CyberStyle.fontBold(ctx));
            p.setTextSize(tightCard ? 15f : 20f);
            p.setColor(CyberStyle.TEXT);
            c.drawText(moon.fullName, moonTxtX, moonCy - (tightCard ? 2f : 4f), p);

            p.setTypeface(CyberStyle.fontMono(ctx));
            p.setTextSize(tightCard ? 11.5f : 14f);
            p.setColor(CyberStyle.CYAN);
            c.drawText(String.format(Locale.US, "ILLUM %d%%  ·  DAY %.1f", moon.illuminationPct, moon.ageDays),
                    moonTxtX, moonCy + (tightCard ? 13f : 16f), p);
        }
    }

    private static void drawMiniStat(Context ctx, Canvas c, float x, float y, String k, String v,
                                     int valCol, float lblSz, float valSz, float valDy) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(CyberStyle.fontMono(ctx));
        p.setTextSize(lblSz);
        p.setColor(0xFF7D97A8);
        c.drawText(k, x, y, p);
        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(valSz);
        p.setColor(valCol);
        c.drawText(v, x, y + valDy, p);
    }

    private static void drawWorldClockCard(Context ctx, Canvas c,
                                           float x0, float y0, float x1, float y1,
                                           OrbitalEarthGeo.WorldCity city,
                                           long nowMs, double sunLatDeg, double sunLonDeg) {
        CyberStyle.drawGlassCard(c, x0, y0, x1, y1, 10f,
                0xD40B1424, 0xE2060B14, 0x6650949D, 1.5f, false, CyberStyle.TEAL_FRAME);

        TimeZone tz = TimeZone.getTimeZone(city.tzId);
        SimpleDateFormat tf = new SimpleDateFormat("HH:mm", Locale.US);
        tf.setTimeZone(tz);
        String timeStr = tf.format(new Date(nowMs));
        String tzShort = tz.getDisplayName(tz.inDaylightTime(new Date(nowMs)), TimeZone.SHORT, Locale.US)
                .toUpperCase(Locale.US);
        if (tzShort.length() > 6) {
            int offH = tz.getOffset(nowMs) / 3600000;
            tzShort = String.format(Locale.US, "UTC%s%d", offH >= 0 ? "+" : "", offH);
        }

        boolean cityDay = OrbitalAstronomy.solarCosZenith(city.lat, city.lon, sunLatDeg, sunLonDeg) > 0.0;
        float h = y1 - y0;

        // Top row: CITY // TZ left + glowing cyan dot right
        Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
        lp.setTypeface(CyberStyle.fontMono(ctx));
        lp.setTextSize(Math.min(16f, h * 0.16f));
        lp.setLetterSpacing(0.04f);
        lp.setColor(0xFF8AA8BC);
        c.drawText(city.name + " // " + tzShort, x0 + 18f, y0 + h * 0.34f, lp);

        CyberStyle.drawGlowDot(c, x1 - 24f, y0 + h * 0.28f, 4.8f, CyberStyle.CYAN, 9f);

        // Bottom row: Big crisp HH:mm left + Day Sun / Night Crescent icon right
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(CyberStyle.fontBold(ctx));
        tp.setTextSize(Math.min(44f, h * 0.44f));
        tp.setLetterSpacing(0.03f);
        CyberStyle.drawNeonText(c, timeStr, x0 + 18f, y1 - h * 0.17f, tp,
                CyberStyle.TEXT, CyberStyle.CYAN, 9f, 0f, 60, 0);

        float iconCx = x1 - 30f;
        float iconCy = y1 - h * 0.31f;
        float iconR = Math.min(16f, h * 0.155f);
        if (cityDay) {
            drawSunIcon(c, iconCx, iconCy, iconR);
        } else {
            drawMoonPhaseIcon(c, iconCx, iconCy, iconR, 0.28f);
        }
    }

    private static void drawSunIcon(Canvas c, float cx, float cy, float r) {
        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setColor(0x66FCEE0A);
        glow.setMaskFilter(new BlurMaskFilter(7f, BlurMaskFilter.Blur.NORMAL));
        c.drawCircle(cx, cy, r * 0.55f, glow);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(COL_SOLAR_GOLD);
        c.drawCircle(cx, cy, r * 0.45f, p);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.2f);
        p.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI * 0.25;
            c.drawLine(cx + (float) Math.cos(a) * r * 0.68f, cy + (float) Math.sin(a) * r * 0.68f,
                    cx + (float) Math.cos(a) * r * 1.02f, cy + (float) Math.sin(a) * r * 1.02f, p);
        }
    }

    private static void drawMoonPhaseIcon(Canvas c, float cx, float cy, float r, float phase01) {
        // Dark disc base
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(0xFF1A2838);
        c.drawCircle(cx, cy, r, bg);

        // Crisp illuminated portion clipped to disc
        c.save();
        Path clip = new Path();
        clip.addCircle(cx, cy, r, Path.Direction.CW);
        c.clipPath(clip);

        Paint lit = new Paint(Paint.ANTI_ALIAS_FLAG);
        lit.setColor(0xFFDCEBF7);
        boolean waxing = phase01 < 0.5f;
        float illum = (float) (0.5 * (1.0 - Math.cos(phase01 * Math.PI * 2.0)));
        if (illum > 0.04f) {
            if (waxing) {
                c.drawRect(cx, cy - r, cx + r, cy + r, lit);
            } else {
                c.drawRect(cx - r, cy - r, cx, cy + r, lit);
            }
            float rx = Math.abs(1f - 2f * illum) * r;
            Paint term = new Paint(Paint.ANTI_ALIAS_FLAG);
            term.setColor(illum >= 0.5f ? 0xFFDCEBF7 : 0xFF1A2838);
            c.drawOval(new RectF(cx - rx, cy - r, cx + rx, cy + r), term);
        }
        c.restore();

        Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(1.5f);
        rim.setColor(0x889EB6C9);
        c.drawCircle(cx, cy, r, rim);
    }

    // =========================================================================
    // BOTTOM 3 CHAMFERED HUD ACTION BUTTONS
    // =========================================================================
    private static void drawActionButton(Context ctx, Canvas c,
                                         float x0, float y0, float x1, float y1,
                                         String label, int iconKind, boolean active) {
        int border = active ? CyberStyle.CYAN : 0x7750949D;
        CyberStyle.drawGlassCard(c, x0, y0, x1, y1, 10f,
                active ? 0xE60D2A3C : 0xD80A1220,
                active ? 0xE6071824 : 0xE2050912,
                border, active ? 2.4f : 1.5f, active, CyberStyle.CYAN);

        float cx = (x0 + x1) * 0.5f;
        float cy = (y0 + y1) * 0.5f;

        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(CyberStyle.fontSemiBold(ctx));
        tp.setTextSize(20f);
        tp.setLetterSpacing(0.06f);
        float tw = tp.measureText(label);
        float iconSz = 18f;
        float startX = cx - (iconSz + 10f + tw) * 0.5f;

        // Crisp mini icon left of text
        Paint ip = new Paint(Paint.ANTI_ALIAS_FLAG);
        ip.setStyle(Paint.Style.STROKE);
        ip.setStrokeWidth(2.0f);
        ip.setColor(active ? CyberStyle.CYAN : 0xFF9EB6C9);
        float icx = startX + iconSz * 0.5f;
        if (iconKind == 0) {
            // Rotate arrows circle
            c.drawArc(new RectF(icx - 7.5f, cy - 7.5f, icx + 7.5f, cy + 7.5f), -35f, 290f, false, ip);
            c.drawLine(icx + 4f, cy - 8f, icx + 8f, cy - 4f, ip);
            c.drawLine(icx + 4f, cy - 1f, icx + 8f, cy - 4f, ip);
        } else if (iconKind == 1) {
            // Location pin
            c.drawCircle(icx, cy - 2f, 5.5f, ip);
            c.drawLine(icx - 4f, cy + 2f, icx, cy + 9f, ip);
            c.drawLine(icx + 4f, cy + 2f, icx, cy + 9f, ip);
        } else {
            // Crescent moon
            drawMoonPhaseIcon(c, icx, cy, 8f, 0.25f);
        }

        tp.setTextAlign(Paint.Align.LEFT);
        if (active) {
            CyberStyle.drawNeonText(c, label, startX + iconSz + 10f, cy + 7f, tp,
                    0xFFE8FEFF, CyberStyle.CYAN, 8f, 0f, 100, 0);
        } else {
            tp.setColor(CyberStyle.TEXT);
            c.drawText(label, startX + iconSz + 10f, cy + 7f, tp);
        }
    }
}
