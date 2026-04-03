package com.climasim.ml;

/**
 * ML Prediction Result
 * Contains predicted values and corresponding years
 */
public class MLPrediction {
    
    private float[] predictions;
    private int[] years;
    private String unit;
    private String modelUsed;      // Added: which model made the prediction
    private double confidence;     // Added: confidence level (0-1)
    
    // Original constructor
    public MLPrediction(float[] predictions, int[] years, String unit) {
        this(predictions, years, unit, "ML_ensemble", 0.95);
    }
    // ✅ Constructor 2: With model name (4 args) - THIS WAS MISSING
    public MLPrediction(float[] predictions, int[] years, String unit, String modelUsed) {
        this(predictions, years, unit, modelUsed, 0.95);
    }
    // Full constructor with model info
    public MLPrediction(float[] predictions, int[] years, String unit, String modelUsed, double confidence) {
        this.predictions = predictions;
        this.years = years;
        this.unit = unit;
        this.modelUsed = modelUsed;
        this.confidence = confidence;
    }
    
    // Getters
    public float[] getPredictions() {
        return predictions;
    }
    
    public int[] getYears() {
        return years;
    }
    
    public String getUnit() {
        return unit;
    }
    
    public String getModelUsed() {
        return modelUsed;
    }
    
    public double getConfidence() {
        return confidence;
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
    
    /**
     * Get year at index
     */
    public int getYear(int index) {
        if (index >= 0 && index < years.length) {
            return years[index];
        }
        return -1;
    }
    
    /**
     * Number of predictions
     */
    public int size() {
        return predictions.length;
    }
    
    /**
     * Get the last prediction value
     */
    public float getLastPrediction() {
        if (predictions.length > 0) {
            return predictions[predictions.length - 1];
        }
        return Float.NaN;
    }
    
    /**
     * Get the first year of prediction
     */
    public int getStartYear() {
        if (years.length > 0) {
            return years[0];
        }
        return -1;
    }
    
    /**
     * Get the last year of prediction
     */
    public int getEndYear() {
        if (years.length > 0) {
            return years[years.length - 1];
        }
        return -1;
    }
    
    /**
     * Get the trend (linear slope) of predictions
     */
    public float getTrend() {
        if (predictions.length < 2) return 0;
        return (predictions[predictions.length - 1] - predictions[0]) / (years.length - 1);
    }
    
    /**
     * Get the average change per year
     */
    public float getAnnualChange() {
        return getTrend();
    }
    
    @Override
    public String toString() {
        return String.format("MLPrediction[%d values, %d-%d %s, model=%s, confidence=%.2f]",
            predictions.length,
            years.length > 0 ? years[0] : 0,
            years.length > 0 ? years[years.length - 1] : 0,
            unit,
            modelUsed,
            confidence);
    }
}