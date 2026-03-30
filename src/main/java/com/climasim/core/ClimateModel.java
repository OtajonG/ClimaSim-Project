package com.climasim.core;

import com.climasim.data.DataManager;
import com.climasim.data.models.ClimateDataService;
import com.climasim.data.models.CO2Data;
import com.climasim.data.models.DeforestationData;
import com.climasim.data.models.ExtremeWeatherData;
import com.climasim.data.models.PolarIceData;
import com.climasim.data.models.SeaLevelData;
import com.climasim.data.models.TemperatureData;
import com.climasim.ml.MLPrediction;
import com.climasim.ml.MLPredictionClient;
import com.climasim.state.StateManager;

/**
 * UNIFIED CLIMATE MODEL — single source of truth for all climate indicators.
 *
 * - Years 1980-2024: real data from DataManager
 * - Years 2025-2100: ML predictions + trend extrapolation
 * - Listens to StateManager year changes
 * - Provides getCurrentPrediction() for all UI panels
 */
public class ClimateModel {

    private static ClimateModel instance;

    private final DataManager        dataManager;
    private final MLPredictionClient mlClient;

    // ML predictions cache (loaded once)
    private MLPrediction tempPrediction;
    private MLPrediction co2Prediction;
    private MLPrediction icePrediction;
    private boolean      mlLoaded = false;

    // Current prediction — updated when year changes
    private ClimatePrediction currentPrediction;
    private int               currentYear = 2024;

    // Kessler state
    private boolean kesslerTriggered  = false;
    private int     kesslerTriggerYear = -1;

    private ClimateModel() {
        this.dataManager = DataManager.getInstance();
        this.mlClient    = new MLPredictionClient();
        loadMLPredictions();
        update(2024);
        System.out.println("✅ ClimateModel initialized");
    }

    public static ClimateModel getInstance() {
        if (instance == null) instance = new ClimateModel();
        return instance;
    }

    // =========================================================================
    // YEAR UPDATE — call this when year changes
    // =========================================================================

    public void update(int year) {
        this.currentYear      = year;
        this.currentPrediction = buildPrediction(year);
    }

    public ClimatePrediction getCurrentPrediction() {
        return currentPrediction;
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

            // Arctic ice from PolarIceData via DataManager
            double ice = getPolarIceExtent(year);
            arcticIce = ice > 0 ? ice : extrapolateArcticIce(year);

            DeforestationData defData = svc.getDeforestationData();
            forestCover = defData != null
                ? defData.getForestArea(year) : extrapolateForest(year);

        } else {
            // ── ML PREDICTIONS or EXTRAPOLATION ──────────────────────────────
            isML = true;
            tempAnomaly = mlLoaded && tempPrediction != null
                ? tempPrediction.getPredictionForYear(year)
                : extrapolateTempAnomaly(year);

            co2 = mlLoaded && co2Prediction != null
                ? co2Prediction.getPredictionForYear(year)
                : extrapolateCO2(year);

            arcticIce = mlLoaded && icePrediction != null
                ? icePrediction.getPredictionForYear(year)
                : extrapolateArcticIce(year);

            seaLevel = extrapolateSeaLevel(year);
            forestCover = extrapolateForest(year);
        }

        // ── SATELLITES & KESSLER ─────────────────────────────────────────────
        int     satCount    = computeSatelliteCount(year);
        boolean kesslerNow  = isKesslerActive(year);

        // ── SUMMARY ──────────────────────────────────────────────────────────
        String summary = buildSummary(year, tempAnomaly, co2,
            seaLevel, arcticIce, satCount, kesslerNow, isML);

        return new ClimatePrediction(year, tempAnomaly, co2, seaLevel,
            arcticIce, forestCover, satCount, kesslerNow, summary, isML);
    }

    // =========================================================================
    // SATELLITE & KESSLER
    // =========================================================================

    private int computeSatelliteCount(int year) {
        if (year < 1957) return 0;
        if (isKesslerActive(year)) {
            // Cascade: satellites decrease after Kessler trigger
            int yearsAfter = year - kesslerTriggerYear;
            int remaining  = Math.max(0, 60 - yearsAfter * 8);
            return remaining;
        }
        float progress = Math.min(1.0f, (year - 1957) / (2024.0f - 1957.0f));
        return Math.min(60, (int)(progress * progress * 60));
    }

    private boolean isKesslerActive(int year) {
        if (kesslerTriggered) return year >= kesslerTriggerYear;
        // Probabilistic trigger between 2040-2050
        if (year >= 2040 && !kesslerTriggered) {
            float prob = (year - 2040) * 0.12f;
            if (Math.random() < prob * 0.01f) { // low per-call chance
                kesslerTriggered   = true;
                kesslerTriggerYear = year;
                System.out.println("💀 ClimateModel: Kessler triggered at " + year);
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
    // POLAR ICE — reads from PolarIceData if available
    // =========================================================================

    private double getPolarIceExtent(int year) {
        try {
            // Access via DataManager if exposed, otherwise extrapolate
            Object polar = dataManager.getClass()
                .getMethod("getPolarIceData").invoke(dataManager);
            if (polar instanceof PolarIceData) {
                float extent = ((PolarIceData) polar)
                    .getSeptemberExtent(year, PolarIceData.NORTH);
                if (extent > 0) return extent;
            }
        } catch (Exception ignored) {}
        return extrapolateArcticIce(year);
    }

    // =========================================================================
    // EXTRAPOLATION FOR FUTURE / MISSING YEARS
    // =========================================================================

    private double extrapolateTempAnomaly(int year) {
        // ~0.02°C/year increase based on 1981-2024 trend
        double base2024 = 1.1;
        return base2024 + (year - 2024) * 0.025;
    }

    private double extrapolateCO2(int year) {
        // ~2.5 ppm/year based on recent trend
        double base2024 = 422.0;
        return base2024 + (year - 2024) * 2.5;
    }

    private double extrapolateSeaLevel(int year) {
        // ~3.7 mm/year (accelerating)
        double base2024 = 101.0;
        double yearsFrom2024 = year - 2024;
        return base2024 + yearsFrom2024 * 3.7
            + 0.05 * yearsFrom2024 * yearsFrom2024; // acceleration
    }

    private double extrapolateArcticIce(int year) {
        // Declining ~0.06 million km²/year
        double base2024 = 4.28;
        return Math.max(0, base2024 - (year - 2024) * 0.07);
    }

    private double extrapolateForest(int year) {
        // ~10 million ha/year loss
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
        String dataSource = isML ? "ML prediction" : "real data";

        sb.append(String.format("Year %d (%s): ", year, dataSource));

        // Temperature
        if (temp > 2.0) {
            sb.append(String.format(
                "Global temperature is %.1f°C above baseline — catastrophic warming. ",
                temp));
        } else if (temp > 1.5) {
            sb.append(String.format(
                "Temperature anomaly %.1f°C has exceeded the Paris Agreement limit. ",
                temp));
        } else {
            sb.append(String.format(
                "Temperature anomaly is %+.1f°C above the 1981-2010 baseline. ",
                temp));
        }

        // CO2
        if (co2 > 450) {
            sb.append(String.format(
                "CO₂ at %.0f ppm — a dangerous level not seen in 3 million years. ",
                co2));
        } else {
            sb.append(String.format("CO₂ concentration is %.0f ppm. ", co2));
        }

        // Sea level
        sb.append(String.format(
            "Sea levels have risen %.0f mm since 1993. ", seaLevel));

        // Arctic ice
        if (ice < 1.0) {
            sb.append("The Arctic is effectively ice-free in summer. ");
        } else if (ice < 3.0) {
            sb.append(String.format(
                "Arctic ice extent is critically low at %.1f million km². ", ice));
        } else {
            sb.append(String.format(
                "Arctic ice extent stands at %.1f million km². ", ice));
        }

        // Kessler
        if (kessler) {
            sb.append(String.format(
                "Kessler syndrome is active — only %d satellites remain operational. ",
                sats));
        }

        return sb.toString();
    }

    // =========================================================================
    // ML LOADING
    // =========================================================================

    private void loadMLPredictions() {
        if (!mlClient.isServerAvailable()) {
            System.out.println("⚠️ ClimateModel: ML server not available");
            return;
        }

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

            mlLoaded = true;
            System.out.println("✅ ClimateModel: ML predictions loaded");

        } catch (Exception e) {
            System.out.println("⚠️ ClimateModel: ML loading failed — " + e.getMessage());
        }
    }

    // =========================================================================
    // GETTERS
    // =========================================================================

    public int     getCurrentYear()    { return currentYear; }
    public boolean isMLLoaded()        { return mlLoaded; }
    public boolean isKesslerTriggered(){ return kesslerTriggered; }
}