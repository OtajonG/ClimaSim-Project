package com.climasim.ui.panels;

import com.climasim.state.StateManager;
import imgui.ImGui;
import imgui.type.ImBoolean;

/**
 * Panel for displaying information about celestial objects
 * Shows details about the Sun, Moon, and stars
 */
public class CelestialObjectsPanel {
    
    private StateManager stateManager;
    
    // Visibility toggles
    private ImBoolean showSun = new ImBoolean(true);
    private ImBoolean showMoon = new ImBoolean(true);
    private ImBoolean showStars = new ImBoolean(true);
    
    // Animation states
    private float sunRotation = 0.0f;
    private float moonPhase = 0.0f;
    
    public CelestialObjectsPanel(StateManager stateManager) {
        this.stateManager = stateManager;
        System.out.println("✅ CelestialObjectsPanel initialized");
    }
    
    /**
     * Render the celestial objects info panel
     */
    public void render(float deltaTime) {
        // Only show if celestial objects are active
        if (!stateManager.isCelestialObjectsActive()) {
            return;
        }
        
        // Update animations
        sunRotation += deltaTime * 10.0f; // Slow rotation
        moonPhase += deltaTime * 0.1f;
        if (moonPhase > 360.0f) moonPhase = 0.0f;
        
        // Position in bottom-right corner
        ImGui.setNextWindowPos(ImGui.getMainViewport().getWorkSizeX() - 320, 
                               ImGui.getMainViewport().getWorkSizeY() - 280);
        ImGui.setNextWindowSize(300, 250);
        ImGui.setNextWindowBgAlpha(0.85f);
        
        if (ImGui.begin("☀️ Celestial Objects", imgui.flag.ImGuiWindowFlags.NoResize)) {
            
            ImGui.textColored(1.0f, 0.9f, 0.4f, 1.0f, "Space Environment");
            ImGui.separator();
            ImGui.spacing();
            
            // Sun section
            ImGui.checkbox("☀️ Sun", showSun);
            if (showSun.get()) {
                ImGui.indent(15.0f);
                ImGui.text("Distance: 149.6M km");
                ImGui.text("Type: G-type main-sequence");
                ImGui.text("Effect: Primary light source");
                ImGui.progressBar((float)Math.sin(sunRotation * 0.1f) * 0.5f + 0.5f, 0, 0, "Solar Activity");
                ImGui.unindent(15.0f);
            }
            
            ImGui.spacing();
            
            // Moon section
            ImGui.checkbox("🌙 Moon", showMoon);
            if (showMoon.get()) {
                ImGui.indent(15.0f);
                ImGui.text("Distance: 384,400 km");
                ImGui.text("Type: Natural satellite");
                ImGui.text("Phase: " + getMoonPhaseName(moonPhase));
                ImGui.progressBar(moonPhase / 360.0f, 0, 0, "Lunar Cycle");
                ImGui.unindent(15.0f);
            }
            
            ImGui.spacing();
            
            // Stars section
            ImGui.checkbox("⭐ Star Field", showStars);
            if (showStars.get()) {
                ImGui.indent(15.0f);
                ImGui.text("Visible stars: ~2,500");
                ImGui.text("Background: Milky Way");
                ImGui.unindent(15.0f);
            }
            
            ImGui.spacing();
            ImGui.separator();
            ImGui.textWrapped("💡 These objects provide realistic lighting and spatial context for Earth visualization.");
        }
        ImGui.end();
    }
    
    /**
     * Get moon phase name based on angle
     */
    private String getMoonPhaseName(float angle) {
        if (angle < 45 || angle >= 315) return "New Moon";
        if (angle < 90) return "Waxing Crescent";
        if (angle < 135) return "First Quarter";
        if (angle < 180) return "Waxing Gibbous";
        if (angle < 225) return "Full Moon";
        if (angle < 270) return "Waning Gibbous";
        if (angle < 315) return "Last Quarter";
        return "Waning Crescent";
    }
    
    // Getters
    public boolean isSunVisible() {
        return showSun.get();
    }
    
    public boolean isMoonVisible() {
        return showMoon.get();
    }
    
    public boolean areStarsVisible() {
        return showStars.get();
    }
    
    public float getSunRotation() {
        return sunRotation;
    }
    
    public float getMoonPhase() {
        return moonPhase;
    }
}