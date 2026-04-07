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
}