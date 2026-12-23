package io.stambeto.cyberdeck2077;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.PowerManager;
import android.os.Process;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Computes accurate daily screen time, Top 3 apps, and vs-yesterday delta from Android UsageStatsManager. */
final class NeuralLoadStats {
    static final String PREFS = "cyberdeck_neural_load";
    static final String KEY_LIMIT_HOURS = "dailyLimitHours";
    static final int DEFAULT_LIMIT_HOURS = 5;

    static final class AppUsage {
        final String pkg;
        final String label;
        final long durationMs;

        AppUsage(String pkg, String label, long durationMs) {
            this.pkg = pkg;
            this.label = label;
            this.durationMs = durationMs;
        }
    }

    static final class Snapshot {
        final boolean hasPermission;
        final long todayTotalMs;
        final long yesterdayComparableMs;
        final long limitMs;
        final int vsYesterdayPct; // Integer.MIN_VALUE if no yesterday baseline
        final List<AppUsage> topApps;

        Snapshot(boolean hasPermission, long todayTotalMs, long yesterdayComparableMs,
                 long limitMs, int vsYesterdayPct, List<AppUsage> topApps) {
            this.hasPermission = hasPermission;
            this.todayTotalMs = todayTotalMs;
            this.yesterdayComparableMs = yesterdayComparableMs;
            this.limitMs = limitMs;
            this.vsYesterdayPct = vsYesterdayPct;
            this.topApps = topApps;
        }
    }

    private NeuralLoadStats() { }

    static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static int dailyLimitHours(Context ctx) {
        int h = prefs(ctx).getInt(KEY_LIMIT_HOURS, DEFAULT_LIMIT_HOURS);
        return Math.max(1, Math.min(16, h));
    }

    static void setDailyLimitHours(Context ctx, int hours) {
        prefs(ctx).edit().putInt(KEY_LIMIT_HOURS, Math.max(1, Math.min(16, hours))).apply();
    }

    static boolean hasUsageStatsPermission(Context ctx) {
        try {
            AppOpsManager appOps = (AppOpsManager) ctx.getSystemService(Context.APP_OPS_SERVICE);
            if (appOps == null) return false;
            int mode = appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(), ctx.getPackageName());
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (Exception e) {
            return false;
        }
    }

    static Snapshot collect(Context ctx) {
        long limitMs = dailyLimitHours(ctx) * 3600L * 1000L;
        if (!hasUsageStatsPermission(ctx)) {
            return new Snapshot(false, 0L, 0L, limitMs, Integer.MIN_VALUE, new ArrayList<AppUsage>());
        }

        UsageStatsManager usm = (UsageStatsManager) ctx.getSystemService(Context.USAGE_STATS_SERVICE);
        if (usm == null) {
            return new Snapshot(true, 0L, 0L, limitMs, Integer.MIN_VALUE, new ArrayList<AppUsage>());
        }

        long now = System.currentTimeMillis();
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        long todayStart = cal.getTimeInMillis();
        long elapsedToday = Math.max(60L * 1000L, now - todayStart);
        long yesterdayStart = todayStart - 24L * 3600L * 1000L;
        long yesterdaySameTime = yesterdayStart + elapsedToday;

        Set<String> homePackages = buildHomePackages(ctx);
        Set<String> excluded = buildExcludedPackages(ctx, homePackages);
        PackageManager pm = ctx.getPackageManager();
        Set<String> launchableCache = new HashSet<String>();
        Set<String> nonLaunchableCache = new HashSet<String>();

        PowerManager power = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
        boolean interactiveNow = power == null || power.isInteractive();

        Map<String, Long> todayPerPkg = sumForegroundEvents(
                usm, todayStart, now, interactiveNow, homePackages, excluded, pm, launchableCache, nonLaunchableCache);
        reconcileWithDailyStats(
                usm, todayPerPkg, todayStart, now, excluded, pm, launchableCache, nonLaunchableCache);

        Map<String, Long> yestPerPkg = sumForegroundEvents(
                usm, yesterdayStart, yesterdaySameTime, true, homePackages, excluded, pm, launchableCache, nonLaunchableCache);

        long todayTotal = 0L;
        for (Long v : todayPerPkg.values()) todayTotal += v;

        long yestTotal = 0L;
        for (Long v : yestPerPkg.values()) yestTotal += v;

        // If early in the day and yesterday at the same clock hour had < 5m, fall back to full yesterday prorated
        int deltaPct = Integer.MIN_VALUE;
        if (yestTotal >= 5L * 60L * 1000L) {
            deltaPct = (int) Math.round(((todayTotal - yestTotal) * 100.0) / (double) yestTotal);
            deltaPct = Math.max(-99, Math.min(999, deltaPct));
        }

        List<Map.Entry<String, Long>> sorted = new ArrayList<Map.Entry<String, Long>>(todayPerPkg.entrySet());
        Collections.sort(sorted, new Comparator<Map.Entry<String, Long>>() {
            @Override public int compare(Map.Entry<String, Long> a, Map.Entry<String, Long> b) {
                return Long.compare(b.getValue(), a.getValue());
            }
        });

        List<AppUsage> top = new ArrayList<AppUsage>();
        for (int i = 0; i < sorted.size() && top.size() < 3; i++) {
            Map.Entry<String, Long> e = sorted.get(i);
            if (e.getValue() < 30L * 1000L) continue;
            String label = resolveAppLabel(pm, e.getKey());
            top.add(new AppUsage(e.getKey(), label, e.getValue()));
        }

        return new Snapshot(true, todayTotal, yestTotal, limitMs, deltaPct, top);
    }

    private static final String PKG_GOOGLE_APP = "com.google.android.googlequicksearchbox";
    private static final String PKG_GEMINI     = "com.google.android.apps.bard";

    private static String normalizePkgKey(String pkg, String cls) {
        if (PKG_GOOGLE_APP.equals(pkg) && cls != null && cls.toLowerCase(Locale.US).contains("robin")) {
            return PKG_GEMINI;
        }
        return pkg;
    }

    static final class SimpleEvent {
        final String pkg;
        final String cls;
        final int type;
        final long ts;

        SimpleEvent(String pkg, String cls, int type, long ts) {
            this.pkg = pkg;
            this.cls = cls;
            this.type = type;
            this.ts = ts;
        }
    }

    interface PackageChecker {
        boolean isTracked(String pkg);
    }

    private static Map<String, Long> sumForegroundEvents(UsageStatsManager usm, long startMs, long endMs,
                                                         boolean interactiveAtEnd,
                                                         Set<String> homePackages, Set<String> excluded,
                                                         final PackageManager pm,
                                                         final Set<String> launchableCache,
                                                         final Set<String> nonLaunchableCache) {
        if (endMs <= startMs) return new HashMap<String, Long>();

        // Look back up to 8h before startMs so long evening sessions crossing midnight are seeded accurately,
        // while every accumulated interval is strictly clipped to [startMs, endMs].
        long queryStart = Math.max(0L, startMs - 8L * 3600L * 1000L);
        UsageEvents events = usm.queryEvents(queryStart, endMs);
        if (events == null) return new HashMap<String, Long>();

        List<SimpleEvent> list = new ArrayList<SimpleEvent>();
        UsageEvents.Event ev = new UsageEvents.Event();
        while (events.hasNextEvent()) {
            events.getNextEvent(ev);
            int type = ev.getEventType();
            if (type == UsageEvents.Event.ACTIVITY_RESUMED
                    || type == UsageEvents.Event.ACTIVITY_PAUSED
                    || type == UsageEvents.Event.SCREEN_INTERACTIVE
                    || type == UsageEvents.Event.SCREEN_NON_INTERACTIVE
                    || type == UsageEvents.Event.KEYGUARD_SHOWN
                    || type == UsageEvents.Event.KEYGUARD_HIDDEN
                    || type == UsageEvents.Event.DEVICE_SHUTDOWN) {
                list.add(new SimpleEvent(ev.getPackageName(), ev.getClassName(), type, ev.getTimeStamp()));
            }
        }

        final Set<String> ex = excluded;
        return aggregateEvents(list, startMs, endMs, interactiveAtEnd, homePackages, new PackageChecker() {
            @Override public boolean isTracked(String pkg) {
                return isTrackedUserApp(pkg, ex, pm, launchableCache, nonLaunchableCache);
            }
        });
    }

    /** Pure-Java event aggregator supporting multi-hour sessions, multi-resume overlays, and brief screen dim/wake. */
    static Map<String, Long> aggregateEvents(List<SimpleEvent> events, long startMs, long endMs,
                                             boolean interactiveAtEnd, Set<String> homePackages,
                                             PackageChecker checker) {
        Map<String, Long> totals = new HashMap<String, Long>();
        if (events == null || endMs <= startMs) return totals;

        String activeKey = null;
        String activeClass = null;
        long activeSince = -1L;

        String suspendedKey = null;
        String suspendedClass = null;

        String lastPausedKey = null;
        String lastPausedClass = null;
        long lastPausedAt = -1L;

        boolean screenInteractive = true;
        boolean keyguardShown = false;

        for (SimpleEvent ev : events) {
            String rawPkg = ev.pkg;
            String cls = ev.cls;
            int type = ev.type;
            long ts = ev.ts;

            if (type == UsageEvents.Event.ACTIVITY_RESUMED) {
                if (rawPkg != null && homePackages != null && homePackages.contains(rawPkg)) {
                    // User returned to Home launcher -> end foreground session cleanly
                    if (activeKey != null && activeSince >= 0L && ts > activeSince) {
                        addClippedDuration(totals, activeKey, activeSince, ts, startMs, endMs);
                    }
                    activeKey = null;
                    activeClass = null;
                    activeSince = -1L;
                    suspendedKey = null;
                    suspendedClass = null;
                    lastPausedKey = null;
                    lastPausedClass = null;
                    lastPausedAt = -1L;
                } else if (checker.isTracked(rawPkg)) {
                    if (activeKey != null && activeSince >= 0L && ts > activeSince) {
                        addClippedDuration(totals, activeKey, activeSince, ts, startMs, endMs);
                    }
                    activeKey = normalizePkgKey(rawPkg, cls);
                    activeClass = cls;
                    activeSince = ts;
                    suspendedKey = null;
                    suspendedClass = null;
                    lastPausedKey = null;
                    lastPausedClass = null;
                    lastPausedAt = -1L;
                    screenInteractive = true;
                }
                // Non-tracked transient overlays (autofill, biometric/permission dialog, PiP, share sheet)
                // intentionally leave activeKey intact under Android 10+ multi-resume.
            } else if (type == UsageEvents.Event.SCREEN_NON_INTERACTIVE) {
                if (activeKey != null && activeSince >= 0L && ts > activeSince) {
                    addClippedDuration(totals, activeKey, activeSince, ts, startMs, endMs);
                    suspendedKey = activeKey;
                    suspendedClass = activeClass;
                } else if (suspendedKey == null && lastPausedKey != null && ts - lastPausedAt <= 2500L) {
                    suspendedKey = lastPausedKey;
                    suspendedClass = lastPausedClass;
                }
                activeKey = null;
                activeClass = null;
                activeSince = -1L;
                screenInteractive = false;
            } else if (type == UsageEvents.Event.KEYGUARD_SHOWN) {
                if (activeKey != null && activeSince >= 0L && ts > activeSince) {
                    addClippedDuration(totals, activeKey, activeSince, ts, startMs, endMs);
                    suspendedKey = activeKey;
                    suspendedClass = activeClass;
                } else if (suspendedKey == null && lastPausedKey != null && ts - lastPausedAt <= 2500L) {
                    suspendedKey = lastPausedKey;
                    suspendedClass = lastPausedClass;
                }
                activeKey = null;
                activeClass = null;
                activeSince = -1L;
                keyguardShown = true;
            } else if (type == UsageEvents.Event.DEVICE_SHUTDOWN) {
                if (activeKey != null && activeSince >= 0L && ts > activeSince) {
                    addClippedDuration(totals, activeKey, activeSince, ts, startMs, endMs);
                }
                activeKey = null;
                activeClass = null;
                activeSince = -1L;
                suspendedKey = null;
                suspendedClass = null;
                lastPausedKey = null;
                lastPausedClass = null;
                lastPausedAt = -1L;
                screenInteractive = false;
            } else if (type == UsageEvents.Event.SCREEN_INTERACTIVE) {
                screenInteractive = true;
                if (!keyguardShown && activeKey == null && suspendedKey != null) {
                    activeKey = suspendedKey;
                    activeClass = suspendedClass;
                    activeSince = ts;
                    suspendedKey = null;
                    suspendedClass = null;
                }
            } else if (type == UsageEvents.Event.KEYGUARD_HIDDEN) {
                keyguardShown = false;
                if (screenInteractive && activeKey == null && suspendedKey != null) {
                    activeKey = suspendedKey;
                    activeClass = suspendedClass;
                    activeSince = ts;
                    suspendedKey = null;
                    suspendedClass = null;
                }
            } else if (type == UsageEvents.Event.ACTIVITY_PAUSED) {
                String evKey = normalizePkgKey(rawPkg, cls);
                boolean sameActivity = activeKey != null && activeKey.equals(evKey)
                        && (activeClass == null || cls == null || activeClass.equals(cls));
                if (sameActivity && activeSince >= 0L && ts > activeSince) {
                    addClippedDuration(totals, activeKey, activeSince, ts, startMs, endMs);
                    lastPausedKey = activeKey;
                    lastPausedClass = activeClass;
                    lastPausedAt = ts;
                    activeKey = null;
                    activeClass = null;
                    activeSince = -1L;
                }
            }
        }

        // Credit any still-open foreground session up to endMs — never drop sessions >= 2h!
        if (activeKey != null && activeSince >= 0L && endMs > activeSince) {
            if (screenInteractive && !keyguardShown && interactiveAtEnd) {
                addClippedDuration(totals, activeKey, activeSince, endMs, startMs, endMs);
            } else if (screenInteractive && !keyguardShown) {
                // Screen is currently off without a flushed SCREEN_NON_INTERACTIVE event: cap conservatively instead of dropping
                long cappedEnd = Math.min(endMs, activeSince + 2L * 3600L * 1000L);
                addClippedDuration(totals, activeKey, activeSince, cappedEnd, startMs, endMs);
            }
        }
        return totals;
    }

    /**
     * Reconciles event-derived durations against UsageStatsManager INTERVAL_DAILY buckets as a floor,
     * guarding bucket timestamps so yesterday's usage is never merged into today.
     */
    private static void reconcileWithDailyStats(UsageStatsManager usm, Map<String, Long> totals,
                                                long startMs, long endMs, Set<String> excluded,
                                                PackageManager pm, Set<String> launchableCache,
                                                Set<String> nonLaunchableCache) {
        try {
            List<UsageStats> stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startMs, endMs);
            if (stats == null || stats.isEmpty()) return;
            long windowLen = Math.max(0L, endMs - startMs);
            Map<String, Long> dailyFloor = new HashMap<String, Long>();
            for (UsageStats u : stats) {
                if (u == null) continue;
                String pkg = u.getPackageName();
                if (!isTrackedUserApp(pkg, excluded, pm, launchableCache, nonLaunchableCache)) continue;
                // Only accept buckets whose start falls on/after today's boundary (allow 5m clock skew)
                if (u.getFirstTimeStamp() < startMs - 5L * 60L * 1000L) continue;
                if (u.getLastTimeUsed() < startMs) continue;
                long fg = u.getTotalTimeInForeground();
                if (fg <= 0L) continue;
                Long prev = dailyFloor.get(pkg);
                dailyFloor.put(pkg, Math.min(windowLen, (prev == null ? 0L : prev) + fg));
            }
            for (Map.Entry<String, Long> e : dailyFloor.entrySet()) {
                Long evMs = totals.get(e.getKey());
                if (evMs == null || e.getValue() > evMs) {
                    totals.put(e.getKey(), e.getValue());
                }
            }
        } catch (Exception ignored) { }
    }

    private static void addClippedDuration(Map<String, Long> totals, String pkg,
                                           long segStart, long segEnd, long winStart, long winEnd) {
        long s = Math.max(segStart, winStart);
        long e = Math.min(segEnd, winEnd);
        if (e <= s) return;
        addDuration(totals, pkg, Math.min(e - s, winEnd - winStart));
    }

    private static void addDuration(Map<String, Long> totals, String pkg, long ms) {
        if (ms <= 0L) return;
        Long cur = totals.get(pkg);
        totals.put(pkg, (cur == null ? 0L : cur) + ms);
    }

    private static boolean isTrackedUserApp(String pkg, Set<String> excluded, PackageManager pm,
                                            Set<String> launchable, Set<String> nonLaunchable) {
        if (pkg == null || pkg.isEmpty() || excluded.contains(pkg)) return false;
        if (launchable.contains(pkg)) return true;
        if (nonLaunchable.contains(pkg)) return false;
        if (pm.getLaunchIntentForPackage(pkg) != null) {
            launchable.add(pkg);
            return true;
        }
        nonLaunchable.add(pkg);
        return false;
    }

    private static Set<String> buildHomePackages(Context ctx) {
        Set<String> s = new HashSet<String>();
        s.add("com.nothing.launcher");
        s.add("com.google.android.apps.nexuslauncher");
        s.add("com.sec.android.app.launcher");
        s.add("com.miui.home");
        try {
            Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            List<ResolveInfo> homes = ctx.getPackageManager().queryIntentActivities(home, 0);
            for (ResolveInfo ri : homes) {
                if (ri.activityInfo != null && ri.activityInfo.packageName != null) {
                    s.add(ri.activityInfo.packageName);
                }
            }
        } catch (Exception ignored) { }
        return s;
    }

    private static Set<String> buildExcludedPackages(Context ctx, Set<String> homePackages) {
        Set<String> s = new HashSet<String>(homePackages);
        s.add("android");
        s.add("com.android.systemui");
        s.add(ctx.getPackageName());
        return s;
    }

    private static String resolveAppLabel(PackageManager pm, String pkg) {
        if (PKG_GEMINI.equals(pkg)) return "GEMINI";
        try {
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            CharSequence cs = pm.getApplicationLabel(ai);
            if (cs != null && cs.length() > 0) return cs.toString().trim().toUpperCase();
        } catch (Exception ignored) { }
        int dot = pkg.lastIndexOf('.');
        return (dot >= 0 ? pkg.substring(dot + 1) : pkg).toUpperCase();
    }

    static String formatDuration(long ms) {
        long totalMin = Math.max(0L, Math.round(ms / 60000.0));
        long h = totalMin / 60L;
        long m = totalMin % 60L;
        if (h == 0L) return m + "m";
        return h + "h " + m + "m";
    }
}
