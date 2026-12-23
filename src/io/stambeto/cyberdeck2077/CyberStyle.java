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
    // Authentic Cyberpunk 2077 UI Palette Tokens (in-game main_colors.inkstyle + Kiroshi Optic)
    public static final int BG_MAIN      = 0xFF080B12; // In-game Journal deep navy-black
    public static final int BG_DEEP      = 0xFF05070C;
    public static final int PANEL        = 0xFF0E1420;
    public static final int CONTROL      = 0xFF233248;
    public static final int TEXT         = 0xFFEBF4FA; // High-contrast (>14:1 on #080B12)
    public static final int MUTED        = 0xFFA9B4C8;
    public static final int OFF_UI       = 0xFF6B7488;
    public static final int YELLOW       = 0xFFFCEE0A; // Authentic Cyber Yellow (active/objective highlight)
    public static final int CYAN         = 0xFF5EF6FF; // Authentic In-Game Journal Cyan (softer than #00FFFF)
    public static final int MAGENTA      = 0xFFE05AA0; // In-Game Faction Magenta
    public static final int RED          = 0xFFEC6458; // Authentic In-Game Coral Red (alerts only; no eye strain)
    public static final int GREEN        = 0xFF1DB866; // Authentic In-Game Danger:Low / Street Cred Green
    public static final int AMBER        = 0xFFF0B429; // Warm warning gold
    public static final int TEAL_FRAME   = 0xFF50949D; // Authentic Muted HUD Teal structural border
    public static final int MAROON_FRAME = 0xFF7C2626; // Authentic In-Game Journal Maroon structural border

    public static final int PALETTE_KIROSHI = 0; // Default: Muted HUD Teal (#50949D) & Slate
    public static final int PALETTE_JOURNAL = 1; // In-Game V's Journal: Dimmed Maroon (#7C2626) & Coral

    public static final String KEY_WIDGET_PALETTE = "widget_palette";
    private static volatile int activePalette = PALETTE_KIROSHI;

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
    private static volatile Typeface cachedMono;

    private CyberStyle() {}

    public static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static int getWidgetPalette(Context ctx) {
        if (ctx != null) {
            int p = prefs(ctx).getInt(KEY_WIDGET_PALETTE, PALETTE_KIROSHI);
            activePalette = (p == PALETTE_JOURNAL) ? PALETTE_JOURNAL : PALETTE_KIROSHI;
        }
        return activePalette;
    }

    public static void syncPalette(Context ctx) {
        getWidgetPalette(ctx);
    }

    public static void setWidgetPalette(Context ctx, int paletteId) {
        int clean = (paletteId == PALETTE_JOURNAL) ? PALETTE_JOURNAL : PALETTE_KIROSHI;
        activePalette = clean;
        if (ctx != null) {
            prefs(ctx).edit().putInt(KEY_WIDGET_PALETTE, clean).apply();
        }
    }

    public static boolean isJournalPalette() {
        return activePalette == PALETTE_JOURNAL;
    }

    /** Quiet structural frame stroke color (never competes with foreground data). */
    public static int frameBorderColor() {
        return isJournalPalette() ? 0xCC913337 : 0xA650949D;
    }

    /** Subtle structural chamfer corner accent color. */
    public static int frameCornerAccentColor() {
        return isJournalPalette() ? 0xDDCD5850 : 0xCC5EF6FF;
    }

    /** Quiet decorative stripe tone (separated from real alert red so stripes never cause fatigue). */
    public static int quietStripeColor() {
        return isJournalPalette() ? 0x809E3A3C : 0x6B50949D;
    }

    /** High-priority active highlight (soft cyan in Kiroshi, cyber yellow in V's Journal). */
    public static int activeHighlightColor() {
        return isJournalPalette() ? YELLOW : CYAN;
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

    /** Formats local UTC offset cleanly, preserving half-hour and 45-min zones (e.g. UTC+05:30, UTC+05:45). */
    public static String formatUtcOffset(long utcMs) {
        int offMin = java.util.TimeZone.getDefault().getOffset(utcMs) / 60000;
        String sign = offMin >= 0 ? "+" : "-";
        int absMin = Math.abs(offMin);
        int h = absMin / 60;
        int m = absMin % 60;
        if (m == 0) {
            return String.format(java.util.Locale.US, "UTC%s%02d", sign, h);
        }
        return String.format(java.util.Locale.US, "UTC%s%02d:%02d", sign, h, m);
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

    // Legacy aliases + authentic monospace telemetry pairing (Rajdhani headers + Mono telemetry)
    public static Typeface fontChakra(Context ctx) { return fontBold(ctx); }
    public static Typeface fontRajdhani(Context ctx) { return fontBold(ctx); }
    public static Typeface fontMono(Context ctx) {
        Typeface tf = cachedMono;
        if (tf != null) return tf;
        try {
            tf = Typeface.createFromAsset(ctx.getAssets(), "fonts/CyberMono-Medium.ttf");
            cachedMono = tf;
            return tf;
        } catch (Exception e) {
            return Typeface.MONOSPACE;
        }
    }

    /** Asymmetric 45-degree Cyberpunk 2077 chamfer (Top-Left + Bottom-Right cut, Top-Right + Bottom-Left 90°). */
    public static Path chamferPath(float x0, float y0, float x1, float y1, float ch) {
        return chamferPathAsym(x0, y0, x1, y1, ch, ch);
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

    /** Clean asymmetric 2-corner chamfered HUD frame (low-fatigue hairline border). */
    public static void drawHudPanel(Canvas c, float w, float h, float pad, float ch, float strokeW) {
        drawHudPanelMk2(c, w, h, pad, ch);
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
        hp.setTypeface(fontBold(ctx));
        hp.setTextSize(textSize);
        hp.setLetterSpacing(0.06f);

        float padX = 32f;
        float rightCursor = w - padX;
        float midY = baselineY - textSize * 0.30f;

        // 1. Optional right-aligned mono status text
        if (statusText != null && !statusText.isEmpty()) {
            hp.setTextAlign(Paint.Align.RIGHT);
            hp.setTypeface(fontMono(ctx));
            hp.setTextSize(Math.max(14f, textSize - 6f));
            hp.setColor(statusColor);
            c.drawText(statusText, rightCursor, baselineY, hp);
            rightCursor -= hp.measureText(statusText) + 12f;
        }

        // 2. Optional glowing status dot
        if (drawDot) {
            float r = 4.8f;
            drawGlowDot(c, rightCursor - r, midY, r, dotColor, 10f);
            rightCursor -= (r * 2f + 14f);
        }

        // 3. Optional right-aligned quiet structural hazard stripes
        if (drawStripes) {
            float stripeW = w >= 720f ? 84f : 56f;
            float sx0 = rightCursor - stripeW;
            if (sx0 > w * 0.44f) {
                drawHazardStripes(c, sx0, midY - 5f, rightCursor, midY + 5f, quietStripeColor(), 7.0f);
                rightCursor = sx0 - 14f;
            }
        }

        // 4. Left-aligned glowing Cyan Rajdhani Bold title (clamped to never collide)
        hp.setTypeface(fontBold(ctx));
        hp.setTextAlign(Paint.Align.LEFT);
        hp.setTextSize(textSize);
        float maxTitleW = Math.max(80f, rightCursor - padX);
        String out = title == null ? "" : title;
        if (hp.measureText(out) > maxTitleW) {
            while (out.length() > 1 && hp.measureText(out + "…") > maxTitleW) {
                out = out.substring(0, out.length() - 1);
            }
            out = out + "…";
        }
        drawNeonText(c, out, padX, baselineY, hp, CYAN, CYAN, 11f, 5f, 130, 165);

        // 5. Clean hairline divider
        if (drawDivider) {
            Paint div = new Paint();
            div.setColor(0x5550949D);
            c.drawRect(28f, dividerY, w - 28f, dividerY + 1.6f, div);
        }
    }

    public static void drawHazardStripes(Canvas c, float x0, float y0, float x1, float y1, int color, float stripeW) {
        // Tone down decorative stripes to the active palette's quiet structural shade so they never
        // fight foreground telemetry or impersonate real warning alerts.
        int quietCol = quietStripeColor();
        c.save();
        c.clipRect(new RectF(x0, y0, x1, y1));
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(quietCol);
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

    /**
     * Crisp 2-pass holographic text glow:
     * - Headings & primary values (>= 19px): luminous wide halo + tight core + crisp text
     * - Tiny micro-captions (< 19px): razor-sharp unblurred text for all-day legibility
     */
    public static void drawNeonText(Canvas c, String text, float x, float y, Paint base,
                                    int coreCol, int glowCol, float wideR, float tightR,
                                    int wideAlpha, int tightAlpha) {
        float sz = base.getTextSize();
        if (sz >= 19f) {
            if (wideR > 0.5f && wideAlpha > 0) {
                int wa = Math.min(200, Math.round(wideAlpha * 0.85f));
                Paint wg = new Paint(base);
                wg.setColor((glowCol & 0x00FFFFFF) | ((wa & 0xFF) << 24));
                wg.setMaskFilter(new BlurMaskFilter(wideR * 0.90f, BlurMaskFilter.Blur.NORMAL));
                c.drawText(text, x, y, wg);
            }
            if (tightR > 0.5f && tightAlpha > 0) {
                int ta = Math.min(220, Math.round(tightAlpha * 0.88f));
                Paint tg = new Paint(base);
                tg.setColor((glowCol & 0x00FFFFFF) | ((ta & 0xFF) << 24));
                tg.setMaskFilter(new BlurMaskFilter(tightR * 0.90f, BlurMaskFilter.Blur.NORMAL));
                c.drawText(text, x, y, tg);
            }
        }
        base.setColor(coreCol);
        c.drawText(text, x, y, base);
    }

    /** Crisp holographic glow stroke around any Path (for weather icons, rings, wireframes, active states). */
    public static void drawGlowPath(Canvas c, Path path, int color, float coreStroke, float glowRadius, int glowAlpha) {
        if (glowRadius > 0.5f && glowAlpha > 0) {
            int ga = Math.min(210, Math.round(glowAlpha * 0.86f));
            Paint gp = new Paint(Paint.ANTI_ALIAS_FLAG);
            gp.setStyle(Paint.Style.STROKE);
            gp.setStrokeWidth(coreStroke + glowRadius * 0.42f);
            gp.setStrokeJoin(Paint.Join.MITER);
            gp.setColor((color & 0x00FFFFFF) | ((ga & 0xFF) << 24));
            gp.setMaskFilter(new BlurMaskFilter(glowRadius * 0.88f, BlurMaskFilter.Blur.NORMAL));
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

    /** Recessed asymmetric dark-glass sub-panel with calm hairline border (subtle aura only when active). */
    public static void drawGlassCard(Canvas c, float x0, float y0, float x1, float y1, float ch,
                                     int topFill, int botFill, int borderColor, float borderW,
                                     boolean neonGlow, int glowColor) {
        float cCut = Math.min(ch, 14f);
        Path card = chamferPathAsym(x0, y0, x1, y1, cCut, cCut);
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
                    new int[]{(glowColor & 0x00FFFFFF) | 0x20000000, 0x00000000},
                    new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(x0, y0, x1, y1, bloom);
            c.restore();
            drawGlowPath(c, card, borderColor, Math.min(borderW, 2.0f), 5f, 85);
        } else {
            Paint st = new Paint(Paint.ANTI_ALIAS_FLAG);
            st.setStyle(Paint.Style.STROKE);
            st.setStrokeWidth(Math.min(borderW, 1.5f));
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
     * Authentic Cyberpunk 2077 Low-Fatigue HUD Frame:
     * - Full edge-to-edge box fill (p = 2.0px) — zero wasted space around widgets!
     * - Bold asymmetric 45° diagonal chamfers on Top-Left & Bottom-Right (22..30px cuts)
     * - Deep high-opacity navy-black glass (#080B12) with whisper-subtle scanlines
     * - Single crisp 1.8px hairline structural border in active palette tone:
     *     • Kiroshi Optic Slate: Muted HUD Teal (#50949D)
     *     • V's Journal Maroon : Dimmed Maroon (#7C2626)
     */
    public static void drawHudPanelMk2(Canvas c, float w, float h, float pad, float ch) {
        float p = 2.0f;
        float x0 = p, y0 = p, x1 = w - p, y1 = h - p;
        float corner = Math.max(22f, Math.min(30f, Math.min(w, h) * 0.085f));
        Path outer = chamferPathAsym(x0, y0, x1, y1, corner, corner);

        boolean journal = isJournalPalette();

        // 1. Deep navy-black glass backing (#080B12 — high opacity to stop wallpaper streaks bleeding through)
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setShader(new LinearGradient(0, y0, 0, y1,
                journal ? 0xF20C0A10 : 0xF2080C14,
                journal ? 0xF707060B : 0xF7060910,
                Shader.TileMode.CLAMP));
        c.drawPath(outer, fill);

        // 2. Whisper-subtle horizontal optic scanlines only
        c.save();
        c.clipPath(outer);
        Paint scan = new Paint();
        scan.setColor(0x05FFFFFF);
        for (float y = y0; y < y1; y += 6f) {
            c.drawRect(x0, y, x1, y + 1.1f, scan);
        }
        Paint topSheen = new Paint(Paint.ANTI_ALIAS_FLAG);
        topSheen.setShader(new LinearGradient(0, y0, 0, y0 + Math.min(54f, h * 0.18f),
                journal ? 0x167C2626 : 0x1650949D, 0x00000000, Shader.TileMode.CLAMP));
        c.drawRect(x0, y0, x1, y0 + Math.min(54f, h * 0.18f), topSheen);
        c.restore();

        // 3. Single crisp 1.8px structural hairline border (NO red/cyan clash!)
        Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(1.8f);
        border.setStrokeJoin(Paint.Join.MITER);
        border.setColor(frameBorderColor());
        c.drawPath(outer, border);

        // 4. Clean architectural chamfer accent lips ONLY on Top-Left & Bottom-Right 45° cut corners
        float leg = Math.min(28f, Math.min(w, h) * 0.14f);
        Paint lip = new Paint(Paint.ANTI_ALIAS_FLAG);
        lip.setStyle(Paint.Style.STROKE);
        lip.setStrokeWidth(2.6f);
        lip.setStrokeCap(Paint.Cap.SQUARE);
        lip.setColor(frameCornerAccentColor());

        Path tl = new Path();
        tl.moveTo(x0, y0 + corner + leg * 0.65f);
        tl.lineTo(x0, y0 + corner);
        tl.lineTo(x0 + corner, y0);
        tl.lineTo(x0 + corner + leg, y0);
        c.drawPath(tl, lip);

        Path br = new Path();
        br.moveTo(x1 - corner - leg, y1);
        br.lineTo(x1 - corner, y1);
        br.lineTo(x1, y1 - corner);
        br.lineTo(x1, y1 - corner - leg * 0.65f);
        c.drawPath(br, lip);

        // 5. Crisp 90° precision corner ticks at Top-Right & Bottom-Left (accentuates asymmetry!)
        Paint tick = new Paint(Paint.ANTI_ALIAS_FLAG);
        tick.setStyle(Paint.Style.STROKE);
        tick.setStrokeWidth(1.5f);
        tick.setColor(journal ? 0x77943A3C : 0x7750949D);
        float tk = 11f;
        c.drawLine(x1 - 7f - tk, y0 + 7f, x1 - 7f, y0 + 7f, tick);
        c.drawLine(x1 - 7f, y0 + 7f, x1 - 7f, y0 + 7f + tk, tick);
        c.drawLine(x0 + 7f, y1 - 7f - tk, x0 + 7f, y1 - 7f, tick);
        c.drawLine(x0 + 7f, y1 - 7f, x0 + 7f + tk, y1 - 7f, tick);
    }

    /**
     * Clean asymmetric chamfered button with quiet resting border and clear active highlight.
     */
    public static void drawMk2Button(Canvas c, float x0, float y0, float x1, float y1, float ch,
                                     boolean active, int accentCol) {
        float cCut = Math.min(ch, 12f);
        Path p = chamferPathAsym(x0, y0, x1, y1, cCut, cCut);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setShader(new LinearGradient(x0, y0, x0, y1,
                active ? 0xE60E2230 : 0xDF0B111C,
                active ? 0xEC07121C : 0xE6070B12,
                Shader.TileMode.CLAMP));
        c.drawPath(p, bg);

        Paint st = new Paint(Paint.ANTI_ALIAS_FLAG);
        st.setStyle(Paint.Style.STROKE);
        st.setStrokeWidth(active ? 2.0f : 1.4f);
        st.setColor(active ? accentCol : frameBorderColor());
        c.drawPath(p, st);

        if (active) {
            float bl = Math.min(18f, (y1 - y0) * 0.28f);
            Paint lip = new Paint(Paint.ANTI_ALIAS_FLAG);
            lip.setStyle(Paint.Style.STROKE);
            lip.setStrokeWidth(2.4f);
            lip.setColor(accentCol);
            Path tl = new Path();
            tl.moveTo(x0, y0 + cCut + bl * 0.55f);
            tl.lineTo(x0, y0 + cCut);
            tl.lineTo(x0 + cCut, y0);
            tl.lineTo(x0 + cCut + bl, y0);
            c.drawPath(tl, lip);
        }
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
