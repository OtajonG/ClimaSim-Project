package com.climasim.data.models;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * REAL DEFORESTATION DATA
 * Loads from multiple sources:
 * 1. forest_area,_1990_-_2025,_million_ha.csv - Global forest area
 * 2. Countries_with_greatest_tree_cover_loss_2001_to_2015.csv - Country-level loss data
 * 3. Imazon_SAD.csv - Amazon deforestation alerts
 */
public class DeforestationData {
    
    // Year → Forest area in million hectares (global)
    private final Map<Integer, Double> forestAreaByYear;
    
    // Country → Year → Tree cover loss (hectares)
    private final Map<String, Map<Integer, Double>> countryLossByYear;
    
    // Amazon deforestation alerts by date
    private final List<AmazonAlert> amazonAlerts;
    
    public DeforestationData() {
        this.forestAreaByYear = new TreeMap<>();
        this.countryLossByYear = new HashMap<>();
        this.amazonAlerts = new ArrayList<>();
        loadAllData();
    }
    
    /**
     * Load all deforestation data from CSV files
     */
    private void loadAllData() {
        loadGlobalForestArea();
        loadCountryTreeCoverLoss();
        loadAmazonAlerts();
    }
    
    /**
     * Load global forest area from: forest_area,_1990_-_2025,_million_ha.csv
     */
    private void loadGlobalForestArea() {
        String csvPath = "/data/deforestation/forest_area,_1990_-_2025,_million_ha.csv";
        
        try (InputStream is = getClass().getResourceAsStream(csvPath)) {
            if (is == null) {
                System.err.println("⚠ Global forest area CSV not found: " + csvPath);
                return;
            }
            
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            String line;
            reader.readLine(); // Skip header
            
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                
                String[] parts = line.split(",");
                if (parts.length < 3) continue;
                
                // Format: "Area","1990","4343.53443","million ha"
                String variable = parts[0].replace("\"", "").trim();
                if (!variable.equals("Area")) continue;
                
                try {
                    int year = Integer.parseInt(parts[1].replace("\"", "").trim());
                    double area = Double.parseDouble(parts[2].replace("\"", "").trim());
                    forestAreaByYear.put(year, area);
                } catch (NumberFormatException e) {
                    // Skip invalid rows
                }
            }
            reader.close();
            
            System.out.println("✅ Loaded global forest area: " + forestAreaByYear.size() + " years");
            
        } catch (Exception e) {
            System.err.println("Failed to load global forest area: " + e.getMessage());
        }
    }
    
    /**
     * Load country tree cover loss from: Countries_with_greatest_tree_cover_loss_2001_to_2015.csv
     */
    private void loadCountryTreeCoverLoss() {
        String csvPath = "/data/deforestation/Countries_with_greatest_tree_cover_loss_2001_to_2015.csv";
        
        try (InputStream is = getClass().getResourceAsStream(csvPath)) {
            if (is == null) {
                System.err.println("⚠ Country loss CSV not found: " + csvPath);
                return;
            }
            
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            String line;
            reader.readLine(); // Skip header
            
            // Expected format: Country, Loss_2001_2015_ha, etc.
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                
                String[] parts = line.split(",");
                if (parts.length < 2) continue;
                
                String country = parts[0].replace("\"", "").trim();
                
                // Parse loss for each year range
                Map<Integer, Double> lossByYear = new HashMap<>();
                
                for (int i = 1; i < parts.length; i++) {
                    try {
                        double loss = Double.parseDouble(parts[i].replace("\"", "").trim());
                        // Estimate yearly loss from total
                        int startYear = 2001;
                        int endYear = 2015;
                        int years = endYear - startYear + 1;
                        double yearlyLoss = loss / years;
                        
                        for (int year = startYear; year <= endYear; year++) {
                            lossByYear.put(year, yearlyLoss);
                        }
                        break; // Only process the first loss column
                    } catch (NumberFormatException e) {
                        // Skip non-numeric columns
                    }
                }
                
                if (!lossByYear.isEmpty()) {
                    countryLossByYear.put(country, lossByYear);
                }
            }
            reader.close();
            
            System.out.println("✅ Loaded country loss data: " + countryLossByYear.size() + " countries");
            
        } catch (Exception e) {
            System.err.println("Failed to load country loss data: " + e.getMessage());
        }
    }
        /**
     * Get deforestation rate (million ha/year) between two years
     */
    public double getDeforestationRate(int startYear, int endYear) {
        double startArea = getForestArea(startYear);
        double endArea = getForestArea(endYear);
        int years = endYear - startYear;
        if (years <= 0) return 0.0;
        return (startArea - endArea) / years;
    }
    
    /**
     * Load Amazon deforestation alerts from: Imazon_SAD.csv
     */
    private void loadAmazonAlerts() {
        String csvPath = "/data/deforestation/Imazon_SAD.csv";
        
        try (InputStream is = getClass().getResourceAsStream(csvPath)) {
            if (is == null) {
                System.err.println("⚠ Amazon alerts CSV not found: " + csvPath);
                return;
            }
            
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            String line;
            reader.readLine(); // Skip header
            
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                
                String[] parts = line.split(",");
                if (parts.length < 8) continue;
                
                try {
                    // Parse date
                    String dateStr = parts[1].trim();
                    int year = Integer.parseInt(dateStr.substring(0, 4));
                    int month = Integer.parseInt(dateStr.substring(5, 7));
                    
                    String dataType = parts[2].trim();
                    double areaHa = Double.parseDouble(parts[7].trim()); // ha_eck_iv column
                    
                    AmazonAlert alert = new AmazonAlert(year, month, dataType, areaHa);
                    amazonAlerts.add(alert);
                    
                } catch (NumberFormatException e) {
                    // Skip invalid rows
                }
            }
            reader.close();
            
            System.out.println("✅ Loaded Amazon alerts: " + amazonAlerts.size() + " records");
            
        } catch (Exception e) {
            System.err.println("Failed to load Amazon alerts: " + e.getMessage());
        }
    }
    
    // ========== PUBLIC API METHODS ==========
    
    /**
     * Get global forest area for a specific year (with interpolation)
     */
    public double getForestArea(int year) {
        if (forestAreaByYear.containsKey(year)) {
            return forestAreaByYear.get(year);
        }
        
        Integer before = null, after = null;
        for (Integer y : forestAreaByYear.keySet()) {
            if (y < year) before = y;
            if (y > year && after == null) after = y;
        }
        
        if (before != null && after != null) {
            double areaBefore = forestAreaByYear.get(before);
            double areaAfter = forestAreaByYear.get(after);
            double fraction = (double)(year - before) / (after - before);
            return areaBefore + fraction * (areaAfter - areaBefore);
        }
        
        if (before != null) return forestAreaByYear.get(before);
        if (after != null) return forestAreaByYear.get(after);
        
        return 0.0;
    }
    
    /**
     * Get forest loss since baseline year (million ha)
     */
    public double getForestLoss(int year, int baselineYear) {
        return getForestArea(baselineYear) - getForestArea(year);
    }
    
    /**
     * Get percentage of forest lost since baseline
     */
    public double getForestLossPercent(int year, int baselineYear) {
        double baseline = getForestArea(baselineYear);
        if (baseline == 0) return 0.0;
        return (getForestLoss(year, baselineYear) / baseline) * 100.0;
    }
    
    /**
     * Get deforestation rate for a specific country and year
     */
    public double getCountryDeforestationRate(String country, int year) {
        Map<Integer, Double> lossByYear = countryLossByYear.get(country);
        if (lossByYear == null) return 0.0;
        return lossByYear.getOrDefault(year, 0.0);
    }
    
    /**
     * Get total Amazon deforestation area for a specific year (hectares)
     */
    public double getAmazonDeforestationByYear(int year) {
        return amazonAlerts.stream()
            .filter(a -> a.year == year && (a.dataType.equals("deforest") || a.dataType.equals("degrad")))
            .mapToDouble(a -> a.areaHa)
            .sum();
    }
    
    /**
     * Get Amazon deforestation alerts count for a specific year
     */
    public int getAmazonAlertCount(int year) {
        return (int) amazonAlerts.stream()
            .filter(a -> a.year == year)
            .count();
    }
    
    /**
     * Get all available years from global forest data
     */
    public List<Integer> getAvailableYears() {
        return new ArrayList<>(forestAreaByYear.keySet());
    }
    
    /**
     * Get all countries with deforestation data
     */
    public Set<String> getAvailableCountries() {
        return countryLossByYear.keySet();
    }
    
    public int getMinYear() {
        return forestAreaByYear.isEmpty() ? 0 : Collections.min(forestAreaByYear.keySet());
    }
    
    public int getMaxYear() {
        return forestAreaByYear.isEmpty() ? 0 : Collections.max(forestAreaByYear.keySet());
    }
    
    /**
     * Inner class for Amazon alerts
     */
    public static class AmazonAlert {
        public final int year;
        public final int month;
        public final String dataType; // "deforest" or "degrad"
        public final double areaHa;   // hectares
        
        public AmazonAlert(int year, int month, String dataType, double areaHa) {
            this.year = year;
            this.month = month;
            this.dataType = dataType;
            this.areaHa = areaHa;
        }
        
        @Override
        public String toString() {
            return String.format("%d-%02d: %s %.2f ha", year, month, dataType, areaHa);
        }
    }
    
    @Override
    public String toString() {
        if (forestAreaByYear.isEmpty()) return "DeforestationData[no data]";
        int min = getMinYear();
        int max = getMaxYear();
        double loss = getForestLoss(max, min);
        return String.format("DeforestationData[global: %d-%d, lost %.2f M ha (%.1f%%); countries: %d; Amazon alerts: %d]",
            min, max, loss, getForestLossPercent(max, min), 
            countryLossByYear.size(), amazonAlerts.size());
    }
}