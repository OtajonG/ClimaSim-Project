package com.climasim.visualization;

import org.joml.Vector3f;

/**
 * SINGLE SOURCE OF TRUTH for every climate-metric-to-color mapping in the app.
 *
 * Previously each metric (temperature, forest loss, sea level, CO2, ocean pH,
 * disaster type/count) had its color logic duplicated across multiple files
 * (HeatMap, RegionHeatPoint, DataVisualizationPanel, ClimateParticleVisualizer),
 * each with slightly different thresholds/values. That meant the SAME data
 * value could render as a different color depending on which view/layer drew
 * it (3D globe heatmap vs particle layer vs UI panel text vs hex export).
 *
 * Every metric here has exactly ONE implementation. All call sites across the
 * app should call into this class instead of keeping a local copy.
 *
 * Two accessor forms are provided per metric:
 *   - toRGB(...)  -> Vector3f, for GL rendering (particles, points, meshes)
 *   - toHex(...)  -> "#RRGGBB" String, for UI text/backgrounds and data export
 * toHex is derived from toRGB so the two can never disagree.
 */
public final class ClimateColorScale {

    private ClimateColorScale() {} // static utility, no instances

    // =========================================================================
    // TEMPERATURE ANOMALY (°C, vs baseline)
    // Used by: HeatMap (globe heatmap layer), RegionHeatPoint (hex/data export),
    //          ClimateParticleVisualizer (temperature particle layer),
    //          DataVisualizationPanel (text coloring in the data panel)
    // =========================================================================
    public static Vector3f temperatureToRGB(float anomalyC) {
        if (anomalyC < -0.3f) {
            return new Vector3f(0.5f, 0.8f, 1.0f);
        } else if (anomalyC < 0.0f) {
            float t = (anomalyC + 0.3f) / 0.3f;
            return new Vector3f(0.5f + t * 0.5f, 0.8f + t * 0.2f, 1.0f);
        } else if (anomalyC < 1.0f) {
            return new Vector3f(1.0f, 1.0f, 1.0f - anomalyC * 0.4f);
        } else if (anomalyC < 2.0f) {
            float t = anomalyC - 1.0f;
            return new Vector3f(1.0f, 1.0f - t * 0.4f, 0.6f - t * 0.5f);
        } else {
            float t = Math.min(1.0f, (anomalyC - 2.0f) / 1.5f);
            return new Vector3f(1.0f, 0.6f - t * 0.5f, 0.1f);
        }
    }

    // =========================================================================
    // FOREST LOSS (% lost since baseline)
    // Used by: ClimateParticleVisualizer (forest particle layer),
    //          DataVisualizationPanel (text coloring)
    // =========================================================================
    public static Vector3f forestLossToRGB(float lossPercent) {
        float t = Math.min(1.0f, lossPercent / 30.0f);
        return new Vector3f(0.1f + t * 0.9f, 0.9f - t * 0.8f, 0.05f);
    }

    // =========================================================================
    // SEA LEVEL RISE (mm since 1993 baseline)
    // Used by: ClimateParticleVisualizer (sea level particle layer)
    // =========================================================================
    public static Vector3f seaLevelToRGB(float riseMM) {
        float t = Math.min(1.0f, riseMM / 200.0f);
        return new Vector3f(0.0f, 0.4f + t * 0.2f, 0.8f + t * 0.2f);
    }

    // =========================================================================
    // CO2 LEVEL (ppm)
    // Used by: ClimateParticleVisualizer (CO2 particle layer)
    // =========================================================================
    public static Vector3f co2ToRGB(float ppm) {
        float t = Math.min(1.0f, (ppm - 315f) / 200f);
        return new Vector3f(0.7f + t * 0.3f, 0.6f - t * 0.4f, 0.1f);
    }

    // =========================================================================
    // OCEAN pH (lower = more acidic = worse)
    // Used by: ClimateParticleVisualizer (ocean pH particle layer),
    //          DataVisualizationPanel (text coloring)
    // =========================================================================
    public static Vector3f oceanPHToRGB(float pH) {
        float t = Math.min(1.0f, Math.max(0f, (8.18f - pH) / 0.3f));
        return new Vector3f(t, 0.3f - t * 0.2f, 1.0f - t);
    }

    // =========================================================================
    // DISASTER TYPE (categorical, by name)
    // Used by: ClimateParticleVisualizer (disaster particle layer)
    // =========================================================================
    public static Vector3f disasterTypeToRGB(String type) {
        if (type == null) return new Vector3f(1.0f, 0.5f, 0.0f);
        String lower = type.toLowerCase();
        if (lower.contains("flood"))
            return new Vector3f(0.0f, 0.6f, 1.0f);
        if (lower.contains("drought"))
            return new Vector3f(1.0f, 0.85f, 0.0f);
        if (lower.contains("storm") || lower.contains("tropical") || lower.contains("cyclone"))
            return new Vector3f(0.8f, 0.0f, 1.0f);
        if (lower.contains("wildfire") || lower.contains("fire"))
            return new Vector3f(1.0f, 0.1f, 0.0f);
        if (lower.contains("earthquake") || lower.contains("ground"))
            return new Vector3f(1.0f, 0.55f, 0.0f);
        if (lower.contains("epidemic") || lower.contains("biological"))
            return new Vector3f(0.0f, 1.0f, 0.35f);
        if (lower.contains("volcanic"))
            return new Vector3f(1.0f, 0.25f, 0.0f);
        if (lower.contains("landslide") || lower.contains("avalanche"))
            return new Vector3f(0.85f, 0.6f, 0.05f);
        return new Vector3f(1.0f, 0.5f, 0.0f);
    }

    // =========================================================================
    // DISASTER COUNT (annual count, categorical severity bands)
    // Used by: DataVisualizationPanel (text coloring)
    // =========================================================================
    public static Vector3f disasterCountToRGB(int count) {
        if (count < 50)  return new Vector3f(0.3f, 1.0f, 0.3f);
        if (count < 100) return new Vector3f(1.0f, 1.0f, 0.3f);
        return new Vector3f(1.0f, 0.3f, 0.3f);
    }
    // =========================================================================
    // GENERIC 0-1 SEVERITY (normalized elsewhere by the caller — particle
    // severity, progress toward a benchmark target, etc.)
    // Used by: SolutionsPanel (sector benchmark bars), ThreeViewPanel (particle
    // severity text/bar — replaces two near-identical local copies)
    // =========================================================================
    public static Vector3f severityToRGB(float t) {
        t = Math.max(0f, Math.min(1f, t));
        if (t > 0.7f) return new Vector3f(1.0f, 0.25f, 0.25f);
        if (t > 0.4f) return new Vector3f(1.0f, 0.65f, 0.15f);
        return new Vector3f(0.35f, 0.85f, 0.35f);
    }
    public static String severityToHex(float t) { return toHex(severityToRGB(t)); }

    // =========================================================================
    // SOLUTION SPEED OF ACTION (categorical, Drawdown's own labels)
    // Used by: SolutionsPanel (per-solution urgency dot)
    // =========================================================================
    public static Vector3f actionSpeedToRGB(String speed) {
        if (speed == null) return new Vector3f(0.6f, 0.6f, 0.6f);
        String s = speed.toLowerCase();
        if (s.contains("emergency")) return new Vector3f(1.0f, 0.35f, 0.3f);
        if (s.contains("gradual"))   return new Vector3f(0.3f, 0.7f, 1.0f);
        if (s.contains("delayed"))   return new Vector3f(1.0f, 0.75f, 0.3f);
        return new Vector3f(0.6f, 0.6f, 0.6f);
    }
    public static String actionSpeedToHex(String speed) { return toHex(actionSpeedToRGB(speed)); }
    // =========================================================================
    // HEX CONVERSION — derived from the RGB functions above so hex/UI text
    // and GL rendering can never disagree.
    // =========================================================================
    public static String toHex(Vector3f rgb) {
        int r = clampByte(rgb.x);
        int g = clampByte(rgb.y);
        int b = clampByte(rgb.z);
        return String.format("#%02X%02X%02X", r, g, b);
    }

    public static String temperatureToHex(float anomalyC)   { return toHex(temperatureToRGB(anomalyC)); }
    public static String forestLossToHex(float lossPercent) { return toHex(forestLossToRGB(lossPercent)); }
    public static String seaLevelToHex(float riseMM)        { return toHex(seaLevelToRGB(riseMM)); }
    public static String co2ToHex(float ppm)                { return toHex(co2ToRGB(ppm)); }
    public static String oceanPHToHex(float pH)              { return toHex(oceanPHToRGB(pH)); }
    public static String disasterTypeToHex(String type)      { return toHex(disasterTypeToRGB(type)); }
    public static String disasterCountToHex(int count)       { return toHex(disasterCountToRGB(count)); }

    private static int clampByte(float v) {
        return Math.max(0, Math.min(255, Math.round(v * 255f)));
    }
}