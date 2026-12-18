package com.climasim.data.models;

import java.io.*;
import java.util.*;

/**
 * REAL SEA LEVEL DATA - Loaded from NASA satellite observations
 * Source: Global Mean Sea Level from satellite altimetry
 */
public class SeaLevelData {

    public record MonthlyObservation(double decimalYear, double millimeters) {}
    
    // Year → Sea level change in mm (relative to 1993 baseline)
    private final Map<Integer, Double> seaLevelByYear;
    private final List<MonthlyObservation> monthlyObservations = new ArrayList<>();
    
    private static final String SEA_LEVEL_PATH = "/data/climate/sealevel/sea_level_data.txt";
    
    public SeaLevelData() {
        this.seaLevelByYear = new TreeMap<>();
        loadData();
    }
    
    private void loadData() {
        try {
            InputStream is = getClass().getResourceAsStream(SEA_LEVEL_PATH);
            if (is == null) {
                System.err.println("     Sea level data not found: " + SEA_LEVEL_PATH);
                return;
            }
            
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(is))) {
                String line;
                Map<Integer, List<Double>> valuesByYear = new TreeMap<>();
                
                while ((line = reader.readLine()) != null) {
                    line = line.trim();
                    
                    // Skip header lines
                    if (line.startsWith("HDR") || line.isEmpty()) continue;
                    
                    // Data format: year+fraction  GMSL(cm)  smoothed(cm)
                    String[] parts = line.split("\\s+");
                    if (parts.length >= 2) {
                        try {
                            double yearFraction = Double.parseDouble(parts[0]);
                            double gmslCm = Double.parseDouble(parts[1]);
                            
                            // Convert to mm and get year
                            int year = (int) yearFraction;
                            double gmslMm = gmslCm * 10.0; // cm → mm
                            
                            // Preserve each satellite observation and derive a true calendar-year mean.
                            monthlyObservations.add(new MonthlyObservation(yearFraction, gmslMm));
                            valuesByYear.computeIfAbsent(year, ignored -> new ArrayList<>()).add(gmslMm);
                            
                        } catch (NumberFormatException e) {
                            // Skip malformed lines
                        }
                    }
                }
                valuesByYear.forEach((year, values) -> seaLevelByYear.put(year,
                    values.stream().mapToDouble(Double::doubleValue).average().orElse(0.0)));
            }
            
            System.out.println("    Loaded sea level data: " + seaLevelByYear.size() + 
                " years (" + getMinYear() + "-" + getMaxYear() + ")");
            
        } catch (IOException e) {
            System.err.println("     Error loading sea level data: " + e.getMessage());
        }
    }

    public List<MonthlyObservation> getMonthlyObservations() {
        return Collections.unmodifiableList(monthlyObservations);
    }
    
    /**
     * Get sea level change for a year (mm above 1993 baseline)
     */
    public double getSeaLevelChange(int year) {
        // Direct match
        if (seaLevelByYear.containsKey(year)) {
            return seaLevelByYear.get(year);
        }
        
        // Before 1993 - extrapolate backwards
        if (year < 1993) {
            // Historical trend: ~1.8 mm/year before satellite era
            return (year - 1993) * 1.8;
        }
        
        // Interpolate between available years
        Integer before = null, after = null;
        for (Integer y : seaLevelByYear.keySet()) {
            if (y < year) before = y;
            if (y > year && after == null) after = y;
        }
        
        if (before != null && after != null) {
            double slBefore = seaLevelByYear.get(before);
            double slAfter = seaLevelByYear.get(after);
            double fraction = (double)(year - before) / (after - before);
            return slBefore + fraction * (slAfter - slBefore);
        }
        
        // Extrapolate for future
        if (before != null && after == null) {
            // Recent trend: ~3.4 mm/year acceleration
            return seaLevelByYear.get(before) + (year - before) * 3.4;
        }
        
        return 0.0;
    }
    
    /**
     * Get annual rate of sea level rise
     */
    public double getAnnualRate(int year) {
        if (!seaLevelByYear.containsKey(year) || !seaLevelByYear.containsKey(year - 1)) {
            return 0.0;
        }
        return seaLevelByYear.get(year) - seaLevelByYear.get(year - 1);
    }
    
    /**
     * Get decadal trend
     */
    public double getDecadalTrend(int endYear) {
        int startYear = endYear - 10;
        return getSeaLevelChange(endYear) - getSeaLevelChange(startYear);
    }
    
    /**
     * Convert to cm for display
     */
    public double getSeaLevelChangeCm(int year) {
        return getSeaLevelChange(year) / 10.0;
    }
    
    public int getMinYear() {
        return seaLevelByYear.isEmpty() ? 1993 : Collections.min(seaLevelByYear.keySet());
    }
    
    public int getMaxYear() {
        return seaLevelByYear.isEmpty() ? 1993 : Collections.max(seaLevelByYear.keySet());
    }
    
    @Override
    public String toString() {
        if (seaLevelByYear.isEmpty()) return "SeaLevelData[no data]";
        int max = getMaxYear();
        double rise = getSeaLevelChange(max);
        return String.format("SeaLevelData[1993-%d, +%.1f mm rise]", max, rise);
    }
}
