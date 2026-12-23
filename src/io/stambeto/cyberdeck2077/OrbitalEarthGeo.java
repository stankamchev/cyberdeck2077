package io.stambeto.cyberdeck2077;

/**
 * Compact 3D vector world geometry for ORBITAL // WORLD SYNC:
 * - Clean geographic continent & major island polygons (lat, lon pairs)
 * - 56 real global metro city-light clusters (glow golden on the night side!)
 * - 24 selectable pinned world cities with real IANA timezones & coordinates
 */
public final class OrbitalEarthGeo {

    public static final class WorldCity {
        public final String id;
        public final String name;
        public final String tzId;
        public final double lat;
        public final double lon;

        public WorldCity(String id, String name, String tzId, double lat, double lon) {
            this.id = id;
            this.name = name;
            this.tzId = tzId;
            this.lat = lat;
            this.lon = lon;
        }
    }

    public static final WorldCity[] CATALOG = new WorldCity[]{
            new WorldCity("london",   "LONDON",        "Europe/London",        51.51,   -0.13),
            new WorldCity("tokyo",    "TOKYO",         "Asia/Tokyo",           35.68,  139.69),
            new WorldCity("newyork",  "NEW YORK",      "America/New_York",     40.71,  -74.01),
            new WorldCity("sf",       "SAN FRANCISCO", "America/Los_Angeles",  37.77, -122.42),
            new WorldCity("paris",    "PARIS",         "Europe/Paris",         48.86,    2.35),
            new WorldCity("berlin",   "BERLIN",        "Europe/Berlin",        52.52,   13.40),
            new WorldCity("zurich",   "ZURICH",        "Europe/Zurich",        47.37,    8.54),
            new WorldCity("istanbul", "ISTANBUL",      "Europe/Istanbul",      41.01,   28.98),
            new WorldCity("dubai",    "DUBAI",         "Asia/Dubai",           25.20,   55.27),
            new WorldCity("singapore","SINGAPORE",     "Asia/Singapore",        1.35,  103.82),
            new WorldCity("seoul",    "SEOUL",         "Asia/Seoul",           37.57,  126.98),
            new WorldCity("sydney",   "SYDNEY",        "Australia/Sydney",    -33.87,  151.21),
            new WorldCity("la",       "LOS ANGELES",   "America/Los_Angeles",  34.05, -118.24),
            new WorldCity("chicago",  "CHICAGO",       "America/Chicago",      41.88,  -87.63),
            new WorldCity("toronto",  "TORONTO",       "America/Toronto",      43.65,  -79.38),
            new WorldCity("saopaulo", "SAO PAULO",     "America/Sao_Paulo",   -23.55,  -46.63),
            new WorldCity("cairo",    "CAIRO",         "Africa/Cairo",         30.04,   31.24),
            new WorldCity("mumbai",   "MUMBAI",        "Asia/Kolkata",         19.08,   72.88),
            new WorldCity("bangkok",  "BANGKOK",       "Asia/Bangkok",         13.76,  100.50),
            new WorldCity("hongkong", "HONG KONG",     "Asia/Hong_Kong",       22.32,  114.17),
            new WorldCity("stockholm","STOCKHOLM",     "Europe/Stockholm",     59.33,   18.07),
            new WorldCity("capetown", "CAPE TOWN",     "Africa/Johannesburg", -33.92,   18.42),
            new WorldCity("reykjavik","REYKJAVIK",     "Atlantic/Reykjavik",   64.15,  -21.94),
            new WorldCity("honolulu", "HONOLULU",      "Pacific/Honolulu",     21.31, -157.86)
    };

    public static WorldCity findCity(String id) {
        if (id != null) {
            for (WorldCity c : CATALOG) {
                if (c.id.equals(id)) return c;
            }
        }
        return CATALOG[0];
    }

    /**
     * Major world landmass polygons as interleaved {lat, lon, lat, lon, ...}.
     * Clean stylized cartographic outlines designed for crisp holographic wireframe rendering.
     */
    public static final float[][] LANDMASSES = new float[][]{
            // 1. Europe + Scandinavia
            {
                    36f, -9f, 43f, -9f, 44f, -2f, 48f, -5f, 51f, 2f, 54f, 8f, 57f, 8f,
                    56f, 12f, 59f, 11f, 62f, 5f, 68f, 14f, 71f, 25f, 70f, 31f, 66f, 38f,
                    64f, 29f, 60f, 21f, 60f, 30f, 55f, 21f, 54f, 14f, 52f, 24f, 46f, 31f,
                    44f, 29f, 41f, 29f, 38f, 24f, 40f, 19f, 45f, 13f, 41f, 16f, 38f, 15f,
                    44f, 9f, 43f, 3f, 36f, -5f
            },
            // 2. Great Britain & Ireland
            {
                    50f, -5f, 53f, -4f, 58f, -5f, 58f, -2f, 54f, 0f, 51f, 1f
            },
            // 3. Africa
            {
                    36f, -6f, 37f, 10f, 32f, 15f, 31f, 32f, 22f, 37f, 12f, 44f, 11f, 51f,
                    2f, 45f, -5f, 40f, -15f, 41f, -26f, 33f, -34f, 26f, -35f, 19f, -26f, 15f,
                    -16f, 12f, -6f, 12f, 4f, 9f, 5f, -4f, 10f, -15f, 15f, -17f, 21f, -17f,
                    28f, -13f, 33f, -8f
            },
            // 4. Madagascar
            {
                    -13f, 49f, -18f, 50f, -25f, 47f, -24f, 44f, -17f, 44f
            },
            // 5. Asia (Arabia, India, SE Asia, China, Siberia)
            {
                    41f, 29f, 42f, 41f, 46f, 40f, 50f, 47f, 55f, 60f, 66f, 68f, 72f, 82f,
                    75f, 105f, 72f, 130f, 69f, 162f, 65f, 178f, 60f, 164f, 54f, 140f, 43f, 132f,
                    38f, 127f, 35f, 129f, 39f, 122f, 31f, 122f, 22f, 114f, 20f, 106f, 10f, 109f,
                    12f, 103f, 2f, 104f, 10f, 99f, 16f, 97f, 22f, 91f, 21f, 87f, 14f, 80f,
                    8f, 77f, 19f, 72f, 24f, 67f, 26f, 57f, 29f, 48f, 23f, 59f, 13f, 44f,
                    28f, 35f, 31f, 35f, 37f, 36f, 36f, 27f
            },
            // 6. Japan
            {
                    31f, 130f, 35f, 136f, 38f, 141f, 44f, 145f, 44f, 141f, 39f, 139f, 34f, 131f
            },
            // 7. Indonesia / Borneo / Sumatra
            {
                    5f, 96f, -6f, 106f, -8f, 115f, -5f, 119f, 2f, 118f, 6f, 116f, 1f, 109f, -1f, 102f
            },
            // 8. Australia
            {
                    -12f, 131f, -12f, 136f, -16f, 136f, -12f, 142f, -18f, 146f, -26f, 153f,
                    -37f, 150f, -38f, 141f, -34f, 135f, -32f, 126f, -34f, 115f, -22f, 114f, -16f, 123f
            },
            // 9. New Zealand
            {
                    -35f, 173f, -41f, 175f, -46f, 168f, -43f, 170f, -38f, 174f
            },
            // 10. North America + Central America
            {
                    70f, -162f, 71f, -135f, 69f, -105f, 64f, -82f, 56f, -62f, 47f, -53f,
                    44f, -66f, 41f, -70f, 35f, -76f, 25f, -80f, 30f, -85f, 29f, -95f,
                    21f, -97f, 21f, -87f, 15f, -84f, 9f, -79f, 9f, -84f, 15f, -93f,
                    22f, -106f, 31f, -114f, 33f, -118f, 40f, -124f, 49f, -126f, 58f, -137f,
                    61f, -151f, 56f, -162f, 65f, -168f
            },
            // 11. Greenland
            {
                    60f, -44f, 66f, -37f, 76f, -19f, 82f, -25f, 81f, -56f, 72f, -55f, 65f, -52f
            },
            // 12. Iceland
            {
                    64f, -23f, 66f, -22f, 66f, -14f, 64f, -15f
            },
            // 13. South America
            {
                    11f, -75f, 10f, -62f, 5f, -52f, 0f, -50f, -6f, -35f, -15f, -39f,
                    -23f, -43f, -34f, -53f, -42f, -64f, -54f, -68f, -53f, -74f, -42f, -74f,
                    -28f, -71f, -18f, -71f, -5f, -81f, 4f, -78f
            }
    };

    /**
     * Real major world urban clusters {lat, lon, weight} that illuminate golden-amber
     * whenever they fall on the dark night side of the real solar terminator.
     */
    public static final float[][] NIGHT_LIGHTS = new float[][]{
            // Europe & Mediterranean
            {51.5f, -0.1f, 1.0f}, {48.9f, 2.3f, 1.0f}, {52.5f, 13.4f, 0.9f}, {40.4f, -3.7f, 0.9f},
            {41.9f, 12.5f, 0.9f}, {45.5f, 9.2f, 0.9f}, {52.4f, 4.9f, 0.9f}, {50.1f, 14.4f, 0.8f},
            {48.2f, 16.4f, 0.8f}, {52.2f, 21.0f, 0.8f}, {44.4f, 26.1f, 0.7f}, {42.7f, 23.3f, 0.8f},
            {42.5f, 27.5f, 0.8f}, {37.9f, 23.7f, 0.8f}, {41.0f, 29.0f, 1.0f}, {59.3f, 18.1f, 0.7f},
            {55.8f, 37.6f, 1.0f}, {59.9f, 30.3f, 0.8f}, {50.4f, 30.5f, 0.8f},
            // Middle East & Africa
            {30.0f, 31.2f, 1.0f}, {27.2f, 31.2f, 0.7f}, {32.1f, 34.8f, 0.9f}, {33.3f, 44.4f, 0.8f},
            {24.7f, 46.7f, 0.9f}, {25.2f, 55.3f, 1.0f}, {35.7f, 51.4f, 0.9f}, {6.5f, 3.4f, 0.9f},
            {-26.2f, 28.0f, 0.9f}, {-33.9f, 18.4f, 0.7f}, {33.6f, -7.6f, 0.8f}, {36.8f, 3.0f, 0.7f},
            // Asia & Oceania
            {28.6f, 77.2f, 1.0f}, {19.1f, 72.9f, 1.0f}, {13.0f, 77.6f, 0.9f}, {22.6f, 88.4f, 0.9f},
            {24.9f, 67.0f, 0.9f}, {31.5f, 74.3f, 0.9f}, {13.8f, 100.5f, 0.9f}, {1.3f, 103.8f, 1.0f},
            {-6.2f, 106.8f, 0.9f}, {14.6f, 121.0f, 0.9f}, {22.3f, 114.2f, 1.0f}, {31.2f, 121.5f, 1.0f},
            {39.9f, 116.4f, 1.0f}, {30.6f, 104.1f, 0.8f}, {37.6f, 127.0f, 1.0f}, {35.7f, 139.7f, 1.0f},
            {34.7f, 135.5f, 0.9f}, {-33.9f, 151.2f, 0.9f}, {-37.8f, 145.0f, 0.8f},
            // Americas
            {40.7f, -74.0f, 1.0f}, {42.4f, -71.1f, 0.9f}, {38.9f, -77.0f, 0.9f}, {41.9f, -87.6f, 1.0f},
            {43.7f, -79.4f, 0.9f}, {25.8f, -80.2f, 0.9f}, {29.8f, -95.4f, 0.9f}, {32.8f, -96.8f, 0.9f},
            {34.1f, -118.2f, 1.0f}, {37.8f, -122.4f, 0.9f}, {47.6f, -122.3f, 0.8f}, {19.4f, -99.1f, 1.0f},
            {-23.6f, -46.6f, 1.0f}, {-22.9f, -43.2f, 0.9f}, {-34.6f, -58.4f, 0.9f}, {4.7f, -74.1f, 0.8f}
    };

    private OrbitalEarthGeo() {}
}
