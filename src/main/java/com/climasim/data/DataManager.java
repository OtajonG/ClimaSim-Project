package com.climasim.data;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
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
import com.climasim.data.models.CountryEmissions;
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

public class DataManager {

    // FIX: Added Singleton instance variable
    private static DataManager instance;

    private static final String DATA_PATH = "/data/";
    private static final String CLIMATE_DATA_FILE = "climate_data_1980_2050.json";
    private static final String ISSUES_DATA_FILE = "climate_issues.json";
    private static final String SOLUTIONS_DATA_FILE = "climate_solutions.json";
    
    // NEW: Real temperature data paths
    private static final String CLIMATE_REGIONS_PATH = "/data/climate/regions/";
    private ClimateDataService climateDataService;  // ✅ ADD THIS
    private ObjectMapper objectMapper;
    private Map<Integer, YearlyClimateData> yearlyDataCache;
    private Map<String, ClimateIssue> climateIssuesCache;
    private Map<String, Solution> solutionsCache;
    private Map<IssueType, List<ClimateIssue>> issuesByType;
    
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

    // Country coordinates — ISO3 code → [lat, lon]
    private static final Map<String, double[]> COUNTRY_COORDS = new java.util.HashMap<>();
    static {
        COUNTRY_COORDS.put("ARE", new double[]{ 24.0,  54.0});
        COUNTRY_COORDS.put("AUS", new double[]{-25.0, 135.0});
        COUNTRY_COORDS.put("BRA", new double[]{-10.0, -55.0});
        COUNTRY_COORDS.put("CHN", new double[]{ 35.0, 105.0});
        COUNTRY_COORDS.put("DEU", new double[]{ 51.0,  10.0});
        COUNTRY_COORDS.put("FRA", new double[]{ 46.0,   2.0});
        COUNTRY_COORDS.put("GBR", new double[]{ 54.0,  -2.0});
        COUNTRY_COORDS.put("IND", new double[]{ 20.0,  77.0});
        COUNTRY_COORDS.put("JPN", new double[]{ 36.0, 138.0});
        COUNTRY_COORDS.put("USA", new double[]{ 37.0, -95.0});
        COUNTRY_COORDS.put("ZAF", new double[]{-29.0,  24.0});
        COUNTRY_COORDS.put("CAN", new double[]{ 56.0, -96.0});
        COUNTRY_COORDS.put("KOR", new double[]{ 36.0, 128.0});
        COUNTRY_COORDS.put("MEX", new double[]{ 23.0, -102.0});
        COUNTRY_COORDS.put("RUS", new double[]{ 60.0,  90.0});
        COUNTRY_COORDS.put("SAU", new double[]{ 24.0,  45.0});
        COUNTRY_COORDS.put("IDN", new double[]{ -5.0, 120.0});
        COUNTRY_COORDS.put("TUR", new double[]{ 39.0,  35.0});
        COUNTRY_COORDS.put("ARG", new double[]{-34.0, -64.0});
        COUNTRY_COORDS.put("NOR", new double[]{ 65.0,  13.0});
        COUNTRY_COORDS.put("NZL", new double[]{-41.0, 174.0});
        COUNTRY_COORDS.put("ETH", new double[]{ 9.0,   40.0});
        COUNTRY_COORDS.put("NGA", new double[]{ 10.0,   8.0});
        COUNTRY_COORDS.put("EGY", new double[]{ 26.0,  30.0});
        COUNTRY_COORDS.put("PAK", new double[]{ 30.0,  70.0});
        COUNTRY_COORDS.put("BGD", new double[]{ 24.0,  90.0});
        COUNTRY_COORDS.put("VNM", new double[]{ 16.0, 108.0});
        COUNTRY_COORDS.put("THA", new double[]{ 15.0, 101.0});
        COUNTRY_COORDS.put("MYS", new double[]{ 4.0,  109.0});
        COUNTRY_COORDS.put("PHL", new double[]{ 13.0, 122.0});
        COUNTRY_COORDS.put("EU",  new double[]{ 50.0,  15.0});
        COUNTRY_COORDS.put("GBR", new double[]{ 54.0,  -2.0});
        COUNTRY_COORDS.put("UKR", new double[]{ 49.0,  32.0});
        COUNTRY_COORDS.put("POL", new double[]{ 52.0,  20.0});
        COUNTRY_COORDS.put("CHL", new double[]{-35.0, -71.0});
        COUNTRY_COORDS.put("COL", new double[]{  4.0, -74.0});
        COUNTRY_COORDS.put("KAZ", new double[]{ 48.0,  68.0});
        COUNTRY_COORDS.put("IRN", new double[]{ 32.0,  53.0});
    }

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

    // FIX: This is the method Application.java will call
    public void initialize() {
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
                    System.out.println("✓ Loaded real data for: " + info.name + 
                                     " (" + yearlyTemps.size() + " years)");
                } else {
                    System.out.println("⚠ No data found for: " + info.name);
                }
                
            } catch (Exception e) {
                System.err.println("✗ Failed to load " + filename + ": " + e.getMessage());
            }
        }
        
        if (realTemperatureData.isEmpty()) {
            System.out.println("⚠ No real temperature data loaded, will use procedural generation");
            useRealData = false;
        } else {
            System.out.println("✓ Real temperature data loaded for " + 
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
            System.err.println("  ❌ File not found: " + filename);
            return yearlyTemps;
        }
        
        try {
            JsonNode root = objectMapper.readTree(is);
            JsonNode t2m = root.path("properties").path("parameter").path("T2M");
            
            if (t2m.isMissingNode() || t2m.isNull()) {
                System.err.println("  ❌ No T2M in: " + filename);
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
                    System.out.println("  ✓ " + filename.replace(".json", "") + ": " + 
                                    count + " years " +
                                    String.format("(%.2f°C → %.2f°C, change: %+.2f°C)", 
                                                temp1981, temp2024, temp2024 - temp1981));
                } else {
                    System.out.println("  ✓ " + filename.replace(".json", "") + ": " + 
                                    count + " years loaded");
                }
            } else {
                System.err.println("  ❌ No annual averages (field 13) found in: " + filename);
            }
            
        } catch (Exception e) {
            System.err.println("  ❌ Error: " + e.getMessage());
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
        // First try to load from cached JSON if exists
        try {
            InputStream is = getClass().getResourceAsStream(DATA_PATH + CLIMATE_DATA_FILE);
            if (is != null) {
                TypeReference<Map<Integer, YearlyClimateData>> typeRef = new TypeReference<>() {};
                yearlyDataCache = objectMapper.readValue(is, typeRef);
                is.close();
                System.out.println("✅ Loaded yearly climate data from cache: " + yearlyDataCache.size() + " years");
                return;
            }
        } catch (Exception e) {
            System.out.println("No cache found, building from real data sources...");
        }
        
        // Build from your real data files
        buildYearlyDataFromRealSources();
        saveYearlyClimateData(); // Save for next time
    }

    private void buildYearlyDataFromRealSources() {
        System.out.println("Building yearly climate data from REAL sources...");
        
        for (int year = 1980; year <= 2050; year++) {
            YearlyClimateData data = new YearlyClimateData();
            data.setYear(year);
            
            // Temperature from your JSON region files
            Double globalTemp = getGlobalAverageTemperature(year);
            if (globalTemp > 0) {
                data.setGlobalTemperature(globalTemp.floatValue());
                data.setTemperatureAnomaly((float) (globalTemp - getGlobalAverageTemperature(1980)));
            } else {
                // Use NASA anomaly data if available
                Double anomaly = loadTemperatureAnomalyFromFile(year);
                if (anomaly != null) {
                    data.setTemperatureAnomaly(anomaly.floatValue());
                    data.setGlobalTemperature(14.0f + anomaly.floatValue());
                } else {
                    System.err.println("⚠ No temperature data for year: " + year);
                }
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
        
        System.out.println("✅ Built " + yearlyDataCache.size() + " years of data from real sources");
    }

    // Helper methods to load from your files
    private Double loadTemperatureAnomalyFromFile(int year) {
        String path = "/data/climate/generaldataunnecassary/global_temp_anomaly.csv";
        try (InputStream is = getClass().getResourceAsStream(path)) {
            if (is == null) return null;
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            String line;
            reader.readLine(); // skip header
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split(",");
                if (parts.length >= 2) {
                    try {
                        int y = Integer.parseInt(parts[0].trim());
                        if (y == year) {
                            return Double.parseDouble(parts[1].trim());
                        }
                    } catch (NumberFormatException e) {}
                }
            }
            reader.close();
        } catch (Exception e) {
            System.err.println("Error loading temperature anomaly: " + e.getMessage());
        }
        return null;
    }

    private Double loadCO2FromFile(int year) {
        String path = "/data/climate/CO2/co2_annmean_gl.csv";
        try (InputStream is = getClass().getResourceAsStream(path)) {
            if (is == null) return null;
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            String line;
            reader.readLine(); // skip header
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split(",");
                if (parts.length >= 2) {
                    try {
                        int y = Integer.parseInt(parts[0].trim());
                        if (y == year) {
                            return Double.parseDouble(parts[1].trim());
                        }
                    } catch (NumberFormatException e) {}
                }
            }
            reader.close();
        } catch (Exception e) {
            System.err.println("Error loading CO2: " + e.getMessage());
        }
        return null;
    }

    private Double loadSeaLevelFromFile(int year) {
        String path = "/data/climate/sealevel/sea_level_data.txt";
        try (InputStream is = getClass().getResourceAsStream(path)) {
            if (is == null) return null;
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            String line;
            while ((line = reader.readLine()) != null) {
                // Parse based on your file format
                // Adjust parsing logic based on actual file structure
                if (line.contains(String.valueOf(year))) {
                    // Extract sea level value
                    String[] parts = line.split("\\s+");
                    if (parts.length >= 2) {
                        return Double.parseDouble(parts[1]);
                    }
                }
            }
            reader.close();
        } catch (Exception e) {
            System.err.println("Error loading sea level: " + e.getMessage());
        }
        return null;
    }

    private Double loadOceanPHFromFile(int year) {
        // Add path to your ocean pH data if available
        // For now, return null to use trend calculation
        return null;
    }

    private Double loadForestCoverFromFile(int year) {
        String path = "/data/deforestation/forest_area,_1990_-_2025,_million_ha.csv";
        try (InputStream is = getClass().getResourceAsStream(path)) {
            if (is == null) return null;
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            String line;
            reader.readLine(); // skip header
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split(",");
                if (parts.length >= 2) {
                    try {
                        int y = Integer.parseInt(parts[0].trim());
                        if (y == year) {
                            double millionHa = Double.parseDouble(parts[1].trim());
                            // Convert to percentage if needed
                            return millionHa;
                        }
                    } catch (NumberFormatException e) {}
                }
            }
            reader.close();
        } catch (Exception e) {
            System.err.println("Error loading forest cover: " + e.getMessage());
        }
        return null;
    }

    private Integer loadDisasterCountFromFile(int year) {
        String path = "/data/climate/disaster/emdat_disasters.csv";
        try (InputStream is = getClass().getResourceAsStream(path)) {
            if (is == null) return null;
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            String line;
            reader.readLine(); // skip header
            int count = 0;
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split(",");
                if (parts.length >= 3) {
                    try {
                        // Adjust indices based on your CSV structure
                        int y = Integer.parseInt(parts[2].trim()); // assuming year column
                        if (y == year) {
                            count++;
                        }
                    } catch (NumberFormatException e) {}
                }
            }
            reader.close();
            return count;
        } catch (Exception e) {
            System.err.println("Error loading disasters: " + e.getMessage());
        }
        return null;
    }

    private Double loadArcticIceFromFile(int year) {
        // Use September data (month 09) for Arctic minimum
        String path = "/data/polar_ice/north/N_09_extent_v4.0.csv";
        try (InputStream is = getClass().getResourceAsStream(path)) {
            if (is == null) return null;
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            String line;
            reader.readLine(); // skip header
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split(",");
                if (parts.length >= 2) {
                    try {
                        int y = Integer.parseInt(parts[0].trim());
                        if (y == year) {
                            return Double.parseDouble(parts[1].trim());
                        }
                    } catch (NumberFormatException e) {}
                }
            }
            reader.close();
        } catch (Exception e) {
            System.err.println("Error loading arctic ice: " + e.getMessage());
        }
        return null;
    }
    // ── CAT DATA LOADING ──────────────────────────────────────────────────────────

    public void loadCATData() {
        loadCountryEmissions();
        loadSectorFullData();
        loadSectorBenchmarks();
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
            int[] yearColumns = null; // indices of year columns

            while ((line = reader.readLine()) != null) {
                // Find the header row — it contains "Version,Country,Scenario"
                if (!headerFound) {
                    if (line.contains("Version") && line.contains("Country") && line.contains("Scenario")) {
                        // Parse year columns from header
                        String[] cols = line.split(",");
                        java.util.List<Integer> yearCols = new java.util.ArrayList<>();
                        for (int i = 0; i < cols.length; i++) {
                            try {
                                int yr = Integer.parseInt(cols[i].trim());
                                if (yr >= 1990 && yr <= 2035) yearCols.add(i);
                            } catch (NumberFormatException ignored) {}
                        }
                        yearColumns = yearCols.stream().mapToInt(Integer::intValue).toArray();
                        headerFound = true;
                    }
                    continue;
                }

                if (yearColumns == null) continue;
                String[] parts = line.split(",", -1);
                if (parts.length < 7) continue;

                // Column layout (after leading comma): Version, Country, Scenario, Sector, Indicator, Unit, years...
                // The leading comma shifts indices by 1
                String version  = parts[1].trim();
                String country  = parts[2].trim().replace("\"", "");
                String scenario = parts[3].trim().replace("\"", "");
                String sector   = parts[4].trim().replace("\"", "");
                String unit     = parts[6].trim();

                if (country.isEmpty()) continue;

                // Only process Economy-wide excluding LULUCF for main emissions
                if (!sector.contains("Economy-wide")) continue;

                CountryEmissions ce = countryEmissionsCache.computeIfAbsent(
                    country, k -> new CountryEmissions(k, k));

                // Set coordinates
                double[] coords = COUNTRY_COORDS.get(country);
                if (coords != null) ce.setCoordinates(coords[0], coords[1]);

                // Set rating from scenario
                if (scenario.equals("1.5C compatible"))
                    ce.setRating("1.5C compatible");
                else if (scenario.equals("Almost sufficient") && ce.getRating().equals("Unknown"))
                    ce.setRating("Almost sufficient");

                // Parse year values
                for (int yearColIdx : yearColumns) {
                    if (yearColIdx >= parts.length) continue;
                    String val = parts[yearColIdx].trim();
                    if (val.isEmpty()) continue;
                    try {
                        double emission = Double.parseDouble(val);
                        // Get the year from the header column index
                        // We need to map yearColIdx to actual year
                        // Header has years starting at column 7 (index 7)
                        int year = 1990 + (yearColIdx - 7);
                        if (year >= 1990 && year <= 2035)
                            ce.addEmission(scenario, year, emission);
                    } catch (NumberFormatException ignored) {}
                }
            }

            // Apply ratings from country ratings CSV
            applyCountryRatings();

            System.out.println("✅ Loaded CAT emissions for " + countryEmissionsCache.size() + " countries");
        } catch (Exception e) {
            System.out.println("⚠ Error loading country emissions: " + e.getMessage());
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
                for (CountryEmissions ce : countryEmissionsCache.values()) {
                    if (ce.getCountryName().equalsIgnoreCase(country)) {
                        ce.setRating(rating);
                        break;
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
                String[] p = line.split(",", 7);
                if (p.length < 7) continue;
                try {
                    sectorHistoricalData.add(new SectorData(
                        p[0].trim(), p[1].trim().replace("\"",""),
                        p[2].trim(), Integer.parseInt(p[3].trim()),
                        p[4].trim(), Double.parseDouble(p[5].trim()), p[6].trim()));
                } catch (NumberFormatException ignored) {}
            }
            System.out.println("✅ Loaded " + sectorHistoricalData.size() + " sector historical records");
        } catch (Exception e) {
            System.out.println("⚠ Error loading sector data: " + e.getMessage());
        }
    }

    private void loadSectorBenchmarks() {
        String path = "/data/solutions/SectorAssessmentData_benchmarks.csv";
        try (InputStream is = getClass().getResourceAsStream(path)) {
            if (is == null) return;
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            String line;
            boolean dataStarted = false;
            while ((line = reader.readLine()) != null) {
                if (!dataStarted) {
                    if (line.startsWith("sector,")) { dataStarted = true; continue; }
                    continue;
                }
                String[] p = line.split(",", 7);
                if (p.length < 7) continue;
                try {
                    sectorBenchmarkData.add(new SectorData(
                        p[0].trim(), p[1].trim().replace("\"",""),
                        p[2].trim(), Integer.parseInt(p[3].trim()),
                        p[4].trim(), Double.parseDouble(p[5].trim()), p[6].trim()));
                } catch (NumberFormatException ignored) {}
            }
            System.out.println("✅ Loaded " + sectorBenchmarkData.size() + " sector benchmark records");
        } catch (Exception e) {
            System.out.println("⚠ Error loading benchmarks: " + e.getMessage());
        }
    }

    // ── PUBLIC ACCESSORS ──────────────────────────────────────────────────────────

    public Map<String, CountryEmissions> getCountryEmissions() {
        return countryEmissionsCache;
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
                System.out.println("✅ Loaded " + climateIssuesCache.size() + " climate issues from country ratings");
            } else {
                System.err.println("❌ Country ratings CSV not found at: " + csvPath);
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
        
        if (forestCover < 70.0) {
            summary.append(String.format("Forest cover: %.1f%% - critical loss. ", forestCover));
        } else if (forestCover < 80.0) {
            summary.append(String.format("Forest cover: %.1f%%. ", forestCover));
        }
        
        if (oceanPH < 7.8) {
            summary.append(String.format("Ocean pH: %.2f - severe acidification. ", oceanPH));
        } else if (oceanPH < 7.9) {
            summary.append(String.format("Ocean pH: %.2f - critical acidification. ", oceanPH));
        }
        
        return summary.toString().trim();
    }

    private void loadClimateSolutions() {
        // Load from your Drawdown solutions CSV
        String csvPath = "/data/solutions/explorer-solutions-table-2026-03-19.csv";
        
        try (InputStream is = getClass().getResourceAsStream(csvPath)) {
            if (is != null) {
                BufferedReader reader = new BufferedReader(new InputStreamReader(is));
                String line = reader.readLine(); // Skip header
                
                while ((line = reader.readLine()) != null) {
                    // Parse CSV line
                    List<String> fields = parseCSVLine(line);
                    if (fields.size() < 15) continue;
                    
                    String action = fields.get(0).trim();
                    String solutionName = fields.get(1).trim();
                    String classification = fields.get(2).trim();
                    String mode = fields.get(3).trim();
                    String sector = fields.get(4).trim();
                    String cluster = fields.get(5).trim();
                    String ghgImpactRange = fields.get(10).trim();
                    String costStr = fields.get(11).trim();
                    String pollutants = fields.get(12).trim();
                    String speed = fields.get(13).trim();
                    
                    // Parse GHG impact range
                    double ghgImpactLow = 0, ghgImpactHigh = 0;
                    if (ghgImpactRange.contains("to")) {
                        String[] parts = ghgImpactRange.split("to");
                        try {
                            ghgImpactLow = Double.parseDouble(parts[0].trim());
                            ghgImpactHigh = Double.parseDouble(parts[1].trim());
                        } catch (NumberFormatException e) {}
                    }
                    
                    // Parse cost
                    double costPerTon = 0;
                    try {
                        costPerTon = Double.parseDouble(costStr);
                    } catch (NumberFormatException e) {}
                    
                    // Map sector to SolutionType
                    SolutionType type = mapSectorToType(sector);
                    
                    // Create Solution object
                    Solution solution = new Solution(solutionName, 
                        "Solution from " + sector + " sector: " + mode, type);
                    
                    // Set additional fields
                    solution.setGhgReductionLow(ghgImpactLow);
                    solution.setGhgReductionHigh(ghgImpactHigh);
                    solution.setCostPerTon(costPerTon);
                    solution.setSpeedOfAction(speed);
                    solution.setClimatePollutants(Arrays.asList(pollutants.split(",")));
                    solution.setClassification(classification);
                    solution.setMode(mode);
                    solution.setSector(sector);
                    
                    solutionsCache.put(solution.getName(), solution);
                }
                reader.close();
                System.out.println("✅ Loaded " + solutionsCache.size() + " solutions from Drawdown data");
            } else {
                System.err.println("❌ Solutions CSV not found at: " + csvPath);
                // REMOVED: generateClimateSolutions() call
            }
        } catch (Exception e) {
            System.err.println("Failed to load solutions: " + e.getMessage());
            // REMOVED: generateClimateSolutions() call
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
    // Clear existing
    issuesByType.clear();
    
    for (ClimateIssue issue : climateIssuesCache.values()) {
        // Determine issue type from title/description
        IssueType type = determineIssueType(issue);
        issuesByType.computeIfAbsent(type, k -> new ArrayList<>()).add(issue);
    }
    
    System.out.println("✅ Built indices for " + issuesByType.size() + " issue types");
}

private IssueType determineIssueType(ClimateIssue issue) {
    String title = issue.getTitle().toLowerCase();
    String desc = issue.getDescription().toLowerCase();
    
    if (title.contains("temperature") || title.contains("warming") || 
        desc.contains("temperature") || desc.contains("warming")) {
        return IssueType.GLOBAL_WARMING;
    }
    if (title.contains("forest") || title.contains("deforestation") ||
        desc.contains("forest") || desc.contains("deforestation")) {
        return IssueType.DEFORESTATION;
    }
    if (title.contains("ocean") || title.contains("acidification") ||
        desc.contains("ocean") || desc.contains("acidification")) {
        return IssueType.OCEAN_ACIDIFICATION;
    }
    if (title.contains("extreme") || title.contains("weather") ||
        desc.contains("storm") || desc.contains("flood") || desc.contains("drought")) {
        return IssueType.EXTREME_WEATHER;
    }
    if (title.contains("ice") || title.contains("arctic") || title.contains("polar") ||
        desc.contains("ice") || desc.contains("arctic")) {
        return IssueType.ICE_MELTING;
    }
    if (title.contains("biodiversity") || title.contains("species") ||
        desc.contains("biodiversity") || desc.contains("extinction")) {
        return IssueType.BIODIVERSITY_LOSS;
    }
    
    return IssueType.GLOBAL_WARMING; // default
}

private void saveYearlyClimateData() {
    try {
        File outputDir = new File("src/main/resources" + DATA_PATH);
        if (outputDir.mkdirs()) {
            System.out.println("Created data directory");
        }
        File outputFile = new File(outputDir, CLIMATE_DATA_FILE);
        objectMapper.writerWithDefaultPrettyPrinter().writeValue(outputFile, yearlyDataCache);
        System.out.println("Saved yearly climate data to: " + outputFile.getAbsolutePath());
    } catch (Exception e) {
        System.err.println("Failed to save yearly climate data: " + e.getMessage());
    }
}

// Public API methods
public YearlyClimateData getClimateDataForYear(int year) {
    return yearlyDataCache.get(year);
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
    List<Solution> relevantSolutions = new ArrayList<>();
    String lowerTitle = issueTitle.toLowerCase();

    if (lowerTitle.contains("temperature") || lowerTitle.contains("warming")) {
        relevantSolutions.addAll(getSolutionsByType(SolutionType.RENEWABLE_ENERGY));
        relevantSolutions.addAll(getSolutionsByType(SolutionType.CARBON_CAPTURE));
    } else if (lowerTitle.contains("forest") || lowerTitle.contains("deforestation")) {
        relevantSolutions.addAll(getSolutionsByType(SolutionType.REFORESTATION));
        relevantSolutions.addAll(getSolutionsByType(SolutionType.CONSERVATION));
    } else if (lowerTitle.contains("ocean")) {
        relevantSolutions.addAll(getSolutionsByType(SolutionType.CONSERVATION));
        relevantSolutions.addAll(getSolutionsByType(SolutionType.POLICY_CHANGE));
    } else {
        relevantSolutions.add(getSolution("Solar Energy Expansion"));
        relevantSolutions.add(getSolution("Climate Policy Reform"));
        relevantSolutions.add(getSolution("Individual Climate Action"));
    }

    return relevantSolutions.stream().filter(s -> s != null).collect(Collectors.toList());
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
            double baseAnomaly2024 = (prediction != null)
                ? 0.0   // already relative to current year
                : extrapolateTempAnomaly(2024);
            double projectedTemp = lastKnownTemp
                + (regionalAnomaly - extrapolateTempAnomaly(2024) * amplification);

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
    realTemperatureData.clear();
    regionCoordinates.clear();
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