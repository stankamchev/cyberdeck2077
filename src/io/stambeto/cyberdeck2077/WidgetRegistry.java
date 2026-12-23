package io.stambeto.cyberdeck2077;

import android.Manifest;
import android.app.NotificationManager;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import java.util.ArrayList;
import java.util.List;

/** Central plain-English catalog of all 20 Cyberdeck widgets for the Admin Dashboard & Detail pages. */
public final class WidgetRegistry {
    public static final String CAT_ESSENTIALS = "ESSENTIALS";
    public static final String CAT_PRIVACY    = "PRIVACY & NETWORK";
    public static final String CAT_MEDIA      = "MEDIA & GEAR";
    public static final String CAT_SHORTCUTS  = "SHORTCUTS & TOOLS";

    public static final class Entry {
        public final String id;
        public final String category;
        public final String title;
        public final String pickerName;
        public final String sizes;
        public final String summary;
        public final String whatItDoes;
        public final String howToUse;
        public final Class<?> providerClass;

        Entry(String id, String category, String title, String pickerName, String sizes,
              String summary, String whatItDoes, String howToUse, Class<?> providerClass) {
            this.id = id;
            this.category = category;
            this.title = title;
            this.pickerName = pickerName;
            this.sizes = sizes;
            this.summary = summary;
            this.whatItDoes = whatItDoes;
            this.howToUse = howToUse;
            this.providerClass = providerClass;
        }
    }

    private static final Entry[] ALL = new Entry[]{
            // --- ESSENTIALS ---
            new Entry("nameplate", CAT_ESSENTIALS,
                    "Name Banner", "CYBER // ID Banner", "4×1",
                    "Shows your custom name or callsign across the top of your screen.",
                    "A clean cyberpunk banner displaying your chosen name along with your phone model and Android version.",
                    "• Change the displayed name right here in settings.\n• Tap the banner on your home screen anytime to open this dashboard.",
                    NameplateWidgetProvider.class),

            new Entry("clock", CAT_ESSENTIALS,
                    "Clock & Calendar", "CYBER // Chrono + Cal", "4×2",
                    "Live digital clock, today's date, and an interactive monthly calendar.",
                    "Shows the exact current time, date, your city name, and a full monthly calendar with today highlighted.",
                    "• Tap the left clock side to open your Clock / Alarms app.\n• Tap < or > arrows to browse previous and next months.\n• Tap the month name to jump straight back to today.",
                    ClockCalendarWidgetProvider.class),

            new Entry("analog", CAT_ESSENTIALS,
                    "Analog Watch", "CYBER // Analog Watch", "2×2",
                    "Glowing cyberpunk watch face with date window and digital time bar.",
                    "A tactical analog watch face that updates every minute, complete with glowing hands, a small date box, and a digital time strip underneath.",
                    "• Tap anywhere on the watch to open your Clock & Alarms app.",
                    AnalogWatchWidgetProvider.class),

            new Entry("weather", CAT_ESSENTIALS,
                    "Weather", "CYBER // Sector Weather", "4×2",
                    "Adaptive 6-case weather HUD with glowing holographic icons, thermal range bar, hourly curve, and precipitation bars.",
                    "Shows live Open-Meteo weather with 6 adaptive condition states (Clear, Overcast, Fog, Rain, Thunderstorm, Snow), glowing holographic emblems, horizontal HI/LO thermal range slider, 4-slot hourly temperature curve, and segmented POP/Precipitation meters.",
                    "• Tap the widget anytime to refresh live weather and hourly forecast.\n• Resize to 4×2 for the full Netrunner Adaptive Weather Matrix.\n• Use the city setting below to switch between automatic GPS or any city worldwide.",
                    WeatherWidgetProvider.class),

            new Entry("vitals", CAT_ESSENTIALS,
                    "Battery & Storage", "CYBER // Vitals HUD", "2×2",
                    "Battery level, charging temperature, memory (RAM), and free storage.",
                    "Gives you a quick check on your phone's battery charge, battery temperature, voltage, memory usage, and storage space.",
                    "• Tap anywhere on the widget to refresh the numbers immediately.",
                    TelemetryWidgetProvider.class),

            new Entry("holochassis", CAT_ESSENTIALS,
                    "Holo Chassis Diagnostics", "CYBER // Holo Chassis", "4×2 (main), 4×3 (tall), 2×2 (mini)",
                    "Floating 3D holographic wireframe of your phone with live Battery, RAM, 5G Uplink, and Storage callouts.",
                    "Projects a glowing 3D isometric wireframe smartphone above a holographic emitter ring with X-ray internals and live angular telemetry callouts. Turns crimson if your battery gets low or hot.",
                    "• Tap the center 3D hologram to rotate through 4 Ripperdoc angles (including Rear X-Ray view).\n• Tap the left or right stats to refresh live telemetry immediately.\n• Resize to 4×2 for the full Ripperdoc blueprint or 2×2 for a compact mini holo emitter.",
                    HoloChassisWidgetProvider.class),

            new Entry("orbital", CAT_ESSENTIALS,
                    "Orbital World Sync", "CYBER // Orbital World", "4×3 (resizable 4×2–4×4)",
                    "3D holographic Earth with live Day/Night terminator, golden night city lights, solar arc, moon phase, and 3 world clocks.",
                    "Renders a live 3D holographic Earth showing the real sunlit and night hemispheres with glowing city lights on the dark side, curved orbital flight arcs from your location to 3 customizable world cities, plus real sunrise/sunset, daylight progress, and moon phase.",
                    "• Tap ROTATE VIEW (or the 3D globe) to spin across 5 orbital angles: Home Sector, Americas, Asia-Pacific, Solar Dayside, and Night Lights.\n• Tap PINNED CITIES (or the world clocks) to choose any 3 of 24 world cities.\n• Tap SOLAR / MOON to switch between the golden daylight arc and detailed sunrise/sunset/moon telemetry.",
                    OrbitalWorldWidgetProvider.class),

            new Entry("steps", CAT_ESSENTIALS,
                    "Step Counter", "CYBER // Step Counter", "2×2 to 4×2",
                    "Daily steps, walking distance, calories burned, and goal progress.",
                    "Reads your phone's built-in motion sensor to count your steps today and estimates distance walked and calories burned. Stretch it to 4×2 for the full circular goal gauge and 24-hour activity graph.",
                    "• Allow Step Counter access below so it can read your daily steps.\n• Tap the widget anytime to update your step count right away.\n• Resize wider (4×2) for the full MK.II activity graph layout.",
                    StepsWidgetProvider.class),

            // --- PRIVACY & NETWORK ---
            new Entry("blackwall", CAT_PRIVACY,
                    "Blackwall Security Suite", "CYBER // Blackwall", "4×2 (compact) to 4×4 (tall)",
                    "Real phone security: Stealth radio kill, Malware DNS ICE, Vault Lock (clipboard + 2FA privacy), Per-App Firewall, and 6-point Audit.",
                    "Hardens your phone with 4 real Android security modules plus a live 6-point Security Audit that detects hidden Wi-Fi/BLE scanning, long screen timeouts, exposed lock-screen 2FA codes, and Accessibility spyware.",
                    "• Tap ENGAGE / DISENGAGE for full lockdown (cuts tracking radios, enables DNS ICE, wipes clipboard, hides lock-screen 2FA codes, tightens screen timeout to 30s, and starts Firewall).\n• Tap the top shield / Exposure Level to open the 6-point Security Audit and pick your Trusted Firewall Apps.\n• Tap any of the 4 tiles (STEALTH, DNS ICE, VAULT LOCK, FIREWALL) to toggle them individually.",
                    BlackwallWidgetProvider.class),

            new Entry("signal", CAT_PRIVACY,
                    "Network & Signal", "CYBER // Signal", "4×2 (main), 4×1 (strip), 2×2 (tile)",
                    "5G / Wi-Fi signal strength, live traffic speed, ping test, and daily/monthly data used.",
                    "Monitors your live mobile or Wi-Fi connection strength, real-time traffic graph, internet response time (ping), and how much data you've used today and this month.",
                    "• Tap the body of the widget to run a fresh ping check right now.\n• Tap the top header to open Android's quick Internet panel.\n• Resize it to 4×2 (full graph), 4×1 (single strip), or 2×2 (compact tile).",
                    SignalWidgetProvider.class),

            new Entry("toggles", CAT_PRIVACY,
                    "Quick Toggles", "CYBER // Quick Toggles", "4×2",
                    "One-tap switches for Flashlight, Do Not Disturb, Internet, and Location.",
                    "Puts your four most-used phone switches right on your home screen with clear ON/OFF lights that stay synced even if you change them from the top shade.",
                    "• Tap TORCH to turn the flashlight on or off.\n• Tap FOCUS to turn Do Not Disturb on or off.\n• Tap 5G / WI-FI to open Android's floating Internet switcher.\n• Tap LOCATION to turn GPS on or off.",
                    QuickTogglesWidgetProvider.class),

            new Entry("qr", CAT_PRIVACY,
                    "Wi-Fi & Hotspot QR", "CYBER // Data Shard QR", "4×2",
                    "Scannable QR code so friends can join your Hotspot or Wi-Fi in one scan.",
                    "Creates a real scannable QR code for your mobile hotspot or home Wi-Fi, hidden behind a privacy lock until you tap to show it.",
                    "• Tap TAP TO SHOW to reveal the QR code (it hides itself again after 5 minutes).\n• Tap the QR code to open a bright fullscreen version for easy scanning.\n• Tap the network name to switch between saved networks, or tap the top bar to edit them.",
                    QrShardWidgetProvider.class),

            new Entry("neuralload", CAT_PRIVACY,
                    "Screen Time (Neural Load)", "CYBER // Neural Load", "4×2",
                    "Today's screen time vs your daily limit, top 3 apps, and 1-tap Focus Mode.",
                    "Tracks how long you've been on your phone today, compares it to yesterday, highlights your top 3 apps, and warns you if you pass your daily limit.",
                    "• Set your daily limit (2h to 8h) right here in settings.\n• Tap FOCUS MODE on the right to silence notifications immediately.\n• Tap the left side to refresh your screen time, or the top bar to open these settings.",
                    NeuralLoadWidgetProvider.class),

            // --- MEDIA & GEAR ---
            new Entry("sonic", CAT_MEDIA,
                    "Sonic Audio Scanner", "CYBER // Sonic Shard", "2×2",
                    "Brand-free glowing acoustic equalizer core with 1-tap instant song identification.",
                    "A pure Cyberdeck 2×2 audio scanner featuring a glowing 56-bar radial equalizer core, a subtle last-scan timestamp readout, and a full-width ID TRACK trigger that jumps straight into live song recognition (Shazam primary, Google Song Search fallback).",
                    "• Tap the glowing AUDIO CORE or ID TRACK > button to identify any song playing around you in 1 tap.\n• Tap the LAST SCAN line above the button to open your song recognition history.",
                    SonicShardWidgetProvider.class),

            new Entry("buds", CAT_MEDIA,
                    "Earbuds Control", "CYBER // Buds HUD", "2×2 (mini), 4×1 (strip), 4×2 (rings)",
                    "Earbuds battery, volume, and ANC / Play controls for CMF, Nothing, Sony, Rail, AirPods & more.",
                    "Shows live battery levels and controls for your wireless earbuds. On CMF and Nothing buds it reads Left, Right, and Case battery plus lets you switch ANC / Ambient / Off. On Sony, Skullcandy Rail, AirPods, and other buds it shows battery, volume, and Play/Pause.",
                    "• Tap the battery ring or pills to sync fresh battery numbers.\n• Tap the device name / top left to open Bluetooth settings.\n• Tap - / + for volume, and the middle button for ANC (CMF/Nothing) or Play/Pause (all other buds).\n• Resize to 4×2 for 3 big circular gauges, 4×1 for a minimal bar, or 2×2 for a compact square.",
                    AirPodsWidgetProvider.class),

            // --- SHORTCUTS & TOOLS ---
            new Entry("dock", CAT_SHORTCUTS,
                    "5-App Dock Bar", "CYBER // Dock Bar", "4×1",
                    "Glowing 5-app bottom launcher bar where you can pick any 5 apps you want.",
                    "A sleek glowing shortcut bar for your 5 favorite apps (defaults to Phone, Browser, Messages, Camera, and Settings), highlighting the last app you opened.",
                    "• Tap any of the 5 tiles to open that app immediately.\n• Tap 'Choose Your 5 Dock Apps' below to customize any slot to any app on your phone.",
                    DockWidgetProvider.class),

            new Entry("sector", CAT_SHORTCUTS,
                    "Map & Directions", "CYBER // Sector Map", "2×2 to 4×2",
                    "Live dark-mode minimap with saved places, walking/driving time, and Google Maps launch.",
                    "Displays a real dark-cyan map around your live location, lets you save favorite places, and shows your walking or driving time to them.",
                    "• Tap the top bar to open Sector Map settings and manage saved places.\n• Tap the bottom-left ETA/place readout to cycle through your saved places.\n• Tap the map or bottom-right button to open directions in Google Maps.",
                    SectorMapWidgetProvider.class),

            new Entry("neurallink", CAT_SHORTCUTS,
                    "AI Launcher", "CYBER // Neural Link", "4×3 to 4×4",
                    "6-button launcher for Perplexity, Gemini, Claude, ChatGPT, Muse, and Grok.",
                    "Gives you one-tap access to your six AI assistants in a matching glowing grid that flashes when you launch a chat.",
                    "• Tap any AI card to jump straight into that app (or its website if the app isn't installed).",
                    NeuralLinkWidgetProvider.class),

            new Entry("quickdeck", CAT_SHORTCUTS,
                    "Quick Deck", "CYBER // Quick Deck", "4×1",
                    "5 fast shortcuts for AI, Mail, Maps, Media, and Settings.",
                    "A compact 5-slot launcher bar that automatically finds your installed AI, Mail, Maps, Music, and Settings apps.",
                    "• Tap any slot (AI, MAIL, MAPS, MEDIA, SYS) to launch that category right away.",
                    QuickDeckWidgetProvider.class),

            new Entry("searchbar", CAT_SHORTCUTS,
                    "Netrunner Search Bar", "CYBER // Search Bar", "4×1",
                    "Cyberpunk web bar with one-tap default browser launch, Voice Search, and Lens visual scan.",
                    "Replaces the stock search bar with a glowing MK.II armored terminal that opens your default web browser, voice assistant, or visual Lens scanner.",
                    "• Tap the search bar to open your default web browser right away.\n• Tap VOICE to search with your voice.\n• Tap SCAN to open Google Lens / visual scanner.",
                    SearchBarWidgetProvider.class)
    };

    private WidgetRegistry() {}

    public static Entry[] all() {
        return ALL;
    }

    public static Entry findById(String id) {
        if (id == null) return ALL[0];
        for (Entry e : ALL) {
            if (e.id.equals(id)) return e;
        }
        return ALL[0];
    }

    public static List<Entry> byCategory(String cat) {
        List<Entry> out = new ArrayList<>();
        for (Entry e : ALL) {
            if (e.category.equals(cat)) out.add(e);
        }
        return out;
    }

    public static int placedCount(Context ctx, Entry e) {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, e.providerClass));
            return ids == null ? 0 : ids.length;
        } catch (Exception ex) {
            return 0;
        }
    }

    public static int totalPlacedWidgets(Context ctx) {
        int count = 0;
        for (Entry e : ALL) count += placedCount(ctx, e);
        return count;
    }

    /** Returns a short plain-English setup notice if a widget needs a permission, or null if ready. */
    public static String setupNeededReason(Context ctx, Entry e) {
        if ("buds".equals(e.id) && !AirPodsManager.hasBluetoothPermissions(ctx)) {
            return "Allow Bluetooth";
        }
        if ("neuralload".equals(e.id) && !NeuralLoadStats.hasUsageStatsPermission(ctx)) {
            return "Allow Screen Time";
        }
        if ("signal".equals(e.id) && !NeuralLoadStats.hasUsageStatsPermission(ctx)) {
            return "Allow Data Usage";
        }
        if ("steps".equals(e.id)
                && ctx.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED) {
            return "Allow Steps";
        }
        if ("toggles".equals(e.id)) {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null && !nm.isNotificationPolicyAccessGranted()) {
                return "Allow Focus (DND)";
            }
        }
        if ("sector".equals(e.id) && !SectorGeoClient.hasLocationPermission(ctx)) {
            return "Allow Location";
        }
        return null;
    }

    /** Triggers an immediate refresh for a single widget type. */
    public static void refreshWidget(Context ctx, Entry e) {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, e.providerClass));
            if (ids == null || ids.length == 0) return;

            switch (e.id) {
                case "nameplate":  NameplateWidgetProvider.updateAll(ctx, mgr, ids); break;
                case "clock":      ClockCalendarWidgetProvider.updateAll(ctx, mgr, ids); break;
                case "analog":     AnalogWatchWidgetProvider.updateAll(ctx, mgr, ids); break;
                case "weather":    WeatherWidgetProvider.updateAll(ctx, mgr, ids, true); break;
                case "vitals":     TelemetryWidgetProvider.updateAll(ctx, mgr, ids); break;
                case "holochassis": HoloChassisWidgetProvider.updateAll(ctx, mgr, ids); break;
                case "orbital":     OrbitalWorldWidgetProvider.updateAll(ctx, mgr, ids); break;
                case "steps":      StepsWidgetProvider.refresh(ctx, mgr, ids); break;
                case "blackwall":  BlackwallWidgetProvider.updateAll(ctx, mgr, ids); break;
                case "signal":     SignalWidgetProvider.updateAll(ctx, mgr, ids, true); break;
                case "toggles":    QuickTogglesWidgetProvider.updateAll(ctx, mgr, ids); break;
                case "qr":         QrShardWidgetProvider.updateAll(ctx, mgr, ids); break;
                case "neuralload": NeuralLoadWidgetProvider.updateAll(ctx, mgr, ids); break;
                case "buds":       AirPodsWidgetProvider.updateAll(ctx, mgr, ids); AirPodsWidgetProvider.triggerScanAndRefresh(ctx); break;
                case "sonic":      SonicShardWidgetProvider.updateAll(ctx, mgr, ids, false); break;
                case "dock":       DockWidgetProvider.updateAll(ctx, mgr, ids); break;
                case "sector":     SectorMapWidgetProvider.updateAll(ctx, mgr, ids, true); break;
                case "neurallink": NeuralLinkWidgetProvider.updateAll(ctx, mgr, ids, -1); break;
                case "quickdeck":  QuickDeckWidgetProvider.updateAll(ctx, mgr, ids); break;
                case "searchbar":  SearchBarWidgetProvider.updateAll(ctx, mgr, ids); break;
                default:           BootAndRefreshReceiver.refreshAllWidgets(ctx); break;
            }
        } catch (Exception ignored) { }
    }
}
