package io.stambeto.cyberdeck2077;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Persistent local storage for Hotspot & Wi-Fi QR Data Shards (zero hardcoded credentials). */
final class QrShardStore {
    static final String PREFS = "cyberdeck_qr_shards";
    static final String ACTION_TOGGLE_SHOW = "io.stambeto.cyberdeck2077.QR_TOGGLE_SHOW";
    static final String ACTION_CYCLE = "io.stambeto.cyberdeck2077.QR_CYCLE";
    static final String ACTION_AUTO_HIDE = "io.stambeto.cyberdeck2077.QR_AUTO_HIDE";

    static final String KIND_HOTSPOT = "HOTSPOT";
    static final String KIND_WIFI = "WI-FI";

    static final String SEC_WPA = "WPA";
    static final String SEC_OPEN = "nopass";

    static final class Shard {
        final String id;
        final String kind;      // HOTSPOT or WI-FI
        final String ssid;
        final String password;
        final String security;  // WPA or nopass
        final int autoHideMin;  // 0 = always visible, >0 = privacy mask + countdown minutes

        Shard(String id, String kind, String ssid, String password, String security, int autoHideMin) {
            this.id = id;
            this.kind = KIND_HOTSPOT.equals(kind) ? KIND_HOTSPOT : KIND_WIFI;
            this.ssid = ssid == null ? "" : ssid;
            this.password = password == null ? "" : password;
            this.security = SEC_OPEN.equals(security) ? SEC_OPEN : SEC_WPA;
            this.autoHideMin = Math.max(0, autoHideMin);
        }

        String displayHeadline() {
            return KIND_HOTSPOT.equals(kind) ? "SHARE HOTSPOT" : "SHARE WI-FI";
        }

        String networkCaption() {
            return KIND_HOTSPOT.equals(kind) ? "MOBILE HOTSPOT" : "WI-FI NETWORK";
        }

        String encryptionLabel() {
            return SEC_OPEN.equals(security) ? "OPEN" : "WPA2 / WPA3";
        }

        /** Standard Android/iOS scannable Wi-Fi QR string: WIFI:T:WPA;S:<ssid>;P:<pass>;; */
        String toWifiQrPayload() {
            StringBuilder sb = new StringBuilder();
            sb.append("WIFI:T:").append(security)
              .append(";S:").append(escapeQrField(ssid)).append(";");
            if (!SEC_OPEN.equals(security)) {
                sb.append("P:").append(escapeQrField(password)).append(";");
            }
            sb.append(";");
            return sb.toString();
        }
    }

    private static String escapeQrField(String s) {
        if (s == null) return "";
        StringBuilder out = new StringBuilder(s.length() + 4);
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '\\' || ch == ';' || ch == ',' || ch == ':' || ch == '"') {
                out.append('\\');
            }
            out.append(ch);
        }
        return out.toString();
    }

    static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static List<Shard> loadShards(Context ctx) {
        List<Shard> out = new ArrayList<Shard>();
        String raw = prefs(ctx).getString("shardsJson", "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String id = o.optString("id", "sh_" + i);
                String kind = o.optString("kind", KIND_HOTSPOT);
                String ssid = o.optString("ssid", "");
                String pass = o.optString("password", "");
                String sec = o.optString("security", SEC_WPA);
                int hideMin = o.optInt("autoHideMin", 5);
                if (!ssid.isEmpty()) {
                    out.add(new Shard(id, kind, ssid, pass, sec, hideMin));
                }
            }
        } catch (Exception ignored) { }
        return out;
    }

    static void saveShards(Context ctx, List<Shard> list) {
        JSONArray arr = new JSONArray();
        for (Shard s : list) {
            try {
                JSONObject o = new JSONObject();
                o.put("id", s.id);
                o.put("kind", s.kind);
                o.put("ssid", s.ssid);
                o.put("password", s.password);
                o.put("security", s.security);
                o.put("autoHideMin", s.autoHideMin);
                arr.put(o);
            } catch (Exception ignored) { }
        }
        prefs(ctx).edit().putString("shardsJson", arr.toString()).apply();
    }

    static int activeIndex(Context ctx, int size) {
        if (size <= 0) return -1;
        int idx = prefs(ctx).getInt("activeIdx", 0);
        if (idx < 0 || idx >= size) return 0;
        return idx;
    }

    static void setActiveIndex(Context ctx, int idx) {
        prefs(ctx).edit().putInt("activeIdx", Math.max(0, idx)).apply();
    }

    static Shard activeShard(Context ctx) {
        List<Shard> list = loadShards(ctx);
        if (list.isEmpty()) return null;
        return list.get(activeIndex(ctx, list.size()));
    }

    static void addShard(Context ctx, String kind, String ssid, String password, String security, int autoHideMin) {
        List<Shard> list = loadShards(ctx);
        String id = "sh_" + System.currentTimeMillis();
        list.add(new Shard(id, kind, ssid.trim(), password, security, autoHideMin));
        saveShards(ctx, list);
        setActiveIndex(ctx, list.size() - 1);
        hideNow(ctx);
    }

    static void deleteShard(Context ctx, int index) {
        List<Shard> list = loadShards(ctx);
        if (index < 0 || index >= list.size()) return;
        list.remove(index);
        saveShards(ctx, list);
        int cur = prefs(ctx).getInt("activeIdx", 0);
        if (list.isEmpty()) {
            setActiveIndex(ctx, 0);
            hideNow(ctx);
        } else if (cur >= list.size()) {
            setActiveIndex(ctx, list.size() - 1);
        }
    }

    static void cycleActiveShard(Context ctx) {
        List<Shard> list = loadShards(ctx);
        if (list.size() <= 1) return;
        int cur = activeIndex(ctx, list.size());
        setActiveIndex(ctx, (cur + 1) % list.size());
        hideNow(ctx);
    }

    static long revealedUntilMs(Context ctx) {
        return prefs(ctx).getLong("revealedUntil", 0L);
    }

    static long revealedDurationMs(Context ctx) {
        return prefs(ctx).getLong("revealedDur", 5 * 60 * 1000L);
    }

    static boolean isRevealed(Context ctx, Shard s) {
        if (s == null) return false;
        if (s.autoHideMin <= 0) return true;
        return System.currentTimeMillis() < revealedUntilMs(ctx);
    }

    static void revealFor(Context ctx, int minutes) {
        long dur = Math.max(1, minutes) * 60L * 1000L;
        prefs(ctx).edit()
                .putLong("revealedDur", dur)
                .putLong("revealedUntil", System.currentTimeMillis() + dur)
                .apply();
    }

    static void hideNow(Context ctx) {
        prefs(ctx).edit().putLong("revealedUntil", 0L).apply();
    }

    static String formatCountdown(long remainingMs) {
        if (remainingMs <= 0) return "00:00";
        long totalSec = (remainingMs + 999L) / 1000L;
        long m = totalSec / 60L;
        long s = totalSec % 60L;
        return String.format(java.util.Locale.US, "%02d:%02d", m, s);
    }

    private QrShardStore() { }
}
