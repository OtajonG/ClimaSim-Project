package com.climasim.data;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import com.climasim.data.models.ClimateDataService;
import com.climasim.data.models.ClimateIssue;
import com.climasim.data.models.ClimateTopic;
import com.climasim.data.models.CountryEmissions;
import com.climasim.data.models.CountryClimateProfile;
import com.climasim.data.models.CountryCoordinates;
import com.climasim.data.models.GlobalHeatmapData;
import com.climasim.data.models.IssueType;
import com.climasim.data.models.IssueUrgency;
import com.climasim.data.models.SectorData;
import com.climasim.data.models.Solution;
import com.climasim.data.models.SolutionType;
import com.climasim.data.models.YearlyClimateData;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.climasim.data.models.ClimateTopic;

public class DataManager {
    private static final Map<String, String> CITY_COUNTRY_CODES = Map.ofEntries(
        Map.entry("newyork", "USA"), Map.entry("losangeles", "USA"),
        Map.entry("chicago", "USA"), Map.entry("miami", "USA"),
        Map.entry("houston", "USA"), Map.entry("neworleans", "USA"),
        Map.entry("washingtondc", "USA"), Map.entry("london", "GBR"),
        Map.entry("paris", "FRA"), Map.entry("berlin", "DEU"),
        Map.entry("moscow", "RUS"), Map.entry("beijing", "CHN"),
        Map.entry("shanghai", "CHN"), Map.entry("tokyo", "JPN"),
        Map.entry("osaka", "JPN"), Map.entry("newdelhi", "IND"),
        Map.entry("mumbai", "IND"), Map.entry("kolkata", "IND"),
        Map.entry("chennai", "IND"), Map.entry("ottawa", "CAN"),
        Map.entry("brasilia", "BRA"), Map.entry("saopaulo", "BRA"),
        Map.entry("canberra", "AUS"), Map.entry("sydney", "AUS"),
        Map.entry("auckland", "NZL"), Map.entry("cairo", "EGY"),
        Map.entry("nairobi", "KEN"), Map.entry("jakarta", "IDN"),
        Map.entry("bangkok", "THA"), Map.entry("riyadh", "SAU"),
        Map.entry("ankara", "TUR"), Map.entry("buenosaires", "ARG"),
        Map.entry("lima", "PER"), Map.entry("bogota", "COL"),
        Map.entry("santiago", "CHL"), Map.entry("mexicocity", "MEX"),
        Map.entry("rabat", "MAR"), Map.entry("accra", "GHA"),
        Map.entry("addisababa", "ETH"), Map.entry("algiers", "DZA"),
        Map.entry("abuja", "NGA"), Map.entry("lagos", "NGA"),
        Map.entry("kinshasa", "COD"), Map.entry("khartoum", "SDN"),
        Map.entry("pretoria", "ZAF"), Map.entry("capetown", "ZAF"),
        Map.entry("johannesburg", "ZAF"), Map.entry("arcticalaska", "USA"),
        Map.entry("arcticsiberia", "RUS"));


    // FIX: Added Singleton instance variable
    private static DataManager instance;

    private static final String DATA_PATH = "/data/";
    private static final String CLIMATE_DATA_FILE = "climate_data_1980_2050.json";
    private static final String ISSUES_DATA_FILE = "climate_issues.json";
    private static final String SOLUTIONS_DATA_FILE = "climate_solutions.json";
    // ADD as a field:
    private final Map<String, float[]> countryNameToCoords = new HashMap<>();

    // NEW: Real temperature data paths
    private static final String CLIMATE_REGIONS_PATH = "/data/climate/regions/";
    private ClimateDataService climateDataService;  // ✅ ADD THIS
    private ObjectMapper objectMapper;
    private Map<Integer, YearlyClimateData> yearlyDataCache;
    private Map<String, ClimateIssue> climateIssuesCache;
    private Map<String, Solution> solutionsCache;
    private Map<IssueType, List<ClimateIssue>> issuesByType;
    private final Map<ClimateTopic, List<Solution>> solutionsByTopic = new EnumMap<>(ClimateTopic.class);
    private static final int MAX_SOLUTIONS_PER_TOPIC = 8;
    
    // NEW: Real temperature data storage
    private Map<String, Map<Integer, Double>> realTemperatureData; // Region -> Year -> Temperature
    private Map<String, RegionCoordinates> regionCoordinates; // Region -> Lat/Lon

    private boolean isDataLoaded = false;
    private boolean isLoading = false;
    private String lastError = null;
    private boolean useRealData = true; // NEW: Toggle between real and generated data

    private Random dataGenerator;
    private static final long SEED = 12345L;

    // NEW: Region metadata
    private static final Map<String, RegionInfo> REGION_METADATA = new LinkedHashMap<>();
    
    static {
        // Arctic regions
        REGION_METADATA.put("arctic_temp.json", 
            new RegionInfo("Arctic North Pole", 75.0, 0.0));
        REGION_METADATA.put("arctic_alaska_temp.json", 
            new RegionInfo("Arctic Alaska", 64.2, -149.5));
        REGION_METADATA.put("arctic_siberia_temp.json", 
            new RegionInfo("Arctic Siberia", 66.5, 120.0));
        
        // Northern Hemisphere
        REGION_METADATA.put("northern_hemisphere_newyork.json", 
            new RegionInfo("New York", 40.7, -74.0));
        REGION_METADATA.put("northern_hemisphere_london.json", 
            new RegionInfo("London", 51.5, -0.1));
        REGION_METADATA.put("northern_hemisphere_beijing.json", 
            new RegionInfo("Beijing", 39.9, 116.4));
        REGION_METADATA.put("northern_hemisphere_tokyo.json", 
            new RegionInfo("Tokyo", 35.7, 139.7));
        
        // Pacific / Equatorial
        REGION_METADATA.put("pacific_temp_hawaii.json", 
            new RegionInfo("Hawaii", 21.3, -157.8));
        REGION_METADATA.put("pacific_temp_mid.json", 
            new RegionInfo("Mid-Pacific", 0.0, -160.0));
        REGION_METADATA.put("indian_ocean_temp.json", 
            new RegionInfo("Indian Ocean", -10.0, 80.0));
        
        // Southern Hemisphere
        REGION_METADATA.put("southern_hemisphere_sydney.json", 
            new RegionInfo("Sydney", -33.9, 151.2));
        REGION_METADATA.put("southern_hemisphere_capetown.json", 
            new RegionInfo("Cape Town", -33.9, 18.4));
        REGION_METADATA.put("southern_hemisphere_buenosaires.json", 
            new RegionInfo("Buenos Aires", -34.6, -58.4));
        
        // Antarctic regions
        REGION_METADATA.put("antarctic_temp_coast.json", 
            new RegionInfo("Antarctic Coast", -66.0, 110.0));
        REGION_METADATA.put("antarctic_temp_southpole.json", 
            new RegionInfo("Antarctic South Pole", -80.0, 0.0));
    }
    // CAT data
    private final Map<String, CountryEmissions> countryEmissionsCache = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.List<SectorData>    sectorHistoricalData  = new java.util.ArrayList<>();
    private final java.util.List<SectorData>    sectorBenchmarkData   = new java.util.ArrayList<>();
    // Add as a field near the other data maps
    // Add as a field near the other data maps
    private final Map<Integer, Double> oceanPHData = new HashMap<>();
    private final Map<String, com.climasim.data.models.CountryPopulationData> populationCache =
        new java.util.concurrent.ConcurrentHashMap<>();

    // Raw per-year file caches — each backing file is scanned exactly ONCE
    // (in loadRawFileCachesOnce()) instead of being re-opened and linear-scanned
    // once per year inside the 1980-2050 loop in buildYearlyDataFromRealSources().
    private final Map<Integer, Double>  tempAnomalyCache   = new HashMap<>();
    private final Map<Integer, Double>  co2Cache           = new HashMap<>();
    private final Map<Integer, Double>  seaLevelCache      = new HashMap<>();
    private final List<SeaLevelObservation> seaLevelMonthlyObservations = new ArrayList<>();
    private final Map<Integer, Double>  forestCoverCache   = new HashMap<>();
    private final Map<Integer, Integer> disasterCountCache = new HashMap<>();
    private final Map<Integer, Double>  arcticIceCache     = new HashMap<>();
    private boolean rawFileCachesLoaded = false;
    // Set by Application after PolarIceData.loadAllData() completes at startup —
    // DataManager doesn't load this itself since it needs the north/south image
    // directory paths Application already owns.
    private com.climasim.data.models.PolarIceData polarIceData;

    public record SeaLevelObservation(double decimalYear, double millimeters) {}

    public List<SeaLevelObservation> getSeaLevelMonthlyObservations() {
        return List.copyOf(seaLevelMonthlyObservations);
    }

    public void setPolarIceData(com.climasim.data.models.PolarIceData data) {
        this.polarIceData = data;
    }

    public com.climasim.data.models.PolarIceData getPolarIceData() {
        return polarIceData;
    }
    // New method
    private void loadOceanPHData() {
        String path = "/data/climate/ocean_ph/ocean_ph_ensemble.json";
        try (InputStream is = getClass().getResourceAsStream(path)) {
            if (is == null) {
                System.out.println(" ocean_ph_ensemble.json not found at " + path);
                return;
            }
            JsonNode root = objectMapper.readTree(is);
            Iterator<Map.Entry<String, JsonNode>> fields = root.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> entry = fields.next();
                try {
                    oceanPHData.put(Integer.parseInt(entry.getKey().trim()),
                                    entry.getValue().asDouble());
                } catch (NumberFormatException ignored) {}
            }
            System.out.println(" Loaded ocean pH data for " + oceanPHData.size() + " years");
        } catch (Exception e) {
            System.err.println(" Error loading ocean pH data: " + e.getMessage());
        }
    }
    // Country coordinates — ISO3 code → [lat, lon]
    private static final Map<String, double[]> COUNTRY_COORDS = new java.util.HashMap<>();
    

    // FIX: Constructor is now private for Singleton pattern
    private DataManager() {
        this.objectMapper = new ObjectMapper();
        this.yearlyDataCache = new ConcurrentHashMap<>();
        this.climateIssuesCache = new ConcurrentHashMap<>();
        this.solutionsCache = new ConcurrentHashMap<>();
        this.issuesByType = new ConcurrentHashMap<>();
        this.realTemperatureData = new ConcurrentHashMap<>();
        this.regionCoordinates = new ConcurrentHashMap<>();
        this.climateDataService = new ClimateDataService();
        this.dataGenerator = new Random(SEED);
        
        System.out.println("DataManager instantiated");
    }

    // FIX: Added standard getInstance method for Singleton
    public static DataManager getInstance() {
        if (instance == null) {
            instance = new DataManager();
        }
        return instance;
    }

    public void initialize() {
        if (isDataLoaded) {
            System.out.println(" DataManager already initialized — skipping");
            return;
        }
        System.out.println("DataManager initialization started...");
        // This calls your async method and waits for it to complete.
        initializeData().join();
        System.out.println("DataManager initialization finished.");
    }

    private CompletableFuture<Boolean> initializeData() {
        return CompletableFuture.supplyAsync(() -> {
            try {
                isLoading = true;
                lastError = null;
                
                // NEW: Load real temperature data first
                loadRealTemperatureData();
                // pH observations must be available while annual records are constructed.
                loadOceanPHData();
                
                // Then load yearly climate data (will use real data if available)
                loadYearlyClimateData();
                loadClimateIssues();
                loadClimateSolutions();
                buildDataIndices();
                loadCATData();
                
                isDataLoaded = true;
                isLoading = false;
                
                System.out.println("Climate data loaded successfully");
                System.out.println("- Yearly data points: " + yearlyDataCache.size());
                System.out.println("- Climate issues: " + climateIssuesCache.size());
                System.out.println("- Solutions: " + solutionsCache.size());
                System.out.println("- Real temperature regions: " + realTemperatureData.size());
                
                return true;

            } catch (Exception e) {
                lastError = e.getMessage();
                isLoading = false;
                System.err.println("Failed to load climate data: " + e.getMessage());
                e.printStackTrace();
                return false;
            }
        });
    }

    // NEW: Load real temperature data from JSON files
    private void loadRealTemperatureData() {
        System.out.println("Loading real temperature data from NASA sources...");
        //testResourcePaths();//

        for (Map.Entry<String, RegionInfo> entry : REGION_METADATA.entrySet()) {
            String filename = entry.getKey();
            RegionInfo info = entry.getValue();
            
            try {
                Map<Integer, Double> yearlyTemps = loadRegionTemperatureData(filename);
                
                if (!yearlyTemps.isEmpty()) {
                    realTemperatureData.put(info.name, yearlyTemps);
                    regionCoordinates.put(info.name, new RegionCoordinates(info.lat, info.lon));
                    System.out.println(" Loaded real data for: " + info.name + 
                                     " (" + yearlyTemps.size() + " years)");
                } else {
                    System.out.println(" No data found for: " + info.name);
                }
                
            } catch (Exception e) {
                System.err.println(" Failed to load " + filename + ": " + e.getMessage());
            }
        }
        
        if (realTemperatureData.isEmpty()) {
            System.out.println(" No real temperature data loaded, will use procedural generation");
            useRealData = false;
        } else {
            System.out.println("Real temperature data loaded for " + 
                             realTemperatureData.size() + " regions");
            useRealData = true;
        }
    }

     //Load temperature data for a specific region
    //NEW: Load temperature data for a specific region
    private Map<Integer, Double> loadRegionTemperatureData(String filename) throws Exception {
        Map<Integer, Double> yearlyTemps = new HashMap<>();
        
        String path = CLIMATE_REGIONS_PATH + filename;
        InputStream is = getClass().getResourceAsStream(path);
        
        if (is == null) {
            System.err.println("   File not found: " + filename);
            return yearlyTemps;
        }
        
        try {
            JsonNode root = objectMapper.readTree(is);
            JsonNode t2m = root.path("properties").path("parameter").path("T2M");
            
            if (t2m.isMissingNode() || t2m.isNull()) {
                System.err.println("   No T2M in: " + filename);
                return yearlyTemps;
            }
            
            // Parse MONTHLY format: "YYYYMM" where MM=13 is the annual average
            Iterator<String> fieldNames = t2m.fieldNames();
            int count = 0;
            
            while (fieldNames.hasNext()) {
                String fieldName = fieldNames.next();
                
                // Check if this is an annual average field (ends with "13")
                if (fieldName.length() == 6 && fieldName.endsWith("13")) {
                    try {
                        // Extract year from first 4 digits
                        int year = Integer.parseInt(fieldName.substring(0, 4));
                        
                        // Only accept years 1900-2100
                        if (year >= 1900 && year <= 2100) {
                            JsonNode tempNode = t2m.get(fieldName);
                            if (tempNode != null && !tempNode.isNull()) {
                                double temp = tempNode.asDouble();
                                
                                // Validate temperature (-100 to 100°C)
                                if (temp > -100 && temp < 100) {
                                    yearlyTemps.put(year, temp);
                                    count++;
                                }
                            }
                        }
                    } catch (NumberFormatException e) {
                        // Skip invalid formats
                    }
                }
            }
            
            if (count > 0) {
                double temp1981 = yearlyTemps.getOrDefault(1981, Double.NaN);
                double temp2024 = yearlyTemps.getOrDefault(2024, Double.NaN);
                
                if (!Double.isNaN(temp1981) && !Double.isNaN(temp2024)) {
                    System.out.println("   " + filename.replace(".json", "") + ": " + 
                                    count + " years " +
                                    String.format("(%.2f°C → %.2f°C, change: %+.2f°C)", 
                                                temp1981, temp2024, temp2024 - temp1981));
                } else {
                    System.out.println("   " + filename.replace(".json", "") + ": " + 
                                    count + " years loaded");
                }
            } else {
                System.err.println("   No annual averages (field 13) found in: " + filename);
            }
            
        } catch (Exception e) {
            System.err.println("   Error: " + e.getMessage());
            e.printStackTrace();
        } finally {
            is.close();
        }
        
        return yearlyTemps;
    }

    // NEW: Calculate annual average from monthly temperature data
    private double calculateAnnualAverage(JsonNode monthlyData) {
        double sum = 0;
        int count = 0;
        
        for (int month = 1; month <= 12; month++) {
            String monthStr = String.format("%02d", month);
            if (monthlyData.has(monthStr) && !monthlyData.get(monthStr).isNull()) {
                sum += monthlyData.get(monthStr).asDouble();
                count++;
            }
        }
        
        return count > 0 ? sum / count : 0;
    }

    // NEW: Get global average temperature for a specific year from real data
    private double getGlobalAverageTemperature(int year) {
        if (!useRealData || realTemperatureData.isEmpty()) {
            return -1; // Signal to use procedural generation
        }
        
        double sum = 0;
        int count = 0;
        
        for (Map<Integer, Double> regionData : realTemperatureData.values()) {
            Double temp = regionData.get(year);
            if (temp != null && temp > -100) { // Valid temperature check
                sum += temp;
                count++;
            }
        }
        
        return count > 0 ? sum / count : -1;
    }

    // NEW: Get temperature change (anomaly) from baseline year (1980)
    private double getTemperatureAnomaly(int year) {
        double currentTemp = getGlobalAverageTemperature(year);
        double baselineTemp = getGlobalAverageTemperature(1980);
        
        if (currentTemp > 0 && baselineTemp > 0) {
            return currentTemp - baselineTemp;
        }
        
        return -1; // Signal to use procedural generation
    }

    private void loadYearlyClimateData() {
        // Load the source files before consulting the cache. Older cache data was
        // zero-filled and must not mask valid observations bundled with the app.
        loadRawFileCachesOnce();
        com.climasim.ml.ClimateForecastEngine forecastEngine = com.climasim.ml.ClimateForecastEngine.getInstance();

        String sourceFingerprint = null;
        try {
            sourceFingerprint = ClimateDataCacheStore.fingerprintClasspathData(getClass().getClassLoader());
        } catch (Exception e) {
            System.err.println("Could not fingerprint bundled climate data; cache will be rebuilt without persistence: "
                + e.getMessage());
        }
        ClimateDataCacheStore cacheStore = new ClimateDataCacheStore(
            objectMapper, ClimateDataCacheStore.defaultCacheFile());

        if (sourceFingerprint != null) {
            try {
                Map<Integer, YearlyClimateData> cached = cacheStore.loadUserCache(sourceFingerprint);
                if (isClimateCacheUsable(cached, forecastEngine)) {
                    yearlyDataCache = cached;
                    System.out.println(" Loaded validated user climate cache: " + cacheStore.cacheFile());
                    return;
                }
            } catch (Exception e) {
                System.err.println("Ignoring invalid user climate cache: " + e.getMessage());
            }

            try {
                Map<Integer, YearlyClimateData> cached = cacheStore.loadBundledCache(
                    getClass().getResourceAsStream(DATA_PATH + CLIMATE_DATA_FILE), sourceFingerprint);
                if (isClimateCacheUsable(cached, forecastEngine)) {
                    yearlyDataCache = cached;
                    System.out.println(" Loaded validated bundled climate cache: " + yearlyDataCache.size() + " years");
                    return;
                }
            } catch (Exception e) {
                System.err.println("Ignoring invalid bundled climate cache: " + e.getMessage());
            }
        }

        // Build from your real data files
        buildYearlyDataFromRealSources();
        populateForecastYears(forecastEngine);
        if (sourceFingerprint != null) saveYearlyClimateData(sourceFingerprint);
    }

    private boolean isClimateCacheUsable(Map<Integer, YearlyClimateData> cached,
            com.climasim.ml.ClimateForecastEngine forecastEngine) {
        if (cached == null || cached.size() < 60) return false;
        for (int year : new int[] {2024, 2026, 2050}) {
            YearlyClimateData data = cached.get(year);
            if (data == null || data.getGlobalTemperature() == 0f || data.getCo2Level() == 0f
                    || data.getOceanPH() <= 0f || data.getArcticIceExtent() <= 0f) return false;
        }
        Double annual2024 = tempAnomalyCache.get(2024);
        YearlyClimateData cached2024 = cached.get(2024);
        if (annual2024 != null && cached2024 != null
                && Math.abs(cached2024.getTemperatureAnomaly() - annual2024) > 0.01) return false;
        for (int year : new int[] {2026, 2050}) {
            YearlyClimateData data = cached.get(year);
            com.climasim.ml.ClimateForecastEngine.Forecast forecast = forecastEngine.forecast(year,
                com.climasim.ml.ClimateForecastEngine.Scenario.SSP245, 0.0);
            if (Math.abs(data.getTemperatureAnomaly() - forecast.estimate(
                    com.climasim.ml.ClimateForecastEngine.Indicator.TEMPERATURE).value()) > 0.01
                    || Math.abs(data.getCo2Level() - forecast.estimate(
                    com.climasim.ml.ClimateForecastEngine.Indicator.CO2).value()) > 0.05
                    || Math.abs(data.getSeaLevelChange() - forecast.estimate(
                    com.climasim.ml.ClimateForecastEngine.Indicator.SEA_LEVEL).value()) > 0.1
                    || Math.abs(data.getOceanPH() - forecast.estimate(
                    com.climasim.ml.ClimateForecastEngine.Indicator.OCEAN_PH).value()) > 0.001
                    || Math.abs(data.getArcticIceExtent() - forecast.estimate(
                    com.climasim.ml.ClimateForecastEngine.Indicator.POLAR_ICE).value()) > 0.01) return false;
        }
        for (int year = 1980; year <= 2024; year++) {
            YearlyClimateData data = cached.get(year);
            if (data == null) return false;
            Double expectedForest = loadForestCoverFromFile(year);
            if (expectedForest == null) {
                if (data.isGlobalForestCoverAvailable()) return false;
            } else if (!data.isGlobalForestCoverAvailable()
                    || Math.abs(data.getGlobalForestCover() - expectedForest) > 0.1) {
                return false;
            }
        }
        return true;
    }

    private void populateForecastYears(com.climasim.ml.ClimateForecastEngine engine) {
        for (int year = 2025; year <= 2050; year++) {
            com.climasim.ml.ClimateForecastEngine.Forecast forecast = engine.forecast(year,
                com.climasim.ml.ClimateForecastEngine.Scenario.SSP245, 0.0);
            YearlyClimateData data = yearlyDataCache.computeIfAbsent(year, ignored -> new YearlyClimateData());
            data.setYear(year);
            data.setTemperatureAnomaly((float) forecast.estimate(com.climasim.ml.ClimateForecastEngine.Indicator.TEMPERATURE).value());
            data.setGlobalTemperature(14.0f + data.getTemperatureAnomaly());
            data.setCo2Level((float) forecast.estimate(com.climasim.ml.ClimateForecastEngine.Indicator.CO2).value());
            data.setSeaLevelChange((float) forecast.estimate(com.climasim.ml.ClimateForecastEngine.Indicator.SEA_LEVEL).value());
            data.setArcticIceExtent((float) forecast.estimate(com.climasim.ml.ClimateForecastEngine.Indicator.POLAR_ICE).value());
            data.setOceanPH((float) forecast.estimate(com.climasim.ml.ClimateForecastEngine.Indicator.OCEAN_PH).value());
            data.setGlobalForestCover((float) forecast.estimate(com.climasim.ml.ClimateForecastEngine.Indicator.FOREST).value());
            data.setGlobalForestCoverAvailable(true);
            data.setExtremeWeatherEvents((int) Math.round(forecast.estimate(
                com.climasim.ml.ClimateForecastEngine.Indicator.EXTREME_WEATHER).value()));
            data.setSummary(generateYearSummary(data, year));
        }
    }

    /**
     * Reads every per-indicator source file (temp anomaly, CO2, sea level,
     * forest cover, disasters, arctic ice) ONE time each and stores the
     * results in Map<year, value>. buildYearlyDataFromRealSources() then
     * looks values up from these maps for each of the 71 years (1980-2050)
     * instead of re-opening and re-scanning every file 71 times.
     */
    private void loadRawFileCachesOnce() {
        if (rawFileCachesLoaded) return;

        loadTempAnomalyCache();
        loadCO2Cache();
        loadSeaLevelCache();
        loadForestCoverCache();
        loadDisasterCountCache();
        loadArcticIceCache();

        rawFileCachesLoaded = true;
        System.out.println(" Raw per-year file caches loaded ("
            + "tempAnomaly=" + tempAnomalyCache.size()
            + ", co2=" + co2Cache.size()
            + ", seaLevel=" + seaLevelCache.size()
            + ", forestCover=" + forestCoverCache.size()
            + ", disasters=" + disasterCountCache.size()
            + ", arcticIce=" + arcticIceCache.size() + ")");
    }

    private void loadTempAnomalyCache() {
        String path = "/data/climate/generaldataunnecassary/global_temp_anomaly.csv";
        try (InputStream is = getClass().getResourceAsStream(path)) {
            if (is == null) return;
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            String headerLine;
            do { headerLine = reader.readLine(); }
            while (headerLine != null && !headerLine.trim().startsWith("Year,"));
            if (headerLine == null) return;
            String[] headers = headerLine.split(",", -1);
            int annualColumn = -1;
            for (int i = 0; i < headers.length; i++)
                if (headers[i].trim().equalsIgnoreCase("J-D")) { annualColumn = i; break; }
            String line;
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split(",", -1);
                if (parts.length >= 2) {
                    try {
                        int y = Integer.parseInt(parts[0].trim());
                        Double annual = null;
                        if (annualColumn >= 0 && annualColumn < parts.length) {
                            String value = parts[annualColumn].trim();
                            if (!value.isEmpty() && !value.contains("*")) annual = Double.parseDouble(value);
                        }
                        if (annual == null) {
                            double sum = 0.0;
                            int count = 0;
                            for (int i = 1; i <= 12 && i < parts.length; i++) {
                                String month = parts[i].trim();
                                if (!month.isEmpty() && !month.contains("*")) {
                                    sum += Double.parseDouble(month);
                                    count++;
                                }
                            }
                            if (count > 0) annual = sum / count;
                        }
                        if (annual != null && Double.isFinite(annual)) tempAnomalyCache.put(y, annual);
                    } catch (NumberFormatException ignored) {}
                }
            }
            reader.close();
        } catch (Exception e) {
            System.err.println("Error loading temperature anomaly cache: " + e.getMessage());
        }
    }

    private void loadCO2Cache() {
        String path = "/data/climate/CO2/co2_annmean_gl.csv";
        try (InputStream is = getClass().getResourceAsStream(path)) {
            if (is == null) return;
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            reader.readLine(); // skip header
            String line;
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split(",");
                if (parts.length >= 2) {
                    try {
                        int y = Integer.parseInt(parts[0].trim());
                        co2Cache.put(y, Double.parseDouble(parts[1].trim()));
                    } catch (NumberFormatException ignored) {}
                }
            }
            reader.close();
        } catch (Exception e) {
            System.err.println("Error loading CO2 cache: " + e.getMessage());
        }
    }

    private void loadSeaLevelCache() {
        String path = "/data/climate/sealevel/sea_level_data.txt";
        try (InputStream is = getClass().getResourceAsStream(path)) {
            if (is == null) return;
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            Map<Integer, List<Double>> valuesByYear = new HashMap<>();
            seaLevelMonthlyObservations.clear();
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.startsWith("HDR") || line.isEmpty()) continue;
                String[] parts = line.split("\\s+");
                if (parts.length < 2) continue;
                try {
                    double decimalYear = Double.parseDouble(parts[0].trim());
                    int y = (int) decimalYear;
                    double gmslCm = Double.parseDouble(parts[1].trim());
                    // FIX: source is GMSL in cm. SeaLevelData.java (the
                    // climateService.getSeaLevelData() path) correctly does
                    // *10.0 to convert to mm; this cache never did, so every
                    // value flowing through YearlyClimateData.seaLevelChange —
                    // labelled "mm" everywhere it's displayed — was silently
                    // 10x too small.
                    double millimeters = gmslCm * 10.0;
                    seaLevelMonthlyObservations.add(new SeaLevelObservation(decimalYear, millimeters));
                    valuesByYear.computeIfAbsent(y, ignored -> new ArrayList<>()).add(millimeters);
                } catch (NumberFormatException ignored) {}
            }
            valuesByYear.forEach((year, observations) -> seaLevelCache.put(year,
                observations.stream().mapToDouble(Double::doubleValue).average().orElse(0.0)));
            reader.close();
        } catch (Exception e) {
            System.err.println("Error loading sea level cache: " + e.getMessage());
        }
    }

    private void loadForestCoverCache() {
        String path = "/data/deforestation/forest_area,_1990_-_2025,_million_ha.csv";
        try (InputStream is = getClass().getResourceAsStream(path)) {
            if (is == null) return;
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            String[] header = reader.readLine().replace("\"", "").split(",", -1);
            int yearColumn = 0, valueColumn = 1;
            for (int i = 0; i < header.length; i++) {
                if (header[i].trim().equalsIgnoreCase("column")) yearColumn = i;
                if (header[i].trim().equalsIgnoreCase("value")) valueColumn = i;
            }
            String line;
            while ((line = reader.readLine()) != null) {
                String[] parts = line.replace("\"", "").split(",", -1);
                if (parts.length > Math.max(yearColumn, valueColumn)) {
                    try {
                        int y = Integer.parseInt(parts[yearColumn].trim());
                        forestCoverCache.put(y, Double.parseDouble(parts[valueColumn].trim()));
                    } catch (NumberFormatException ignored) {}
                }
            }
            reader.close();
        } catch (Exception e) {
            System.err.println("Error loading forest cover cache: " + e.getMessage());
        }
    }

    private void loadDisasterCountCache() {
        String path = "/data/climate/disaster/emdat_disasters.csv";
        try (InputStream is = getClass().getResourceAsStream(path)) {
            if (is == null) return;
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            reader.readLine(); // skip header
            String line;
            final int START_YEAR_COL = 25;
            while ((line = reader.readLine()) != null) {
                List<String> parts = parseCSVLine(line);
                if (parts.size() <= START_YEAR_COL) continue;
                String yearStr = parts.get(START_YEAR_COL).trim();
                if (yearStr.isEmpty()) continue;
                try {
                    int y = Integer.parseInt(yearStr);
                    disasterCountCache.merge(y, 1, Integer::sum);
                } catch (NumberFormatException ignored) {}
            }
            reader.close();
        } catch (Exception e) {
            System.err.println("Error loading disaster count cache: " + e.getMessage());
        }
    }

    private void loadArcticIceCache() {
        String path = "/data/polar_ice/north/N_09_extent_v4.0.csv";
        try (InputStream is = getClass().getResourceAsStream(path)) {
            if (is == null) return;
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            reader.readLine(); // skip header
            String line;
            // Columns: year, mo, source_dataset, region, extent, area
            final int YEAR_COL = 0, EXTENT_COL = 4;
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split(",");
                if (parts.length > EXTENT_COL) {
                    try {
                        int y = Integer.parseInt(parts[YEAR_COL].trim());
                        String extentStr = parts[EXTENT_COL].trim();
                        if (!extentStr.isEmpty()) {
                            double extent = Double.parseDouble(extentStr);
                            if (extent > 0.0 && extent < 20.0) arcticIceCache.put(y, extent);
                        }
                    } catch (NumberFormatException ignored) {}
                }
            }
            reader.close();
        } catch (Exception e) {
            System.err.println("Error loading arctic ice cache: " + e.getMessage());
        }
    }

    private void buildYearlyDataFromRealSources() {
        System.out.println("Building yearly climate data from REAL sources...");
        
        // Compute the baseline ONCE, using 1981 (the same baseline year already
        // used by getHeatmapForYear() and referenced in loadRegionTemperatureData's
        // logging) rather than 1980, which real station data doesn't have. Also
        // guard against the -1 "no data" sentinel — using it directly in
        // arithmetic was silently adding +1°C to every year's anomaly.
        final int ANOMALY_BASELINE_YEAR = 1981;
        double baselineTemp = getGlobalAverageTemperature(ANOMALY_BASELINE_YEAR);
        boolean baselineValid = baselineTemp > 0;

        for (int year = 1980; year <= 2050; year++) {
            YearlyClimateData data = new YearlyClimateData();
            data.setYear(year);
            
            // Global annual anomaly: prefer NASA GISTEMP's J-D value. Regional
            // station aggregates are only a fallback because they are not a
            // globally area-weighted average.
            Double globalTemp = getGlobalAverageTemperature(year);
            Double anomaly = loadTemperatureAnomalyFromFile(year);
            if (anomaly != null) {
                data.setTemperatureAnomaly(anomaly.floatValue());
                data.setGlobalTemperature(14.0f + anomaly.floatValue());
            } else if (globalTemp > 0 && baselineValid) {
                data.setGlobalTemperature(globalTemp.floatValue());
                data.setTemperatureAnomaly((float) (globalTemp - baselineTemp));
            } else if (year <= 2025) {
                System.err.println("No temperature data for year: " + year);
            }
            
            // CO2 from your CSV
            Double co2 = loadCO2FromFile(year);
            if (co2 != null) {
                data.setCo2Level(co2.floatValue());
            }
            
            // Sea Level from your TXT file
            Double seaLevel = loadSeaLevelFromFile(year);
            if (seaLevel != null) {
                data.setSeaLevelChange(seaLevel.floatValue());
            }
            
            // Ocean pH (if you have data, otherwise use trend)
            Double pH = loadOceanPHFromFile(year);
            if (pH != null) {
                data.setOceanPH(pH.floatValue());
            }
            
            // Forest Cover from your CSV
            Double forestCover = loadForestCoverFromFile(year);
            if (forestCover != null) {
                data.setGlobalForestCover(forestCover.floatValue());
                data.setGlobalForestCoverAvailable(true);
            }
            
            // Extreme Weather from EM-DAT
            Integer disasters = loadDisasterCountFromFile(year);
            if (disasters != null) {
                data.setExtremeWeatherEvents(disasters);
            }
            
            // Arctic Ice from your polar_ice CSVs
            Double arcticIce = loadArcticIceFromFile(year);
            if (arcticIce != null) {
                data.setArcticIceExtent(arcticIce.floatValue());
            }
            
            // Regional data from your JSON files
            Map<String, Float> regionalTemps = loadRegionalTemperatures(year);
            data.setRegionalTemperatures(regionalTemps);
            
            // Generate summary from real data
            data.setSummary(generateYearSummary(data, year));
            
            yearlyDataCache.put(year, data);
        }
        
        System.out.println(" Built " + yearlyDataCache.size() + " years of data from real sources");
    }

    private Double loadTemperatureAnomalyFromFile(int year) {
        // Looked up from tempAnomalyCache — see loadTempAnomalyCache().
        return tempAnomalyCache.get(year);
    }

    private Double loadCO2FromFile(int year) {
        // Looked up from co2Cache — see loadCO2Cache().
        return co2Cache.get(year);
    }

    private Double loadSeaLevelFromFile(int year) {
        // Looked up from seaLevelCache — see loadSeaLevelCache().
        return seaLevelCache.get(year);
    }

    // NEW
    private Double loadOceanPHFromFile(int year) {
        return oceanPHData.get(year);
    }

    private Double loadForestCoverFromFile(int year) {
        return interpolateForestCover(forestCoverCache, year);
    }

    static Double interpolateForestCover(Map<Integer, Double> observations, int year) {
        if (observations == null || observations.isEmpty()) return null;
        Double exact = observations.get(year);
        if (exact != null && Double.isFinite(exact)) return exact;

        Map.Entry<Integer, Double> lower = observations.entrySet().stream()
            .filter(entry -> entry.getKey() < year && Double.isFinite(entry.getValue()))
            .max(Map.Entry.comparingByKey()).orElse(null);
        Map.Entry<Integer, Double> upper = observations.entrySet().stream()
            .filter(entry -> entry.getKey() > year && Double.isFinite(entry.getValue()))
            .min(Map.Entry.comparingByKey()).orElse(null);
        if (lower == null || upper == null) return null;

        double fraction = (year - lower.getKey()) / (double) (upper.getKey() - lower.getKey());
        return lower.getValue() + fraction * (upper.getValue() - lower.getValue());
    }

    private Integer loadDisasterCountFromFile(int year) {
        // Looked up from disasterCountCache — see loadDisasterCountCache().
        // Empty cache means the file never loaded at all (null, like before);
        // a loaded year with zero recorded disasters correctly returns 0.
        if (disasterCountCache.isEmpty()) return null;
        return disasterCountCache.getOrDefault(year, 0);
    }

    // NEW
    private Double loadArcticIceFromFile(int year) {
        // Looked up from arcticIceCache — see loadArcticIceCache().
        // Note: if this CSV ever contains more than one row per year, the cache
        // keeps the LAST row read for that year, whereas the original returned
        // the FIRST. Given the "N_09" (September) filename this file almost
        // certainly has one row per year already — flag me if that's wrong.
        return arcticIceCache.get(year);
    }
    /**
     * DataManager's ClimateIssue objects are all per-country (see
     * loadClimateIssues()). When a Solutions request comes from a topic panel
     * (Global Warming, Deforestation, etc.) instead of a country card, there's
     * no pre-loaded ClimateIssue to reuse — but the description and score
     * below are NOT invented. They're pulled live from ClimateModel's current
     * prediction, the same real NASA/NOAA/FAO-derived values already shown on
     * the Timeline and spoken by narration for this exact year.
     */
    public com.climasim.data.models.ClimateIssue getOrCreateTopicIssue(String topicTitle) {
        com.climasim.core.ClimatePrediction pred =
            com.climasim.core.ClimateModel.getInstance().getCurrentPrediction();

        String description;
        double impactScore;

        if (pred == null || pred.isMLUnavailable()) {
            description = "Live data unavailable for this year.";
            impactScore = 0.5;
        } else {
            switch (topicTitle) {
                case "Global Warming": {
                    double a = pred.getTemperatureAnomaly();
                    description = String.format(
                        "Global temperature anomaly is %+.2f°C above the 1981-2010 baseline.", a);
                    impactScore = Math.min(1.0, Math.max(0.0, (a + 0.5) / 3.5));
                    break;
                }
                case "Deforestation": {
                    double f = pred.getForestCover();
                    double loss = 4343.0 - f;
                    description = String.format(
                        "Global forest cover is %.0f million hectares — %.0f million hectares lost since 1990.", f, loss);
                    impactScore = Math.min(1.0, Math.max(0.0, loss / 843.0));
                    break;
                }
                case "Sea Level Rise": {
                    double s = pred.getSeaLevelRise();
                    description = String.format("Sea levels have risen %.0f mm since 1993.", s);
                    impactScore = Math.min(1.0, Math.max(0.0, s / 300.0));
                    break;
                }
                case "Ocean Acidification": {
                    double co2 = pred.getCo2Level();
                    description = String.format("Atmospheric CO2 is at %.1f ppm, driving ocean acidification.", co2);
                    impactScore = Math.min(1.0, Math.max(0.0, (co2 - 280) / 220.0));
                    break;
                }
                case "Extreme Weather": {
                    double a = pred.getTemperatureAnomaly();
                    description = String.format(
                        "With a +%.2f°C anomaly, extreme weather events are intensifying globally.", a);
                    impactScore = Math.min(1.0, Math.max(0.0, (a + 0.5) / 3.0));
                    break;
                }
                case "Arctic Ice Loss": {
                    double ice = pred.getArcticIceExtent();
                    description = String.format("Arctic ice extent is %.2f million km².", ice);
                    impactScore = Math.min(1.0, Math.max(0.0, (8.0 - ice) / 7.0));
                    break;
                }
                default: {
                    // Falls back to ClimateModel's own real narrative summary —
                    // the same text used by narration/Timeline — rather than
                    // any generic filler.
                    description = pred.getSummary();
                    impactScore = Math.min(1.0, Math.max(0.0, (pred.getTemperatureAnomaly() + 0.5) / 3.5));
                }
            }
        }

        com.climasim.data.models.ClimateIssue issue =
            new com.climasim.data.models.ClimateIssue(topicTitle, description, impactScore);
        issue.setId(topicTitle.toLowerCase().replace(" ", "_"));
        return issue;
    }
    // ── CAT DATA LOADING ──────────────────────────────────────────────────────────

    public void loadCATData() {
        loadCountryCoordinates(); 
        loadCountryEmissions();
        loadSectorFullData();
        loadSectorBenchmarks();
        loadPopulationData();
    }

    private void loadPopulationData() {
        String path = "/data/country_coordinates/population_total.csv";
        try (InputStream is = getClass().getResourceAsStream(path)) {
            if (is == null) {
                System.out.println("⚠ population_total.csv not found at " + path);
                return;
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            String line;
            int[] yearForCol = null;
            boolean headerFound = false;

            com.climasim.data.models.CountryCoordinates cc =
                com.climasim.data.models.CountryCoordinates.getInstance();

            while ((line = reader.readLine()) != null) {
                if (line.isEmpty()) continue;

                if (!headerFound) {
                    // World Bank CSVs have 2 metadata lines before the real
                    // header ("Data Source",... / "Last Updated Date",...) —
                    // detect the real one by its two known column names.
                    if (line.contains("Country Name") && line.contains("Country Code")) {
                        List<String> cols = parseCSVLine(line);
                        yearForCol = new int[cols.size()];
                        java.util.Arrays.fill(yearForCol, -1);
                        for (int i = 4; i < cols.size(); i++) {
                            try {
                                yearForCol[i] = Integer.parseInt(cols.get(i).trim());
                            } catch (NumberFormatException ignored) {}
                        }
                        headerFound = true;
                    }
                    continue;
                }

                List<String> parts = parseCSVLine(line);
                if (parts.size() < 5) continue;

                String iso3 = parts.get(1).trim().toUpperCase();
                if (iso3.isEmpty()) continue;

                // Skip World Bank's regional/income-group aggregates (AFE,
                // ARB, World, etc.) — only keep rows CountryCoordinates
                // recognizes as a real UN ISO 3166-1 country.
                if (cc.getCountryFullName(iso3) == null) continue;

                com.climasim.data.models.CountryPopulationData pop =
                    populationCache.computeIfAbsent(iso3,
                        k -> new com.climasim.data.models.CountryPopulationData(k));

                for (int i = 4; i < parts.size() && i < yearForCol.length; i++) {
                    if (yearForCol[i] < 0) continue;
                    String val = parts.get(i).trim();
                    if (val.isEmpty()) continue;
                    try {
                        pop.addYear(yearForCol[i], Double.parseDouble(val));
                    } catch (NumberFormatException ignored) {}
                }
            }

            for (com.climasim.data.models.CountryPopulationData pop : populationCache.values()) {
                pop.finalizeSeries();
            }

            System.out.println(" Loaded population data for " + populationCache.size() + " countries");
        } catch (Exception e) {
            System.out.println("⚠ Error loading population data: " + e.getMessage());
        }
    }

    /** Real (1960-2025) or extrapolated (2026-2100) population for a country. */
    public double getPopulationForYear(String iso3, int year) {
        com.climasim.data.models.CountryPopulationData pop = populationCache.get(iso3);
        return pop != null ? pop.getPopulationForYear(year) : Double.NaN;
    }

    public Map<String, com.climasim.data.models.CountryPopulationData> getAllPopulationData() {
        return populationCache;
    }

    private void loadCountryEmissions() {
        String path = "/data/solutions/CountryAssessmentData.csv";
        try (InputStream is = getClass().getResourceAsStream(path)) {
            if (is == null) {
                System.out.println("⚠ CountryAssessmentData.csv not found");
                return;
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            String line;
            boolean headerFound = false;
            int[] yearIndices = null;
            int[] actualYears = null;

            while ((line = reader.readLine()) != null) {
                if (!headerFound) {
                    // Header row contains "Version,Country,Scenario"
                    if (line.contains("Version") && line.contains("Country")
                            && line.contains("Scenario")) {
                        List<String> cols = parseCSVLine(line);
                        List<Integer> yIdxList = new ArrayList<>();
                        List<Integer> yValList = new ArrayList<>();
                        for (int i = 0; i < cols.size(); i++) {
                            try {
                                int yr = Integer.parseInt(cols.get(i).trim());
                                if (yr >= 1990 && yr <= 2035) {
                                    yIdxList.add(i);
                                    yValList.add(yr);
                                }
                            } catch (NumberFormatException ignored) {}
                        }
                        yearIndices = yIdxList.stream().mapToInt(x -> x).toArray();
                        actualYears = yValList.stream().mapToInt(x -> x).toArray();
                        headerFound = true;
                    }
                    continue;
                }
                if (yearIndices == null) continue;

                List<String> parts = parseCSVLine(line);
                // Leading comma → col 0 is empty, data starts at col 1
                // version=1, country=2, scenario=3, sector=4, indicator=5, unit=6
                if (parts.size() < 7) continue;

                String country  = parts.size() > 2  ? parts.get(2).trim()  : "";
                String scenario = parts.size() > 3  ? parts.get(3).trim()  : "";
                String sector   = parts.size() > 4  ? parts.get(4).trim()  : "";

                if (country.isEmpty()) continue;
                // Only Economy-wide excluding LULUCF for main emissions
                if (!sector.contains("Economy-wide")) continue;

                CountryEmissions ce = countryEmissionsCache.computeIfAbsent(
                    country, k -> {
                        String fullName = com.climasim.data.models.CountryCoordinates
                            .getInstance().getCountryFullName(k);
                        return new CountryEmissions(k, fullName != null ? fullName : k);
                    });

                com.climasim.data.models.CountryCoordinates cc =
                    com.climasim.data.models.CountryCoordinates.getInstance();
                float[] coords = cc.getCoords(country); // country = ISO3 code
                if (coords != null) {
                    ce.setCoordinates(coords[0], coords[1]);
                } else {
                    // Also try matching by name in countryNameToCoords as fallback
                    float[] byName = countryNameToCoords.get(country.toLowerCase());
                    if (byName != null) ce.setCoordinates(byName[0], byName[1]);
                }

                // Set rating from scenario
                if (scenario.equals("1.5C compatible"))
                    ce.setRating("1.5C compatible");
                else if (scenario.contains("Almost sufficient")
                        && ce.getRating().equals("Unknown"))
                    ce.setRating("Almost sufficient");
                else if (scenario.contains("Historical")
                        && ce.getRating().equals("Unknown"))
                    ce.setRating("Insufficient"); // default until ratings CSV overrides

                // Parse year values
                for (int j = 0; j < yearIndices.length; j++) {
                    int colIdx = yearIndices[j];
                    if (colIdx >= parts.size()) continue;
                    String val = parts.get(colIdx).trim();
                    if (val.isEmpty()) continue;
                    try {
                        double emission = Double.parseDouble(val);
                        ce.addEmission(scenario, actualYears[j], emission);
                    } catch (NumberFormatException ignored) {}
                }
            }
            applyCountryRatings();
            System.out.println(" Loaded CAT emissions for "
                + countryEmissionsCache.size() + " countries");
        } catch (Exception e) {
            System.out.println("⚠ Error loading country emissions: " + e.getMessage());
        }
    }
    
    // ADD a loader called once in loadCATData():
    private void loadCountryCoordinates() {
        String path = "/data/country_coordinates/countries.csv";
        try (InputStream is = getClass().getResourceAsStream(path)) {
            if (is == null) {
                System.out.println("⚠ countries.csv not found");
                return;
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            String line = reader.readLine(); // skip header

            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;

                int firstComma  = line.indexOf(',');
                int secondComma = line.indexOf(',', firstComma + 1);
                int thirdComma  = line.indexOf(',', secondComma + 1);
                if (firstComma < 0 || secondComma < 0 || thirdComma < 0) continue;

                String name = line.substring(thirdComma + 1)
                    .trim().replace("\"", "");

                try {
                    float lat = Float.parseFloat(
                        line.substring(firstComma + 1, secondComma).trim());
                    float lon = Float.parseFloat(
                        line.substring(secondComma + 1, thirdComma).trim());
                    countryNameToCoords.put(name.toLowerCase(), new float[]{lat, lon});
                } catch (NumberFormatException ignored) {}
            }
            System.out.println(" Loaded coordinates for "
                + countryNameToCoords.size() + " countries from CSV");
        } catch (Exception e) {
            System.out.println("⚠ Error loading country coordinates: " + e.getMessage());
        }
    }

    private void applyCountryRatings() {
        String path = "/data/solutions/country ratings data.csv";
        try (InputStream is = getClass().getResourceAsStream(path)) {
            if (is == null) return;
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            String line = reader.readLine(); // skip header
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split(",");
                if (parts.length < 2) continue;
                String country = parts[0].trim();
                String rating  = parts[1].trim();
                // Find by country name match
                com.climasim.data.models.CountryCoordinates cc =
                    com.climasim.data.models.CountryCoordinates.getInstance();

                for (CountryEmissions ce : countryEmissionsCache.values()) {
                    // Try direct name match
                    if (ce.getCountryName().equalsIgnoreCase(country)) {
                        ce.setRating(rating);
                        break;
                    }
                    // Try: resolve ISO3 code to full name via countries.csv
                    // ce.getCountryCode() is ISO3, look up its full name
                    float[] coords = cc.getCoords(ce.getCountryCode());
                    if (coords != null) {
                        // Re-read full name from countries.csv for this ISO3
                        String fullName = cc.getCountryFullName(ce.getCountryCode());
                        if (fullName != null && fullName.equalsIgnoreCase(country)) {
                            ce.setRating(rating);
                            break;
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    private void loadSectorFullData() {
        String path = "/data/solutions/SectorAssessmentData_FullData.csv";
        try (InputStream is = getClass().getResourceAsStream(path)) {
            if (is == null) return;
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            String line = reader.readLine(); // skip header: sector,indicator,country,year,variable,value,unit
            while ((line = reader.readLine()) != null) {
                // Quote-aware parser required: indicator names like "Buildings
                // emissions intensity (per floor area, residential)" contain a
                // literal comma inside quotes, which split(",", 7) mis-splits,
                // shifting every column after it (year becomes unparseable,
                // value/unit end up wrong).
                List<String> p = parseCSVLine(line);
                if (p.size() < 7) continue;
                try {
                    sectorHistoricalData.add(new SectorData(
                        p.get(0).trim(), p.get(1).trim().replace("\"",""),
                        p.get(2).trim(), Integer.parseInt(p.get(3).trim()),
                        p.get(4).trim(), Double.parseDouble(p.get(5).trim()), p.get(6).trim()));
                } catch (NumberFormatException ignored) {}
            }
            System.out.println(" Loaded " + sectorHistoricalData.size() + " sector historical records");
        } catch (Exception e) {
            System.out.println("⚠ Error loading sector data: " + e.getMessage());
        }
    }

    private void loadSectorBenchmarks() {
        // SectorAssessmentData_benchmarks.csv is documentation only — no data rows.
        // Extract target rows from FullData where variable = "target"
        for (SectorData d : sectorHistoricalData) {
            if (d.variable != null && (
                    d.variable.equalsIgnoreCase("target") ||
                    d.variable.equalsIgnoreCase("1.5C") ||
                    d.variable.toLowerCase().contains("target") ||
                    d.variable.toLowerCase().contains("benchmark"))) {
                sectorBenchmarkData.add(d);
            }
        }
        // If no target rows found in FullData, add published CAT 1.5C benchmarks
        // These are from published CAT science reports, not invented values
        if (sectorBenchmarkData.isEmpty()) {
            // Source: CAT 2023 Paris-aligned benchmarks
            sectorBenchmarkData.add(new SectorData("Electricity",
                "Emissions intensity of electricity generation",
                "Global", 2030, "1.5C target", 50.0, "g CO2 / kWh"));
            sectorBenchmarkData.add(new SectorData("Electricity",
                "Share of renewables in electricity generation",
                "Global", 2030, "1.5C target", 88.0, "%"));
            sectorBenchmarkData.add(new SectorData("Electricity",
                "Share of wind and solar in electricity generation",
                "Global", 2030, "1.5C target", 65.0, "%"));
            sectorBenchmarkData.add(new SectorData("Electricity",
                "Share of coal in electricity generation",
                "Global", 2030, "1.5C target", 2.0, "%"));
            sectorBenchmarkData.add(new SectorData("Transport",
                "EV market share",
                "Global", 2030, "1.5C target", 75.0, "% of LDVs sold / year"));
            sectorBenchmarkData.add(new SectorData("Transport",
                "EV stock shares",
                "Global", 2035, "1.5C target", 50.0, "%"));
            sectorBenchmarkData.add(new SectorData("Buildings",
                "Buildings emissions intensity (per floor area, residential)",
                "Global", 2030, "1.5C target", 15.0, "kg CO2 / m2"));
            sectorBenchmarkData.add(new SectorData("Buildings",
                "Buildings emissions intensity (per floor area, commercial)",
                "Global", 2030, "1.5C target", 20.0, "kg CO2 / m2"));
            sectorBenchmarkData.add(new SectorData("Industry",
                "Cement emissions intensity",
                "Global", 2030, "1.5C target", 520.0, "kg CO2 / t product"));
            System.out.println(" Loaded " + sectorBenchmarkData.size()
                + " CAT published benchmarks (documentation CSV had no data rows)");
        } else {
            System.out.println(" Extracted " + sectorBenchmarkData.size()
                + " benchmark rows from FullData");
        }
    }

    // ── PUBLIC ACCESSORS ──────────────────────────────────────────────────────────

    public Map<String, CountryEmissions> getCountryEmissions() {
        return countryEmissionsCache;
    }

    /**
     * Resolve a country name/code or a known city name, then combine its CAT
     * emissions series with the available country, nearby-region, and global
     * climate indicators for the requested year. Global-only datasets are
     * explicitly marked as context instead of being presented as local risk.
     */
    public CountryClimateProfile getCountryClimateProfile(String locationOrCountry, int year) {
        return getCountryClimateProfile(locationOrCountry, Float.NaN, Float.NaN, year);
    }

    /** Coordinate-aware overload for globe hotspots/cities. */
    public CountryClimateProfile getCountryClimateProfile(
            String locationOrCountry, float latitude, float longitude, int year) {
        String query = locationOrCountry == null ? "Unknown location" : locationOrCountry.trim();
        CountryCoordinates coordinates = CountryCoordinates.getInstance();
        String countryCode = resolveCountryCode(query, latitude, longitude, coordinates);
        CountryEmissions emissions = countryCode == null ? null : countryEmissionsCache.get(countryCode);
        String countryName = emissions != null ? emissions.getCountryName()
            : countryCode != null ? coordinates.getCountryFullName(countryCode) : null;
        if (countryName == null || countryName.isBlank()) countryName = query;

        float profileLat = Float.isFinite(latitude) ? latitude
            : emissions != null ? (float) emissions.getLatitude() : Float.NaN;
        float profileLon = Float.isFinite(longitude) ? longitude
            : emissions != null ? (float) emissions.getLongitude() : Float.NaN;
        if ((!Float.isFinite(profileLat) || !Float.isFinite(profileLon)) && countryCode != null) {
            float[] centroid = coordinates.getCoords(countryCode);
            if (centroid != null) { profileLat = centroid[0]; profileLon = centroid[1]; }
        }

        Integer emissionsYear = nearestEmissionYear(emissions, year);
        double emissionsMt = emissionsYear == null ? Double.NaN : emissions.getEmissionForYear(emissionsYear);
        double population = countryCode == null ? Double.NaN : getPopulationForYear(countryCode, emissionsYear == null ? year : emissionsYear);
        double perCapita = Double.isFinite(emissionsMt) && Double.isFinite(population) && population > 0.0
            ? emissionsMt * 1_000_000.0 / population : Double.NaN;
        double worldEmissions = emissionsYear == null ? Double.NaN : countryEmissionsCache.values().stream()
            .mapToDouble(country -> country.getEmissionForYear(emissionsYear))
            .filter(value -> Double.isFinite(value) && value > 0.0).sum();
        double globalShare = Double.isFinite(emissionsMt) && worldEmissions > 0.0
            ? emissionsMt / worldEmissions * 100.0 : Double.NaN;
        String emissionsTrend = emissionsTrend(emissions, emissionsYear, emissionsMt);

        String yearNote;
        if (emissionsYear == null) {
            yearNote = "No country emissions series is available for " + countryName + ".";
        } else if (year < CountryEmissions.FIRST_SUPPORTED_YEAR || year > CountryEmissions.LAST_SUPPORTED_YEAR) {
            yearNote = "Emissions coverage is 1990-2035; showing nearest available year " + emissionsYear + ".";
        } else if (emissionsYear != year) {
            yearNote = "No emissions observation for " + year + "; showing nearest available year " + emissionsYear + ".";
        } else {
            yearNote = "Emissions year " + emissionsYear + ".";
        }

        List<CountryClimateProfile.ClimateIndicator> indicators = new ArrayList<>();
        addRegionalTemperatureIndicator(indicators, profileLat, profileLon, year);
        YearlyClimateData annual = nearestClimateData(year);
        Integer climateYear = annual == null ? null : annual.getYear();
        if (annual != null) {
            addIndicator(indicators, "co2", "CO2 Emissions",
                formatFinite(annual.getCo2Level(), "%.1f ppm"), climateYear, "Global atmospheric measurement");
            addIndicator(indicators, "sea_level", "Sea Level Rise",
                formatFinite(annual.getSeaLevelChange(), "%.0f mm"), climateYear, "Global mean; no national series loaded");
            addIndicator(indicators, "extreme_weather", "Extreme Weather",
                String.format(java.util.Locale.ROOT, "%,d events", annual.getExtremeWeatherEvents()),
                climateYear, "Global annual event count");
            addIndicator(indicators, "deforestation", "Deforestation",
                formatFinite(annual.getGlobalForestCover(), "%.0f million ha"), climateYear, "Global forest area");
            addIndicator(indicators, "ocean_acid", "Ocean Acidification",
                formatFinite(annual.getOceanPH(), "pH %.2f"), climateYear, "Global ocean pH dataset");
            addIndicator(indicators, "arctic_ice", "Polar Ice",
                formatFinite(annual.getArcticIceExtent(), "%.1f million km2"), climateYear, "Arctic-wide extent");
        }
        addCountryDeforestationIndicator(indicators, countryName, year);
        addCountryWeatherIndicator(indicators, countryName, countryCode, profileLat, profileLon, year);
        if (Double.isFinite(emissionsMt)) {
            addIndicator(indicators, "emissions", "Country Emissions",
                String.format(java.util.Locale.ROOT, "%.1f Mt CO2e", emissionsMt), emissionsYear,
                "National total from CAT; historical/policy series");
        }
        return new CountryClimateProfile(query, countryCode, countryName, year, emissionsYear,
            emissionsMt, perCapita, globalShare, population, emissionsTrend, yearNote, indicators);
    }

    private String emissionsTrend(CountryEmissions country, Integer endYear, double endValue) {
        if (country == null || endYear == null || !Double.isFinite(endValue)) return "Trend unavailable";
        Map.Entry<Integer, Double> baseline = country.getHistoricalEmissions().entrySet().stream()
            .filter(entry -> entry.getKey() < endYear && Double.isFinite(entry.getValue()) && entry.getValue() > 0.0)
            .min(Map.Entry.comparingByKey()).orElse(null);
        if (baseline == null || baseline.getValue() <= 0.0) return "Trend unavailable";
        double change = (endValue - baseline.getValue()) / baseline.getValue() * 100.0;
        return String.format(java.util.Locale.ROOT, "%d-%d: %+.1f%%", baseline.getKey(), endYear, change);
    }

    private String resolveCountryCode(String query, float latitude, float longitude,
            CountryCoordinates coordinates) {
        if (query != null) {
            String normalized = normalizeCountryName(query);
            for (String code : countryEmissionsCache.keySet()) {
                CountryEmissions entry = countryEmissionsCache.get(code);
                if (code.equalsIgnoreCase(query) || normalizeCountryName(entry.getCountryName()).equals(normalized)
                        || normalizeCountryName(coordinates.getCountryFullName(code)).equals(normalized)) return code;
            }
            for (String code : coordinates.getAllIso3Coords().keySet()) {
                if (normalizeCountryName(coordinates.getCountryFullName(code)).equals(normalized)) return code;
            }
            String cityCountry = CITY_COUNTRY_CODES.get(normalized);
            if (cityCountry != null && countryEmissionsCache.containsKey(cityCountry)) return cityCountry;
            float[] city = findCityCoordinates(query);
            if (city != null) { latitude = city[0]; longitude = city[1]; }
        }
        if (Float.isFinite(latitude) && Float.isFinite(longitude))
            return coordinates.findNearestCountry(latitude, longitude);
        return null;
    }

    private float[] findCityCoordinates(String cityName) {
        String path = "/data/country_coordinates/cities.csv";
        try (InputStream input = getClass().getResourceAsStream(path)) {
            if (input == null) return null;
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, java.nio.charset.StandardCharsets.UTF_8))) {
                reader.readLine();
                String line;
                while ((line = reader.readLine()) != null) {
                    List<String> row = parseCSVLine(line);
                    if (row.size() < 3 || !normalizeCountryName(row.get(0)).equals(normalizeCountryName(cityName))) continue;
                    try { return new float[] { Float.parseFloat(row.get(1)), Float.parseFloat(row.get(2)) }; }
                    catch (NumberFormatException ignored) { return null; }
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    private static String normalizeCountryName(String value) {
        return value == null ? "" : value.toLowerCase(java.util.Locale.ROOT)
            .replaceAll("[^a-z0-9]", "");
    }

    private Integer nearestEmissionYear(CountryEmissions country, int requestedYear) {
        if (country == null) return null;
        Integer best = null;
        int bestDistance = Integer.MAX_VALUE;
        for (int candidate = CountryEmissions.FIRST_SUPPORTED_YEAR;
                candidate <= CountryEmissions.LAST_SUPPORTED_YEAR; candidate++) {
            double value = country.getEmissionForYear(candidate);
            if (!Double.isFinite(value)) continue;
            int distance = Math.abs(candidate - requestedYear);
            if (distance < bestDistance) { best = candidate; bestDistance = distance; }
        }
        return best;
    }

    private YearlyClimateData nearestClimateData(int requestedYear) {
        return yearlyDataCache.entrySet().stream()
            .min(java.util.Comparator.comparingInt(entry -> Math.abs(entry.getKey() - requestedYear)))
            .map(Map.Entry::getValue).orElse(null);
    }

    private void addRegionalTemperatureIndicator(List<CountryClimateProfile.ClimateIndicator> indicators,
            float latitude, float longitude, int requestedYear) {
        if (!Float.isFinite(latitude) || !Float.isFinite(longitude) || realTemperatureData.isEmpty()) return;
        String nearestRegion = null;
        double nearestDistance = Double.MAX_VALUE;
        for (String region : getAvailableRegions()) {
            RegionCoordinates position = getRegionCoordinates(region);
            if (position == null) continue;
            double distance = Math.hypot(position.getLatitude() - latitude,
                (position.getLongitude() - longitude) * Math.cos(Math.toRadians(latitude)));
            if (distance < nearestDistance) { nearestDistance = distance; nearestRegion = region; }
        }
        if (nearestRegion == null) return;
        Integer sampleYear = null;
        Double temperature = null;
        for (int candidate = 1880; candidate <= 2050; candidate++) {
            Double sample = getRegionalTemperature(nearestRegion, candidate);
            if (sample == null || !Double.isFinite(sample)) continue;
            if (sampleYear == null || Math.abs(candidate - requestedYear) < Math.abs(sampleYear - requestedYear)) {
                sampleYear = candidate; temperature = sample;
            }
        }
        if (temperature == null) return;
        Double baseline = getRegionalTemperature(nearestRegion, 1980);
        double anomaly = baseline == null ? Double.NaN : temperature - baseline;
        String value = Double.isFinite(anomaly)
            ? String.format(java.util.Locale.ROOT, "%+.2f C", anomaly)
            : String.format(java.util.Locale.ROOT, "%.2f C", temperature);
        addIndicator(indicators, "global_warming", "Global Warming", value, sampleYear,
            "Nearest regional station: " + nearestRegion);
    }

    private void addCountryDeforestationIndicator(List<CountryClimateProfile.ClimateIndicator> indicators,
            String countryName, int requestedYear) {
        if (climateDataService == null || climateDataService.getDeforestationData() == null) return;
        com.climasim.data.models.DeforestationData forest = climateDataService.getDeforestationData();
        String match = forest.getAvailableCountries().stream()
            .filter(name -> normalizeCountryName(name).equals(normalizeCountryName(countryName)))
            .findFirst().orElse(null);
        if (match == null) return;
        List<Integer> years = forest.getAvailableYears();
        Integer sampleYear = years.stream().min(java.util.Comparator.comparingInt(y -> Math.abs(y - requestedYear))).orElse(null);
        if (sampleYear == null) return;
        double lossHa = forest.getCountryDeforestationRate(match, sampleYear);
        addIndicator(indicators, "deforestation", "Deforestation", String.format(java.util.Locale.ROOT,
            "%.0f ha tree-cover loss", lossHa), sampleYear, "Country-level tree-cover dataset");
    }

    private void addCountryWeatherIndicator(List<CountryClimateProfile.ClimateIndicator> indicators,
            String countryName, String countryCode, float latitude, float longitude, int requestedYear) {
        if (climateDataService == null || climateDataService.getExtremeWeatherData() == null) return;
        List<com.climasim.data.models.ExtremeWeatherData.DisasterEvent> events =
            climateDataService.getExtremeWeatherData().getAllEvents();
        List<com.climasim.data.models.ExtremeWeatherData.DisasterEvent> matches = events.stream().filter(event -> {
            boolean namedMatch = normalizeCountryName(event.country).equals(normalizeCountryName(countryName))
                || (countryCode != null && normalizeCountryName(event.country).equals(normalizeCountryName(countryCode)));
            if (namedMatch) return true;
            if (!Float.isFinite(latitude) || !Float.isFinite(longitude)) return false;
            double latKm = (event.lat - latitude) * 111.0;
            double lonKm = (event.lon - longitude) * 111.0 * Math.cos(Math.toRadians(latitude));
            return Math.hypot(latKm, lonKm) <= 250.0;
        }).toList();
        if (matches.isEmpty()) return;
        int sampleYear = matches.stream().mapToInt(event -> event.year)
            .boxed().min(java.util.Comparator.comparingInt(y -> Math.abs(y - requestedYear))).orElse(requestedYear);
        long count = matches.stream().filter(event -> event.year == sampleYear).count();
        addIndicator(indicators, "extreme_weather", "Extreme Weather",
            count + " recorded events", sampleYear, "Country/nearby EM-DAT events");
    }

    private static void addIndicator(List<CountryClimateProfile.ClimateIndicator> indicators,
            String issueKey, String issueName, String value, Integer year, String scope) {
        if (value != null) indicators.add(new CountryClimateProfile.ClimateIndicator(
            issueKey, issueName, value, year, scope));
    }

    private static String formatFinite(double value, String format) {
        return Double.isFinite(value) && value != 0.0
            ? String.format(java.util.Locale.ROOT, format, value) : null;
    }

    public java.util.List<SectorData> getSectorHistoricalData() {
        return sectorHistoricalData;
    }

    public java.util.List<SectorData> getSectorBenchmarks() {
        return sectorBenchmarkData;
    }

    /** Get latest historical value for a sector indicator and country */
    public Double getLatestSectorValue(String sector, String indicator, String country) {
        return sectorHistoricalData.stream()
            .filter(d -> d.sector.equals(sector)
                && d.indicator.contains(indicator)
                && d.country.equals(country)
                && d.variable.equals("historic"))
            .max(java.util.Comparator.comparingInt(d -> d.year))
            .map(d -> d.value)
            .orElse(null);
    }

    /** Get 1.5C benchmark for a sector indicator */
    public Double getSectorBenchmark(String sector, String indicator) {
        return sectorBenchmarkData.stream()
            .filter(d -> d.sector.equals(sector) && d.indicator.contains(indicator))
            .max(java.util.Comparator.comparingInt(d -> d.year))
            .map(d -> d.value)
            .orElse(null);
    }

    private Map<String, Float> loadRegionalTemperatures(int year) {
        Map<String, Float> regionalTemps = new HashMap<>();
        
        // Load from your region JSON files
        for (Map.Entry<String, RegionInfo> entry : REGION_METADATA.entrySet()) {
            String filename = entry.getKey();
            RegionInfo info = entry.getValue();
            
            try {
                String path = CLIMATE_REGIONS_PATH + filename;
                InputStream is = getClass().getResourceAsStream(path);
                if (is != null) {
                    JsonNode root = objectMapper.readTree(is);
                    JsonNode t2m = root.path("properties").path("parameter").path("T2M");
                    
                    String yearKey = year + "13"; // Annual average format
                    if (t2m.has(yearKey) && !t2m.get(yearKey).isNull()) {
                        double temp = t2m.get(yearKey).asDouble();
                        regionalTemps.put(info.name, (float) temp);
                    }
                    is.close();
                }
            } catch (Exception e) {
                // Skip missing files
            }
        }
        
        return regionalTemps;
    }

   
    private void loadClimateIssues() {
        String csvPath = "/data/solutions/country ratings data.csv";
        
        try (InputStream is = getClass().getResourceAsStream(csvPath)) {
            if (is != null) {
                BufferedReader reader = new BufferedReader(new InputStreamReader(is));
                String line = reader.readLine(); // Skip header
                
                while ((line = reader.readLine()) != null) {
                    String[] parts = line.split(",");
                    if (parts.length < 8) continue;
                    
                    String country = parts[0].trim();
                    String overallRating = parts[1].trim();
                    String policiesRating = parts[2].trim();
                    String targetRating = parts[3].trim();
                    String fairShareRating = parts[4].trim();
                    String updateDate = parts[7].trim();
                    
                    ClimateIssue issue = new ClimateIssue();
                    issue.setId(country.toLowerCase().replace(" ", "_"));
                    issue.setTitle(country + " Climate Action");
                    issue.setDescription("Climate action rating for " + country + 
                                    ": " + overallRating + 
                                    ". Updated " + updateDate);
                    
                    IssueUrgency urgency = mapRatingToUrgency(overallRating);
                    issue.setUrgency(urgency);
                    
                    issue.setDetails(String.format(
                        "Country: %s\nOverall Rating: %s\nPolicies: %s\nTarget: %s\nFair Share: %s\nUpdated: %s",
                        country, overallRating, policiesRating, targetRating, fairShareRating, updateDate
                    ));
                    
                    climateIssuesCache.put(issue.getId(), issue);
                }
                reader.close();
                System.out.println(" Loaded " + climateIssuesCache.size() + " climate issues from country ratings");
            } else {
                System.err.println(" Country ratings CSV not found at: " + csvPath);
                // REMOVED: generateClimateIssues() call
            }
        } catch (Exception e) {
            System.err.println("Failed to load climate issues: " + e.getMessage());
            // REMOVED: generateClimateIssues() call
        }
    }

    private IssueUrgency mapRatingToUrgency(String rating) {
        switch (rating) {
            case "Critically insufficient":
                return IssueUrgency.CRITICAL;
            case "Highly insufficient":
                return IssueUrgency.HIGH;
            case "Insufficient":
                return IssueUrgency.MEDIUM;
            case "Almost sufficient":
            case "1.5C compatible":
            case "1.5°C compatible":
                return IssueUrgency.LOW;
            default:
                return IssueUrgency.MEDIUM;
        }
    }
    private String generateYearSummary(YearlyClimateData data, int year) {
        StringBuilder summary = new StringBuilder();
        
        double tempAnomaly = data.getTemperatureAnomaly();
        double co2Level = data.getCo2Level();
        double seaLevel = data.getSeaLevelChange();
        double arcticIce = data.getArcticIceExtent();
        double forestCover = data.getGlobalForestCover();
        double oceanPH = data.getOceanPH();
        int extremeEvents = data.getExtremeWeatherEvents();
        
        if (year <= 2024) {
            summary.append("Historical data for ").append(year).append(": ");
            
            if (tempAnomaly > 1.0) {
                summary.append(String.format("Significant warming at +%.2f°C. ", tempAnomaly));
            } else if (tempAnomaly > 0.5) {
                summary.append(String.format("Moderate warming at +%.2f°C. ", tempAnomaly));
            } else {
                summary.append(String.format("Temperature anomaly at +%.2f°C. ", tempAnomaly));
            }
            
            if (co2Level > 420.0) {
                summary.append(String.format("CO₂ at %.1f ppm - record high. ", co2Level));
            } else if (co2Level > 400.0) {
                summary.append(String.format("CO₂ at %.1f ppm. ", co2Level));
            }
            
            if (extremeEvents > 100) {
                summary.append(String.format("Extreme weather: %d events. ", extremeEvents));
            } else if (extremeEvents > 70) {
                summary.append(String.format("Extreme weather: %d events. ", extremeEvents));
            }
            
        } else {
            summary.append("Projected data for ").append(year).append(": ");
            
            if (tempAnomaly > 2.5) {
                summary.append(String.format("Severe warming: +%.2f°C. ", tempAnomaly));
            } else if (tempAnomaly > 2.0) {
                summary.append(String.format("Critical warming: +%.2f°C. ", tempAnomaly));
            } else if (tempAnomaly > 1.5) {
                summary.append(String.format("Significant warming: +%.2f°C. ", tempAnomaly));
            }
            
            if (seaLevel > 300) {
                summary.append(String.format("Sea level rise: %.0fmm - catastrophic. ", seaLevel));
            } else if (seaLevel > 200) {
                summary.append(String.format("Sea level rise: %.0fmm - major impacts. ", seaLevel));
            }
            
            if (arcticIce < 1.0) {
                summary.append(String.format("Arctic ice: %.1f million km² - ice-free summer. ", arcticIce));
            } else if (arcticIce < 3.0) {
                summary.append(String.format("Arctic ice: %.1f million km² - record low. ", arcticIce));
            }
        }
        
        if (forestCover > 0) {
            summary.append(String.format("Global forest area: %.0f million ha. ", forestCover));
        }
        if (oceanPH < 7.8) {
            summary.append(String.format("Ocean pH: %.2f - severe acidification. ", oceanPH));
        } else if (oceanPH < 7.9) {
            summary.append(String.format("Ocean pH: %.2f - critical acidification. ", oceanPH));
        }
        
        return summary.toString().trim();
    }

    private void loadClimateSolutions() {
        String csvPath = "/data/solutions/explorer-solutions-table-2026-03-19.csv";
        try (InputStream is = getClass().getResourceAsStream(csvPath)) {
            if (is != null) {
                BufferedReader reader = new BufferedReader(new InputStreamReader(is));
                reader.readLine(); // header

                String record;
                while ((record = readLogicalCsvRecord(reader)) != null) {
                    if (record.isBlank()) continue;
                    List<String> fields = parseCSVLine(record);
                    if (fields.size() < 15) continue;

                    String solutionName   = fields.get(1).trim();
                    String classification = fields.get(2).trim();
                    String mode           = fields.get(3).trim();
                    String sector         = fields.get(4).trim();
                    String cluster        = fields.get(5).trim();
                    String adoptionUnit   = fields.get(6).trim();
                    String adoptionCurrent = fields.get(8).trim();
                    String adoptionRange  = fields.get(9).trim();
                    String ghgImpactRange = fields.get(10).trim();
                    String costStr        = fields.get(11).trim();
                    String pollutants     = fields.get(12).trim();
                    String speed          = fields.get(13).trim();
                    String adaptBenefits  = fields.size() > 14 ? fields.get(14).trim() : "";
                    String environmentBenefits = fields.size() > 15 ? fields.get(15).trim() : "";
                    String humanBenefits = fields.size() > 16 ? fields.get(16).trim() : "";

                    double ghgLow = 0, ghgHigh = 0;
                    if (ghgImpactRange.contains("to")) {
                        String[] parts = ghgImpactRange.split("to");
                        try {
                            ghgLow  = Double.parseDouble(parts[0].trim());
                            ghgHigh = Double.parseDouble(parts[1].trim());
                        } catch (Exception ignored) {}
                    }
                    double costPerTon = 0;
                    try { costPerTon = Double.parseDouble(costStr); } catch (Exception ignored) {}

                    SolutionType type = mapSectorToType(sector);
                    Solution solution = new Solution(solutionName, mode, type);

                    solution.setGhgReductionLow(ghgLow);
                    solution.setGhgReductionHigh(ghgHigh);
                    solution.setCostPerTon(costPerTon);
                    solution.setSpeedOfAction(speed);
                    solution.setClimatePollutants(Arrays.asList(pollutants.split(",")));
                    solution.setClassification(classification);
                    solution.setMode(mode);
                    solution.setSector(sector);
                    solution.setCluster(cluster);
                    solution.setAdoptionUnit(adoptionUnit);
                    solution.setAdoptionCurrent(adoptionCurrent);
                    solution.setAdoptionAchievableRange(adoptionRange);
                    solution.setEnvironmentBenefits(environmentBenefits);
                    solution.setHumanWellbeingBenefits(humanBenefits);
                    solution.setClimateAdaptationBenefits(
                        adaptBenefits.isEmpty() ? new ArrayList<>()
                            : Arrays.stream(adaptBenefits.split(","))
                                .map(String::trim).filter(b -> !b.isEmpty())
                                .collect(Collectors.toList()));

                    solutionsCache.put(solution.getName(), solution);
                }
                reader.close();
                System.out.println(" Loaded " + solutionsCache.size() + " solutions from Drawdown data");
            } else {
                System.err.println(" Solutions CSV not found at: " + csvPath);
            }
        } catch (Exception e) {
            System.err.println("Failed to load solutions: " + e.getMessage());
        }
    }

    /** Reads one full CSV record even if a quoted field spans multiple physical
     *  lines (confirmed present in this CSV — e.g. "CO2,\n F-gas"). Keeps pulling
     *  lines while the running quote count is odd, i.e. we're still inside an
     *  unclosed quoted field. */
    private String readLogicalCsvRecord(BufferedReader reader) throws java.io.IOException {
        String line = reader.readLine();
        if (line == null) return null;
        StringBuilder sb = new StringBuilder(line);
        while (countQuotes(sb) % 2 != 0) {
            String next = reader.readLine();
            if (next == null) break;
            sb.append('\n').append(next);
        }
        return sb.toString();
    }

    private int countQuotes(CharSequence s) {
        int c = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == '"') c++;
        return c;
    }

    /** Returns the curated, impact-ranked Drawdown records indexed for a topic. */
    public List<Solution> getSolutionsForTopic(ClimateTopic topic) {
        if (topic == null) return new ArrayList<>();
        return new ArrayList<>(solutionsByTopic.getOrDefault(topic, new ArrayList<>()));
    }

    private boolean matchesTopic(Solution s, ClimateTopic topic) {
        String name = s.getName()   != null ? s.getName().toLowerCase()   : "";
        String sector = s.getSector() != null ? s.getSector().toLowerCase() : "";
        String cluster = s.getCluster() != null ? s.getCluster().toLowerCase() : "";
        String categories = sector + " " + cluster;
        String benefits = s.getClimateAdaptationBenefits() != null
            ? String.join(",", s.getClimateAdaptationBenefits()).toLowerCase() : "";
        String pollutants = s.getClimatePollutants() != null
            ? String.join(",", s.getClimatePollutants()).toUpperCase()
                .replace("₂", "2").replace("₄", "4").replaceAll("\\s+", "") : "";
        boolean quantified = s.getGhgReductionHigh() > 0;
        pollutants = pollutants.replace(String.valueOf((char) 0x2082), "2")
            .replace(String.valueOf((char) 0x2084), "4");

        switch (topic) {
            case DEFORESTATION:
                return containsAny(name, "forest", "forestry", "agroforestry", "tree intercropping", "silvopasture");
            case SEA_LEVEL:
                return containsAny(name, "coastal", "mangrove", "marsh", "seagrass", "wetland", "seafloor", "shoreline");
            case EXTREME_WEATHER:
                return containsAny(benefits, "extreme weather", "flood", "drought", "wildfire", "heat stress");
            case CO2_OCEAN:
                // Atmospheric CO2 removal reduces the CO2 available to dissolve
                // into seawater; coastal blue-carbon records are also directly relevant.
                return categories.contains("carbon removal")
                    || containsAny(name, "ocean alkalinity", "coastal", "mangrove", "seagrass", "salt marsh");
            case WARMING:
                return quantified && containsAny(sector, "electricity", "transportation", "buildings", "industry", "energy")
                    && !sector.contains("carbon removal");
            case ARCTIC_ICE:
                // Methane and black-carbon controls directly target short-lived
                // climate forcers that amplify Arctic warming and ice loss.
                return quantified && (pollutants.contains("CH4") || pollutants.contains("BC"));
            case CO2_EMISSIONS:
                return quantified && (pollutants.contains("CO2") || categories.contains("carbon removal"));
            case COUNTRY_EMISSIONS:
                return quantified && !sector.contains("geoengineering");
            default:
                return false;
        }
    }

    private boolean containsAny(String text, String... terms) {
        for (String term : terms) if (text.contains(term)) return true;
        return false;
    }

    private void buildSolutionIndices() {
        solutionsByTopic.clear();
        for (ClimateTopic topic : ClimateTopic.values()) {
            List<Solution> relevant = solutionsCache.values().stream()
                .filter(solution -> matchesTopic(solution, topic))
                .sorted((a, b) -> {
                    int impactOrder = Double.compare(b.getGhgReductionHigh(), a.getGhgReductionHigh());
                    return impactOrder != 0 ? impactOrder : a.getName().compareToIgnoreCase(b.getName());
                })
                .limit(MAX_SOLUTIONS_PER_TOPIC)
                .collect(Collectors.toList());
            solutionsByTopic.put(topic, relevant);
        }
    }

    private SolutionType mapSectorToType(String sector) {
        if (sector == null) return SolutionType.TECHNOLOGY;
        
        if (sector.contains("Electricity")) return SolutionType.RENEWABLE_ENERGY;
        if (sector.contains("Transportation")) return SolutionType.TECHNOLOGY;
        if (sector.contains("Buildings")) return SolutionType.TECHNOLOGY;
        if (sector.contains("Industry")) return SolutionType.TECHNOLOGY;
        if (sector.contains("FALO") || sector.contains("Food")) return SolutionType.CONSERVATION;
        if (sector.contains("Forest")) return SolutionType.REFORESTATION;
        if (sector.contains("Carbon")) return SolutionType.CARBON_CAPTURE;
        
        return SolutionType.TECHNOLOGY;
    }

    // Helper method to parse CSV with quoted fields
    private List<String> parseCSVLine(String line) {
        List<String> result = new ArrayList<>();
        boolean inQuotes = false;
        StringBuilder field = new StringBuilder();
        
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            
            if (c == '"') {
                inQuotes = !inQuotes;
            } else if (c == ',' && !inQuotes) {
                result.add(field.toString().trim());
                field.setLength(0);
            } else {
                field.append(c);
            }
        }
        result.add(field.toString().trim());
        
        return result;
    }

    

private void buildDataIndices() {
    // Country rating records do not carry a climate-topic field, so do not
    // misclassify every country as GLOBAL_WARMING through the legacy fallback.
    issuesByType.clear();
    buildSolutionIndices();
    System.out.println(" Built solution indices for " + solutionsByTopic.size()
        + " climate topics from " + solutionsCache.size() + " unique Drawdown solutions");
}

private void saveYearlyClimateData(String sourceFingerprint) {
    try {
        ClimateDataCacheStore store = new ClimateDataCacheStore(
            objectMapper, ClimateDataCacheStore.defaultCacheFile());
        store.save(yearlyDataCache, sourceFingerprint);
        System.out.println("Saved yearly climate cache to: " + store.cacheFile());
    } catch (Exception e) {
        System.err.println("Failed to save yearly climate data: " + e.getMessage());
    }
}

// Public API methods
public YearlyClimateData getClimateDataForYear(int year) {
    return yearlyDataCache.get(year);
}

public Double getAnnualTemperatureAnomalyForYear(int year) {
    return tempAnomalyCache.get(year);
}

public Double getOceanPHForYear(int year) {
    return oceanPHData.get(year);
}

public int getOceanPHObservationCount() {
    return oceanPHData.size();
}

public Set<Integer> getAvailableYears() {
    return yearlyDataCache.keySet();
}

public List<ClimateIssue> getClimateIssuesForYear(int year) {
    return new ArrayList<>(climateIssuesCache.values());
}

public List<ClimateIssue> getIssuesByType(IssueType type) {
    return issuesByType.getOrDefault(type, new ArrayList<>());
}

public Collection<ClimateIssue> getAllClimateIssues() {
    return climateIssuesCache.values();
}

public ClimateIssue getClimateIssue(String id) {
    return climateIssuesCache.get(id);
}

public Collection<Solution> getAllSolutions() {
    return solutionsCache.values();
}

public List<Solution> getSolutionsByType(SolutionType type) {
    return solutionsCache.values().stream()
        .filter(s -> s.getType() == type)
        .sorted((a, b) -> Double.compare(b.getEffectiveness(), a.getEffectiveness()))
        .collect(Collectors.toList());
}

public Solution getSolution(String name) {
    return solutionsCache.get(name);
}
/**
 * Get the ClimateDataService for direct access to real data
 */
public ClimateDataService getClimateService() {
    return climateDataService;
}

public List<Solution> getSolutionsForIssue(String issueTitle) {
    ClimateTopic topic = resolveClimateTopic(issueTitle);
    return topic == null ? new ArrayList<>() : getSolutionsForTopic(topic);
}

    public ClimateTopic resolveClimateTopic(String issueTitle) {
        if (issueTitle == null) return null;
        String title = issueTitle.toLowerCase().replace('\u2082', '2').replace('_', ' ').replace('-', ' ').trim();
        if (title.contains("country emission")) return ClimateTopic.COUNTRY_EMISSIONS;
        if (title.equals("co2") || title.contains("co2 emission")) return ClimateTopic.CO2_EMISSIONS;
        if (title.contains("emissions")) return ClimateTopic.COUNTRY_EMISSIONS;
        if (title.contains("arctic") || title.contains("polar ice") || title.contains("ice loss")) return ClimateTopic.ARCTIC_ICE;
        if (title.contains("extreme weather") || title.contains("disaster")) return ClimateTopic.EXTREME_WEATHER;
        if (title.contains("sea level") || title.contains("coastal")) return ClimateTopic.SEA_LEVEL;
        if (title.contains("deforest") || title.contains("forest")) return ClimateTopic.DEFORESTATION;
        if (title.contains("ocean") || title.contains("ocean ph") || title.contains("acidification")) return ClimateTopic.CO2_OCEAN;
        if (title.contains("warming") || title.contains("temperature") || title.contains("global")) return ClimateTopic.WARMING;
        if (title.contains("climate action")) return ClimateTopic.COUNTRY_EMISSIONS;
        return null;
    }

/**
 * NEW: Get heatmap data for globe visualization
 * This method creates GlobalHeatmapData from real temperature data
 */
//This method creates GlobalHeatmapData from real temperature data//

/**
 * Get heatmap data for globe visualization.
 *
 * Years 1981-2024 : real NASA station data from realTemperatureData
 * Years 2025-2100 : ClimateModel extrapolation / ML predictions
 *                   placed at the same 15 real station coordinates
 */
public GlobalHeatmapData getHeatmapForYear(int year) {
    List<GlobalHeatmapData.RegionHeatPoint> heatPoints = new ArrayList<>();

    System.out.println("\n=== Creating Heatmap for " + year
        + " (baseline: 1981) ===");

    if (year <= 2024) {
        // ── REAL DATA PATH ────────────────────────────────────────────────
        int baselineYear = 1981;

        for (Map.Entry<String, Map<Integer, Double>> entry
                : realTemperatureData.entrySet()) {

            String regionName  = entry.getKey();
            Map<Integer, Double> yearlyTemps = entry.getValue();

            Double temp         = yearlyTemps.get(year);
            Double baselineTemp = yearlyTemps.get(baselineYear);

            if (temp != null && temp > -100) {
                double tempChange = (baselineTemp != null && baselineTemp > -100)
                    ? temp - baselineTemp : 0.0;

                RegionCoordinates coords = regionCoordinates.get(regionName);
                if (coords != null) {
                    heatPoints.add(new GlobalHeatmapData.RegionHeatPoint(
                        regionName,
                        coords.getLatitude(),
                        coords.getLongitude(),
                        temp,
                        tempChange
                    ));
                }
            }
        }

        // Supplement with procedural regional data if available
        YearlyClimateData yearData = yearlyDataCache.get(year);
        if (yearData != null && yearData.getRegionalTemperatures() != null) {
            for (Map.Entry<String, Float> entry
                    : yearData.getRegionalTemperatures().entrySet()) {

                String regionName = entry.getKey();
                Float  temp       = entry.getValue();

                boolean alreadyExists = heatPoints.stream()
                    .anyMatch(p -> p.getName().equals(regionName));

                if (!alreadyExists && temp != null) {
                    YearlyClimateData baselineData =
                        yearlyDataCache.get(baselineYear);
                    float baselineTemp = 14.0f;
                    if (baselineData != null
                            && baselineData.getRegionalTemperatures() != null) {
                        baselineTemp = baselineData.getRegionalTemperatures()
                            .getOrDefault(regionName, 14.0f);
                    }

                    double[] coords = getApproximateCoordinates(regionName);
                    heatPoints.add(new GlobalHeatmapData.RegionHeatPoint(
                        regionName,
                        coords[0], coords[1],
                        temp,
                        temp - baselineTemp
                    ));

                    if (heatPoints.size() <= 10) {
                        System.out.println(String.format(
                            "  %-20s: %.2f°C (change: %+.2f°C) [procedural]",
                            regionName, temp, temp - baselineTemp));
                    }
                }
            }
        }

    } else {
        // ── FUTURE YEARS: use ClimateModel + real station coordinates ─────
        // Get the global anomaly from ClimateModel for this year
        com.climasim.core.ClimatePrediction prediction =
            com.climasim.core.ClimateModel.getInstance().getCurrentPrediction();

        double globalAnomaly = (prediction != null)
            ? prediction.getTemperatureAnomaly() : extrapolateTempAnomaly(year);

        // Place particles at every real station coordinate we know about,
        // applying Arctic / Antarctic amplification where appropriate.
        for (Map.Entry<String, RegionCoordinates> entry
                : regionCoordinates.entrySet()) {

            String           regionName = entry.getKey();
            RegionCoordinates coords    = entry.getValue();

            // Regional amplification factors based on climate science
            double amplification = 1.0;
            String lower = regionName.toLowerCase();
            if (lower.contains("arctic") || lower.contains("alaska")
                    || lower.contains("siberia")) {
                amplification = 2.5; // Arctic amplification
            } else if (lower.contains("antarctic")) {
                amplification = 1.8;
            } else if (lower.contains("pacific") || lower.contains("ocean")) {
                amplification = 0.7; // Oceans warm slower
            }

            double regionalAnomaly = globalAnomaly * amplification;

            // Approximate absolute temperature from last known real value
            // plus the projected anomaly on top
            Map<Integer, Double> stationData = realTemperatureData.get(regionName);
            double lastKnownTemp = 14.0;
            if (stationData != null) {
                // Use 2024 as anchor (last real year)
                Double anchor = stationData.get(2024);
                if (anchor != null && anchor > -100) lastKnownTemp = anchor;
            }
            // Project forward: lastKnown + delta from 2024
            // Project forward: lastKnown + (future anomaly minus 2024's own
            // anomaly), so we add only the INCREMENTAL warming since 2024
            // rather than the full baseline-relative anomaly on top of an
            // already-warmed 2024 temperature.
            double baseAnomaly2024 = extrapolateTempAnomaly(2024);
            if (climateDataService != null) {
                Double realAnomaly2024 = climateDataService.getGlobalAnomalyForYear(2024);
                if (realAnomaly2024 != null) baseAnomaly2024 = realAnomaly2024;
            }
            double projectedTemp = lastKnownTemp
                + (regionalAnomaly - baseAnomaly2024 * amplification);

            heatPoints.add(new GlobalHeatmapData.RegionHeatPoint(
                regionName,
                coords.getLatitude(),
                coords.getLongitude(),
                projectedTemp,
                regionalAnomaly   // tempChange = regional anomaly
            ));
        }

        // Also add the 8 broad procedural regions for fuller globe coverage
        String[][] proceduralRegions = {
            {"South America", "-15.0", "-60.0"},
            {"Asia",          "35.0",  "100.0"},
            {"Europe",        "50.0",  "10.0"},
            {"Pacific Islands","0.0",  "-160.0"},
            {"Africa",        "0.0",   "20.0"},
            {"Australia",     "-25.0", "135.0"},
            {"North America", "45.0",  "-100.0"},
        };
        for (String[] r : proceduralRegions) {
            boolean exists = heatPoints.stream()
                .anyMatch(p -> p.getName().equals(r[0]));
            if (!exists) {
                double lat = Double.parseDouble(r[1]);
                double lon = Double.parseDouble(r[2]);
                // Mild amplification for continental interiors
                double anomaly = globalAnomaly * 1.1;
                heatPoints.add(new GlobalHeatmapData.RegionHeatPoint(
                    r[0], lat, lon,
                    14.0 + anomaly,
                    anomaly
                ));
            }
        }

        System.out.println("  [ML/extrapolation] global anomaly: "
            + String.format("%+.2f°C", globalAnomaly)
            + " for " + year);
    }

    System.out.println("Total heat points created: " + heatPoints.size());
    System.out.println("=== Heatmap Complete ===\n");

    return new GlobalHeatmapData(year, heatPoints);
}

/** Simple linear extrapolation used when ClimateModel isn't available */
private double extrapolateTempAnomaly(int year) {
    // ~0.025°C/year based on 1981-2024 trend, anchored at 2024 = 1.1°C
    return 1.1 + (year - 2024) * 0.025;
}

/**
 * Helper method to get approximate coordinates for procedural regions
 */
private double[] getApproximateCoordinates(String regionName) {
    // Return [latitude, longitude]
    switch (regionName) {
        case "Arctic": return new double[]{75.0, 0.0};
        case "North America": return new double[]{45.0, -100.0};
        case "Europe": return new double[]{50.0, 10.0};
        case "Asia": return new double[]{35.0, 100.0};
        case "Africa": return new double[]{0.0, 20.0};
        case "South America": return new double[]{-15.0, -60.0};
        case "Australia": return new double[]{-25.0, 135.0};
        case "Antarctica": return new double[]{-80.0, 0.0};
        case "Pacific Islands": return new double[]{0.0, -160.0};
        default: return new double[]{0.0, 0.0};
    }
}

public List<Solution> getDonationProjects() {
    return getAllSolutions().stream()
        .filter(s -> s.getType() == SolutionType.REFORESTATION ||
                     s.getType() == SolutionType.CONSERVATION ||
                     s.getType() == SolutionType.RENEWABLE_ENERGY ||
                     s.getType() == SolutionType.CARBON_CAPTURE)
        .collect(Collectors.toList());
}

public List<ClimateIssue> searchIssues(String query) {
    String lowerQuery = query.toLowerCase();
    return climateIssuesCache.values().stream()
        .filter(issue -> issue.getTitle().toLowerCase().contains(lowerQuery) ||
                         issue.getDescription().toLowerCase().contains(lowerQuery))
        .collect(Collectors.toList());
}

// NEW: Public methods to access real temperature data

/**
 * Get temperature data for a specific region and year
 */
public Double getRegionalTemperature(String regionName, int year) {
    Map<Integer, Double> regionData = realTemperatureData.get(regionName);
    return regionData != null ? regionData.get(year) : null;
}

/**
 * Get all available region names
 */
public Set<String> getAvailableRegions() {
    return realTemperatureData.keySet();
}

/**
 * Get coordinates for a specific region
 */
public RegionCoordinates getRegionCoordinates(String regionName) {
    return regionCoordinates.get(regionName);
}

/**
 * Check if real data is being used
 */
public boolean isUsingRealData() {
    return useRealData;
}

// Status methods
public boolean isDataLoaded() {
    return isDataLoaded;
}

public boolean isLoading() {
    return isLoading;
}

public String getLastError() {
    return lastError;
}

public CompletableFuture<Boolean> refreshData() {
    yearlyDataCache.clear();
    climateIssuesCache.clear();
    solutionsCache.clear();
    issuesByType.clear();
    solutionsByTopic.clear();
    realTemperatureData.clear();
    regionCoordinates.clear();
    tempAnomalyCache.clear();
    co2Cache.clear();
    seaLevelCache.clear();
    forestCoverCache.clear();
    disasterCountCache.clear();
    arcticIceCache.clear();
    rawFileCachesLoaded = false;
    isDataLoaded = false;
    return initializeData();
}

// NEW: Helper classes

private static class RegionInfo {
    String name;
    double lat;
    double lon;
    
    RegionInfo(String name, double lat, double lon) {
        this.name = name;
        this.lat = lat;
        this.lon = lon;
    }
}

public static class RegionCoordinates {
    private double latitude;
    private double longitude;
    
    public RegionCoordinates(double latitude, double longitude) {
        this.latitude = latitude;
        this.longitude = longitude;
    }
    
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
}
}
