package io.stambeto.cyberdeck2077;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Pure-Java 1-tap GitHub Releases self-updater for Cyberdeck 2077:
 * Checks stankamchev/cyberdeck2077 latest release, compares semver against installed APK,
 * streams the signed APK directly into Android's native PackageInstaller session, and
 * launches the system in-place Update confirmation without wiping any widgets or settings.
 */
public final class CyberUpdater {

    public static final String REPO_API_LATEST =
            "https://api.github.com/repos/stankamchev/cyberdeck2077/releases/latest";
    public static final String REPO_RELEASES_URL =
            "https://github.com/stankamchev/cyberdeck2077/releases/latest";

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static final class ReleaseInfo {
        public String tagName;       // e.g. "v1.18.0"
        public String title;
        public String notes;
        public String apkUrl;
        public long apkSizeBytes;
        public boolean updateAvailable;
    }

    public interface CheckCallback {
        void onResult(ReleaseInfo info, String error);
    }

    public interface DownloadCallback {
        void onProgress(int percent, String statusText);
        void onReadyForInstall();
        void onError(String message);
    }

    private CyberUpdater() {}

    public static String installedVersion(Context ctx) {
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            return pi.versionName != null ? pi.versionName : "1.0.0";
        } catch (Exception e) {
            return "1.0.0";
        }
    }

    public static boolean canInstallPackages(Context ctx) {
        try {
            return ctx.getPackageManager().canRequestPackageInstalls();
        } catch (Exception e) {
            return true;
        }
    }

    public static void openInstallPermissionSettings(Context ctx) {
        try {
            Intent i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + ctx.getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Exception ignored) { }
    }

    /** Checks GitHub Releases API on a background thread and posts result to Main thread. */
    public static void checkLatest(final Context ctx, final CheckCallback cb) {
        final String curVer = installedVersion(ctx);
        new Thread(new Runnable() {
            @Override public void run() {
                HttpURLConnection conn = null;
                try {
                    conn = (HttpURLConnection) new URL(REPO_API_LATEST).openConnection();
                    conn.setConnectTimeout(8000);
                    conn.setReadTimeout(8000);
                    conn.setRequestProperty("Accept", "application/vnd.github+json");
                    conn.setRequestProperty("User-Agent", "Cyberdeck2077-Android/" + curVer);

                    int code = conn.getResponseCode();
                    if (code != 200) {
                        postCheck(cb, null, "GitHub API HTTP " + code);
                        return;
                    }
                    BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line);
                    br.close();

                    JSONObject j = new JSONObject(sb.toString());
                    ReleaseInfo info = new ReleaseInfo();
                    info.tagName = j.optString("tag_name", "").trim();
                    info.title   = j.optString("name", info.tagName).trim();
                    info.notes   = j.optString("body", "").trim();

                    JSONArray assets = j.optJSONArray("assets");
                    if (assets != null) {
                        for (int i = 0; i < assets.length(); i++) {
                            JSONObject a = assets.getJSONObject(i);
                            String name = a.optString("name", "");
                            if (name.toLowerCase().endsWith(".apk")) {
                                info.apkUrl = a.optString("browser_download_url", "");
                                info.apkSizeBytes = a.optLong("size", 0L);
                                break;
                            }
                        }
                    }

                    info.updateAvailable = isNewerVersion(info.tagName, curVer)
                            && info.apkUrl != null && !info.apkUrl.isEmpty();
                    postCheck(cb, info, null);
                } catch (Exception e) {
                    postCheck(cb, null, "Offline or unreachable (" + e.getClass().getSimpleName() + ")");
                } finally {
                    if (conn != null) conn.disconnect();
                }
            }
        }).start();
    }

    /** Streams the release APK directly into Android's PackageInstaller session with live % progress. */
    public static void downloadAndInstall(final Context ctx, final ReleaseInfo info, final DownloadCallback cb) {
        if (info == null || info.apkUrl == null || info.apkUrl.isEmpty()) {
            postError(cb, "No APK attached to latest GitHub release.");
            return;
        }
        final Context app = ctx.getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                HttpURLConnection conn = null;
                PackageInstaller.Session session = null;
                try {
                    postProgress(cb, 0, "Connecting to GitHub...");
                    conn = openFollowingRedirects(info.apkUrl);
                    int code = conn.getResponseCode();
                    if (code != 200) {
                        postError(cb, "Download failed (HTTP " + code + ")");
                        return;
                    }
                    long total = conn.getContentLengthLong();
                    if (total <= 0 && info.apkSizeBytes > 0) total = info.apkSizeBytes;

                    PackageInstaller installer = app.getPackageManager().getPackageInstaller();
                    PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(
                            PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                    if (total > 0) params.setSize(total);
                    if (Build.VERSION.SDK_INT >= 31) {
                        params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
                    }

                    int sessionId = installer.createSession(params);
                    session = installer.openSession(sessionId);

                    InputStream in = conn.getInputStream();
                    OutputStream out = session.openWrite("cyberdeck_update.apk", 0, total > 0 ? total : -1L);
                    byte[] buf = new byte[32768];
                    long done = 0L;
                    int lastPct = -1;
                    int read;
                    while ((read = in.read(buf)) != -1) {
                        out.write(buf, 0, read);
                        done += read;
                        if (total > 0) {
                            int pct = (int) Math.min(99, (done * 100L) / total);
                            if (pct != lastPct) {
                                lastPct = pct;
                                postProgress(cb, pct, "Downloading... " + pct + "%");
                            }
                        }
                    }
                    session.fsync(out);
                    out.close();
                    in.close();

                    postProgress(cb, 100, "Verifying & launching installer...");

                    Intent statusIntent = new Intent(app, UpdateInstallReceiver.class);
                    statusIntent.setAction(UpdateInstallReceiver.ACTION_INSTALL_STATUS);
                    int flags = PendingIntent.FLAG_UPDATE_CURRENT
                            | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
                    PendingIntent pi = PendingIntent.getBroadcast(app, sessionId, statusIntent, flags);
                    session.commit(pi.getIntentSender());
                    session.close();
                    session = null;

                    MAIN.post(new Runnable() {
                        @Override public void run() { cb.onReadyForInstall(); }
                    });
                } catch (Exception e) {
                    if (session != null) {
                        try { session.abandon(); } catch (Exception ignored) { }
                        try { session.close(); } catch (Exception ignored) { }
                    }
                    postError(cb, "Update failed: " + e.getMessage());
                } finally {
                    if (conn != null) conn.disconnect();
                }
            }
        }).start();
    }

    private static HttpURLConnection openFollowingRedirects(String urlStr) throws Exception {
        String current = urlStr;
        for (int hops = 0; hops < 6; hops++) {
            HttpURLConnection c = (HttpURLConnection) new URL(current).openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(10000);
            c.setReadTimeout(20000);
            c.setRequestProperty("User-Agent", "Cyberdeck2077-Android");
            int code = c.getResponseCode();
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                String loc = c.getHeaderField("Location");
                c.disconnect();
                if (loc == null || loc.isEmpty()) throw new Exception("Empty redirect");
                current = loc;
            } else {
                return c;
            }
        }
        throw new Exception("Too many redirects");
    }

    /** Compares semantic version tags like "v1.18.0" vs "1.17.0". */
    public static boolean isNewerVersion(String remoteTag, String localVer) {
        int[] r = parseSemver(remoteTag);
        int[] l = parseSemver(localVer);
        for (int i = 0; i < 3; i++) {
            if (r[i] != l[i]) return r[i] > l[i];
        }
        return false;
    }

    private static int[] parseSemver(String raw) {
        int[] out = new int[]{0, 0, 0};
        if (raw == null) return out;
        String s = raw.trim();
        if (s.startsWith("v") || s.startsWith("V")) s = s.substring(1);
        int dash = s.indexOf('-');
        if (dash >= 0) s = s.substring(0, dash);
        String[] parts = s.split("\\.");
        for (int i = 0; i < Math.min(3, parts.length); i++) {
            try {
                out[i] = Integer.parseInt(parts[i].replaceAll("[^0-9]", ""));
            } catch (Exception ignored) { }
        }
        return out;
    }

    private static void postCheck(final CheckCallback cb, final ReleaseInfo info, final String err) {
        MAIN.post(new Runnable() {
            @Override public void run() { cb.onResult(info, err); }
        });
    }

    private static void postProgress(final DownloadCallback cb, final int pct, final String msg) {
        MAIN.post(new Runnable() {
            @Override public void run() { cb.onProgress(pct, msg); }
        });
    }

    private static void postError(final DownloadCallback cb, final String msg) {
        MAIN.post(new Runnable() {
            @Override public void run() { cb.onError(msg); }
        });
    }
}
