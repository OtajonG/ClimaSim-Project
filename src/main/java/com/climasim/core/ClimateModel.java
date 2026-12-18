package com.climasim.core;

import java.util.Set;
import java.util.function.Function;

import com.climasim.data.DataManager;
import com.climasim.data.models.Solution;
import com.climasim.data.models.YearlyClimateData;
import com.climasim.ml.ClimateForecastEngine;
import com.climasim.state.StateManager;

/** In-process climate forecast facade used by the timeline and visualizers. */
public final class ClimateModel {
    private static ClimateModel instance;

    private final DataManager dataManager;
    private final ClimateForecastEngine forecastEngine;
    private ClimatePrediction currentPrediction;
    private ClimateForecastEngine.Forecast currentForecast;
    private int currentYear = 2024;
    private boolean kesslerTriggered;
    private int kesslerTriggerYear = -1;
    private double annualMitigationGt;
    private long lastForecastRevision = Long.MIN_VALUE;

    private ClimateModel() {
        dataManager = DataManager.getInstance();
        forecastEngine = ClimateForecastEngine.getInstance();
        update(2024);
        System.out.println("ClimateModel initialized with mixed Smile, SSP scenario, and formula forecasts");
    }

    public static synchronized ClimateModel getInstance() {
        if (instance == null) instance = new ClimateModel();
        return instance;
    }

    /** Rebuild every update so scenario and adopted solution changes apply immediately. */
    public void update(int year) {
        StateManager state = StateManager.getInstance();
        long revision = state.getForecastConfigurationRevision();
        if (currentPrediction != null && year == currentYear && revision == lastForecastRevision) return;
        this.currentYear = year;
        ClimateForecastEngine.Scenario scenario = state.getForecastScenario();
        annualMitigationGt = calculateAnnualMitigation(state.getActiveMitigationSolutions());
        currentForecast = forecastEngine.forecast(year, scenario, annualMitigationGt);
        currentPrediction = buildPrediction(currentForecast);
        lastForecastRevision = revision;
        logForecastProvenance(currentForecast);
    }

    static double calculateAnnualMitigation(Set<String> activeNames, Function<String, Solution> solutionLookup) {
        double total = 0.0;
        if (activeNames == null || solutionLookup == null) return total;
        for (String name : activeNames) {
            Solution solution = solutionLookup.apply(name);
            if (solution == null) continue;
            double rawLow = solution.getGhgReductionLow();
            double rawHigh = solution.getGhgReductionHigh();
            if (!Double.isFinite(rawLow) || !Double.isFinite(rawHigh)) continue;
            double low = Math.max(0.0, rawLow);
            double high = Math.max(low, rawHigh);
            // The midpoint is a transparent adoption estimate; cap at global annual emissions.
            if (high > 0.0) {
                double midpoint = low * 0.5 + high * 0.5;
                total = Math.min(50.0, total + midpoint);
            }
        }
        return ClimateForecastEngine.sanitizeAnnualMitigationGt(total);
    }

    private double calculateAnnualMitigation(Set<String> activeNames) {
        return calculateAnnualMitigation(activeNames, dataManager::getSolution);
    }

    private static void logForecastProvenance(ClimateForecastEngine.Forecast forecast) {
        for (ClimateForecastEngine.Indicator indicator : ClimateForecastEngine.Indicator.values()) {
            ClimateForecastEngine.Estimate estimate = forecast.estimate(indicator);
            if (estimate != null) {
                System.out.printf("[FORECAST] year=%d scenario=%s indicator=%s provenance=%s%n",
                    forecast.year(), forecast.scenario().name(), indicator, estimate.provenance());
            }
        }
    }

    private ClimatePrediction buildPrediction(ClimateForecastEngine.Forecast forecast) {
        int year = forecast.year();
        double temperature = value(forecast, ClimateForecastEngine.Indicator.TEMPERATURE);
        double co2 = value(forecast, ClimateForecastEngine.Indicator.CO2);
        double seaLevel = value(forecast, ClimateForecastEngine.Indicator.SEA_LEVEL);
        double ice = value(forecast, ClimateForecastEngine.Indicator.POLAR_ICE);
        double ph = value(forecast, ClimateForecastEngine.Indicator.OCEAN_PH);
        double forest = value(forecast, ClimateForecastEngine.Indicator.FOREST);
        int weather = (int) Math.round(value(forecast, ClimateForecastEngine.Indicator.EXTREME_WEATHER));

        YearlyClimateData historical = dataManager.getClimateDataForYear(year);
        if (year <= 2024 && historical != null) {
            if (historical.getTemperatureAnomaly() != 0f) temperature = historical.getTemperatureAnomaly();
            if (historical.getCo2Level() > 0f) co2 = historical.getCo2Level();
            if (historical.getSeaLevelChange() != 0f) seaLevel = historical.getSeaLevelChange();
            if (historical.getArcticIceExtent() > 0f) ice = historical.getArcticIceExtent();
            if (historical.getOceanPH() > 0f) ph = historical.getOceanPH();
            if (historical.isGlobalForestCoverAvailable()) {
                forest = historical.getGlobalForestCover();
            } else {
                forest = Double.NaN;
            }
            if (historical.getExtremeWeatherEvents() > 0) weather = historical.getExtremeWeatherEvents();
        }
        if (year <= 2024 && historical == null) forest = Double.NaN;

        boolean kessler = isKesslerActive(year);
        int satellites = computeSatelliteCount(year, kessler);
        boolean future = year > 2024;
        String summary = buildSummary(year, temperature, co2, seaLevel, ice, satellites, kessler,
            forecast.scenario(), annualMitigationGt);
        return new ClimatePrediction(year, temperature, co2, seaLevel, ice, forest,
            satellites, kessler, summary, future, ph, weather, forecast);
    }

    private static double value(ClimateForecastEngine.Forecast forecast, ClimateForecastEngine.Indicator indicator) {
        ClimateForecastEngine.Estimate estimate = forecast.estimate(indicator);
        return estimate == null ? 0.0 : estimate.value();
    }

    private int computeSatelliteCount(int year, boolean kessler) {
        if (year < 1957) return 0;
        if (kessler) return Math.max(0, 60 - (year - kesslerTriggerYear) * 8);
        double progress = Math.min(1.0, Math.max(0.0, (year - 1957) / (2024.0 - 1957.0)));
        return Math.min(60, (int) (progress * progress * 60));
    }

    private boolean isKesslerActive(int year) {
        if (kesslerTriggered) return year >= kesslerTriggerYear;
        // Keep the existing optional future event, but make it deterministic by year.
        if (year >= 2040 && ((year * 37) % 100) < (year - 2040) * 0.12) {
            kesslerTriggered = true;
            kesslerTriggerYear = year;
            System.out.println("ClimateModel: Kessler scenario triggered at " + year);
            return true;
        }
        return false;
    }

    private String buildSummary(int year, double temp, double co2, double sea, double ice,
                                int satellites, boolean kessler,
                                ClimateForecastEngine.Scenario scenario, double mitigation) {
        StringBuilder out = new StringBuilder(String.format("Year %d (%s): ", year,
            year <= 2024 ? "observed" : scenario.displayName()));
        out.append(String.format("Temperature anomaly %+.2f C; CO2 %.1f ppm; sea level +%.1f mm; Arctic ice %.2f million km2. ",
            temp, co2, sea, ice));
        if (mitigation > 0) out.append(String.format("Active solutions mitigate %.2f Gt CO2e/year. ", mitigation));
        if (kessler) out.append(String.format("Kessler scenario active; %d satellites remain operational. ", satellites));
        return out.toString();
    }

    public ClimatePrediction getCurrentPrediction() { return currentPrediction; }
    public ClimateForecastEngine.Forecast getCurrentForecast() { return currentForecast; }
    public ClimateForecastEngine forecastEngine() { return forecastEngine; }
    public int getCurrentYear() { return currentYear; }
    public boolean isForecastEngineAvailable() { return forecastEngine != null; }
    /** @deprecated Use isForecastEngineAvailable(); the engine includes formula and SSP paths. */
    @Deprecated
    public boolean isMLLoaded() { return isForecastEngineAvailable(); }
    public boolean isKesslerTriggered() { return kesslerTriggered; }
    public double getAnnualMitigationGt() { return annualMitigationGt; }
    public double getTemperatureMitigationDelta() {
        return currentForecast == null ? 0.0 : currentForecast.temperatureMitigationDelta();
    }
    public double getTemperatureMitigationDeltaForYear(int year) {
        ClimateForecastEngine.Scenario scenario = StateManager.getInstance().getForecastScenario();
        return forecastEngine.forecast(year, scenario, annualMitigationGt).temperatureMitigationDelta();
    }
    public void triggerKessler(int year) { kesslerTriggered = true; kesslerTriggerYear = year; }
    public void resetKessler() { kesslerTriggered = false; kesslerTriggerYear = -1; }
}
