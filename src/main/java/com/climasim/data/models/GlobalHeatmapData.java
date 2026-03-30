package com.climasim.data.models;

import java.util.ArrayList;
import java.util.List;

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
            this.color = calculateColor(tempChange);
        }
        
        /**
         * Calculate color based on temperature change
         * Blue → White → Yellow → Orange → Red → Dark Red
         */
        private String calculateColor(double change) {
            if (change < 0.3) return "#E0F0FF"; // Light Blue (minimal change)
            if (change < 0.6) return "#FFFFCC"; // Light Yellow
            if (change < 1.0) return "#FFFF00"; // Yellow
            if (change < 1.5) return "#FFA500"; // Orange
            if (change < 2.0) return "#FF4500"; // Orange-Red
            if (change < 2.5) return "#FF0000"; // Red
            if (change < 3.0) return "#CC0000"; // Dark Red
            return "#8B0000"; // Very Dark Red (extreme)
        }
        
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
            this.color = calculateColor(change); // Recalculate color
        }
        
        public String getColor() { return color; }
        public void setColor(String color) { this.color = color; }
    }
}