package com.climasim.ui.panels;

import com.climasim.state.StateManager;
import imgui.ImGui;
import imgui.type.ImBoolean;

/**
 * Panel for displaying satellite and space debris information
 * Shows aerospace pollution data and statistics
 */
public class SatellitePollutionPanel {
    
    private StateManager stateManager;
    
    // Visibility toggles
    private ImBoolean showActiveSatellites = new ImBoolean(true);
    private ImBoolean showDebris = new ImBoolean(true);
    private ImBoolean showOrbits = new ImBoolean(true);
    
    // Statistics (these would be updated from real data)
    private int activeSatellites = 8_377;
    private int debrisObjects = 34_000;
    private int totalLaunches = 6_380;
    
    // Animation
    private float dataUpdateTimer = 0.0f;
    
    public SatellitePollutionPanel(StateManager stateManager) {
        this.stateManager = stateManager;
        System.out.println("✅ SatellitePollutionPanel initialized");
    }
    
    /**
     * Render the satellite pollution panel
     */
    public void render(float deltaTime) {
        // Only show if satellite pollution visualization is active
        if (!stateManager.isSatellitePollutionActive()) {
            return;
        }
        
        // Update animation timer
        dataUpdateTimer += deltaTime;
        
        // Position in top-left corner
        ImGui.setNextWindowPos(20, 80);
        ImGui.setNextWindowSize(340, 420);
        ImGui.setNextWindowBgAlpha(0.85f);
        
        if (ImGui.begin("🛰️ Aerospace Pollution", imgui.flag.ImGuiWindowFlags.NoResize)) {
            
            ImGui.textColored(0.6f, 0.8f, 1.0f, 1.0f, "Space Environment Status");
            ImGui.separator();
            ImGui.spacing();
            
            // === STATISTICS SECTION ===
            ImGui.textColored(1.0f, 1.0f, 0.6f, 1.0f, "Current Statistics");
            ImGui.spacing();
            
            ImGui.text("Active Satellites:");
            ImGui.sameLine(200);
            ImGui.textColored(0.4f, 1.0f, 0.4f, 1.0f, String.format("%,d", activeSatellites));
            
            ImGui.text("Space Debris:");
            ImGui.sameLine(200);
            ImGui.textColored(1.0f, 0.4f, 0.4f, 1.0f, String.format("%,d", debrisObjects));
            
            ImGui.text("Total Launches:");
            ImGui.sameLine(200);
            ImGui.text(String.format("%,d", totalLaunches));
            
            ImGui.spacing();
            ImGui.separator();
            ImGui.spacing();
            
            // === VISUALIZATION TOGGLES ===
            ImGui.textColored(1.0f, 1.0f, 0.6f, 1.0f, "Display Options");
            ImGui.spacing();
            
            ImGui.checkbox("🛰️ Active Satellites", showActiveSatellites);
            if (showActiveSatellites.get()) {
                ImGui.indent(20.0f);
                ImGui.bulletText("Communication");
                ImGui.bulletText("Navigation (GPS)");
                ImGui.bulletText("Earth Observation");
                ImGui.bulletText("Scientific Research");
                ImGui.unindent(20.0f);
            }
            
            ImGui.spacing();
            
            ImGui.checkbox("💥 Space Debris", showDebris);
            if (showDebris.get()) {
                ImGui.indent(20.0f);
                ImGui.bulletText("Dead satellites");
                ImGui.bulletText("Rocket stages");
                ImGui.bulletText("Collision fragments");
                ImGui.bulletText("Mission debris");
                ImGui.unindent(20.0f);
            }
            
            ImGui.spacing();
            
            ImGui.checkbox("⭕ Orbital Paths", showOrbits);
            
            ImGui.spacing();
            ImGui.separator();
            ImGui.spacing();
            
            // === ENVIRONMENTAL IMPACT ===
            ImGui.textColored(1.0f, 0.7f, 0.4f, 1.0f, "⚠️ Environmental Impact");
            ImGui.spacing();
            
            ImGui.bulletText("Collision risk increasing");
            ImGui.bulletText("Kessler Syndrome threat");
            ImGui.bulletText("Launch emissions: ~300 tons CO₂");
            ImGui.bulletText("Aluminum oxide in atmosphere");
            
            ImGui.spacing();
            ImGui.separator();
            
            // === GROWTH CHART ===
            float[] debrisGrowth = {
                100, 250, 500, 1200, 2500, 5000, 8000, 12000, 18000, 34000
            };
            
            ImGui.text("📈 Debris Growth (1960-2025)");
            ImGui.plotLines("##debrischart", debrisGrowth, debrisGrowth.length, 
                           0, "", 0, 35000, 300, 80);
            
            ImGui.spacing();
            ImGui.textWrapped("💡 Space debris poses risks to active satellites and future space missions. Mitigation efforts are crucial.");
        }
        ImGui.end();
    }
    
    /**
     * Update statistics with new year data
     */
    public void updateForYear(int year) {
        // Simulate growth over time (would use real data in production)
        if (year >= 1957) {
            int yearsElapsed = year - 1957;
            activeSatellites = Math.min(8377, 50 * yearsElapsed);
            debrisObjects = Math.min(34000, 500 * yearsElapsed);
            totalLaunches = Math.min(6380, 100 * yearsElapsed);
        }
    }
    
    // Getters
    public boolean shouldShowActiveSatellites() {
        return showActiveSatellites.get();
    }
    
    public boolean shouldShowDebris() {
        return showDebris.get();
    }
    
    public boolean shouldShowOrbits() {
        return showOrbits.get();
    }
    
    public int getActiveSatelliteCount() {
        return activeSatellites;
    }
    
    public int getDebrisCount() {
        return debrisObjects;
    }
}