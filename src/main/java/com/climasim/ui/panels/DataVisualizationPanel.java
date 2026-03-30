package com.climasim.ui.panels;

import com.climasim.state.AppState;
import com.climasim.state.StateManager;
import com.climasim.data.DataManager;
import com.climasim.data.models.*;
import imgui.ImGui;
import imgui.flag.ImGuiWindowFlags;
import imgui.flag.ImGuiCol;

/**
 * Data visualization panel - Shows REAL climate data with charts and graphs
 */
public class DataVisualizationPanel {
    private StateManager stateManager;
    private DataManager dataManager;
    
    private static final int START_YEAR = 1980;
    private static final int END_YEAR = 2024;
    private static final int PROJECTION_YEAR = 2050;

    public DataVisualizationPanel(StateManager stateManager) {
        this.stateManager = stateManager;
        this.dataManager = DataManager.getInstance();
    }

    public void render() {
        ClimateIssue selectedIssue = stateManager.getSelectedIssue();
        if (selectedIssue == null) {
            renderOverview();
            return;
        }

        ImGui.setNextWindowPos(10, 10);
        ImGui.setNextWindowSize(700, 80);

        if (ImGui.begin("Climate Data Analysis", ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove)) {
            ImGui.text("📊 " + selectedIssue.getTitle());
            ImGui.separator();
            ImGui.text("Real climate data from NASA, NOAA, NSIDC, and EM-DAT");
        }
        ImGui.end();

        ImGui.setNextWindowPos(10, 100);
        ImGui.setNextWindowSize(700, 500);

        if (ImGui.begin("Data Visualizations", ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove)) {
            
            String issueTitle = selectedIssue.getTitle().toLowerCase();
            
            if (issueTitle.contains("temperature") || issueTitle.contains("warming")) {
                renderTemperatureData();
            } else if (issueTitle.contains("ocean") || issueTitle.contains("acidif")) {
                renderOceanData();
            } else if (issueTitle.contains("ice") || issueTitle.contains("arctic") || issueTitle.contains("polar")) {
                renderIceData();
            } else if (issueTitle.contains("forest") || issueTitle.contains("deforest")) {
                renderDeforestationData();
            } else if (issueTitle.contains("weather") || issueTitle.contains("disaster")) {
                renderExtremeWeatherData();
            } else {
                renderOverallClimateData();
            }

            ImGui.spacing();
            ImGui.separator();
            ImGui.spacing();

            ImGui.pushStyleColor(ImGuiCol.Button, 0.2f, 0.6f, 0.8f, 1.0f);
            if (ImGui.button("💡 View Solutions", 200, 40)) {
                stateManager.showSolutionsView();
            }
            ImGui.popStyleColor();
            
            ImGui.sameLine();
            
            if (ImGui.button("📥 Export Data", 200, 40)) {
                System.out.println("Export data functionality - to be implemented");
            }
        }
        ImGui.end();

        ImGui.setNextWindowPos(10, ImGui.getMainViewport().getWorkSizeY() - 60);
        ImGui.setNextWindowSize(250, 50);

        if (ImGui.begin("Navigation##data", ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize)) {
            if (ImGui.button("← Back to Analysis")) {
                stateManager.setState(AppState.ISSUE_DEEP_DIVE);
            }
        }
        ImGui.end();
    }
    
    private void renderTemperatureData() {
        ImGui.text("📈 Global Temperature Change (NASA/NOAA Data)");
        ImGui.separator();
        
        ClimateDataService climateService = dataManager.getClimateService();
        if (climateService == null) {
            ImGui.text("⚠️ Climate data service not available");
            return;
        }
        
        ImGui.text("Temperature Anomaly from 1981 Baseline:");
        ImGui.spacing();
        
        int[] keyYears = {1981, 1990, 2000, 2010, 2020, 2024};
        
        for (int year : keyYears) {
            Double anomaly = climateService.getGlobalAnomalyForYear(year);
            if (anomaly != null) {
                float[] color = getTemperatureColor(anomaly.floatValue());
                ImGui.textColored(color[0], color[1], color[2], 1.0f, 
                    String.format("%d: %+.2f°C", year, anomaly));
            } else {
                ImGui.text(year + ": Data not available");
            }
        }
        
        // Get actual warming rate from real data
        Double anomaly1981 = climateService.getGlobalAnomalyForYear(1981);
        Double anomaly2024 = climateService.getGlobalAnomalyForYear(2024);
        
        if (anomaly1981 != null && anomaly2024 != null) {
            double totalWarming = anomaly2024 - anomaly1981;
            double decades = (2024 - 1981) / 10.0;
            double ratePerDecade = totalWarming / decades;
            ImGui.spacing();
            ImGui.text(String.format("📊 Warming Trend: +%.2f°C per decade (real measured rate)", ratePerDecade));
        }
        
        ImGui.spacing();
        ImGui.text("🌡️  Current Rate: Accelerating in recent decades");
    }
    
    private void renderOverallClimateData() {
        ImGui.text("📈 Key Climate Indicators (Real Data)");
        ImGui.separator();
        
        ClimateDataService climateService = dataManager.getClimateService();
        if (climateService == null) return;
        
        // CO2 Data
        ImGui.text("🌫️  CO2 Levels (NOAA Mauna Loa):");
        CO2Data co2Data = climateService.getCO2Data();
        if (co2Data != null) {
            ImGui.text(String.format("  1980: %.1f ppm", co2Data.getCO2Level(1980)));
            ImGui.text(String.format("  2000: %.1f ppm", co2Data.getCO2Level(2000)));
            ImGui.text(String.format("  2024: %.1f ppm", co2Data.getCO2Level(2024)));
            ImGui.text(String.format("  Increase: +%.1f ppm since 1980", 
                co2Data.getCO2Increase(2024, 1980)));
        } else {
            ImGui.text("  CO2 data loading...");
        }
        
        ImGui.spacing();
        
        // Sea Level Data
        ImGui.text("🌊 Sea Level Rise (NASA Satellites):");
        SeaLevelData seaData = climateService.getSeaLevelData();
        if (seaData != null) {
            ImGui.text(String.format("  1993: %.1f mm (baseline)", seaData.getSeaLevelChange(1993)));
            ImGui.text(String.format("  2024: %.1f mm", seaData.getSeaLevelChange(2024)));
            ImGui.text("  (relative to 1993 baseline)");
        } else {
            ImGui.text("  Sea level data loading...");
        }
        
        ImGui.spacing();
        
        // Ocean pH Data
        ImGui.text("🐚 Ocean Acidification (NOAA):");
        OceanPHData phData = climateService.getOceanPHData();
        if (phData != null) {
            ImGui.text(String.format("  1980: pH %.3f", phData.getPH(1980)));
            ImGui.text(String.format("  2024: pH %.3f", phData.getPH(2024)));
            ImGui.text(String.format("  Decline: %.3f (%.2f%%)", 
                phData.getPHDecline(2024, 1980),
                (phData.getPHDecline(2024, 1980) / phData.getPH(1980)) * 100));
        } else {
            ImGui.text("  Ocean pH data loading...");
        }
    }
    
    private void renderOceanData() {
        ImGui.text("🌊 Ocean Acidification Data (NOAA)");
        ImGui.separator();
        
        ClimateDataService climateService = dataManager.getClimateService();
        if (climateService == null) return;
        
        OceanPHData phData = climateService.getOceanPHData();
        if (phData == null) {
            ImGui.text("⚠️ Ocean pH data not available");
            return;
        }
        
        ImGui.text("Surface Ocean pH Levels:");
        ImGui.spacing();
        
        int[] years = {1980, 1990, 2000, 2010, 2020, 2024};
        for (int year : years) {
            double ph = phData.getPH(year);
            double decline = phData.getPHDecline(year, 1980);
            
            float[] color = getPHColor(ph);
            ImGui.textColored(color[0], color[1], color[2], 1.0f,
                String.format("%d: pH %.3f (%.3f decline)", year, ph, decline));
        }
        
        ImGui.spacing();
        ImGui.text("⚠️  Impact Level: " + phData.getThreatLevel(2024));
        ImGui.text(String.format("📉 Rate: %.4f pH per decade", phData.getDeclineRate(2024, 1980)));
    }
    
    private void renderDeforestationData() {
        ImGui.text("🌳 Global Forest Cover (FAO Data)");
        ImGui.separator();
        
        ClimateDataService climateService = dataManager.getClimateService();
        if (climateService == null) return;
        
        DeforestationData forestData = climateService.getDeforestationData();
        if (forestData == null) {
            ImGui.text("⚠️ Deforestation data not available");
            return;
        }
        
        ImGui.text("Forest Area (Million Hectares):");
        ImGui.spacing();
        
        int[] years = {1990, 2000, 2010, 2020, 2025};
        for (int year : years) {
            double area = forestData.getForestArea(year);
            if (area > 0) {
                double loss = forestData.getForestLoss(year, 1990);
                double lossPercent = forestData.getForestLossPercent(year, 1990);
                
                float[] color = getForestColor(lossPercent);
                ImGui.textColored(color[0], color[1], color[2], 1.0f,
                    String.format("%d: %.1f M ha (%.1f M ha lost, %.1f%%)", 
                        year, area, loss, lossPercent));
            } else {
                ImGui.text(year + ": Data not available");
            }
        }
        
        ImGui.spacing();
        double totalLoss = forestData.getForestLoss(2025, 1990);
        double rate = forestData.getDeforestationRate(2015, 2025);
        ImGui.text(String.format("📉 Total Loss since 1990: %.1f million hectares", totalLoss));
        ImGui.text(String.format("⚠️  Rate: %.2f M ha/year", rate));
    }
    
    private void renderExtremeWeatherData() {
        ImGui.text("⚠️  Extreme Weather Events (EM-DAT Database)");
        ImGui.separator();
        
        ClimateDataService climateService = dataManager.getClimateService();
        if (climateService == null) return;
        
        ExtremeWeatherData weatherData = climateService.getExtremeWeatherData();
        if (weatherData == null) {
            ImGui.text("⚠️ Disaster data not available");
            return;
        }
        
        ImGui.text("Natural Disasters Recorded Per Year:");
        ImGui.spacing();
        
        int[] decades = {1980, 1990, 2000, 2010, 2020};
        for (int year : decades) {
            int count = weatherData.getDisasterCount(year);
            double avg = weatherData.getAverageDisasters(year, year + 9);
            
            float[] color = getDisasterColor(count);
            ImGui.textColored(color[0], color[1], color[2], 1.0f,
                String.format("%ds: %d events in %d (avg %.0f/yr)", 
                    year, count, year, avg));
        }
        
        ImGui.spacing();
        ImGui.text(String.format("📈 Trend: %.1f increase per decade", 
            weatherData.getDecadalTrend(2024)));
        ImGui.text(String.format("📊 Total Events: %d since 1900", 
            weatherData.getTotalDisasters()));
    }
    
    private void renderIceData() {
        ImGui.text("🧊 Polar Ice Extent (NSIDC Data)");
        ImGui.separator();
        
        YearlyClimateData data2024 = dataManager.getClimateDataForYear(2024);
        YearlyClimateData data1980 = dataManager.getClimateDataForYear(1980);
        
        if (data2024 != null && data1980 != null) {
            float ice1980 = data1980.getArcticIceExtent();
            float ice2024 = data2024.getArcticIceExtent();
            float loss = ice1980 - ice2024;
            float lossPercent = (loss / ice1980) * 100;
            
            ImGui.text("Arctic September Minimum:");
            ImGui.spacing();
            ImGui.text(String.format("  1980: %.1f M km²", ice1980));
            ImGui.text(String.format("  2024: %.1f M km²", ice2024));
            ImGui.text(String.format("  Loss: %.1f M km² (%.0f%%)", loss, lossPercent));
            
            ImGui.spacing();
            ImGui.text("⚠️  Status: Accelerating decline");
            float ratePerDecade = (lossPercent / 44) * 10;
            ImGui.text(String.format("📉 Rate: -%.1f%% per decade", ratePerDecade));
            ImGui.text("🐻 Impact: Critical for Arctic ecosystems");
        } else {
            ImGui.text("⚠️ Ice data not available");
        }
    }
    
    private void renderOverview() {
        ImGui.setNextWindowPos(10, 10);
        ImGui.setNextWindowSize(700, 600);
        
        if (ImGui.begin("Climate Data Overview", ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove)) {
            ImGui.text("📊 Real Climate Data Dashboard");
            ImGui.separator();
            renderOverallClimateData();
        }
        ImGui.end();
    }
    
    private float[] getTemperatureColor(float anomaly) {
        if (anomaly < 0.5f) return new float[]{0.3f, 0.8f, 1.0f};
        if (anomaly < 1.0f) return new float[]{1.0f, 1.0f, 0.3f};
        if (anomaly < 1.5f) return new float[]{1.0f, 0.6f, 0.0f};
        return new float[]{1.0f, 0.2f, 0.2f};
    }
    
    private float[] getPHColor(double ph) {
        if (ph > 8.05) return new float[]{0.3f, 1.0f, 0.3f};
        if (ph > 8.00) return new float[]{1.0f, 1.0f, 0.3f};
        return new float[]{1.0f, 0.3f, 0.3f};
    }
    
    private float[] getForestColor(double lossPercent) {
        if (lossPercent < 2.0) return new float[]{0.3f, 1.0f, 0.3f};
        if (lossPercent < 4.0) return new float[]{1.0f, 1.0f, 0.3f};
        return new float[]{1.0f, 0.3f, 0.3f};
    }
    
    private float[] getDisasterColor(int count) {
        if (count < 50) return new float[]{0.3f, 1.0f, 0.3f};
        if (count < 100) return new float[]{1.0f, 1.0f, 0.3f};
        return new float[]{1.0f, 0.3f, 0.3f};
    }
}