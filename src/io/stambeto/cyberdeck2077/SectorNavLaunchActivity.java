package io.stambeto.cyberdeck2077;

import android.app.Activity;
import android.os.Bundle;

/** Translucent BAL-safe launcher for SECTOR // MAP navigation & Google Maps handoff. */
public final class SectorNavLaunchActivity extends Activity {
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SectorMapWidgetProvider.launchGoogleMaps(this);
        finish();
        overridePendingTransition(0, 0);
    }
}
