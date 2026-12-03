package com.climasim.ml;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * COMPLETE ML Prediction Client - Sends ALL real climate data to Python ML server
 *
 * FIX (Bug 4): Added exponential backoff so health checks don't flood the
 * console every second when the server is not running.
 * Retry interval starts at 5 s, doubles on each failure, caps at 2 minutes.
 */
public class MLPredictionClient {

    private static final String ML_SERVER_URL = "http://localhost:5000";
    private HttpClient client;
    private boolean serverAvailable = false;

    // ── Bug 4: exponential-backoff fields ─────────────────────────────────
    private long lastCheckTimeMs   = 0;
    private long retryIntervalMs   = 5_000;                // start: 5 s
    private static final long MAX_RETRY_MS = 120_000;      // cap:   2 min

    public MLPredictionClient() {
        this.client = HttpClient.newBuilder()
            .connectTimeout(java.time.Duration.ofSeconds(2))
            .build();
        checkServerHealth();
    }

    // =========================================================================
    // HEALTH CHECK  — Bug 4 fix: gate with backoff, quieter logging
    // =========================================================================
    public boolean checkServerHealth() {
        long now = System.currentTimeMillis();

        // Backoff guard — return cached result if called too soon
        if (now - lastCheckTimeMs < retryIntervalMs) {
            return serverAvailable;
        }
        lastCheckTimeMs = now;

        try {
            System.out.println(" Attempting to connect to ML server at " + ML_SERVER_URL + "/health");

            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(ML_SERVER_URL + "/health"))
                .GET()
                .timeout(java.time.Duration.ofSeconds(3))
                .build();

            HttpResponse<String> response = client.send(request,
                HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                serverAvailable = true;
                retryIntervalMs = 5_000;   // reset on success
                System.out.println(" ML Server is reachable!");
                return true;
            } else {
                System.out.println(" ML Server returned status: " + response.statusCode());
                serverAvailable = false;
                retryIntervalMs = Math.min(retryIntervalMs * 2, MAX_RETRY_MS);
                return false;
            }

        } catch (java.net.ConnectException e) {
            System.err.println(" ML Server connection refused - server not running at " + ML_SERVER_URL);
            serverAvailable = false;
            retryIntervalMs = Math.min(retryIntervalMs * 2, MAX_RETRY_MS);
            return false;
        } catch (java.net.http.HttpTimeoutException e) {
            System.err.println(" ML Server timeout");
            serverAvailable = false;
            retryIntervalMs = Math.min(retryIntervalMs * 2, MAX_RETRY_MS);
            return false;
        } catch (Exception e) {
            System.err.println(" ML Server health check failed: " + e.getClass().getName()
                + " - " + e.getMessage());
            serverAvailable = false;
            retryIntervalMs = Math.min(retryIntervalMs * 2, MAX_RETRY_MS);
            return false;
        }
    }

    // =========================================================================
    // isServerAvailable — Bug 4 fix: triggers a backoff-gated re-check
    // =========================================================================
    public boolean isServerAvailable() {
        if (!serverAvailable) {
            checkServerHealth();   // only actually hits the network after backoff interval
        }
        return serverAvailable;
    }

    // =========================================================================
    // TEMPERATURE PREDICTION
    // =========================================================================
    public MLPrediction predictTemperature(float[] historicalTemps, int yearsAhead) {
        if (!serverAvailable) {
            System.err.println("ML Server not available");
            return null;
        }

        try {
            JSONObject requestBody = new JSONObject();
            requestBody.put("historical", historicalTemps);
            requestBody.put("years_ahead", yearsAhead);
            requestBody.put("data_type", "temperature");
            requestBody.put("unit", "celsius");
            requestBody.put("source", "NASA GISTEMP");

            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(ML_SERVER_URL + "/predict/temperature"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody.toString()))
                .timeout(java.time.Duration.ofSeconds(10))
                .build();

            HttpResponse<String> response = client.send(request,
                HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                return parsePredictionResponse(response.body());
            } else {
                System.err.println("Temperature prediction failed: " + response.statusCode());
            }

        } catch (Exception e) {
            System.err.println("Temperature prediction error: " + e.getMessage());
        }

        return null;
    }

    // =========================================================================
    // CO2 PREDICTION
    // =========================================================================
    public MLPrediction predictCO2(float[] historicalCO2, int yearsAhead) {
        if (!serverAvailable) return null;

        try {
            JSONObject requestBody = new JSONObject();
            requestBody.put("historical", historicalCO2);
            requestBody.put("years_ahead", yearsAhead);
            requestBody.put("data_type", "co2");
            requestBody.put("unit", "ppm");
            requestBody.put("source", "NOAA Mauna Loa");

            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(ML_SERVER_URL + "/predict/co2"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody.toString()))
                .timeout(java.time.Duration.ofSeconds(10))
                .build();

            HttpResponse<String> response = client.send(request,
                HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                return parsePredictionResponse(response.body());
            } else {
                System.err.println("CO2 prediction failed: " + response.statusCode());
            }

        } catch (Exception e) {
            System.err.println("CO2 prediction error: " + e.getMessage());
        }

        return null;
    }

    // =========================================================================
    // ARCTIC ICE PREDICTION (WITH FULL DATA)
    // =========================================================================
    public MLPrediction predictIce(float[] historicalIce, float[] historicalTemp,
                                    float[] historicalCO2, int yearsAhead) {
        if (!serverAvailable) return null;

        try {
            JSONObject requestBody = new JSONObject();
            requestBody.put("ice_historical", historicalIce);
            requestBody.put("temperature_historical", historicalTemp);
            requestBody.put("co2_historical", historicalCO2);
            requestBody.put("years_ahead", yearsAhead);
            requestBody.put("data_type", "ice");
            requestBody.put("unit", "million_km2");
            requestBody.put("source", "NSIDC + NASA + NOAA");

            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(ML_SERVER_URL + "/predict/ice"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody.toString()))
                .timeout(java.time.Duration.ofSeconds(10))
                .build();

            HttpResponse<String> response = client.send(request,
                HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                return parsePredictionResponse(response.body());
            } else {
                System.err.println("Ice prediction failed: " + response.statusCode());
            }

        } catch (Exception e) {
            System.err.println("Ice prediction error: " + e.getMessage());
        }

        return null;
    }

    // =========================================================================
    // SEA LEVEL PREDICTION
    // =========================================================================
    public MLPrediction predictSeaLevel(float[] historicalSeaLevel, int yearsAhead) {
        if (!serverAvailable) return null;

        try {
            JSONObject requestBody = new JSONObject();
            requestBody.put("historical", historicalSeaLevel);
            requestBody.put("years_ahead", yearsAhead);
            requestBody.put("data_type", "sea_level");
            requestBody.put("unit", "mm");
            requestBody.put("source", "NASA");

            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(ML_SERVER_URL + "/predict/sea_level"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody.toString()))
                .timeout(java.time.Duration.ofSeconds(10))
                .build();

            HttpResponse<String> response = client.send(request,
                HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                return parsePredictionResponse(response.body());
            }

        } catch (Exception e) {
            System.err.println("Sea level prediction error: " + e.getMessage());
        }

        return null;
    }

    // =========================================================================
    // FOREST COVER PREDICTION
    // =========================================================================
    public MLPrediction predictForest(float[] historicalForest, int yearsAhead) {
        if (!serverAvailable) return null;

        try {
            JSONObject requestBody = new JSONObject();
            requestBody.put("historical", historicalForest);
            requestBody.put("years_ahead", yearsAhead);
            requestBody.put("data_type", "forest");
            requestBody.put("unit", "million_ha");
            requestBody.put("source", "FAO");

            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(ML_SERVER_URL + "/predict/forest"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody.toString()))
                .timeout(java.time.Duration.ofSeconds(10))
                .build();

            HttpResponse<String> response = client.send(request,
                HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                return parsePredictionResponse(response.body());
            }

        } catch (Exception e) {
            System.err.println("Forest prediction error: " + e.getMessage());
        }

        return null;
    }

    // =========================================================================
    // OCEAN PH PREDICTION
    // =========================================================================
    public MLPrediction predictOceanPH(float[] historicalPH, int yearsAhead) {
        if (!serverAvailable) return null;

        try {
            JSONObject requestBody = new JSONObject();
            requestBody.put("historical", historicalPH);
            requestBody.put("years_ahead", yearsAhead);
            requestBody.put("data_type", "ocean_ph");
            requestBody.put("unit", "ph");
            requestBody.put("source", "NOAA PMEL");

            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(ML_SERVER_URL + "/predict/ocean_ph"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody.toString()))
                .timeout(java.time.Duration.ofSeconds(10))
                .build();

            HttpResponse<String> response = client.send(request,
                HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                return parsePredictionResponse(response.body());
            }

        } catch (Exception e) {
            System.err.println("Ocean pH prediction error: " + e.getMessage());
        }

        return null;
    }

    // =========================================================================
    // EXTREME WEATHER PREDICTION
    // =========================================================================
    public MLPrediction predictExtremeWeather(float[] historicalEvents, int yearsAhead) {
        if (!serverAvailable) return null;

        try {
            JSONObject requestBody = new JSONObject();
            requestBody.put("historical", historicalEvents);
            requestBody.put("years_ahead", yearsAhead);
            requestBody.put("data_type", "extreme_weather");
            requestBody.put("unit", "events_per_year");
            requestBody.put("source", "EM-DAT");

            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(ML_SERVER_URL + "/predict/extreme_weather"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody.toString()))
                .timeout(java.time.Duration.ofSeconds(10))
                .build();

            HttpResponse<String> response = client.send(request,
                HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                return parsePredictionResponse(response.body());
            }

        } catch (Exception e) {
            System.err.println("Extreme weather prediction error: " + e.getMessage());
        }

        return null;
    }

    // =========================================================================
    // FULL ENSEMBLE PREDICTION (ALL VARIABLES)
    // =========================================================================
    public MaximumPrediction predictFullEnsemble(
            float[] ice, float[] temp, float[] co2, float[] seaLevel,
            float[] forest, float[] ph, float[] weather, int yearsAhead) {

        if (!serverAvailable) return null;

        try {
            JSONObject requestBody = new JSONObject();
            requestBody.put("ice", ice);
            requestBody.put("temperature", temp);
            requestBody.put("co2", co2);
            requestBody.put("sea_level", seaLevel);
            requestBody.put("forest", forest);
            requestBody.put("ocean_ph", ph);
            requestBody.put("extreme_weather", weather);
            requestBody.put("years_ahead", yearsAhead);

            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(ML_SERVER_URL + "/predict/maximum"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody.toString()))
                .timeout(java.time.Duration.ofSeconds(15))
                .build();

            HttpResponse<String> response = client.send(request,
                HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                return parseMaximumPrediction(response.body());
            }

        } catch (Exception e) {
            System.err.println("Full ensemble prediction error: " + e.getMessage());
        }

        return null;
    }

    // =========================================================================
    // PARSING METHODS
    // =========================================================================
    private MLPrediction parsePredictionResponse(String json) {
        JSONObject obj = new JSONObject(json);

        JSONArray predsArray = obj.getJSONArray("predictions");
        JSONArray yearsArray = obj.getJSONArray("years");

        float[] predictions = new float[predsArray.length()];
        int[]   years       = new int[yearsArray.length()];

        for (int i = 0; i < predsArray.length(); i++) {
            predictions[i] = (float) predsArray.getDouble(i);
            years[i]       = yearsArray.getInt(i);
        }

        String unit       = obj.optString("unit",       "");
        String model_used = obj.optString("model_used", "ML_ensemble");

        return new MLPrediction(predictions, years, unit, model_used);
    }

    private MaximumPrediction parseMaximumPrediction(String json) {
        JSONObject obj = new JSONObject(json);
        MaximumPrediction pred = new MaximumPrediction();

        JSONArray yearsArray = obj.getJSONArray("years");
        int[] years = new int[yearsArray.length()];
        for (int i = 0; i < yearsArray.length(); i++) years[i] = yearsArray.getInt(i);
        pred.setYears(years);

        JSONObject predictions = obj.getJSONObject("predictions");

        if (predictions.has("mean"))       pred.setMean(predArrayToFloats(predictions.getJSONArray("mean")));
        if (predictions.has("lower_95"))   pred.setLower95(predArrayToFloats(predictions.getJSONArray("lower_95")));
        if (predictions.has("upper_95"))   pred.setUpper95(predArrayToFloats(predictions.getJSONArray("upper_95")));
        if (predictions.has("uncertainty"))pred.setUncertainty(predArrayToFloats(predictions.getJSONArray("uncertainty")));

        if (obj.has("model_contributions")) {
            JSONObject contribs = obj.getJSONObject("model_contributions");
            MaximumPrediction.ModelWeights mc = new MaximumPrediction.ModelWeights();
            mc.transformer = (float) contribs.optDouble("transformer", 0.25);
            mc.lstm        = (float) contribs.optDouble("lstm",        0.20);
            mc.gru         = (float) contribs.optDouble("gru",         0.20);
            mc.xgboost     = (float) contribs.optDouble("xgboost",     0.20);
            mc.pinn        = (float) contribs.optDouble("pinn",        0.15);
            pred.setModelContributions(mc);
        }

        pred.setUnit(obj.optString("unit",       "million_km2"));
        pred.setModelType(obj.optString("model_type", "maximum_ensemble"));

        return pred;
    }

    private float[] predArrayToFloats(JSONArray array) {
        float[] result = new float[array.length()];
        for (int i = 0; i < array.length(); i++) result[i] = (float) array.getDouble(i);
        return result;
    }

    private float[] jsonArrayToFloats(JSONArray array) {
        float[] result = new float[array.length()];
        for (int i = 0; i < array.length(); i++) result[i] = (float) array.getDouble(i);
        return result;
    }
}