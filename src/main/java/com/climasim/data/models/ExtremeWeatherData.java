package com.climasim.data.models;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * REAL EXTREME WEATHER DATA - Loaded from EM-DAT International Disaster Database
 * Counts natural disasters per year
 */
public class ExtremeWeatherData {
    
    // Year → Count of disasters
    private final Map<Integer, Integer> disastersByYear;
    private final List<DisasterEvent> disasterEvents = new ArrayList<>();

    private static final String DISASTER_DATA_PATH = "/data/climate/disaster/emdat_disasters.csv";
    
    public ExtremeWeatherData() {
        this.disastersByYear = new TreeMap<>();
        loadData();
    }
    
    private void loadData() {
        try {
            InputStream is = getClass().getResourceAsStream(DISASTER_DATA_PATH);
            if (is == null) {
                System.err.println("     Disaster data not found: " + DISASTER_DATA_PATH);
                return;
            }
            
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(is))) {
                String line = reader.readLine(); // Skip header
                
                while ((line = reader.readLine()) != null) {
                    // Handle CSV with commas inside quoted fields
                    // Column 26 is "Start Year" but we need to parse carefully
                    
                    try {
                        // Split by comma, but respect quotes
                        String[] parts = parseCsvLine(line);
                        
                        // Start Year is column index 25 (26th column)
                        if (parts.length > 25) {
                            String yearStr = parts[25].trim();
                            
                            // Remove quotes if present
                            yearStr = yearStr.replace("\"", "");
                            
                            // Parse year - must be 4 digits
                            if (yearStr.length() == 4) {
                                int year = Integer.parseInt(yearStr);
                                
                                // Only count disasters from 1900-2024
                                if (year >= 1900 && year <= 2024) {
                                    disastersByYear.put(year, disastersByYear.getOrDefault(year, 0) + 1);
                                    // After: disastersByYear.put(year, ...)
                                    // Add:
                                    // REMOVE the entire inner try block that handles lat/lon and replace with:
                                    if (parts.length > 23) {
                                        try {
                                            String latStr = parts[22].trim().replace("\"", "");
                                            String lonStr = parts[23].trim().replace("\"", "");
                                            String iso3   = parts.length > 9  ? parts[9].trim().replace("\"","")  : "";
                                            String type   = parts.length > 5  ? parts[5].trim().replace("\"","")  : "Unknown";
                                            String country= parts.length > 10 ? parts[10].trim().replace("\"","") : "Unknown";
                                            String loc    = parts.length > 13 ? parts[13].trim().replace("\"","") : "";

                                            float lat, lon;
                                            boolean hasCoords = false;

                                            // Try real coordinates from CSV first
                                            if (!latStr.isEmpty() && !lonStr.isEmpty()) {
                                                try {
                                                    lat = Float.parseFloat(latStr);
                                                    lon = Float.parseFloat(lonStr);
                                                    hasCoords = true;
                                                    disasterEvents.add(new DisasterEvent(year, lat, lon, type, country, loc));
                                                } catch (NumberFormatException ignored) {}
                                            }

                                            // Fallback: use real country centroid from countries.csv
                                            if (!hasCoords) {
                                                float[] coords = CountryCoordinates.getInstance().getCoords(iso3);
                                                if (coords != null) {
                                                    disasterEvents.add(new DisasterEvent(year, coords[0], coords[1], type, country, loc));
                                                }
                                                // If coords still null — we skip. No fake data.
                                            }

                                        } catch (Exception ignored) {}
                                    }
                                }
                            }
                        }
                    } catch (NumberFormatException e) {
                        // Skip malformed lines
                    }
                }
            }
            
            System.out.println("    Loaded disaster data: " + disastersByYear.size() + 
                " years (" + getMinYear() + "-" + getMaxYear() + ")");
            System.out.println("   Total disasters: " + getTotalDisasters());
            
        } catch (IOException e) {
            System.err.println("     Error loading disaster data: " + e.getMessage());
        }
    }
    
    /**
     * Parse CSV line respecting quoted fields
     */
    private String[] parseCsvLine(String line) {
        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            
            if (c == '"') {
                inQuotes = !inQuotes;
            } else if (c == ',' && !inQuotes) {
                result.add(current.toString());
                current = new StringBuilder();
            } else {
                current.append(c);
            }
        }
        
        result.add(current.toString());
        return result.toArray(new String[0]);
    }
   // Add inner class:
    public static class DisasterEvent {
        public final int year;
        public final float lat;
        public final float lon;
        public final String type;
        public final String country;
        public final String location;
        
        public DisasterEvent(int year, float lat, float lon, 
                            String type, String country, String location) {
            this.year     = year;
            this.lat      = lat;
            this.lon      = lon;
            this.type     = type;
            this.country  = country;
            this.location = location;
        }
    }

    public List<DisasterEvent> getEventsForYear(int year) {
        List<DisasterEvent> result = new ArrayList<>();
        for (DisasterEvent e : disasterEvents) {
            if (e.year == year) result.add(e);
        }
        return result;
    }

    /** Read-only snapshot used by location profile aggregation. */
    public List<DisasterEvent> getAllEvents() {
        return Collections.unmodifiableList(new ArrayList<>(disasterEvents));
    }
    /**
     * Get disaster count for a specific year
     */
    public int getDisasterCount(int year) {
        return disastersByYear.getOrDefault(year, 0);
    }
    
    /**
     * Get average disasters per year in a range
     */
    public double getAverageDisasters(int startYear, int endYear) {
        int sum = 0;
        int count = 0;
        for (int year = startYear; year <= endYear; year++) {
            if (disastersByYear.containsKey(year)) {
                sum += disastersByYear.get(year);
                count++;
            }
        }
        return count > 0 ? (double) sum / count : 0.0;
    }
    
    /**
     * Get decadal trend (increase in disasters per decade)
     */
    public double getDecadalTrend(int endYear) {
        int startYear = endYear - 10;
        double recent = getAverageDisasters(endYear - 4, endYear);
        double past = getAverageDisasters(startYear, startYear + 4);
        return recent - past;
    }
    
    /**
     * Get total disasters recorded
     */
    public int getTotalDisasters() {
        return disastersByYear.values().stream().mapToInt(Integer::intValue).sum();
    }
    
    /**
     * Get all years with data
     */
    public List<Integer> getAvailableYears() {
        return new ArrayList<>(disastersByYear.keySet());
    }
    
    public int getMinYear() {
        return disastersByYear.isEmpty() ? 0 : Collections.min(disastersByYear.keySet());
    }
    
    public int getMaxYear() {
        return disastersByYear.isEmpty() ? 0 : Collections.max(disastersByYear.keySet());
    }
    
    @Override
    public String toString() {
        if (disastersByYear.isEmpty()) return "ExtremeWeatherData[no data]";
        int min = getMinYear();
        int max = getMaxYear();
        double avgRecent = getAverageDisasters(max - 10, max);
        return String.format("ExtremeWeatherData[%d-%d, avg %.0f/year recently]", 
            min, max, avgRecent);
    }
}
