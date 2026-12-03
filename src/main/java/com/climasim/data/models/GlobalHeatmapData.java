package com.climasim.data.models;

import java.util.ArrayList;
import java.util.List;

import com.climasim.visualization.ClimateColorScale;

/**
 * Represents heatmap visualization data for a specific year
 */
public class GlobalHeatmapData {
    private int year;
    private List<RegionHeatPoint> regions;
    
    public GlobalHeatmapData() {
        this.regions = new ArrayList<>();
    }
    
    public GlobalHeatmapData(int year, List<RegionHeatPoint> regions) {
        this.year = year;
        this.regions = regions != null ? regions : new ArrayList<>();
    }
    
    // Getters and Setters
    public int getYear() { 
        return year; 
    }
    
    public void setYear(int year) { 
        this.year = year; 
    }
    
    public List<RegionHeatPoint> getRegions() { 
        return regions; 
    }
    
    public void setRegions(List<RegionHeatPoint> regions) { 
        this.regions = regions != null ? regions : new ArrayList<>();
    }
    
    /**
     * Represents a single temperature data point for visualization
     */
    public static class RegionHeatPoint {
        private String name;
        private double latitude;
        private double longitude;
        private double temperature;
        private double temperatureChange; // Change from baseline (1980)
        private String color; // Hex color for visualization
        
        public RegionHeatPoint() {}
        
        public RegionHeatPoint(String name, double lat, double lon, 
                              double temp, double tempChange) {
            this.name = name;
            this.latitude = lat;
            this.longitude = lon;
            this.temperature = temp;
            this.temperatureChange = tempChange;
            this.color = ClimateColorScale.temperatureToHex((float) tempChange);
        }
        
        /**
         * Calculate color based on temperature change
         * Blue → White → Yellow → Orange → Red → Dark Red
         */
        
        
        // Getters and Setters
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        
        public double getLatitude() { return latitude; }
        public void setLatitude(double latitude) { this.latitude = latitude; }
        
        public double getLongitude() { return longitude; }
        public void setLongitude(double longitude) { this.longitude = longitude; }
        
        public double getTemperature() { return temperature; }
        public void setTemperature(double temperature) { this.temperature = temperature; }
        
        public double getTemperatureChange() { return temperatureChange; }
        public void setTemperatureChange(double change) { 
            this.temperatureChange = change;
            this.color = ClimateColorScale.temperatureToHex((float) change); // ✓ use `change`, not `tempChange`
        }
        
        public String getColor() { return color; }
        public void setColor(String color) { this.color = color; }
    }
}