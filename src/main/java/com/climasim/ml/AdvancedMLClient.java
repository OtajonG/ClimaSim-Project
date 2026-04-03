package com.climasim.ml;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.json.JSONArray;
import org.json.JSONObject;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

/**
 * Client for Maximum-Level ML Ensemble System
 */
public class AdvancedMLClient {
    private static final String API_URL = "http://localhost:5000";
    private final HttpClient client;
    private final Gson gson;
    
    public AdvancedMLClient() {
        this.client = HttpClient.newBuilder()
            .connectTimeout(java.time.Duration.ofSeconds(10))
            .build();
        this.gson = new Gson();
    }
    
    // =========================================================================
    // MAIN PREDICTION METHOD - ADD THIS
    // =========================================================================
    
    public MaximumPrediction getMaximumPrediction(double[] ice, double[] temperature, double[] co2, int yearsAhead) {
        try {
            JSONObject request = new JSONObject();
            request.put("ice", ice);
            request.put("temperature", temperature);
            request.put("co2", co2);
            request.put("years_ahead", yearsAhead);
            
            System.out.println("📡 Sending MAXIMUM prediction request...");
            System.out.println("   Ice data length: " + ice.length);
            System.out.println("   Temp data length: " + temperature.length);
            System.out.println("   CO2 data length: " + co2.length);
            System.out.println("   Years ahead: " + yearsAhead);
            
            HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(API_URL + "/predict/maximum"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(request.toString()))
                .timeout(java.time.Duration.ofSeconds(30))
                .build();
            
            HttpResponse<String> response = client.send(httpRequest, 
                HttpResponse.BodyHandlers.ofString());
            
            if (response.statusCode() == 200) {
                String jsonResponse = response.body();
                System.out.println("✅ Prediction response received");
                return parseMaximumPrediction(jsonResponse);
            } else {
                System.err.println("❌ Prediction failed with status: " + response.statusCode());
                System.err.println("   Response: " + response.body());
            }
        } catch (Exception e) {
            System.err.println("❌ Error in getMaximumPrediction: " + e.getMessage());
            e.printStackTrace();
        }
        return null;
    }
    
    // Overloaded version for backward compatibility (ice only)
    public MaximumPrediction getMaximumPrediction(double[] ice, int yearsAhead) {
        // Create dummy temperature and CO2 arrays
        double[] dummyTemp = new double[ice.length];
        double[] dummyCO2 = new double[ice.length];
        for (int i = 0; i < ice.length; i++) {
            dummyTemp[i] = 14.0 + i * 0.02;
            dummyCO2[i] = 340.0 + i * 2.0;
        }
        return getMaximumPrediction(ice, dummyTemp, dummyCO2, yearsAhead);
    }
    
    // =========================================================================
    // PARSING METHODS
    // =========================================================================
    
    private MaximumPrediction parseMaximumPrediction(String json) {
        JSONObject obj = new JSONObject(json);
        MaximumPrediction pred = new MaximumPrediction();
        
        // Parse years
        if (obj.has("years")) {
            JSONArray yearsArray = obj.getJSONArray("years");
            int[] years = new int[yearsArray.length()];
            for (int i = 0; i < yearsArray.length(); i++) {
                years[i] = yearsArray.getInt(i);
            }
            pred.setYears(years);
        }
        
        // Parse predictions
        if (obj.has("predictions")) {
            JSONObject predictions = obj.getJSONObject("predictions");
            
            if (predictions.has("mean")) {
                pred.setMean(predArrayToFloats(predictions.getJSONArray("mean")));
            }
            if (predictions.has("lower_95")) {
                pred.setLower95(predArrayToFloats(predictions.getJSONArray("lower_95")));
            }
            if (predictions.has("upper_95")) {
                pred.setUpper95(predArrayToFloats(predictions.getJSONArray("upper_95")));
            }
            if (predictions.has("uncertainty")) {
                pred.setUncertainty(predArrayToFloats(predictions.getJSONArray("uncertainty")));
            }
        }
        
        // Parse model contributions
        if (obj.has("model_contributions")) {
            JSONObject contribs = obj.getJSONObject("model_contributions");
            MaximumPrediction.ModelWeights mc = new MaximumPrediction.ModelWeights();
            mc.transformer = (float) contribs.optDouble("transformer", 0.25);
            mc.lstm = (float) contribs.optDouble("lstm", 0.20);
            mc.gru = (float) contribs.optDouble("gru", 0.20);
            mc.xgboost = (float) contribs.optDouble("xgboost", 0.20);
            mc.pinn = (float) contribs.optDouble("pinn", 0.15);
            pred.setModelContributions(mc);
        }
        
        // Parse tipping points
        if (obj.has("tipping_points")) {
            JSONObject tipping = obj.getJSONObject("tipping_points");
            if (tipping.has("ice_free_summer")) {
                MaximumPrediction.TippingPoints tp = new MaximumPrediction.TippingPoints();
                tp.ice_free_summer = tipping.getInt("ice_free_summer");
                pred.tipping_points = tp;
            }
        }
        
        pred.setUnit(obj.optString("unit", "million_km2"));
        pred.setModelType(obj.optString("model_type", "maximum_ensemble"));
        
        return pred;
    }
    
    private float[] predArrayToFloats(JSONArray array) {
        float[] result = new float[array.length()];
        for (int i = 0; i < array.length(); i++) {
            result[i] = (float) array.getDouble(i);
        }
        return result;
    }
    
    // =========================================================================
    // SCENARIO PREDICTION
    // =========================================================================
    
    public ScenarioPrediction getScenarioPrediction(String scenario, int yearsAhead) {
        try {
            JsonObject request = new JsonObject();
            request.addProperty("scenario", scenario);
            request.addProperty("years_ahead", yearsAhead);
            
            HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(API_URL + "/predict/scenario"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(request.toString()))
                .build();
            
            HttpResponse<String> response = client.send(httpRequest, 
                HttpResponse.BodyHandlers.ofString());
            
            if (response.statusCode() == 200) {
                return gson.fromJson(response.body(), ScenarioPrediction.class);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }
    
    // =========================================================================
    // HEALTH CHECK
    // =========================================================================
    
    public boolean isServerRunning() {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(API_URL + "/health"))
                .GET()
                .timeout(java.time.Duration.ofSeconds(3))
                .build();
            
            HttpResponse<String> response = client.send(request, 
                HttpResponse.BodyHandlers.ofString());
            
            return response.statusCode() == 200;
        } catch (Exception e) {
            return false;
        }
    }
    
    public boolean isServerAvailable() {
        return isServerRunning();
    }
    
    public ServerStatus getServerStatus() {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(API_URL + "/health"))
                .GET()
                .build();
            
            HttpResponse<String> response = client.send(request, 
                HttpResponse.BodyHandlers.ofString());
            
            if (response.statusCode() == 200) {
                return gson.fromJson(response.body(), ServerStatus.class);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }
}