package com.climasim.ml;

/**
 * ML Prediction Result
 * Contains predicted values and corresponding years
 */
public class MLPrediction {
    
    private float[] predictions;
    private int[] years;
    private String unit;
    
    public MLPrediction(float[] predictions, int[] years, String unit) {
        this.predictions = predictions;
        this.years = years;
        this.unit = unit;
    }
    
    public float[] getPredictions() {
        return predictions;
    }
    
    public int[] getYears() {
        return years;
    }
    
    public String getUnit() {
        return unit;
    }
    
    /**
     * Get prediction for specific year
     */
    public float getPredictionForYear(int year) {
        for (int i = 0; i < years.length; i++) {
            if (years[i] == year) {
                return predictions[i];
            }
        }
        return Float.NaN;  // Not found
    }
    
    /**
     * Get prediction at index
     */
    public float getPrediction(int index) {
        if (index >= 0 && index < predictions.length) {
            return predictions[index];
        }
        return Float.NaN;
    }
    
    public int getYear(int index) {
        if (index >= 0 && index < years.length) {
            return years[index];
        }
        return -1;
    }
    
    public int size() {
        return predictions.length;
    }
    
    @Override
    public String toString() {
        return String.format("MLPrediction[%d values, %d-%d %s]",
            predictions.length,
            years.length > 0 ? years[0] : 0,
            years.length > 0 ? years[years.length - 1] : 0,
            unit);
    }
}