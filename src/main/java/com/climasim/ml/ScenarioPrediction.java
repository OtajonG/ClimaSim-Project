package com.climasim.ml;

import java.awt.Color;

/**
 * Scenario-specific prediction
 */
public class ScenarioPrediction {
    public String scenario;
    public double[] predictions;
    public int[] years;
    public ScenarioParameters parameters;
    
    public static class ScenarioParameters {
        public double co2_growth_rate;
        public double temp_increase;
        public String description;
    }
    
    /**
     * Get scenario display name
     */
    public String getDisplayName() {
        if (scenario == null) return "Unknown";
        
        switch (scenario.toLowerCase()) {
            case "optimistic":
                return "Optimistic (Strong Climate Action)";
            case "baseline":
                return "Baseline (Current Trends)";
            case "pessimistic":
                return "Pessimistic (High Emissions)";
            default:
                return scenario;
        }
    }
    
    /**
     * Get color for this scenario
     */
    public Color getColor() {
        if (scenario == null) return Color.GRAY;
        
        switch (scenario.toLowerCase()) {
            case "optimistic":
                return new Color(50, 205, 50);  // Green
            case "baseline":
                return new Color(220, 20, 60);   // Red
            case "pessimistic":
                return new Color(255, 140, 0);   // Orange
            default:
                return Color.GRAY;
        }
    }
}