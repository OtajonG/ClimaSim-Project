package com.climasim.ui.panels;

import com.climasim.ml.MaximumPrediction;
import imgui.ImGui;
import imgui.flag.ImGuiWindowFlags;
import imgui.type.ImBoolean;

public class ModelExplanationImGui {
    
    private MaximumPrediction prediction;
    private boolean showWindow = false;
    
    public void setPrediction(MaximumPrediction prediction) {
        this.prediction = prediction;
    }
    
    public void show() {
        this.showWindow = true;
    }
    
    public void render() {
        if (!showWindow || prediction == null) return;
        
        ImGui.setNextWindowSize(600, 500, imgui.flag.ImGuiCond.Once);
        ImGui.setNextWindowPos(
            ImGui.getMainViewport().getWorkSizeX() * 0.5f - 300,
            ImGui.getMainViewport().getWorkSizeY() * 0.5f - 250,
            imgui.flag.ImGuiCond.Once
        );
        
        ImBoolean isOpen = new ImBoolean(true);
        
        if (ImGui.begin("🤖 Model Explanation", isOpen, ImGuiWindowFlags.None)) {
            
            // Title
            ImGui.textColored(0.3f, 0.8f, 1.0f, 1.0f, "MODEL CONTRIBUTIONS");
            ImGui.separator();
            
            // Model contributions as progress bars
            renderModelBar("Transformer", prediction.model_contributions.transformer, 
                          new float[]{1.0f, 0.4f, 0.5f, 1.0f});
            renderModelBar("LSTM", prediction.model_contributions.lstm, 
                          new float[]{0.2f, 0.6f, 0.9f, 1.0f});
            renderModelBar("GRU", prediction.model_contributions.gru, 
                          new float[]{1.0f, 0.8f, 0.3f, 1.0f});
            renderModelBar("XGBoost", prediction.model_contributions.xgboost, 
                          new float[]{0.3f, 0.8f, 0.8f, 1.0f});
            renderModelBar("Physics NN", prediction.model_contributions.pinn, 
                          new float[]{0.6f, 0.4f, 1.0f, 1.0f});
            
            ImGui.spacing();
            ImGui.separator();
            ImGui.spacing();
            
            // Feature Importance
            ImGui.textColored(0.3f, 0.8f, 1.0f, 1.0f, "FEATURE IMPORTANCE");
            ImGui.separator();
            
            String[] features = {
                "Ice Extent History",
                "Temperature Trend", 
                "CO2 Concentration",
                "Sea Level Rise",
                "Disaster Frequency",
                "Deforestation Rate"
            };
            double[] importance = {0.35, 0.25, 0.20, 0.10, 0.06, 0.04};
            
            for (int i = 0; i < features.length; i++) {
                ImGui.text(features[i] + ":");
                ImGui.sameLine(200);
                ImGui.progressBar((float)importance[i], 300, 20, 
                                 String.format("%.0f%%", importance[i] * 100));
            }
            
            ImGui.spacing();
            ImGui.separator();
            
            // Close button
            if (ImGui.button("Close", 200, 30)) {
                showWindow = false;
            }
        }
        ImGui.end();
        
        if (!isOpen.get()) {
            showWindow = false;
        }
    }
    
    private void renderModelBar(String name, double value, float[] color) {
        float percentage = (float)(value * 100.0);
        ImGui.pushStyleColor(imgui.flag.ImGuiCol.PlotHistogram, color[0], color[1], color[2], color[3]);
        ImGui.text(name + ":");
        ImGui.sameLine(120);
        ImGui.progressBar((float)value, 300, 20, String.format("%.1f%%", percentage));
        ImGui.popStyleColor();
    }
}