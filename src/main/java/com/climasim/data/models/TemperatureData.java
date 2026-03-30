package com.climasim.data.models;

import java.util.*;

/**
 * REAL TEMPERATURE DATA - Loaded from NASA POWER API regional JSON files
 * 
 * Structure matches NASA format:
 * {
 *   "properties": {
 *     "parameter": {
 *       "T2M": {
 *         "198101": -1.59,
 *         "198102": -2.77,
 *         ...
 *       }
 *     }
 *   },
 *   "geometry": {
 *     "coordinates": [lon, lat, elevation]
 *   }
 * }
 */
public class TemperatureData {
    
    private final String regionName;
    private final double latitude;
    private final double longitude;
    private final double elevation;
    
    // Key: YYYYMM (e.g., "198101" = Jan 1981), Value: Temperature in Celsius
    private final Map<String, Double> monthlyTemperatures;
    
    public TemperatureData(String regionName, double lat, double lon, double elevation) {
        this.regionName = regionName;
        this.latitude = lat;
        this.longitude = lon;
        this.elevation = elevation;
        this.monthlyTemperatures = new HashMap<>();
    }
    
    public void addMonthlyTemp(String yearMonth, double tempCelsius) {
        monthlyTemperatures.put(yearMonth, tempCelsius);
    }
    
    /**
     * Get temperature for a specific year and month
     * @param year Year (e.g., 1981)
     * @param month Month 1-12
     * @return Temperature in Celsius, or null if not available
     */
    public Double getTemperature(int year, int month) {
        String key = String.format("%04d%02d", year, month);
        return monthlyTemperatures.get(key);
    }
    
    /**
     * Get annual average temperature for a year
     */
    public Double getAnnualAverage(int year) {
        double sum = 0;
        int count = 0;
        
        for (int month = 1; month <= 12; month++) {
            Double temp = getTemperature(year, month);
            if (temp != null) {
                sum += temp;
                count++;
            }
        }
        
        return count > 0 ? sum / count : null;
    }
    
    /**
     * Get temperature anomaly (difference from baseline period)
     * Baseline: 1981-2010 average
     */
    public Double getAnnualAnomaly(int year) {
        Double yearTemp = getAnnualAverage(year);
        if (yearTemp == null) return null;
        
        // Calculate baseline (1981-2010)
        double baselineSum = 0;
        int baselineCount = 0;
        for (int y = 1981; y <= 2010; y++) {
            Double temp = getAnnualAverage(y);
            if (temp != null) {
                baselineSum += temp;
                baselineCount++;
            }
        }
        
        if (baselineCount == 0) return null;
        double baseline = baselineSum / baselineCount;
        
        return yearTemp - baseline;
    }
    
    /**
     * Get all years with data
     */
    public List<Integer> getAvailableYears() {
        Set<Integer> years = new HashSet<>();
        for (String key : monthlyTemperatures.keySet()) {
            int year = Integer.parseInt(key.substring(0, 4));
            years.add(year);
        }
        List<Integer> sorted = new ArrayList<>(years);
        Collections.sort(sorted);
        return sorted;
    }
    
    /**
     * Get temperature trend (°C per decade)
     */
    public double getDecadalTrend() {
        List<Integer> years = getAvailableYears();
        if (years.size() < 2) return 0.0;
        
        int startYear = years.get(0);
        int endYear = years.get(years.size() - 1);
        
        Double startTemp = getAnnualAverage(startYear);
        Double endTemp = getAnnualAverage(endYear);
        
        if (startTemp == null || endTemp == null) return 0.0;
        
        double tempChange = endTemp - startTemp;
        double yearsElapsed = endYear - startYear;
        
        return (tempChange / yearsElapsed) * 10.0; // per decade
    }
    
    // Getters
    public String getRegionName() { return regionName; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public double getElevation() { return elevation; }
    public Map<String, Double> getAllMonthlyData() { return new HashMap<>(monthlyTemperatures); }
    
    @Override
    public String toString() {
        return String.format("TemperatureData[%s at (%.2f, %.2f), %d years of data]",
            regionName, latitude, longitude, getAvailableYears().size());
    }
}