package com.climasim.ui.panels;

import java.util.HashMap;
import java.util.Map;

import com.climasim.data.models.PolarIceData;
import com.climasim.ml.AdvancedMLClient;
import com.climasim.ml.MaximumPrediction;
import com.climasim.ml.ScenarioPrediction;
import com.climasim.narration.NarrationController;
import com.climasim.state.StateManager;
import com.climasim.ui.UIManager;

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
    private AdvancedMLClient mlClient;
    
    private MaximumPrediction maxPrediction;
    private Map<String, ScenarioPrediction> scenarioPredictions;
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
        this.mlClient = new AdvancedMLClient();
        this.scenarioPredictions = new HashMap<>();
        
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
        // Force position to left side, away from Visualization Controls
        ImGui.setNextWindowPos(20, 60, imgui.flag.ImGuiCond.Always);
        ImGui.setNextWindowSize(520, 650, imgui.flag.ImGuiCond.Always);
        ImGui.setNextWindowBgAlpha(0.95f);
        ImGui.setNextWindowCollapsed(false, imgui.flag.ImGuiCond.Always);
        
        // Add constraints to prevent window from being resized too small
        ImGui.setNextWindowSizeConstraints(400, 400, 800, 800);
        // Sync year from StateManager so polar ice panel matches timeline
        int syncYear = stateManager.getSelectedYear();
        if (syncYear != selectedYear) {
            selectedYear = syncYear;
        }
        // Show current year from timeline
        ImGui.textColored(0.4f, 0.9f, 1.0f, 1.0f,
            "Year: " + selectedYear + " (controlled by Timeline)");
        ImGui.separator();
        
        if (ImGui.begin(" Polar Ice Analysis & ML Predictions", isOpen, 
                        ImGuiWindowFlags.None)) {
            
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
        ImGui.setNextItemWidth(450);
        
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
            ImGui.textColored(0.3f, 0.8f, 0.3f, 1.0f, "● Optimistic (Strong Climate Action)");
            ImGui.textColored(0.9f, 0.1f, 0.3f, 1.0f, "● Baseline (Current Trends)");
            ImGui.textColored(1.0f, 0.6f, 0.0f, 1.0f, "● Pessimistic (High Emissions)");
            ImGui.unindent();
        }
    }
    
    private void renderMLPredictions() {
        if (maxPrediction == null) return;
        ImGui.text(" ML Ensemble Status");
        ImGui.separator();
        
        if (maxPrediction != null) {
            ImGui.textColored(0.3f, 0.8f, 0.3f, 1.0f, " ML Predictions Loaded");
            
            ImGui.text("Active Models: " + maxPrediction.model_contributions.getActiveModelCount());
            ImGui.text("Top Model: " + maxPrediction.model_contributions.getTopModel());
            
            // ✅ SHOW PREDICTION FOR CURRENT YEAR
            if (maxPrediction.years != null && maxPrediction.predictions.mean != null) {
                // Find prediction for selected year
                double predictionForYear = Double.NaN;
                double lowerBound = Double.NaN;
                double upperBound = Double.NaN;
                
                for (int i = 0; i < maxPrediction.years.length; i++) {
                    if (maxPrediction.years[i] == selectedYear) {
                        predictionForYear = maxPrediction.predictions.mean[i];
                        lowerBound = maxPrediction.predictions.lower_95[i];
                        upperBound = maxPrediction.predictions.upper_95[i];
                        break;
                    }
                }
                
                if (!Double.isNaN(predictionForYear)) {
                    ImGui.spacing();
                    ImGui.textColored(1.0f, 0.8f, 0.3f, 1.0f, 
                        String.format(" PREDICTION FOR %d:", selectedYear));
                    ImGui.text(String.format("   Mean: %.2f M km²", predictionForYear));
                    
                    if (showUncertainty) {
                        ImGui.text(String.format("   95%% CI: [%.2f - %.2f] M km²", 
                            lowerBound, upperBound));
                    }
                    
                    // Compare with historical baseline
                    double baseline1979 = 7.05; // North pole baseline
                    double change = predictionForYear - baseline1979;
                    double percentChange = (change / baseline1979) * 100;
                    
                    ImGui.text(String.format("   Change since 1979: %+.2f M km² (%+.1f%%)", 
                        change, percentChange));
                }
            }
            
            // In renderMLPredictions(), after getting weights:
            ImGui.text("Model Contributions:");

            // Show as percentages with proper formatting
            renderModelBar("Transformer", maxPrediction.model_contributions.transformer);
            renderModelBar("LSTM", maxPrediction.model_contributions.lstm);
            renderModelBar("GRU", maxPrediction.model_contributions.gru);
            renderModelBar("XGBoost", maxPrediction.model_contributions.xgboost);
            renderModelBar("Physics NN", maxPrediction.model_contributions.pinn);

            // Add explanation
            ImGui.textColored(0.7f, 0.7f, 0.7f, 1.0f, 
                "XGBoost dominates because it performs best on this data");
            ImGui.spacing();
            // For display purposes only - normalize so best model shows as 100%
            double maxWeight = Math.max(
                maxPrediction.model_contributions.transformer,
                Math.max(maxPrediction.model_contributions.lstm,
                Math.max(maxPrediction.model_contributions.gru,
                Math.max(maxPrediction.model_contributions.xgboost,
                        maxPrediction.model_contributions.pinn)))
            );

            if (maxWeight > 0) {
                ImGui.text("Normalized weights (for visualization):");
                renderModelBar("Transformer", maxPrediction.model_contributions.transformer / maxWeight);
                renderModelBar("LSTM", maxPrediction.model_contributions.lstm / maxWeight);
                renderModelBar("GRU", maxPrediction.model_contributions.gru / maxWeight);
                renderModelBar("XGBoost", maxPrediction.model_contributions.xgboost / maxWeight);
                renderModelBar("Physics NN", maxPrediction.model_contributions.pinn / maxWeight);
            }
            
            // Tipping point warning (keep this, it's year-independent)
            if (maxPrediction.tipping_points != null && 
                maxPrediction.tipping_points.ice_free_summer != null) {
                ImGui.textColored(1.0f, 0.3f, 0.0f, 1.0f, 
                    " Ice-Free Summer: ~" + maxPrediction.tipping_points.ice_free_summer);
                
                // Show how close we are based on selected year
                int tippingYear = maxPrediction.tipping_points.ice_free_summer;
                if (selectedYear >= tippingYear) {
                    ImGui.textColored(1.0f, 0.0f, 0.0f, 1.0f, 
                        "    YOU ARE PAST THE TIPPING POINT!");
                } else {
                    int yearsLeft = tippingYear - selectedYear;
                    ImGui.text(String.format("   %d years until tipping point", yearsLeft));
                }
            }
            
            if (ImGui.button(" Model Details", 200, 30)) {
                showModelDetails = true;
            }
            
        } 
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
        ImGui.progressBar((float)contribution, 300, 20, percentageText);
        ImGui.popStyleColor();
    }
    
    private void renderInstructions() {
        ImGui.text(" How to Use");
        ImGui.textWrapped("• Use the year slider to change time period");
        ImGui.textWrapped("• View 3D ice visualization in the main window");
        ImGui.textWrapped("• Red line shows ML predictions for future years");
        ImGui.textWrapped("• Pink band shows 95% confidence interval");
        ImGui.textWrapped("• Press N for North Pole, M for South Pole");
    }
    
    private void renderActionButtons() {
        if (ImGui.button("🔄 Refresh ML Predictions", 220, 35)) {
            loadPredictions();
        }
        
        ImGui.sameLine();
        
        if (ImGui.button(" Close Panel", 150, 35)) {
            UIManager.getInstance().hidePanel("polarIce");
        }
    }
    
    private void renderModelDetailsPopup() {
        ImGui.setNextWindowPos(
            ImGui.getMainViewport().getWorkSizeX() * 0.5f - 300,
            ImGui.getMainViewport().getWorkSizeY() * 0.5f - 250
        );
        ImGui.setNextWindowSize(600, 500);
        
        if (ImGui.begin(" ML Model Details", ImGuiWindowFlags.NoResize)) {
            
            if (maxPrediction != null) {
                ImGui.text("MAXIMUM ENSEMBLE MODEL");
                ImGui.separator();
                
                ImGui.text("Model Contributions:");
                ImGui.spacing();
                
                ImGui.bulletText(String.format("Transformer: %.1f%%", 
                    maxPrediction.model_contributions.transformer * 100));
                ImGui.bulletText(String.format("LSTM: %.1f%%", 
                    maxPrediction.model_contributions.lstm * 100));
                ImGui.bulletText(String.format("GRU: %.1f%%", 
                    maxPrediction.model_contributions.gru * 100));
                ImGui.bulletText(String.format("XGBoost: %.1f%%", 
                    maxPrediction.model_contributions.xgboost * 100));
                ImGui.bulletText(String.format("Physics-Informed NN: %.1f%%", 
                    maxPrediction.model_contributions.pinn * 100));
                
                ImGui.spacing();
                ImGui.separator();
                
                if (maxPrediction.years != null && maxPrediction.predictions.mean != null) {
                    ImGui.text("Prediction Years: " + maxPrediction.years.length);
                    ImGui.text("Year Range: " + maxPrediction.years[0] + " - " + 
                              maxPrediction.years[maxPrediction.years.length - 1]);
                }
                
                ImGui.spacing();
                ImGui.separator();
                
                if (maxPrediction.tipping_points != null) {
                    ImGui.text("Tipping Point Analysis:");
                    if (maxPrediction.tipping_points.ice_free_summer != null) {
                        ImGui.textColored(1.0f, 0.3f, 0.0f, 1.0f,
                            " Ice-Free Summer: ~" + maxPrediction.tipping_points.ice_free_summer);
                    }
                }
            }
            
            ImGui.spacing();
            if (ImGui.button("Close", 200, 30)) {
                showModelDetails = false;
            }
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
            if (ImGui.button("Speak Now")) {
                narrator.onPolarIceActivated(activeNorthPole, selectedYear);
            }
            
            if (narrator.isPlaying()) {
                ImGui.sameLine();
                ImGui.textColored(0.3f, 1.0f, 0.3f, 1.0f, " Speaking...");
            }
        }
    }

    
    private void loadPredictions() {
        new Thread(() -> {
            try {
                if (iceData == null) return; // ← not initialized yet
                if (!mlClient.isServerRunning()) return; // ← silent, no spam
                
                double[] ice = iceData.getHistoricalExtent();
                double[] temp = new double[ice.length];
                double[] co2 = new double[ice.length];
                
                for (int i = 0; i < ice.length; i++) {
                    temp[i] = 14.0 + i * 0.02;
                    co2[i] = 340.0 + i * 2.0;
                }
                
                maxPrediction = mlClient.getMaximumPrediction(ice, temp, co2, 75);
                scenarioPredictions.put("optimistic", 
                    mlClient.getScenarioPrediction("optimistic", 75));
                scenarioPredictions.put("pessimistic", 
                    mlClient.getScenarioPrediction("pessimistic", 75));
                
                System.out.println(" ML predictions loaded successfully");
                
            } catch (Exception e) {
                System.err.println(" Error loading ML predictions: " + e.getMessage());
                e.printStackTrace();
            }
        }).start();
    }
}