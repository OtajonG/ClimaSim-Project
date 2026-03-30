package com.climasim.ml;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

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
            .connectTimeout(java.time.Duration.ofSeconds(2))
            .build();
        this.gson = new Gson();
    }
    
    public MaximumPrediction getMaximumPrediction(
        double[] ice, double[] temperature, double[] co2, int yearsAhead
    ) {
        try {
            JsonObject request = new JsonObject();
            request.add("ice", gson.toJsonTree(ice));
            request.add("temperature", gson.toJsonTree(temperature));
            request.add("co2", gson.toJsonTree(co2));
            request.addProperty("years_ahead", yearsAhead);
            
            System.out.println("📤 Requesting MAXIMUM prediction...");
            
            HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(API_URL + "/predict/maximum"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(request.toString()))
                .build();
            
            HttpResponse<String> response = client.send(httpRequest, 
                HttpResponse.BodyHandlers.ofString());
            
            if (response.statusCode() == 200) {
                String jsonResponse = response.body();
                System.out.println("📥 Response received, length: " + jsonResponse.length());
                
                // DEBUG: Print first 500 chars of response
                System.out.println("📄 JSON preview: " + 
                    jsonResponse.substring(0, Math.min(500, jsonResponse.length())));
                
                MaximumPrediction pred = gson.fromJson(jsonResponse, MaximumPrediction.class);
                
                if (pred != null && pred.model_contributions != null) {
                    System.out.println("📊 Model weights parsed:");
                    System.out.println("   Transformer: " + pred.model_contributions.transformer);
                    System.out.println("   LSTM: " + pred.model_contributions.lstm);
                    System.out.println("   GRU: " + pred.model_contributions.gru);
                    System.out.println("   XGBoost: " + pred.model_contributions.xgboost);
                    System.out.println("   PINN: " + pred.model_contributions.pinn);
                } else {
                    System.err.println("❌ Failed to parse model_contributions!");
                }
                
                return pred;
            } else {
                System.err.println("❌ Server error: " + response.statusCode());
                System.err.println("   " + response.body());
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }
    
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
    
    public boolean isServerRunning() {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(API_URL + "/health"))
                .GET()
                .build();
            
            HttpResponse<String> response = client.send(request, 
                HttpResponse.BodyHandlers.ofString());
            
            return response.statusCode() == 200;
        } catch (Exception e) {
            return false;
        }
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