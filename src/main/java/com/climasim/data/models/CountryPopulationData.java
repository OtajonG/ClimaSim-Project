package com.climasim.data.models;

import java.util.Map;
import java.util.TreeMap;

/**
 * Per-country population time series, loaded from World Bank SP.POP.TOTL.
 * Real data covers 1960 through whatever the file's last non-blank year is
 * for that country (tracked per-country, not assumed uniform, in case some
 * countries have gaps).
 *
 * Years beyond the last real data point are extrapolated using this
 * country's own average annual growth rate over its last ~10 real years,
 * linearly tapered to zero by 2100 — avoids both runaway compounding for
 * fast-growing countries and a hard "population just stops" cliff.
 */
public class CountryPopulationData {
    private final String countryCode; // ISO3
    private final TreeMap<Integer, Double> historical = new TreeMap<>();

    private Integer lastRealYear    = null;
    private double  lastRealValue   = Double.NaN;
    private double  annualGrowthRate = 0.0;

    public CountryPopulationData(String countryCode) {
        this.countryCode = countryCode;
    }

    public void addYear(int year, double population) {
        historical.put(year, population);
    }

    /** Call once after all years are loaded for this country. */
    public void finalizeSeries() {
        if (historical.isEmpty()) return;
        lastRealYear  = historical.lastKey();
        lastRealValue = historical.get(lastRealYear);

        int startYear = Math.max(historical.firstKey(), lastRealYear - 10);
        Double startVal = historical.get(startYear);
        if (startVal == null) {
            Map.Entry<Integer, Double> floor = historical.floorEntry(startYear);
            if (floor != null) { startYear = floor.getKey(); startVal = floor.getValue(); }
        }
        if (startVal != null && startVal > 0 && lastRealYear > startYear) {
            int span = lastRealYear - startYear;
            annualGrowthRate = Math.pow(lastRealValue / startVal, 1.0 / span) - 1.0;
        }
    }

    public String getCountryCode() { return countryCode; }
    public boolean hasData()       { return !historical.isEmpty(); }
    public Integer getLastRealYear() { return lastRealYear; }

    /** Real value if present; otherwise tapered-growth extrapolation. */
    public double getPopulationForYear(int year) {
        Double real = historical.get(year);
        if (real != null) return real;
        if (lastRealYear == null) return Double.NaN;

        if (year <= lastRealYear) {
            Map.Entry<Integer, Double> before = historical.floorEntry(year);
            Map.Entry<Integer, Double> after  = historical.ceilingEntry(year);
            if (before != null && after != null) {
                double t = (year - before.getKey()) / (double) (after.getKey() - before.getKey());
                return before.getValue() + (after.getValue() - before.getValue()) * t;
            }
            return before != null ? before.getValue() : lastRealValue;
        }

        double value = lastRealValue;
        final int TAPER_END = 2100;
        for (int y = lastRealYear + 1; y <= year; y++) {
            double taperT = TAPER_END > lastRealYear
                ? Math.min(1.0, (double) (y - lastRealYear) / (TAPER_END - lastRealYear))
                : 1.0;
            double currentRate = annualGrowthRate * (1.0 - taperT);
            value *= (1.0 + currentRate);
        }
        return Math.max(0, value);
    }
}