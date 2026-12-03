package com.climasim.narration;

import com.climasim.data.models.PolarIceData;
public class NarrationController {

    private final CoquiTTSNarrator narrator;
    private boolean enabled = true;
    private long lastNarrationTime = 0;
    private static final long NARRATION_COOLDOWN = 5000; // 5 seconds

    public NarrationController(PolarIceData iceData) {
        this.narrator = new CoquiTTSNarrator();
        System.out.println("NarrationController ready");
    }

    // ── Polar ice (pre-recorded WAV) ──────────────────────────────────────────
    public void onPolarIceActivated(boolean isNorth, int year) {
        if (!enabled || !canNarrate()) return;
        System.out.println("Narrating: " + (isNorth ? "North" : "South") + " Pole, " + year);
        narrator.narrate(isNorth, year);
        lastNarrationTime = System.currentTimeMillis();
    }

    // ── Climate year narration (called from Timeline "Narrate Year" button) ───
    public void onClimateYearChanged(int year,
            com.climasim.core.ClimatePrediction prediction) {
        if (!enabled || !canNarrate()) return;
        if (prediction == null) return;
        String text = prediction.getSummary();
        if (text == null || text.isEmpty()) return;
        System.out.println("Narrating year " + year);
        // Try weather WAVs as general timeline fallback since they have real climate content
        narrator.narrateTimeline(year, text);
        lastNarrationTime = System.currentTimeMillis();
    }

    // ── Particle location narration (called when user clicks a particle) ──────
    public void onLocationSelected(String dataType, String locationName,
                                   int year, String description) {
        if (!enabled || !canNarrate()) return;
        if (description == null || description.isEmpty()) return;

        System.out.println("Narrating location: " + locationName
            + " (" + dataType + ", " + year + ")");

        // ✅ Use narrateLocation — tries pre-recorded first, TTS fallback
        narrator.narrateLocation(dataType, locationName, year, description);
        lastNarrationTime = System.currentTimeMillis();
    }

    // ── Climate issue narration (called from Climate Issue panel button) ──────
    public void onClimateIssueNarrate(String dataType, int year, String text) {
        if (!enabled || !canNarrate()) return;
        if (text == null || text.isEmpty()) return;
        System.out.println("Narrating climate issue: " + dataType + " for " + year);
        narrator.narrateClimateIssue(dataType, year, text);
        lastNarrationTime = System.currentTimeMillis();
    }


    // ── Control ───────────────────────────────────────────────────────────────
    public void stopNarration() {
        narrator.stop();
        System.out.println("Narration stopped");
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) narrator.stop();
        System.out.println("Narrator " + (enabled ? "enabled" : "disabled"));
    }

    public boolean isEnabled()   { return enabled; }
    public boolean isNarrating() { return narrator != null && narrator.isPlaying(); }
    public boolean isPlaying()   { return isNarrating(); }

    public void shutdown() {
        stopNarration();
        if (narrator != null) narrator.shutdown();
        System.out.println("NarrationController shutdown complete");
    }

    private boolean canNarrate() {
        return System.currentTimeMillis() - lastNarrationTime > NARRATION_COOLDOWN;
    }
    // ADD these methods to NarrationController.java:

    public void onBlackHoleJourneyStarted() {
        if (!enabled || !canNarrate()) return;
        narrator.narrateClimateIssue("blackhole", 0,
            "You are approaching Sagittarius A-star, the supermassive black hole " +
            "at the center of our galaxy. Its mass is 4 million times that of our Sun. " +
            "At the event horizon, time itself slows. Nothing, not even light, escapes. " +
            "You are witnessing one of the universe's most extreme phenomena.");
        lastNarrationTime = System.currentTimeMillis();
    }

    public void onPlanetSelected(String planetName) {
        if (!enabled || !canNarrate()) return;
        narrator.narrateClimateIssue(planetName.toLowerCase(), 0,
            getPlanetNarration(planetName));
        lastNarrationTime = System.currentTimeMillis();
    }

    private String getPlanetNarration(String planet) {
        switch (planet.toLowerCase()) {
            case "sun":
                return "The Sun. A G-type main-sequence star 4.6 billion years old. " +
                    "Its surface temperature is 5,500 degrees Celsius. " +
                    "Every second it converts 600 million tonnes of hydrogen into helium. " +
                    "Without it, Earth's surface temperature would be minus 270 degrees.";
            case "moon":
                return "Earth's Moon. Formed 4.5 billion years ago when a Mars-sized body " +
                    "struck the early Earth. It stabilizes Earth's axial tilt, " +
                    "making our climate predictable enough for life. " +
                    "Its gravitational pull drives Earth's tides.";
            case "mercury":
                return "Mercury. The smallest planet and closest to the Sun. " +
                    "Its surface reaches 430 degrees Celsius by day " +
                    "and drops to minus 180 degrees at night. " +
                    "No atmosphere to retain heat. A world of extremes.";
            case "venus":
                return "Venus. Earth's twin in size, but a cautionary tale. " +
                    "Its thick carbon dioxide atmosphere creates a runaway greenhouse effect. " +
                    "Surface temperature: 465 degrees Celsius. " +
                    "The hottest planet in the solar system. " +
                    "What Earth could become if warming continues unchecked.";
            case "mars":
                return "Mars. The red planet. Once warmer and wetter, " +
                    "it lost its magnetic field and atmosphere billions of years ago. " +
                    "Its surface shows ancient riverbeds and polar ice caps. " +
                    "A reminder that planetary climates are not permanent.";
            case "jupiter":
                return "Jupiter. The solar system's largest planet, " +
                    "a gas giant 1,300 times Earth's volume. " +
                    "Its Great Red Spot is a storm larger than Earth " +
                    "that has raged for at least 350 years. " +
                    "Its gravity shields the inner planets from asteroid impacts.";
            case "saturn":
                return "Saturn. The ringed giant. Its iconic rings are made of " +
                    "ice and rock, spanning 282,000 kilometers but only 10 meters thick. " +
                    "Saturn is less dense than water. " +
                    "Its moon Titan has a thick nitrogen atmosphere and liquid methane lakes, " +
                    "the only known body besides Earth with stable surface liquids.";
            default:
                return planet + ". A world beyond our own, " +
                    "reminding us how rare and precious Earth's conditions are.";
        }
    }
}