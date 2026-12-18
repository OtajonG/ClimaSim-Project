package com.climasim.data.models;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Represents all climate data for a specific year
 */
public class YearlyClimateData {

    private int year;
    private List<ClimateIssue> majorIssues;
    private List<Solution> solutions;

    // NEW: Add summary field to match JSON structure
    private String summary;

    // Fields that match DataManager expectations
    private float globalTemperature; // DataManager sets this
    private float globalTemperatureAnomaly; // DataManager sets this
    private float co2Level; // DataManager sets this
    private float seaLevelChange; // DataManager sets this
    private float arcticIceExtent; // DataManager sets this
    private float oceanPH; // DataManager sets this
    private float globalForestCover; // DataManager sets this
    private boolean globalForestCoverAvailable;
    private int extremeWeatherEvents; // DataManager sets this

    // Regional data that DataManager sets
    private Map<String, Float> regionalTemperatures;
    private Map<String, Float> regionalPrecipitation;

    // Default constructor for JSON deserialization
    public YearlyClimateData() {
        this.majorIssues = new ArrayList<>();
        this.solutions = new ArrayList<>();
        this.regionalTemperatures = new HashMap<>();
        this.regionalPrecipitation = new HashMap<>();
    }

        // REPLACE the constructor with this:
    public YearlyClimateData(int year) {
        this();
        this.year = year;
        
    }


    /**
     * Generate a comprehensive summary based on the climate data
     */
    private String generateSummary() {
        // DataManager will set the summary with real data
        // This is just a fallback
        return "";
    }

    // Getters and setters
    public int getYear() {
        return year;
    }

    public void setYear(int year) {
        this.year = year;
    }

    public List<ClimateIssue> getMajorIssues() {
        return majorIssues;
    }

    public void setMajorIssues(List<ClimateIssue> majorIssues) {
        this.majorIssues = majorIssues;
    }

    public List<Solution> getSolutions() {
        return solutions;
    }

    public void setSolutions(List<Solution> solutions) {
        this.solutions = solutions;
    }

    public float getGlobalTemperature() {
        return globalTemperature;
    }

    public void setGlobalTemperature(float globalTemperature) {
        this.globalTemperature = globalTemperature;
    }

    public float getTemperatureAnomaly() {
        return globalTemperatureAnomaly;
    }

    public void setTemperatureAnomaly(float temperatureAnomaly) {
        this.globalTemperatureAnomaly = temperatureAnomaly;
    }

    // Keep the old method name for backward compatibility
    public float getGlobalTemperatureAnomaly() {
        return globalTemperatureAnomaly;
    }

    public float getCo2Level() {
        return co2Level;
    }

    public void setCo2Level(float co2Level) {
        this.co2Level = co2Level;
    }

    public float getSeaLevelChange() {
        return seaLevelChange;
    }

    public void setSeaLevelChange(float seaLevelChange) {
        this.seaLevelChange = seaLevelChange;
    }

    public float getArcticIceExtent() {
        return arcticIceExtent;
    }

    public void setArcticIceExtent(float arcticIceExtent) {
        this.arcticIceExtent = arcticIceExtent;
    }

    public float getOceanPH() {
        return oceanPH;
    }

    public void setOceanPH(float oceanPH) {
        this.oceanPH = oceanPH;
    }

    public float getGlobalForestCover() {
        return globalForestCover;
    }

    public void setGlobalForestCover(float globalForestCover) {
        this.globalForestCover = globalForestCover;
    }

    public boolean isGlobalForestCoverAvailable() {
        return globalForestCoverAvailable;
    }

    public void setGlobalForestCoverAvailable(boolean available) {
        this.globalForestCoverAvailable = available && Float.isFinite(globalForestCover)
            && globalForestCover >= 0.0f;
    }

    public int getExtremeWeatherEvents() {
        return extremeWeatherEvents;
    }

    public void setExtremeWeatherEvents(int extremeWeatherEvents) {
        this.extremeWeatherEvents = extremeWeatherEvents;
    }

    public Map<String, Float> getRegionalTemperatures() {
        return regionalTemperatures;
    }

    public void setRegionalTemperatures(Map<String, Float> regionalTemperatures) {
        this.regionalTemperatures = regionalTemperatures;
    }

    public Map<String, Float> getRegionalPrecipitation() {
        return regionalPrecipitation;
    }

    public void setRegionalPrecipitation(Map<String, Float> regionalPrecipitation) {
        this.regionalPrecipitation = regionalPrecipitation;
    }

    // NEW: Summary field getter and setter for JSON serialization/deserialization
    public String getSummary() {
        // If summary is null or empty, generate it dynamically
        if (summary == null || summary.isEmpty()) {
            summary = generateSummary();
        }
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    /**
     * Get regional temperature for a specific region
     */
    public Float getRegionalTemperature(String region) {
        return regionalTemperatures != null ? regionalTemperatures.get(region) : null;
    }

    /**
     * Get regional precipitation for a specific region
     */
    public Float getRegionalPrecipitation(String region) {
        return regionalPrecipitation != null ? regionalPrecipitation.get(region) : null;
    }

    @Override
    public String toString() {
        return "YearlyClimateData{" +
                "year=" + year +
                ", globalTemperature=" + globalTemperature +
                ", globalTemperatureAnomaly=" + globalTemperatureAnomaly +
                ", co2Level=" + co2Level +
                ", seaLevelChange=" + seaLevelChange +
                ", arcticIceExtent=" + arcticIceExtent +
                ", oceanPH=" + oceanPH +
                ", globalForestCover=" + globalForestCover +
                ", extremeWeatherEvents=" + extremeWeatherEvents +
                ", summary='" + getSummary() + '\'' +
                '}';
    }
}
