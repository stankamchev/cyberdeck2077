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

public final class CyberStyle {
    public static final int BG_MAIN = 0xFF080A10;
    public static final int BG_DEEP = 0xFF040509;
    public static final int PANEL   = 0xFF111521;
    public static final int CONTROL = 0xFF293044;
    public static final int TEXT    = 0xFFF5F0D0;
    public static final int MUTED   = 0xFF9B987F;
    public static final int YELLOW  = 0xFFF2E600;
    public static final int CYAN    = 0xFF00E5FF;
    public static final int MAGENTA = 0xFFFF3EA5;
    public static final int RED     = 0xFFFF2D55;
    public static final int GREEN   = 0xFF91DB70;
    public static final int AMBER   = 0xFFFFB000;

    public static final String PREFS = "cyberdeck_prefs";
    public static final String KEY_CALLSIGN = "callsign";
    public static final String KEY_CITY = "city";
    public static final String KEY_LAT = "lat";
    public static final String KEY_LON = "lon";

    private CyberStyle() {}

    public static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static String callsign(Context ctx) {
        String s = prefs(ctx).getString(KEY_CALLSIGN, "STAMBETO");
        return (s == null || s.trim().isEmpty()) ? "STAMBETO" : s.trim().toUpperCase();
    }

    public static String city(Context ctx) {
        String s = prefs(ctx).getString(KEY_CITY, "BURGAS");
        return (s == null || s.trim().isEmpty()) ? "BURGAS" : s.trim().toUpperCase();
    }

    public static Typeface fontChakra(Context ctx) {
        try {
            return Typeface.createFromAsset(ctx.getAssets(), "fonts/ChakraPetch-Bold.ttf");
        } catch (Exception e) {
            return Typeface.DEFAULT_BOLD;
        }
    }

    public static Typeface fontRajdhani(Context ctx) {
        try {
            return Typeface.createFromAsset(ctx.getAssets(), "fonts/Rajdhani-Bold.ttf");
        } catch (Exception e) {
            return Typeface.DEFAULT_BOLD;
        }
    }

    public static Typeface fontMono(Context ctx) {
        try {
            return Typeface.createFromAsset(ctx.getAssets(), "fonts/Electrolize-Regular.ttf");
        } catch (Exception e) {
            return Typeface.MONOSPACE;
        }
    }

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

    public static void drawHudPanel(Canvas c, float w, float h, float pad, float ch, float strokeW) {
        float x0 = pad, y0 = pad, x1 = w - pad, y1 = h - pad;
        Path outer = chamferPathAsym(x0, y0, x1, y1, ch, ch);

        // Dark translucent-feel solid OLED card gradient
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setShader(new LinearGradient(0, y0, 0, y1, 0xF2121726, 0xF507090F, Shader.TileMode.CLAMP));
        c.drawPath(outer, fill);

        // Subtle CRT scanlines clipped inside panel
        c.save();
        c.clipPath(outer);
        Paint scan = new Paint();
        scan.setColor(0x0EFFFFFF);
        for (float y = y0; y < y1; y += 5f) {
            c.drawRect(x0, y, x1, y + 1.4f, scan);
        }
        // Subtle diagonal cyber grid sheen in top-right
        Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
        grid.setColor(0x18293044);
        grid.setStrokeWidth(1.2f);
        for (float x = x0 + 20f; x < x1 + h; x += 38f) {
            c.drawLine(x, y0, x - h * 0.6f, y1, grid);
        }
        c.restore();

        // Inner hairline rim in #293044
        Path inner = chamferPathAsym(x0 + strokeW * 2.2f, y0 + strokeW * 2.2f,
                x1 - strokeW * 2.2f, y1 - strokeW * 2.2f, ch * 0.7f, ch * 0.7f);
        Paint innerP = new Paint(Paint.ANTI_ALIAS_FLAG);
        innerP.setStyle(Paint.Style.STROKE);
        innerP.setStrokeWidth(1.5f);
        innerP.setColor(0x99293044);
        c.drawPath(inner, innerP);

        // Restrained 45° gradient border (#ff2d55 -> #f2e600)
        Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(strokeW);
        border.setShader(new LinearGradient(x0, y0, x1, y1, RED, YELLOW, Shader.TileMode.CLAMP));
        c.drawPath(outer, border);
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
        gp.setColor(MAGENTA);
        gp.setAlpha(135);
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
