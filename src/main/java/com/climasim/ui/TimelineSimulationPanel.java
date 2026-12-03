package com.climasim.ui;

import com.climasim.core.ClimateModel;
import com.climasim.core.ClimatePrediction;
import com.climasim.state.AppState;
import com.climasim.state.StateManager;

import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;

/**
 * UNIFIED CLIMATE TIMELINE
 *
 * - Shows ONLY the indicator for the currently active particle layer
 * - If no layer is active, shows all indicators (overview mode)
 * - ML predictions shown for years > 2024 with clear labeling
 * - Play/Pause/Reset with smooth year accumulator
 */
public class TimelineSimulationPanel {

    private final StateManager stateManager;
    private final ClimateModel climateModel;

    private boolean isPlaying       = false;
    private float   animationSpeed  = 1.0f;
    private int     targetYear      = 2100;
    private float   yearAccumulator = 0.0f;
    private java.util.function.BiConsumer<Integer,
        com.climasim.core.ClimatePrediction> narrationCallback = null;
    private Runnable stopNarrationCallback = null;
    private java.util.function.Supplier<Boolean> narrationPlayingCallback = null;

    // ── Active layer — set by UIManager when user opens a Climate Issue ───────
    // null  = show all indicators (overview mode)
    // values: "temperature", "forest", "sea_level", "disasters",
    //         "co2", "ocean_ph", "arctic_ice"
    private String activeLayer = null;
    // Polar ice integration
    private com.climasim.visualization.PolarIceRenderer polarIceRenderer;
    private com.climasim.data.models.PolarIceData       polarIceData;
    private boolean showNorthPole = false;
    private boolean showSouthPole = false;
    private boolean mlServerStartRequested = false;
    private int lastPolarYear = -1;
    private Runnable mlServerStartCallback = null;
    public void setMLServerStartCallback(Runnable callback) {
        this.mlServerStartCallback = callback;
    }

    public TimelineSimulationPanel(StateManager stateManager) {
        this.stateManager = stateManager;
        this.climateModel = ClimateModel.getInstance();
    }
    private com.climasim.core.PolarIceCameraController polarIceCamera;
    public void setPolarIceCamera(com.climasim.core.PolarIceCameraController camera) {
        this.polarIceCamera = camera;
    }

    /** Called by UIManager when a Climate Issue panel opens or closes */
    public void setActiveLayer(String layer) { this.activeLayer = layer; }
    public String getActiveLayer()           { return activeLayer; }
    public void setPolarIceDependencies(
            com.climasim.visualization.PolarIceRenderer renderer,
            com.climasim.data.models.PolarIceData data) {
        this.polarIceRenderer = renderer;
        this.polarIceData     = data;
    }
    private com.climasim.globe.Globe globe;
    public void setGlobe(com.climasim.globe.Globe globe) {
        this.globe = globe;
    }
    public void setNarrationCallbacks(
            java.util.function.BiConsumer<Integer,
                com.climasim.core.ClimatePrediction> onNarrate,
            Runnable onStop,
            java.util.function.Supplier<Boolean> isPlaying) {
        this.narrationCallback        = onNarrate;
        this.stopNarrationCallback    = onStop;
        this.narrationPlayingCallback = isPlaying;
    }
    // =========================================================================
    // RENDER
    // =========================================================================
    public void render(float deltaTime) {
        if (isPlaying) {
            int cy = stateManager.getSelectedYear();
            // Was *10.0f — 10 years/sec meant the full 1980-2100 range played
            // out in 12 seconds. *2.0f gives ~60 seconds at 1x, which is slow
            // enough to actually watch the particles/indicators change.
            yearAccumulator += deltaTime * animationSpeed * 2.0f;
            if (yearAccumulator >= 1.0f) {
                int steps = (int) yearAccumulator;
                yearAccumulator -= steps;
                int next = cy + steps;
                if (next >= targetYear) {
                    next = targetYear;
                    isPlaying = false;
                    yearAccumulator = 0.0f;
                }
                if (next != cy) stateManager.setSelectedYear(next);
            }
        }

        int currentYear = stateManager.getSelectedYear();
        climateModel.update(currentYear);

        ImGui.setNextWindowPos(50, 30);
        ImGui.setNextWindowSize(520, 490);
        ImGui.setNextWindowBgAlpha(0.92f);

        if (!ImGui.begin("Climate Timeline", ImGuiWindowFlags.NoResize)) {
            ImGui.end();
            return;
        }

        // ── Year slider ───────────────────────────────────────────────────────
        int[] yr = {currentYear};
        ImGui.setNextItemWidth(490);
        if (ImGui.sliderInt("##yr", yr, 1980, 2100)) {
            stateManager.setSelectedYear(yr[0]);
            isPlaying = false;
            yearAccumulator = 0.0f;
        }

        // Data source label
        boolean isFuture = currentYear > 2024;
        if (isFuture) {
            ImGui.textColored(0.4f, 0.8f, 1.0f, 1f,
                "Year: " + currentYear + "  [ML Prediction]");
        } else {
            ImGui.textColored(0.4f, 1.0f, 0.4f, 1f,
                "Year: " + currentYear + "  [Real Data]");
        }

        ImGui.spacing();

        // ── Transport controls ────────────────────────────────────────────────
        if (isPlaying) {
            if (ImGui.button("Pause", 90, 30)) { isPlaying = false; yearAccumulator = 0.0f; }
        } else {
            if (ImGui.button("Play", 90, 30)) {
                isPlaying = true;
                yearAccumulator = 0.0f;
                if (mlServerStartCallback != null && !mlServerStartRequested) {
                    mlServerStartRequested = true;
                    new Thread(mlServerStartCallback).start();
                }
            }
        }
        ImGui.sameLine();
        if (ImGui.button("Reset", 90, 30)) {
            stateManager.setSelectedYear(2024);
            isPlaying = false;
            yearAccumulator = 0.0f;
        }
        ImGui.sameLine();
        if (ImGui.button("0.25x", 55, 30)) animationSpeed = 0.25f;
        ImGui.sameLine();
        if (ImGui.button("0.5x", 50, 30)) animationSpeed = 0.5f;
        ImGui.sameLine();
        if (ImGui.button("1x",   40, 30)) animationSpeed = 1.0f;
        ImGui.sameLine();
        if (ImGui.button("2x",   40, 30)) animationSpeed = 2.0f;
        ImGui.sameLine();
        ImGui.text("Speed: " + animationSpeed + "x");

        // ── Narration button ─────────────────────────────────────────────────
        ImGui.spacing();
        boolean playing = narrationPlayingCallback != null
            && Boolean.TRUE.equals(narrationPlayingCallback.get());
        int currentYearForNarration = stateManager.getSelectedYear();

        if (playing) {
            ImGui.pushStyleColor(ImGuiCol.Button, 0.7f, 0.2f, 0.2f, 1f);
            if (ImGui.button("Stop Narration", 140, 28))
                if (stopNarrationCallback != null) stopNarrationCallback.run();
            ImGui.popStyleColor();
        } else {
            ImGui.pushStyleColor(ImGuiCol.Button, 0.15f, 0.5f, 0.15f, 1f);
            ClimatePrediction pForNarration = climateModel.getCurrentPrediction();
            if (ImGui.button("Narrate Year", 140, 28))
                if (narrationCallback != null && pForNarration != null)
                    narrationCallback.accept(currentYearForNarration, pForNarration);
            ImGui.popStyleColor();
        }
        ImGui.sameLine();
        ImGui.textDisabled(playing ? "Speaking..." : "Click to narrate current year");

        ImGui.separator();

        // ── Indicators ───────────────────────────────────────────────────────
        ClimatePrediction p = climateModel.getCurrentPrediction();
        if (p == null) {
            ImGui.text("Loading climate data...");
        } else if (p.isMLUnavailable()) {
            renderMLUnavailableWarning();
        } else if (activeLayer == null) {
            renderOverviewMode(p);
        } else {
            renderFocusedMode(p, activeLayer);
        }

        ImGui.separator();

        if (activeLayer != null) {
            ImGui.textColored(0.5f, 0.5f, 0.5f, 1f,
                "Showing: " + layerDisplayName(activeLayer));
            ImGui.textColored(0.5f, 0.5f, 0.5f, 1f,
                "Close the issue panel to see all indicators");
        }

        ImGui.spacing();
        if (ImGui.button("Back", 120, 30))
            stateManager.setState(AppState.MAIN_VIEW);
        ImGui.sameLine();
        if (ImGui.button("Solutions", 120, 30))
            stateManager.setState(AppState.SOLUTIONS_VIEW);

        ImGui.spacing();
        ImGui.separator();
        renderParticleLegend();
        // ── Polar Ice Controls (merged from PolarIcePanel) ────────────────────
        ImGui.textColored(0.5f, 0.85f, 1.0f, 1f, "POLAR ICE");
        ImGui.separator();

        int currentYr = stateManager.getSelectedYear();

        // North/South toggle buttons
        if (showNorthPole) {
            ImGui.pushStyleColor(ImGuiCol.Button, 0.2f, 0.5f, 0.8f, 1f);
            if (ImGui.button("North Pole ON", 130, 28)) {
                showNorthPole = false;
                if (polarIceRenderer != null) polarIceRenderer.setEnabled(false);
                if (polarIceCamera != null) polarIceCamera.stop();
                StateManager.getInstance().setPolarIceActive(false);
            }
            ImGui.popStyleColor();
        } else {
            if (ImGui.button("North Pole", 130, 28)) {
                showNorthPole = true;
                showSouthPole = false;
                if (polarIceRenderer != null) {
                    polarIceRenderer.setVisiblePoles(true, false);
                    polarIceRenderer.setYear(currentYr);
                    polarIceRenderer.setEnabled(true);
                }
                if (polarIceCamera != null) polarIceCamera.flyToNorthPole();
                if (globe != null) {
                    globe.setEarthRotationSpeed(0.0f);
                    globe.setRotation(new org.joml.Vector3f(0, 0, 0));
                }
                StateManager.getInstance().setPolarIceActive(true);
            }
        }
        ImGui.sameLine();
        if (showSouthPole) {
            ImGui.pushStyleColor(ImGuiCol.Button, 0.2f, 0.5f, 0.8f, 1f);
            if (ImGui.button("South Pole ON", 130, 28)) {
                showSouthPole = false;
                if (polarIceRenderer != null) polarIceRenderer.setEnabled(false);
                if (polarIceCamera != null) polarIceCamera.stop();
                StateManager.getInstance().setPolarIceActive(false);
            }
            ImGui.popStyleColor();
        } else {
            if (ImGui.button("South Pole", 130, 28)) {
                showSouthPole = true;
                showNorthPole = false;
                if (polarIceRenderer != null) {
                    polarIceRenderer.setVisiblePoles(false, true);
                    polarIceRenderer.setYear(currentYr);
                    polarIceRenderer.setEnabled(true);
                }
                if (polarIceCamera != null) polarIceCamera.flyToSouthPole();
                if (globe != null) {
                    globe.setEarthRotationSpeed(0.0f);
                    globe.setRotation(new org.joml.Vector3f(0, 0, 0));
                }
                StateManager.getInstance().setPolarIceActive(true);
            }
        }

        // Polar ice ML prediction display
        if (polarIceData != null && (showNorthPole || showSouthPole)) {
            String region = showNorthPole
                ? com.climasim.data.models.PolarIceData.NORTH
                : com.climasim.data.models.PolarIceData.SOUTH;
            float extent = polarIceData.getSeptemberExtent(currentYr, region);
            float baseline = showNorthPole
                ? polarIceData.getBaselineNorth()
                : polarIceData.getBaselineSouth();
            float lost = baseline - extent;
            float lostPct = baseline > 0 ? (lost / baseline) * 100f : 0;

            ImGui.spacing();
            String pole = showNorthPole ? "Arctic" : "Antarctic";
            ImGui.text(pole + " Ice Extent: " + String.format("%.2f M km2", extent));
            ImGui.text("Lost since 1979: " + String.format("%.2f M km2 (%.1f%%)", lost, lostPct));

            // Progress bar — red = more lost
            float severity = Math.min(1.0f, lostPct / 60.0f);
            ImGui.pushStyleColor(ImGuiCol.PlotHistogram,
                0.2f + severity * 0.8f, 0.7f - severity * 0.6f, 1.0f - severity, 1f);
            ImGui.progressBar(severity, 490, 14);
            ImGui.popStyleColor();

            // Sync polar ice renderer year when timeline year changes
            if (polarIceRenderer != null && polarIceRenderer.isEnabled()
                    && currentYr != lastPolarYear) {
                polarIceRenderer.setYear(currentYr);
                lastPolarYear = currentYr;
            }
        }
        ImGui.separator();

        ImGui.end();
    }
    
    private void renderMLUnavailableWarning() {
        ImGui.spacing();
        ImGui.pushStyleColor(ImGuiCol.Text, 1.0f, 0.4f, 0.2f, 1.0f);
        ImGui.text("⚠  ML SERVER OFFLINE");
        ImGui.popStyleColor();
        ImGui.spacing();
        ImGui.textWrapped(
            "Future year predictions require the ML server to be running.\n\n" +
            "No hardcoded estimates are shown — this app only displays\n" +
            "real data (1980-2024) or genuine ML predictions (2025-2100).\n\n" +
            "To enable future predictions:\n" +
            "  1. Make sure Python is installed\n" +
            "  2. The ML server starts automatically on app launch\n" +
            "  3. Check ml_server.log for errors\n\n" +
            "Real data (1980-2024) is still fully available."
        );
        ImGui.spacing();
        if (ImGui.button("Back to 2024", 160, 30)) {
            stateManager.setSelectedYear(2024);
            isPlaying = false;
        }
    }
    // =========================================================================
    // PARTICLE COLOR LEGEND
    // =========================================================================
    private void renderParticleLegend() {
        ImGui.spacing();
        ImGui.pushStyleColor(ImGuiCol.Text, 0.5f, 0.6f, 0.8f, 1.0f);
        ImGui.text("PARTICLE COLOR GUIDE");
        ImGui.popStyleColor();
        ImGui.separator();
        ImGui.spacing();

        // Each row: colored dot label + meaning
        renderLegendRow(1.0f, 0.9f, 0.5f, "Temperature",  "Warm = high anomaly  /  Blue = cooling");
        renderLegendRow(0.0f, 0.6f, 1.0f, "Flood",         "Bright blue — flood events");
        renderLegendRow(0.8f, 0.0f, 1.0f, "Storm/Cyclone", "Vivid purple — hurricanes & typhoons");
        renderLegendRow(1.0f, 0.1f, 0.0f, "Wildfire",      "Bright red — fire events");
        renderLegendRow(1.0f, 0.55f,0.0f, "Earthquake",    "Bright orange — seismic events");
        renderLegendRow(1.0f, 0.85f,0.0f, "Drought",       "Bright yellow — drought events");
        renderLegendRow(0.0f, 1.0f, 0.35f,"Epidemic",      "Bright green — biological events");
        renderLegendRow(0.1f, 0.55f,1.0f, "Sea Level",     "Deep blue — coastal risk cities");
        renderLegendRow(0.1f, 0.75f,0.2f, "Deforestation", "Green→Red scale — forest loss severity");
        renderLegendRow(0.7f, 0.6f, 0.1f, "CO2",           "Yellow-brown — emission hotspots");
        renderLegendRow(0.5f, 0.2f, 0.9f, "Ocean pH",      "Purple→Red — acidification level");

        ImGui.spacing();
        ImGui.pushStyleColor(ImGuiCol.Text, 0.35f, 0.4f, 0.55f, 1.0f);
        ImGui.text("Particle SIZE encodes severity — larger = worse");
        ImGui.text("Particle COUNT at location encodes intensity");
        ImGui.popStyleColor();
    }

    private void renderLegendRow(float r, float g, float b,
                                String label, String meaning) {
        // Colored square indicator
        ImGui.pushStyleColor(ImGuiCol.Button,        r, g, b, 0.9f);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, r, g, b, 1.0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive,  r, g, b, 1.0f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 2.0f);
        ImGui.pushID("leg_" + label);
        ImGui.button("  ", 18, 14);  // colored square, no text
        ImGui.popID();
        ImGui.popStyleVar();
        ImGui.popStyleColor(3);

        ImGui.sameLine();
        ImGui.pushStyleColor(ImGuiCol.Text, 0.9f, 0.92f, 1.0f, 1.0f);
        ImGui.text(label);
        ImGui.popStyleColor();

        ImGui.sameLine(160);
        ImGui.pushStyleColor(ImGuiCol.Text, 0.5f, 0.55f, 0.7f, 1.0f);
        ImGui.text(meaning);
        ImGui.popStyleColor();
    }
    // =========================================================================
    // OVERVIEW MODE — all indicators
    // =========================================================================
    private void renderOverviewMode(ClimatePrediction p) {
        renderIndicator("Temperature",
            String.format("%+.2f C", p.getTemperatureAnomaly()),
            (float)((p.getTemperatureAnomaly() + 0.5) / 3.5),
            tempAnomalyColor(p.getTemperatureAnomaly()));

        renderIndicator("CO2",
            String.format("%.1f ppm", p.getCo2Level()),
            (float)((p.getCo2Level() - 280) / 220),
            co2Color(p.getCo2Level()));

        renderIndicator("Sea Level",
            String.format("+%.0f mm", p.getSeaLevelRise()),
            (float)(p.getSeaLevelRise() / 300),
            severityColor(p.getSeaLevelRise() / 300));

        renderIndicator("Arctic Ice",
            String.format("%.1f M km2", p.getArcticIceExtent()),
            (float)((8.0 - p.getArcticIceExtent()) / 7.0),
            iceColor(p.getArcticIceExtent()));

        renderIndicator("Forest Cover",
            String.format("%.0f M ha", p.getForestCover()),
            (float)(1.0 - p.getForestCover() / 4343.0),
            forestColor(p.getForestCover()));

        if (p.isKesslerActive()) {
            ImGui.textColored(1f, 0.2f, 0.2f, 1f,
                "KESSLER ACTIVE - " + p.getSatelliteCount() + " satellites remaining");
        } else {
            renderIndicator("Satellites",
                p.getSatelliteCount() + " active",
                p.getSatelliteCount() / 60.0f,
                new float[]{0.4f, 0.7f, 1.0f, 1.0f});
        }

        ImGui.separator();
        ImGui.textColored(0.7f, 0.7f, 0.9f, 1f, "Summary:");
        ImGui.textWrapped(p.getSummary());
    }
    private void renderSectorTimelineData(int year) {
        com.climasim.data.DataManager dm = com.climasim.data.DataManager.getInstance();
        java.util.List<com.climasim.data.models.SectorData> data = dm.getSectorHistoricalData();

        ImGui.spacing();
        ImGui.textColored(0.4f, 0.8f, 1.0f, 1.0f, "Sector Performance " + year);
        ImGui.separator();

        // Electricity carbon intensity
        data.stream()
            .filter(d -> d.sector.equals("Electricity")
                && d.indicator.contains("Emissions intensity")
                && d.year == year && d.variable.equals("historic"))
            .findFirst().ifPresent(d -> {
                Double benchmark = dm.getSectorBenchmark("Electricity", "Emissions intensity");
                String target = benchmark != null
                    ? String.format(" | 1.5C target: %.0f %s", benchmark, d.unit) : "";
                ImGui.text(String.format("Electricity intensity: %.1f %s%s", d.value, d.unit, target));
            });

        // Renewables share
        data.stream()
            .filter(d -> d.sector.equals("Electricity")
                && d.indicator.contains("renewables")
                && d.year == year && d.variable.equals("historic"))
            .findFirst().ifPresent(d -> {
                Double benchmark = dm.getSectorBenchmark("Electricity", "renewables");
                String target = benchmark != null
                    ? String.format(" | 1.5C target: %.0f%%", benchmark) : "";
                ImGui.text(String.format("Renewables share: %.1f%%%s", d.value, target));
            });

        // EV market share
        data.stream()
            .filter(d -> d.sector.equals("Transport")
                && d.indicator.contains("EV market share")
                && d.year == year && d.variable.equals("historic"))
            .findFirst().ifPresent(d -> {
                Double benchmark = dm.getSectorBenchmark("Transport", "EV market share");
                String target = benchmark != null
                    ? String.format(" | 1.5C target: %.0f%%", benchmark) : "";
                ImGui.text(String.format("EV market share: %.1f%%%s", d.value, target));
            });
    }

    // =========================================================================
    // FOCUSED MODE — only the active layer's indicator + narrative
    // =========================================================================
    private void renderFocusedMode(ClimatePrediction p, String layer) {
        switch (layer) {

            case "temperature":
            case "global_warming": {
                renderSectorTimelineData(stateManager.getSelectedYear());
                double anomaly = p.getTemperatureAnomaly();
                renderLargeIndicator("Global Temperature Anomaly",
                    String.format("%+.2f C above 1981-2010 baseline", anomaly),
                    (float)((anomaly + 0.5) / 3.5),
                    tempAnomalyColor(anomaly));
                ImGui.spacing();
                ImGui.textWrapped(buildTempNarrative(anomaly, p.isMLPrediction()));
                break;
            }

            case "forest":
            case "deforestation": {
                double forest = p.getForestCover();
                double loss   = 4343.0 - forest;
                renderLargeIndicator("Global Forest Cover",
                    String.format("%.0f M ha  (lost %.0f M ha since 1990)", forest, loss),
                    (float)(loss / 843.0),
                    forestColor(forest));
                ImGui.spacing();
                ImGui.textWrapped(buildForestNarrative(forest, loss, p.isMLPrediction()));
                break;
            }

            case "sea_level": {
                double rise = p.getSeaLevelRise();
                renderLargeIndicator("Sea Level Rise",
                    String.format("+%.1f mm since 1993", rise),
                    (float)(rise / 300),
                    severityColor(rise / 300));
                ImGui.spacing();
                ImGui.textWrapped(buildSeaLevelNarrative(rise, p.isMLPrediction()));
                break;
            }

            case "disasters":
            case "extreme_weather": {
                double anomaly = p.getTemperatureAnomaly();
                float sev = (float) Math.min(1.0, (anomaly + 0.5) / 3.0);
                renderLargeIndicator("Extreme Weather Intensity",
                    String.format("Driven by +%.2f C warming", anomaly),
                    sev, severityColor(sev));
                ImGui.spacing();
                ImGui.textWrapped(buildDisasterNarrative(anomaly, p.isMLPrediction()));
                break;
            }

            case "co2":
            case "ocean_acid": {
                double co2 = p.getCo2Level();
                renderLargeIndicator("Atmospheric CO2",
                    String.format("%.1f ppm", co2),
                    (float)((co2 - 280) / 220),
                    co2Color(co2));
                ImGui.spacing();
                ImGui.textWrapped(buildCO2Narrative(co2, p.isMLPrediction()));
                break;
            }

            case "ocean_ph": {
                double co2 = p.getCo2Level();
                double pH  = 8.18 - (co2 - 280) * 0.0003;
                float sev  = (float) Math.min(1.0, (8.18 - pH) / 0.3);
                renderLargeIndicator("Ocean pH",
                    String.format("%.3f  (pre-industrial: 8.18)", pH),
                    sev,
                    new float[]{sev, 0.3f - sev * 0.2f, 1.0f - sev, 1.0f});
                ImGui.spacing();
                ImGui.textWrapped(buildOceanPHNarrative(pH, p.isMLPrediction()));
                break;
            }

            case "arctic_ice": {
                double ice = p.getArcticIceExtent();
                renderLargeIndicator("Arctic Ice Extent",
                    String.format("%.2f million km2", ice),
                    (float)((8.0 - ice) / 7.0),
                    iceColor(ice));
                ImGui.spacing();
                ImGui.textWrapped(buildIceNarrative(ice, p.isMLPrediction()));
                break;
            }
            case "emissions": {
                renderCountryEmissionsMode(stateManager.getSelectedYear());
                break;
            }

            default:
                renderOverviewMode(p);
                break;
        }
    }

    // =========================================================================
    // NARRATIVE BUILDERS
    // =========================================================================
    private String buildTempNarrative(double a, boolean ml) {
        String src = ml ? "ML projection" : "NASA real data";
        if (a > 2.0) return String.format(
            "[%s] At +%.2fC the Paris 2C limit has been exceeded. " +
            "Extreme heatwaves, crop failures, and ecosystem collapse are widespread.", src, a);
        if (a > 1.5) return String.format(
            "[%s] At +%.2fC the 1.5C Paris target is breached. " +
            "Arctic summers are ice-free, coral reefs bleaching globally.", src, a);
        return String.format(
            "[%s] Temperature anomaly of +%.2fC above 1981-2010 baseline. " +
            "Warming accelerating, driven by CO2 and greenhouse gases.", src, a);
    }

    private String buildForestNarrative(double f, double loss, boolean ml) {
        String src = ml ? "ML projection" : "FAO real data";
        return String.format(
            "[%s] Global forest cover %.0f M ha. Lost %.0f M ha since 1990. " +
            "Amazon, Congo Basin, SE Asia are hardest hit.", src, f, loss);
    }

    private String buildSeaLevelNarrative(double rise, boolean ml) {
        String src  = ml ? "ML projection" : "NASA satellite data";
        String risk = rise > 200 ? "catastrophic" : rise > 100 ? "severe" : "significant";
        return String.format(
            "[%s] Sea levels +%.0f mm since 1993. %s risk to coastal cities. " +
            "Miami, Jakarta, Dhaka, Maldives face existential threats.", src, rise, risk);
    }

    private String buildDisasterNarrative(double a, boolean ml) {
        String src = ml ? "ML projection" : "EM-DAT real data";
        return String.format(
            "[%s] With +%.2fC warming, extreme events are intensifying. " +
            "Stronger hurricanes, more frequent floods, longer droughts.", src, a);
    }

    private String buildCO2Narrative(double co2, boolean ml) {
        String src    = ml ? "ML projection" : "NOAA Mauna Loa data";
        String status = co2 > 450 ? "dangerous — not seen in 3 million years" :
                        co2 > 420 ? "elevated beyond safe limits" : "rising steadily";
        return String.format(
            "[%s] CO2 at %.1f ppm — %s. " +
            "Each year of fossil fuel use adds ~2.5 ppm.", src, co2, status);
    }

    private String buildOceanPHNarrative(double pH, boolean ml) {
        String src = ml ? "ML projection" : "NOAA data";
        return String.format(
            "[%s] Ocean pH %.3f vs pre-industrial 8.18. " +
            "0.1 drop = 26%% more acidic. Coral reefs and shellfish under threat.", src, pH);
    }

    private String buildIceNarrative(double ice, boolean ml) {
        String src = ml ? "ML projection" : "NSIDC satellite data";
        if (ice < 1.0) return String.format(
            "[%s] Arctic effectively ice-free (%.2f M km2). " +
            "Planetary emergency — not seen in 3 million years.", src, ice);
        if (ice < 3.0) return String.format(
            "[%s] Critically low Arctic ice: %.2f M km2. " +
            "Ice-free summers possible within a decade.", src, ice);
        return String.format(
            "[%s] Arctic ice: %.2f M km2. " +
            "Declining ~13%% per decade since 1979.", src, ice);
    }

    // =========================================================================
    // RENDER HELPERS
    // =========================================================================
    private void renderIndicator(String label, String value,
                                  float progress, float[] color) {
        ImGui.text(label + ": " + value);
        ImGui.pushStyleColor(ImGuiCol.PlotHistogram,
            color[0], color[1], color[2], color[3]);
        ImGui.progressBar(Math.min(Math.max(progress, 0), 1), 490, 12);
        ImGui.popStyleColor();
        ImGui.spacing();
    }

    private void renderLargeIndicator(String label, String value,
                                       float progress, float[] color) {
        ImGui.textColored(color[0], color[1], color[2], color[3], label);
        ImGui.text(value);
        ImGui.pushStyleColor(ImGuiCol.PlotHistogram,
            color[0], color[1], color[2], color[3]);
        ImGui.progressBar(Math.min(Math.max(progress, 0), 1), 490, 22);
        ImGui.popStyleColor();
        ImGui.spacing();
    }

    // =========================================================================
    // COLOR HELPERS
    // =========================================================================
    private float[] tempAnomalyColor(double a) {
        if (a > 2.0) return new float[]{1.0f, 0.1f, 0.1f, 1.0f};
        if (a > 1.5) return new float[]{1.0f, 0.4f, 0.1f, 1.0f};
        if (a > 1.0) return new float[]{1.0f, 0.7f, 0.2f, 1.0f};
        return new float[]{1.0f, 0.9f, 0.5f, 1.0f};
    }

    private float[] co2Color(double ppm) {
        if (ppm > 450) return new float[]{0.9f, 0.3f, 0.1f, 1.0f};
        if (ppm > 420) return new float[]{0.9f, 0.6f, 0.1f, 1.0f};
        return new float[]{0.8f, 0.8f, 0.3f, 1.0f};
    }

    private float[] iceColor(double ice) {
        if (ice < 1.0) return new float[]{1.0f, 0.2f, 0.2f, 1.0f};
        if (ice < 3.0) return new float[]{1.0f, 0.6f, 0.2f, 1.0f};
        return new float[]{0.5f, 0.8f, 1.0f, 1.0f};
    }

    private float[] forestColor(double mha) {
        if (mha < 3800) return new float[]{0.8f, 0.3f, 0.1f, 1.0f};
        if (mha < 4100) return new float[]{0.7f, 0.8f, 0.2f, 1.0f};
        return new float[]{0.2f, 0.8f, 0.2f, 1.0f};
    }

    private float[] severityColor(double s) {
        float v = (float) Math.min(1.0, Math.max(0.0, s));
        return new float[]{v, 1.0f - v * 0.8f, 0.1f, 1.0f};
    }

    // =========================================================================
    // UTILS
    // =========================================================================
    private String layerDisplayName(String layer) {
        switch (layer) {
            case "temperature": case "global_warming":  return "Temperature";
            case "forest":      case "deforestation":   return "Deforestation";
            case "sea_level":                           return "Sea Level Rise";
            case "disasters":   case "extreme_weather": return "Extreme Weather";
            case "co2":         case "ocean_acid":      return "CO2 Emissions";
            case "ocean_ph":                            return "Ocean Acidification";
            case "arctic_ice":                          return "Arctic Ice";
            case "emissions":  return "Country Emissions (CAT)";
            default:                                    return layer;
        }
    }
    private void renderCountryEmissionsMode(int year) {
        java.util.Map<String, com.climasim.data.models.CountryEmissions> countries =
            com.climasim.data.DataManager.getInstance().getCountryEmissions();

        if (countries == null || countries.isEmpty()) {
            ImGui.textColored(1.0f, 0.5f, 0.2f, 1f, "No country emissions data loaded.");
            return;
        }

        ImGui.textColored(0.4f, 0.9f, 1.0f, 1f, "Country Emissions — " + year);
        ImGui.textDisabled("Source: Climate Action Tracker 2026");
        ImGui.separator();
        ImGui.spacing();

        // Rating counts and total
        int compatible = 0, almost = 0, insuff = 0, high = 0, critical = 0;
        double totalEmissions = 0;
        for (com.climasim.data.models.CountryEmissions ce : countries.values()) {
            double em = ce.getEmissionForYear(year);
            if (!Double.isNaN(em) && em > 0) totalEmissions += em;
            switch (ce.getRating()) {
                case "1.5C compatible":         compatible++; break;
                case "Almost sufficient":       almost++;     break;
                case "Insufficient":            insuff++;     break;
                case "Highly insufficient":     high++;       break;
                case "Critically insufficient": critical++;   break;
            }
        }

        int total = countries.size();
        ImGui.text("Rating breakdown (" + total + " countries tracked):");
        ImGui.spacing();
        renderRatingBar("1.5C compatible",        compatible, total, 0.2f, 0.8f, 0.2f);
        renderRatingBar("Almost sufficient",       almost,     total, 0.5f, 0.9f, 0.3f);
        renderRatingBar("Insufficient",            insuff,     total, 1.0f, 0.8f, 0.2f);
        renderRatingBar("Highly insufficient",     high,       total, 1.0f, 0.6f, 0.1f);
        renderRatingBar("Critically insufficient", critical,   total, 1.0f, 0.2f, 0.2f);

        ImGui.spacing();
        ImGui.text(String.format("Total tracked: %.0f MtCO2e/year", totalEmissions));
        ImGui.separator();
        ImGui.spacing();

        // Top 5 emitters
        ImGui.text("Top emitters " + year + ":");
        countries.values().stream()
            .filter(ce -> !Double.isNaN(ce.getEmissionForYear(year))
                && ce.getEmissionForYear(year) > 0)
            .sorted((a, b) -> Double.compare(
                b.getEmissionForYear(year), a.getEmissionForYear(year)))
            .limit(5)
            .forEach(ce -> {
                double em = ce.getEmissionForYear(year);
                org.joml.Vector3f col = ce.getRatingColor();
                float prog = (float) Math.min(1.0, em / 12000.0);
                ImGui.pushStyleColor(ImGuiCol.PlotHistogram, col.x, col.y, col.z, 1f);
                ImGui.progressBar(prog, 490, 16,
                    String.format("%s: %.0f MtCO2e (%s)",
                        ce.getCountryName(), em, ce.getRating()));
                ImGui.popStyleColor();
            });

        ImGui.spacing();
        ImGui.textDisabled("Particle color on globe = climate rating");
        ImGui.textDisabled("Particle size = emissions volume");
    }

    private void renderRatingBar(String label, int count, int total,
                                float r, float g, float b) {
        if (count == 0) return;
        float prog = total > 0 ? (float) count / total : 0;
        ImGui.pushStyleColor(ImGuiCol.PlotHistogram, r, g, b, 1f);
        ImGui.progressBar(prog, 490, 14,
            String.format("%s: %d", label, count));
        ImGui.popStyleColor();
    }
}