package com.climasim.data.models;

import org.joml.Vector3f;
import java.util.Map;
import java.util.TreeMap;

public class CountryEmissions {
    public static final int FIRST_SUPPORTED_YEAR = 1990;
    public static final int LAST_SUPPORTED_YEAR = 2035;

    private final String countryCode;
    private final String countryName;
    private final Map<Integer, Double> historicalEmissions  = new TreeMap<>(); // year → MtCO2e
    private final Map<Integer, Double> currentPolicyMax     = new TreeMap<>();
    private final Map<Integer, Double> currentPolicyMin     = new TreeMap<>();
    private final Map<Integer, Double> compatible15C        = new TreeMap<>();
    private final Map<Integer, Double> almostSufficient     = new TreeMap<>();
    private String rating = "Unknown";
    private double latitude;
    private double longitude;

    public CountryEmissions(String countryCode, String countryName) {
        this.countryCode = countryCode;
        this.countryName = countryName;
    }

    public void addEmission(String scenario, int year, double value) {
        switch (scenario) {
            case "Historical":              historicalEmissions.put(year, value); break;
            case "Current Policy, Max":     currentPolicyMax.put(year, value);    break;
            case "Current Policy, Min":     currentPolicyMin.put(year, value);    break;
            case "1.5C compatible":         compatible15C.put(year, value);       break;
            case "Almost sufficient":       almostSufficient.put(year, value);    break;
        }
    }

    /** Get best available emission for a year — historical first, then policy projection */
    public double getEmissionForYear(int year) {
        if (!isYearSupported(year)) return Double.NaN;
        if (historicalEmissions.containsKey(year))
            return historicalEmissions.get(year);
        // Average of max/min policy
        Double max = currentPolicyMax.get(year);
        Double min = currentPolicyMin.get(year);
        if (max != null && min != null) return (max + min) / 2.0;
        if (max != null) return max;
        if (min != null) return min;
        return Double.NaN;
    }

    public static boolean isYearSupported(int year) {
        return year >= FIRST_SUPPORTED_YEAR && year <= LAST_SUPPORTED_YEAR;
    }

    public double get15CTargetForYear(int year) {
        return compatible15C.getOrDefault(year, Double.NaN);
    }

    /** Rating color as RGB float[3] */
    public Vector3f getRatingColor() {
        switch (rating) {
            case "1.5C compatible":      return new Vector3f(0.2f, 0.8f, 0.2f);
            case "Almost sufficient":    return new Vector3f(0.5f, 0.9f, 0.3f);
            case "Insufficient":         return new Vector3f(1.0f, 0.8f, 0.2f);
            case "Highly insufficient":  return new Vector3f(1.0f, 0.6f, 0.1f);
            case "Critically insufficient": return new Vector3f(1.0f, 0.2f, 0.2f);
            default:                     return new Vector3f(0.6f, 0.6f, 0.6f);
        }
    }

    /** Particle size based on emissions (normalized 6-20 range) */
    public float getParticleSize(int year) {
        double em = getEmissionForYear(year);
        if (Double.isNaN(em) || em <= 0) return 6.0f;
        // Scale: 0-10000 MtCO2e → 6-20 px
        return 6.0f + (float) Math.min(14.0, em / 500.0);
    }

    public String getCountryCode() { return countryCode; }
    public String getCountryName() { return countryName; }
    public String getRating()      { return rating; }
    public void   setRating(String r) { this.rating = r; }
    public double getLatitude()    { return latitude; }
    public double getLongitude()   { return longitude; }
    public void   setCoordinates(double lat, double lon) { latitude = lat; longitude = lon; }
    public Map<Integer, Double> getHistoricalEmissions() { return historicalEmissions; }
}
