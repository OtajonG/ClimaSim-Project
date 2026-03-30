package com.climasim.ml;

import org.json.*;
import java.net.http.*;
import java.net.URI;
import java.util.*;

/**
 * ML Prediction Client - Calls Python ML server for climate predictions
 */
public class MLPredictionClient {
    
    private static final String ML_SERVER_URL = "http://localhost:5000";
    private HttpClient client;
    private boolean serverAvailable = false;
    
    public MLPredictionClient() {
        this.client = HttpClient.newHttpClient();
        checkServerHealth();
    }
    
    /**
     * Check if ML server is running
     */
    public boolean checkServerHealth() {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(ML_SERVER_URL + "/health"))
                .GET()
                .build();
            
            HttpResponse<String> response = client.send(request,
                HttpResponse.BodyHandlers.ofString());
            
            if (response.statusCode() == 200) {
                JSONObject health = new JSONObject(response.body());
                serverAvailable = health.getString("status").equals("running");
                
                if (serverAvailable) {
                    System.out.println("✅ ML Server is running");
                    JSONObject models = health.getJSONObject("models_loaded");
                    System.out.println("   Temperature model: " + models.getBoolean("temperature"));
                    System.out.println("   CO2 model: " + models.getBoolean("co2"));
                    System.out.println("   Ice model: " + models.getBoolean("ice"));
                }
                
                return serverAvailable;
            }
        } catch (Exception e) {
            System.err.println("⚠️  ML Server not available: " + e.getMessage());
            serverAvailable = false;
        }
        
        return false;
    }
    
    /**
     * Predict future temperatures
     */
    public MLPrediction predictTemperature(float[] historicalTemps, int yearsAhead) {
        if (!serverAvailable) {
            System.err.println("ML Server not available");
            return null;
        }
        
        try {
            // Build request
            JSONObject requestBody = new JSONObject();
            requestBody.put("historical", historicalTemps);
            requestBody.put("years_ahead", yearsAhead);
            
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(ML_SERVER_URL + "/predict/temperature"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody.toString()))
                .build();
            
            // Get response
            HttpResponse<String> response = client.send(request,
                HttpResponse.BodyHandlers.ofString());
            
            if (response.statusCode() == 200) {
                return parsePredictionResponse(response.body());
            } else {
                System.err.println("Prediction failed: " + response.body());
            }
            
        } catch (Exception e) {
            System.err.println("Temperature prediction error: " + e.getMessage());
        }
        
        return null;
    }
    
    /**
     * Predict future CO2 levels
     */
    public MLPrediction predictCO2(float[] historicalCO2, int yearsAhead) {
        if (!serverAvailable) return null;
        
        try {
            JSONObject requestBody = new JSONObject();
            requestBody.put("historical", historicalCO2);
            requestBody.put("years_ahead", yearsAhead);
            
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(ML_SERVER_URL + "/predict/co2"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody.toString()))
                .build();
            
            HttpResponse<String> response = client.send(request,
                HttpResponse.BodyHandlers.ofString());
            
            if (response.statusCode() == 200) {
                return parsePredictionResponse(response.body());
            }
            
        } catch (Exception e) {
            System.err.println("CO2 prediction error: " + e.getMessage());
        }
        
        return null;
    }
    
    /**
     * Predict future Arctic ice extent
     */
    public MLPrediction predictIce(float[] historicalIce, int yearsAhead) {
        if (!serverAvailable) return null;
        
        try {
            JSONObject requestBody = new JSONObject();
            requestBody.put("historical", historicalIce);
            requestBody.put("years_ahead", yearsAhead);
            
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(ML_SERVER_URL + "/predict/ice"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody.toString()))
                .build();
            
            HttpResponse<String> response = client.send(request,
                HttpResponse.BodyHandlers.ofString());
            
            if (response.statusCode() == 200) {
                return parsePredictionResponse(response.body());
            }
            
        } catch (Exception e) {
            System.err.println("Ice prediction error: " + e.getMessage());
        }
        
        return null;
    }
    
    /**
     * Get all predictions at once
     */
    public Map<String, MLPrediction> predictAll(
            float[] temps, float[] co2, float[] ice, int yearsAhead) {
        
        if (!serverAvailable) return null;
        
        try {
            JSONObject requestBody = new JSONObject();
            requestBody.put("temperature", temps);
            requestBody.put("co2", co2);
            requestBody.put("ice", ice);
            requestBody.put("years_ahead", yearsAhead);
            
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(ML_SERVER_URL + "/predict/all"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody.toString()))
                .build();
            
            HttpResponse<String> response = client.send(request,
                HttpResponse.BodyHandlers.ofString());
            
            if (response.statusCode() == 200) {
                return parseAllPredictions(response.body());
            }
            
        } catch (Exception e) {
            System.err.println("All predictions error: " + e.getMessage());
        }
        
        return null;
    }
    
    /**
     * Parse JSON response into MLPrediction object
     */
    private MLPrediction parsePredictionResponse(String json) {
        JSONObject obj = new JSONObject(json);
        
        JSONArray predsArray = obj.getJSONArray("predictions");
        JSONArray yearsArray = obj.getJSONArray("years");
        
        float[] predictions = new float[predsArray.length()];
        int[] years = new int[yearsArray.length()];
        
        for (int i = 0; i < predsArray.length(); i++) {
            predictions[i] = (float) predsArray.getDouble(i);
            years[i] = yearsArray.getInt(i);
        }
        
        String unit = obj.optString("unit", "");
        
        return new MLPrediction(predictions, years, unit);
    }
    
    /**
     * Parse response with multiple prediction types
     */
    private Map<String, MLPrediction> parseAllPredictions(String json) {
        Map<String, MLPrediction> result = new HashMap<>();
        JSONObject obj = new JSONObject(json);
        
        JSONArray yearsArray = obj.getJSONArray("years");
        int[] years = new int[yearsArray.length()];
        for (int i = 0; i < yearsArray.length(); i++) {
            years[i] = yearsArray.getInt(i);
        }
        
        // Parse each prediction type
        if (obj.has("temperature")) {
            float[] temps = jsonArrayToFloats(obj.getJSONArray("temperature"));
            result.put("temperature", new MLPrediction(temps, years, "celsius"));
        }
        
        if (obj.has("co2")) {
            float[] co2 = jsonArrayToFloats(obj.getJSONArray("co2"));
            result.put("co2", new MLPrediction(co2, years, "ppm"));
        }
        
        if (obj.has("ice")) {
            float[] ice = jsonArrayToFloats(obj.getJSONArray("ice"));
            result.put("ice", new MLPrediction(ice, years, "million_km2"));
        }
        
        return result;
    }
    
    private float[] jsonArrayToFloats(JSONArray array) {
        float[] result = new float[array.length()];
        for (int i = 0; i < array.length(); i++) {
            result[i] = (float) array.getDouble(i);
        }
        return result;
    }
    
    public boolean isServerAvailable() {
        return serverAvailable;
    }
}