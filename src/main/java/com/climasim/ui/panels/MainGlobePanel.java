package com.climasim.ui.panels;

import com.climasim.state.AppState;
import com.climasim.state.StateManager;

import imgui.ImGui;
import imgui.flag.ImGuiWindowFlags;
import imgui.type.ImInt;
import com.climasim.ui.UIManager;
import com.climasim.ui.UILayoutManager;
import com.climasim.ui.ClimateIssueOption;
import com.climasim.globe.Globe;
/**
 * Main globe panel with year input
 */
public class MainGlobePanel {
    private StateManager stateManager;
    private ImInt selectedYear = new ImInt(2024);

    public MainGlobePanel(StateManager stateManager) {
        this.stateManager = stateManager;
        this.selectedYear.set(stateManager.getSelectedYear());
    }

    public void render() {
        UILayoutManager.Rect bounds = UIManager.getInstance().getUILayoutManager().get().leftPrimary;
        UIManager.applyPanelBounds(bounds);
        if (ImGui.begin("Climate Globe Controls", ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
                | ImGuiWindowFlags.NoCollapse)) {
            ImGui.text("Interactive Climate Globe");
            ImGui.separator();

            renderGlobeViewControls();

            // Year selection
            ImGui.text("Select Year (1980-2050):");
            if (ImGui.sliderInt("##year", selectedYear.getData(), 1980, 2050)) {
                stateManager.setSelectedYear(selectedYear.get());
            }

            ImGui.spacing();

            float buttonWidth = ImGui.getContentRegionAvailX();
            if (ImGui.button("Show Climate Issues", buttonWidth, 30)) {
                stateManager.setSelectedYear(selectedYear.get());
                UIManager.getInstance().openClimateIssuePicker();
            }

            // Timeline simulation button - Fixed method call
            if (ImGui.button("Timeline & Forecast", buttonWidth, 30)) {
                UIManager.getInstance().navigateToTimeline();
            }
            if (ImGui.collapsingHeader("Controls")) {
                ImGui.textWrapped("Left mouse + drag: orbit. Mouse wheel: zoom. R: reset view.");
            }
        }
        ImGui.end();

    }

    private boolean renderModeButton(String label, boolean active, float width) {
        if (active) ImGui.pushStyleColor(imgui.flag.ImGuiCol.Button, 0.08f, 0.48f, 0.58f, 1.0f);
        else ImGui.pushStyleColor(imgui.flag.ImGuiCol.Button, 0.12f, 0.20f, 0.31f, 1.0f);
        ImGui.pushStyleColor(imgui.flag.ImGuiCol.ButtonHovered, 0.18f, 0.62f, 0.72f, 1.0f);
        boolean clicked = ImGui.button(label, width, 30.0f);
        ImGui.popStyleColor(2);
        return clicked;
    }

    /** Shared compact strip rendered above active climate issue cards. */
    public void renderGlobeViewControls() {
        Globe globe = UIManager.getInstance().getGlobe();
        ImGui.text("Globe View");
        float modeWidth = UILayoutManager.buttonWidth(ImGui.getContentRegionAvailX(), 2,
            ImGui.getStyle().getItemSpacingX());
        boolean scientific = globe != null && globe.isScientificView();
        if (renderModeButton("Realistic View", !scientific, modeWidth) && globe != null)
            globe.setScientificView(false);
        ImGui.sameLine();
        if (renderModeButton("Scientific View", scientific, modeWidth) && globe != null)
            globe.setScientificView(true);

        ImGui.spacing();
        boolean nightOn = globe != null && globe.isNightSideEnabled();
        String nightLabel = nightOn ? "Night Side: ON" : "Night Side: OFF (Full Day)";
        if (ImGui.button(nightLabel, ImGui.getContentRegionAvailX(), 28.0f) && globe != null)
            globe.setNightSideEnabled(!nightOn);

        ImGui.spacing();
        ImGui.text("Climate Issue Layer");
        String selectedIssue = UIManager.getInstance().getActiveClimateIssueLabel();
        if (ImGui.beginCombo("##issueCardPicker", selectedIssue)) {
            for (ClimateIssueOption option : ClimateIssueOption.all()) {
                boolean active = option.label().equals(selectedIssue);
                if (ImGui.selectable(option.label(), active))
                    UIManager.getInstance().activateClimateIssue(
                        option.panelName(), option.particleLayer(), null);
            }
            ImGui.endCombo();
        }
        ImGui.separator();
    }
    
}
