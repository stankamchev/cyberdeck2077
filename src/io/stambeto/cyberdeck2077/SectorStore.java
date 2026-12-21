package io.stambeto.cyberdeck2077;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Persistent storage for dynamic GPS state, user-defined waypoints, travel mode, and cached route. */
final class SectorStore {
    static final String PREFS = "cyberdeck_sector";
    static final String ACTION_REFRESH = "io.stambeto.cyberdeck2077.SECTOR_REFRESH";
    static final String ACTION_CYCLE = "io.stambeto.cyberdeck2077.SECTOR_CYCLE";
    static final String ACTION_NAVIGATE = "io.stambeto.cyberdeck2077.SECTOR_NAVIGATE";

    static final String MODE_DRIVE = "drive";
    static final String MODE_WALK = "walk";

    static final class Waypoint {
        final String id;
        final String label;
        final String subtitle;
        final double lat;
        final double lon;

        Waypoint(String id, String label, String subtitle, double lat, double lon) {
            this.id = id;
            this.label = label;
            this.subtitle = subtitle;
            this.lat = lat;
            this.lon = lon;
        }
    }

    static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static boolean hasFix(Context ctx) {
        return prefs(ctx).getBoolean("hasFix", false);
    }

    static double userLat(Context ctx) {
        return Double.longBitsToDouble(prefs(ctx).getLong("userLat", 0L));
    }

    static double userLon(Context ctx) {
        return Double.longBitsToDouble(prefs(ctx).getLong("userLon", 0L));
    }

    static float fixAccuracy(Context ctx) {
        return prefs(ctx).getFloat("fixAcc", 999f);
    }

    static long fixTime(Context ctx) {
        return prefs(ctx).getLong("fixTime", 0L);
    }

    static void saveFix(Context ctx, double lat, double lon) {
        saveFix(ctx, lat, lon, 25f);
    }

    static void saveFix(Context ctx, double lat, double lon, float accuracyMeters) {
        prefs(ctx).edit()
                .putBoolean("hasFix", true)
                .putLong("userLat", Double.doubleToRawLongBits(lat))
                .putLong("userLon", Double.doubleToRawLongBits(lon))
                .putFloat("fixAcc", accuracyMeters > 0f ? accuracyMeters : 50f)
                .putLong("fixTime", System.currentTimeMillis())
                .apply();
    }

    /**
     * Saves a newly acquired location only if it represents real movement or better accuracy.
     * Prevents coarse cell-tower/Wi-Fi jitter right after toggling GPS OFF -> ON from jumping the pin away.
     */
    static boolean saveFixIfBetter(Context ctx, double lat, double lon, float accuracyMeters) {
        float acc = accuracyMeters > 0f ? accuracyMeters : 80f;
        if (!hasFix(ctx)) {
            saveFix(ctx, lat, lon, acc);
            return true;
        }
        double dist = haversineMeters(userLat(ctx), userLon(ctx), lat, lon);
        float prevAcc = fixAccuracy(ctx);
        long ageMs = System.currentTimeMillis() - fixTime(ctx);
        // Never overwrite a fine fix (<= 35m) with a coarse indoor cell fix (> 50m) unless real travel occurred
        if (prevAcc <= 35f && acc > 50f && ageMs < 12 * 3600 * 1000L
                && dist <= Math.max(300.0, acc * 2.5)) {
            return false;
        }
        // Reject very coarse cell-tower jumps (> 100m accuracy) if within 500m of any existing fix
        if (prevAcc < 500f && acc > 100f && acc > prevAcc && dist <= 500.0) {
            return false;
        }
        // Reject coarse jitter when the new fix is worse AND within 2-sigma error circle
        if (prevAcc < 500f && ageMs < 6 * 3600 * 1000L && acc > prevAcc + 15f
                && dist <= Math.max(180.0, acc * 2.2)) {
            return false;
        }
        // Ignore tiny sub-20m jitter if accuracy didn't improve
        if (prevAcc < 500f && ageMs < 30 * 60 * 1000L && dist < 20.0 && acc > prevAcc) {
            return false;
        }
        saveFix(ctx, lat, lon, acc);
        return true;
    }

    /** Arrival threshold that accounts for indoor Wi-Fi/GPS accuracy so you don't drift to "1 min" at home. */
    static double arrivalRadiusMeters(Context ctx) {
        float acc = fixAccuracy(ctx);
        if (acc >= 500f) return 85.0;
        return Math.max(75.0, Math.min(160.0, acc + 45.0));
    }

    static String sectorCity(Context ctx) {
        return prefs(ctx).getString("sectorCity", "");
    }

    static String currentArea(Context ctx) {
        return prefs(ctx).getString("currentArea", "");
    }

    static void savePlace(Context ctx, String city, String area) {
        SharedPreferences.Editor ed = prefs(ctx).edit();
        if (city != null && !city.trim().isEmpty()) ed.putString("sectorCity", city.trim());
        if (area != null) ed.putString("currentArea", area.trim());
        ed.apply();
    }

    static String travelMode(Context ctx) {
        String m = prefs(ctx).getString("travelMode", MODE_DRIVE);
        return MODE_WALK.equals(m) ? MODE_WALK : MODE_DRIVE;
    }

    static void setTravelMode(Context ctx, String mode) {
        prefs(ctx).edit()
                .putString("travelMode", MODE_WALK.equals(mode) ? MODE_WALK : MODE_DRIVE)
                .apply();
    }

    static List<Waypoint> loadWaypoints(Context ctx) {
        List<Waypoint> out = new ArrayList<Waypoint>();
        String raw = prefs(ctx).getString("waypointsJson", "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String id = o.optString("id", String.valueOf(i));
                String label = o.optString("label", "WAYPOINT");
                String sub = o.optString("subtitle", "");
                double lat = o.optDouble("lat", Double.NaN);
                double lon = o.optDouble("lon", Double.NaN);
                if (!Double.isNaN(lat) && !Double.isNaN(lon)) {
                    out.add(new Waypoint(id, label, sub, lat, lon));
                }
            }
        } catch (Exception ignored) { }
        return out;
    }

    static void saveWaypoints(Context ctx, List<Waypoint> list) {
        JSONArray arr = new JSONArray();
        for (Waypoint w : list) {
            try {
                JSONObject o = new JSONObject();
                o.put("id", w.id);
                o.put("label", w.label);
                o.put("subtitle", w.subtitle == null ? "" : w.subtitle);
                o.put("lat", w.lat);
                o.put("lon", w.lon);
                arr.put(o);
            } catch (Exception ignored) { }
        }
        prefs(ctx).edit().putString("waypointsJson", arr.toString()).apply();
    }

    static int activeIndex(Context ctx, int size) {
        if (size <= 0) return -1;
        int idx = prefs(ctx).getInt("activeWaypoint", -1);
        if (idx < 0 || idx >= size) return -1;
        return idx;
    }

    static void setActiveIndex(Context ctx, int index) {
        prefs(ctx).edit().putInt("activeWaypoint", index).apply();
        if (index < 0) clearRoute(ctx);
    }

    static Waypoint activeWaypoint(Context ctx) {
        List<Waypoint> list = loadWaypoints(ctx);
        int idx = activeIndex(ctx, list.size());
        if (idx < 0 || idx >= list.size()) return null;
        return list.get(idx);
    }

    static void addOrUpdateWaypoint(Context ctx, String id, String label, String subtitle,
                                    double lat, double lon, boolean selectNow) {
        List<Waypoint> list = loadWaypoints(ctx);
        int found = -1;
        if (id != null && !id.isEmpty()) {
            for (int i = 0; i < list.size(); i++) {
                if (id.equals(list.get(i).id)) {
                    found = i;
                    break;
                }
            }
        }
        String finalId = (id == null || id.isEmpty()) ? ("wp_" + System.currentTimeMillis()) : id;
        Waypoint wp = new Waypoint(finalId, label.trim(), subtitle == null ? "" : subtitle.trim(), lat, lon);
        if (found >= 0) {
            list.set(found, wp);
            if (selectNow) setActiveIndex(ctx, found);
        } else {
            list.add(wp);
            if (selectNow) setActiveIndex(ctx, list.size() - 1);
        }
        saveWaypoints(ctx, list);
    }

    static void deleteWaypoint(Context ctx, int index) {
        List<Waypoint> list = loadWaypoints(ctx);
        if (index < 0 || index >= list.size()) return;
        list.remove(index);
        saveWaypoints(ctx, list);
        int cur = prefs(ctx).getInt("activeWaypoint", -1);
        if (list.isEmpty() || cur == index) {
            setActiveIndex(ctx, -1);
        } else if (cur > index) {
            setActiveIndex(ctx, cur - 1);
        }
    }

    static int cycleActiveWaypoint(Context ctx) {
        List<Waypoint> list = loadWaypoints(ctx);
        if (list.isEmpty()) return -1;
        int cur = activeIndex(ctx, list.size());
        boolean hasFix = hasFix(ctx);
        double uLat = userLat(ctx);
        double uLon = userLon(ctx);
        double arrR = arrivalRadiusMeters(ctx);

        // Cycle through waypoints that you are NOT already sitting at, returning to -1 (Free-Roam)
        for (int step = 1; step <= list.size() + 1; step++) {
            int cand = cur + step;
            if (cand >= list.size()) {
                setActiveIndex(ctx, -1);
                return -1;
            }
            Waypoint w = list.get(cand);
            if (!hasFix || haversineMeters(uLat, uLon, w.lat, w.lon) > arrR) {
                setActiveIndex(ctx, cand);
                return cand;
            }
        }
        setActiveIndex(ctx, -1);
        return -1;
    }

    static void saveRoute(Context ctx, String waypointId, String mode,
                          double distanceMeters, int etaMinutes, String polylineJson) {
        prefs(ctx).edit()
                .putString("routeWpId", waypointId == null ? "" : waypointId)
                .putString("routeMode", mode == null ? MODE_DRIVE : mode)
                .putFloat("routeDistM", (float) distanceMeters)
                .putInt("routeEtaMin", etaMinutes)
                .putString("routePoly", polylineJson == null ? "[]" : polylineJson)
                .putLong("routeTime", System.currentTimeMillis())
                .apply();
    }

    static void clearRoute(Context ctx) {
        prefs(ctx).edit()
                .remove("routeWpId")
                .remove("routeDistM")
                .remove("routeEtaMin")
                .remove("routePoly")
                .apply();
    }

    static float routeDistanceMeters(Context ctx) {
        return prefs(ctx).getFloat("routeDistM", -1f);
    }

    static int routeEtaMinutes(Context ctx) {
        return prefs(ctx).getInt("routeEtaMin", -1);
    }

    static String routeWaypointId(Context ctx) {
        return prefs(ctx).getString("routeWpId", "");
    }

    static String routeMode(Context ctx) {
        return prefs(ctx).getString("routeMode", "");
    }

    static double[][] loadRoutePolyline(Context ctx) {
        String raw = prefs(ctx).getString("routePoly", "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            double[][] pts = new double[arr.length()][2];
            for (int i = 0; i < arr.length(); i++) {
                JSONArray p = arr.getJSONArray(i);
                pts[i][0] = p.getDouble(0); // lat
                pts[i][1] = p.getDouble(1); // lon
            }
            return pts;
        } catch (Exception e) {
            return new double[0][0];
        }
    }

    /** Haversine distance in meters. */
    static double haversineMeters(double lat1, double lon1, double lat2, double lon2) {
        double r = 6371000.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2.0) * Math.sin(dLat / 2.0)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2.0) * Math.sin(dLon / 2.0);
        return 2.0 * r * Math.atan2(Math.sqrt(a), Math.sqrt(1.0 - a));
    }

    static String formatDistance(double meters) {
        if (meters < 0) return "--";
        if (meters < 1000.0) return Math.round(meters) + " M";
        return String.format(java.util.Locale.US, "%.1f KM", meters / 1000.0);
    }

    static String formatEta(int minutes) {
        if (minutes < 0) return "--";
        if (minutes < 60) return minutes + " min";
        int h = minutes / 60;
        int m = minutes % 60;
        return m == 0 ? (h + "h") : (h + "h " + m + "m");
    }

    private SectorStore() { }
}
