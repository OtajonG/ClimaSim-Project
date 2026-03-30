package com.climasim.ui;

import com.climasim.core.ClimateModel;
import com.climasim.core.ClimatePrediction;
import com.climasim.state.AppState;
import com.climasim.state.StateManager;

import imgui.ImGui;
import imgui.flag.ImGuiWindowFlags;

/**
 * UNIFIED CLIMATE TIMELINE — compact, real data only
 */
public class TimelineSimulationPanel {

    private final StateManager stateManager;
    private final ClimateModel climateModel;

    private boolean isPlaying      = false;
    private float   animationSpeed = 1.0f;
    private int     targetYear     = 2100;

    // ✅ FIX: accumulator so sub-integer advances don't get lost
    private float yearAccumulator  = 0.0f;

    public TimelineSimulationPanel(StateManager stateManager) {
        this.stateManager = stateManager;
        this.climateModel = ClimateModel.getInstance();
    }

    public void render(float deltaTime) {
        int currentYear = stateManager.getSelectedYear();

        // ✅ FIX: accumulate fractional years so play actually advances
        if (isPlaying) {
            yearAccumulator += deltaTime * animationSpeed * 10.0f;
            if (yearAccumulator >= 1.0f) {
                int steps = (int) yearAccumulator;
                yearAccumulator -= steps;
                int next = currentYear + steps;
                if (next >= targetYear) {
                    next = targetYear;
                    isPlaying = false;
                    yearAccumulator = 0.0f;
                }
                if (next != currentYear) {
                    stateManager.setSelectedYear(next);
                }
            }
        }

        ImGui.setNextWindowPos(50, 30);
        ImGui.setNextWindowSize(520, 560);
        ImGui.setNextWindowBgAlpha(0.92f);

        if (ImGui.begin("Climate Timeline", ImGuiWindowFlags.NoResize)) {

            // ── Year slider ──────────────────────────────────────────────────
            int[] yr = {currentYear};
            ImGui.setNextItemWidth(490);
            if (ImGui.sliderInt("##yr", yr, 1980, 2100)) {
                stateManager.setSelectedYear(yr[0]);
                isPlaying = false;
                yearAccumulator = 0.0f; // ✅ reset accumulator on manual drag
            }
            ImGui.text("Year: " + currentYear +
                (currentYear > 2024 ? "  [ML prediction]" : "  [Real data]"));

            ImGui.spacing();

            // ── Transport ────────────────────────────────────────────────────
            if (isPlaying) {
                if (ImGui.button("Pause", 90, 30)) {
                    isPlaying = false;
                    yearAccumulator = 0.0f;
                }
            } else {
                if (ImGui.button("Play", 90, 30)) {
                    isPlaying = true;
                    yearAccumulator = 0.0f;
                }
            }
            ImGui.sameLine();
            if (ImGui.button("Reset", 90, 30)) {
                stateManager.setSelectedYear(2024);
                isPlaying = false;
                yearAccumulator = 0.0f;
            }
            ImGui.sameLine();
            if (ImGui.button("0.5x", 50, 30)) animationSpeed = 0.5f;
            ImGui.sameLine();
            if (ImGui.button("1x",   40, 30)) animationSpeed = 1.0f;
            ImGui.sameLine();
            if (ImGui.button("2x",   40, 30)) animationSpeed = 2.0f;
            ImGui.sameLine();
            ImGui.text("Speed: " + animationSpeed + "x");

            ImGui.separator();

            // ── Climate indicators ───────────────────────────────────────────
            ClimatePrediction p = climateModel.getCurrentPrediction();
            if (p == null) {
                ImGui.text("Loading...");
            } else {
                renderIndicator("Temperature",
                    String.format("%+.2f C", p.getTemperatureAnomaly()),
                    (float)((p.getTemperatureAnomaly() + 0.5) / 3.0));

                renderIndicator("CO2",
                    String.format("%.1f ppm", p.getCo2Level()),
                    (float)((p.getCo2Level() - 280) / 220));

                renderIndicator("Sea Level",
                    String.format("+%.0f mm", p.getSeaLevelRise()),
                    (float)(p.getSeaLevelRise() / 300));

                renderIndicator("Arctic Ice",
                    String.format("%.1f M km2", p.getArcticIceExtent()),
                    (float)((8.0 - p.getArcticIceExtent()) / 7.0));

                renderIndicator("Forest Cover",
                    String.format("%.0f M ha", p.getForestCover()),
                    (float)(1.0 - p.getForestCover() / 4343.0));

                // Satellites
                if (p.isKesslerActive()) {
                    ImGui.textColored(1f, 0.2f, 0.2f, 1f,
                        "KESSLER ACTIVE - " + p.getSatelliteCount() + " sats left");
                } else {
                    renderIndicator("Satellites",
                        p.getSatelliteCount() + " active",
                        p.getSatelliteCount() / 60.0f);
                }

                ImGui.separator();

                // Summary
                ImGui.textColored(0.7f, 0.7f, 0.9f, 1f, "Summary:");
                ImGui.textWrapped(p.getSummary());
            }

            ImGui.separator();

            if (ImGui.button("Back", 120, 30))
                stateManager.setState(AppState.MAIN_VIEW);
            ImGui.sameLine();
            if (ImGui.button("Solutions", 120, 30))
                stateManager.setState(AppState.SOLUTIONS_VIEW);
        }
        ImGui.end();
    }

    private void renderIndicator(String label, String value, float progress) {
        ImGui.text(label + ": " + value);
        ImGui.progressBar(Math.min(Math.max(progress, 0), 1), 490, 14);
        ImGui.spacing();
    }
}