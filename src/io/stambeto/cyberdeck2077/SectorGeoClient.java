package io.stambeto.cyberdeck2077;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.location.Location;
import android.location.LocationManager;
import android.location.LocationRequest;
import android.os.CancellationSignal;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.json.JSONArray;
import org.json.JSONObject;

/** Free, zero-key GPS, Nominatim geocoding, OSRM routing, and CartoDB dark tile fetcher. */
final class SectorGeoClient {
    private static final String USER_AGENT =
            "Cyberdeck2077-AndroidHUD/1.5 (https://github.com/stankamchev/cyberdeck2077)";

    static final class PlaceResult {
        final String name;
        final String display;
        final double lat;
        final double lon;

        PlaceResult(String name, String display, double lat, double lon) {
            this.name = name;
            this.display = display;
            this.lat = lat;
            this.lon = lon;
        }
    }

    static final class ReverseResult {
        final String city;
        final String area;

        ReverseResult(String city, String area) {
            this.city = city;
            this.area = area;
        }
    }

    static final class RouteResult {
        final double distanceMeters;
        final int etaMinutes;
        final String polylineJson;

        RouteResult(double distanceMeters, int etaMinutes, String polylineJson) {
            this.distanceMeters = distanceMeters;
            this.etaMinutes = etaMinutes;
            this.polylineJson = polylineJson;
        }
    }

    static boolean hasLocationPermission(Context ctx) {
        return ctx.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || ctx.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    static boolean hasBackgroundLocationPermission(Context ctx) {
        return ctx.checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    static boolean isLocationEnabled(Context ctx) {
        try {
            LocationManager lm = (LocationManager) ctx.getSystemService(Context.LOCATION_SERVICE);
            return lm != null && lm.isLocationEnabled();
        } catch (Exception e) {
            return false;
        }
    }

    /** Returns best available last-known GPS/fused/network location, preferring fine accuracy over coarse cell drift. */
    static Location getBestLastLocation(Context ctx) {
        if (!hasLocationPermission(ctx) || !isLocationEnabled(ctx)) return null;
        try {
            LocationManager lm = (LocationManager) ctx.getSystemService(Context.LOCATION_SERVICE);
            if (lm == null) return null;
            List<String> providers = lm.getProviders(true);
            Location best = null;
            for (String p : providers) {
                try {
                    Location loc = lm.getLastKnownLocation(p);
                    if (loc == null) continue;
                    best = pickBetterLocation(best, loc);
                } catch (SecurityException ignored) { }
            }
            return best;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Requests a fresh fused/GPS fix (up to timeoutMs) when Location is enabled,
     * falling back cleanly to the best accurate last-known location.
     */
    static Location getFreshOrBestLocation(Context ctx, long timeoutMs) {
        if (!hasLocationPermission(ctx) || !isLocationEnabled(ctx)) return null;
        Location cached = getBestLastLocation(ctx);
        try {
            LocationManager lm = (LocationManager) ctx.getSystemService(Context.LOCATION_SERVICE);
            if (lm == null) return cached;
            String provider = null;
            if (lm.isProviderEnabled(LocationManager.FUSED_PROVIDER)) {
                provider = LocationManager.FUSED_PROVIDER;
            } else if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                provider = LocationManager.GPS_PROVIDER;
            } else if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                provider = LocationManager.NETWORK_PROVIDER;
            }
            if (provider == null) return cached;

            final Location[] result = new Location[1];
            final CountDownLatch latch = new CountDownLatch(1);
            final CancellationSignal cancel = new CancellationSignal();
            Executor direct = new Executor() {
                @Override public void execute(Runnable r) { r.run(); }
            };
            LocationRequest req = new LocationRequest.Builder(0L)
                    .setQuality(LocationRequest.QUALITY_HIGH_ACCURACY)
                    .setDurationMillis(timeoutMs)
                    .build();
            lm.getCurrentLocation(provider, req, cancel, direct, new Consumer<Location>() {
                @Override public void accept(Location location) {
                    result[0] = location;
                    latch.countDown();
                }
            });
            if (!latch.await(timeoutMs + 400L, TimeUnit.MILLISECONDS)) {
                cancel.cancel();
            }
            if (result[0] != null) {
                return pickBetterLocation(cached, result[0]);
            }
        } catch (Exception ignored) { }
        return cached;
    }

    private static Location pickBetterLocation(Location currentBest, Location candidate) {
        if (candidate == null) return currentBest;
        if (currentBest == null) return candidate;

        long timeDelta = candidate.getTime() - currentBest.getTime();
        float curAcc = currentBest.hasAccuracy() ? currentBest.getAccuracy() : 100f;
        float candAcc = candidate.hasAccuracy() ? candidate.getAccuracy() : 100f;

        // Strongly avoid replacing a fine fix (< 35m) with a coarse cell/Wi-Fi fix (> 65m) unless very old (> 15 min)
        if (curAcc <= 35f && candAcc > 65f && timeDelta < 15 * 60 * 1000L) {
            return currentBest;
        }
        if (candAcc <= 35f && curAcc > 65f && timeDelta > -15 * 60 * 1000L) {
            return candidate;
        }
        if (timeDelta > 120000L) return candidate;
        if (timeDelta < -120000L) return currentBest;
        return candAcc < curAcc ? candidate : currentBest;
    }

    /** Reverse geocodes (lat, lon) to City + Street/District via free OpenStreetMap Nominatim. */
    static ReverseResult reverseGeocode(double lat, double lon) {
        try {
            String url = String.format(Locale.US,
                    "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=%.6f&lon=%.6f&zoom=16",
                    lat, lon);
            String body = httpGetText(url, 8000);
            if (body == null) return null;
            JSONObject root = new JSONObject(body);
            JSONObject addr = root.optJSONObject("address");
            if (addr == null) return null;
            String city = firstNonEmpty(
                    addr.optString("city"),
                    addr.optString("town"),
                    addr.optString("village"),
                    addr.optString("municipality"),
                    addr.optString("county"));
            String area = firstNonEmpty(
                    addr.optString("road"),
                    addr.optString("neighbourhood"),
                    addr.optString("suburb"),
                    addr.optString("quarter"),
                    addr.optString("city_district"));
            return new ReverseResult(city, area);
        } catch (Exception e) {
            return null;
        }
    }

    /** Forward geocodes a user search query via Nominatim, with automatic cleanup for pasted addresses. */
    static PlaceResult searchPlace(String query, boolean hasBias, double biasLat, double biasLon) {
        if (query == null || query.trim().isEmpty()) return null;
        String raw = query.trim();
        PlaceResult r = queryNominatim(raw, hasBias, biasLat, biasLon);
        if (r != null) return r;

        String cleaned = cleanAddressQuery(raw);
        if (!cleaned.isEmpty() && !cleaned.equals(raw)) {
            r = queryNominatim(cleaned, hasBias, biasLat, biasLon);
            if (r != null) return r;
        }

        // If comma-separated (e.g. "District, Street 18, 8000 City"), try just Street + City
        String[] parts = cleaned.split(",");
        if (parts.length >= 3) {
            String streetAndCity = (parts[parts.length - 2].trim() + ", " + parts[parts.length - 1].trim()).trim();
            r = queryNominatim(streetAndCity, hasBias, biasLat, biasLon);
            if (r != null) return r;
        }
        return null;
    }

    private static String cleanAddressQuery(String s) {
        String out = s
                .replace('\u201e', ' ').replace('\u201c', ' ').replace('\u201d', ' ')
                .replace('"', ' ').replace('\u00ab', ' ').replace('\u00bb', ' ');
        // Strip common Bulgarian/European prefixes & postal codes that confuse Nominatim
        out = out.replaceAll("(?iu)\\b(жилищен\\s+комплекс|ж\\.\\s*к\\.|жк\\.?|кв\\.?|ул\\.?|бул\\.?|пл\\.?)\\s*", "");
        out = out.replaceAll("\\b\\d{4,5}\\b", "");
        out = out.replaceAll("\\s*,\\s*,+", ", ");
        out = out.replaceAll("\\s{2,}", " ").trim();
        return out;
    }

    private static PlaceResult queryNominatim(String qText, boolean hasBias, double biasLat, double biasLon) {
        try {
            String q = URLEncoder.encode(qText.trim(), "UTF-8");
            StringBuilder url = new StringBuilder(
                    "https://nominatim.openstreetmap.org/search?format=jsonv2&limit=1&q=").append(q);
            if (hasBias) {
                double d = 0.45;
                url.append(String.format(Locale.US, "&viewbox=%.4f,%.4f,%.4f,%.4f&bounded=0",
                        biasLon - d, biasLat + d, biasLon + d, biasLat - d));
            }
            String body = httpGetText(url.toString(), 9000);
            if (body == null) return null;
            JSONArray arr = new JSONArray(body);
            if (arr.length() == 0) return null;
            JSONObject o = arr.getJSONObject(0);
            double lat = Double.parseDouble(o.getString("lat"));
            double lon = Double.parseDouble(o.getString("lon"));
            String name = o.optString("name", "");
            String disp = o.optString("display_name", "");
            if (name.isEmpty() && !disp.isEmpty()) {
                int comma = disp.indexOf(',');
                name = comma > 0 ? disp.substring(0, comma).trim() : disp;
            }
            return new PlaceResult(name, disp, lat, lon);
        } catch (Exception e) {
            return null;
        }
    }

    /** Fetches real road polyline, distance, and mode-accurate ETA via public OSRM. */
    static RouteResult fetchRoute(double fromLat, double fromLon, double toLat, double toLon, String mode) {
        double directM = SectorStore.haversineMeters(fromLat, fromLon, toLat, toLon);
        // Already at the destination (within 75m GPS radius) — never route around a one-way block
        if (directM <= 75.0) {
            return new RouteResult(directM, 0, "[]");
        }
        try {
            boolean isWalk = SectorStore.MODE_WALK.equals(mode);
            String profile = isWalk ? "foot" : "driving";
            String url = String.format(Locale.US,
                    "https://router.project-osrm.org/route/v1/%s/%.6f,%.6f;%.6f,%.6f?overview=simplified&geometries=geojson",
                    profile, fromLon, fromLat, toLon, toLat);
            String body = httpGetText(url, 8000);
            if (body == null && isWalk) {
                // Fallback to driving profile geometry if foot profile endpoint is temporarily unreachable
                String driveUrl = String.format(Locale.US,
                        "https://router.project-osrm.org/route/v1/driving/%.6f,%.6f;%.6f,%.6f?overview=simplified&geometries=geojson",
                        fromLon, fromLat, toLon, toLat);
                body = httpGetText(driveUrl, 8000);
            }
            if (body == null) return fallbackRoute(fromLat, fromLon, toLat, toLon, mode);
            JSONObject root = new JSONObject(body);
            JSONArray routes = root.optJSONArray("routes");
            if (routes == null || routes.length() == 0) {
                return fallbackRoute(fromLat, fromLon, toLat, toLon, mode);
            }
            JSONObject r0 = routes.getJSONObject(0);
            double distM = r0.optDouble("distance", -1);
            double routeSec = r0.optDouble("duration", -1);

            // In walk mode, ignore wildly detoured routes compared to direct walk distance
            if (isWalk && directM < 1200.0 && distM > directM * 2.2) {
                return fallbackRoute(fromLat, fromLon, toLat, toLon, mode);
            }

            JSONArray polyOut = new JSONArray();
            JSONObject geom = r0.optJSONObject("geometry");
            if (geom != null) {
                JSONArray coords = geom.optJSONArray("coordinates");
                if (coords != null) {
                    int step = Math.max(1, coords.length() / 48);
                    for (int i = 0; i < coords.length(); i += step) {
                        JSONArray c = coords.getJSONArray(i);
                        JSONArray pt = new JSONArray();
                        pt.put(c.getDouble(1)); // lat
                        pt.put(c.getDouble(0)); // lon
                        polyOut.put(pt);
                    }
                    if (coords.length() > 1) {
                        JSONArray last = coords.getJSONArray(coords.length() - 1);
                        JSONArray pt = new JSONArray();
                        pt.put(last.getDouble(1));
                        pt.put(last.getDouble(0));
                        polyOut.put(pt);
                    }
                }
            }

            int etaMin;
            if (isWalk) {
                // Realistic walking pace (~4.8 km/h = 80 m/min)
                etaMin = Math.max(1, (int) Math.round(distM / 80.0));
            } else {
                etaMin = Math.max(1, (int) Math.round(routeSec / 60.0));
            }
            return new RouteResult(distM, etaMin, polyOut.toString());
        } catch (Exception e) {
            return fallbackRoute(fromLat, fromLon, toLat, toLon, mode);
        }
    }

    private static RouteResult fallbackRoute(double lat1, double lon1, double lat2, double lon2, String mode) {
        double dist = SectorStore.haversineMeters(lat1, lon1, lat2, lon2) * 1.25;
        int eta = SectorStore.MODE_WALK.equals(mode)
                ? Math.max(1, (int) Math.round(dist / 80.0))
                : Math.max(1, (int) Math.round(dist / 550.0));
        JSONArray arr = new JSONArray();
        try {
            JSONArray p1 = new JSONArray(); p1.put(lat1); p1.put(lon1); arr.put(p1);
            JSONArray p2 = new JSONArray(); p2.put(lat2); p2.put(lon2); arr.put(p2);
        } catch (Exception ignored) { }
        return new RouteResult(dist, eta, arr.toString());
    }

    /** Downloads and stitches Esri World Dark Gray Base tiles (zero API key, clean label-free roads). */
    static Bitmap fetchStitchedDarkMap(double centerLat, double centerLon, int zoom, int outW, int outH) {
        double centerPxX = lonToWorldPx(centerLon, zoom);
        double centerPxY = latToWorldPx(centerLat, zoom);
        double topLeftPxX = centerPxX - outW * 0.5;
        double topLeftPxY = centerPxY - outH * 0.5;

        int minTileX = (int) Math.floor(topLeftPxX / 256.0);
        int maxTileX = (int) Math.floor((topLeftPxX + outW) / 256.0);
        int minTileY = (int) Math.floor(topLeftPxY / 256.0);
        int maxTileY = (int) Math.floor((topLeftPxY + outH) / 256.0);
        int maxIndex = 1 << zoom;

        Bitmap stitched = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(stitched);
        c.drawColor(0xFF0A0D16);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);

        int loaded = 0;
        for (int ty = minTileY; ty <= maxTileY; ty++) {
            if (ty < 0 || ty >= maxIndex) continue;
            for (int tx = minTileX; tx <= maxTileX; tx++) {
                int wrappedX = ((tx % maxIndex) + maxIndex) % maxIndex;
                String url = "https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Base/MapServer/tile/"
                        + zoom + "/" + ty + "/" + wrappedX;
                Bitmap tile = httpGetBitmap(url, 6000);
                if (tile != null) {
                    float dx = (float) (tx * 256.0 - topLeftPxX);
                    float dy = (float) (ty * 256.0 - topLeftPxY);
                    c.drawBitmap(tile, dx, dy, p);
                    tile.recycle();
                    loaded++;
                }
            }
        }
        if (loaded == 0) {
            stitched.recycle();
            return null;
        }
        return stitched;
    }

    static double lonToWorldPx(double lon, int zoom) {
        return ((lon + 180.0) / 360.0) * 256.0 * (1 << zoom);
    }

    static double latToWorldPx(double lat, int zoom) {
        double clamped = Math.max(-85.0511, Math.min(85.0511, lat));
        double sinLat = Math.sin(Math.toRadians(clamped));
        double y = 0.5 - Math.log((1.0 + sinLat) / (1.0 - sinLat)) / (4.0 * Math.PI);
        return y * 256.0 * (1 << zoom);
    }

    private static String httpGetText(String urlStr, int timeoutMs) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(timeoutMs);
            conn.setReadTimeout(timeoutMs);
            conn.setRequestProperty("User-Agent", USER_AGENT);
            conn.setRequestProperty("Accept-Language", "en");
            if (conn.getResponseCode() != 200) return null;
            BufferedReader br = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            br.close();
            return sb.toString();
        } catch (Exception e) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static Bitmap httpGetBitmap(String urlStr, int timeoutMs) {
        HttpURLConnection conn = null;
        InputStream in = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(timeoutMs);
            conn.setReadTimeout(timeoutMs);
            conn.setRequestProperty("User-Agent", USER_AGENT);
            if (conn.getResponseCode() != 200) return null;
            in = conn.getInputStream();
            return BitmapFactory.decodeStream(in);
        } catch (Exception e) {
            return null;
        } finally {
            try { if (in != null) in.close(); } catch (Exception ignored) { }
            if (conn != null) conn.disconnect();
        }
    }

    private static String firstNonEmpty(String... values) {
        for (String v : values) {
            if (v != null && !v.trim().isEmpty()) return v.trim();
        }
        return "";
    }

    private SectorGeoClient() { }
}
