package com.climasim.core;

import com.climasim.ml.ClimateForecastEngine;

/**
 * Simple data container for all climate indicators at a given year.
 * Used by ClimateModel and TimelineSimulationPanel.
 */
public class ClimatePrediction {

    private final int    year;
    private final double temperatureAnomaly;  // °C above 1981-2010 baseline
    private final double co2Level;            // ppm
    private final double seaLevelRise;        // mm since 1993
    private final double arcticIceExtent;     // million km²
    private final double forestCover;         // million ha
    private final int    satelliteCount;
    private final boolean kesslerActive;
    private final String summary;
    private final boolean futureProjection;
    private final double oceanPH;
    private final int extremeWeatherEvents;
    private final ClimateForecastEngine.Forecast forecast;

    public ClimatePrediction(int year,
                             double temperatureAnomaly,
                             double co2Level,
                             double seaLevelRise,
                             double arcticIceExtent,
                             double forestCover,
                             int satelliteCount,
                             boolean kesslerActive,
                             String summary,
                             boolean futureProjection) {
        this(year, temperatureAnomaly, co2Level, seaLevelRise, arcticIceExtent,
            forestCover, satelliteCount, kesslerActive, summary, futureProjection,
            Double.NaN, 0, null);
    }

    public ClimatePrediction(int year,
                             double temperatureAnomaly,
                             double co2Level,
                             double seaLevelRise,
                             double arcticIceExtent,
                             double forestCover,
                             int satelliteCount,
                             boolean kesslerActive,
                             String summary,
                             boolean futureProjection,
                             double oceanPH,
                             int extremeWeatherEvents,
                             ClimateForecastEngine.Forecast forecast) {
        this.year               = year;
        this.temperatureAnomaly = temperatureAnomaly;
        this.co2Level           = co2Level;
        this.seaLevelRise       = seaLevelRise;
        this.arcticIceExtent    = arcticIceExtent;
        this.forestCover        = forestCover;
        this.satelliteCount     = satelliteCount;
        this.kesslerActive      = kesslerActive;
        this.summary            = summary;
        this.futureProjection  = futureProjection;
        this.oceanPH            = oceanPH;
        this.extremeWeatherEvents = extremeWeatherEvents;
        this.forecast           = forecast;
    }

    public int     getYear()                { return year; }
    public double  getTemperatureAnomaly()  { return temperatureAnomaly; }
    public double  getCo2Level()            { return co2Level; }
    public double  getSeaLevelRise()        { return seaLevelRise; }
    public double  getArcticIceExtent()     { return arcticIceExtent; }
    public double  getForestCover()         { return forestCover; }
    public int     getSatelliteCount()      { return satelliteCount; }
    public boolean isKesslerActive()        { return kesslerActive; }
    public String  getSummary()             { return summary; }
    public boolean isFutureProjection()     { return futureProjection; }
    /** @deprecated Use per-indicator forecast provenance instead of a year-based flag. */
    @Deprecated
    public boolean isMLPrediction() {
        return forecast != null && forecast.estimates().values().stream()
            .anyMatch(estimate -> estimate.provenance() == ClimateForecastEngine.Provenance.SMILE_ML_FORECAST);
    }
    public double  getOceanPH()              { return oceanPH; }
    public int     getExtremeWeatherEvents()  { return extremeWeatherEvents; }
    public ClimateForecastEngine.Forecast getForecast() { return forecast; }
    public boolean isMLUnavailable() {
        return Double.isNaN(temperatureAnomaly);
    }
}
