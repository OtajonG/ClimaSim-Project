package com.climasim.ui.panels;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.climasim.data.DataManager;
import com.climasim.data.models.ClimateIssue;
import com.climasim.data.models.Solution;
import com.climasim.data.models.SolutionType;
import com.climasim.state.AppState;
import com.climasim.state.StateManager;

import imgui.ImGui;
import imgui.flag.ImGuiWindowFlags;

/**
 * Displays potential solutions for the currently selected climate issue.
 */
public class SolutionsPanel {

    public SolutionsPanel() {
    }

    public void render(float deltaTime) {
        StateManager stateManager = StateManager.getInstance();
        DataManager dataManager = DataManager.getInstance();
        ClimateIssue selectedIssue = stateManager.getSelectedIssue();

        if (selectedIssue == null) {
            renderNoIssueSelected();
            return;
        }

        ImGui.setNextWindowPos(
                ImGui.getMainViewport().getWorkPosX() + (ImGui.getMainViewport().getWorkSizeX() * 0.5f),
                ImGui.getMainViewport().getWorkPosY() + (ImGui.getMainViewport().getWorkSizeY() * 0.5f),
                imgui.flag.ImGuiCond.Always,
                0.5f, 0.5f);
        ImGui.setNextWindowSize(700, 500);

        if (ImGui.begin("Solutions for: " + selectedIssue.getTitle(),
                ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoResize)) {

            ImGui.textWrapped(
                    "The following solutions can help mitigate the effects of " + selectedIssue.getTitle() + ".");
            ImGui.separator();

            List<Solution> solutions = dataManager.getSolutionsForIssue(selectedIssue.getTitle());

            if (solutions == null || solutions.isEmpty()) {
                // If no specific solutions, show all solutions from Drawdown data
                ImGui.textWrapped("Showing all available climate solutions from Project Drawdown:");
                ImGui.separator();
                solutions = new ArrayList<>(dataManager.getAllSolutions());
            }

            if (solutions != null && !solutions.isEmpty()) {
                Map<SolutionType, List<Solution>> groupedSolutions = solutions.stream()
                        .collect(Collectors.groupingBy(Solution::getType));

                for (SolutionType type : groupedSolutions.keySet()) {
                    ImGui.spacing();
                    ImGui.textColored(0.4f, 0.8f, 1.0f, 1.0f, "--- " + type.getDisplayName() + " ---");
                    ImGui.spacing();

                    for (Solution solution : groupedSolutions.get(type)) {
                        String headerText = solution.getName();
                        renderSectorBenchmarks();
                        // Add GHG reduction info if available
                        if (solution.getGhgReductionLow() > 0) {
                            headerText += String.format(" (%.1f-%.1f Gt CO₂/yr)", 
                                solution.getGhgReductionLow(), solution.getGhgReductionHigh());
                        }
                        
                        if (ImGui.collapsingHeader(headerText)) {
                            ImGui.textWrapped(solution.getDescription());
                            ImGui.spacing();

                            // Display real solution details from Drawdown data
                            if (solution.getGhgReductionLow() > 0) {
                                ImGui.text(String.format("GHG Reduction: %.1f-%.1f Gt CO₂-eq/year", 
                                    solution.getGhgReductionLow(), solution.getGhgReductionHigh()));
                            }
                            
                            if (solution.getCostPerTon() != 0) {
                                String costColor = solution.getCostPerTon() < 0 ? "🟢" : "🟡";
                                ImGui.text(String.format("%s Cost: $%.2f per t CO₂-eq", 
                                    costColor, solution.getCostPerTon()));
                            }
                            
                            ImGui.text("Effectiveness: " + solution.getEffectivenessDescription());
                            ImGui.text("Cost: " + solution.getFormattedCost());
                            ImGui.text("Timeframe: " + solution.getTimeframeDescription());
                            
                            if (solution.getSpeedOfAction() != null && !solution.getSpeedOfAction().isEmpty()) {
                                ImGui.text("Speed: " + solution.getSpeedOfAction());
                            }
                            
                            if (solution.getSector() != null && !solution.getSector().isEmpty()) {
                                ImGui.text("Sector: " + solution.getSector());
                            }
                            
                            if (solution.getMode() != null && !solution.getMode().isEmpty()) {
                                ImGui.text("Mode: " + solution.getMode());
                            }

                            if (solution.isRequiresDonation()) {
                                ImGui.text("Donation Goal: " + solution.getFormattedDonationGoal());
                            }

                            ImGui.spacing();
                            ImGui.text("What you can do:");
                            for (String action : solution.getActionItems()) {
                                ImGui.bulletText(action);
                            }

                            if (solution.isRequiresDonation()) {
                                ImGui.spacing();
                                if (ImGui.button("Donate to Support##" + solution.getName())) {
                                    stateManager.setSelectedSolution(solution);
                                    stateManager.setState(AppState.DONATION_VIEW);
                                }
                            }
                        }
                    }
                }
            } else {
                ImGui.textWrapped("No solutions data available. Please check data files.");
            }

            ImGui.separator();
            ImGui.spacing();

            if (ImGui.button("← Back to Issue Details")) {
                stateManager.setState(AppState.ISSUE_DEEP_DIVE);
            }
            ImGui.sameLine();
            if (ImGui.button("💰 Support Climate Action →")) {
                stateManager.setState(AppState.DONATION_VIEW);
            }
        }
        ImGui.end();
    }

    private void renderNoIssueSelected() {
        ImGui.setNextWindowPos(
                ImGui.getMainViewport().getWorkPosX() + (ImGui.getMainViewport().getWorkSizeX() * 0.5f),
                ImGui.getMainViewport().getWorkPosY() + (ImGui.getMainViewport().getWorkSizeY() * 0.5f),
                imgui.flag.ImGuiCond.Always,
                0.5f, 0.5f);
        ImGui.setNextWindowSize(400, 200);

        if (ImGui.begin("No Issue Selected", ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoResize)) {
            ImGui.text("No climate issue has been selected.");
            ImGui.separator();
            ImGui.textWrapped("Please select a climate issue from the main view to see available solutions.");

            ImGui.spacing();
            if (ImGui.button("← Return to Main View", 200, 30)) {
                StateManager.getInstance().setState(AppState.MAIN_VIEW);
            }
        }
        ImGui.end();
    }
    private void renderSectorBenchmarks() {
        com.climasim.data.DataManager dm = com.climasim.data.DataManager.getInstance();

        ImGui.textColored(0.4f, 0.9f, 1.0f, 1.0f, "SECTOR BENCHMARKS — Paris 1.5C Targets");
        ImGui.separator();
        ImGui.textDisabled("Source: Climate Action Tracker");
        ImGui.spacing();

        String[][] sectors = {
            {"Electricity", "Emissions intensity of electricity generation", "g CO2 / kWh"},
            {"Electricity", "Share of renewables in electricity generation", "%"},
            {"Electricity", "Share of wind and solar in electricity generation", "%"},
            {"Transport",   "EV market share", "% of LDVs sold / year"},
            {"Buildings",   "Buildings emissions intensity (per floor area, residential)", "kg CO2 / m2"},
            {"Industry",    "Cement emissions intensity", "kg CO2 / t product"},
        };

        for (String[] s : sectors) {
            String sector    = s[0];
            String indicator = s[1];
            String unit      = s[2];

            Double benchmark = dm.getSectorBenchmark(sector, indicator);
            if (benchmark == null) continue;

            // Get a sample current value (use global average of available countries)
            double sum = 0; int count = 0;
            for (com.climasim.data.models.SectorData d : dm.getSectorHistoricalData()) {
                if (d.sector.equals(sector) && d.indicator.contains(indicator.substring(0, 10))
                        && d.variable.equals("historic") && d.year >= 2018) {
                    sum += d.value; count++;
                }
            }
            double current = count > 0 ? sum / count : Double.NaN;

            ImGui.text(sector + " — " + indicator);

            if (!Double.isNaN(current)) {
                // Progress toward target (lower is better for emissions, higher for renewables)
                boolean lowerIsBetter = indicator.contains("emission") || indicator.contains("coal");
                float progress;
                if (lowerIsBetter) {
                    progress = (float) Math.min(1.0, benchmark / Math.max(current, 0.001));
                } else {
                    progress = (float) Math.min(1.0, current / Math.max(benchmark, 0.001));
                }

                // Color: green = on track, red = far off
                ImGui.pushStyleColor(imgui.flag.ImGuiCol.PlotHistogram,
                    1.0f - progress, progress * 0.8f, 0.1f, 1.0f);
                ImGui.progressBar(progress, 460, 16,
                    String.format("Current: %.1f %s | Target: %.1f %s",
                        current, unit, benchmark, unit));
                ImGui.popStyleColor();
            } else {
                ImGui.text(String.format("  1.5C target: %.1f %s", benchmark, unit));
            }
            ImGui.spacing();
        }
        ImGui.separator();
        ImGui.spacing();
    }
}