package io.stambeto.cyberdeck2077;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.provider.Settings;
import org.json.JSONObject;

/**
 * Switches Android 12+ system-wide Material You (Monet) theme palettes via Settings.Secure
 * (theme_customization_overlay_packages) when WRITE_SECURE_SETTINGS is granted.
 */
final class SystemThemeManager {
    private static final String SETTING_KEY = "theme_customization_overlay_packages";

    static final String ID_CYBER_CYAN    = "cyber_cyan";
    static final String ID_CYBER_CRIMSON = "cyber_crimson";
    static final String ID_OS_MONO       = "os_mono";
    static final String ID_OS_WALLPAPER  = "os_wallpaper";

    private SystemThemeManager() { }

    static boolean canApplySystemTheme(Context ctx) {
        return ctx.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS)
                == PackageManager.PERMISSION_GRANTED;
    }

    /** Detects which preset currently matches Android's active system theme setting. */
    static String detectActiveTheme(Context ctx) {
        try {
            String raw = Settings.Secure.getString(ctx.getContentResolver(), SETTING_KEY);
            if (raw == null || raw.trim().isEmpty()) return ID_OS_WALLPAPER;
            JSONObject j = new JSONObject(raw);
            String style = j.optString("android.theme.customization.theme_style", "");
            String source = j.optString("android.theme.customization.color_source", "");
            String palette = j.optString("android.theme.customization.system_palette", "").toLowerCase();

            if ("MONOCHROMATIC".equalsIgnoreCase(style)) return ID_OS_MONO;
            if ("home_wallpaper".equalsIgnoreCase(source) || "lock_wallpaper".equalsIgnoreCase(source)) {
                return ID_OS_WALLPAPER;
            }
            if ("00e5ff".equals(palette)) return ID_CYBER_CYAN;
            if ("ff2d55".equals(palette)) return ID_CYBER_CRIMSON;
        } catch (Exception ignored) { }
        return "";
    }

    static String displayName(String id) {
        if (ID_CYBER_CYAN.equals(id)) return "CYBERDECK // CYAN (#00E5FF)";
        if (ID_CYBER_CRIMSON.equals(id)) return "CYBERDECK // CRIMSON (#FF2D55)";
        if (ID_OS_MONO.equals(id)) return "OS // MONOCHROME (B&W)";
        if (ID_OS_WALLPAPER.equals(id)) return "OS // WALLPAPER (DYNAMIC)";
        return "CUSTOM / SYSTEM";
    }

    /** Applies one of the Cyberdeck or OS default themes across Android SystemUI & Material You apps. */
    static boolean applyTheme(Context ctx, String themeId) {
        if (!canApplySystemTheme(ctx)) return false;
        try {
            JSONObject j = new JSONObject();
            j.put("android.theme.customization.color_both", "1");
            j.put("_applied_timestamp", System.currentTimeMillis());

            if (ID_CYBER_CYAN.equals(themeId)) {
                j.put("android.theme.customization.color_source", "preset");
                j.put("android.theme.customization.system_palette", "00e5ff");
                j.put("android.theme.customization.accent_color", "00e5ff");
                j.put("android.theme.customization.theme_style", "VIBRANT");
            } else if (ID_CYBER_CRIMSON.equals(themeId)) {
                j.put("android.theme.customization.color_source", "preset");
                j.put("android.theme.customization.system_palette", "ff2d55");
                j.put("android.theme.customization.accent_color", "ff2d55");
                j.put("android.theme.customization.theme_style", "VIBRANT");
            } else if (ID_OS_MONO.equals(themeId)) {
                // Restores clean Nothing OS / Android Black & White Monochrome theme
                j.put("android.theme.customization.color_source", "preset");
                j.put("android.theme.customization.system_palette", "1b1b1b");
                j.put("android.theme.customization.accent_color", "1b1b1b");
                j.put("android.theme.customization.theme_style", "MONOCHROMATIC");
            } else {
                // Restores standard Android dynamic wallpaper palette (Pixel / Samsung / OnePlus / Nothing)
                j.put("android.theme.customization.color_source", "home_wallpaper");
                j.put("android.theme.customization.theme_style", "TONAL_SPOT");
            }

            return Settings.Secure.putString(ctx.getContentResolver(), SETTING_KEY, j.toString());
        } catch (Exception e) {
            return false;
        }
    }

    static void openSystemWallpaperStyleSettings(Activity act) {
        Intent[] tries = {
            new Intent(Intent.ACTION_SET_WALLPAPER),
            new Intent(Settings.ACTION_DISPLAY_SETTINGS),
            new Intent(Settings.ACTION_SETTINGS)
        };
        for (Intent i : tries) {
            try {
                act.startActivity(i);
                return;
            } catch (Exception ignored) { }
        }
    }
}
