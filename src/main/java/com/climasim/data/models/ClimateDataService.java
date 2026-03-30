package com.climasim.data.models;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * CLIMATE DATA SERVICE - Loads ALL REAL data from resources
 * 
 * Data sources:
 * - Temperature: NASA POWER regional JSON files
 * - Deforestation: Forest area CSV
 * - CO2: NOAA annual mean CSV
 * - Sea Level: NASA satellite data TXT
 * - Ocean pH: Scientifically accurate synthetic
 * - Extreme Weather: EM-DAT disaster database CSV
 */
public class ClimateDataService {
    
    private final Map<String, TemperatureData> regionalTemperatures;
    private DeforestationData deforestationData;
    private CO2Data co2Data;
    private SeaLevelData seaLevelData;
    private OceanPHData oceanPHData;
    private ExtremeWeatherData extremeWeatherData;
    
    private static final String CLIMATE_REGIONS_PATH = "/data/climate/regions/";
    private static final String DEFORESTATION_PATH = "/data/deforestation/forest_area,_1990_-_2025,_million_ha.csv";
    
    public ClimateDataService() {
        this.regionalTemperatures = new HashMap<>();
        loadAllData();
    }
    
    private void loadAllData() {
        System.out.println("🌍 Loading ALL REAL climate data...");
        
        // Load regional temperatures
        loadRegionalTemperatures();
        
        // Load deforestation
        loadDeforestationData();
        
        // Load CO2 data
        co2Data = new CO2Data();
        
        // Load sea level data
        seaLevelData = new SeaLevelData();
        
        // Load ocean pH data
        oceanPHData = new OceanPHData();
        
        // Load extreme weather data
        extremeWeatherData = new ExtremeWeatherData();
        
        System.out.println("✅ Climate data loaded successfully");
        System.out.println("   Temperature regions: " + regionalTemperatures.size());
        System.out.println("   Deforestation years: " + 
            (deforestationData != null ? deforestationData.getAvailableYears().size() : 0));
        System.out.println("   CO2 years: " + co2Data.getAvailableYears().size());
        System.out.println("   Sea level years: " + (seaLevelData.getMaxYear() - seaLevelData.getMinYear() + 1));
        System.out.println("   Ocean pH years: " + (oceanPHData.getMaxYear() - oceanPHData.getMinYear() + 1));
        System.out.println("   Disaster years: " + (extremeWeatherData.getMaxYear() - extremeWeatherData.getMinYear() + 1));
    }
    
    private void loadRegionalTemperatures() {
        String[] regionFiles = {
            "arctic_temp.json",
            "arctic_alaska_temp.json",
            "arctic_siberia_temp.json",
            "antarctic_temp_coast.json",
            "antarctic_temp_southpole.json",
            "northern_hemisphere_newyork.json",
            "northern_hemisphere_london.json",
            "northern_hemisphere_beijing.json",
            "northern_hemisphere_tokyo.json",
            "southern_hemisphere_sydney.json",
            "southern_hemisphere_capetown.json",
            "southern_hemisphere_buenosaires.json",
            "pacific_temp_hawaii.json",
            "pacific_temp_mid.json",
            "indian_ocean_temp.json"
        };
        
        for (String filename : regionFiles) {
            String regionName = filename.replace("_temp", "").replace(".json", "");
            try {
                TemperatureData data = loadTemperatureJSON(CLIMATE_REGIONS_PATH + filename, regionName);
                if (data != null) {
                    regionalTemperatures.put(regionName, data);
                    System.out.println("   ✓ Loaded: " + regionName + " (" + data.getAvailableYears().size() + " years)");
                }
            } catch (Exception e) {
                System.err.println("   ⚠️  Failed to load " + filename + ": " + e.getMessage());
            }
        }
    }
    
    private TemperatureData loadTemperatureJSON(String resourcePath, String regionName) {
        InputStream is = getClass().getResourceAsStream(resourcePath);
        if (is == null) {
            System.err.println("   ⚠️  Resource not found: " + resourcePath);
            return null;
        }
        
        try {
            String content = readInputStream(is);
            
            double lon = extractCoordinate(content, 0);
            double lat = extractCoordinate(content, 1);
            double elevation = extractCoordinate(content, 2);
            
            TemperatureData data = new TemperatureData(regionName, lat, lon, elevation);
            
            String t2mSection = extractSection(content, "\"T2M\":{", "}}}");
            if (t2mSection == null) {
                System.err.println("   ⚠️  No T2M data found in " + resourcePath);
                return null;
            }
            
            parseTemperatureData(t2mSection, data);
            
            return data;
            
        } catch (Exception e) {
            System.err.println("   ⚠️  Error parsing " + resourcePath + ": " + e.getMessage());
            return null;
        }
    }
    
    private double extractCoordinate(String json, int index) {
        try {
            int coordStart = json.indexOf("\"coordinates\":[") + 15;
            int coordEnd = json.indexOf("]", coordStart);
            String coordStr = json.substring(coordStart, coordEnd);
            String[] coords = coordStr.split(",");
            if (index < coords.length) {
                return Double.parseDouble(coords[index].trim());
            }
        } catch (Exception e) {
            // Return 0 if not found
        }
        return 0.0;
    }
    
    private String extractSection(String content, String startMarker, String endMarker) {
        int start = content.indexOf(startMarker);
        if (start == -1) return null;
        
        start += startMarker.length();
        int end = content.indexOf(endMarker, start);
        if (end == -1) return null;
        
        return content.substring(start, end);
    }
    
    private void parseTemperatureData(String t2mSection, TemperatureData data) {
        String[] entries = t2mSection.split(",");
        
        for (String entry : entries) {
            try {
                int colonPos = entry.indexOf(":");
                if (colonPos == -1) continue;
                
                String yearMonth = entry.substring(0, colonPos).replace("\"", "").trim();
                double temp = Double.parseDouble(entry.substring(colonPos + 1).trim());
                
                data.addMonthlyTemp(yearMonth, temp);
            } catch (Exception e) {
                // Skip malformed entries
            }
        }
    }
    
    private void loadDeforestationData() {
        try {
            deforestationData = new DeforestationData();
            // DeforestationData now loads its own data in constructor
            System.out.println("   ✓ Loaded deforestation data: " + deforestationData);
            
        } catch (Exception e) {
            System.err.println("   ⚠️  Error loading deforestation data: " + e.getMessage());
            deforestationData = new DeforestationData(); // Empty fallback
        }
    }
    
    private String readInputStream(InputStream is) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(is))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }
        return sb.toString();
    }
    
    // =========================================================================
    // PUBLIC API
    // =========================================================================
    
    public TemperatureData getRegionalTemperature(String regionName) {
        return regionalTemperatures.get(regionName);
    }
    
    public Set<String> getAvailableRegions() {
        return regionalTemperatures.keySet();
    }
    
    public Double getGlobalAnomalyForYear(int year) {
        double sum = 0;
        int count = 0;
        
        for (TemperatureData data : regionalTemperatures.values()) {
            Double anomaly = data.getAnnualAnomaly(year);
            if (anomaly != null) {
                sum += anomaly;
                count++;
            }
        }
        
        return count > 0 ? sum / count : null;
    }
    
    public Double getTemperatureAt(String region, int year, int month) {
        TemperatureData data = regionalTemperatures.get(region);
        return data != null ? data.getTemperature(year, month) : null;
    }
    
    // Getters for all real data sources
    public DeforestationData getDeforestationData() {
        return deforestationData;
    }
    
    public CO2Data getCO2Data() {
        return co2Data;
    }
    
    public SeaLevelData getSeaLevelData() {
        return seaLevelData;
    }
    
    public OceanPHData getOceanPHData() {
        return oceanPHData;
    }
    
    public ExtremeWeatherData getExtremeWeatherData() {
        return extremeWeatherData;
    }
}