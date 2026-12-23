package io.stambeto.cyberdeck2077;

import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Pure-Java astronomical engine for ORBITAL // WORLD SYNC:
 * - Real subsolar point (lat/lon) for the live 3D Day/Night terminator & golden night city lights
 * - Real sunrise, sunset, daylight duration & solar progress for any (lat, lon)
 * - Real lunar phase angle, illumination % and phase label
 */
public final class OrbitalAstronomy {

    public static final class SolarInfo {
        public double subSolarLatDeg;
        public double subSolarLonDeg;
        public int sunriseMinLocal;     // minutes from local midnight (-1 if polar)
        public int sunsetMinLocal;      // minutes from local midnight (-1 if polar)
        public int solarNoonMinLocal;
        public int daylightMinutes;
        public float daylightProgress;  // 0..1 during daytime, <0 before sunrise, >1 after sunset
        public boolean isDaytime;
        public String sunriseStr;
        public String sunsetStr;
        public String noonStr;
        public String daylightStr;
    }

    public static final class MoonInfo {
        public float phase01;           // 0 = New, 0.25 = First Quarter, 0.5 = Full, 0.75 = Last Quarter
        public int illuminationPct;     // 0..100
        public float ageDays;           // 0..29.53
        public boolean waxing;
        public String phaseLabel;       // e.g. "WAXING 68%"
        public String fullName;         // e.g. "WAXING GIBBOUS"
    }

    private OrbitalAstronomy() {}

    /** Subsolar latitude & longitude in degrees at exact UTC epoch ms. */
    public static double[] subSolarLatLon(long utcMs) {
        double jd = utcMs / 86400000.0 + 2440587.5;
        double n = jd - 2451545.0; // days since J2000.0

        double L = normalize360(280.460 + 0.9856474 * n);
        double g = Math.toRadians(normalize360(357.528 + 0.9856003 * n));
        double lambda = Math.toRadians(L + 1.915 * Math.sin(g) + 0.020 * Math.sin(2.0 * g));
        double eps = Math.toRadians(23.439 - 0.0000004 * n);

        double sinDec = Math.sin(eps) * Math.sin(lambda);
        double declDeg = Math.toDegrees(Math.asin(Math.max(-1.0, Math.min(1.0, sinDec))));

        // Equation of time (minutes)
        double raRad = Math.atan2(Math.cos(eps) * Math.sin(lambda), Math.cos(lambda));
        double raDeg = normalize360(Math.toDegrees(raRad));
        double eotDeg = L - raDeg;
        if (eotDeg > 180.0) eotDeg -= 360.0;
        if (eotDeg < -180.0) eotDeg += 360.0;

        Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        utc.setTimeInMillis(utcMs);
        double utcHours = utc.get(Calendar.HOUR_OF_DAY)
                + utc.get(Calendar.MINUTE) / 60.0
                + utc.get(Calendar.SECOND) / 3600.0;

        // Subsolar longitude: 0° at 12:00 UTC (adjusted by equation of time)
        double lonDeg = -(utcHours - 12.0) * 15.0 - eotDeg;
        while (lonDeg > 180.0) lonDeg -= 360.0;
        while (lonDeg < -180.0) lonDeg += 360.0;

        return new double[]{declDeg, lonDeg};
    }

    /** Cosine of solar zenith angle (>0 sunlit, <=0 night) for a surface point. */
    public static double solarCosZenith(double latDeg, double lonDeg, double sunLatDeg, double sunLonDeg) {
        double lat = Math.toRadians(latDeg);
        double sLat = Math.toRadians(sunLatDeg);
        double dLon = Math.toRadians(lonDeg - sunLonDeg);
        return Math.sin(lat) * Math.sin(sLat) + Math.cos(lat) * Math.cos(sLat) * Math.cos(dLon);
    }

    /** Computes local sunrise, sunset, daylight duration & current progress for user's timezone. */
    public static SolarInfo computeSolar(long utcMs, double latDeg, double lonDeg, TimeZone tz) {
        SolarInfo info = new SolarInfo();
        double[] sub = subSolarLatLon(utcMs);
        info.subSolarLatDeg = sub[0];
        info.subSolarLonDeg = sub[1];

        Calendar local = Calendar.getInstance(tz);
        local.setTimeInMillis(utcMs);
        int doy = local.get(Calendar.DAY_OF_YEAR);
        int nowMin = local.get(Calendar.HOUR_OF_DAY) * 60 + local.get(Calendar.MINUTE);
        double tzOffsetHrs = tz.getOffset(utcMs) / 3600000.0;

        // NOAA solar calculation (accurate to ~2 minutes globally)
        double gamma = 2.0 * Math.PI / 365.0 * (doy - 1 + (12.0 - 12.0) / 24.0);
        double eqTime = 229.18 * (0.000075
                + 0.001868 * Math.cos(gamma)
                - 0.032077 * Math.sin(gamma)
                - 0.014615 * Math.cos(2.0 * gamma)
                - 0.040849 * Math.sin(2.0 * gamma));
        double decl = 0.006918
                - 0.399912 * Math.cos(gamma)
                + 0.070257 * Math.sin(gamma)
                - 0.006758 * Math.cos(2.0 * gamma)
                + 0.000907 * Math.sin(2.0 * gamma)
                - 0.002697 * Math.cos(3.0 * gamma)
                + 0.00148 * Math.sin(3.0 * gamma);

        double latRad = Math.toRadians(Math.max(-89.0, Math.min(89.0, latDeg)));
        double zenith = Math.toRadians(90.833);
        double cosHa = (Math.cos(zenith) / (Math.cos(latRad) * Math.cos(decl)))
                - Math.tan(latRad) * Math.tan(decl);

        double snoonMin = 720.0 - 4.0 * lonDeg - eqTime + tzOffsetHrs * 60.0;
        info.solarNoonMinLocal = clampDayMin((int) Math.round(snoonMin));
        info.noonStr = fmtMin(info.solarNoonMinLocal);

        if (cosHa > 1.0) {
            // Polar night
            info.sunriseMinLocal = -1;
            info.sunsetMinLocal = -1;
            info.daylightMinutes = 0;
            info.daylightProgress = 0f;
            info.isDaytime = false;
            info.sunriseStr = "--:--";
            info.sunsetStr = "--:--";
            info.daylightStr = "0H 00M";
        } else if (cosHa < -1.0) {
            // Midnight sun
            info.sunriseMinLocal = 0;
            info.sunsetMinLocal = 1439;
            info.daylightMinutes = 1440;
            info.daylightProgress = Math.max(0f, Math.min(1f, nowMin / 1440f));
            info.isDaytime = true;
            info.sunriseStr = "00:00";
            info.sunsetStr = "24:00";
            info.daylightStr = "24H 00M";
        } else {
            double haDeg = Math.toDegrees(Math.acos(cosHa));
            int sr = clampDayMin((int) Math.round(snoonMin - 4.0 * haDeg));
            int ss = clampDayMin((int) Math.round(snoonMin + 4.0 * haDeg));
            // Compute daylight duration directly from hour angle so midnight wrap-around (ss < sr) never collapses
            int span = Math.max(1, Math.min(1440, (int) Math.round(8.0 * haDeg)));
            info.sunriseMinLocal = sr;
            info.sunsetMinLocal = ss;
            info.daylightMinutes = span;
            info.sunriseStr = fmtMin(sr);
            info.sunsetStr = fmtMin(ss);
            info.daylightStr = String.format(Locale.US, "%dH %02dM", span / 60, span % 60);
            if (ss >= sr) {
                info.isDaytime = nowMin >= sr && nowMin <= ss;
                info.daylightProgress = (nowMin - sr) / (float) span;
            } else {
                // Midnight wrap-around: daytime spans [sr..1440) U [0..ss]
                info.isDaytime = (nowMin >= sr) || (nowMin <= ss);
                if (info.isDaytime) {
                    int elapsed = (nowMin >= sr) ? (nowMin - sr) : (1440 - sr + nowMin);
                    info.daylightProgress = Math.max(0f, Math.min(1f, elapsed / (float) span));
                } else {
                    int sinceSet = nowMin - ss;
                    int untilRise = sr - nowMin;
                    info.daylightProgress = (sinceSet <= untilRise) ? 1.05f : -0.05f;
                }
            }
        }
        return info;
    }

    /** Real moon phase & illumination from synodic cycle (known New Moon J2000 reference: 2000-01-06 18:14 UTC). */
    public static MoonInfo computeMoon(long utcMs) {
        final double SYNODIC = 29.530588853;
        final double REF_NEW_MOON_MS = 947182440000.0; // 2000-01-06T18:14:00Z
        double daysSince = (utcMs - REF_NEW_MOON_MS) / 86400000.0;
        double cycles = daysSince / SYNODIC;
        double phase = cycles - Math.floor(cycles);
        if (phase < 0.0) phase += 1.0;

        double illum = 0.5 * (1.0 - Math.cos(phase * 2.0 * Math.PI));
        int pct = Math.max(0, Math.min(100, (int) Math.round(illum * 100.0)));
        boolean waxing = phase < 0.5;

        String shortWord;
        String fullWord;
        if (phase < 0.03 || phase > 0.97) {
            shortWord = "NEW";
            fullWord = "NEW MOON";
        } else if (phase < 0.22) {
            shortWord = "WAXING";
            fullWord = "WAXING CRESCENT";
        } else if (phase < 0.28) {
            shortWord = "FIRST QTR";
            fullWord = "FIRST QUARTER";
        } else if (phase < 0.47) {
            shortWord = "WAXING";
            fullWord = "WAXING GIBBOUS";
        } else if (phase < 0.53) {
            shortWord = "FULL";
            fullWord = "FULL MOON";
        } else if (phase < 0.72) {
            shortWord = "WANING";
            fullWord = "WANING GIBBOUS";
        } else if (phase < 0.78) {
            shortWord = "LAST QTR";
            fullWord = "LAST QUARTER";
        } else {
            shortWord = "WANING";
            fullWord = "WANING CRESCENT";
        }

        MoonInfo m = new MoonInfo();
        m.phase01 = (float) phase;
        m.illuminationPct = pct;
        m.ageDays = (float) (phase * SYNODIC);
        m.waxing = waxing;
        m.phaseLabel = shortWord + " " + pct + "%";
        m.fullName = fullWord;
        return m;
    }

    private static double normalize360(double deg) {
        double r = deg % 360.0;
        return r < 0.0 ? (r + 360.0) : r;
    }

    private static int clampDayMin(int m) {
        int r = m % 1440;
        return r < 0 ? (r + 1440) : r;
    }

    private static String fmtMin(int min) {
        int h = (min / 60) % 24;
        int m = min % 60;
        return String.format(Locale.US, "%02d:%02d", h, m);
    }
}
