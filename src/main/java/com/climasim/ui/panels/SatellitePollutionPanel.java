package com.climasim.ui.panels;

import java.util.List;

import org.joml.Vector3f;

import com.climasim.core.Camera;
import com.climasim.state.StateManager;
import com.climasim.ui.UIManager;
import com.climasim.ui.UILayoutManager;
import com.climasim.ml.KesslerForecastEngine;
import com.climasim.visualization.KesslerSimulation;
import com.climasim.visualization.SatelliteRenderOptions;
import com.climasim.visualization.SatelliteRenderer;
import imgui.ImGui;
import imgui.ImColor;
import imgui.ImDrawList;
import imgui.type.ImBoolean;

/** Live satellite population, debris, and Kessler-cascade controls. */
public class SatellitePollutionPanel {
    private final StateManager stateManager;
    private SatelliteRenderer renderer;
    private final KesslerForecastEngine forecastEngine;

    private final ImBoolean showActiveSatellites = new ImBoolean(true);
    private final ImBoolean showDebris = new ImBoolean(true);
    private final ImBoolean showTrails = new ImBoolean(true);
    private final ImBoolean showImpacts = new ImBoolean(true);
    private final ImBoolean showShellRings = new ImBoolean(true);
    private final ImBoolean showLeo = new ImBoolean(true);
    private final ImBoolean showMeo = new ImBoolean(true);
    private final ImBoolean showGeo = new ImBoolean(true);
    private final ImBoolean autoFocusImpact = new ImBoolean(true);
    private final ImBoolean autoAdvanceYears = new ImBoolean(false);
    private final int[] simulationYear = {2026};
    private final float[] speed = {1.0f};
    private final float[] growthMultiplier = {1.0f};
    private final float[] deorbitRate = {0.05f};

    private int totalLaunches = 6_380;
    private float dataUpdateTimer;
    private float[] debrisGrowth = {100, 250, 500, 1200, 2500, 5000, 8000, 12000, 18000, 34000};
    private float yearAdvanceAccumulator;
    private int cachedForecastYear = Integer.MIN_VALUE;
    private float cachedForecastGrowth = Float.NaN;
    private float cachedForecastDeorbit = Float.NaN;
    private KesslerForecastEngine.Forecast cachedForecast;
    private boolean cachedForecastTrainingComplete;

    public SatellitePollutionPanel(StateManager stateManager) {
        this.stateManager = stateManager;
        simulationYear[0] = 2026;
        forecastEngine = KesslerForecastEngine.getInstance();
        System.out.println("SatellitePollutionPanel initialized");
    }

    public void setRenderer(SatelliteRenderer renderer) {
        this.renderer = renderer;
        if (renderer != null) speed[0] = renderer.getSimulationSpeed();
    }

    public void render(float deltaTime) {
        if (!stateManager.isSatellitePollutionActive()) return;
        dataUpdateTimer += Math.max(0.0f, deltaTime);
        advanceSimulationYear(deltaTime);
        UIManager.applyPanelBounds(UIManager.getInstance().getUILayoutManager().get().rightContent);

        if (ImGui.begin("Satellite & Kessler Controls", imgui.flag.ImGuiWindowFlags.NoResize
                | imgui.flag.ImGuiWindowFlags.AlwaysVerticalScrollbar)) {
            float rowWidth = ImGui.getContentRegionAvailX();
            float actionWidth = UILayoutManager.buttonWidth(rowWidth, 2, ImGui.getStyle().getItemSpacingX());
            if (ImGui.button("[X] Close", actionWidth, 28.0f))
                UIManager.getInstance().returnToGlobe();
            ImGui.sameLine();
            if (ImGui.button("Back to Globe", actionWidth, 28.0f))
                UIManager.getInstance().returnToGlobe();

            ImGui.spacing();
            ImGui.textColored(0.6f, 0.8f, 1.0f, 1.0f, "Orbital Environment");
            ImGui.separator();

            if (renderer == null) {
                ImGui.textWrapped("Satellite renderer is not available yet.");
                renderHistoricalContext();
                ImGui.end();
                return;
            }

            renderScenarioControls();
            renderLiveTelemetry();
            ImGui.spacing();
            renderSimulationControls();
            ImGui.spacing();
            renderDisplayControls();
            ImGui.spacing();
            renderForecast();
            ImGui.spacing();
            renderHistoricalContext();
        }
        ImGui.end();
    }

    private void advanceSimulationYear(float deltaTime) {
        if (!autoAdvanceYears.get() || !Float.isFinite(deltaTime) || deltaTime <= 0.0f) return;
        yearAdvanceAccumulator += Math.min(0.25f, deltaTime);
        while (yearAdvanceAccumulator >= 0.35f) {
            yearAdvanceAccumulator -= 0.35f;
            if (simulationYear[0] < KesslerForecastEngine.LAST_YEAR) simulationYear[0]++;
            else autoAdvanceYears.set(false);
        }
    }

    private void renderScenarioControls() {
        ImGui.separator();
        ImGui.textColored(1.0f, 0.9f, 0.55f, 1.0f, "Scenario Timeline");
        ImGui.textWrapped("A scenario year is a forecast setting. It does not change the climate timeline.");
        boolean changed = ImGui.sliderInt("Simulation Year", simulationYear,
            KesslerForecastEngine.FIRST_YEAR, KesslerForecastEngine.LAST_YEAR, "%d");
        if (ImGui.checkbox("Auto-Advance Years", autoAdvanceYears)) changed = true;

        ImGui.textWrapped("Launch / growth multiplier");
        float width = ImGui.getContentRegionAvailX();
        float presetWidth = UILayoutManager.buttonWidth(width, 2, ImGui.getStyle().getItemSpacingX());
        if (ImGui.button("Sustainable 0.5x", presetWidth, 26.0f)) {
            growthMultiplier[0] = 0.5f;
            changed = true;
        }
        ImGui.sameLine();
        if (ImGui.button("Current 1.0x", presetWidth, 26.0f)) {
            growthMultiplier[0] = 1.0f;
            changed = true;
        }
        if (ImGui.button("High Growth 2.0x", width, 26.0f)) {
            growthMultiplier[0] = 2.0f;
            changed = true;
        }
        ImGui.setNextItemWidth(ImGui.getContentRegionAvailX());
        if (ImGui.sliderFloat("Custom launch/growth rate", growthMultiplier, 0.5f, 2.5f, "%.2fx"))
            changed = true;
        ImGui.setNextItemWidth(ImGui.getContentRegionAvailX());
        if (ImGui.sliderFloat("Deorbit / mitigation rate", deorbitRate, 0.0f, 0.20f, "%.3f / yr"))
            changed = true;

        if (changed || renderer.getSimulationYear() != simulationYear[0]
                || renderer.getLaunchGrowthMultiplier() != growthMultiplier[0]
                || renderer.getAnnualDeorbitRate() != deorbitRate[0]) {
            renderer.setScenarioParameters(simulationYear[0], growthMultiplier[0], deorbitRate[0]);
            cachedForecast = null;
        }
    }

    private void renderLiveTelemetry() {
        ImGui.textColored(1.0f, 0.9f, 0.55f, 1.0f, "Live Kessler Telemetry");
        ImGui.pushTextWrapPos(0.0f);
        ImGui.textWrapped("Phase: " + renderer.getPhase());
        ImGui.textWrapped("Intact satellites: " + String.format("%,d", renderer.getActiveSatelliteCount()));
        ImGui.textWrapped("Breakup fragments: " + String.format("%,d", renderer.getFragmentCount()));
        ImGui.textWrapped("Tracked + fragment debris: " + String.format("%,d", renderer.getDebrisCount()));
        ImGui.textWrapped("Cumulative collisions: " + String.format("%,d", renderer.getTotalCollisions()));
        ImGui.textWrapped(String.format("Collision probability / 8 simulated seconds: %.3g%%",
            renderer.getCollisionProbability() * 100.0f));
        ImGui.textWrapped(String.format("Spatial density: %.4g objects / normalized volume",
            renderer.getSpatialDensity()));
        ImGui.textWrapped(renderer.getPhaseDescription());
        KesslerSimulation.ImpactSnapshot impact = renderer.getLastImpactSnapshot();
        if (impact != null) {
            float altitudeKm = Math.max(0.0f,
                (impact.position.length() - KesslerSimulation.EARTH_RADIUS) * KesslerSimulation.EARTH_RADIUS_KM);
            ImGui.separator();
            ImGui.textWrapped(String.format("Last Impact: %s (~%.0f km), +%,d fragments, t=%.1fs ago",
                orbitBand(altitudeKm), altitudeKm, impact.fragmentCount, impact.age));
            if (ImGui.button("Focus Last Impact", ImGui.getContentRegionAvailX(), 28.0f))
                focusLastImpact();
        }
        ImGui.popTextWrapPos();
    }

    private void renderSimulationControls() {
        ImGui.separator();
        ImGui.textColored(1.0f, 0.9f, 0.55f, 1.0f, "Simulation Controls");
        float rowWidth = ImGui.getContentRegionAvailX();
        float pairWidth = UILayoutManager.buttonWidth(rowWidth, 2, ImGui.getStyle().getItemSpacingX());
        if (renderer.isPaused()) {
            if (ImGui.button("Play", pairWidth, 30.0f)) renderer.setPaused(false);
        } else if (ImGui.button("Pause", pairWidth, 30.0f)) {
            renderer.setPaused(true);
        }
        ImGui.sameLine();
        if (ImGui.button("Trigger Collision", pairWidth, 30.0f)) {
            Camera camera = UIManager.getInstance().getCamera();
            Vector3f cameraPosition = camera == null ? new Vector3f(0.0f, 0.0f, 5.0f) : camera.getPosition();
            if (renderer.triggerCollisionInFront(cameraPosition) && autoFocusImpact.get())
                focusLastImpact();
        }
        ImGui.checkbox("Focus on Manual Collision", autoFocusImpact);

        speed[0] = renderer.getSimulationSpeed();
        ImGui.setNextItemWidth(ImGui.getContentRegionAvailX());
        if (ImGui.sliderFloat("Simulation speed", speed, 0.25f, 3000.0f, "%.2fx"))
            renderer.setSimulationSpeed(speed[0]);
        ImGui.textWrapped(String.format("Orbit time is compressed: 1.00x advances %.0f simulated seconds per wall-clock second.",
            KesslerSimulation.BASE_TIME_COMPRESSION));

        float stageWidth = UILayoutManager.buttonWidth(rowWidth, 4, ImGui.getStyle().getItemSpacingX());
        for (KesslerSimulation.Phase phase : KesslerSimulation.Phase.values()) {
            if (ImGui.button(phase.name(), stageWidth, 26.0f)) renderer.setPhase(phase);
            if (phase != KesslerSimulation.Phase.ENDGAME) ImGui.sameLine();
        }
        if (ImGui.button("Accelerate Cascade", pairWidth, 28.0f))
            renderer.setPhase(KesslerSimulation.Phase.ENDGAME);
        ImGui.sameLine();
        if (ImGui.button("Reset Orbit", pairWidth, 28.0f)) renderer.resetOrbit();
    }

    private void focusLastImpact() {
        Camera camera = UIManager.getInstance().getCamera();
        Vector3f impactPosition = renderer == null ? null : renderer.getLastImpactWorldPosition();
        if (camera != null && impactPosition != null) camera.focusAtWorldPoint(impactPosition, 2.6f);
    }

    private static String orbitBand(float altitudeKm) {
        if (altitudeKm < 2_000.0f) return "LEO";
        if (altitudeKm < 35_786.0f) return "MEO";
        return "GEO";
    }

    private void renderDisplayControls() {
        ImGui.separator();
        ImGui.textColored(1.0f, 0.9f, 0.55f, 1.0f, "Display Options");
        SatelliteRenderOptions options = renderer.getRenderOptions();
        showActiveSatellites.set(options.showSatellites());
        showDebris.set(options.showDebris());
        showTrails.set(options.showTrails());
        showImpacts.set(options.showImpactFlashes());
        showShellRings.set(options.showShellRings());
        showLeo.set(options.showLeo());
        showMeo.set(options.showMeo());
        showGeo.set(options.showGeo());

        if (ImGui.checkbox("Active Satellites", showActiveSatellites))
            options.setShowSatellites(showActiveSatellites.get());
        if (ImGui.checkbox("Debris Objects", showDebris)) options.setShowDebris(showDebris.get());
        if (ImGui.checkbox("Orbital Trails", showTrails)) options.setShowTrails(showTrails.get());
        if (ImGui.checkbox("Impact Flashes", showImpacts)) options.setShowImpactFlashes(showImpacts.get());
        if (ImGui.checkbox("Shell Rings", showShellRings)) options.setShowShellRings(showShellRings.get());

        float rowWidth = ImGui.getContentRegionAvailX();
        if (ImGui.checkbox("LEO", showLeo)) options.setShowLeo(showLeo.get());
        ImGui.sameLine();
        if (ImGui.checkbox("MEO", showMeo)) options.setShowMeo(showMeo.get());
        ImGui.sameLine();
        if (ImGui.checkbox("GEO", showGeo)) options.setShowGeo(showGeo.get());
    }

    private void renderHistoricalContext() {
        if (!ImGui.collapsingHeader("Environmental Context & Historical Trend")) return;
        ImGui.pushTextWrapPos(0.0f);
        ImGui.textWrapped("Launch total in the legacy panel: " + String.format("%,d", totalLaunches)
            + " (illustrative counter; no launch catalog is bundled with this project).");
        ImGui.bulletText("Collision risk rises nonlinearly as orbital density increases.");
        ImGui.bulletText("Launch emissions and atmospheric effects are context notes, not inputs to this orbital model.");
        ImGui.textWrapped("The trend chart uses documented illustrative milestone indices because this repository contains no Space-Track or ESA DISCOS catalog.");
        ImGui.popTextWrapPos();
        ImGui.pushTextWrapPos(0.0f);
        ImGui.textWrapped("Space debris threatens active satellites and future missions. Mitigation and responsible disposal reduce long-term risk.");
        ImGui.popTextWrapPos();
    }

    private void renderForecast() {
        KesslerForecastEngine.Forecast forecast = getForecast();
        ImGui.separator();
        ImGui.textColored(0.50f, 0.90f, 0.78f, 1.0f, "Kessler Risk Forecast");
        ImGui.textWrapped(forecast.usedSmileModels()
            ? "Forecast mode: Smile ML trained on synthetic scenarios"
            : forecastEngine.trainingComplete()
                ? "Forecast mode: formula fallback; Smile training did not complete"
                : "Forecast mode: formula fallback; Smile model is training in the background");
        ImGui.pushTextWrapPos(0.0f);
        ImGui.textWrapped("ML projected onset: " + forecast.onsetLabel() + uncertaintySuffix(
            forecast.onsetYear(), forecast.onsetUncertaintyYears()));
        ImGui.textWrapped("ML projected cascade: " + forecast.cascadeLabel() + uncertaintySuffix(
            forecast.cascadeYear(), forecast.cascadeUncertaintyYears()));
        ImGui.textWrapped(String.format("Linear baseline threshold year: %s",
            forecast.linearOnsetYear() > 2100 ? "Not reached by 2100"
                : String.format("%.0f", forecast.linearOnsetYear())));
        ImGui.textWrapped(String.format("Cascade risk: 10-year %.1f%% | 25-year %.1f%%",
            forecast.cascadeProbability10Year() * 100.0,
            forecast.cascadeProbability25Year() * 100.0));
        ImGui.textWrapped(String.format("Density validation: RMSE %.4f | MAE %.4f; tipping holdout: RMSE %.2f yr | MAE %.2f yr",
            forecast.densityRmse(), forecast.densityMae(), forecast.tippingRmse(), forecast.tippingMae()));
        ImGui.popTextWrapPos();
        if (ImGui.collapsingHeader("Model Details")) {
            ImGui.pushTextWrapPos(0.0f);
            ImGui.textWrapped("Provenance: " + forecast.provenance());
            if (forecast.usedSmileModels()) {
                ImGui.textWrapped(String.format("Held-out cascade probability Brier score: %.4f. Training: %d ms.",
                    forecast.tippingBrierScore(), forecast.trainingMillis()));
            } else if (forecastEngine.trainingComplete()) {
                ImGui.textWrapped("Smile training failed; the bounded deterministic formula fallback remains active.");
            } else {
                ImGui.textWrapped("Model training runs in the background; the deterministic formula fallback is active until it finishes.");
            }
            ImGui.textWrapped("This is an illustrative educational scenario model. It is not an operational NASA/ESA prediction and is not calibrated to a live satellite catalog.");
            ImGui.popTextWrapPos();
        }
    }

    private void renderForecastChart(KesslerForecastEngine.Forecast forecast) {
        if (!ImGui.collapsingHeader("ML vs. Linear Density Timeline")) return;
        ImGui.textWrapped("Historical synthetic milestones + Smile nonlinear projection; density index shown on a log scale.");
        float width = Math.max(160.0f, ImGui.getContentRegionAvailX());
        float height = 176.0f;
        float x0 = ImGui.getCursorScreenPosX();
        float y0 = ImGui.getCursorScreenPosY();
        ImGui.dummy(width, height);

        List<KesslerForecastEngine.AnnualProjection> points = forecast.timeline();
        if (points.size() < 2) return;
        double maxLog = Math.log1p(0.0);
        for (KesslerForecastEngine.AnnualProjection point : points)
            maxLog = Math.max(maxLog, Math.log1p(Math.max(point.upperBound(), point.linearDensity())));
        maxLog = Math.max(maxLog, Math.log1p(KesslerForecastEngine.CASCADE_DENSITY) * 1.15);
        float left = x0 + 26.0f, right = x0 + width - 8.0f;
        float top = y0 + 8.0f, bottom = y0 + height - 24.0f;
        ImDrawList draw = ImGui.getWindowDrawList();
        int bg = ImColor.rgba(0.035f, 0.055f, 0.080f, 0.96f);
        int mlColor = ImColor.rgba(0.18f, 0.82f, 0.94f, 1.0f);
        int bandColor = ImColor.rgba(0.14f, 0.67f, 0.82f, 0.14f);
        int linearColor = ImColor.rgba(1.0f, 0.72f, 0.24f, 0.95f);
        int thresholdColor = ImColor.rgba(1.0f, 0.32f, 0.26f, 0.85f);
        int markerColor = ImColor.rgba(0.92f, 0.90f, 0.58f, 0.95f);
        draw.addRectFilled(x0, y0, x0 + width, y0 + height, bg, 4.0f);
        draw.addRect(left, top, right, bottom, ImColor.rgba(0.5f, 0.6f, 0.7f, 0.45f));

        float xScale = (right - left) / (KesslerForecastEngine.LAST_YEAR - KesslerForecastEngine.FIRST_YEAR);
        float yRange = (float) maxLog;
        for (int i = 0; i < points.size() - 1; i++) {
            KesslerForecastEngine.AnnualProjection a = points.get(i);
            KesslerForecastEngine.AnnualProjection b = points.get(i + 1);
            float xa = left + (a.year() - KesslerForecastEngine.FIRST_YEAR) * xScale;
            float xb = left + (b.year() - KesslerForecastEngine.FIRST_YEAR) * xScale;
            float upperY = chartY(top, bottom, yRange, (a.upperBound() + b.upperBound()) * 0.5);
            float lowerY = chartY(top, bottom, yRange, (a.lowerBound() + b.lowerBound()) * 0.5);
            draw.addRectFilled(xa, Math.min(upperY, lowerY), xb, Math.max(upperY, lowerY), bandColor);
            float ya = chartY(top, bottom, yRange, a.nonlinearDensity());
            float yb = chartY(top, bottom, yRange, b.nonlinearDensity());
            draw.addLine(xa, ya, xb, yb, mlColor, 2.0f);
            if ((i & 1) == 0) {
                float linearA = chartY(top, bottom, yRange, a.linearDensity());
                float linearB = chartY(top, bottom, yRange, b.linearDensity());
                draw.addLine(xa, linearA, xb, linearB, linearColor, 1.7f);
            }
        }

        float thresholdY = chartY(top, bottom, yRange, KesslerForecastEngine.CRITICAL_DENSITY);
        for (float x = left; x < right; x += 12.0f)
            draw.addLine(x, thresholdY, Math.min(right, x + 6.0f), thresholdY, thresholdColor, 1.4f);
        float selectedX = left + (forecast.selectedYear() - KesslerForecastEngine.FIRST_YEAR) * xScale;
        draw.addLine(selectedX, top, selectedX, bottom, markerColor, 1.2f);
        if (forecast.onsetYear() <= KesslerForecastEngine.LAST_YEAR) {
            float onsetX = left + (forecast.onsetYear() - KesslerForecastEngine.FIRST_YEAR) * xScale;
            draw.addLine(onsetX, top, onsetX, bottom, ImColor.rgba(0.95f, 0.35f, 0.70f, 0.9f), 1.2f);
        }
        draw.addText(left, bottom + 5.0f, ImColor.rgba(0.72f, 0.78f, 0.85f, 1.0f), "1957");
        draw.addText(right - 30.0f, bottom + 5.0f, ImColor.rgba(0.72f, 0.78f, 0.85f, 1.0f), "2100");
        ImGui.textColored(0.35f, 0.84f, 0.94f, 1.0f, "-- Smile ML");
        ImGui.sameLine();
        ImGui.textColored(1.0f, 0.72f, 0.24f, 1.0f, "- - Linear");
        ImGui.sameLine();
        ImGui.textColored(1.0f, 0.38f, 0.30f, 1.0f, "- - Critical threshold");
    }

    private static float chartY(float top, float bottom, float yRange, double density) {
        double fraction = Math.log1p(Math.max(0.0, density)) / Math.max(1.0e-6, yRange);
        return bottom - (float) Math.max(0.0, Math.min(1.0, fraction)) * (bottom - top);
    }

    private String uncertaintySuffix(int year, int years) {
        if (year > 2100) return "";
        return " (approx. " + (year - years) + "-" + (year + years) + ")";
    }

    private KesslerForecastEngine.Forecast getForecast() {
        if (cachedForecast == null || cachedForecastYear != simulationYear[0]
                || cachedForecastGrowth != growthMultiplier[0]
                || cachedForecastDeorbit != deorbitRate[0]
                || cachedForecastTrainingComplete != forecastEngine.trainingComplete()) {
            cachedForecast = forecastEngine.forecast(simulationYear[0], growthMultiplier[0], deorbitRate[0]);
            cachedForecastYear = simulationYear[0];
            cachedForecastGrowth = growthMultiplier[0];
            cachedForecastDeorbit = deorbitRate[0];
            cachedForecastTrainingComplete = forecastEngine.trainingComplete();
        }
        return cachedForecast;
    }

    public void updateForYear(int year) {
        int yearsElapsed = Math.max(0, year - 1957);
        totalLaunches = Math.min(6380, 100 * yearsElapsed);
    }

    public boolean shouldShowActiveSatellites() { return renderer == null || renderer.getRenderOptions().showSatellites(); }
    public boolean shouldShowDebris() { return renderer == null || renderer.getRenderOptions().showDebris(); }
    public boolean shouldShowOrbits() { return renderer == null || renderer.getRenderOptions().showShellRings(); }
    public int getActiveSatelliteCount() { return renderer == null ? 0 : renderer.getActiveSatelliteCount(); }
    public int getDebrisCount() { return renderer == null ? 0 : renderer.getDebrisCount(); }
}
