package com.climasim.ui.panels;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import imgui.ImDrawList;
import imgui.ImVec2;
import java.util.LinkedHashMap;

import com.climasim.data.DataManager;
import com.climasim.data.models.ClimateIssue;
import com.climasim.data.models.ClimateTopic;
import com.climasim.data.models.SectorData;
import com.climasim.data.models.Solution;
import com.climasim.data.models.SolutionType;
import com.climasim.state.AppState;
import com.climasim.state.StateManager;
import com.climasim.ui.UIManager;

import imgui.ImGui;
import imgui.flag.ImGuiCol;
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

        ClimateTopic topic           = stateManager.getSolutionsFilterTopic();
        SolutionType filterType     = stateManager.getSolutionsFilterType();
        String       filterLocation = stateManager.getSolutionsFilterLocation();
        String       countryCode    = stateManager.getSolutionsFilterCountryCode();  
        ClimateIssue selectedIssue  = stateManager.getSelectedIssue();
        boolean      browseAll       = stateManager.isSolutionsBrowseAll();

        if (topic == null && filterType == null && selectedIssue == null && !browseAll) {
            renderNoIssueSelected();
            return;
        }

        String headerTitle = topic != null ? topic.getDisplayName()
            : filterType != null ? filterType.getDisplayName()
            : selectedIssue != null ? selectedIssue.getTitle()
            : "All Climate Solutions";
        UIManager.applyPanelBounds(UIManager.getInstance().getUILayoutManager().get().rightContent);

        if (ImGui.begin("Solutions for: " + headerTitle,
                ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoResize)) {

            if (ImGui.button("[X] Close", ImGui.getContentRegionAvailX(), 26.0f))
                UIManager.getInstance().closeSecondaryPanel();

            if (filterLocation != null) {
                ImGui.textColored(0.4f, 0.8f, 1.0f, 1f, "Location: " + filterLocation);
                ImGui.spacing();
            }

            ImGui.textWrapped("Relevant solutions to address " + headerTitle + ":");
            ImGui.separator();

            // Sector benchmarks describe country emissions, not every climate issue.
            if (topic == ClimateTopic.COUNTRY_EMISSIONS) {
                renderSectorBenchmarks(countryCode);
                ImGui.spacing();
            }
            List<Solution> solutions;
            if (topic != null) {
                solutions = dataManager.getSolutionsForTopic(topic);
                if (solutions.isEmpty()) {
                    ImGui.textWrapped("No dataset solutions are currently mapped to " + topic.getDisplayName() + ".");
                }
            } else if (filterType != null) {
                solutions = dataManager.getSolutionsByType(filterType).stream().limit(8)
                    .collect(Collectors.toList());
            } else if (selectedIssue != null) {
                solutions = dataManager.getSolutionsForIssue(selectedIssue.getTitle());
                if (solutions.isEmpty()) {
                    ImGui.textWrapped("No dataset solutions are currently mapped to " + selectedIssue.getTitle() + ".");
                }
            } else {
                solutions = new ArrayList<>(dataManager.getAllSolutions()); // explicit browse-all view
            }

            if (solutions != null && !solutions.isEmpty() && topic != null) {
                ImGui.text("What-if mitigation simulator (uses the GHG range midpoint):");
                if (ImGui.button("Adopt Top Active Issue Solutions")) {
                    List<String> topNames = solutions.stream()
                        .filter(s -> s.getGhgReductionHigh() > 0)
                        .limit(3).map(Solution::getName).collect(Collectors.toList());
                    stateManager.setActiveMitigationSolutions(topNames);
                }
                ImGui.sameLine();
                if (ImGui.button("Reset Baseline")) stateManager.resetMitigationSolutions();
                com.climasim.core.ClimateModel model = com.climasim.core.ClimateModel.getInstance();
                model.update(stateManager.getSelectedYear());
                ImGui.text(String.format("Active: %.2f Gt CO2e/year; 2050 temperature effect: %+.3f C",
                    model.getAnnualMitigationGt(), model.getTemperatureMitigationDeltaForYear(2050)));
                ImGui.separator();
            }

            if (solutions != null && !solutions.isEmpty()) {
                double maxGhg = solutions.stream().mapToDouble(Solution::getGhgReductionHigh).max().orElse(1.0);
                if (maxGhg <= 0) maxGhg = 1.0;
                double totalGhg = solutions.stream().mapToDouble(Solution::getGhgReductionHigh).sum();

                if (topic != null && totalGhg > 0) {
                    ImGui.textColored(0.55f, 1.0f, 0.6f, 1f, String.format(
                        "Combined potential: up to %.1f Gt CO2-eq/year if fully scaled", totalGhg));
                    ImGui.spacing();
                }

                boolean groupByCluster = topic != null;
                Map<String, List<Solution>> grouped = groupByCluster
                    ? solutions.stream().collect(Collectors.groupingBy(
                        s -> (s.getCluster() == null || s.getCluster().isEmpty()) ? "Other" : s.getCluster(),
                        LinkedHashMap::new, Collectors.toList()))
                    : solutions.stream().collect(Collectors.groupingBy(
                        s -> s.getType().getDisplayName(), LinkedHashMap::new, Collectors.toList()));

                for (Map.Entry<String, List<Solution>> entry : grouped.entrySet()) {
                    String groupName = entry.getKey();
                    float[] gc = colorForGroup(groupName);

                    ImGui.spacing();
                    ImGui.textColored(gc[0], gc[1], gc[2], 1.0f, "* " + groupName);
                    ImGui.spacing();

                    for (Solution solution : entry.getValue()) {
                        ImGui.pushID(solution.getName());

                        float[] sc = speedColor(solution.getSpeedOfAction());
                        ImVec2 cur = ImGui.getCursorScreenPos();
                        ImDrawList dl = ImGui.getWindowDrawList();
                        dl.addRectFilled(cur.x, cur.y + 4, cur.x + 10, cur.y + 14, rgba(sc[0], sc[1], sc[2], 1f), 2f);
                        ImGui.setCursorPosX(ImGui.getCursorPosX() + 16);

                        String headerText = solution.getName();
                        if (solution.getGhgReductionHigh() > 0) {
                            headerText += String.format("  (%.1f-%.1f Gt CO2/yr)",
                                solution.getGhgReductionLow(), solution.getGhgReductionHigh());
                        }

                        if (ImGui.collapsingHeader(headerText)) {
                            boolean activeForForecast = stateManager.isMitigationSolutionActive(solution.getName());
                            if (ImGui.checkbox("Include in forecast##" + solution.getName(), activeForForecast)) {
                                stateManager.toggleMitigationSolution(solution.getName());
                                com.climasim.core.ClimateModel.getInstance().update(stateManager.getSelectedYear());
                            }
                            float frac = (float) Math.min(1.0, solution.getGhgReductionHigh() / maxGhg);
                            ImGui.pushStyleColor(ImGuiCol.PlotHistogram, gc[0], gc[1], gc[2], 1f);
                            ImGui.progressBar(Math.max(0.03f, frac), -1, 14,
                                String.format("Impact: %.2f Gt CO2-eq/yr (high estimate)", solution.getGhgReductionHigh()));
                            ImGui.popStyleColor();
                            ImGui.spacing();

                            ImGui.textColored(sc[0], sc[1], sc[2], 1f,
                                (solution.getSpeedOfAction() != null ? solution.getSpeedOfAction() : "Unknown speed"));
                            if (solution.getClassification() != null) {
                                ImGui.sameLine();
                                ImGui.textColored(0.6f, 0.85f, 0.6f, 1f, "   " + solution.getClassification());
                            }
                            ImGui.spacing();
                            if (solution.getDescription() != null && !solution.getDescription().isBlank()) {
                                ImGui.textWrapped("Approach: " + solution.getDescription());
                            }
                            if (solution.getAdoptionAchievableRange() != null
                                    && !solution.getAdoptionAchievableRange().isBlank()) {
                                String unit = solution.getAdoptionUnit() == null || solution.getAdoptionUnit().isBlank()
                                    ? "" : " " + solution.getAdoptionUnit();
                                ImGui.textWrapped("Adoption target: " + solution.getAdoptionAchievableRange() + unit);
                            }
                            if (solution.getAdoptionCurrent() != null && !solution.getAdoptionCurrent().isBlank()) {
                                String unit = solution.getAdoptionUnit() == null || solution.getAdoptionUnit().isBlank()
                                    ? "" : " " + solution.getAdoptionUnit();
                                ImGui.textWrapped("Current adoption: " + solution.getAdoptionCurrent() + unit);
                            }
                            if (solution.getClimatePollutants() != null && !solution.getClimatePollutants().isEmpty()) {
                                ImGui.textWrapped("Pollutants mitigated: " + formatPollutants(solution.getClimatePollutants()));
                            }
                            if (solution.getClimateAdaptationBenefits() != null
                                    && !solution.getClimateAdaptationBenefits().isEmpty()) {
                                ImGui.textWrapped("Climate benefits: " + String.join(", ", solution.getClimateAdaptationBenefits()));
                            }
                            ImGui.spacing();

                            if (solution.getCostPerTon() != 0) {
                                ImGui.text(String.format("Cost: $%.2f per t CO2-eq", solution.getCostPerTon()));
                            }
                            if (solution.getSector() != null && !solution.getSector().isEmpty())
                                ImGui.text("Sector: " + solution.getSector());

                            if (solution.isRequiresDonation()) {
                                ImGui.spacing();
                                if (ImGui.button("Donate to Support##" + solution.getName())) {
                                    stateManager.setSelectedSolution(solution);
                                    stateManager.setState(AppState.DONATION_VIEW);
                                }
                            }
                        }
                        ImGui.popID();
                    }
                }
            } else {
                ImGui.textWrapped("No solutions found for this issue in the loaded Drawdown data.");
            }

            ImGui.separator();
            ImGui.spacing();

            if (filterType != null) {
                if (ImGui.button("Back")) {
                    stateManager.clearSolutionsFilter();
                    stateManager.setState(AppState.MAIN_VIEW);
                }
            } else {
                if (ImGui.button("Back to Issue Details")) {
                    stateManager.setState(AppState.ISSUE_DEEP_DIVE);
                }
            }
            ImGui.sameLine();
            if (ImGui.button(" Support Climate Action")) {
                if (filterType != null) {
                    String ctx = (filterLocation != null ? filterLocation + " - " : "") + filterType.getDisplayName();
                    stateManager.setDonationContext(ctx, filterType);
                }
                stateManager.setState(AppState.DONATION_VIEW);
            }
        }
        ImGui.end();
    }
    private float[] speedColor(String speed) {
        org.joml.Vector3f c = com.climasim.visualization.ClimateColorScale.actionSpeedToRGB(speed);
        return new float[]{c.x, c.y, c.z};
    }

    private String formatPollutants(List<String> pollutants) {
        return String.join(", ", pollutants).replace(String.valueOf((char) 0x2082), "2")
            .replace(String.valueOf((char) 0x2084), "4").replace('\n', ' ').trim();
    }
    private float[] colorForGroup(String name) {
        int h = Math.abs(name.hashCode());
        float hue = (h % 360) / 360f;
        return hsvToRgb(hue, 0.55f, 0.85f);
    }

    private float[] hsvToRgb(float h, float s, float v) {
        int i = (int) (h * 6);
        float f = h * 6 - i;
        float p = v * (1 - s), q = v * (1 - f * s), t = v * (1 - (1 - f) * s);
        switch (i % 6) {
            case 0: return new float[]{v, t, p};
            case 1: return new float[]{q, v, p};
            case 2: return new float[]{p, v, t};
            case 3: return new float[]{p, q, v};
            case 4: return new float[]{t, p, v};
            default: return new float[]{v, p, q};
        }
    }

    private int rgba(float r, float g, float b, float a) {
        int ri = Math.max(0, Math.min(255, (int)(r * 255)));
        int gi = Math.max(0, Math.min(255, (int)(g * 255)));
        int bi = Math.max(0, Math.min(255, (int)(b * 255)));
        int ai = Math.max(0, Math.min(255, (int)(a * 255)));
        return (ai << 24) | (bi << 16) | (gi << 8) | ri;
    }

    private void renderNoIssueSelected() {
        UIManager.applyPanelBounds(UIManager.getInstance().getUILayoutManager().get().rightContent);

        if (ImGui.begin("No Issue Selected", ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoResize)) {
            if (ImGui.button("[X] Close", ImGui.getContentRegionAvailX(), 26.0f))
                UIManager.getInstance().closeSecondaryPanel();
            ImGui.text("No climate issue has been selected.");
            ImGui.separator();
            ImGui.textWrapped("Please select a climate issue from the main view to see available solutions.");

            ImGui.spacing();
            if (ImGui.button("Return to Main View", ImGui.getContentRegionAvailX(), 30)) {
                StateManager.getInstance().setState(AppState.MAIN_VIEW);
            }
        }
        ImGui.end();
    }
    private void renderSectorBenchmarks(String countryCode) {
        DataManager dm = DataManager.getInstance();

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
            String sector = s[0], indicator = s[1], unit = s[2];
            Double benchmark = dm.getSectorBenchmark(sector, indicator);
            if (benchmark == null) continue;

            double sum = 0; int count = 0;
            boolean isCountrySpecific = false;

            if (countryCode != null) {
                for (SectorData d : dm.getSectorHistoricalData()) {
                    if (d.sector.equals(sector) && d.indicator.contains(indicator)
                            && d.variable.equals("historic") && d.year >= 2018
                            && d.country.equalsIgnoreCase(countryCode)) {
                        sum += d.value; count++;
                    }
                }
                isCountrySpecific = count > 0;
            }
            if (count == 0) {
                for (SectorData d : dm.getSectorHistoricalData()) {
                    if (d.sector.equals(sector) && d.indicator.contains(indicator)
                            && d.variable.equals("historic") && d.year >= 2018) {
                        sum += d.value; count++;
                    }
                }
            }
            double current = count > 0 ? sum / count : Double.NaN;

            ImGui.text(sector + " - " + indicator + (isCountrySpecific ? "" : "  (global average - no country data)"));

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
