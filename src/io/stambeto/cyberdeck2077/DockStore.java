package io.stambeto.cyberdeck2077;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.provider.MediaStore;
import android.provider.Settings;

/** Persistent storage and smart app resolution for the 5-slot DOCK // CYBERDECK BAR widget. */
public final class DockStore {
    private static final String PREFS = "cyber_dock_prefs";
    private static final String KEY_PKG_PREFIX = "slot_pkg_";
    private static final String KEY_LBL_PREFIX = "slot_lbl_";
    private static final String KEY_ACTIVE_SLOT = "active_slot";

    public static final int SLOT_COUNT = 5;

    public static final String BUILTIN_PHONE    = "__BUILTIN_PHONE__";
    public static final String BUILTIN_BROWSER  = "__BUILTIN_BROWSER__";
    public static final String BUILTIN_MESSAGES = "__BUILTIN_MESSAGES__";
    public static final String BUILTIN_CAMERA   = "__BUILTIN_CAMERA__";
    public static final String BUILTIN_SETTINGS = "__BUILTIN_SETTINGS__";

    private static final String[] DEFAULT_PKGS = {
            BUILTIN_PHONE, BUILTIN_BROWSER, BUILTIN_MESSAGES, BUILTIN_CAMERA, BUILTIN_SETTINGS
    };
    private static final String[] DEFAULT_LABELS = {
            "PHONE", "BROWSER", "MESSAGES", "CAMERA", "SETTINGS"
    };

    private DockStore() {}

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static String slotPackage(Context ctx, int idx) {
        if (idx < 0 || idx >= SLOT_COUNT) return BUILTIN_SETTINGS;
        return prefs(ctx).getString(KEY_PKG_PREFIX + idx, DEFAULT_PKGS[idx]);
    }

    public static String slotLabel(Context ctx, int idx) {
        if (idx < 0 || idx >= SLOT_COUNT) return "APP";
        String lbl = prefs(ctx).getString(KEY_LBL_PREFIX + idx, DEFAULT_LABELS[idx]);
        return (lbl == null || lbl.trim().isEmpty()) ? DEFAULT_LABELS[idx] : lbl.trim().toUpperCase();
    }

    public static void setSlot(Context ctx, int idx, String pkg, String label) {
        if (idx < 0 || idx >= SLOT_COUNT) return;
        String cleanLabel = (label == null ? "" : label.trim().toUpperCase());
        if (cleanLabel.length() > 10) cleanLabel = cleanLabel.substring(0, 10).trim();
        prefs(ctx).edit()
                .putString(KEY_PKG_PREFIX + idx, pkg == null ? DEFAULT_PKGS[idx] : pkg)
                .putString(KEY_LBL_PREFIX + idx, cleanLabel.isEmpty() ? DEFAULT_LABELS[idx] : cleanLabel)
                .apply();
    }

    public static void resetDefaults(Context ctx) {
        SharedPreferences.Editor ed = prefs(ctx).edit();
        for (int i = 0; i < SLOT_COUNT; i++) {
            ed.putString(KEY_PKG_PREFIX + i, DEFAULT_PKGS[i]);
            ed.putString(KEY_LBL_PREFIX + i, DEFAULT_LABELS[i]);
        }
        ed.putInt(KEY_ACTIVE_SLOT, 0);
        ed.apply();
    }

    public static int activeSlot(Context ctx) {
        int s = prefs(ctx).getInt(KEY_ACTIVE_SLOT, 0);
        return (s < 0 || s >= SLOT_COUNT) ? 0 : s;
    }

    public static void setActiveSlot(Context ctx, int slot) {
        if (slot >= 0 && slot < SLOT_COUNT) {
            prefs(ctx).edit().putInt(KEY_ACTIVE_SLOT, slot).apply();
        }
    }

    public static boolean isBuiltin(String pkg) {
        return pkg != null && pkg.startsWith("__BUILTIN_");
    }

    public static Intent resolveLaunchIntent(Context ctx, int idx) {
        String pkg = slotPackage(ctx, idx);
        PackageManager pm = ctx.getPackageManager();

        if (BUILTIN_PHONE.equals(pkg)) {
            Intent dial = new Intent(Intent.ACTION_DIAL);
            dial.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            return dial;
        }
        if (BUILTIN_BROWSER.equals(pkg)) {
            Intent web = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com"));
            ResolveInfo ri = pm.resolveActivity(web, PackageManager.MATCH_DEFAULT_ONLY);
            if (ri != null && ri.activityInfo != null
                    && !"android".equals(ri.activityInfo.packageName)) {
                Intent launch = pm.getLaunchIntentForPackage(ri.activityInfo.packageName);
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                    return launch;
                }
            }
            for (String b : new String[]{"com.android.chrome", "com.brave.browser", "org.mozilla.firefox", "com.opera.gx"}) {
                Intent launch = pm.getLaunchIntentForPackage(b);
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                    return launch;
                }
            }
            web.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            return web;
        }
        if (BUILTIN_MESSAGES.equals(pkg)) {
            Intent msg = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING);
            msg.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (msg.resolveActivity(pm) != null) return msg;
            for (String m : new String[]{"com.google.android.apps.messaging", "com.viber.voip", "com.whatsapp"}) {
                Intent launch = pm.getLaunchIntentForPackage(m);
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                    return launch;
                }
            }
        }
        if (BUILTIN_CAMERA.equals(pkg)) {
            Intent cam = new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA);
            cam.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (cam.resolveActivity(pm) != null) return cam;
            for (String cPkg : new String[]{
                    "com.nothing.camera", "com.google.android.GoogleCamera",
                    "com.android.camera", "com.android.camera2",
                    "com.sec.android.app.camera", "com.oneplus.camera"}) {
                Intent launch = pm.getLaunchIntentForPackage(cPkg);
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                    return launch;
                }
            }
            return cam;
        }
        if (BUILTIN_SETTINGS.equals(pkg)) {
            Intent s = new Intent(Settings.ACTION_SETTINGS);
            s.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            return s;
        }

        if (pkg != null && !pkg.isEmpty() && !isBuiltin(pkg)) {
            Intent launch = pm.getLaunchIntentForPackage(pkg);
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                return launch;
            }
        }
        Intent fallback = new Intent(ctx, DockConfigActivity.class);
        fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return fallback;
    }
}
