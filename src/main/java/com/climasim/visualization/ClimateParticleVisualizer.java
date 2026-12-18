package com.climasim.visualization;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.joml.Vector3f;

import com.climasim.core.Camera;
import com.climasim.core.ClimateModel;
import com.climasim.core.ClimatePrediction;
import com.climasim.data.DataManager;
import com.climasim.data.models.CO2Data;
import com.climasim.data.models.ClimateDataService;
import com.climasim.data.models.DeforestationData;
import com.climasim.data.models.ExtremeWeatherData;
import com.climasim.data.models.ExtremeWeatherData.DisasterEvent;
import com.climasim.data.models.OceanPHData;
import com.climasim.data.models.SeaLevelData;

/**
 * CLIMATE PARTICLE VISUALIZER — v2
 *
 * Design principles:
 *   - Every particle is anchored to a REAL geographic coordinate
 *   - Particle COUNT at a location encodes severity (more = worse)
 *   - Particle COLOR encodes type and intensity
 *   - Three view modes: GLOBAL, CONTINENTAL, LOCAL
 *   - All issue types: temperature, forest, sea level, disasters, CO2, ocean pH
 *   - Robust: works with any data, graceful fallback when data missing
 *   - Future years (>2024): uses ClimateModel extrapolation
 */
public class ClimateParticleVisualizer {

    // =========================================================================
    // VIEW MODES
    // =========================================================================
    public enum ViewMode {
        GLOBAL,       // All locations visible on globe
        CONTINENTAL,  // Filter by continent
        LOCAL         // Single location focused
    }

    public enum Continent {
        ALL, NORTH_AMERICA, SOUTH_AMERICA, EUROPE, AFRICA, ASIA, OCEANIA, POLAR
    }

    // =========================================================================
    // LOCATION REGISTRY — every known coordinate, used by all issue types
    // =========================================================================
    public static class GeoLocation {
        public final String name;
        public final float  lat;
        public final float  lon;
        public final Continent continent;

        public GeoLocation(String name, float lat, float lon, Continent continent) {
            this.name      = name;
            this.lat       = lat;
            this.lon       = lon;
            this.continent = continent;
        }
    }

    // All real station / city coordinates used across all issue types
    private static final GeoLocation[] ALL_LOCATIONS = {
        // Temperature stations (NASA POWER)
        new GeoLocation("Arctic North Pole",   75.0f,   0.0f,   Continent.POLAR),
        new GeoLocation("Arctic Alaska",       64.2f, -149.5f,  Continent.NORTH_AMERICA),
        new GeoLocation("Arctic Siberia",      66.5f,  120.0f,  Continent.ASIA),
        new GeoLocation("Antarctic Coast",    -66.0f,  110.0f,  Continent.POLAR),
        new GeoLocation("Antarctic South Pole",-80.0f,   0.0f,  Continent.POLAR),
        new GeoLocation("New York",            40.7f,  -74.0f,  Continent.NORTH_AMERICA),
        new GeoLocation("London",              51.5f,   -0.1f,  Continent.EUROPE),
        new GeoLocation("Beijing",             39.9f,  116.4f,  Continent.ASIA),
        new GeoLocation("Tokyo",               35.7f,  139.7f,  Continent.ASIA),
        new GeoLocation("Hawaii",              21.3f, -157.8f,  Continent.OCEANIA),
        new GeoLocation("Mid-Pacific",          0.0f, -160.0f,  Continent.OCEANIA),
        new GeoLocation("Indian Ocean",       -10.0f,   80.0f,  Continent.ASIA),
        new GeoLocation("Sydney",             -33.9f,  151.2f,  Continent.OCEANIA),
        new GeoLocation("Cape Town",          -33.9f,   18.4f,  Continent.AFRICA),
        new GeoLocation("Buenos Aires",       -34.6f,  -58.4f,  Continent.SOUTH_AMERICA),

        // Forest regions
        new GeoLocation("Amazon Rainforest",   -3.5f,  -62.2f,  Continent.SOUTH_AMERICA),
        new GeoLocation("Congo Basin",          -0.2f,   23.7f,  Continent.AFRICA),
        new GeoLocation("Borneo",               1.0f,  114.0f,  Continent.ASIA),
        new GeoLocation("Boreal Canada",       55.0f,  -95.0f,  Continent.NORTH_AMERICA),
        new GeoLocation("Russian Taiga",       60.0f,  100.0f,  Continent.ASIA),
        new GeoLocation("Sumatra",             -0.6f,  101.0f,  Continent.ASIA),
        new GeoLocation("Cerrado Brazil",     -15.0f,  -47.0f,  Continent.SOUTH_AMERICA),
        new GeoLocation("Mekong Delta",        10.0f,  106.0f,  Continent.ASIA),

        // Coastal cities (sea level)
        new GeoLocation("Miami",               25.8f,  -80.2f,  Continent.NORTH_AMERICA),
        new GeoLocation("Shanghai",            31.2f,  121.5f,  Continent.ASIA),
        new GeoLocation("Mumbai",              19.1f,   72.9f,  Continent.ASIA),
        new GeoLocation("Bangkok",             13.7f,  100.5f,  Continent.ASIA),
        new GeoLocation("Jakarta",             -6.2f,  106.8f,  Continent.ASIA),
        new GeoLocation("Venice",              45.4f,   12.3f,  Continent.EUROPE),
        new GeoLocation("Amsterdam",           52.4f,    4.9f,  Continent.EUROPE),
        new GeoLocation("Dhaka",               23.7f,   90.4f,  Continent.ASIA),
        new GeoLocation("Lagos",                6.5f,    3.4f,  Continent.AFRICA),
        new GeoLocation("New Orleans",         29.9f,  -90.1f,  Continent.NORTH_AMERICA),
        new GeoLocation("Maldives",             4.2f,   73.5f,  Continent.ASIA),
        new GeoLocation("Tuvalu",              -7.5f,  178.5f,  Continent.OCEANIA),

        // CO2 industrial centers
        new GeoLocation("US Midwest",          41.0f,  -87.0f,  Continent.NORTH_AMERICA),
        new GeoLocation("Ruhr Germany",        51.5f,    7.0f,  Continent.EUROPE),
        new GeoLocation("Yangtze Delta",       31.0f,  120.0f,  Continent.ASIA),
        new GeoLocation("Pearl River Delta",   22.5f,  114.0f,  Continent.ASIA),
        new GeoLocation("Osaka",               34.7f,  135.5f,  Continent.ASIA),
        new GeoLocation("Chennai",             13.1f,   80.3f,  Continent.ASIA),
        new GeoLocation("Sao Paulo",          -23.5f,  -46.6f,  Continent.SOUTH_AMERICA),
        new GeoLocation("Johannesburg",       -26.2f,   28.0f,  Continent.AFRICA),
    };

    // Build a name→location lookup
    private static final Map<String, GeoLocation> LOCATION_MAP = new HashMap<>();
    static {
        for (GeoLocation loc : ALL_LOCATIONS) LOCATION_MAP.put(loc.name, loc);
    }
    // =========================================================================
    // DATA PARTICLE
    // =========================================================================
    public static class DataParticle {
        public Vector3f position;
        public Vector3f basePosition; // NEW: Anchors them to their city
        public Vector3f velocity;     // NEW: Gives them movement
        public Vector3f color;
        public float    size;
        public String   location;
        public String   dataType;
        public String   value;
        public String   description;
        public float    lat, lon;
        public Continent continent;
        public float    severity; 
        // Formation animation — null target = not part of any formation,
        // renders at basePosition exactly as it always has.
        public Vector3f formationTarget = null;
        public float    formationBlend  = 0f;
        
        public DataParticle(Vector3f position, Vector3f color, float size) {
            this.position = new Vector3f(position);
            this.basePosition = new Vector3f(position);
            this.color    = color;
            this.size     = size;
            this.velocity = new Vector3f();
            
            // Give them a random starting drift
            this.velocity = new Vector3f(
                (float)(Math.random() - 0.5) * 0.05f,
                (float)(Math.random() - 0.5) * 0.05f,
                (float)(Math.random() - 0.5) * 0.05f
            );
        }
    }

    // =========================================================================
    // LOCATION CLUSTER — groups particles at one coordinate
    // =========================================================================
    public static class LocationCluster {
        public final GeoLocation location;
        public final String      issueType;
        public final double      value;        // raw data value
        public final float       severity;     // 0-1 normalized
        public final String      displayValue; // formatted string
        public final String      description;
        public final int         particleCount; // encodes severity

        public LocationCluster(GeoLocation loc, String issueType,
                               double value, float severity,
                               String displayValue, String description) {
            this.location     = loc;
            this.issueType    = issueType;
            this.value        = value;
            this.severity     = severity;
            this.displayValue = displayValue;
            this.description  = description;
            // 3 particles minimum, up to 20 at max severity
            this.particleCount = standardCount(severity);
        }
    }

    // =========================================================================
    // FIELDS
    // =========================================================================
    private final DataManager dataManager;
    private final Random      rng = new Random(42);

    // Active particles by layer
    private final List<DataParticle> temperatureParticles = new ArrayList<>();
    private final List<DataParticle> forestParticles      = new ArrayList<>();
    private final List<DataParticle> seaLevelParticles    = new ArrayList<>();
    private final List<DataParticle> disasterParticles    = new ArrayList<>();
    private final List<DataParticle> co2Particles         = new ArrayList<>();
    private final List<DataParticle> oceanPHParticles     = new ArrayList<>();

    // Layer toggles
    private boolean showTemperature = false;
    private boolean showForest      = false;
    private boolean showSeaLevel    = false;
    private boolean showDisasters   = false;
    private boolean showCO2         = false;
    private boolean showOceanPH     = false;

    // View mode
    private ViewMode  viewMode          = ViewMode.GLOBAL;
    private Continent activeContinent   = Continent.ALL;
    private String    activeLocation    = null; // name of focused location in LOCAL mode

    // Clusters for UI display
    private final List<LocationCluster> activeClusters = new ArrayList<>();

    // Selection / hover
    private DataParticle selectedParticle = null;
    private DataParticle hoveredParticle  = null;

    private int     currentYear     = 2024;
    private org.joml.Matrix4f globeModelMatrix = new org.joml.Matrix4f();
    private final List<DataParticle> emissionsParticles = new ArrayList<>();
    private boolean showEmissions = false;

    // ── Formation animation (fly-to-front, arrange-into-shape) ────────────────
    public enum FormationShape { CIRCLE, SQUARE, TRIANGLE }
    private boolean        formationActive        = false;
    private FormationShape currentFormationShape  = null;
    private final Random   formationRng           = new Random();
    private static final int   MAX_FORMATION_PARTICLES = 70;
    private static final float FORMATION_SPEED         = 1.4f; // blend/sec, ~0.7s transition
    // =========================================================================
    // CONSTRUCTOR
    // =========================================================================
    public ClimateParticleVisualizer() {
        this.dataManager = DataManager.getInstance();
    }

    // =========================================================================
    // YEAR UPDATE — main entry point
    // =========================================================================
    public void updateForYear(int year) {
        this.currentYear = year;
        ClimateDataService svc = dataManager.getClimateService();

        // Capture what was selected BEFORE regenerating, so we can find its
        // replacement afterward — the old object is about to be discarded.
        String selectedLocationName = selectedParticle != null ? selectedParticle.location : null;
        String selectedDataType     = selectedParticle != null ? selectedParticle.dataType : null;

        if (showTemperature) generateTemperatureParticles(year, svc);
        if (showForest)      generateForestParticles(year, svc);
        if (showSeaLevel)    generateSeaLevelParticles(year, svc);
        if (showDisasters)   generateDisasterParticles(year, svc);
        if (showCO2)         generateCO2Particles(year, svc);
        if (showOceanPH)     generateOceanPHParticles(year, svc);
        if (showEmissions)   generateEmissionsParticles(year);
        reformActiveParticlesForNewYear();

        // Re-point the selection at this year's freshly generated particle for
        // the same location, so Location Insight tracks the timeline instead of
        // freezing on the object that existed when the user clicked.
        if (selectedLocationName != null) {
            DataParticle refreshed = getAllActiveParticlesUnfiltered().stream()
                .filter(p -> selectedLocationName.equals(p.location)
                        && (selectedDataType == null || selectedDataType.equals(p.dataType)))
                .findFirst()
                .orElse(null);
            selectedParticle = refreshed; // null if this location's layer got turned off — panel correctly goes empty
        }
    }
    

    // =========================================================================
    // TEMPERATURE PARTICLES
    // =========================================================================
    // ClimateParticleVisualizer.java — generateTemperatureParticles(), FULL REPLACEMENT

    private void generateTemperatureParticles(int year, ClimateDataService svc) {
        temperatureParticles.clear();

        // Global anomaly — real data or ML/extrapolation
        double globalAnomaly;
        if (year <= 2024 && svc != null) {
            Double a = svc.getGlobalAnomalyForYear(year);
            globalAnomaly = a != null ? a : extrapolateTempAnomaly(year);
        } else {
            ClimatePrediction p = ClimateModel.getInstance().getCurrentPrediction();
            globalAnomaly = p != null ? p.getTemperatureAnomaly()
                                    : extrapolateTempAnomaly(year);
        }

        // Temperature station locations (first 15 in ALL_LOCATIONS)
        String[] tempLocations = {
            "Arctic North Pole","Arctic Alaska","Arctic Siberia",
            "Antarctic Coast","Antarctic South Pole",
            "New York","London","Beijing","Tokyo","Hawaii",
            "Mid-Pacific","Indian Ocean","Sydney","Cape Town","Buenos Aires"
        };

        for (String locName : tempLocations) {
            GeoLocation loc = LOCATION_MAP.get(locName);
            if (loc == null) continue;

            double regionalAnomaly;
            // Real per-station data from DataManager (NASA POWER regional files) —
            // used directly for historical years instead of a guessed amplification factor.
            Double realNow = (year <= 2024)
                ? DataManager.getInstance().getRegionalTemperature(locName, year) : null;
            Double realBaseline = (year <= 2024)
                ? DataManager.getInstance().getRegionalTemperature(locName, 1980) : null;

            if (realNow != null && realBaseline != null) {
                regionalAnomaly = realNow - realBaseline;
            } else {
                // Future years, or a gap in this station's series: fall back to the
                // global-anomaly + amplification-factor approximation.
                double amp = 1.0;
                if (locName.contains("Arctic"))       amp = 2.5;
                else if (locName.contains("Antarctic")) amp = 1.8;
                else if (locName.contains("Pacific") || locName.contains("Ocean")) amp = 0.7;
                regionalAnomaly = globalAnomaly * amp;
            }

            // FIX: this is the part that went missing — actually build and add the
            // particles using regionalAnomaly, instead of computing it and discarding it.
            float severity = normalizeTempAnomaly(regionalAnomaly);
            int   count    = standardCount(severity);
            Vector3f baseColor = ClimateColorScale.temperatureToRGB((float) regionalAnomaly);


            for (int i = 0; i < count; i++) {
                float jLat = loc.lat + (rng.nextFloat() - 0.5f) * 2.0f;
                float jLon = loc.lon + (rng.nextFloat() - 0.5f) * 2.0f;
                Vector3f pos = latLonToCartesian(jLat, jLon, 1.202f);

                DataParticle p = new DataParticle(pos, new Vector3f(baseColor), standardSize(severity));
                p.location    = locName;
                p.dataType    = "Temperature Anomaly";
                p.value       = String.format("%+.2f C", regionalAnomaly);
                p.lat         = jLat;
                p.lon         = jLon;
                p.continent   = loc.continent;
                p.severity    = severity;
                p.description = buildTempDescription(locName, year, regionalAnomaly, globalAnomaly);
                temperatureParticles.add(p);
            }
        }

        System.out.println("generateTemperatureParticles: " + temperatureParticles.size()
            + " particles across " + tempLocations.length + " stations for year " + year);
    }

    // =========================================================================
    // FOREST PARTICLES
    // =========================================================================
    private void generateForestParticles(int year, ClimateDataService svc) {
        forestParticles.clear();

        double lossPercent;
        double currentArea;
        if (year <= 2025 && svc != null) {
            DeforestationData def = svc.getDeforestationData();
            if (def != null) {
                currentArea = def.getForestArea(Math.min(year, 2025));
                lossPercent = def.getForestLossPercent(Math.min(year, 2025), 1990);
            } else {
                currentArea = 4140;
                lossPercent = 4.7 + (year - 2024) * 0.1;
            }
        } else {
            ClimatePrediction p = ClimateModel.getInstance().getCurrentPrediction();
            currentArea = p != null ? p.getForestCover() : 4000;
            lossPercent = (4343 - currentArea) / 4343.0 * 100;
        }

        String[] forestLocations = {
            "Amazon Rainforest","Congo Basin","Borneo","Boreal Canada",
            "Russian Taiga","Sumatra","Cerrado Brazil","Mekong Delta"
        };

        for (String locName : forestLocations) {
            GeoLocation loc = LOCATION_MAP.get(locName);
            if (loc == null) continue;

            // Per-region loss estimate (Amazon worst, Taiga best)
            double regionLoss = lossPercent * getForestRegionMultiplier(locName);
            float  severity   = (float) Math.min(1.0, regionLoss / 30.0);
            int    count      = standardCount(severity);

            for (int i = 0; i < count; i++) {
                float jLat = loc.lat + (rng.nextFloat() - 0.5f) * 3.0f;
                float jLon = loc.lon + (rng.nextFloat() - 0.5f) * 3.0f;
                Vector3f pos   = latLonToCartesian(jLat, jLon, 1.202f);
                Vector3f color = forestLossToColor((float) regionLoss);

                DataParticle p = new DataParticle(pos, color, standardSize(severity));
                p.location    = locName;
                p.dataType    = "Deforestation";
                p.value       = String.format("%.1f%% loss since 1990", regionLoss);
                p.lat         = jLat;
                p.lon         = jLon;
                p.continent   = loc.continent;
                p.severity    = severity;
                p.description = buildForestDescription(locName, year,
                    currentArea, lossPercent, regionLoss);
                forestParticles.add(p);
            }
        }
    }

    // =========================================================================
    // SEA LEVEL PARTICLES
    // =========================================================================
    private void generateSeaLevelParticles(int year, ClimateDataService svc) {
        seaLevelParticles.clear();

        double riseMM;
        if (year <= 2025 && svc != null) {
            SeaLevelData sl = svc.getSeaLevelData();
            riseMM = sl != null ? sl.getSeaLevelChange(year) : extrapolateSeaLevel(year);
        } else {
            ClimatePrediction p = ClimateModel.getInstance().getCurrentPrediction();
            riseMM = p != null ? p.getSeaLevelRise() : extrapolateSeaLevel(year);
        }
        if (riseMM < 0) riseMM = 0;

        String[] coastalLocations = {
            "New York","Miami","London","Shanghai","Mumbai",
            "Bangkok","Jakarta","Venice","Amsterdam","Dhaka",
            "Lagos","New Orleans","Maldives","Tuvalu","Sydney"
        };

        for (String locName : coastalLocations) {
            GeoLocation loc = LOCATION_MAP.get(locName);
            if (loc == null) continue;

            // Vulnerability multiplier — low-lying cities most at risk
            double vulnMult = getCoastalVulnerability(locName);
            double localRise = riseMM * vulnMult;
            float  severity  = (float) Math.min(1.0, localRise / 200.0);
            int    count     = standardCount(severity);

            Vector3f color = ClimateColorScale.seaLevelToRGB((float) localRise);

            for (int i = 0; i < count; i++) {
                float jLat = loc.lat + (rng.nextFloat() - 0.5f) * 1.5f;
                float jLon = loc.lon + (rng.nextFloat() - 0.5f) * 1.5f;
                Vector3f pos = latLonToCartesian(jLat, jLon, 1.202f);

                DataParticle p = new DataParticle(pos, new Vector3f(color), standardSize(severity));
                p.location    = locName;
                p.dataType    = "Sea Level Rise";
                p.value       = String.format("+%.1f mm", riseMM);
                p.lat         = jLat;
                p.lon         = jLon;
                p.continent   = loc.continent;
                p.severity    = severity;
                p.description = buildSeaLevelDescription(locName, year, riseMM, localRise);
                seaLevelParticles.add(p);
            }
        }
    }

    // =========================================================================
    // DISASTER PARTICLES — exact EM-DAT coordinates
    // =========================================================================
    private void generateDisasterParticles(int year, ClimateDataService svc) {
        disasterParticles.clear();

        if (svc == null) return;
        ExtremeWeatherData ewd = svc.getExtremeWeatherData();
        if (ewd == null) return;

        // Use exact disaster event coordinates for years with data (≤2024)
        if (year <= 2024) {
            List<DisasterEvent> events = ewd.getEventsForYear(year);
            int totalEvents            = ewd.getDisasterCount(year);
            float severity             = normalizeDiseasterCount(totalEvents);

            for (DisasterEvent evt : events) {
                // Each event is one particle at its exact location
                Vector3f pos   = latLonToCartesian(evt.lat, evt.lon, 1.202f);
                Vector3f color = ClimateColorScale.disasterTypeToRGB(evt.type);

                DataParticle p = new DataParticle(pos, color, standardSize(severity));
                p.location    = evt.country + (evt.location.isEmpty() ? "" : " / " + truncateLocation(evt.location));
                p.dataType    = "Extreme Weather: " + evt.type;
                p.value       = totalEvents + " events in " + year;
                p.lat         = evt.lat;
                p.lon         = evt.lon;
                p.continent   = latLonToContinent(evt.lat, evt.lon);
                p.severity    = severity;
                p.description = buildDisasterDescription(evt, year, totalEvents);
                disasterParticles.add(p);
            }
        } else {
            // Future years — use average recent count + known hotspot locations
            int baseCount   = ewd.getDisasterCount(2024);
            ClimatePrediction forecast = ClimateModel.getInstance().getCurrentPrediction();
            int projected = forecast != null && forecast.getExtremeWeatherEvents() > 0
                ? forecast.getExtremeWeatherEvents()
                : (int)(baseCount * (1.0 + (year - 2024) * 0.015));
            float severity  = normalizeDiseasterCount(projected);

            // Known disaster hotspots
            String[][] hotspots = {
                {"Hurricane Alley",    "25",  "-70"},
                {"Tornado Alley",      "35", "-100"},
                {"Typhoon Belt",       "15",  "130"},
                {"Monsoon India",      "20",   "85"},
                {"Sahel Africa",       "15",   "15"},
                {"Mediterranean",      "38",   "15"},
                {"Bangladesh",         "23",   "90"},
                {"Philippines",        "12",  "122"},
                {"California",         "37", "-120"},
                {"SE Australia",      "-35",  "149"},
            };

            for (String[] hs : hotspots) {
                float lat = Float.parseFloat(hs[1]);
                float lon = Float.parseFloat(hs[2]);
                int   cnt = standardCount(severity);

                for (int i = 0; i < cnt; i++) {
                    float jLat = lat + (rng.nextFloat() - 0.5f) * 4f;
                    float jLon = lon + (rng.nextFloat() - 0.5f) * 4f;
                    Vector3f pos   = latLonToCartesian(jLat, jLon, 1.202f);
                    Vector3f color = new Vector3f(1.0f, 0.35f + severity * 0.3f, 0.0f);

                    DataParticle p = new DataParticle(pos, color, standardSize(severity));
                    p.location    = hs[0];
                    p.dataType    = "Extreme Weather (projected)";
                    p.value       = projected + " events/year (projected)";
                    p.lat         = jLat;
                    p.lon         = jLon;
                    p.continent   = latLonToContinent(lat, lon);
                    p.severity    = severity;
                    p.description = String.format(
                        "%s (%d)\n\nProjected disasters: ~%d/year\n" +
                        "Climate change intensifies frequency and severity.\n\n" +
                        "Based on EM-DAT trends extrapolated from 2024.", hs[0], year, projected);
                    disasterParticles.add(p);
                }
            }
        }
    }
    // NEW helper — add anywhere in the class, e.g. near the other description builders
    /** EM-DAT "Location" fields can list dozens of admin units separated by commas
     * (e.g. "KARS,KARAKURT,KAGIZMAN,DIGOR"), which overflows ThreeViewPanel's fixed
     * layout columns. Keep just the first named place. */
    private static String truncateLocation(String raw) {
        if (raw == null) return "";
        String[] parts = raw.split(",");
        String first = parts[0].trim();
        if (first.length() > 40) first = first.substring(0, 37) + "...";
        return parts.length > 1 ? first + " (+" + (parts.length - 1) + " more)" : first;
    }

    // =========================================================================
    // CO2 PARTICLES
    // =========================================================================
    private void generateCO2Particles(int year, ClimateDataService svc) {
        co2Particles.clear();

        double co2Level;
        if (year <= 2025 && svc != null) {
            CO2Data co2 = svc.getCO2Data();
            co2Level = co2 != null ? co2.getCO2Level(year) : extrapolateCO2(year);
        } else {
            ClimatePrediction p = ClimateModel.getInstance().getCurrentPrediction();
            co2Level = p != null ? p.getCo2Level() : extrapolateCO2(year);
        }

        String[] co2Locations = {
            "US Midwest","Ruhr Germany","Yangtze Delta","Pearl River Delta",
            "Osaka","Chennai","Sao Paulo","Johannesburg",
            "New York","London","Beijing","Tokyo"
        };

        float severity = (float) Math.min(1.0, (co2Level - 315.0) / 200.0);

        for (String locName : co2Locations) {
            GeoLocation loc = LOCATION_MAP.get(locName);
            if (loc == null) continue;

            double localEmissions = co2Level * getCO2RegionMultiplier(locName);
            int    count          = standardCount(severity);
            Vector3f color = ClimateColorScale.co2ToRGB((float) co2Level);


            for (int i = 0; i < count; i++) {
                float jLat = loc.lat + (rng.nextFloat() - 0.5f) * 1.5f;
                float jLon = loc.lon + (rng.nextFloat() - 0.5f) * 1.5f;
                Vector3f pos = latLonToCartesian(jLat, jLon, 1.202f);

                DataParticle p = new DataParticle(pos, new Vector3f(color), standardSize(severity));
                p.location    = locName;
                p.dataType    = "CO2 Emissions";
                p.value       = String.format("%.1f ppm", co2Level);
                p.lat         = jLat;
                p.lon         = jLon;
                p.continent   = loc.continent;
                p.severity    = severity;
                p.description = buildCO2Description(locName, year, co2Level);
                co2Particles.add(p);
            }
        }
    }

    // =========================================================================
    // OCEAN pH PARTICLES
    // =========================================================================
    private void generateOceanPHParticles(int year, ClimateDataService svc) {
        oceanPHParticles.clear();

        double pH;
        if (year <= 2025 && svc != null) {
            Double observedPH = DataManager.getInstance().getOceanPHForYear(year);
            OceanPHData phData = svc.getOceanPHData();
            pH = observedPH != null ? observedPH
                : phData != null ? phData.getPH(year) : 8.1 - (year - 1980) * 0.001;
        } else {
            ClimatePrediction forecast = ClimateModel.getInstance().getCurrentPrediction();
            pH = forecast != null && Double.isFinite(forecast.getOceanPH())
                ? forecast.getOceanPH() : 8.1 - (year - 1980) * 0.001;
        }

        // Ocean measurement stations
        float[][] oceanStations = {
            { 0.0f,  -160.0f}, // Pacific equatorial
            {-10.0f,   80.0f}, // Indian Ocean
            { 60.0f,  -40.0f}, // North Atlantic
            {-50.0f,  -30.0f}, // South Atlantic
            { 70.0f,   10.0f}, // Arctic Ocean
            {-60.0f,  170.0f}, // Southern Ocean
            { 20.0f,  140.0f}, // Western Pacific
            {-15.0f,  -90.0f}, // Eastern Pacific
        };
        String[] oceanNames = {
            "Central Pacific","Indian Ocean","North Atlantic",
            "South Atlantic","Arctic Ocean","Southern Ocean",
            "Western Pacific","Eastern Pacific"
        };

        float severity = (float) Math.min(1.0, (8.18 - pH) / 0.15);
        int   count    = standardCount(severity);

        for (int s = 0; s < oceanStations.length; s++) {
            GeoLocation fakeLoc = new GeoLocation(
                oceanNames[s], oceanStations[s][0], oceanStations[s][1],
                Continent.OCEANIA);

            Vector3f color = ClimateColorScale.oceanPHToRGB((float) pH);

            for (int i = 0; i < count; i++) {
                float jLat = oceanStations[s][0] + (rng.nextFloat() - 0.5f) * 10f;
                float jLon = oceanStations[s][1] + (rng.nextFloat() - 0.5f) * 10f;
                Vector3f pos = latLonToCartesian(jLat, jLon, 1.202f);

                DataParticle p = new DataParticle(pos, new Vector3f(color), standardSize(severity));
                p.location    = oceanNames[s];
                p.dataType    = "Ocean Acidification";
                p.value       = String.format("pH %.3f", pH);
                p.lat         = jLat;
                p.lon         = jLon;
                p.continent   = latLonToContinent(oceanStations[s][0], oceanStations[s][1]);
                p.severity    = severity;
                p.description = String.format(
                    "%s (%d)\n\nOcean pH: %.3f\nPre-industrial: 8.18\n" +
                    "Decline: %.3f (%.1f%% more acidic)\n\n" +
                    "Threatens coral reefs, shellfish, marine food chains.\n\n" +
                    "Source: NOAA Ocean Acidification Program",
                    oceanNames[s], year, pH, 8.18 - pH, (8.18 - pH) / 8.18 * 100);
                oceanPHParticles.add(p);
            }
        }
    }

    public List<LocationCluster> getClustersForActiveLayer() {
        // Returns one cluster per unique location across all active layers
        Map<String, LocationCluster> clusterMap = new HashMap<>();

        for (DataParticle p : getActiveParticles()) {
            if (!clusterMap.containsKey(p.location)) {
                GeoLocation loc = LOCATION_MAP.get(p.location);
                if (loc == null) {
                    loc = new GeoLocation(p.location, p.lat, p.lon,
                        latLonToContinent(p.lat, p.lon));
                }
                clusterMap.put(p.location, new LocationCluster(
                    loc, p.dataType, 0, p.severity, p.value, p.description));
            }
        }
        return new ArrayList<>(clusterMap.values());
    }

    // =========================================================================
    // VIEW MODE FILTERING
    // =========================================================================
    public List<DataParticle> getActiveParticles() {
        List<DataParticle> all = new ArrayList<>();
        if (showTemperature) all.addAll(temperatureParticles);
        if (showForest)      all.addAll(forestParticles);
        if (showSeaLevel)    all.addAll(seaLevelParticles);
        if (showDisasters)   all.addAll(disasterParticles);
        if (showCO2)         all.addAll(co2Particles);
        if (showOceanPH)     all.addAll(oceanPHParticles);
        if (showEmissions) all.addAll(emissionsParticles);
        // Apply view mode filter
        if (viewMode == ViewMode.CONTINENTAL && activeContinent != Continent.ALL) {
            all.removeIf(p -> p.continent != activeContinent);
        } else if (viewMode == ViewMode.LOCAL && activeLocation != null) {
            all.removeIf(p -> !p.location.equals(activeLocation));
        }

        return all;
    }
    // ClimateParticleVisualizer.java — add alongside getActiveParticles()
    public List<DataParticle> getAllActiveParticlesUnfiltered() {
        List<DataParticle> all = new ArrayList<>();
        if (showTemperature) all.addAll(temperatureParticles);
        if (showForest)      all.addAll(forestParticles);
        if (showSeaLevel)    all.addAll(seaLevelParticles);
        if (showDisasters)   all.addAll(disasterParticles);
        if (showCO2)         all.addAll(co2Particles);
        if (showOceanPH)     all.addAll(oceanPHParticles);
        if (showEmissions)   all.addAll(emissionsParticles);
        return all;   // NOTE: no viewMode/activeLocation filtering here
    }
    // Add to ClimateParticleVisualizer.java
    public static float[] getAnchorLatLon(String locationName) {
        GeoLocation loc = LOCATION_MAP.get(locationName);
        return loc == null ? null : new float[]{ loc.lat, loc.lon };
    }
    public void debugPrintTrackedLocation(String trackedName, org.joml.Matrix4f globeModel, float rotationY) {
        List<DataParticle> combined = new ArrayList<>();
        combined.addAll(temperatureParticles);
        combined.addAll(forestParticles);
        combined.addAll(seaLevelParticles);
        combined.addAll(disasterParticles);
        combined.addAll(co2Particles);
        combined.addAll(oceanPHParticles);
        combined.addAll(emissionsParticles);

        for (DataParticle p : combined) {
            if (trackedName.equals(p.location)) {
                org.joml.Vector4f world4 = globeModel.transform(
                    new org.joml.Vector4f(p.basePosition.x, p.basePosition.y, p.basePosition.z, 1f));
                System.out.printf("[PARTICLE-PROBE] %s lat=%.3f lon=%.3f base=(%.4f,%.4f,%.4f) world=(%.4f,%.4f,%.4f) rotY=%.4f%n",
                    trackedName, p.lat, p.lon, p.basePosition.x, p.basePosition.y, p.basePosition.z,
                    world4.x, world4.y, world4.z, rotationY);
                return;
            }
        }
    }

    public List<String> getActiveLocationNames() {
        List<DataParticle> all = getActiveParticles();
        List<String> names = new ArrayList<>();
        for (DataParticle p : all) {
            if (!names.contains(p.location)) names.add(p.location);
        }
        return names;
    }

    /** Returns location names filtered by continent */
    public List<String> getLocationNamesForContinent(Continent c) {
        List<DataParticle> all = getActiveParticles();
        List<String> names = new ArrayList<>();
        for (DataParticle p : all) {
            if ((c == Continent.ALL || p.continent == c) && !names.contains(p.location))
                names.add(p.location);
        }
        return names;
    }

    // =========================================================================
    // HOVER / SELECTION
    // =========================================================================
    public void setGlobeModelMatrix(org.joml.Matrix4f matrix) {
        globeModelMatrix.set(matrix);
    }

    public DataParticle checkHover(Vector3f cameraPos, Vector3f rayDir) {
        org.joml.Vector4f centerWorld = globeModelMatrix.transform(
            new org.joml.Vector4f(0, 0, 0, 1));
        Vector3f globeCenter = new Vector3f(centerWorld.x, centerWorld.y, centerWorld.z);
        float globeRadius = 1.2f;

        Vector3f oc = new Vector3f(cameraPos).sub(globeCenter);
        float a  = rayDir.dot(rayDir);
        float b  = 2.0f * oc.dot(rayDir);
        float c  = oc.dot(oc) - globeRadius * globeRadius;
        float disc = b * b - 4 * a * c;
        if (disc < 0) { hoveredParticle = null; return null; }

        float t = (-b - (float) Math.sqrt(disc)) / (2.0f * a);
        if (t < 0) t = (-b + (float) Math.sqrt(disc)) / (2.0f * a);
        if (t < 0) { hoveredParticle = null; return null; }

        Vector3f hitWorld = new Vector3f(rayDir).mul(t).add(cameraPos);
        org.joml.Matrix4f inv = new org.joml.Matrix4f(globeModelMatrix).invert();
        org.joml.Vector4f hitLocal4 = inv.transform(
            new org.joml.Vector4f(hitWorld.x, hitWorld.y, hitWorld.z, 1f));
        Vector3f hitLocal = new Vector3f(hitLocal4.x, hitLocal4.y, hitLocal4.z);

        float hitLen = hitLocal.length();
        float hitLat = (float) Math.toDegrees(Math.asin(hitLocal.y / hitLen));
        float hitLon = (float) Math.toDegrees(Math.atan2(hitLocal.z, hitLocal.x)) - 180.0f;
        if (hitLon > 180f)  hitLon -= 360f;
        if (hitLon < -180f) hitLon += 360f;

        DataParticle closest     = null;
        float        closestDist = Float.MAX_VALUE;
        float        threshold   = viewMode == ViewMode.LOCAL ? 2.0f : 5.0f;

        for (DataParticle p : getAllActiveParticlesUnfiltered()) {
            // fix — scale longitude delta by cos(latitude) before combining
            float dLat = p.lat - hitLat;
            float dLon = p.lon - hitLon;
            if (dLon > 180) dLon -= 360;
            if (dLon < -180) dLon += 360;
            dLon *= (float) Math.cos(Math.toRadians(hitLat));
            float dist = (float) Math.sqrt(dLat * dLat + dLon * dLon);
            if (dist < threshold && dist < closestDist) {
                closestDist = dist;
                closest     = p;
            }
        }

        hoveredParticle = closest;
        return closest;
    }

    public void selectParticle(DataParticle p) { this.selectedParticle = p; }
    public void clearSelection()               { this.selectedParticle = null; }

    // =========================================================================
    // COLOR FUNCTIONS
    // =========================================================================
    private Vector3f tempAnomalyToColor(float anomaly) {
        if (anomaly < -0.3f) return new Vector3f(0.4f, 0.7f, 1.0f);
        if (anomaly < 0.0f)  { float t = (anomaly + 0.3f) / 0.3f; return new Vector3f(0.4f + t*0.6f, 0.7f + t*0.3f, 1.0f); }
        if (anomaly < 1.0f)  { return new Vector3f(1.0f, 1.0f, 1.0f - anomaly * 0.4f); }
        if (anomaly < 2.0f)  { float t = anomaly - 1.0f; return new Vector3f(1.0f, 1.0f - t*0.5f, 0.6f - t*0.5f); }
        float t = Math.min(1.0f, (anomaly - 2.0f) / 1.5f);
        return new Vector3f(1.0f, 0.5f - t*0.4f, 0.1f);
    }

    private Vector3f forestLossToColor(float lossPercent) {
        float t = Math.min(1.0f, lossPercent / 30.0f);
        return new Vector3f(0.1f + t * 0.9f, 0.9f - t * 0.8f, 0.05f);
    }

    private Vector3f seaLevelToColor(float riseMM) {
        float t = Math.min(1.0f, riseMM / 200.0f);
        return new Vector3f(0.0f, 0.4f + t * 0.2f, 0.8f + t * 0.2f);
    }

    private Vector3f disasterTypeToColor(String type) {
        if (type == null) return new Vector3f(1.0f, 0.5f, 0.0f);
        String lower = type.toLowerCase();
        if (lower.contains("flood"))
            return new Vector3f(0.0f, 0.6f, 1.0f);       // bright blue
        if (lower.contains("drought"))
            return new Vector3f(1.0f, 0.85f, 0.0f);      // bright yellow
        if (lower.contains("storm") || lower.contains("tropical") || lower.contains("cyclone"))
            return new Vector3f(0.8f, 0.0f, 1.0f);       // vivid purple
        if (lower.contains("wildfire") || lower.contains("fire"))
            return new Vector3f(1.0f, 0.1f, 0.0f);       // bright red
        if (lower.contains("earthquake") || lower.contains("ground"))
            return new Vector3f(1.0f, 0.55f, 0.0f);      // bright orange
        if (lower.contains("epidemic") || lower.contains("biological"))
            return new Vector3f(0.0f, 1.0f, 0.35f);      // bright green
        if (lower.contains("volcanic"))
            return new Vector3f(1.0f, 0.25f, 0.0f);      // lava red
        if (lower.contains("landslide") || lower.contains("avalanche"))
            return new Vector3f(0.85f, 0.6f, 0.05f);     // gold-brown
        return new Vector3f(1.0f, 0.5f, 0.0f);
    }

    private Vector3f co2LevelToColor(float ppm) {
        float t = Math.min(1.0f, (ppm - 315f) / 200f);
        return new Vector3f(0.7f + t * 0.3f, 0.6f - t * 0.4f, 0.1f);
    }

    private Vector3f phToColor(float pH) {
        // Blue (healthy 8.18) → red (acidic <7.9)
        float t = Math.min(1.0f, Math.max(0f, (8.18f - pH) / 0.3f));
        return new Vector3f(t, 0.3f - t * 0.2f, 1.0f - t);
    }

    // =========================================================================
    // NORMALIZATION HELPERS
    // =========================================================================
    private float normalizeTempAnomaly(double anomaly) {
        return (float) Math.min(1.0, Math.max(0.0, (anomaly + 0.5) / 4.5));
    }

    private float normalizeDiseasterCount(int count) {
        return (float) Math.min(1.0, count / 600.0);
    }

    // =========================================================================
    // REGION MULTIPLIERS
    // =========================================================================
    private double getForestRegionMultiplier(String name) {
        if (name.contains("Amazon"))   return 1.8;
        if (name.contains("Borneo"))   return 2.0;
        if (name.contains("Sumatra"))  return 2.1;
        if (name.contains("Congo"))    return 1.4;
        if (name.contains("Cerrado"))  return 1.6;
        if (name.contains("Mekong"))   return 1.9;
        return 0.8;
    }

    private double getCoastalVulnerability(String name) {
        if (name.contains("Maldives") || name.contains("Tuvalu")) return 2.5;
        if (name.contains("Jakarta")  || name.contains("Dhaka"))  return 2.0;
        if (name.contains("Bangkok")  || name.contains("Venice")) return 1.8;
        if (name.contains("New Orleans")) return 1.7;
        return 1.0;
    }

    private double getCO2RegionMultiplier(String name) {
        if (name.contains("Yangtze") || name.contains("Pearl")) return 1.4;
        if (name.contains("Ruhr"))                               return 1.2;
        if (name.contains("US Midwest"))                         return 1.3;
        return 1.0;
    }

    // =========================================================================
    // EXTRAPOLATION (future years)
    // =========================================================================
    private double extrapolateTempAnomaly(int year) { return 1.1 + (year - 2024) * 0.025; }
    private double extrapolateSeaLevel(int year)    { return 101.0 + (year - 2024) * 3.7
        + 0.05 * (year - 2024) * (year - 2024); }
    private double extrapolateCO2(int year)         { return 422.0 + (year - 2024) * 2.5; }

    // =========================================================================
    // DESCRIPTION BUILDERS
    // =========================================================================
    private String buildTempDescription(String loc, int year,
            double regional, double global) {
        String trend = regional > 0 ? "WARMING" : "COOLING";
        return String.format(
            "%s (%d)\n\nRegional anomaly: %+.2f C\nGlobal anomaly: %+.2f C\n\n" +
            "Trend: %s\nArctic amplification affects polar regions 2-3x more.\n\n" +
            "Source: NASA POWER regional temperature database",
            loc, year, regional, global, trend);
    }

    private String buildForestDescription(String loc, int year,
            double currentArea, double globalLoss, double regionLoss) {
        String status = regionLoss > 25 ? "CRITICAL" : regionLoss > 15 ? "SEVERE" : "ELEVATED";
        return String.format(
            "%s (%d)\n\nStatus: %s\nRegional loss est: %.1f%%\n" +
            "Global forest area: %.0f M ha\nGlobal loss since 1990: %.1f%%\n\n" +
            "Deforestation drives biodiversity loss, carbon release,\n" +
            "and disrupts water cycles.\n\nSource: FAO Global Forest Assessment",
            loc, year, status, regionLoss, currentArea, globalLoss);
    }

    private String buildSeaLevelDescription(String loc, int year,
            double globalRise, double localRise) {
        String risk = localRise > 150 ? "EXTREME" : localRise > 80 ? "HIGH" : "MODERATE";
        float annualRate = year > 1993 ? (float)(globalRise / (year - 1993)) : 0f;
        return String.format(
            "%s (%d)\n\nRisk level: %s\nGlobal rise: +%.1f mm since 1993\n" +
            "Annual rate: +%.2f mm/year\n\n" +
            "Threatens infrastructure, freshwater, and millions of residents.\n\n" +
            "Source: NASA satellite altimetry (TOPEX/Jason series)",
            loc, year, risk, globalRise, annualRate);
    }

    private String buildDisasterDescription(DisasterEvent evt, int year, int total) {
        String loc = evt.country + (evt.location.isEmpty() ? "" : ", " + evt.location);
        return String.format(
            "%s (%d)\n\nDisaster type: %s\nTotal events this year: %d\n\n" +
            "Climate change increases both frequency and severity of\n" +
            "extreme weather events globally.\n\nSource: EM-DAT International Disaster Database",
            loc, year, evt.type, total);
    }

    private String buildCO2Description(String loc, int year, double ppm) {
        String status = ppm > 450 ? "DANGEROUS" : ppm > 420 ? "ELEVATED" : "WARNING";
        return String.format(
            "%s (%d)\n\nGlobal CO2: %.1f ppm\nStatus: %s\n" +
            "Above safe level (350 ppm): +%.1f ppm\n\n" +
            "Major source of greenhouse effect. Drives global warming\n" +
            "and ocean acidification.\n\nSource: NOAA Mauna Loa Observatory",
            loc, year, ppm, status, ppm - 350.0);
    }
    // =========================================================================
    // PARTICLE DESIGN STANDARD
    // Enforced across ALL data types for visual consistency.
    // severity = 0.0 (baseline) → 1.0 (maximum crisis)
    // COUNT encodes severity — more particles = bigger problem
    // SIZE encodes severity — larger = more intense at that location
    // =========================================================================
    private static int standardCount(float severity) {
        // 3 minimum so every location always has presence
        // 25 maximum to avoid overwhelming the globe
        return 3 + (int)(severity * 22);
    }

    private static float standardSize(float severity) {
        // 4px minimum (visible), 16px maximum (alarming)
        return 4.0f + severity * 12.0f;
    }

    private Vector3f latLonToCartesian(float lat, float lon, float radius) {
        return com.climasim.globe.GeoMath.latLonToPosition(lat, lon, radius + 0.04f);
    }

    private Continent latLonToContinent(float lat, float lon) {
        if (lat >  60)                          return Continent.POLAR;
        if (lat < -55)                          return Continent.POLAR;
        if (lat > 15 && lon > -170 && lon < -50) return Continent.NORTH_AMERICA;
        if (lat <  15 && lon > -85 && lon < -30) return Continent.SOUTH_AMERICA;
        if (lon > -15 && lon < 40 && lat > 35)  return Continent.EUROPE;
        if (lon > -20 && lon < 55 && lat < 38)  return Continent.AFRICA;
        if (lon > 40  && lon < 180 && lat > -10) return Continent.ASIA;
        return Continent.OCEANIA;
    }

    // =========================================================================
    // GETTERS / SETTERS
    // =========================================================================
    public void setShowTemperature(boolean v) { showTemperature = v; if (!v) temperatureParticles.clear(); }
    public void setShowForest(boolean v)      { showForest      = v; if (!v) forestParticles.clear(); }
    public void setShowSeaLevel(boolean v)    { showSeaLevel    = v; if (!v) seaLevelParticles.clear(); }
    public void setShowDisasters(boolean v)   { showDisasters   = v; if (!v) disasterParticles.clear(); }
    public void setShowCO2(boolean v)         { showCO2         = v; if (!v) co2Particles.clear(); }
    public void setShowOceanPH(boolean v)     { showOceanPH     = v; if (!v) oceanPHParticles.clear(); }

    public boolean isShowingTemperature() { return showTemperature; }
    public boolean isShowingForest()      { return showForest; }
    public boolean isShowingSeaLevel()    { return showSeaLevel; }
    public boolean isShowingDisasters()   { return showDisasters; }
    public boolean isShowingCO2()         { return showCO2; }
    public boolean isShowingOceanPH()     { return showOceanPH; }

    public boolean isAnyLayerActive() {
        return showTemperature || showForest || showSeaLevel
            || showDisasters || showCO2 || showOceanPH || showEmissions;
        
    }
    public void generateEmissionsParticles(int year) {
        emissionsParticles.clear();
        Map<String, com.climasim.data.models.CountryEmissions> countries =
            com.climasim.data.DataManager.getInstance().getCountryEmissions();

        for (com.climasim.data.models.CountryEmissions ce : countries.values()) {
            if (ce.getLatitude() == 0 && ce.getLongitude() == 0) continue;
            double emission = ce.getEmissionForYear(year);
            if (Double.isNaN(emission) || emission <= 0) continue;

            float lat   = (float) ce.getLatitude();
            float lon   = (float) ce.getLongitude();
            org.joml.Vector3f color = ce.getRatingColor();

            float emSeverity = Math.min(1.0f, (float)(emission / 10000.0));
            int count = standardCount(emSeverity);
            for (int i = 0; i < count; i++) {
                float jLat = lat + (rng.nextFloat() - 0.5f) * 4.0f;
                float jLon = lon + (rng.nextFloat() - 0.5f) * 4.0f;
                Vector3f pos = latLonToCartesian(jLat, jLon, 1.202f);
                DataParticle p = new DataParticle(pos, new Vector3f(color), standardSize(emSeverity));
                p.lat       = jLat;
                p.lon       = jLon;
                p.location  = ce.getCountryName();
                p.dataType  = "Country Emissions";
                p.severity  = emSeverity;
                p.continent = latLonToContinent(jLat, jLon);
                p.value     = String.format("%.1f MtCO2e", emission);

                double target15C = ce.get15CTargetForYear(year);
                String gap = Double.isNaN(target15C) ? "No 1.5C target data"
                    : String.format("Gap to 1.5C target: %+.1f MtCO2e", emission - target15C);

                p.description = String.format(
                    "%s (%d)\nRating: %s\nEmissions: %.1f MtCO2e/year\n%s\n\nSource: Climate Action Tracker",
                    ce.getCountryName(), year, ce.getRating(), emission, gap);
                emissionsParticles.add(p);
            }
        }
        
        System.out.println("generateEmissionsParticles: " + countries.size() + " countries");
        int withCoords = 0, withEmissions = 0;
        for (com.climasim.data.models.CountryEmissions ce : countries.values()) {
            if (ce.getLatitude() != 0 || ce.getLongitude() != 0) withCoords++;
            double em = ce.getEmissionForYear(year);
            if (!Double.isNaN(em) && em > 0) withEmissions++;
        }
        System.out.println("  with coords: " + withCoords + ", with emissions: " + withEmissions);
    }

    public void setShowEmissions(boolean v) {
        showEmissions = v;
        if (!v) emissionsParticles.clear();
    }
    public boolean isShowingEmissions() { return showEmissions; }

    public void setViewMode(ViewMode mode)         { this.viewMode = mode; }
    public ViewMode getViewMode()                  { return viewMode; }
    public void setActiveContinent(Continent c)    { this.activeContinent = c; }
    public Continent getActiveContinent()          { return activeContinent; }
    public void setActiveLocation(String name)     { this.activeLocation = name; }
    public String getActiveLocation()              { return activeLocation; }

    public DataParticle getSelectedParticle()      { return selectedParticle; }
    public DataParticle getHoveredParticle()       { return hoveredParticle; }
    public int getCurrentYear()                    { return currentYear; }
    // =========================================================================
    // PARTICLE MOVEMENT UPDATE LOOP
    // =========================================================================
    public void update(float dt) {
        float delta = FORMATION_SPEED * dt;
        updateFormationBlend(temperatureParticles, delta);
        updateFormationBlend(forestParticles,      delta);
        updateFormationBlend(seaLevelParticles,    delta);
        updateFormationBlend(disasterParticles,    delta);
        updateFormationBlend(co2Particles,         delta);
        updateFormationBlend(oceanPHParticles,     delta);
        updateFormationBlend(emissionsParticles,   delta);
    }

    private void updateFormationBlend(List<DataParticle> list, float delta) {
        for (DataParticle p : list) {
            if (p.formationTarget == null) {
                p.position.set(p.basePosition);
                continue;
            }
            float target = formationActive ? 1.0f : 0.0f;
            if (p.formationBlend < target)      p.formationBlend = Math.min(target, p.formationBlend + delta);
            else if (p.formationBlend > target) p.formationBlend = Math.max(target, p.formationBlend - delta);

            // basePosition and formationTarget are BOTH local/object space now.
            // Straight lerp. No world-space matrix, no inversion, no counter-rotation possible.
            p.position.set(p.basePosition).lerp(p.formationTarget, p.formationBlend);

            if (!formationActive && p.formationBlend <= 0f) p.formationTarget = null;
        }
    }
    /**
     * Called once the camera has FINISHED flying to a location/continent
     * (ThreeViewPanel waits for the fly animation to complete before calling
     * this, so the shape appears where the camera actually ends up).
     * Picks a random shape, samples N points along its outline, and assigns
     * each currently-active particle a world-space target on that outline,
     * positioned in front of the camera.
     */
    public void startFormation(Camera camera) {
        List<DataParticle> active = getActiveParticles();
        if (active.isEmpty()) return;
        clearAllFormationTargets();

        FormationShape[] shapes = FormationShape.values();
        currentFormationShape = shapes[formationRng.nextInt(shapes.length)];

        assignFormationTargets(active);
        formationActive = true;
        System.out.println("Formation started: " + currentFormationShape
            + " with " + Math.min(active.size(), MAX_FORMATION_PARTICLES) + " (globe-anchored)");
    }

    /** Shared target-assignment logic. Assumes currentFormationShape is already set. */
    private void assignFormationTargets(List<DataParticle> active) {
        List<DataParticle> participants = new ArrayList<>(active);
        if (participants.size() > MAX_FORMATION_PARTICLES) {
            java.util.Collections.shuffle(participants, formationRng);
            participants = participants.subList(0, MAX_FORMATION_PARTICLES);
        }

        Vector3f avg = new Vector3f();
        for (DataParticle p : participants) avg.add(p.basePosition);
        avg.mul(1f / participants.size());
        Vector3f normal = new Vector3f(avg).normalize();

        Vector3f ref = Math.abs(normal.y) > 0.9f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
        Vector3f tangent1 = new Vector3f(ref).cross(normal).normalize();
        Vector3f tangent2 = new Vector3f(normal).cross(tangent1).normalize();

        float shapeRadius = 0.12f;
        float liftHeight  = 0.06f;
        Vector3f localCenter = new Vector3f(normal).mul(1.2f + liftHeight);

        List<float[]> shapePts = generateShapePoints(currentFormationShape, participants.size(), shapeRadius);

        for (int i = 0; i < participants.size(); i++) {
            DataParticle p = participants.get(i);
            float[] pt = shapePts.get(i);
            p.formationTarget = new Vector3f(localCenter)
                .add(new Vector3f(tangent1).mul(pt[0]))
                .add(new Vector3f(tangent2).mul(pt[1]));
        }
    }

    /** Blends every formed particle back toward its globe-anchored position. */
    public void endFormation() {
        formationActive = false;
    }
    /**
     * Re-applies the CURRENT formation shape onto whatever particles are active
     * right now, without picking a new random shape.
     *
     * updateForYear() rebuilds each particle list from scratch on every year
     * change, which wipes formationTarget/formationBlend off the old objects —
     * without this, an active formation just vanishes back to individual globe
     * positions the next time the timeline advances. formationBlend restarts at
     * 0 on the new objects, so each year change produces a visible "reforming"
     * pulse (particles fly back into shape) instead of a silent, permanent snap
     * back to normal.
     */
    private void reformActiveParticlesForNewYear() {
        if (!formationActive || currentFormationShape == null) return;
        List<DataParticle> active = getActiveParticles();
        if (active.isEmpty()) { formationActive = false; return; }
        clearAllFormationTargets();
        assignFormationTargets(active);
    }

    private void clearAllFormationTargets() {
        clearTargets(temperatureParticles); clearTargets(forestParticles);
        clearTargets(seaLevelParticles);    clearTargets(disasterParticles);
        clearTargets(co2Particles);         clearTargets(oceanPHParticles);
        clearTargets(emissionsParticles);
    }
    private void clearTargets(List<DataParticle> list) {
        for (DataParticle p : list) { p.formationTarget = null; p.formationBlend = 0f; }
    }

    public boolean isFormationActive() { return formationActive; }
    public FormationShape getCurrentFormationShape() { return currentFormationShape; }

    /** Particles currently visibly part of the shape — used by the icon
     *  renderer so icons only appear on formed particles, not the whole globe. */
    public List<DataParticle> getFormationParticles() {
        List<DataParticle> result = new ArrayList<>();
        collect(temperatureParticles, result); collect(forestParticles, result);
        collect(seaLevelParticles, result);    collect(disasterParticles, result);
        collect(co2Particles, result);         collect(oceanPHParticles, result);
        collect(emissionsParticles, result);
        return result;
    }
    private void collect(List<DataParticle> list, List<DataParticle> out) {
        for (DataParticle p : list) if (p.formationTarget != null && p.formationBlend > 0.05f) out.add(p);
    }

    // =========================================================================
    // SHAPE GEOMETRY — points evenly spaced along a shape's outline
    // =========================================================================
    private List<float[]> generateShapePoints(FormationShape shape, int n, float radius) {
        List<float[]> pts = new ArrayList<>();
        if (n <= 0) return pts;
        switch (shape) {
            case CIRCLE:
                for (int i = 0; i < n; i++) {
                    float a = (float) (2 * Math.PI * i / n);
                    pts.add(new float[]{ (float) Math.cos(a) * radius, (float) Math.sin(a) * radius });
                }
                break;
            case SQUARE: {
                float[][] corners = {
                    {-radius, -radius}, {radius, -radius}, {radius, radius}, {-radius, radius}
                };
                pts.addAll(perimeterPoints(corners, n));
                break;
            }
            case TRIANGLE: {
                float[][] tri = new float[3][2];
                for (int i = 0; i < 3; i++) {
                    float a = (float) (Math.PI / 2 + i * 2 * Math.PI / 3);
                    tri[i][0] = (float) Math.cos(a) * radius;
                    tri[i][1] = (float) -Math.sin(a) * radius;
                }
                pts.addAll(perimeterPoints(tri, n));
                break;
            }
        }
        return pts;
    }

    private List<float[]> perimeterPoints(float[][] corners, int n) {
        List<float[]> result = new ArrayList<>();
        int sides = corners.length;
        float[] segLen = new float[sides];
        float total = 0;
        for (int i = 0; i < sides; i++) {
            float[] a = corners[i], b = corners[(i + 1) % sides];
            segLen[i] = (float) Math.hypot(b[0] - a[0], b[1] - a[1]);
            total += segLen[i];
        }
        for (int i = 0; i < n; i++) {
            float dist = total * i / n;
            int seg = 0; float acc = 0;
            while (seg < sides - 1 && acc + segLen[seg] < dist) { acc += segLen[seg]; seg++; }
            float segT = segLen[seg] > 0 ? (dist - acc) / segLen[seg] : 0;
            float[] a = corners[seg], b = corners[(seg + 1) % sides];
            result.add(new float[]{ a[0] + (b[0] - a[0]) * segT, a[1] + (b[1] - a[1]) * segT });
        }
        return result;
    }
}
