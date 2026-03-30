package com.climasim.ui.panels;

import com.climasim.state.StateManager;

import imgui.ImGui;
import imgui.type.ImBoolean;
import imgui.type.ImFloat;
import imgui.type.ImInt;

/**
 * Control panel for managing all visualization layers.
 * Provides toggle switches and settings for different visualization modes.
 * 
 * FIXES APPLIED:
 *  - All visibility toggles use ImBoolean (ImGui cannot modify primitive booleans)
 *  - Checkboxes pass ImBoolean directly so ImGui updates them
 *  - Added missing ImGui.end() call
 *  - Getters return .get() from ImBoolean
 *  - Debug prints added so you can see toggles firing in console
 */
public class VisualizationControlPanel {

    private StateManager stateManager;

    // UI State
    private boolean isExpanded = true;
    private float panelAlpha = 0.9f;

    // Year selection
    private ImInt selectedYear = new ImInt(2024);
    private int minYear = 1980;
    private int maxYear = 2050;

    // Visualization intensity controls
    private ImFloat heatMapIntensity = new ImFloat(1.0f);
    private ImFloat cloudOpacity     = new ImFloat(0.7f);
    private ImFloat satelliteScale   = new ImFloat(1.0f);

    // ✅ Layer visibility — ImBoolean so ImGui can flip them directly
    private ImBoolean showClouds           = new ImBoolean(false);
    private ImBoolean showCelestialObjects = new ImBoolean(false);
    private ImBoolean showSatellites       = new ImBoolean(false);

    public VisualizationControlPanel(StateManager stateManager) {
        this.stateManager = stateManager;
        System.out.println("✅ VisualizationControlPanel initialized");
    }

    /**
     * Render the control panel
     */
    public void render(float deltaTime) {
        ImGui.setNextWindowPos(ImGui.getMainViewport().getWorkSizeX() - 340, 80);
        ImGui.setNextWindowSize(320, 580);
        ImGui.setNextWindowBgAlpha(panelAlpha);

        int flags = imgui.flag.ImGuiWindowFlags.NoResize;
        if (!isExpanded) {
            flags |= imgui.flag.ImGuiWindowFlags.NoScrollbar;
        }

        if (ImGui.begin("🌍 Visualization Controls", flags)) {

            // === HEADER ===
            ImGui.textColored(0.4f, 0.8f, 1.0f, 1.0f, "Layer Management");
            ImGui.separator();
            ImGui.spacing();

            // =================================================================
            // TEMPERATURE DATA SECTION
            // =================================================================
            ImGui.pushStyleColor(imgui.flag.ImGuiCol.Header, 0.8f, 0.2f, 0.2f, 0.8f);
            if (ImGui.collapsingHeader("🔥 Temperature Data", imgui.flag.ImGuiTreeNodeFlags.DefaultOpen)) {
                ImGui.indent(10.0f);

                // --- Heat Map toggle ---
                // Heat map is tied to the TEMPERATURE_VISUALIZATION state, not a simple flag.
                // We read the current state and toggle via enter/exit methods.
                ImBoolean heatMapBool = new ImBoolean(stateManager.isTemperatureVisualizationEnabled());
                if (ImGui.checkbox("Heat Map Particles", heatMapBool)) {
                    if (heatMapBool.get()) {
                        stateManager.enterTemperatureVisualization();
                        System.out.println(">>> Heat Map ENABLED");
                    } else {
                        stateManager.exitTemperatureVisualization();
                        System.out.println(">>> Heat Map DISABLED");
                    }
                }

                if (stateManager.isTemperatureVisualizationEnabled()) {
                    ImGui.spacing();
                    ImGui.text("Intensity:");
                    ImGui.sameLine();
                    ImGui.sliderFloat("##heatintensity", heatMapIntensity.getData(), 0.1f, 2.0f, "%.1f");
                }

                ImGui.spacing();

                // --- Temperature Clouds toggle ---
                if (ImGui.checkbox("Temperature Clouds", showClouds)) {
                    // ImGui already flipped showClouds for us — just push to StateManager
                    stateManager.enableCloudsVisualization(showClouds.get());
                    System.out.println(">>> Clouds toggled: " + showClouds.get());
                }

                if (showClouds.get()) {
                    ImGui.spacing();
                    ImGui.text("Cloud Opacity:");
                    ImGui.sameLine();
                    ImGui.sliderFloat("##cloudopacity", cloudOpacity.getData(), 0.1f, 1.0f, "%.1f");
                }

                ImGui.unindent(10.0f);
            }
            ImGui.popStyleColor();

            ImGui.spacing();

            // =================================================================
            // CELESTIAL OBJECTS SECTION
            // =================================================================
            ImGui.pushStyleColor(imgui.flag.ImGuiCol.Header, 0.9f, 0.7f, 0.2f, 0.8f);
            if (ImGui.collapsingHeader("☀️ Celestial Objects")) {
                ImGui.indent(10.0f);

                if (ImGui.checkbox("Show Sun, Moon & Stars", showCelestialObjects)) {
                    stateManager.enableCelestialObjects(showCelestialObjects.get());
                    System.out.println(">>> Celestial toggled: " + showCelestialObjects.get());
                }

                if (showCelestialObjects.get()) {
                    ImGui.spacing();
                    ImGui.bulletText("☀️ Sun with glow effect");
                    ImGui.bulletText("🌙 Moon with phase shading");
                    ImGui.bulletText("⭐ 1500 background stars");
                }

                ImGui.unindent(10.0f);
            }
            ImGui.popStyleColor();

            ImGui.spacing();

            // =================================================================
            // SATELLITE / AEROSPACE POLLUTION SECTION
            // =================================================================
            ImGui.pushStyleColor(imgui.flag.ImGuiCol.Header, 0.3f, 0.6f, 0.9f, 0.8f);
            if (ImGui.collapsingHeader("🛰️ Aerospace Pollution")) {
                ImGui.indent(10.0f);

                if (ImGui.checkbox("Show Satellites & Debris", showSatellites)) {
                    stateManager.enableSatellitePollution(showSatellites.get());
                    System.out.println(">>> Satellites toggled: " + showSatellites.get());
                }

                if (showSatellites.get()) {
                    ImGui.spacing();
                    ImGui.text("Satellite Scale:");
                    ImGui.sameLine();
                    ImGui.sliderFloat("##satscale", satelliteScale.getData(), 0.5f, 2.0f, "%.1f");

                    ImGui.spacing();
                    ImGui.bulletText("🛰️ 120 active satellites");
                    ImGui.bulletText("💥 300 debris objects");
                    ImGui.bulletText("📈 Count grows with year");
                }

                ImGui.unindent(10.0f);
            }
            ImGui.popStyleColor();

            ImGui.spacing();
            ImGui.separator();

            // =================================================================
            // TIME CONTROL
            // =================================================================
            ImGui.textColored(0.4f, 0.8f, 1.0f, 1.0f, "Time Selection");
            ImGui.spacing();

            ImGui.text("Year: " + selectedYear.get());
            if (ImGui.sliderInt("##yearslider", selectedYear.getData(), minYear, maxYear)) {
                stateManager.setSelectedYear(selectedYear.get());
                System.out.println("Year changed to: " + selectedYear.get());
            }

            ImGui.spacing();
            ImGui.separator();

            // =================================================================
            // CAMERA CONTROLS INFO
            // =================================================================
            ImGui.textColored(0.4f, 0.8f, 1.0f, 1.0f, "Camera Controls");
            ImGui.spacing();

            ImGui.bulletText("Left Drag: Rotate");
            ImGui.bulletText("Right Drag: Pan");
            ImGui.bulletText("Scroll: Zoom");
            ImGui.bulletText("Arrows: Rotate");
            ImGui.bulletText("W/S: Zoom   |  A/D: Strafe");
            ImGui.bulletText("Q/E: Roll   |  R: Reset");

            ImGui.spacing();

            if (ImGui.button("Reset Camera", 280, 35)) {
                System.out.println("Camera reset requested");
            }

            ImGui.spacing();
            ImGui.separator();

            // =================================================================
            // PANEL OPACITY
            // =================================================================
            ImGui.text("Panel Opacity:");
            ImGui.sameLine();
            float[] alphaArray = { panelAlpha };
            if (ImGui.sliderFloat("##alpha", alphaArray, 0.3f, 1.0f, "%.1f")) {
                panelAlpha = alphaArray[0];
            }
        }
        ImGui.end(); // ✅ Always end the window
    }

    // === GETTERS ===

    public float getHeatMapIntensity() {
        return heatMapIntensity.get();
    }

    public float getCloudOpacity() {
        return cloudOpacity.get();
    }

    public float getSatelliteScale() {
        return satelliteScale.get();
    }

    public int getSelectedYear() {
        return selectedYear.get();
    }

    public boolean isHeatMapEnabled() {
        return stateManager.isTemperatureVisualizationEnabled();
    }

    public boolean areCloudsEnabled() {
        return showClouds.get();
    }

    public boolean areCelestialObjectsEnabled() {
        return showCelestialObjects.get();
    }

    public boolean areSatellitesEnabled() {
        return showSatellites.get();
    }
}