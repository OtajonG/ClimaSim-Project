package com.climasim.ui.panels;

import com.climasim.data.models.PolarIceData;
import com.climasim.core.ClimateModel;
import com.climasim.core.ClimatePrediction;
import com.climasim.ml.ClimateForecastEngine;
import com.climasim.narration.NarrationController;
import com.climasim.state.StateManager;
import com.climasim.ui.UIManager;
import com.climasim.ui.UILayoutManager;

import imgui.ImGui;
import imgui.flag.ImGuiWindowFlags;
import imgui.type.ImBoolean;

/**
 * ImGui-based Polar Ice Panel (NOT Swing!)
 * Works with your existing ImGui UI system
 */
public class PolarIcePanel {
    
    private PolarIceData iceData;
    private StateManager stateManager;
    private NarrationController narrator;
    private ClimatePrediction forecastPrediction;
    private final ImBoolean isOpen = new ImBoolean(true);
    private int selectedYear = 2025;
    private boolean showUncertainty = true;
    private boolean showScenarios = false;
    private boolean showModelDetails = false;
    private int frameCount = 0;
    private boolean activeNorthPole = true; // track which pole is shown

    private java.util.function.Consumer<Integer> yearChangeListener;
    
    public PolarIcePanel(PolarIceData iceData, StateManager stateManager, NarrationController narrator) {
        this.stateManager = stateManager;
        this.iceData = iceData;
        this.narrator = narrator;
        loadPredictions();
    }
    
    public int getSelectedYear() {
        return selectedYear;
    }
    
    public void setYearChangeListener(java.util.function.Consumer<Integer> listener) {
        this.yearChangeListener = listener;
    }
    public void setActivePole(boolean isNorth) {
        this.activeNorthPole = isNorth;
    }
    
    public void update(double dt) {
        // Not used in ImGui version
    }
    
    /**
     * Render the ImGui panel
     */
    public void render() {
        UILayoutManager.Rect bounds = UIManager.getInstance().getUILayoutManager().get().rightContent;
        UIManager.applyPanelBounds(bounds);
        ImGui.setNextWindowCollapsed(false, imgui.flag.ImGuiCond.Always);
        // Sync year from StateManager so polar ice panel matches timeline
        int syncYear = stateManager.getSelectedYear();
        if (syncYear != selectedYear) {
            selectedYear = syncYear;
        }
        if (ImGui.begin("Polar Ice Analysis and Forecasts", isOpen,
                        ImGuiWindowFlags.None)) {
            ImGui.textColored(0.4f, 0.9f, 1.0f, 1.0f,
                "Year: " + selectedYear + " (controlled by Timeline)");
            ImGui.separator();
            
            // Create a scrollable region
            ImGui.beginChild("content", 0, -ImGui.getFrameHeightWithSpacing() - 10, 
                            false, ImGuiWindowFlags.AlwaysVerticalScrollbar);
                            
            
            renderYearControl();
            ImGui.separator();
            
            renderVisualizationOptions();
            ImGui.separator();

            renderNarratorControls();
            ImGui.separator();

            renderMLPredictions();
            ImGui.separator();
            
            renderInstructions();
            ImGui.separator();
            
            renderActionButtons();
            
            ImGui.endChild(); // End scrollable region
        }
        ImGui.end();
        
        // Only hide if user explicitly clicked the X button (isOpen goes false)
        // Guard: don't hide on first frame — ImGui needs one frame to stabilize
        if (!isOpen.get() && frameCount > 2) {
            isOpen.set(true); // reset so it can reopen next time
            UIManager.getInstance().hidePanel("polarIce");
        }
        frameCount++;
        
        if (showModelDetails) {
            renderModelDetailsPopup();
        }
    }
    public void resetPanel() {
        isOpen.set(true);
        frameCount = 0;
    }
    
    private void renderYearControl() {
        ImGui.text(" Year Selection");
        
        int[] yearArray = new int[]{selectedYear};
        ImGui.setNextItemWidth(ImGui.getContentRegionAvailX());
        
        if (ImGui.sliderInt("##year", yearArray, 1979, 2100, "Year: %d")) {
            selectedYear = yearArray[0];
            if (yearChangeListener != null) {
                yearChangeListener.accept(selectedYear);
            }
        }
        
        ImGui.text("Quick Select:");
        if (ImGui.button("1979")) { setYear(1979); }
        ImGui.sameLine();
        if (ImGui.button("2000")) { setYear(2000); }
        ImGui.sameLine();
        if (ImGui.button("2025")) { setYear(2025); }
        ImGui.sameLine();
        if (ImGui.button("2050")) { setYear(2050); }
        ImGui.sameLine();
        if (ImGui.button("2100")) { setYear(2100); }
    }
    
    private void renderVisualizationOptions() {
        ImGui.text(" Visualization Options");
        
        // FIXED: Use primitive boolean with direct assignment
        if (ImGui.checkbox("Show Uncertainty Bands (95% CI)", showUncertainty)) {
            showUncertainty = !showUncertainty;
        }
        
        if (ImGui.checkbox("Compare Scenarios", showScenarios)) {
            showScenarios = !showScenarios;
        }
        
        if (showScenarios) {
            ImGui.indent();
            ImGui.textColored(0.3f, 0.8f, 0.3f, 1.0f, "* Optimistic (Strong Climate Action)");
            ImGui.textColored(0.9f, 0.1f, 0.3f, 1.0f, "* Baseline (Current Trends)");
            ImGui.textColored(1.0f, 0.6f, 0.0f, 1.0f, "* Pessimistic (High Emissions)");
            ImGui.unindent();
        }
    }
    
    private void renderMLPredictions() {
        forecastPrediction = ClimateModel.getInstance().getCurrentPrediction();
        if (forecastPrediction == null || forecastPrediction.getForecast() == null) return;
        ClimateForecastEngine.Indicator iceIndicator = activeNorthPole
            ? ClimateForecastEngine.Indicator.POLAR_ICE
            : ClimateForecastEngine.Indicator.POLAR_ICE_SOUTH;
        ClimateForecastEngine.Estimate estimate = forecastPrediction.getForecast().estimate(iceIndicator);
        if (estimate == null) return;
        ImGui.text("In-process climate forecast");
        ImGui.separator();
        ImGui.text("Pathway: " + forecastPrediction.getForecast().scenario().displayName());
        ImGui.text(String.format("September %s ice extent in %d: %.2f million km2",
            activeNorthPole ? "Arctic" : "Antarctic", selectedYear, estimate.value()));
        if (showUncertainty) {
            ImGui.text(String.format("95%% interval: [%.2f .. %.2f] million km2", estimate.lowerBound(), estimate.upperBound()));
        }
        ImGui.text("Provenance: " + estimate.provenance().toString().replace('_', ' '));
        ImGui.text(String.format("Validation RMSE %.3f; MAE %.3f", estimate.rmse(), estimate.mae()));
        if (ImGui.button("Model Details", ImGui.getContentRegionAvailX(), 30)) showModelDetails = true;
    }
    private void renderModelBar(String name, double contribution) {
        float percentage = (float)(contribution * 100.0);
        
        // For very small contributions, show scientific notation or "<0.01%"
        String percentageText;
        if (contribution < 0.0001) {
            percentageText = "<0.01%";
        } else {
            percentageText = String.format("%.2f%%", percentage);
        }
        
        ImGui.text(name + ":");
        ImGui.sameLine(120);
        
        // Use a very small progress bar for tiny contributions
        float barWidth = (float)contribution * 300; // Scale to max 300px
        if (barWidth < 1) barWidth = 1; // At least show 1px
        
        // Draw custom progress bar for tiny values
        ImGui.pushStyleColor(imgui.flag.ImGuiCol.PlotHistogram, 0.3f, 0.5f, 0.8f, 1.0f);
        ImGui.progressBar((float)contribution, ImGui.getContentRegionAvailX(), 20, percentageText);
        ImGui.popStyleColor();
    }
    
    private void renderInstructions() {
        ImGui.text(" How to Use");
        ImGui.textWrapped("* Use the year slider to change time period");
        ImGui.textWrapped("* View 3D ice visualization in the main window");
        ImGui.textWrapped("Red line shows forecast values for future years");
        ImGui.textWrapped("Pink band shows the 95% confidence interval");
        ImGui.textWrapped("* Press N for North Pole, M for South Pole");
    }
    
    private void renderActionButtons() {
        float buttonWidth = UILayoutManager.buttonWidth(ImGui.getContentRegionAvailX(), 2,
            ImGui.getStyle().getItemSpacingX());
        if (ImGui.button("Refresh Forecasts", buttonWidth, 35)) {
            loadPredictions();
        }
        
        ImGui.sameLine();
        
        if (ImGui.button("Close Panel", buttonWidth, 35)) {
            UIManager.getInstance().hidePanel("polarIce");
        }
    }
    
    private void renderModelDetailsPopup() {
        UILayoutManager.Rect bounds = UIManager.getInstance().getUILayoutManager().get().rightContent;
        UIManager.applyPanelBounds(new UILayoutManager.Rect(bounds.x + 8.0f, bounds.y + 8.0f,
            Math.max(220.0f, bounds.width - 16.0f), Math.min(300.0f, bounds.height - 16.0f)));
        if (ImGui.begin("Forecast Model Details", ImGuiWindowFlags.NoResize)) {
            ClimateForecastEngine engine = ClimateModel.getInstance().forecastEngine();
            ClimateForecastEngine.ValidationMetrics ice = engine.metrics(ClimateForecastEngine.Indicator.POLAR_ICE);
            ClimateForecastEngine.ValidationMetrics temperature = engine.metrics(ClimateForecastEngine.Indicator.TEMPERATURE);
            ClimateForecastEngine.ValidationMetrics co2 = engine.metrics(ClimateForecastEngine.Indicator.CO2);
            ImGui.text("Smile Ridge regression with chronological holdout validation");
            ImGui.text(String.format("Polar ice RMSE %.3f / MAE %.3f", ice.rmse(), ice.mae()));
            ImGui.text(String.format("Temperature RMSE %.3f / MAE %.3f", temperature.rmse(), temperature.mae()));
            ImGui.text(String.format("CO2 RMSE %.3f / MAE %.3f", co2.rmse(), co2.mae()));
            ImGui.text("SSP input files are bundled formula-generated scenario paths.");
            ImGui.spacing();
            if (ImGui.button("Close", ImGui.getContentRegionAvailX(), 30)) showModelDetails = false;
        }
        ImGui.end();
    }
    private void setYear(int year) {
        selectedYear = year;
        if (yearChangeListener != null) {
            yearChangeListener.accept(selectedYear);
        }
    }
    // Add this method to PolarIcePanel.java
    private void renderNarratorControls() {
        ImGui.textColored(0.4f, 0.8f, 1.0f, 1.0f, " AI Narrator");
        
        if (narrator != null) {
            boolean narEnabled = narrator.isEnabled();
            if (ImGui.checkbox("Voice Narration", narEnabled)) {
                narrator.setEnabled(!narEnabled);
            }
            
            ImGui.sameLine();
            String poleKey = activeNorthPole ? "north" : "south";
            boolean playingThisNarration = narrator.isPlayingIssue(poleKey, selectedYear);
            if (ImGui.button(playingThisNarration ? "Stop Narration" : "Narrate")) {
                if (playingThisNarration) narrator.stopNarration();
                else narrator.onPolarIceActivated(activeNorthPole, selectedYear);
            }
        }
    }

    
    private void loadPredictions() {
        ClimateModel.getInstance().update(stateManager.getSelectedYear());
        forecastPrediction = ClimateModel.getInstance().getCurrentPrediction();
    }
}
