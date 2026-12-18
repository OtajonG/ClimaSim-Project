package com.climasim.ui.panels;

import com.climasim.data.DataManager;
import com.climasim.data.models.YearlyClimateData;
import com.climasim.state.StateManager;
import com.climasim.ui.UIManager;
import com.climasim.ui.UILayoutManager;

import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiWindowFlags;
import imgui.type.ImFloat;
import imgui.type.ImInt;

/**
 * Timeline simulation panel - Shows REAL climate changes over time
 */
public class YearInputPanel {
    private final ImInt currentYear;
    private final ImFloat playbackSpeed = new ImFloat(1.0f);
    private boolean isPlaying = false;
    private float timer = 0.0f;

    public YearInputPanel() {
        this.currentYear = new ImInt(StateManager.getInstance().getSelectedYear());
    }

    public void render(float deltaTime) {
        StateManager stateManager = StateManager.getInstance();
        DataManager dataManager = DataManager.getInstance();

        // Update timeline if playing
        if (isPlaying) {
            timer += deltaTime * playbackSpeed.get();
            if (timer >= 1.0f) {
                timer = 0.0f;
                if (currentYear.get() < 2050) {
                    currentYear.set(currentYear.get() + 1);
                    stateManager.setSelectedYear(currentYear.get());
                } else {
                    isPlaying = false;
                }
            }
        }

        UILayoutManager.Rect dock = UIManager.getInstance().getUILayoutManager().get().rightContent;
        float controlHeight = dock.height * 0.56f;
        UIManager.applyPanelBounds(new UILayoutManager.Rect(dock.x, dock.y, dock.width, controlHeight));

        if (ImGui.begin("Climate Timeline Simulation", ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove)) {
            ImGui.text("Climate Change Timeline (1980-2050)");
            ImGui.separator();

            ImGui.text("Current Year: " + currentYear.get());

            if (ImGui.sliderInt("##timeline", currentYear.getData(), 1980, 2050)) {
                stateManager.setSelectedYear(currentYear.get());
                isPlaying = false;
            }

            ImGui.spacing();

            if (ImGui.button(isPlaying ? "Pause" : "Play", 80, 30)) {
                isPlaying = !isPlaying;
            }

            ImGui.sameLine();
            if (ImGui.button("Stop", 60, 30)) {
                isPlaying = false;
                currentYear.set(1980);
                stateManager.setSelectedYear(1980);
                timer = 0.0f;
            }

            ImGui.sameLine();
            if (ImGui.button("End", 60, 30)) {
                currentYear.set(2050);
                stateManager.setSelectedYear(2050);
                isPlaying = false;
            }

            ImGui.text("Speed: ");
            ImGui.sameLine();
            ImGui.sliderFloat("##speed", playbackSpeed.getData(), 0.1f, 5.0f, "%.1fx");

            ImGui.spacing();
            ImGui.separator();

            ImGui.text("Key Events in " + currentYear.get() + ":");
            displayKeyEvents(currentYear.get());
        }
        ImGui.end();

        // Data panel showing REAL changes from DataManager
        float dataY = dock.y + controlHeight + 6.0f;
        UIManager.applyPanelBounds(new UILayoutManager.Rect(dock.x, dataY, dock.width,
            Math.max(0.0f, dock.bottom() - dataY)));

        if (ImGui.begin("Climate Indicators", ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove)) {
            YearlyClimateData data = dataManager.getClimateDataForYear(currentYear.get());

            if (data != null) {
                // REAL DATA from loaded files
                ImGui.text(" Global Temperature Anomaly: " + 
                    String.format("%+.2f deg C", data.getTemperatureAnomaly()));
                ImGui.text(" CO2 Levels: " + 
                    String.format("%.1f ppm", data.getCo2Level()));
                ImGui.text(" Sea Level Rise: +" + 
                    String.format("%.1f mm", data.getSeaLevelChange()));
                ImGui.text(" Forest Cover: " + 
                    String.format("%.1f million ha", data.getGlobalForestCover()));
                ImGui.text(" Arctic Ice Extent: " + 
                    String.format("%.1f million km^2", data.getArcticIceExtent()));
                ImGui.text(" Ocean pH: " + 
                    String.format("%.3f", data.getOceanPH()));
                ImGui.text(" Extreme Weather Events: " + 
                    data.getExtremeWeatherEvents());

                ImGui.spacing();
                ImGui.separator();

                // Climate Impact Severity based on REAL data
                ImGui.text("Climate Impact Severity:");
                float severity = Math.min(1.0f, (float)data.getTemperatureAnomaly() / 2.5f);
                ImGui.pushStyleColor(ImGuiCol.PlotHistogram,
                        severity < 0.3f ? 0.2f : (severity < 0.7f ? 0.8f : 1.0f),
                        severity < 0.3f ? 0.8f : (severity < 0.7f ? 0.8f : 0.2f),
                        0.2f, 1.0f);
                ImGui.progressBar(severity, ImGui.getContentRegionAvailX(), 20);
                ImGui.popStyleColor();

                if (severity < 0.3f) {
                    ImGui.textColored(0.2f, 0.8f, 0.2f, 1.0f, "Status: Manageable Impact");
                } else if (severity < 0.7f) {
                    ImGui.textColored(0.8f, 0.8f, 0.2f, 1.0f, "Status: Significant Impact");
                } else {
                    ImGui.textColored(1.0f, 0.2f, 0.2f, 1.0f, "Status: Critical Impact");
                }
                
                ImGui.spacing();
                ImGui.separator();
                
                // Show summary if available
                if (data.getSummary() != null && !data.getSummary().isEmpty()) {
                    ImGui.textWrapped(" " + data.getSummary());
                }
                
            } else {
                // Show loading state - NO FAKE DATA
                ImGui.textColored(1.0f, 0.8f, 0.2f, 1.0f, " Loading climate data...");
                ImGui.text("Please wait while data loads from:");
                ImGui.bulletText("NASA GISTEMP (temperature)");
                ImGui.bulletText("NOAA Mauna Loa (CO2)");
                ImGui.bulletText("NASA/NOAA (sea level)");
                ImGui.bulletText("FAO (forest cover)");
                ImGui.bulletText("NSIDC (Arctic ice)");
                
                if (dataManager.isLoading()) {
                    ImGui.textColored(0.5f, 0.8f, 1.0f, 1.0f, " Loading...");
                } else if (!dataManager.isDataLoaded()) {
                    ImGui.textColored(1.0f, 0.5f, 0.5f, 1.0f, " Failed to load data");
                    if (ImGui.button("Retry")) {
                        dataManager.refreshData();
                    }
                }
            }
            if (ImGui.button("Back to Main", ImGui.getContentRegionAvailX(), 30)) {
                stateManager.startMainView();
            }
        }
        ImGui.end();
    }

    private void displayKeyEvents(int year) {
        // Historical events from real climate history
        if (year == 1988) {
            ImGui.text("* IPCC established");
        } else if (year == 1992) {
            ImGui.text("* Rio Earth Summit");
        } else if (year == 1997) {
            ImGui.text("* Kyoto Protocol adopted");
        } else if (year == 2005) {
            ImGui.text("* Kyoto Protocol enters into force");
        } else if (year == 2007) {
            ImGui.text("* IPCC awarded Nobel Peace Prize");
        } else if (year == 2009) {
            ImGui.text("* Copenhagen Climate Summit");
        } else if (year == 2015) {
            ImGui.text("* Paris Agreement signed");
        } else if (year == 2018) {
            ImGui.text("* IPCC 1.5 deg C Special Report");
        } else if (year == 2020) {
            ImGui.text("* EU commits to net-zero by 2050");
        } else if (year == 2021) {
            ImGui.text("* COP26 Glasgow Climate Pact");
        } else if (year == 2023) {
            ImGui.text("* COP28 UAE Consensus");
        } else if (year == 2030) {
            ImGui.text("* SDG 13 Climate Action target year");
        } else if (year == 2050) {
            ImGui.text("* Net-zero target year for many nations");
        } else if (year >= 1980 && year < 1990) {
            ImGui.text("* Climate science emerges");
        } else if (year >= 1990 && year < 2000) {
            ImGui.text("* International climate policy begins");
        } else if (year >= 2000 && year < 2010) {
            ImGui.text("* Renewable energy growth");
        } else if (year >= 2010 && year < 2020) {
            ImGui.text("* Extreme weather increases globally");
        } else if (year >= 2020 && year < 2030) {
            ImGui.text("* Net-zero commitments accelerate");
        } else if (year >= 2030 && year < 2040) {
            ImGui.text("* Climate adaptation becomes critical");
        } else if (year >= 2040) {
            ImGui.text("* Carbon removal technologies scale");
        }
    }
}
