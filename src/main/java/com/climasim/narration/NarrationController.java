package com.climasim.narration;

import com.climasim.data.models.PolarIceData;

public class NarrationController {
    
    private CoquiTTSNarrator narrator;
    private boolean enabled = true;
    private long lastNarrationTime = 0;
    private static final long NARRATION_COOLDOWN = 45000; // 45 seconds (matches medium length)
    
    public NarrationController(PolarIceData iceData) {
        this.narrator = new CoquiTTSNarrator();
        System.out.println("✅ NarrationController ready");
    }
    
    public void onPolarIceActivated(boolean isNorth, int year) {
        if (!enabled) {
            System.out.println("⏸️ Narrator disabled");
            return;
        }
        
        if (!canNarrate()) {
            long waitTime = (NARRATION_COOLDOWN - (System.currentTimeMillis() - lastNarrationTime)) / 1000;
            System.out.println("⏳ Please wait " + waitTime + " seconds before next narration");
            return;
        }
        
        String pole = isNorth ? "North" : "South";
        System.out.println("🎙️ Narrating: " + pole + " Pole, " + year);
        
        narrator.narrate(isNorth, year);
        lastNarrationTime = System.currentTimeMillis();
    }
    
    private boolean canNarrate() {
        return System.currentTimeMillis() - lastNarrationTime > NARRATION_COOLDOWN;
    }
    
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) narrator.stop();
        System.out.println("🔊 Narrator " + (enabled ? "enabled" : "disabled"));
    }
    public void onClimateYearChanged(int year, com.climasim.core.ClimatePrediction prediction) {
        if (!enabled || !canNarrate()) return;
        if (prediction == null) return;

        // Build narration text from real data
        String text = prediction.getSummary();
        if (text == null || text.isEmpty()) return;

        System.out.println("🎙️ Narrating year " + year + ": " + text.substring(0, Math.min(80, text.length())) + "...");
        narrator.narrateText(text);
        lastNarrationTime = System.currentTimeMillis();
    }
    // ✅ NEW: Stop narration immediately
    public void stopNarration() {
        if (narrator != null) {
            narrator.stop();
            System.out.println("🔇 Narration stopped by user");
        }
    }
    
    // ✅ NEW: Check if currently narrating
    public boolean isNarrating() {
        return narrator != null && narrator.isPlaying();
    }
    
    // ✅ NEW: Shutdown narrator completely
    /**
     * CRITICAL: Call this in Application.cleanup() to prevent lingering threads
     */
    public void shutdown() {
        stopNarration();
        if (narrator != null) {
            narrator.shutdown();
            System.out.println("✅ NarrationController shutdown complete");
        }
    }
    
    public boolean isEnabled() { return enabled; }
    public boolean isPlaying() { return narrator.isPlaying(); }
}