package com.climasim.ui.panels;

import com.climasim.core.Camera;
import com.climasim.globe.Globe;
import com.climasim.state.StateManager;
import com.climasim.visualization.ClimateParticleVisualizer;
import com.climasim.visualization.ClimateParticleVisualizer.Continent;
import com.climasim.visualization.ClimateParticleVisualizer.DataParticle;
import com.climasim.visualization.ClimateParticleVisualizer.LocationCluster;
import com.climasim.visualization.ClimateParticleVisualizer.ViewMode;

import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiCond;
import imgui.flag.ImGuiWindowFlags;
import imgui.type.ImInt;

import java.util.List;

/**
 * DATA LAYERS PANEL — v2
 *
 * Three view modes:
 *   GLOBAL      — all locations on the globe
 *   CONTINENTAL — filter by continent, shows grouped counts
 *   LOCAL       — select one location, full detail + narration hint
 *
 * Layer toggles: Temperature, Forest, Sea Level, Disasters, CO2, Ocean pH
 * Year slider connected to StateManager
 */
public class DataLayersPanel {

    private ClimateParticleVisualizer visualizer;
    private Globe                     globe;
    private Camera                    camera; // ✅ NEW: Added Camera
    private ImInt                     selectedYear  = new ImInt(2024);
    private boolean                   autoPlay      = false;
    private float                     autoPlayTimer = 0.0f;
    private static final float        AUTO_PLAY_SPEED = 0.5f;

    // View mode state
    private int    viewModeIndex      = 0; 
    private int    continentIndex     = 0; 
    private int    selectedLocIndex   = -1; 
    private List<String> locationNames = new java.util.ArrayList<>();

    private static final String[] VIEW_MODE_LABELS = {"Global", "Continental", "Local"};
    private static final String[] CONTINENT_NAMES  = {
        "All", "North America", "South America", "Europe",
        "Africa", "Asia", "Oceania", "Polar"
    };
    private static final Continent[] CONTINENT_VALUES = {
        Continent.ALL, Continent.NORTH_AMERICA, Continent.SOUTH_AMERICA,
        Continent.EUROPE, Continent.AFRICA, Continent.ASIA,
        Continent.OCEANIA, Continent.POLAR
    };

    // ✅ FIXED CONSTRUCTOR
    public DataLayersPanel(ClimateParticleVisualizer visualizer, Globe globe, Camera camera) {
        this.visualizer = visualizer;
        this.globe      = globe;
        this.camera     = camera; 
        StateManager.getInstance().addYearChangeListener(this::onYearChanged);
    }

    private void onYearChanged(int newYear) {
        if (visualizer != null) {
            selectedYear.set(newYear);
            visualizer.updateForYear(newYear);
        }
    }

    // =========================================================================
    // MAIN RENDER
    // =========================================================================
    public void render(float deltaTime) {
        if (visualizer == null) return;

        // Auto-play
        if (autoPlay) {
            autoPlayTimer += deltaTime;
            if (autoPlayTimer >= AUTO_PLAY_SPEED) {
                autoPlayTimer = 0.0f;
                int next = selectedYear.get() + 1;
                if (next > 2100) next = 1980;
                selectedYear.set(next);
                StateManager.getInstance().setSelectedYear(next);
            }
        }

        renderControlPanel();
        renderInfoPanel();
    }

    // =========================================================================
    // CONTROL PANEL
    // =========================================================================
    private void renderControlPanel() {
        ImGui.setNextWindowPos(10, 10, ImGuiCond.FirstUseEver);
        ImGui.setNextWindowSize(370, 580);
        ImGui.setNextWindowBgAlpha(0.93f);

        if (!ImGui.begin("Climate Data Layers")) { ImGui.end(); return; }

        // ── Year slider ───────────────────────────────────────────────────────
        ImGui.pushStyleColor(ImGuiCol.Text, 0.4f, 0.8f, 1.0f, 1.0f);
        ImGui.text("Timeline  1980 - 2100");
        ImGui.popStyleColor();
        ImGui.separator();

        if (ImGui.sliderInt("##year", selectedYear.getData(), 1980, 2100)) {
            int yr = selectedYear.get();
            StateManager.getInstance().setSelectedYear(yr);
            autoPlay = false;
        }
        ImGui.text("Year: " + selectedYear.get()
            + (selectedYear.get() > 2024 ? "  [ML projection]" : "  [Real data]"));

        ImGui.spacing();
        if (ImGui.button(autoPlay ? "Pause" : "Play", 70, 28)) autoPlay = !autoPlay;
        ImGui.sameLine();
        if (ImGui.button("1980", 55, 28)) { selectedYear.set(1980); StateManager.getInstance().setSelectedYear(1980); autoPlay = false; }
        ImGui.sameLine();
        if (ImGui.button("2024", 55, 28)) { selectedYear.set(2024); StateManager.getInstance().setSelectedYear(2024); autoPlay = false; }
        ImGui.sameLine();
        if (ImGui.button("2100", 55, 28)) { selectedYear.set(2100); StateManager.getInstance().setSelectedYear(2100); autoPlay = false; }

        ImGui.spacing();
        ImGui.separator();

        // ── View mode tabs ────────────────────────────────────────────────────
        ImGui.pushStyleColor(ImGuiCol.Text, 1.0f, 0.8f, 0.4f, 1.0f);
        ImGui.text("View Mode");
        ImGui.popStyleColor();

        for (int i = 0; i < VIEW_MODE_LABELS.length; i++) {
            if (i > 0) ImGui.sameLine();
            boolean active = (viewModeIndex == i);
            if (active) ImGui.pushStyleColor(ImGuiCol.Button, 0.2f, 0.5f, 0.8f, 1f);
            if (ImGui.button(VIEW_MODE_LABELS[i], 108, 26)) {
                viewModeIndex = i;
                applyViewMode();
            }
            if (active) ImGui.popStyleColor();
        }

        // Continental sub-selector
        if (viewModeIndex == 1) {
            ImGui.spacing();
            ImGui.text("Continent:");
            ImGui.setNextItemWidth(340);
            if (ImGui.beginCombo("##continent", CONTINENT_NAMES[continentIndex])) {
                for (int i = 0; i < CONTINENT_NAMES.length; i++) {
                    boolean sel = (continentIndex == i);
                    if (ImGui.selectable(CONTINENT_NAMES[i], sel)) {
                        continentIndex = i;
                        visualizer.setActiveContinent(CONTINENT_VALUES[i]);
                    }
                    if (sel) ImGui.setItemDefaultFocus();
                }
                ImGui.endCombo();
            }
        }

        // Local location list
        if (viewModeIndex == 2) {
            ImGui.spacing();
            ImGui.text("Select location:");
            locationNames = visualizer.getActiveLocationNames();
            ImGui.setNextWindowSize(340, 120);
            if (ImGui.beginListBox("##locations", 340, 110)) {
                for (int i = 0; i < locationNames.size(); i++) {
                    boolean sel = (selectedLocIndex == i);
                    if (ImGui.selectable(locationNames.get(i), sel)) {
                        selectedLocIndex = i;
                        visualizer.setActiveLocation(locationNames.get(i));
                    }
                }
                ImGui.endListBox();
            }
        }

        ImGui.spacing();
        ImGui.separator();

        // ── Data Layers ───────────────────────────────────────────────────────
        ImGui.pushStyleColor(ImGuiCol.Text, 0.4f, 1.0f, 0.8f, 1.0f);
        ImGui.text("Data Layers");
        ImGui.popStyleColor();
        ImGui.separator();

        renderLayerToggle("Temperature Anomaly", visualizer.isShowingTemperature(),
            (v) -> { visualizer.setShowTemperature(v); if (v) visualizer.updateForYear(selectedYear.get()); });

        renderLayerToggle("Deforestation",        visualizer.isShowingForest(),
            (v) -> { visualizer.setShowForest(v);       if (v) visualizer.updateForYear(selectedYear.get()); });

        renderLayerToggle("Sea Level Rise",        visualizer.isShowingSeaLevel(),
            (v) -> { visualizer.setShowSeaLevel(v);     if (v) visualizer.updateForYear(selectedYear.get()); });

        renderLayerToggle("Extreme Weather",       visualizer.isShowingDisasters(),
            (v) -> { visualizer.setShowDisasters(v);    if (v) visualizer.updateForYear(selectedYear.get()); });

        renderLayerToggle("CO2 Emissions",         visualizer.isShowingCO2(),
            (v) -> { visualizer.setShowCO2(v);          if (v) visualizer.updateForYear(selectedYear.get()); });

        renderLayerToggle("Ocean Acidification",   visualizer.isShowingOceanPH(),
            (v) -> { visualizer.setShowOceanPH(v);      if (v) visualizer.updateForYear(selectedYear.get()); });

        ImGui.spacing();
        ImGui.separator();

        // ── Stats ─────────────────────────────────────────────────────────────
        int active = getActiveLayerCount();
        int ptcls  = visualizer.getActiveParticles().size();
        ImGui.text("Active layers: " + active + " / 6");
        ImGui.text("Visible particles: " + ptcls);

        if (visualizer.isAnyLayerActive()) {
            ImGui.spacing();
            ImGui.pushStyleColor(ImGuiCol.Text, 0.4f, 1.0f, 0.4f, 1.0f);
            ImGui.text("Click a dot on the globe for details");
            ImGui.popStyleColor();
        }

        // Earth rotation hint
        ImGui.spacing();
        if (visualizer.isAnyLayerActive()) {
            ImGui.textColored(0.4f, 1.0f, 0.4f, 1f, "Earth rotation paused");
            ImGui.textDisabled("Drag to rotate manually");
        } else {
            ImGui.textColored(1.0f, 1.0f, 0.4f, 1f, "Earth auto-rotating");
        }

        ImGui.end();
    }

    // =========================================================================
    // INFO PANEL — shown for selected / hovered particle
    // =========================================================================
    private void renderInfoPanel() {
        DataParticle display = visualizer.getSelectedParticle();
        if (display == null) display = visualizer.getHoveredParticle();
        if (display == null) return;

        float vpW = ImGui.getMainViewport().getWorkSizeX();
        float vpH = ImGui.getMainViewport().getWorkSizeY();

        ImGui.setNextWindowPos(vpW - 430, vpH - 270);
        ImGui.setNextWindowSize(420, 260);

        String title = visualizer.getSelectedParticle() != null
            ? "Selected: " + display.location
            : display.location;

        if (ImGui.begin(title,
                ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove)) {

            ImGui.pushStyleColor(ImGuiCol.Text, 1.0f, 0.8f, 0.3f, 1.0f);
            ImGui.text(display.location);
            ImGui.popStyleColor();

            ImGui.textDisabled(String.format("%.2f %s  %.2f %s",
                Math.abs(display.lat), display.lat >= 0 ? "N" : "S",
                Math.abs(display.lon), display.lon >= 0 ? "E" : "W"));

            ImGui.separator();
            ImGui.text("Type: " + display.dataType);

            ImGui.pushStyleColor(ImGuiCol.Text, 0.4f, 1.0f, 0.4f, 1f);
            ImGui.text("Value: " + display.value);
            ImGui.popStyleColor();

            // Severity bar
            ImGui.text("Severity:");
            ImGui.sameLine();
            float sev = display.severity;
            if (sev > 0.7f) ImGui.pushStyleColor(ImGuiCol.PlotHistogram, 1f, 0.2f, 0.2f, 1f);
            else if (sev > 0.4f) ImGui.pushStyleColor(ImGuiCol.PlotHistogram, 1f, 0.6f, 0.1f, 1f);
            else ImGui.pushStyleColor(ImGuiCol.PlotHistogram, 0.2f, 0.8f, 0.2f, 1f);
            ImGui.progressBar(sev, 200, 14);
            ImGui.popStyleColor();

            ImGui.spacing();
            ImGui.textWrapped(display.description);
            ImGui.separator();

            if (visualizer.getSelectedParticle() != null) {
                if (ImGui.button("Close", 100, 26))
                    visualizer.clearSelection();
                ImGui.sameLine();
                if (ImGui.button("Focus view", 120, 26)) {
                    visualizer.setViewMode(ViewMode.LOCAL);
                    visualizer.setActiveLocation(display.location);
                    viewModeIndex = 2;
                }
            } else {
                ImGui.textDisabled("Click to pin this location");
            }
        }
        ImGui.end();
    }

    // =========================================================================
    // HELPERS
    // =========================================================================
    private void renderLayerToggle(String label, boolean current,
                                   java.util.function.Consumer<Boolean> setter) {
        if (ImGui.checkbox(label, current)) setter.accept(!current);
    }

    private void applyViewMode() {
        switch (viewModeIndex) {
            case 0:
                visualizer.setViewMode(ViewMode.GLOBAL);
                break;
            case 1:
                visualizer.setViewMode(ViewMode.CONTINENTAL);
                visualizer.setActiveContinent(CONTINENT_VALUES[continentIndex]);
                break;
            case 2:
                visualizer.setViewMode(ViewMode.LOCAL);
                if (selectedLocIndex >= 0 && selectedLocIndex < locationNames.size())
                    visualizer.setActiveLocation(locationNames.get(selectedLocIndex));
                break;
        }
    }

    private int getActiveLayerCount() {
        int c = 0;
        if (visualizer.isShowingTemperature()) c++;
        if (visualizer.isShowingForest())      c++;
        if (visualizer.isShowingSeaLevel())    c++;
        if (visualizer.isShowingDisasters())   c++;
        if (visualizer.isShowingCO2())         c++;
        if (visualizer.isShowingOceanPH())     c++;
        return c;
    }

    public int     getSelectedYear()             { return selectedYear.get(); }
    public boolean shouldPauseEarthRotation()    { return visualizer != null && visualizer.isAnyLayerActive(); }
}