package com.climasim.data.models;

import java.io.*;
import java.util.*;

/**
 * REAL CO2 DATA - Loaded from NOAA Mauna Loa Observatory
 * Source: Global annual mean CO2 from marine surface observations
 */
public class CO2Data {
    
    // Year → CO2 level in ppm
    private final Map<Integer, Double> co2ByYear;
    
    private static final String CO2_DATA_PATH = "/data/climate/CO2/co2_annmean_gl.csv";
    
    public CO2Data() {
        this.co2ByYear = new TreeMap<>();
        loadData();
    }
    
    private void loadData() {
        try {
            InputStream is = getClass().getResourceAsStream(CO2_DATA_PATH);
            if (is == null) {
                System.err.println("   ⚠️  CO2 data not found: " + CO2_DATA_PATH);
                return;
            }
            
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(is))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    line = line.trim();
                    
                    // Skip comments and empty lines
                    if (line.isEmpty() || line.startsWith("#")) continue;
                    
                    // Skip header line
                    if (line.startsWith("year")) continue;
                    
                    // Parse: year,mean,unc
                    String[] parts = line.split(",");
                    if (parts.length >= 2) {
                        try {
                            int year = Integer.parseInt(parts[0].trim());
                            double co2 = Double.parseDouble(parts[1].trim());
                            co2ByYear.put(year, co2);
                        } catch (NumberFormatException e) {
                            // Skip malformed lines
                        }
                    }
                }
            }
            
            System.out.println("   ✓ Loaded CO2 data: " + co2ByYear.size() + " years (" + 
                getMinYear() + "-" + getMaxYear() + ")");
            
        } catch (IOException e) {
            System.err.println("   ⚠️  Error loading CO2 data: " + e.getMessage());
        }
    }
    
    /**
     * Get CO2 level for a specific year (with interpolation)
     */
    public double getCO2Level(int year) {
        // Direct match
        if (co2ByYear.containsKey(year)) {
            return co2ByYear.get(year);
        }
        
        // Interpolate
        Integer before = null, after = null;
        for (Integer y : co2ByYear.keySet()) {
            if (y < year) before = y;
            if (y > year && after == null) after = y;
        }
        
        if (before != null && after != null) {
            double co2Before = co2ByYear.get(before);
            double co2After = co2ByYear.get(after);
            double fraction = (double)(year - before) / (after - before);
            return co2Before + fraction * (co2After - co2Before);
        }
        
        // Extrapolate for future years beyond data
        if (before != null && after == null) {
            // Use recent trend: ~2.5 ppm/year increase
            return co2ByYear.get(before) + (year - before) * 2.5;
        }
        
        return 0.0;
    }
    
    /**
     * Get CO2 increase since baseline year
     */
    public double getCO2Increase(int year, int baselineYear) {
        return getCO2Level(year) - getCO2Level(baselineYear);
    }
    
    /**
     * Get annual growth rate
     */
    public double getAnnualGrowthRate(int year) {
        if (!co2ByYear.containsKey(year) || !co2ByYear.containsKey(year - 1)) {
            return 0.0;
        }
        return co2ByYear.get(year) - co2ByYear.get(year - 1);
    }
    
    /**
     * Get decadal trend
     */
    public double getDecadalTrend(int endYear) {
        int startYear = endYear - 10;
        double start = getCO2Level(startYear);
        double end = getCO2Level(endYear);
        return end - start;
    }
    
    public int getMinYear() {
        return co2ByYear.isEmpty() ? 0 : Collections.min(co2ByYear.keySet());
    }
    
    public int getMaxYear() {
        return co2ByYear.isEmpty() ? 0 : Collections.max(co2ByYear.keySet());
    }
    
    public List<Integer> getAvailableYears() {
        return new ArrayList<>(co2ByYear.keySet());
    }
    
    @Override
    public String toString() {
        if (co2ByYear.isEmpty()) return "CO2Data[no data]";
        int min = getMinYear();
        int max = getMaxYear();
        double increase = getCO2Increase(max, min);
        return String.format("CO2Data[%d-%d, +%.1f ppm increase]", min, max, increase);
    }
}