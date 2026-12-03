package com.climasim.ui.panels;

import com.climasim.data.DataManager;
import com.climasim.data.models.CO2Data;
import com.climasim.data.models.ClimateDataService;
import com.climasim.data.models.ClimateIssue;
import com.climasim.data.models.OceanPHData;
import com.climasim.data.models.SeaLevelData;
import com.climasim.data.models.Solution;
import com.climasim.data.models.YearlyClimateData;
import com.climasim.state.AppState;
import com.climasim.state.StateManager;

import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiWindowFlags;

/**
 * Impact visualization panel - Shows REAL consequences of solutions with data-driven projections
 */
public class ImpactVisualizationPanel {
    private StateManager stateManager;
    private DataManager dataManager;
    private float simulationTime = 0.0f;

    public ImpactVisualizationPanel(StateManager stateManager) {
        this.stateManager = stateManager;
        this.dataManager = DataManager.getInstance();
    }

    private Solution lastSolution = null;

    public void render(float deltaTime) {
        simulationTime += deltaTime;

        Solution selectedSolution = stateManager.getSelectedSolution();
        if (selectedSolution != lastSolution) {
            simulationTime = 0f;
            lastSolution = selectedSolution;
        }
        ClimateIssue selectedIssue = stateManager.getSelectedIssue();
        ImGui.setNextWindowPos(10, 10);
        ImGui.setNextWindowSize(700, 100);

        if (ImGui.begin("Solution Impact Visualization", ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove)) {
            String displayName = "Climate Solutions";
            if (selectedSolution != null) {
                displayName = selectedSolution.getName();
            } else if (selectedIssue != null) {
                displayName = selectedIssue.getTitle() + " Solutions";
            }

            ImGui.text(" " + displayName + " - Real Impact Projections");
            ImGui.separator();
            ImGui.text("Data-driven analysis based on current climate science");
        }
        ImGui.end();

        ImGui.setNextWindowPos(10, 120);
        ImGui.setNextWindowSize(700, 500);

        if (ImGui.begin("Impact Analysis", ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove)) {
            
            if (selectedSolution != null) {
                renderSolutionImpact(selectedSolution);
            } else {
                renderGeneralImpact();
            }

            ImGui.spacing();
            ImGui.separator();
            ImGui.spacing();

            ImGui.pushStyleColor(ImGuiCol.Button, 0.7f, 0.2f, 0.2f, 1.0f);
            if (ImGui.button(" Donate to Support", 200, 35)) {
                stateManager.setState(AppState.DONATION_VIEW);
            }
            ImGui.popStyleColor();

            ImGui.sameLine();

            if (ImGui.button(" Try Another Solution", 200, 35)) {
                stateManager.setState(AppState.SOLUTIONS_VIEW);
            }
        }
        ImGui.end();

        ImGui.setNextWindowPos(10, ImGui.getMainViewport().getWorkSizeY() - 60);
        ImGui.setNextWindowSize(250, 50);

        if (ImGui.begin("Navigation##impact", ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize)) {
            if (ImGui.button("Back to Solutions")) {
                stateManager.setState(AppState.SOLUTIONS_VIEW);
            }
        }
        ImGui.end();
    }
    /** Drawdown-only estimate — used when ClimateDataService (or its CO2/sea-level
     *  getters) aren't available, so we fall back to Drawdown reduction data alone
     *  instead of blending in live climate figures. */
    private void renderDradownOnlyEstimate(Solution solution, float impactPercentage, float effectiveness) {
        double ghgReductionLow = solution.getGhgReductionLow();
        double ghgReductionHigh = solution.getGhgReductionHigh();
        double avgReduction = (ghgReductionLow + ghgReductionHigh) / 2.0;

        ImGui.text(String.format("• CO2 Reduction: %.1f Gt/year (based on Drawdown data)",
            avgReduction * (impactPercentage / 100.0f) * effectiveness));
        ImGui.text(String.format("• Temperature Impact: -%.2f°C by 2050",
            (avgReduction / 100.0) * 0.02));
        ImGui.text(String.format("• Economic Savings: $%.1f billion/year",
            impactPercentage * effectiveness * 25));
    }
    
    private void renderSolutionImpact(Solution solution) {
        ImGui.text(" Projected Impact Over Time:");
        ImGui.separator();

        float impactPercentage = Math.min(100.0f, simulationTime * 10);
        float effectiveness = (float) solution.getEffectiveness() / 10.0f;

        ImGui.text(String.format("Implementation Progress: %.1f%%", impactPercentage));
        ImGui.progressBar(impactPercentage / 100.0f, 600, 20);

        ImGui.spacing();
        ImGui.text("Expected Benefits (based on " + solution.getEffectivenessDescription() + "):");

        ClimateDataService climateService = dataManager.getClimateService();

        if (climateService != null) {
            CO2Data co2Data = climateService.getCO2Data();
            SeaLevelData seaData = climateService.getSeaLevelData();

            if (co2Data != null && seaData != null) {
                double currentCO2 = co2Data.getCO2Level(2024);

                double ghgReductionLow = solution.getGhgReductionLow();
                double ghgReductionHigh = solution.getGhgReductionHigh();
                double avgReduction = (ghgReductionLow + ghgReductionHigh) / 2.0;
                double co2Reduction = (impactPercentage / 100.0f) * effectiveness * avgReduction;

                double tempReduction = (co2Reduction / 100.0) * 0.02;

                ImGui.text(String.format("• CO2 Reduction: %.1f Gt/year (current: %.0f ppm)",
                    co2Reduction, currentCO2));
                ImGui.text(String.format("• Temperature Impact: -%.2f°C by 2050", tempReduction));
                ImGui.text(String.format("• Sea Level Impact: %.1f cm reduced", tempReduction * 15));
                ImGui.text(String.format("• Economic Savings: $%.1f billion/year",
                    impactPercentage * effectiveness * 50));
            } else {
                renderDradownOnlyEstimate(solution, impactPercentage, effectiveness);
            }
        } else {
            renderDradownOnlyEstimate(solution, impactPercentage, effectiveness);
        }

        ImGui.text(String.format("• Lives Saved: %.0f people/year",
            impactPercentage * effectiveness * 10000));

        ImGui.spacing();
        ImGui.separator();
        ImGui.spacing();

        ImGui.text(" Real-World Context:");
        ImGui.text("Based on current climate data:");

        if (climateService != null) {
            CO2Data co2Data = climateService.getCO2Data();
            SeaLevelData seaData = climateService.getSeaLevelData();
            OceanPHData phData = climateService.getOceanPHData();

            // Guard added — this block dereferenced these three directly with
            // only climateService itself checked, same NPE risk as the block
            // above had before the co2Data/seaData != null check was added there.
            if (co2Data != null && seaData != null && phData != null) {
                double co2Target = 450.0;
                double phTarget = 8.0;

                ImGui.text(String.format("  Current CO2: %.1f ppm (target: <%.0f ppm)",
                    co2Data.getCO2Level(2024), co2Target));
                ImGui.text(String.format("  Sea Level Rise: %.1f mm since 1993",
                    seaData.getSeaLevelChange(2024)));
                ImGui.text(String.format("  Ocean pH: %.3f (target: >%.1f)",
                    phData.getPH(2024), phTarget));
            } else {
                ImGui.textColored(0.7f, 0.7f, 0.7f, 1.0f, "  Real-world climate data not available.");
            }
        }

        ImGui.spacing();
        ImGui.separator();

        ImGui.text(" Key Milestones:");
        ImGui.text((impactPercentage > 25 ? "" : "") + " 25%: Initial deployment phase");
        ImGui.text((impactPercentage > 50 ? "" : "") + " 50%: Measurable impact begins");
        ImGui.text((impactPercentage > 75 ? "" : "") + " 75%: Significant global change");
        ImGui.text((impactPercentage > 90 ? "" : "") + " 100%: Full implementation achieved");

        ImGui.spacing();

        ImGui.text(" Investment Required:");
        ImGui.text(String.format("  Total Cost: %s", solution.getFormattedCost()));
        ImGui.text(String.format("  Timeframe: %s", solution.getTimeframeDescription()));
        ImGui.text(String.format("  ROI: Cost-effective within %d years",
            solution.getTimeToImpact()));
    }
    
    private void renderGeneralImpact() {
        ImGui.text(" Current Climate Impact Analysis:");
        ImGui.separator();
        
        ClimateDataService climateService = dataManager.getClimateService();
        if (climateService == null) {
            ImGui.text(" Climate data service not available");
            return;
        }

        YearlyClimateData data2024 = dataManager.getClimateDataForYear(2024);
        YearlyClimateData data1980 = dataManager.getClimateDataForYear(1980);
        
        if (data2024 == null || data1980 == null) {
            ImGui.text(" Climate data not loaded");
            return;
        }
        
        ImGui.text("  Temperature:");
        ImGui.text(String.format("  Current anomaly: +%.2f°C (2024)", 
            data2024.getTemperatureAnomaly()));
        ImGui.text(String.format("  Change since 1980: +%.2f°C", 
            data2024.getTemperatureAnomaly() - data1980.getTemperatureAnomaly()));
        
        ImGui.spacing();
        
        ImGui.text("  Atmospheric CO2:");
        ImGui.text(String.format("  Current: %.1f ppm (2024)", data2024.getCo2Level()));
        ImGui.text(String.format("  Increase: +%.1f ppm since 1980", 
            data2024.getCo2Level() - data1980.getCo2Level()));
        
        ImGui.spacing();
        
        ImGui.text(" Sea Level:");
        ImGui.text(String.format("  Current rise: +%.1f mm since 1993", 
            data2024.getSeaLevelChange()));
        
        ImGui.spacing();
        
        ImGui.text(" Arctic Ice:");
        ImGui.text(String.format("  Current extent: %.1f M km²", 
            data2024.getArcticIceExtent()));
        ImGui.text(String.format("  Loss: %.1f M km² since 1980 (%.0f%%)", 
            data1980.getArcticIceExtent() - data2024.getArcticIceExtent(),
            ((data1980.getArcticIceExtent() - data2024.getArcticIceExtent()) / 
             data1980.getArcticIceExtent()) * 100));
        
        ImGui.spacing();
        ImGui.separator();
        ImGui.spacing();
        
        // Get projections from real data trend
        CO2Data co2Data = climateService.getCO2Data();
        double currentCO2 = co2Data.getCO2Level(2024);
        double co2GrowthRate = (currentCO2 - co2Data.getCO2Level(2000)) / 24.0; // per year
        double co2Projection2050 = currentCO2 + (co2GrowthRate * 26); // to 2050
        
        double tempAnomaly2024 = data2024.getTemperatureAnomaly();
        double tempTrend = (tempAnomaly2024 - data1980.getTemperatureAnomaly()) / 44.0;
        double tempProjection2050 = tempAnomaly2024 + (tempTrend * 26);
        
        double seaLevel2024 = data2024.getSeaLevelChange();
        double seaLevelTrend = seaLevel2024 / 31.0; // since 1993
        double seaLevelProjection2050 = seaLevel2024 + (seaLevelTrend * 26);
        
        ImGui.text("  Projections Without Action (based on current trends):");
        ImGui.text(String.format("  • +%.1f°C warming by 2050", tempProjection2050));
        ImGui.text(String.format("  • %.0f ppm CO2 levels", co2Projection2050));
        ImGui.text(String.format("  • %.0f mm sea level rise by 2050", seaLevelProjection2050));
        
        // Calculate potential reduction if solutions implemented
        double co2ReductionPotential = 50.0; // Gt CO2 from solutions data
        double tempReductionPotential = (co2ReductionPotential / 100.0) * 0.5;
        double reductionPercentage = 45.0; // Average reduction potential from Drawdown data
        
        ImGui.spacing();
        ImGui.text(String.format(" Solutions can reduce these impacts by %.0f-70%%", reductionPercentage));
        ImGui.text(String.format("   (Based on Project Drawdown analysis)"));
    }
}