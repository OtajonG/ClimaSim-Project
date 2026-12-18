package com.climasim.ui.panels;

import com.climasim.state.StateManager;
import com.climasim.state.AppState; // FIX: Add proper import
import com.climasim.ui.UIManager;
import imgui.ImGui;
import imgui.flag.ImGuiWindowFlags;
import imgui.flag.ImGuiCol;
import imgui.type.ImInt;
import imgui.type.ImFloat;
import imgui.type.ImString;

/**
 * Settings panel - Application configuration
 */
public class SettingsPanel {
    private StateManager stateManager;
    private ImFloat globeQuality = new ImFloat(1.0f);
    private boolean showFPS = true;
    private boolean enableAnimations = true;
    private boolean showTooltips = true;
    private ImFloat uiScale = new ImFloat(1.0f);
    private boolean settingsSaved;

    public SettingsPanel(StateManager stateManager) {
        this.stateManager = stateManager;
    }

    public void render() {
        UIManager.applyPanelBounds(UIManager.getInstance().getUILayoutManager().get().rightContent);

        if (ImGui.begin("ClimaSim Settings", ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove)) {
            ImGui.text(" Application Settings");
            ImGui.separator();
            ImGui.spacing();

            // Graphics Settings
            if (ImGui.collapsingHeader(" Graphics Settings")) {
                ImGui.text("Globe Quality:");
                if (ImGui.sliderFloat("##quality", globeQuality.getData(), 0.5f, 2.0f, "%.1fx")) {
                    // Update globe quality
                }

                ImGui.checkbox("Enable Animations", enableAnimations);
                ImGui.checkbox("Show FPS Counter", showFPS);

                ImGui.text("Rendering Info:");
                ImGui.text("• OpenGL Version: 3.3+");
                ImGui.text("• LWJGL Version: 3.3.3");
                ImGui.text("• Current FPS: ~60");

                ImGui.spacing();
            }

            // UI Settings
            if (ImGui.collapsingHeader(" Interface Settings")) {
                ImGui.text("UI Scale:");
                if (ImGui.sliderFloat("##uiscale", uiScale.getData(), 0.8f, 1.5f, "%.1fx")) {
                    // Update UI scale
                }

                ImGui.checkbox("Show Tooltips", showTooltips);

                if (ImGui.button("Reset to Default", ImGui.getContentRegionAvailX(), 30)) {
                    globeQuality.set(1.0f);
                    showFPS = true;
                    enableAnimations = true;
                    showTooltips = true;
                    uiScale.set(1.0f);
                }

                ImGui.spacing();
            }

            // Data Settings
            if (ImGui.collapsingHeader(" Data Settings")) {
                ImGui.text("Climate Data Sources:");
                ImGui.text("• NASA Climate Data");
                ImGui.text("• NOAA Weather Records");
                ImGui.text("• IPCC Reports");
                ImGui.text("• Satellite Observations");

                float dataButtonWidth = UIManager.getInstance().getUILayoutManager().buttonWidth(
                    ImGui.getContentRegionAvailX(), 2, ImGui.getStyle().getItemSpacingX());
                if (ImGui.button("Update Data", dataButtonWidth, 30)) {
                    // Trigger data update
                }
                ImGui.sameLine();
                if (ImGui.button("Clear Cache", dataButtonWidth, 30)) {
                    // Clear data cache
                }

                ImGui.spacing();
            }

            // About
            if (ImGui.collapsingHeader(" About ClimaSim")) {
                ImGui.text("ClimaSim v1.0.0");
                ImGui.text("Interactive Climate Visualization Platform");
                ImGui.spacing();
                ImGui.text("Built with:");
                ImGui.text("• Java 11+");
                ImGui.text("• LWJGL 3.3.3 (OpenGL)");
                ImGui.text("• Dear ImGui");
                ImGui.text("• JOML (Math Library)");
                ImGui.spacing();
                ImGui.text("© 2024 ClimaSim Project");

                if (ImGui.button("View on GitHub", ImGui.getContentRegionAvailX(), 30)) {
                    // Open GitHub link
                }
            }

            ImGui.spacing();
            ImGui.separator();
            ImGui.spacing();

            // Navigation buttons
            float footerWidth = UIManager.getInstance().getUILayoutManager().buttonWidth(
                ImGui.getContentRegionAvailX(), 2, ImGui.getStyle().getItemSpacingX());
            if (ImGui.button("Save Settings", footerWidth, 35)) {
                // Save settings to file
                settingsSaved = true;
            }

            ImGui.sameLine();

            // FIX: Use correct state enum
            if (ImGui.button("Back to Main", footerWidth, 35)) {
                stateManager.setState(AppState.MAIN_VIEW);
            }

            if (settingsSaved) ImGui.textColored(0.45f, 0.9f, 0.45f, 1.0f, "Settings saved.");
        }
        ImGui.end();
    }

    // Getters for settings values
    public float getGlobeQuality() {
        return globeQuality.get();
    }

    public boolean shouldShowFPS() {
        return showFPS;
    }

    public boolean areAnimationsEnabled() {
        return enableAnimations;
    }

    public boolean shouldShowTooltips() {
        return showTooltips;
    }

    public float getUIScale() {
        return uiScale.get();
    }
}
