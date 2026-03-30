package com.climasim.ml;

/**
 * Server status and model information
 */
public class ServerStatus {
    public String status;
    public String model_type;
    public ModelStatus models;
    public String[] features;
    
    public static class ModelStatus {
        public boolean transformer;
        public boolean lstm;
        public boolean gru;
        public boolean xgboost;
        public boolean pinn;
        
        /**
         * Count how many models are loaded
         */
        public int getModelCount() {
            int count = 0;
            if (transformer) count++;
            if (lstm) count++;
            if (gru) count++;
            if (xgboost) count++;
            if (pinn) count++;
            return count;
        }
        
        /**
         * Get list of active models
         */
        public String[] getActiveModels() {
            java.util.ArrayList<String> active = new java.util.ArrayList<>();
            if (transformer) active.add("Transformer");
            if (lstm) active.add("LSTM");
            if (gru) active.add("GRU");
            if (xgboost) active.add("XGBoost");
            if (pinn) active.add("Physics-Informed NN");
            return active.toArray(new String[0]);
        }
    }
    
    /**
     * Check if server is ready for predictions
     */
    public boolean isReady() {
        return "running".equalsIgnoreCase(status) && 
               models != null && 
               models.getModelCount() > 0;
    }
}