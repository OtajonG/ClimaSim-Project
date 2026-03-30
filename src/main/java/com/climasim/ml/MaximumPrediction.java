package com.climasim.ml;

import com.google.gson.annotations.SerializedName;

/**
 * Maximum prediction with ensemble results
 */
public class MaximumPrediction {
    public PredictionData predictions;
    public int[] years;
    public ModelWeights model_contributions;
    public TippingPoints tipping_points;
    public String unit;
    public double confidence_level;
    
    public static class PredictionData {
        public double[] mean;           // Best estimate
        public double[] lower_95;       // 95% CI lower bound
        public double[] upper_95;       // 95% CI upper bound
        public double[] uncertainty;    // Uncertainty (std dev)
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
        
        public String getTopModel() {
            double max = Math.max(Math.max(transformer, lstm), 
                        Math.max(Math.max(gru, xgboost), pinn));
            
            if (max == transformer) return "Transformer";
            if (max == lstm) return "LSTM";
            if (max == gru) return "GRU";
            if (max == xgboost) return "XGBoost";
            return "Physics-Informed NN";
        }
        
        public int getActiveModelCount() {
            int count = 0;
            if (transformer > 0.01) count++;
            if (lstm > 0.01) count++;
            if (gru > 0.01) count++;
            if (xgboost > 0.01) count++;
            if (pinn > 0.01) count++;
            return count;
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
        }
        
        public static class TippingPoint {
            public double proximity;  // 0-1, how close we are
            public String impact;     // Description
        }
    }
}