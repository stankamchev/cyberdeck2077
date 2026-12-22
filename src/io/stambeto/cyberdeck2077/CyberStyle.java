package io.stambeto.cyberdeck2077;

import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.util.SizeF;
import java.util.ArrayList;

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

    /** Orientation-aware live widget container size in dp (prevents fitCenter letterboxing & stretching). */
    public static float[] resolveWidgetDp(Context ctx, Bundle opts, float defW, float defH) {
        boolean landscape = ctx.getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        float wDp = defW, hDp = defH;
        if (opts != null) {
            if (Build.VERSION.SDK_INT >= 31) {
                ArrayList<SizeF> sizes = opts.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES);
                if (sizes != null && !sizes.isEmpty()) {
                    SizeF chosen = sizes.get(0);
                    for (SizeF s : sizes) {
                        if (landscape ? (s.getWidth() > chosen.getWidth()) : (s.getHeight() > chosen.getHeight())) {
                            chosen = s;
                        }
                    }
                    if (chosen.getWidth() > 40f && chosen.getHeight() > 40f) {
                        return new float[]{chosen.getWidth(), chosen.getHeight()};
                    }
                }
            }
            int minW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
            int maxW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0);
            int minH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0);
            int maxH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
            if (landscape) {
                if (maxW > 40) wDp = maxW;
                if (minH > 40) hDp = minH;
            } else {
                if (minW > 40) wDp = minW;
                if (maxH > 40) hDp = maxH;
            }
        }
        return new float[]{wDp, hDp};
    }

    /** Clean single-border Neon Crimson chamfered HUD frame (tight outer pad for minimal widget gap). */
    public static void drawHudPanel(Canvas c, float w, float h, float pad, float ch, float strokeW) {
        float p = Math.min(pad, 3.5f);
        float x0 = p, y0 = p, x1 = w - p, y1 = h - p;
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

    /** Dual-pass holographic neon text glow (wide ambient bloom + tight luminous core + crisp text). */
    public static void drawNeonText(Canvas c, String text, float x, float y, Paint base,
                                    int coreCol, int glowCol, float wideR, float tightR,
                                    int wideAlpha, int tightAlpha) {
        if (wideR > 0.5f && wideAlpha > 0) {
            Paint wg = new Paint(base);
            wg.setColor((glowCol & 0x00FFFFFF) | ((wideAlpha & 0xFF) << 24));
            wg.setMaskFilter(new BlurMaskFilter(wideR, BlurMaskFilter.Blur.NORMAL));
            c.drawText(text, x, y, wg);
        }
        if (tightR > 0.5f && tightAlpha > 0) {
            Paint tg = new Paint(base);
            tg.setColor((glowCol & 0x00FFFFFF) | ((tightAlpha & 0xFF) << 24));
            tg.setMaskFilter(new BlurMaskFilter(tightR, BlurMaskFilter.Blur.NORMAL));
            c.drawText(text, x, y, tg);
        }
        base.setColor(coreCol);
        c.drawText(text, x, y, base);
    }

    /** Multi-pass neon bloom stroke around any Path (soft BlurMaskFilter halo + crisp luminous core). */
    public static void drawGlowPath(Canvas c, Path path, int color, float coreStroke, float glowRadius, int glowAlpha) {
        if (glowRadius > 0.5f && glowAlpha > 0) {
            Paint gp = new Paint(Paint.ANTI_ALIAS_FLAG);
            gp.setStyle(Paint.Style.STROKE);
            gp.setStrokeWidth(coreStroke + glowRadius * 0.45f);
            gp.setStrokeJoin(Paint.Join.MITER);
            gp.setColor((color & 0x00FFFFFF) | ((glowAlpha & 0xFF) << 24));
            gp.setMaskFilter(new BlurMaskFilter(glowRadius, BlurMaskFilter.Blur.NORMAL));
            c.drawPath(path, gp);
        }
        Paint cp = new Paint(Paint.ANTI_ALIAS_FLAG);
        cp.setStyle(Paint.Style.STROKE);
        cp.setStrokeWidth(coreStroke);
        cp.setStrokeJoin(Paint.Join.MITER);
        cp.setColor(color);
        c.drawPath(path, cp);
    }

    /** Glowing neon laser line (used for analog watch hands, scanner beams, active dividers). */
    public static void drawGlowLine(Canvas c, float x0, float y0, float x1, float y1,
                                    int color, float coreWidth, float glowRadius, int glowAlpha) {
        if (glowRadius > 0.5f && glowAlpha > 0) {
            Paint gp = new Paint(Paint.ANTI_ALIAS_FLAG);
            gp.setStyle(Paint.Style.STROKE);
            gp.setStrokeCap(Paint.Cap.ROUND);
            gp.setStrokeWidth(coreWidth + glowRadius * 0.4f);
            gp.setColor((color & 0x00FFFFFF) | ((glowAlpha & 0xFF) << 24));
            gp.setMaskFilter(new BlurMaskFilter(glowRadius, BlurMaskFilter.Blur.NORMAL));
            c.drawLine(x0, y0, x1, y1, gp);
        }
        Paint cp = new Paint(Paint.ANTI_ALIAS_FLAG);
        cp.setStyle(Paint.Style.STROKE);
        cp.setStrokeCap(Paint.Cap.ROUND);
        cp.setStrokeWidth(coreWidth);
        cp.setColor(color);
        c.drawLine(x0, y0, x1, y1, cp);
    }

    /** Glowing circular LED or radial light node. */
    public static void drawGlowDot(Canvas c, float cx, float cy, float r, int color, float glowRadius) {
        Paint gp = new Paint(Paint.ANTI_ALIAS_FLAG);
        gp.setShader(new RadialGradient(cx, cy, Math.max(r + 2f, glowRadius),
                new int[]{(color & 0x00FFFFFF) | 0xCC000000, (color & 0x00FFFFFF) | 0x33000000, 0x00000000},
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, Math.max(r + 2f, glowRadius), gp);

        Paint cp = new Paint(Paint.ANTI_ALIAS_FLAG);
        cp.setColor(color);
        c.drawCircle(cx, cy, r, cp);
    }

    /** Recessed chamfered dark-glass sub-panel with optional ambient radial glow. */
    public static void drawGlassCard(Canvas c, float x0, float y0, float x1, float y1, float ch,
                                     int topFill, int botFill, int borderColor, float borderW,
                                     boolean neonGlow, int glowColor) {
        Path card = chamferPath(x0, y0, x1, y1, ch);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setShader(new LinearGradient(x0, y0, x0, y1, topFill, botFill, Shader.TileMode.CLAMP));
        c.drawPath(card, bg);

        if (neonGlow) {
            c.save();
            c.clipPath(card);
            float cx = (x0 + x1) * 0.5f;
            float cy = (y0 + y1) * 0.5f;
            float rad = Math.max(x1 - x0, y1 - y0) * 0.65f;
            Paint bloom = new Paint(Paint.ANTI_ALIAS_FLAG);
            bloom.setShader(new RadialGradient(cx, cy, rad,
                    new int[]{(glowColor & 0x00FFFFFF) | 0x38000000, 0x00000000},
                    new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(x0, y0, x1, y1, bloom);
            c.restore();
            drawGlowPath(c, card, borderColor, borderW, 9f, 150);
        } else {
            Paint st = new Paint(Paint.ANTI_ALIAS_FLAG);
            st.setStyle(Paint.Style.STROKE);
            st.setStrokeWidth(borderW);
            st.setColor(borderColor);
            c.drawPath(card, st);
        }
    }

    /** Precision LED segmented bar with soft neon glow on illuminated cells. */
    public static void drawGlowingSegmentedBar(Canvas c, float x0, float y0, float w, float h,
                                               int segments, float fraction, int activeColor, int emptyColor) {
        float gap = 3.5f;
        float sw = (w - gap * (segments - 1)) / segments;
        int filled = Math.round(Math.max(0f, Math.min(1f, fraction)) * segments);
        if (filled > 0) {
            Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
            glow.setColor((activeColor & 0x00FFFFFF) | 0x66000000);
            glow.setMaskFilter(new BlurMaskFilter(7f, BlurMaskFilter.Blur.NORMAL));
            float activeW = filled * sw + (filled - 1) * gap;
            c.drawRect(x0, y0, x0 + activeW, y0 + h, glow);
        }
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int i = 0; i < segments; i++) {
            float sx = x0 + i * (sw + gap);
            p.setColor(i < filled ? activeColor : emptyColor);
            c.drawRect(sx, y0, sx + sw, y0 + h, p);
        }
    }

    /**
     * MK.II Armored Cyberdeck HUD Frame (Suite 2077):
     * - Deep obsidian-navy fill with subtle tactical grid + CRT scanlines
     * - Outer glowing Neon Crimson stepped armor chassis with thick shoulder rails
     * - Glowing Cyber Cyan vertical side accent rails
     * - Crisp inset dark-cyan inner chamfer frame
     */
    public static void drawHudPanelMk2(Canvas c, float w, float h, float pad, float ch) {
        float p = Math.min(pad, 5.5f);
        float x0 = p, y0 = p, x1 = w - p, y1 = h - p;
        float corner = Math.min(ch, 24f);
        Path outer = chamferPath(x0, y0, x1, y1, corner);

        // 1. Deep obsidian gradient fill
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setShader(new LinearGradient(0, y0, 0, y1, 0xF50B1322, 0xF8050912, Shader.TileMode.CLAMP));
        c.drawPath(outer, fill);

        // 2. Subtle tactical grid + scanlines clipped inside outer chassis
        c.save();
        c.clipPath(outer);
        Paint grid = new Paint();
        grid.setColor(0x0E00E5FF);
        grid.setStrokeWidth(1f);
        for (float gx = x0 + 28f; gx < x1; gx += 32f) {
            c.drawLine(gx, y0, gx, y1, grid);
        }
        for (float gy = y0 + 28f; gy < y1; gy += 32f) {
            c.drawLine(x0, gy, x1, gy, grid);
        }
        Paint scan = new Paint();
        scan.setColor(0x08FFFFFF);
        for (float y = y0; y < y1; y += 5f) {
            c.drawRect(x0, y, x1, y + 1.2f, scan);
        }
        c.restore();

        // 3. Outer Neon Crimson armor border with soft bloom
        drawGlowPath(c, outer, RED, 3.2f, 8f, 165);

        // 4. Inner dark-cyan chamfer frame inset cleanly
        float inset = 8f;
        Path inner = chamferPath(x0 + inset, y0 + inset, x1 - inset, y1 - inset, Math.max(8f, corner - 5f));
        Paint inStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        inStroke.setStyle(Paint.Style.STROKE);
        inStroke.setStrokeWidth(1.5f);
        inStroke.setColor(0x6600E5FF);
        c.drawPath(inner, inStroke);

        // 5. Thick glowing Crimson top & bottom armor rails
        Paint railGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        railGlow.setColor(0x88FF2D55);
        railGlow.setMaskFilter(new BlurMaskFilter(6f, BlurMaskFilter.Blur.NORMAL));
        Paint railCore = new Paint(Paint.ANTI_ALIAS_FLAG);
        railCore.setColor(RED);

        float topRw = (x1 - x0) * 0.34f;
        float topRx0 = (x0 + x1 - topRw) * 0.5f;
        c.drawRect(topRx0, y0 - 2f, topRx0 + topRw, y0 + 5f, railGlow);
        c.drawRect(topRx0, y0 - 1.5f, topRx0 + topRw, y0 + 4.5f, railCore);

        float botRw = (x1 - x0) * 0.38f;
        float botRx0 = (x0 + x1 - botRw) * 0.5f;
        c.drawRect(botRx0, y1 - 5f, botRx0 + botRw, y1 + 2f, railGlow);
        c.drawRect(botRx0, y1 - 4.5f, botRx0 + botRw, y1 + 1.5f, railCore);

        // 6. Glowing Cyber Cyan vertical side accent rails
        float sideH = (y1 - y0) * 0.36f;
        float sideY0 = (y0 + y1 - sideH) * 0.5f;
        Paint cyanGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        cyanGlow.setColor(0x8800E5FF);
        cyanGlow.setMaskFilter(new BlurMaskFilter(6f, BlurMaskFilter.Blur.NORMAL));
        Paint cyanCore = new Paint(Paint.ANTI_ALIAS_FLAG);
        cyanCore.setColor(CYAN);

        c.drawRect(x0 - 2f, sideY0, x0 + 4.5f, sideY0 + sideH, cyanGlow);
        c.drawRect(x0 - 1.5f, sideY0, x0 + 3.5f, sideY0 + sideH, cyanCore);
        c.drawRect(x1 - 4.5f, sideY0, x1 + 2f, sideY0 + sideH, cyanGlow);
        c.drawRect(x1 - 3.5f, sideY0, x1 + 1.5f, sideY0 + sideH, cyanCore);
    }

    /**
     * MK.II Chamfered Button with dark glass fill, crisp border, and glowing Cyan/accent corner accents.
     */
    public static void drawMk2Button(Canvas c, float x0, float y0, float x1, float y1, float ch,
                                     boolean active, int accentCol) {
        Path p = chamferPath(x0, y0, x1, y1, ch);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setShader(new LinearGradient(x0, y0, x0, y1,
                active ? 0xEE0D2436 : 0xE80C1626,
                active ? 0xEE06121D : 0xE8060B14,
                Shader.TileMode.CLAMP));
        c.drawPath(p, bg);

        Paint st = new Paint(Paint.ANTI_ALIAS_FLAG);
        st.setStyle(Paint.Style.STROKE);
        st.setStrokeWidth(active ? 2.4f : 1.7f);
        st.setColor(active ? accentCol : 0x99385575);
        c.drawPath(p, st);

        // Bright glowing chamfer corner highlight brackets (TL and BR)
        int brkCol = active ? accentCol : CYAN;
        float bl = Math.min(20f, (y1 - y0) * 0.30f);
        Path tl = new Path();
        tl.moveTo(x0, y0 + ch + bl * 0.55f);
        tl.lineTo(x0, y0 + ch);
        tl.lineTo(x0 + ch, y0);
        tl.lineTo(x0 + ch + bl, y0);
        drawGlowPath(c, tl, brkCol, 2.8f, 5f, 150);

        Path br = new Path();
        br.moveTo(x1 - ch - bl, y1);
        br.lineTo(x1 - ch, y1);
        br.lineTo(x1, y1 - ch);
        br.lineTo(x1, y1 - ch - bl * 0.55f);
        drawGlowPath(c, br, brkCol, 2.8f, 5f, 150);
    }

    /**
     * MK.II Multi-Ring Tactical Circular Gauge (Picture 03 / 04 / 10):
     * - Corner targeting brackets
     * - Outer precision radial ticks
     * - Segmented thick mechanical arc track + glowing active progress arc
     * - Inner glowing hairline halo ring + soft ambient center bloom
     */
    public static void drawTacticalMultiRing(Canvas c, float cx, float cy, float r,
                                             float frac, int accentCol, boolean activeGlow) {
        // 1. Corner targeting brackets
        float bx = r + 20f, by = r + 14f, bl = Math.max(10f, r * 0.16f);
        Paint brk = new Paint(Paint.ANTI_ALIAS_FLAG);
        brk.setStyle(Paint.Style.STROKE);
        brk.setStrokeWidth(1.6f);
        brk.setColor(0x664A6585);
        c.drawLine(cx - bx, cy - by + bl, cx - bx, cy - by, brk); c.drawLine(cx - bx, cy - by, cx - bx + bl, cy - by, brk);
        c.drawLine(cx + bx - bl, cy - by, cx + bx, cy - by, brk); c.drawLine(cx + bx, cy - by, cx + bx, cy - by + bl, brk);
        c.drawLine(cx - bx, cy + by - bl, cx - bx, cy + by, brk); c.drawLine(cx - bx, cy + by, cx - bx + bl, cy + by, brk);
        c.drawLine(cx + bx - bl, cy + by, cx + bx, cy + by, brk); c.drawLine(cx + bx, cy + by, cx + bx, cy + by - bl, brk);

        // 2. Subtle ambient radial halo behind ring
        if (activeGlow) {
            Paint amb = new Paint(Paint.ANTI_ALIAS_FLAG);
            amb.setShader(new RadialGradient(cx, cy, r + 16f,
                    new int[]{(accentCol & 0x00FFFFFF) | 0x2E000000, 0x00000000},
                    new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, r + 16f, amb);
        }

        // 3. Outer fine precision tick scale (48 ticks spanning 270 deg)
        Paint tick = new Paint(Paint.ANTI_ALIAS_FLAG);
        tick.setStrokeWidth(1.6f);
        for (int i = 0; i <= 36; i++) {
            double deg = 135.0 + (270.0 * i / 36.0);
            double rad = Math.toRadians(deg);
            float r0 = r + 4f;
            float r1 = r + (i % 6 == 0 ? 12f : 8f);
            tick.setColor(i % 6 == 0 ? ((accentCol & 0x00FFFFFF) | 0xBB000000) : 0x554E6888);
            c.drawLine(cx + (float) Math.cos(rad) * r0, cy + (float) Math.sin(rad) * r0,
                    cx + (float) Math.cos(rad) * r1, cy + (float) Math.sin(rad) * r1, tick);
        }

        // 4. Outer thick mechanical track arc (segmented look)
        RectF outerOval = new RectF(cx - r, cy - r, cx + r, cy + r);
        Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
        track.setStyle(Paint.Style.STROKE);
        track.setStrokeWidth(10f);
        track.setStrokeCap(Paint.Cap.BUTT);
        track.setColor(0xFF1A2B42);
        c.drawArc(outerOval, 135f, 270f, false, track);

        // 5. Middle inner mechanical track ring
        float rMid = r - 14f;
        RectF midOval = new RectF(cx - rMid, cy - rMid, cx + rMid, cy + rMid);
        Paint midTrack = new Paint(Paint.ANTI_ALIAS_FLAG);
        midTrack.setStyle(Paint.Style.STROKE);
        midTrack.setStrokeWidth(5f);
        midTrack.setColor(0x99243B57);
        c.drawArc(midOval, 135f, 270f, false, midTrack);

        // 6. Active glowing progress arc on outer track
        if (frac > 0.005f) {
            float sweep = Math.max(14f, 270f * Math.min(1f, frac));
            Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
            glow.setStyle(Paint.Style.STROKE);
            glow.setStrokeWidth(14f);
            glow.setStrokeCap(Paint.Cap.BUTT);
            glow.setColor((accentCol & 0x00FFFFFF) | 0x77000000);
            glow.setMaskFilter(new BlurMaskFilter(8f, BlurMaskFilter.Blur.NORMAL));
            c.drawArc(outerOval, 135f, sweep, false, glow);

            Paint active = new Paint(Paint.ANTI_ALIAS_FLAG);
            active.setStyle(Paint.Style.STROKE);
            active.setStrokeWidth(10f);
            active.setStrokeCap(Paint.Cap.BUTT);
            active.setColor(accentCol);
            c.drawArc(outerOval, 135f, sweep, false, active);
        }

        // 7. Inner obsidian core disc + crisp glowing inner ring halo
        float rCore = r - 20f;
        Paint disc = new Paint(Paint.ANTI_ALIAS_FLAG);
        disc.setColor(0xE8060B15);
        c.drawCircle(cx, cy, rCore, disc);

        Paint innerRing = new Paint(Paint.ANTI_ALIAS_FLAG);
        innerRing.setStyle(Paint.Style.STROKE);
        innerRing.setStrokeWidth(2.6f);
        innerRing.setColor(activeGlow ? accentCol : 0x77415E80);
        if (activeGlow) {
            Paint irGlow = new Paint(innerRing);
            irGlow.setStrokeWidth(5.5f);
            irGlow.setColor((accentCol & 0x00FFFFFF) | 0x66000000);
            irGlow.setMaskFilter(new BlurMaskFilter(5f, BlurMaskFilter.Blur.NORMAL));
            c.drawCircle(cx, cy, rCore, irGlow);
        }
        c.drawCircle(cx, cy, rCore, innerRing);
    }
}
