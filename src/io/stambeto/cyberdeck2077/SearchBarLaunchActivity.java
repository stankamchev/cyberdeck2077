package io.stambeto.cyberdeck2077;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.speech.RecognizerIntent;
import android.widget.Toast;
import java.util.ArrayList;

/**
 * Translucent BAL-safe launcher for NETRUNNER // SEARCH BAR:
 * - MODE_SEARCH: opens the user's default web browser
 * - MODE_VOICE : launches a resolved voice search / assistant from foreground Activity context
 * - MODE_LENS  : launches Google Lens / visual scanner (with Camera fallback)
 */
public final class SearchBarLaunchActivity extends Activity {
    static final String EXTRA_MODE = "mode";
    static final int MODE_SEARCH = 0;
    static final int MODE_VOICE  = 1;
    static final int MODE_LENS   = 2;

    private static final int REQ_SPEECH = 3691;
    private boolean waitingForResult = false;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        int mode = getIntent() == null ? MODE_SEARCH : getIntent().getIntExtra(EXTRA_MODE, MODE_SEARCH);
        if (mode == MODE_VOICE) {
            launchVoice();
        } else if (mode == MODE_LENS) {
            launchLens();
        } else {
            launchDefaultBrowser(null);
        }

        if (!waitingForResult) {
            finish();
            overridePendingTransition(0, 0);
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_SPEECH && resultCode == RESULT_OK && data != null) {
            ArrayList<String> results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (results != null && !results.isEmpty() && results.get(0) != null && !results.get(0).trim().isEmpty()) {
                String q = results.get(0).trim();
                launchDefaultBrowser("https://www.google.com/search?q=" + Uri.encode(q));
            }
        }
        finish();
        overridePendingTransition(0, 0);
    }

    private void launchDefaultBrowser(String url) {
        PackageManager pm = getPackageManager();
        Uri targetUri = Uri.parse(url != null ? url : "https://www.google.com");

        // Resolve the user's actual default https:// web browser
        String defaultBrowserPkg = resolveDefaultBrowserPackage(pm);

        if (url != null) {
            // Open specific search URL in the default browser
            Intent view = new Intent(Intent.ACTION_VIEW, targetUri);
            if (defaultBrowserPkg != null) view.setPackage(defaultBrowserPkg);
            view.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (tryStartResolved(pm, view)) return;
            view.setPackage(null);
            if (tryStartResolved(pm, view)) return;
        } else {
            // 1) Launch the default browser's main activity directly
            if (defaultBrowserPkg != null) {
                try {
                    Intent main = pm.getLaunchIntentForPackage(defaultBrowserPkg);
                    if (main != null) {
                        main.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                        startActivity(main);
                        return;
                    }
                } catch (Exception ignored) { }
            }

            // 2) Standard Android browser category selector
            Intent catBrowser = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER);
            catBrowser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (tryStartResolved(pm, catBrowser)) return;

            // 3) Fallback ACTION_VIEW https://www.google.com
            Intent view = new Intent(Intent.ACTION_VIEW, targetUri);
            view.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (tryStartResolved(pm, view)) return;
        }

        Toast.makeText(this, "No web browser found on this device", Toast.LENGTH_SHORT).show();
    }

    private String resolveDefaultBrowserPackage(PackageManager pm) {
        try {
            // Probe a generic non-App-Link URI with CATEGORY_BROWSABLE so Android App Links
            // for google.com do not hijack resolution to Google Quick Search Box.
            Intent probe = new Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))
                    .addCategory(Intent.CATEGORY_BROWSABLE);
            ResolveInfo ri = pm.resolveActivity(probe, PackageManager.MATCH_DEFAULT_ONLY);
            if (ri != null && ri.activityInfo != null) {
                String pkg = ri.activityInfo.packageName;
                if (pkg != null && !pkg.isEmpty()
                        && !"android".equals(pkg)
                        && !"com.google.android.googlequicksearchbox".equals(pkg)
                        && !"com.android.internal.app.ResolverActivity".equals(ri.activityInfo.name)
                        && !getPackageName().equals(pkg)) {
                    return pkg;
                }
            }
        } catch (Exception ignored) { }
        return null;
    }

    private void launchVoice() {
        PackageManager pm = getPackageManager();
        Intent[] direct = new Intent[]{
                new Intent(RecognizerIntent.ACTION_WEB_SEARCH)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH),
                new Intent(RecognizerIntent.ACTION_VOICE_SEARCH_HANDS_FREE)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH),
                new Intent(Intent.ACTION_VOICE_COMMAND),
                new Intent("android.intent.action.VOICE_ASSIST")
        };
        for (Intent candidate : direct) {
            if (tryStartResolved(pm, candidate)) return;
        }

        // Last voice fallback: standard speech recognizer -> forward transcript to default browser search
        Intent recognize = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
                .putExtra(RecognizerIntent.EXTRA_PROMPT, "SEARCH NET // SPEAK QUERY");
        if (recognize.resolveActivity(pm) != null) {
            try {
                waitingForResult = true;
                startActivityForResult(recognize, REQ_SPEECH);
                return;
            } catch (Exception ignored) {
                waitingForResult = false;
            }
        }

        Toast.makeText(this, "Voice search is unavailable on this device", Toast.LENGTH_SHORT).show();
    }

    private void launchLens() {
        PackageManager pm = getPackageManager();
        Intent lensApp = null;
        try {
            lensApp = pm.getLaunchIntentForPackage("com.google.ar.lens");
        } catch (Exception ignored) { }

        Intent[] tries = new Intent[]{
                lensApp,
                new Intent(Intent.ACTION_VIEW, Uri.parse("googleapp://lens"))
                        .setPackage("com.google.android.googlequicksearchbox"),
                new Intent(Intent.ACTION_VIEW, Uri.parse("googleapp://lens")),
                new Intent("com.google.android.googlequicksearchbox.LENS"),
                new Intent().setComponent(new ComponentName(
                        "com.google.android.googlequicksearchbox",
                        "com.google.android.apps.search.lens.LensActivity")),
                new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        };
        for (Intent candidate : tries) {
            if (tryStartResolved(pm, candidate)) return;
        }

        Toast.makeText(this, "Visual scanner is unavailable on this device", Toast.LENGTH_SHORT).show();
    }

    private boolean tryStartResolved(PackageManager pm, Intent intent) {
        if (intent == null) return false;
        try {
            if (intent.resolveActivity(pm) == null) return false;
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }
}
