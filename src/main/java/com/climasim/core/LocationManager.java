package com.climasim.core;

import java.util.*;
import com.climasim.data.DataManager;
import com.climasim.data.models.YearlyClimateData;

/**
 * Manages all locations and their climate data
 * Supports Local, Continental, and Global views
 */
public class LocationManager {
    private static LocationManager instance;
    
    private List<LocationData> allLocations;
    private Map<String, List<LocationData>> locationsByContinent;
    private LocationData selectedLocation;
    
    private ViewMode currentViewMode = ViewMode.GLOBAL;
    
    public enum ViewMode {
        GLOBAL("Global View"),
        CONTINENTAL("Continental View"),
        LOCAL("Local View");
        
        private final String displayName;
        ViewMode(String name) { this.displayName = name; }
        public String getDisplayName() { return displayName; }
    }
    
    private LocationManager() {
        allLocations = new ArrayList<>();
        locationsByContinent = new HashMap<>();
        loadLocations();
    }
    
    public static LocationManager getInstance() {
        if (instance == null) {
            instance = new LocationManager();
        }
        return instance;
    }
    
    private void loadLocations() {
        // Major cities with real climate data
        addLocation("New York", 40.7128, -74.0060, "USA", "North America");
        addLocation("Los Angeles", 34.0522, -118.2437, "USA", "North America");
        addLocation("London", 51.5074, -0.1278, "UK", "Europe");
        addLocation("Paris", 48.8566, 2.3522, "France", "Europe");
        addLocation("Berlin", 52.5200, 13.4050, "Germany", "Europe");
        addLocation("Moscow", 55.7558, 37.6173, "Russia", "Europe");
        addLocation("Beijing", 39.9042, 116.4074, "China", "Asia");
        addLocation("Tokyo", 35.6762, 139.6503, "Japan", "Asia");
        addLocation("Shanghai", 31.2304, 121.4737, "China", "Asia");
        addLocation("Mumbai", 19.0760, 72.8777, "India", "Asia");
        addLocation("Delhi", 28.6139, 77.2090, "India", "Asia");
        addLocation("Sydney", -33.8688, 151.2093, "Australia", "Oceania");
        addLocation("Melbourne", -37.8136, 144.9631, "Australia", "Oceania");
        addLocation("Cape Town", -33.9249, 18.4241, "South Africa", "Africa");
        addLocation("Nairobi", -1.2921, 36.8219, "Kenya", "Africa");
        addLocation("Cairo", 30.0444, 31.2357, "Egypt", "Africa");
        addLocation("Lagos", 6.5244, 3.3792, "Nigeria", "Africa");
        addLocation("Sao Paulo", -23.5505, -46.6333, "Brazil", "South America");
        addLocation("Buenos Aires", -34.6037, -58.3816, "Argentina", "South America");
        addLocation("Rio de Janeiro", -22.9068, -43.1729, "Brazil", "South America");
        
        System.out.println("Loaded " + allLocations.size() + " locations for climate analysis");
    }
    
    private void addLocation(String name, double lat, double lon, String country, String continent) {
        LocationData loc = new LocationData(name, lat, lon, country, continent);
        allLocations.add(loc);
        
        locationsByContinent.computeIfAbsent(continent, k -> new ArrayList<>()).add(loc);
        
        // Load climate data for this location
        loadClimateDataForLocation(loc);
    }
    
    private void loadClimateDataForLocation(LocationData loc) {
        DataManager dataManager = DataManager.getInstance();
        
        // Load data for years 1980-2024
        for (int year = 1980; year <= 2024; year++) {
            YearlyClimateData yearData = dataManager.getClimateDataForYear(year);
            if (yearData != null) {
                loc.setTemperatureAnomaly(year, yearData.getTemperatureAnomaly());
                loc.setSeaLevelRise(year, yearData.getSeaLevelChange());
                loc.setCo2Level(year, yearData.getCo2Level());
                loc.setExtremeEvents(year, yearData.getExtremeWeatherEvents());
            }
        }
        
        applyLocationAdjustments(loc);
    }
    
    private void applyLocationAdjustments(LocationData loc) {
        boolean isCoastal = isCoastalCity(loc.getName());
        boolean isTropical = Math.abs(loc.getLatitude()) < 23.5;
        
        for (int year = 1980; year <= 2024; year++) {
            double tempAdjust = 0.0;
            double seaAdjust = 0.0;
            
            if (isCoastal) {
                seaAdjust += 0.3; 
            }
            if (isTropical) {
                tempAdjust += 0.2; 
            }
            if (loc.getLatitude() > 60) {
                tempAdjust += 0.5; 
            }
            
            loc.setTemperatureAnomaly(year, loc.getTemperatureAnomaly(year) + tempAdjust);
            loc.setSeaLevelRise(year, loc.getSeaLevelRise(year) + seaAdjust);
        }
    }
    
    private boolean isCoastalCity(String name) {
        String[] coastal = {"New York", "Los Angeles", "London", "Shanghai", "Mumbai", 
                            "Sydney", "Cape Town", "Rio de Janeiro", "Tokyo"};
        return Arrays.asList(coastal).contains(name);
    }
    
    public List<LocationData> getAllLocations() { return allLocations; }
    
    public List<LocationData> getLocationsByContinent(String continent) {
        return locationsByContinent.getOrDefault(continent, new ArrayList<>());
    }
    
    public List<String> getAllContinents() {
        return new ArrayList<>(locationsByContinent.keySet());
    }
    
    public LocationData getLocationByName(String name) {
        return allLocations.stream()
            .filter(l -> l.getName().equalsIgnoreCase(name))
            .findFirst()
            .orElse(null);
    }
    
    public LocationData getLocationByLatLon(double lat, double lon) {
        return allLocations.stream()
            .min((a, b) -> Double.compare(geoDistance(a, lat, lon), geoDistance(b, lat, lon)))
            .orElse(null);
    }

    private double geoDistance(LocationData loc, double lat, double lon) {
        double dLat = loc.getLatitude() - lat;
        double dLon = loc.getLongitude() - lon;
        if (dLon > 180) dLon -= 360;
        if (dLon < -180) dLon += 360;
        dLon *= Math.cos(Math.toRadians(lat));  // same correction checkHover() already uses
        return Math.hypot(dLat, dLon);
    }
    
    public void setSelectedLocation(LocationData loc) { this.selectedLocation = loc; }
    public LocationData getSelectedLocation() { return selectedLocation; }
    
    public void setViewMode(ViewMode mode) { this.currentViewMode = mode; }
    public ViewMode getCurrentViewMode() { return currentViewMode; }
    
    public List<LocationData> getLocationsForCurrentView() {
        switch (currentViewMode) {
            case LOCAL:
                if (selectedLocation != null) {
                    return java.util.Arrays.asList(selectedLocation);
                }
                return new java.util.ArrayList<>();
            case CONTINENTAL:
                if (selectedLocation != null) {
                    return getLocationsByContinent(selectedLocation.getContinent());
                }
                return allLocations;
            case GLOBAL:
            default:
                return allLocations;
        }
    }
    
    public String getViewTitle() {
        switch (currentViewMode) {
            case LOCAL:
                return selectedLocation != null ? selectedLocation.getName() : "Select a location";
            case CONTINENTAL:
                return selectedLocation != null ? selectedLocation.getContinent() : "Select a continent";
            case GLOBAL:
                return "Global Climate Overview";
            default:
                return "Climate Data";
        }
    }
}