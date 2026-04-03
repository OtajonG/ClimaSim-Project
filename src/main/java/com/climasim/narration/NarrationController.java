package com.climasim.narration;

import com.climasim.core.ClimatePrediction;
import com.climasim.data.models.PolarIceData;

public class NarrationController {

    private final CoquiTTSNarrator narrator;
    private boolean enabled = true;
    private long lastNarrationTime = 0;
    private static final long COOLDOWN_MS = 45_000; // 45 seconds

    public NarrationController(PolarIceData iceData) {
        this.narrator = new CoquiTTSNarrator();
        System.out.println("✅ NarrationController ready");
    }

    // ── Polar ice (pre-recorded WAV) ──────────────────────────────────────────
    public void onPolarIceActivated(boolean isNorth, int year) {
        if (!enabled || !canNarrate()) return;
        System.out.println("🎙️ Narrating polar ice: " + (isNorth ? "North" : "South") + " " + year);
        narrator.narrate(isNorth, year);
        lastNarrationTime = System.currentTimeMillis();
    }

    // ── Climate timeline (pre-recorded → TTS fallback) ────────────────────────
    public void onClimateYearChanged(int year, ClimatePrediction prediction) {
        if (!enabled || !canNarrate()) return;
        if (prediction == null) return;
        String fallback = prediction.getSummary();
        narrator.narrateTimeline(year, fallback);
        lastNarrationTime = System.currentTimeMillis();
    }

    // ── Location selected (pre-recorded → TTS fallback) ───────────────────────
    public void onLocationSelected(String dataType, String locationName,
                                   int year, String description) {
        if (!enabled || !canNarrate()) return;
        narrator.narrateLocation(dataType, locationName, year, description);
        lastNarrationTime = System.currentTimeMillis();
    }

    // ── Controls ──────────────────────────────────────────────────────────────
    public void stopNarration() {
        if (narrator != null) narrator.stop();
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) narrator.stop();
    }

    public void shutdown() {
        stopNarration();
        if (narrator != null) narrator.shutdown();
    }

    public boolean isEnabled()   { return enabled; }
    public boolean isPlaying()   { return narrator != null && narrator.isPlaying(); }
    public boolean isNarrating() { return isPlaying(); }

    private boolean canNarrate() {
        return System.currentTimeMillis() - lastNarrationTime > COOLDOWN_MS;
    }
}