package com.climasim.core;

import java.util.HashMap;
import java.util.Map;

/**
 * Stores climate data for a specific geographic location
 */
public class LocationData {
    private String name;
    private double latitude;
    private double longitude;
    private String country;
    private String continent;
    
    // Climate data by year
    private Map<Integer, Double> temperatureAnomaly;
    private Map<Integer, Double> seaLevelRise;
    private Map<Integer, Double> co2Level;
    private Map<Integer, Double> deforestationRate;
    private Map<Integer, Integer> extremeEvents;
    
    // Severity (0-1)
    private double currentSeverity;
    private String primaryIssue;
    
    public LocationData(String name, double lat, double lon, String country, String continent) {
        this.name = name;
        this.latitude = lat;
        this.longitude = lon;
        this.country = country;
        this.continent = continent;
        this.temperatureAnomaly = new HashMap<>();
        this.seaLevelRise = new HashMap<>();
        this.co2Level = new HashMap<>();
        this.deforestationRate = new HashMap<>();
        this.extremeEvents = new HashMap<>();
        this.currentSeverity = 0.0;
        this.primaryIssue = "Unknown";
    }
    
    // Getters
    public String getName() { return name; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public String getCountry() { return country; }
    public String getContinent() { return continent; }
    public double getCurrentSeverity() { return currentSeverity; }
    public String getPrimaryIssue() { return primaryIssue; }
    
    public double getTemperatureAnomaly(int year) {
        return temperatureAnomaly.getOrDefault(year, 0.0);
    }
    
    public double getSeaLevelRise(int year) {
        return seaLevelRise.getOrDefault(year, 0.0);
    }
    
    public double getCo2Level(int year) {
        return co2Level.getOrDefault(year, 0.0);
    }
    
    public int getExtremeEvents(int year) {
        return extremeEvents.getOrDefault(year, 0);
    }
    
    // Setters for data loading
    public void setTemperatureAnomaly(int year, double value) {
        temperatureAnomaly.put(year, value);
        updateSeverity();
    }
    
    public void setSeaLevelRise(int year, double value) {
        seaLevelRise.put(year, value);
        updateSeverity();
    }
    
    public void setCo2Level(int year, double value) {
        co2Level.put(year, value);
        updateSeverity();
    }
    
    public void setExtremeEvents(int year, int count) {
        extremeEvents.put(year, count);
        updateSeverity();
    }
    
    private void updateSeverity() {
        int latestYear = 2024;
        double severity = 0.0;
        int metricCount = 0;
        
        if (temperatureAnomaly.containsKey(latestYear)) {
            severity += Math.min(1.0, temperatureAnomaly.get(latestYear) / 3.0);
            metricCount++;
        }
        if (seaLevelRise.containsKey(latestYear)) {
            severity += Math.min(1.0, seaLevelRise.get(latestYear) / 500.0);
            metricCount++;
        }
        if (co2Level.containsKey(latestYear)) {
            severity += Math.min(1.0, (co2Level.get(latestYear) - 280) / 300.0);
            metricCount++;
        }
        
        this.currentSeverity = metricCount > 0
            ? Math.min(1.0, Math.max(0.0, severity / metricCount))
            : 0.0;
        
        // Determine primary issue
        if (temperatureAnomaly.getOrDefault(latestYear, 0.0) > 1.5) {
            primaryIssue = "Extreme Warming";
        } else if (seaLevelRise.getOrDefault(latestYear, 0.0) > 200) {
            primaryIssue = "Sea Level Rise";
        } else if (co2Level.getOrDefault(latestYear, 0.0) > 450) {
            primaryIssue = "CO2 Pollution";
        } else if (extremeEvents.getOrDefault(latestYear, 0) > 100) {
            primaryIssue = "Extreme Weather";
        } else {
            primaryIssue = "Climate Impact";
        }
    }
    
    public String getFormattedTemperature(int year) {
        return String.format("%+.1f°C", getTemperatureAnomaly(year));
    }
    
    public String getFormattedSeaLevel(int year) {
        return String.format("+%.0f mm", getSeaLevelRise(year));
    }
    
    public String getFormattedCo2(int year) {
        return String.format("%.0f ppm", getCo2Level(year));
    }
    
    // ✅ EMOJIS REMOVED - Using clean ASCII indicators
    public String getSeverityColor() {
        if (currentSeverity > 0.7) return "[!]";
        if (currentSeverity > 0.4) return "[*]";
        if (currentSeverity > 0.2) return "[-]";
        return "[+]";
    }
    
    public String getSeverityText() {
        if (currentSeverity > 0.7) return "CRITICAL";
        if (currentSeverity > 0.4) return "HIGH";
        if (currentSeverity > 0.2) return "MODERATE";
        return "LOW";
    }
    
    @Override
    public String toString() {
        return name + " (" + country + ") - " + getSeverityText();
    }
}