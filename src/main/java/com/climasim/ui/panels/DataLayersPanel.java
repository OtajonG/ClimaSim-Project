package com.climasim.ui.panels;

import com.climasim.globe.Globe;
import com.climasim.state.StateManager;
import com.climasim.visualization.ClimateParticleVisualizer;
import com.climasim.visualization.ClimateParticleVisualizer.DataParticle;

import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiCond;
import imgui.flag.ImGuiWindowFlags;
import imgui.type.ImInt;


/**
 * DATA LAYERS CONTROL PANEL - FIXED VERSION
 * Now fully visible with correct positioning
 */
public class DataLayersPanel {
    
    private ClimateParticleVisualizer visualizer;
    private Globe globe;
    private ImInt selectedYear = new ImInt(2024);
    private boolean autoPlay = false;
    private float autoPlayTimer = 0.0f;
    private static final float AUTO_PLAY_SPEED = 0.5f;
    private boolean showHelp = false;
    
    public DataLayersPanel(ClimateParticleVisualizer visualizer, Globe globe) {
        this.visualizer = visualizer;
        this.globe = globe;
        this.selectedYear = new ImInt(2024);
        this.autoPlay = false;
        this.showHelp = false;
        
        // ✅ ADD THIS LINE HERE
        StateManager.getInstance().addYearChangeListener(this::onYearChanged);
    }
    private void onYearChanged(int newYear) {
        // ✅ Add null check
        if (visualizer != null) {
            selectedYear.set(newYear);
            visualizer.updateForYear(newYear);
            System.out.println("📊 DataLayersPanel year updated to: " + newYear);
        } else {
            System.out.println("⚠️ DataLayersPanel: visualizer is null, cannot update year");
        }
    }
    
    public void render(float deltaTime) {
        if (visualizer == null) return;
        if (autoPlay) {
            autoPlayTimer += deltaTime;
            if (autoPlayTimer >= AUTO_PLAY_SPEED) {
                autoPlayTimer = 0.0f;
                selectedYear.set(selectedYear.get() + 1);
                if (selectedYear.get() > 2024) {
                    selectedYear.set(1980);
                }
                visualizer.updateForYear(selectedYear.get());
            }
        }
        
        renderControlPanel();
        renderParticleInfo();
        
        if (showHelp) {
            renderHelpPanel();
        }
    }
    
    private void renderControlPanel() {
        // ✅ FIXED: Center position and full opacity
        ImGui.setNextWindowPos(10, 10, ImGuiCond.FirstUseEver);
        ImGui.setNextWindowSize(380, 520);
        ImGui.setNextWindowBgAlpha(0.92f);
        
        // ✅ FIXED: Removed NoMove/NoResize so you can drag it
        if (ImGui.begin("📊 Climate Data Visualization")) {
            
            ImGui.pushStyleColor(ImGuiCol.Text, 0.4f, 0.8f, 1.0f, 1.0f);
            ImGui.text("🕐 Timeline (1980-2024)");
            ImGui.popStyleColor();
            ImGui.separator();
            
            if (ImGui.sliderInt("##year", selectedYear.getData(), 1980, 2024)) {
                visualizer.updateForYear(selectedYear.get());
            }
            
            ImGui.text("Year: " + selectedYear.get());
            ImGui.spacing();
            
            if (ImGui.button(autoPlay ? "⏸️ Pause" : "▶️ Play", 80, 30)) {
                autoPlay = !autoPlay;
            }
            
            ImGui.sameLine();
            if (ImGui.button("⏮️ 1980", 80, 30)) {
                selectedYear.set(1980);
                autoPlay = false;
                visualizer.updateForYear(1980);
            }
            
            ImGui.sameLine();
            if (ImGui.button("⏭️ 2024", 80, 30)) {
                selectedYear.set(2024);
                autoPlay = false;
                visualizer.updateForYear(2024);
            }
            
            ImGui.sameLine();
            if (ImGui.button("❓", 40, 30)) {
                showHelp = !showHelp;
            }
            
            ImGui.spacing();
            ImGui.separator();
            ImGui.spacing();
            
            ImGui.pushStyleColor(ImGuiCol.Text, 1.0f, 0.8f, 0.4f, 1.0f);
            ImGui.text("🌍 Earth Rotation");
            ImGui.popStyleColor();
            ImGui.separator();
            
            boolean anyLayerActive = visualizer.isAnyLayerActive();
            
            if (anyLayerActive) {
                ImGui.textColored(0.4f, 1.0f, 0.4f, 1.0f, "✓ Earth rotation PAUSED");
                ImGui.textDisabled("  Drag to rotate manually");
            } else {
                ImGui.textColored(1.0f, 1.0f, 0.4f, 1.0f, "↻ Earth auto-rotating");
            }
            
            ImGui.spacing();
            ImGui.separator();
            ImGui.spacing();
            
            ImGui.pushStyleColor(ImGuiCol.Text, 0.4f, 1.0f, 0.8f, 1.0f);
            ImGui.text("🎨 Data Layers");
            ImGui.popStyleColor();
            ImGui.separator();
            
            boolean tempEnabled = visualizer.isShowingTemperature();
            if (ImGui.checkbox("🌡️  Temperature", tempEnabled)) {
                visualizer.setShowTemperature(!tempEnabled);
                visualizer.updateForYear(selectedYear.get());
            }
            
            ImGui.spacing();
            
            boolean forestEnabled = visualizer.isShowingForest();
            if (ImGui.checkbox("🌳 Forest", forestEnabled)) {
                visualizer.setShowForest(!forestEnabled);
                visualizer.updateForYear(selectedYear.get());
            }
            
            ImGui.spacing();
            
            boolean seaEnabled = visualizer.isShowingSeaLevel();
            if (ImGui.checkbox("🌊 Sea Level", seaEnabled)) {
                visualizer.setShowSeaLevel(!seaEnabled);
                visualizer.updateForYear(selectedYear.get());
            }
            
            ImGui.spacing();
            
            boolean disasterEnabled = visualizer.isShowingDisasters();
            if (ImGui.checkbox("⛈️  Weather", disasterEnabled)) {
                visualizer.setShowDisasters(!disasterEnabled);
                visualizer.updateForYear(selectedYear.get());
            }
            
            ImGui.spacing();
            
            boolean co2Enabled = visualizer.isShowingCO2();
            if (ImGui.checkbox("🌫️  CO2", co2Enabled)) {
                visualizer.setShowCO2(!co2Enabled);
                visualizer.updateForYear(selectedYear.get());
            }
            
            ImGui.spacing();
            ImGui.separator();
            ImGui.spacing();
            
            ImGui.text("📈 Status:");
            ImGui.text(String.format("  Active: %d / 5", getActiveLayerCount()));
            ImGui.text(String.format("  Particles: %d", visualizer.getActiveParticles().size()));
            
            if (anyLayerActive) {
                ImGui.spacing();
                ImGui.pushStyleColor(ImGuiCol.Text, 0.4f, 1.0f, 0.4f, 1.0f);
                ImGui.text("💡 Click dots for info!");
                ImGui.popStyleColor();
            }
            
        }
        ImGui.end();
    }
    
    private void renderParticleInfo() {
        DataParticle hovered = visualizer.getHoveredParticle();
        DataParticle selected = visualizer.getSelectedParticle();
        // Only show selected — don't show hover info unless explicitly clicked
        DataParticle display = selected;

        if (display == null) return;
        
        float windowWidth = ImGui.getMainViewport().getWorkSizeX();
        float windowHeight = ImGui.getMainViewport().getWorkSizeY();
        
        ImGui.setNextWindowPos(windowWidth - 420, windowHeight - 250);
        ImGui.setNextWindowSize(410, 240);
        
        int flags = ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove;
        if (selected == null) {
            flags |= ImGuiWindowFlags.NoTitleBar;
        }
        
        String title = (selected != null) ? "📍 Selected Data Point" : "💡 Hover Info";
        
        if (ImGui.begin(title, flags)) {
            
            ImGui.pushStyleColor(ImGuiCol.Text, 1.0f, 0.8f, 0.4f, 1.0f);
            ImGui.text("📍 " + display.location);
            ImGui.popStyleColor();
            
            ImGui.textDisabled(String.format("Coordinates: %.2f°%s, %.2f°%s", 
                Math.abs(display.lat), display.lat >= 0 ? "N" : "S",
                Math.abs(display.lon), display.lon >= 0 ? "E" : "W"));
            
            ImGui.separator();
            
            ImGui.text("Data Type: " + display.dataType);
            
            ImGui.pushStyleColor(ImGuiCol.Text, 0.4f, 1.0f, 0.4f, 1.0f);
            ImGui.text("Value: " + display.value);
            ImGui.popStyleColor();
            
            ImGui.spacing();
            ImGui.textWrapped(display.description);
            ImGui.spacing();
            ImGui.separator();
            
            if (selected != null) {
                if (ImGui.button("✖️ Close", 100, 30)) {
                    visualizer.clearSelection();
                }
            } else {
                ImGui.textDisabled("Click to pin");
            }
        }
        ImGui.end();
    }
    
    private void renderHelpPanel() {
        float centerX = ImGui.getMainViewport().getWorkSizeX() / 2 - 250;
        float centerY = ImGui.getMainViewport().getWorkSizeY() / 2 - 200;
        
        ImGui.setNextWindowPos(centerX, centerY);
        ImGui.setNextWindowSize(500, 400);
        
        if (ImGui.begin("❓ How to Use")) {
            
            ImGui.pushStyleColor(ImGuiCol.Text, 0.4f, 0.8f, 1.0f, 1.0f);
            ImGui.text("🎮 Controls");
            ImGui.popStyleColor();
            ImGui.separator();
            
            ImGui.bulletText("Slider: Change year");
            ImGui.bulletText("Play: Animate timeline");
            ImGui.bulletText("Drag: Rotate Earth");
            ImGui.bulletText("Click dots: See details");
            
            ImGui.spacing();
            ImGui.separator();
            ImGui.spacing();
            
            ImGui.pushStyleColor(ImGuiCol.Text, 0.4f, 1.0f, 0.8f, 1.0f);
            ImGui.text("🎨 Data Layers");
            ImGui.popStyleColor();
            ImGui.separator();
            
            ImGui.bulletText("🌡️  Temperature anomalies");
            ImGui.bulletText("🌳 Forest coverage");
            ImGui.bulletText("🌊 Sea level rise");
            ImGui.bulletText("⛈️  Extreme weather");
            ImGui.bulletText("🌫️  CO2 emissions");
            
            ImGui.spacing();
            ImGui.separator();
            ImGui.spacing();
            
            if (ImGui.button("✓ Got it!", 200, 40)) {
                showHelp = false;
            }
        }
        ImGui.end();
    }
    
    private int getActiveLayerCount() {
        int count = 0;
        if (visualizer.isShowingTemperature()) count++;
        if (visualizer.isShowingForest()) count++;
        if (visualizer.isShowingSeaLevel()) count++;
        if (visualizer.isShowingDisasters()) count++;
        if (visualizer.isShowingCO2()) count++;
        return count;
    }
    
    public int getSelectedYear() {
        return selectedYear.get();
    }
    
    public boolean shouldPauseEarthRotation() {
        return visualizer.isAnyLayerActive();
    }
}