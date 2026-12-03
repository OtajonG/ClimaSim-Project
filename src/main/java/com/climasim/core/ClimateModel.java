package com.climasim.core;

import com.climasim.data.DataManager;
import com.climasim.data.models.CO2Data;
import com.climasim.data.models.ClimateDataService;
import com.climasim.data.models.DeforestationData;
import com.climasim.data.models.PolarIceData;
import com.climasim.data.models.SeaLevelData;
import com.climasim.ml.MLPrediction;
import com.climasim.ml.MLPredictionClient;

/**
 * UNIFIED CLIMATE MODEL — single source of truth for all climate indicators.
 *
 * - Years 1980-2024: real data from DataManager
 * - Years 2025-2100: ML predictions + trend extrapolation
 * - Auto-retries ML connection if Python server boots slowly
 */
public class ClimateModel {

    private static ClimateModel instance;

    private final DataManager        dataManager;
    private final MLPredictionClient mlClient;

    // ML predictions cache
    private MLPrediction tempPrediction;
    private MLPrediction co2Prediction;
    private MLPrediction icePrediction;
    private boolean      mlLoaded = false;
    private long         lastRetryTime = 0; // Used for auto-reconnect
    private volatile boolean mlCheckInFlight = false; 

    // Current prediction
    private ClimatePrediction currentPrediction;
    private int               currentYear = 2024;

    // Kessler state
    private boolean kesslerTriggered  = false;
    private int     kesslerTriggerYear = -1;
    private boolean      lastMlLoadedState = false; // tracks mlLoaded transitions for cache invalidation

    private ClimateModel() {
        this.dataManager = DataManager.getInstance();
        this.mlClient    = new MLPredictionClient();
        
        // Initial attempt (Might fail if Python is still booting)
        if (mlClient.checkServerHealth()) {
            loadMLPredictions();
        }
        
        update(2024);
        System.out.println(" ClimateModel initialized");
    }
    // Add this constructor (keep the existing one)
    private ClimateModel(MLPredictionClient client) {
        this.dataManager = DataManager.getInstance();
        this.mlClient = client;
        
        // Initial attempt
        if (mlClient.checkServerHealth()) {
            loadMLPredictions();
        }
        
        update(2024);
        System.out.println(" ClimateModel initialized with existing ML client");
    }

    public static ClimateModel getInstance() {
        if (instance == null) instance = new ClimateModel();
        return instance;
    }
    public static ClimateModel getInstance(MLPredictionClient client) {
        if (instance == null) {
            instance = new ClimateModel(client);
        }
        return instance;
    }

    // =========================================================================
    // YEAR UPDATE — call this when year changes
    // =========================================================================

    public void update(int year) {
        if (!mlLoaded && !mlCheckInFlight) {
            long currentTime = System.currentTimeMillis();
            if (currentTime - lastRetryTime > 4000) {
                lastRetryTime = currentTime;
                mlCheckInFlight = true;
                Thread t = new Thread(() -> {
                    try {
                        if (mlClient.checkServerHealth()) {
                            System.out.println(" ML Server is now online! Fetching predictions...");
                            loadMLPredictions();
                        }
                    } finally {
                        mlCheckInFlight = false;
                    }
                }, "climate-model-ml-retry");
                t.setDaemon(true);
                t.start();
            }
        }

        if (currentPrediction == null || year != currentYear || mlLoaded != lastMlLoadedState) {
            this.currentYear       = year;
            this.currentPrediction = buildPrediction(year);
            this.lastMlLoadedState = mlLoaded;
        }
    }

    public ClimatePrediction getCurrentPrediction() {
        return currentPrediction;
    }

    private ClimatePrediction buildMLUnavailablePrediction(int year) {
        return new ClimatePrediction(
            year,
            Double.NaN, // tempAnomaly — NaN signals "not available"
            Double.NaN,
            Double.NaN,
            Double.NaN,
            Double.NaN,
            0, false,
            "ML server unavailable — future predictions require the ML server to be running.",
            false
        );
    }
    
    // =========================================================================
    // BUILD PREDICTION FOR YEAR
    // =========================================================================

    private ClimatePrediction buildPrediction(int year) {
        ClimateDataService svc = dataManager.getClimateService();

        double tempAnomaly;
        double co2;
        double seaLevel;
        double arcticIce;
        double forestCover;
        boolean isML = false;

        if (year <= 2024 && svc != null) {
            // ── REAL DATA ────────────────────────────────────────────────────
            Double globalAnomaly = svc.getGlobalAnomalyForYear(year);
            tempAnomaly = globalAnomaly != null ? globalAnomaly : extrapolateTempAnomaly(year);

            CO2Data co2Data = svc.getCO2Data();
            co2 = co2Data != null ? co2Data.getCO2Level(year) : extrapolateCO2(year);

            SeaLevelData slData = svc.getSeaLevelData();
            seaLevel = slData != null ? slData.getSeaLevelChange(year) : extrapolateSeaLevel(year);
            if (seaLevel < 0) seaLevel = 0;

            double ice = getPolarIceExtent(year);
            arcticIce = ice > 0 ? ice : extrapolateArcticIce(year);

            DeforestationData defData = svc.getDeforestationData();
            forestCover = defData != null
                ? defData.getForestArea(year) : extrapolateForest(year);

        } else {
            // Future years — ONLY use ML predictions, never hardcode
            if (!mlLoaded) {
                // ML not available — return null signal so UI can show "ML required"
                return buildMLUnavailablePrediction(year);
            }

            isML = true;

            float rawTemp = tempPrediction != null
                ? tempPrediction.getPredictionForYear(year) : Float.NaN;
            if (Float.isNaN(rawTemp)) return buildMLUnavailablePrediction(year);
            tempAnomaly = rawTemp;

            float rawCO2 = co2Prediction != null
                ? co2Prediction.getPredictionForYear(year) : Float.NaN;
            if (Float.isNaN(rawCO2)) return buildMLUnavailablePrediction(year);
            co2 = rawCO2;

            float rawIce = icePrediction != null
                ? icePrediction.getPredictionForYear(year) : Float.NaN;
            arcticIce = Float.isNaN(rawIce)
                ? extrapolateArcticIce(year) // ice uses PolarIceData ML, ok to fallback
                : rawIce;

            // Sea level and forest: use real trend from last known data point
            // extrapolation from 2024 real baseline — not arbitrary hardcode
            SeaLevelData slData = dataManager.getClimateService() != null
                ? dataManager.getClimateService().getSeaLevelData() : null;
            double base2024SL = slData != null ? slData.getSeaLevelChange(2024) : 101.0;
            double yearsAhead = year - 2024;
            seaLevel = base2024SL + yearsAhead * 3.7 + 0.05 * yearsAhead * yearsAhead;

            DeforestationData defData = dataManager.getClimateService() != null
                ? dataManager.getClimateService().getDeforestationData() : null;
            double base2024F = defData != null ? defData.getForestArea(2024) : 4140.0;
            forestCover = Math.max(3500, base2024F - yearsAhead * 10.0);
        }

        // ── SATELLITES & KESSLER ─────────────────────────────────────────────
        boolean kesslerNow  = isKesslerActive(year);
        int     satCount    = computeSatelliteCount(year, kesslerNow);

        // ── SUMMARY ──────────────────────────────────────────────────────────
        String summary = buildSummary(year, tempAnomaly, co2,
            seaLevel, arcticIce, satCount, kesslerNow, isML);

        return new ClimatePrediction(year, tempAnomaly, co2, seaLevel,
            arcticIce, forestCover, satCount, kesslerNow, summary, isML);
    }

    // =========================================================================
    // SATELLITE & KESSLER
    // =========================================================================

    private int computeSatelliteCount(int year, boolean kesslerActive) {
        if (year < 1957) return 0;
        if (kesslerActive) {
            int yearsAfter = year - kesslerTriggerYear;
            int remaining  = Math.max(0, 60 - yearsAfter * 8);
            return remaining;
        }
        float progress = Math.min(1.0f, (year - 1957) / (2024.0f - 1957.0f));
        return Math.min(60, (int)(progress * progress * 60));
    }

    private boolean isKesslerActive(int year) {
        if (kesslerTriggered) return year >= kesslerTriggerYear;
        if (year >= 2040) {
            float prob = (year - 2040) * 0.12f;
            if (Math.random() < prob * 0.01f) { 
                kesslerTriggered   = true;
                kesslerTriggerYear = year;
                System.out.println(" ClimateModel: Kessler triggered at " + year);
                return true;
            }
        }
        return false;
    }

    public void triggerKessler(int year) {
        kesslerTriggered   = true;
        kesslerTriggerYear = year;
    }

    public void resetKessler() {
        kesslerTriggered   = false;
        kesslerTriggerYear = -1;
    }

    // =========================================================================
    // POLAR ICE
    // =========================================================================

    private double getPolarIceExtent(int year) {
        PolarIceData polar = dataManager.getPolarIceData();
        if (polar != null) {
            float extent = polar.getSeptemberExtent(year, PolarIceData.NORTH);
            if (extent > 0) return extent;
        }
        return extrapolateArcticIce(year);
    }

    // =========================================================================
    // EXTRAPOLATION FOR MISSING YEARS
    // =========================================================================

    private double extrapolateTempAnomaly(int year) {
        double base2024 = 1.1;
        return base2024 + (year - 2024) * 0.025;
    }

    private double extrapolateCO2(int year) {
        double base2024 = 422.0;
        return base2024 + (year - 2024) * 2.5;
    }

    private double extrapolateSeaLevel(int year) {
        double base2024 = 101.0;
        double yearsFrom2024 = year - 2024;
        return base2024 + yearsFrom2024 * 3.7
            + 0.05 * yearsFrom2024 * yearsFrom2024; 
    }

    private double extrapolateArcticIce(int year) {
        double base2024 = 4.28;
        return Math.max(0, base2024 - (year - 2024) * 0.07);
    }

    private double extrapolateForest(int year) {
        double base2024 = 4140.0;
        return Math.max(3500, base2024 - (year - 2024) * 10.0);
    }

    // =========================================================================
    // SUMMARY TEXT FOR NARRATION
    // =========================================================================

    private String buildSummary(int year, double temp, double co2,
                                double seaLevel, double ice,
                                int sats, boolean kessler,
                                boolean isML) {

        StringBuilder sb = new StringBuilder();
        String dataSource = isML ? "ML prediction" : "extrapolated trend";
        if (year <= 2024) dataSource = "real data";

        sb.append(String.format("Year %d (%s): ", year, dataSource));

        if (temp > 2.0) {
            sb.append(String.format("Global temperature is %.1f°C above baseline — catastrophic warming. ", temp));
        } else if (temp > 1.5) {
            sb.append(String.format("Temperature anomaly %.1f°C has exceeded the Paris Agreement limit. ", temp));
        } else {
            sb.append(String.format("Temperature anomaly is %+.1f°C above the 1981-2010 baseline. ", temp));
        }

        if (co2 > 450) {
            sb.append(String.format("CO₂ at %.0f ppm — a dangerous level not seen in 3 million years. ", co2));
        } else {
            sb.append(String.format("CO₂ concentration is %.0f ppm. ", co2));
        }

        sb.append(String.format("Sea levels have risen %.0f mm since 1993. ", seaLevel));

        if (ice < 1.0) {
            sb.append("The Arctic is effectively ice-free in summer. ");
        } else if (ice < 3.0) {
            sb.append(String.format("Arctic ice extent is critically low at %.1f million km². ", ice));
        } else {
            sb.append(String.format("Arctic ice extent stands at %.1f million km². ", ice));
        }

        if (kessler) {
            sb.append(String.format("Kessler syndrome is active — only %d satellites remain operational. ", sats));
        }

        return sb.toString();
    }

    // =========================================================================
    // ML LOADING
    // =========================================================================

    private void loadMLPredictions() {
        try {
            ClimateDataService svc = dataManager.getClimateService();
            if (svc == null) return;

            // Temperature
            float[] histTemp = new float[44];
            for (int y = 1981; y <= 2024; y++) {
                Double a = svc.getGlobalAnomalyForYear(y);
                histTemp[y - 1981] = a != null ? a.floatValue() : 0.0f;
            }
            tempPrediction = mlClient.predictTemperature(histTemp, 76);

            // CO2
            CO2Data co2Data = svc.getCO2Data();
            if (co2Data != null) {
                float[] histCO2 = new float[46];
                for (int y = 1979; y <= 2024; y++) {
                    histCO2[y - 1979] = (float) co2Data.getCO2Level(y);
                }
                co2Prediction = mlClient.predictCO2(histCO2, 76);
            }

            // Only mark as loaded if we successfully got the data back!
            if (tempPrediction != null && co2Prediction != null) {
                mlLoaded = true;
                System.out.println(" ClimateModel: ML predictions successfully loaded into memory!");
            }

        } catch (Exception e) {
            System.out.println(" ClimateModel: ML loading failed — " + e.getMessage());
        }
    }

    // =========================================================================
    // GETTERS
    // =========================================================================

    public int     getCurrentYear()    { return currentYear; }
    public boolean isMLLoaded()        { return mlLoaded; }
    public boolean isKesslerTriggered(){ return kesslerTriggered; }
}