package io.stambeto.cyberdeck2077;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Build;

public final class CyberStyle {
    public static final int BG_MAIN = 0xFF080A10;
    public static final int BG_DEEP = 0xFF040509;
    public static final int PANEL   = 0xFF0E1424;
    public static final int CONTROL = 0xFF233248;
    public static final int TEXT    = 0xFFEBF4FA;
    public static final int MUTED   = 0xFFA9B4C8;
    public static final int OFF_UI  = 0xFF6B7488;
    public static final int YELLOW  = 0xFFF2E600;
    public static final int CYAN    = 0xFF00E5FF;
    public static final int MAGENTA = 0xFFFF3EA5;
    public static final int RED     = 0xFFFF2D55;
    public static final int GREEN   = 0xFF00E5FF;
    public static final int AMBER   = 0xFFFF2D55;

    /** Shared Weather-style header metrics so every widget aligns identically. */
    public static final float HDR_PAD_X = 36f;
    public static final float HDR_BASELINE_Y = 52f;
    public static final float HDR_DIVIDER_Y = 66f;
    public static final float HDR_TEXT_SIZE = 25f;

    public static final String PREFS = "cyberdeck_prefs";
    public static final String KEY_CALLSIGN = "callsign";
    public static final String KEY_CITY = "city";
    public static final String KEY_LAT = "lat";
    public static final String KEY_LON = "lon";
    public static final String KEY_WEATHER_AUTO_GPS = "weather_auto_gps";

    private static volatile Typeface cachedBold;
    private static volatile Typeface cachedSemiBold;
    private static volatile Typeface cachedMedium;

    private CyberStyle() {}

    public static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static String callsign(Context ctx) {
        String s = prefs(ctx).getString(KEY_CALLSIGN, "");
        if (s != null && !s.trim().isEmpty()) return s.trim().toUpperCase();
        return "NETRUNNER";
    }

    public static void setCallsign(Context ctx, String value) {
        String clean = value == null ? "" : value.trim().toUpperCase();
        prefs(ctx).edit().putString(KEY_CALLSIGN, clean).apply();
    }

    public static boolean weatherAutoGps(Context ctx) {
        return prefs(ctx).getBoolean(KEY_WEATHER_AUTO_GPS, true);
    }

    public static void setWeatherAutoGps(Context ctx, boolean enabled) {
        prefs(ctx).edit().putBoolean(KEY_WEATHER_AUTO_GPS, enabled).apply();
    }

    public static void setCustomCity(Context ctx, String cityName, double lat, double lon) {
        prefs(ctx).edit()
                .putBoolean(KEY_WEATHER_AUTO_GPS, false)
                .putString(KEY_CITY, cityName == null ? "" : cityName.trim().toUpperCase())
                .putString(KEY_LAT, String.format(java.util.Locale.US, "%.5f", lat))
                .putString(KEY_LON, String.format(java.util.Locale.US, "%.5f", lon))
                .apply();
    }

    public static String city(Context ctx) {
        if (weatherAutoGps(ctx)) {
            String gpsCity = SectorStore.sectorCity(ctx);
            if (gpsCity != null && !gpsCity.trim().isEmpty()) {
                return gpsCity.trim().toUpperCase();
            }
        }
        String custom = prefs(ctx).getString(KEY_CITY, "");
        if (custom != null && !custom.trim().isEmpty()) {
            return custom.trim().toUpperCase();
        }
        String gpsFallback = SectorStore.sectorCity(ctx);
        if (gpsFallback != null && !gpsFallback.trim().isEmpty()) {
            return gpsFallback.trim().toUpperCase();
        }
        return "LOCAL";
    }

    /** Dynamic short hardware model (e.g. A059, PIXEL 9, S24 ULTRA) for Vitals/Steps headers. */
    public static String deviceCode() {
        String m = Build.MODEL == null ? "DECK" : Build.MODEL.trim().toUpperCase();
        if (m.length() > 12) m = m.substring(0, 12).trim();
        return m.isEmpty() ? "DECK" : m;
    }

    /** Dynamic hardware identity strip (e.g. A059 // ASTEROIDS on Nothing Phone 3a). */
    public static String deviceTag() {
        String m = deviceCode();
        String d = Build.DEVICE == null ? "" : Build.DEVICE.trim().toUpperCase();
        if (d.length() > 12) d = d.substring(0, 12).trim();
        return (d.isEmpty() || d.equals(m)) ? m : (m + " // " + d);
    }

    /** Dynamic OS badge for Nameplate footer. */
    public static String osTag() {
        String rel = Build.VERSION.RELEASE == null ? "12+" : Build.VERSION.RELEASE.trim();
        return "ANDROID " + rel + "  ::  CYBERDECK HUD";
    }

    /** Rajdhani Bold: name, clock, temperature, battery %, step counts, hero numbers & primary tile labels. */
    public static Typeface fontBold(Context ctx) {
        Typeface tf = cachedBold;
        if (tf != null) return tf;
        try {
            tf = Typeface.createFromAsset(ctx.getAssets(), "fonts/Rajdhani-Bold.ttf");
            cachedBold = tf;
            return tf;
        } catch (Exception e) {
            return Typeface.DEFAULT_BOLD;
        }
    }

    /** Rajdhani SemiBold: widget headers, section headings, month titles, toggle states. */
    public static Typeface fontSemiBold(Context ctx) {
        Typeface tf = cachedSemiBold;
        if (tf != null) return tf;
        try {
            tf = Typeface.createFromAsset(ctx.getAssets(), "fonts/Rajdhani-SemiBold.ttf");
            cachedSemiBold = tf;
            return tf;
        } catch (Exception e) {
            return fontBold(ctx);
        }
    }

    /** Rajdhani Medium: small labels, telemetry captions, dates, descriptions, footers. */
    public static Typeface fontMedium(Context ctx) {
        Typeface tf = cachedMedium;
        if (tf != null) return tf;
        try {
            tf = Typeface.createFromAsset(ctx.getAssets(), "fonts/Rajdhani-Medium.ttf");
            cachedMedium = tf;
            return tf;
        } catch (Exception e) {
            return Typeface.DEFAULT;
        }
    }

    // Legacy aliases mapped cleanly to Rajdhani weights
    public static Typeface fontChakra(Context ctx) { return fontBold(ctx); }
    public static Typeface fontRajdhani(Context ctx) { return fontBold(ctx); }
    public static Typeface fontMono(Context ctx) { return fontMedium(ctx); }

    public static Path chamferPath(float x0, float y0, float x1, float y1, float ch) {
        Path p = new Path();
        p.moveTo(x0 + ch, y0);
        p.lineTo(x1 - ch, y0);
        p.lineTo(x1, y0 + ch);
        p.lineTo(x1, y1 - ch);
        p.lineTo(x1 - ch, y1);
        p.lineTo(x0 + ch, y1);
        p.lineTo(x0, y1 - ch);
        p.lineTo(x0, y0 + ch);
        p.close();
        return p;
    }

    public static Path chamferPathAsym(float x0, float y0, float x1, float y1, float chTL, float chBR) {
        Path p = new Path();
        p.moveTo(x0 + chTL, y0);
        p.lineTo(x1, y0);
        p.lineTo(x1, y1 - chBR);
        p.lineTo(x1 - chBR, y1);
        p.lineTo(x0, y1);
        p.lineTo(x0, y0 + chTL);
        p.close();
        return p;
    }

    /** Clean single-border Neon Crimson chamfered HUD frame (no inner outline nesting). */
    public static void drawHudPanel(Canvas c, float w, float h, float pad, float ch, float strokeW) {
        float x0 = pad, y0 = pad, x1 = w - pad, y1 = h - pad;
        float corner = Math.min(ch, 24f);
        Path outer = chamferPath(x0, y0, x1, y1, corner);

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setShader(new LinearGradient(0, y0, 0, y1, 0xF20D1322, 0xF5060912, Shader.TileMode.CLAMP));
        c.drawPath(outer, fill);

        // Subtle CRT scanlines clipped inside panel
        c.save();
        c.clipPath(outer);
        Paint scan = new Paint();
        scan.setColor(0x0BFFFFFF);
        for (float y = y0; y < y1; y += 6f) {
            c.drawRect(x0, y, x1, y + 1.5f, scan);
        }
        c.restore();

        // Single Neon Crimson Red outer border
        Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(strokeW);
        border.setColor(RED);
        c.drawPath(outer, border);

        // Top & bottom crimson tech notch rails
        Paint notch = new Paint(Paint.ANTI_ALIAS_FLAG);
        notch.setColor(RED);
        float nw = (x1 - x0) * 0.36f;
        float nx0 = (x0 + x1 - nw) * 0.5f;
        c.drawRect(nx0, y0 - 1.5f, nx0 + nw, y0 + strokeW * 1.15f, notch);
        c.drawRect(nx0, y1 - strokeW * 1.15f, nx0 + nw, y1 + 1.5f, notch);
    }

    /**
     * Unified Weather-style HUD header:
     * - Left-aligned Rajdhani SemiBold title at x=36, baseline y=52 (or custom baselineY)
     * - Right-aligned red hazard stripes + optional status dot & status text
     * - Clean horizontal divider underneath
     */
    public static void drawWidgetHeader(Context ctx, Canvas c, float w,
                                        String title,
                                        boolean drawStripes, int stripeColor,
                                        boolean drawDot, int dotColor,
                                        String statusText, int statusColor,
                                        boolean drawDivider) {
        drawWidgetHeaderAt(ctx, c, w, HDR_BASELINE_Y, HDR_DIVIDER_Y, HDR_TEXT_SIZE,
                title, drawStripes, stripeColor, drawDot, dotColor, statusText, statusColor, drawDivider);
    }

    public static void drawWidgetHeaderAt(Context ctx, Canvas c, float w,
                                          float baselineY, float dividerY, float textSize,
                                          String title,
                                          boolean drawStripes, int stripeColor,
                                          boolean drawDot, int dotColor,
                                          String statusText, int statusColor,
                                          boolean drawDivider) {
        Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG);
        hp.setTypeface(fontSemiBold(ctx));
        hp.setTextSize(textSize);
        hp.setLetterSpacing(0.08f);

        float rightCursor = w - HDR_PAD_X;
        float midY = baselineY - textSize * 0.30f;

        // 1. Optional right-aligned status text
        if (statusText != null && !statusText.isEmpty()) {
            hp.setTextAlign(Paint.Align.RIGHT);
            hp.setTextSize(textSize - 2f);
            hp.setColor(statusColor);
            c.drawText(statusText, rightCursor, baselineY, hp);
            rightCursor -= hp.measureText(statusText) + 14f;
        }

        // 2. Optional status dot
        if (drawDot) {
            Paint dp = new Paint(Paint.ANTI_ALIAS_FLAG);
            dp.setColor(dotColor);
            float r = 6.5f;
            c.drawCircle(rightCursor - r, midY, r, dp);
            rightCursor -= (r * 2f + 16f);
        }

        // 3. Optional right-aligned hazard stripes
        if (drawStripes) {
            float stripeW = w >= 720f ? 116f : 72f;
            float sx0 = rightCursor - stripeW;
            if (sx0 > w * 0.45f) {
                drawHazardStripes(c, sx0, midY - 6f, rightCursor, midY + 6f, stripeColor, 8.5f);
                rightCursor = sx0 - 16f;
            }
        }

        // 4. Left-aligned title (clamped to never collide with right elements)
        hp.setTextAlign(Paint.Align.LEFT);
        hp.setTextSize(textSize);
        hp.setColor(CYAN);
        float maxTitleW = Math.max(80f, rightCursor - HDR_PAD_X);
        String out = title == null ? "" : title;
        if (hp.measureText(out) > maxTitleW) {
            while (out.length() > 1 && hp.measureText(out + "…") > maxTitleW) {
                out = out.substring(0, out.length() - 1);
            }
            out = out + "…";
        }
        c.drawText(out, HDR_PAD_X, baselineY, hp);

        // 5. Divider line
        if (drawDivider) {
            Paint div = new Paint();
            div.setColor(CONTROL);
            c.drawRect(34f, dividerY, w - 34f, dividerY + 2.5f, div);
        }
    }

    public static void drawHazardStripes(Canvas c, float x0, float y0, float x1, float y1, int color, float stripeW) {
        c.save();
        c.clipRect(new RectF(x0, y0, x1, y1));
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        float h = y1 - y0;
        for (float x = x0 - h; x < x1 + h; x += stripeW * 2f) {
            Path sp = new Path();
            sp.moveTo(x, y1);
            sp.lineTo(x + stripeW, y1);
            sp.lineTo(x + stripeW + h, y0);
            sp.lineTo(x + h, y0);
            sp.close();
            c.drawPath(sp, p);
        }
        c.restore();
    }

    public static void drawGlitchText(Canvas c, String text, float x, float y, Paint p, int mainCol, float dx) {
        Paint gp = new Paint(p);
        gp.setColor(CYAN);
        gp.setAlpha(155);
        c.drawText(text, x - dx, y, gp);
        gp.setColor(RED);
        gp.setAlpha(140);
        c.drawText(text, x + dx, y, gp);
        gp.setColor(mainCol);
        gp.setAlpha(255);
        c.drawText(text, x, y, gp);
    }

    public static void drawSegmentedBar(Canvas c, float x0, float y0, float w, float h,
                                        int segments, float fraction, int activeColor) {
        float gap = 4f;
        float sw = (w - gap * (segments - 1)) / segments;
        int filled = Math.round(Math.max(0f, Math.min(1f, fraction)) * segments);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float slant = h * 0.25f;
        for (int i = 0; i < segments; i++) {
            float sx = x0 + i * (sw + gap);
            Path sp = new Path();
            sp.moveTo(sx + slant, y0);
            sp.lineTo(sx + sw + slant, y0);
            sp.lineTo(sx + sw, y0 + h);
            sp.lineTo(sx, y0 + h);
            sp.close();
            p.setColor(i < filled ? activeColor : CONTROL);
            p.setAlpha(i < filled ? 255 : 140);
            c.drawPath(sp, p);
        }
    }
}
