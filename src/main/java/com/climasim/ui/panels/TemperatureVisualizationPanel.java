package com.climasim.ui.panels;

import java.util.List;

import org.joml.Matrix4f;

import com.climasim.core.Camera;
import com.climasim.data.DataManager;
import com.climasim.data.models.GlobalHeatmapData;
import com.climasim.data.models.GlobalHeatmapData.RegionHeatPoint;
import com.climasim.globe.Globe;
import com.climasim.ui.UIManager;
import com.climasim.ui.UILayoutManager;
import com.climasim.visualization.HeatMap;

import imgui.ImGui;

public class TemperatureVisualizationPanel {
    
    private HeatMap heatMap;
    private Globe globe;
    private Camera camera;
    private DataManager dataManager;
    
    private int currentYear = 1981;
    private boolean isAnimating = false;
    private float animationSpeed = 1.0f;
    private float timeAccumulator = 0.0f;
    
    private boolean showGlobe = true;
    private boolean showParticles = true;
    private boolean showDataPanel = true;
    private float particleSize = 25.0f;
    
    // Cache for temperature range
    private double minTempChange = 0.0;
    private double maxTempChange = 0.0;
    
    public TemperatureVisualizationPanel(HeatMap heatMap, Globe globe, Camera camera) {
        this.heatMap = heatMap;
        this.globe = globe;
        this.camera = camera;
        this.dataManager = DataManager.getInstance();
        
        System.out.println("Temperature Visualization Panel initialized");
        updateTemperatureRange();
    }
    
    public void update(float deltaTime) {
        if (isAnimating) {
            timeAccumulator += deltaTime * animationSpeed;
            
            if (timeAccumulator >= 1.0f) {
                timeAccumulator = 0.0f;
                currentYear++;
                
                if (currentYear > 2024) {
                    currentYear = 1981;
                }
                
                heatMap.updateForYear(currentYear);
                globe.updateForYear(currentYear);
                updateTemperatureRange();
            }
        }
    }
    
    public void render(float deltaTime) {
        update(deltaTime);
        renderUI();
    }
    
    private void updateTemperatureRange() {
        GlobalHeatmapData heatmapData = dataManager.getHeatmapForYear(currentYear);
        if (heatmapData != null && !heatmapData.getRegions().isEmpty()) {
            minTempChange = Double.MAX_VALUE;
            maxTempChange = -Double.MAX_VALUE;
            
            for (RegionHeatPoint region : heatmapData.getRegions()) {
                double change = region.getTemperatureChange();
                if (change < minTempChange) minTempChange = change;
                if (change > maxTempChange) maxTempChange = change;
            }
        } else {
            minTempChange = -0.5;
            maxTempChange = 3.5;
        }
    }
        
    public void renderUI() {
        try {
            UILayoutManager.Rect dock = UIManager.getInstance().getUILayoutManager().get().rightContent;
            float mainHeight = showDataPanel ? dock.height * 0.62f : dock.height;
            UIManager.applyPanelBounds(new UILayoutManager.Rect(dock.x, dock.y, dock.width, mainHeight));
            ImGui.begin("Temperature Analysis (1981-2024)");
            
            ImGui.text("Global Temperature Change Visualization");
            ImGui.separator();
            
            ImGui.text("Current Year: " + currentYear);
            int[] yearArray = {currentYear};
            if (ImGui.sliderInt("Year", yearArray, 1981, 2024)) {
                currentYear = yearArray[0];
                heatMap.updateForYear(currentYear);
                globe.updateForYear(currentYear);
                updateTemperatureRange();
            }
            
            ImGui.spacing();
            if (ImGui.button(isAnimating ? "Pause" : "Play")) {
                isAnimating = !isAnimating;
            }
            ImGui.sameLine();
            if (ImGui.button("Reset")) {
                currentYear = 1981;
                isAnimating = false;
                heatMap.updateForYear(currentYear);
                globe.updateForYear(currentYear);
                updateTemperatureRange();
            }
            
            float[] speedArray = {animationSpeed};
            if (ImGui.sliderFloat("Speed (years/sec)", speedArray, 0.1f, 10.0f)) {
                animationSpeed = speedArray[0];
            }
            
            ImGui.separator();
            ImGui.text("Display Options:");
            
            boolean globeChecked = showGlobe;
            if (ImGui.checkbox("Show Globe", globeChecked)) {
                showGlobe = !showGlobe;
            }
            
            boolean particlesChecked = showParticles;
            if (ImGui.checkbox("Show Temperature Particles", particlesChecked)) {
                showParticles = !showParticles;
                heatMap.setEnabled(showParticles);
            }
            
            if (showParticles) {
                float[] sizeArray = {particleSize};
                if (ImGui.sliderFloat("Particle Size", sizeArray, 10.0f, 100.0f)) {
                    particleSize = sizeArray[0];
                    heatMap.setParticleSize(particleSize);
                }
            }
            
            boolean dataPanelChecked = showDataPanel;
            if (ImGui.checkbox("Show Data Panel", dataPanelChecked)) {
                showDataPanel = !showDataPanel;
            }
            
            ImGui.separator();
            ImGui.text("Statistics:");
            ImGui.text("Active Regions: " + heatMap.getParticleCount());
            
            //  FIXED: Show actual temperature range from real data
            ImGui.text(String.format("Temperature Change Range: %+.2f°C to %+.2f°C", 
                minTempChange, maxTempChange));
            
            ImGui.end();
            
            if (showDataPanel) {
                float dataY = dock.y + mainHeight + 6.0f;
                renderDataPanel(new UILayoutManager.Rect(dock.x, dataY, dock.width,
                    Math.max(0.0f, dock.bottom() - dataY)));
            }
            
        } catch (Exception e) {
            System.err.println(" ImGui error: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    private void renderDataPanel(UILayoutManager.Rect bounds) {
        try {
            UIManager.applyPanelBounds(bounds);
            ImGui.begin("Temperature Data - " + currentYear);
            
            ImGui.text("Regional Temperature Changes");
            ImGui.text("(from 1981 baseline)");
            ImGui.separator();
            
            GlobalHeatmapData heatmapData = dataManager.getHeatmapForYear(currentYear);
            
            if (heatmapData != null && !heatmapData.getRegions().isEmpty()) {
                List<RegionHeatPoint> regions = heatmapData.getRegions();
                int maxDisplay = Math.min(regions.size(), 20);
                
                for (int i = 0; i < maxDisplay; i++) {
                    RegionHeatPoint region = regions.get(i);
                    String colorHex = heatMap.getTemperatureColorHex(region.getTemperatureChange());
                    float[] rgba = hexToRGBA(colorHex);
                    
                    ImGui.text(region.getName());
                    ImGui.sameLine(200);
                    
                    ImGui.textColored(
                        rgba[0], rgba[1], rgba[2], rgba[3],
                        String.format("%+.2f°C", region.getTemperatureChange())
                    );
                }
                
                if (regions.size() > 20) {
                    ImGui.textColored(0.7f, 0.7f, 0.7f, 1.0f, 
                        "... and " + (regions.size() - 20) + " more regions");
                }
            } else {
                ImGui.text("No data available for " + currentYear);
            }
            
            ImGui.end();
        } catch (Exception e) {
            System.err.println(" Data panel error: " + e.getMessage());
        }
    }
    
    public void render3D(Matrix4f viewMatrix, Matrix4f projectionMatrix, float brightness) {
        render3D(viewMatrix, projectionMatrix, brightness, globe.getModelMatrix());
    }

    public void render3D(Matrix4f viewMatrix, Matrix4f projectionMatrix, float brightness,
                         Matrix4f globeModelSnapshot) {
        if (showGlobe) {
            globe.render(viewMatrix, projectionMatrix, brightness, globeModelSnapshot);
        }
        
        if (showParticles) {
            heatMap.render(viewMatrix, projectionMatrix, globeModelSnapshot);
        }
    }
    
    private String getTemperatureRange() {
        return String.format("%+.2f°C to %+.2f°C", minTempChange, maxTempChange);
    }
    
    private float[] hexToRGBA(String hex) {
        hex = hex.replace("#", "");
        int r = Integer.parseInt(hex.substring(0, 2), 16);
        int g = Integer.parseInt(hex.substring(2, 4), 16);
        int b = Integer.parseInt(hex.substring(4, 6), 16);
        return new float[]{r / 255f, g / 255f, b / 255f, 1.0f};
    }
    
    public boolean isShowGlobe() { return showGlobe; }
    public boolean isShowParticles() { return showParticles; }
    public int getCurrentYear() { return currentYear; }
}
