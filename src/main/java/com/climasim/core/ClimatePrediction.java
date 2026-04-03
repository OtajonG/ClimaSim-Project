package com.climasim.core;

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
    private final boolean isMLPrediction;     // true = ML, false = real data

    public ClimatePrediction(int year,
                             double temperatureAnomaly,
                             double co2Level,
                             double seaLevelRise,
                             double arcticIceExtent,
                             double forestCover,
                             int satelliteCount,
                             boolean kesslerActive,
                             String summary,
                             boolean isMLPrediction) {
        this.year               = year;
        this.temperatureAnomaly = temperatureAnomaly;
        this.co2Level           = co2Level;
        this.seaLevelRise       = seaLevelRise;
        this.arcticIceExtent    = arcticIceExtent;
        this.forestCover        = forestCover;
        this.satelliteCount     = satelliteCount;
        this.kesslerActive      = kesslerActive;
        this.summary            = summary;
        this.isMLPrediction     = isMLPrediction;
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
    public boolean isMLPrediction()         { return isMLPrediction; }
    public boolean isMLUnavailable() {
        return Double.isNaN(temperatureAnomaly);
    }
}