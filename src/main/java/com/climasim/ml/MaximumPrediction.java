package com.climasim.ml;

import com.google.gson.annotations.SerializedName;

/**
 * Maximum prediction with ensemble results
 * Contains predictions from all 5 models with uncertainty
 */
public class MaximumPrediction {
    
    // Core prediction data
    public PredictionData predictions;
    public int[] years;
    public ModelWeights model_contributions;
    public TippingPoints tipping_points;
    public String unit;
    public double confidence_level;
    public String model_type;
    public void setYears(int[] years) {
        this.years = years;
    }
    
    public void setMean(float[] mean) {
        if (this.predictions == null) {
            this.predictions = new PredictionData();
        }
        this.predictions.mean = toDoubleArray(mean);
    }
    
    public void setLower95(float[] lower95) {
        if (this.predictions == null) {
            this.predictions = new PredictionData();
        }
        this.predictions.lower_95 = toDoubleArray(lower95);
    }
    
    public void setUpper95(float[] upper95) {
        if (this.predictions == null) {
            this.predictions = new PredictionData();
        }
        this.predictions.upper_95 = toDoubleArray(upper95);
    }
    
    public void setUncertainty(float[] uncertainty) {
        if (this.predictions == null) {
            this.predictions = new PredictionData();
        }
        this.predictions.uncertainty = toDoubleArray(uncertainty);
    }
    
    public void setModelContributions(ModelWeights contributions) {
        this.model_contributions = contributions;
    }
    
    public void setUnit(String unit) {
        this.unit = unit;
    }
    
    public void setModelType(String modelType) {
        this.model_type = modelType;
    }
    
    // Helper to convert float[] to double[]
    private double[] toDoubleArray(float[] arr) {
        if (arr == null) return null;
        double[] result = new double[arr.length];
        for (int i = 0; i < arr.length; i++) {
            result[i] = arr[i];
        }
        return result;
    }
    // =========================================================================
    // Inner Classes
    // =========================================================================
    
    public static class PredictionData {
        public double[] mean;           // Best estimate
        public double[] lower_95;       // 95% CI lower bound
        public double[] upper_95;       // 95% CI upper bound
        public double[] uncertainty;    // Uncertainty (std dev)
        
        public double getMeanForYear(int year, int[] yearsArray) {
            for (int i = 0; i < yearsArray.length; i++) {
                if (yearsArray[i] == year) {
                    return mean[i];
                }
            }
            return Double.NaN;
        }
        
        public double getLowerForYear(int year, int[] yearsArray) {
            for (int i = 0; i < yearsArray.length; i++) {
                if (yearsArray[i] == year) {
                    return lower_95[i];
                }
            }
            return Double.NaN;
        }
        
        public double getUpperForYear(int year, int[] yearsArray) {
            for (int i = 0; i < yearsArray.length; i++) {
                if (yearsArray[i] == year) {
                    return upper_95[i];
                }
            }
            return Double.NaN;
        }
        
        public double getUncertaintyForYear(int year, int[] yearsArray) {
            for (int i = 0; i < yearsArray.length; i++) {
                if (yearsArray[i] == year) {
                    return uncertainty[i];
                }
            }
            return Double.NaN;
        }
        
        public double getConfidenceRange() {
            if (mean == null || mean.length == 0) return 0;
            double avgUncertainty = 0;
            for (double u : uncertainty) {
                avgUncertainty += u;
            }
            return avgUncertainty / uncertainty.length;
        }
    }
    
    public static class ModelWeights {
        @SerializedName("transformer")
        public double transformer;
        
        @SerializedName("lstm")
        public double lstm;
        
        @SerializedName("gru")
        public double gru;
        
        @SerializedName("xgboost")
        public double xgboost;
        
        @SerializedName("pinn")
        public double pinn;
        
        /**
         * Get the model with the highest weight
         */
        public String getTopModel() {
            double max = Math.max(Math.max(transformer, lstm), 
                        Math.max(Math.max(gru, xgboost), pinn));
            
            if (max == transformer) return "Transformer";
            if (max == lstm) return "LSTM";
            if (max == gru) return "GRU";
            if (max == xgboost) return "XGBoost";
            return "Physics-Informed NN";
        }
        
        /**
         * Get the weight of the top model
         */
        public double getTopModelWeight() {
            return Math.max(Math.max(transformer, lstm), 
                        Math.max(Math.max(gru, xgboost), pinn));
        }
        
        /**
         * Count how many models are active (weight > 0.01)
         */
        public int getActiveModelCount() {
            int count = 0;
            if (transformer > 0.01) count++;
            if (lstm > 0.01) count++;
            if (gru > 0.01) count++;
            if (xgboost > 0.01) count++;
            if (pinn > 0.01) count++;
            return count;
        }
        
        /**
         * Get the ensemble diversity score (0 = all same weight, 1 = one dominates)
         */
        public double getDiversityScore() {
            double maxWeight = getTopModelWeight();
            return 1.0 - maxWeight;
        }
        
        @Override
        public String toString() {
            return String.format("Transformer: %.3f, LSTM: %.3f, GRU: %.3f, XGBoost: %.3f, PINN: %.3f",
                transformer, lstm, gru, xgboost, pinn);
        }
    }
    
    public static class TippingPoints {
        @SerializedName("ice_free_summer")
        public Integer ice_free_summer;  // Year when < 1M km²
        
        @SerializedName("proximity_analysis")
        public ProximityAnalysis proximity_analysis;
        
        public static class ProximityAnalysis {
            @SerializedName("ice_free_summer")
            public TippingPoint ice_free_summer;
            
            @SerializedName("permafrost_collapse")
            public TippingPoint permafrost_collapse;
            
            @SerializedName("greenland_collapse")
            public TippingPoint greenland_collapse;
            
            @SerializedName("amazon_dieback")
            public TippingPoint amazon_dieback;
        }
        
        public static class TippingPoint {
            public double proximity;      // 0-1, how close we are
            public String impact;          // Description of impact
            
            public boolean isCritical() {
                return proximity > 0.7;
            }
            
            public boolean isApproaching() {
                return proximity > 0.3;
            }
            
            public String getStatus() {
                if (proximity > 0.9) return "IMMINENT";
                if (proximity > 0.7) return "CRITICAL";
                if (proximity > 0.4) return "APPROACHING";
                if (proximity > 0.2) return "ELEVATED";
                return "LOW";
            }
        }
        
        public boolean hasIceFreeSummer() {
            return ice_free_summer != null && ice_free_summer > 0;
        }
        
        public int getIceFreeSummerYear() {
            return ice_free_summer != null ? ice_free_summer : -1;
        }
    }
    
    // =========================================================================
    // Helper Methods
    // =========================================================================
    
    /**
     * Get the mean prediction for a specific year
     */
    public double getPredictionForYear(int year) {
        if (predictions == null || years == null) return Double.NaN;
        for (int i = 0; i < years.length; i++) {
            if (years[i] == year) {
                return predictions.mean[i];
            }
        }
        return Double.NaN;
    }
    
    /**
     * Get the lower bound (95% CI) for a specific year
     */
    public double getLowerBoundForYear(int year) {
        if (predictions == null || years == null) return Double.NaN;
        for (int i = 0; i < years.length; i++) {
            if (years[i] == year) {
                return predictions.lower_95[i];
            }
        }
        return Double.NaN;
    }
    
    /**
     * Get the upper bound (95% CI) for a specific year
     */
    public double getUpperBoundForYear(int year) {
        if (predictions == null || years == null) return Double.NaN;
        for (int i = 0; i < years.length; i++) {
            if (years[i] == year) {
                return predictions.upper_95[i];
            }
        }
        return Double.NaN;
    }
    
    /**
     * Get uncertainty for a specific year
     */
    public double getUncertaintyForYear(int year) {
        if (predictions == null || years == null) return Double.NaN;
        for (int i = 0; i < years.length; i++) {
            if (years[i] == year) {
                return predictions.uncertainty[i];
            }
        }
        return Double.NaN;
    }
    
    /**
     * Get the start year of predictions
     */
    public int getStartYear() {
        if (years != null && years.length > 0) {
            return years[0];
        }
        return -1;
    }
    
    /**
     * Get the end year of predictions
     */
    public int getEndYear() {
        if (years != null && years.length > 0) {
            return years[years.length - 1];
        }
        return -1;
    }
    
    /**
     * Get the number of prediction years
     */
    public int getYearCount() {
        return years != null ? years.length : 0;
    }
    
    /**
     * Check if this is a valid prediction
     */
    public boolean isValid() {
        return predictions != null && 
               predictions.mean != null && 
               predictions.mean.length > 0 &&
               years != null &&
               years.length > 0;
    }
    
    /**
     * Get the predicted trend (increase or decrease)
     */
    public double getTrend() {
        if (!isValid() || predictions.mean.length < 2) return 0;
        return predictions.mean[predictions.mean.length - 1] - predictions.mean[0];
    }
    
    /**
     * Get the average annual change
     */
    public double getAnnualChange() {
        if (!isValid() || predictions.mean.length < 2) return 0;
        return getTrend() / (predictions.mean.length - 1);
    }
    
    /**
     * Format prediction as string
     */
    public String formatPrediction(int year) {
        double pred = getPredictionForYear(year);
        if (Double.isNaN(pred)) return "N/A";
        return String.format("%.2f %s", pred, unit);
    }
    
    /**
     * Format with confidence interval
     */
    public String formatWithCI(int year) {
        double pred = getPredictionForYear(year);
        double lower = getLowerBoundForYear(year);
        double upper = getUpperBoundForYear(year);
        if (Double.isNaN(pred)) return "N/A";
        return String.format("%.2f [%.2f-%.2f] %s", pred, lower, upper, unit);
    }
    
    @Override
    public String toString() {
        if (!isValid()) return "MaximumPrediction[invalid]";
        return String.format("MaximumPrediction[%d years, %s, model_weights=%s]",
            years.length, unit, model_contributions != null ? model_contributions.toString() : "none");
    }
}