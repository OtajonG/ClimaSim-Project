package com.climasim.ui.panels;

import com.climasim.core.LocationManager;
import com.climasim.core.LocationManager.ViewMode;
import com.climasim.visualization.ClimateParticleVisualizer;
import com.climasim.visualization.ClimateParticleVisualizer.DataParticle;
import com.climasim.globe.Globe;
import com.climasim.core.Camera;

import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiWindowFlags;
import imgui.type.ImInt;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * THREE VIEW PANEL — v3
 *
 * - Opens automatically when any Climate Issue particle layer activates
 * - Closes when the Climate Issue panel closes
 * - Positioned on the RIGHT side of the screen
 * - LOCAL: shows only real data locations from the active particle layer
 * - CONTINENTAL: always shows ALL 8 continents regardless of data
 * - GLOBAL: overview of all active locations
 */
public class ThreeViewPanel {

    private final LocationManager           locationManager;
    private final ClimateParticleVisualizer visualizer;
    private final Globe                     globe;
    private final Camera                    camera;

    private int     selectedYear  = 2024;
    private boolean panelVisible  = false; // starts hidden — shown by UIManager
    private boolean cameraIsFlying = false;
    // Current view mode
    private ViewMode viewMode = ViewMode.GLOBAL;

    // ALL 8 continents — always shown in continental mode
    private static final String[] ALL_CONTINENTS = {
        "North America", "South America", "Europe", "Africa",
        "Asia", "Oceania", "Arctic", "Antarctic"
    };
    private int selectedContinentIndex = 0;

    // Dynamic location data from active particles
    private final Map<String, DataParticle> locationMap  = new LinkedHashMap<>();
    private final List<String>             locationNames = new ArrayList<>();
    private String selectedLocationName = null;

    // ── Active layer name — set by UIManager ──────────────────────────────────
    private String activeLayerName = null;

    public ThreeViewPanel(ClimateParticleVisualizer visualizer,
                          Globe globe, Camera camera) {
        this.locationManager = LocationManager.getInstance();
        this.visualizer      = visualizer;
        this.globe           = globe;
        this.camera          = camera;
    }

    /** Called by UIManager when a particle layer activates */
    public void onLayerActivated(String layerName) {
        this.activeLayerName      = layerName;
        this.panelVisible         = true;
        this.selectedLocationName = null;
        this.viewMode             = ViewMode.GLOBAL;
        // ✅ Reset to global mode when new layer opens
        if (visualizer != null) {
            visualizer.setViewMode(ClimateParticleVisualizer.ViewMode.GLOBAL);
            visualizer.setActiveLocation(null);
        }
        System.out.println("ThreeViewPanel opened for layer: " + layerName);
    }

    /** Called by UIManager when the Climate Issue panel closes */
    public void onLayerDeactivated() {
        this.activeLayerName  = null;
        this.panelVisible     = false;
        this.selectedLocationName = null;
        // ✅ Reset visualizer back to global mode
        if (visualizer != null) {
            visualizer.setViewMode(ClimateParticleVisualizer.ViewMode.GLOBAL);
            visualizer.setActiveLocation(null);
        }
        System.out.println("ThreeViewPanel closed");
    }

    // =========================================================================
    // RENDER — called every frame from UIManager
    // =========================================================================
    public void render(float deltaTime) {
        if (!panelVisible || visualizer == null) return;
        if (cameraIsFlying && camera != null && !camera.isFlyingToLocation()) {
            cameraIsFlying = false;
        }
        // Rebuild location list from live particle data every frame
        rebuildLocationList();

        float vpW = ImGui.getMainViewport().getWorkSizeX();

        ImGui.setNextWindowPos(vpW - 320, 80);
        ImGui.setNextWindowSize(310, 520);
        ImGui.setNextWindowBgAlpha(0.93f);

        if (!ImGui.begin("Climate Explorer", ImGuiWindowFlags.NoResize)) {
            ImGui.end();
            return;
        }

        // Layer label
        if (activeLayerName != null) {
            ImGui.textColored(0.4f, 0.9f, 1.0f, 1f,
                "Layer: " + formatLayerName(activeLayerName));
            ImGui.separator();
        }

        // ── View mode buttons ─────────────────────────────────────────────────
        renderModeButton("Global",      ViewMode.GLOBAL);
        ImGui.sameLine();
        renderModeButton("Continental", ViewMode.CONTINENTAL);
        ImGui.sameLine();
        renderModeButton("Local",       ViewMode.LOCAL);
        ImGui.spacing();
        ImGui.separator();

        // ── Content ───────────────────────────────────────────────────────────
        switch (viewMode) {
            case GLOBAL:       renderGlobalMode();       break;
            case CONTINENTAL:  renderContinentalMode();  break;
            case LOCAL:        renderLocalMode();        break;
        }

        ImGui.end();
    }

    // =========================================================================
    // GLOBAL MODE
    // =========================================================================
    private void renderGlobalMode() {
        ImGui.text("All data locations: " + locationNames.size());
        ImGui.spacing();

        if (locationNames.isEmpty()) {
            ImGui.textColored(1.0f, 0.7f, 0.3f, 1f,
                "No particle data loaded yet.");
            return;
        }

        ImGui.beginChild("global_locs", 290, 280, true);
        for (String name : locationNames) {
            DataParticle p = locationMap.get(name);
            if (p == null) continue;
            pushSeverityColor(p.severity);
            ImGui.text(name);
            ImGui.popStyleColor();
            ImGui.sameLine(200);
            ImGui.textDisabled(p.value);
        }
        ImGui.endChild();

        ImGui.spacing();
        if (ImGui.button("Reset Camera View", 290, 28))
            flyCamera(0, 0, 8.0f, 0.0f);
    }

    // =========================================================================
    // CONTINENTAL MODE — always shows ALL 8 continents
    // =========================================================================
    private void renderContinentalMode() {
        ImGui.text("Select continent:");
        ImGui.setNextItemWidth(290);

        if (ImGui.beginCombo("##cont", ALL_CONTINENTS[selectedContinentIndex])) {
            for (int i = 0; i < ALL_CONTINENTS.length; i++) {
                boolean sel = selectedContinentIndex == i;
                if (ImGui.selectable(ALL_CONTINENTS[i], sel)) {
                    selectedContinentIndex = i;
                    flyToContinent(ALL_CONTINENTS[i]);
                }
                if (sel) ImGui.setItemDefaultFocus();
            }
            ImGui.endCombo();
        }

        ImGui.spacing();
        String activeCont = ALL_CONTINENTS[selectedContinentIndex];

        // Filter particle locations by continent
        List<String> locsInCont = getLocationsForContinent(activeCont);
        ImGui.text("Data locations in " + activeCont + ": " + locsInCont.size());
        ImGui.spacing();

        ImGui.beginChild("cont_locs", 290, 220, true);
        if (locsInCont.isEmpty()) {
            ImGui.textColored(0.6f, 0.6f, 0.6f, 1f,
                "No data for this continent");
            ImGui.textColored(0.5f, 0.5f, 0.5f, 1f,
                "in the active layer.");
        } else {
            for (String name : locsInCont) {
                DataParticle p = locationMap.get(name);
                if (p == null) continue;
                pushSeverityColor(p.severity);
                ImGui.text(name);
                ImGui.popStyleColor();
                ImGui.sameLine(180);
                ImGui.textDisabled(p.value);
            }
        }
        ImGui.endChild();

        ImGui.spacing();
        if (ImGui.button("Fly to " + activeCont, 290, 28))
            flyToContinent(activeCont);
    }

    // =========================================================================
    // LOCAL MODE — exact data locations from active particle layer only
    // =========================================================================
    private void renderLocalMode() {
        if (locationNames.isEmpty()) {
            ImGui.textColored(1.0f, 0.7f, 0.3f, 1f, "No data locations loaded.");
            ImGui.textWrapped(
                "Make sure a Climate Issue layer is active " +
                "(Temperature, Forest, Sea Level, etc.)");
            return;
        }

        ImGui.text("Data locations (" + locationNames.size() + "):");
        ImGui.beginChild("local_list", 290, 200, true);

        for (int i = 0; i < locationNames.size(); i++) {
            String       name = locationNames.get(i);
            DataParticle p    = locationMap.get(name);
            boolean      isSel = name.equals(selectedLocationName);

            pushSeverityColor(p != null ? p.severity : 0.5f);
            ImGui.pushID(i);
            if (ImGui.selectable(name, isSel)) {
                if (!name.equals(selectedLocationName)) {
                    selectedLocationName = name;
                    // ✅ Tell visualizer to filter to this location only
                    if (visualizer != null) {
                        visualizer.setActiveLocation(name);
                    }
                    if (p != null && !cameraIsFlying) flyCamera(p.lat, p.lon, 2.5f, 20.0f);
                }
            }
            ImGui.popID();
            ImGui.popStyleColor();

            if (p != null) {
                ImGui.sameLine(180);
                ImGui.textDisabled(p.value);
            }
        }
        ImGui.endChild();

        // ── Selected location detail ──────────────────────────────────────────
        ImGui.separator();
        if (selectedLocationName != null) {
            DataParticle p = locationMap.get(selectedLocationName);
            if (p != null) {
                ImGui.textColored(0.4f, 0.9f, 1.0f, 1f, selectedLocationName);
                ImGui.textDisabled(String.format("%.2f%s  %.2f%s",
                    Math.abs(p.lat), p.lat >= 0 ? "N" : "S",
                    Math.abs(p.lon), p.lon >= 0 ? "E" : "W"));
                ImGui.text("Type: " + p.dataType);

                pushSeverityColor(p.severity);
                ImGui.text("Value: " + p.value);
                ImGui.popStyleColor();

                // Severity bar
                pushSeverityBarColor(p.severity);
                ImGui.progressBar(p.severity, 290, 10);
                ImGui.popStyleColor();

                ImGui.spacing();
                ImGui.textWrapped(p.description);
                ImGui.spacing();

                if (ImGui.button("Fly Close", 140, 28))
                    flyCamera(p.lat, p.lon, 1.5f, 8.0f);
                ImGui.sameLine();
                if (ImGui.button("Pull Back", 140, 28))
                    flyCamera(p.lat, p.lon, 4.5f, 30.0f);
            }
        } else {
            ImGui.textColored(0.6f, 0.6f, 0.6f, 1f,
                "Click a location to select it");
        }
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    /** Rebuild location map from live particle data */
    private void rebuildLocationList() {
        List<DataParticle> active = visualizer.getActiveParticles();

        locationMap.clear();
        for (DataParticle p : active) {
            locationMap.putIfAbsent(p.location, p);
        }

        locationNames.clear();
        locationNames.addAll(locationMap.keySet());

        // Keep selection valid
        if (selectedLocationName != null
                && !locationMap.containsKey(selectedLocationName)) {
            selectedLocationName = null;
        }
    }

    /** Get locations filtered by continent name */
    private List<String> getLocationsForContinent(String continent) {
        List<String> result = new ArrayList<>();
        for (String name : locationNames) {
            DataParticle p = locationMap.get(name);
            if (p == null) continue;
            if (continentLabel(p.continent).equals(continent))
                result.add(name);
        }
        return result;
    }

    private String continentLabel(ClimateParticleVisualizer.Continent c) {
        if (c == null) return "Other";
        switch (c) {
            case NORTH_AMERICA: return "North America";
            case SOUTH_AMERICA: return "South America";
            case EUROPE:        return "Europe";
            case AFRICA:        return "Africa";
            case ASIA:          return "Asia";
            case OCEANIA:       return "Oceania";
            case POLAR:
                // Differentiate Arctic vs Antarctic by lat of first particle
                // (stored in the DataParticle — positive lat = Arctic)
                return "Arctic"; // default; Antarctic handled by lat check below
            default:            return "Other";
        }
    }

    /** Override for polar — split into Arctic/Antarctic by latitude */
    private String continentLabelForParticle(DataParticle p) {
        if (p.continent == ClimateParticleVisualizer.Continent.POLAR) {
            return p.lat >= 0 ? "Arctic" : "Antarctic";
        }
        return continentLabel(p.continent);
    }

    /** Get locations filtered by continent — polar-aware */
    private List<String> getLocationsForContinentPolarAware(String continent) {
        List<String> result = new ArrayList<>();
        for (String name : locationNames) {
            DataParticle p = locationMap.get(name);
            if (p == null) continue;
            if (continentLabelForParticle(p).equals(continent))
                result.add(name);
        }
        return result;
    }

    private void renderModeButton(String label, ViewMode mode) {
        boolean active = viewMode == mode;
        if (active) ImGui.pushStyleColor(ImGuiCol.Button, 0.2f, 0.5f, 0.8f, 1f);
        if (ImGui.button(label, 93, 26)) {
            if (mode != viewMode) {
                viewMode = mode;
                // ✅ Tell visualizer which view mode — controls particle filtering
                switch (mode) {
                    case GLOBAL:
                        if (visualizer != null) {
                            visualizer.setViewMode(ClimateParticleVisualizer.ViewMode.GLOBAL);
                            visualizer.setActiveLocation(null);
                        }
                        flyCamera(0, 0, 8.0f, 0.0f);
                        break;
                    case CONTINENTAL:
                        if (visualizer != null)
                            visualizer.setViewMode(ClimateParticleVisualizer.ViewMode.CONTINENTAL);
                        break;
                    case LOCAL:
                        if (visualizer != null)
                            visualizer.setViewMode(ClimateParticleVisualizer.ViewMode.LOCAL);
                        break;
                }
            }
        }
        if (active) ImGui.popStyleColor();
    }

    private void flyCamera(float lat, float lon, float dist, float angle) {
        if (camera == null || globe == null) return;
        // Clear previous selection visually before flying to new one
        if (visualizer != null) visualizer.clearSelection();
        cameraIsFlying = true;
        camera.flyToLocation(lat, lon, dist, angle, globe.getModelMatrix());
    }

    private void flyToContinent(String continent) {
        switch (continent) {
            case "North America": flyCamera( 45f, -100f, 4.5f, 25f); break;
            case "South America": flyCamera(-15f,  -60f, 4.5f, 25f); break;
            case "Europe":        flyCamera( 50f,   15f, 4.5f, 25f); break;
            case "Africa":        flyCamera(  5f,   20f, 4.5f, 25f); break;
            case "Asia":          flyCamera( 40f,   95f, 4.5f, 25f); break;
            case "Oceania":       flyCamera(-25f,  135f, 4.5f, 25f); break;
            case "Arctic":        flyCamera( 80f,    0f, 4.5f, 25f); break;
            case "Antarctic":     flyCamera(-80f,    0f, 4.5f, 25f); break;
            default:              flyCamera(  0f,    0f, 8.0f,  0f); break;
        }
    }

    private void pushSeverityColor(float severity) {
        if (severity > 0.7f)
            ImGui.pushStyleColor(ImGuiCol.Text, 1.0f, 0.3f, 0.3f, 1.0f);
        else if (severity > 0.4f)
            ImGui.pushStyleColor(ImGuiCol.Text, 1.0f, 0.7f, 0.2f, 1.0f);
        else
            ImGui.pushStyleColor(ImGuiCol.Text, 0.5f, 0.9f, 0.4f, 1.0f);
    }

    private void pushSeverityBarColor(float severity) {
        if (severity > 0.7f)
            ImGui.pushStyleColor(ImGuiCol.PlotHistogram, 1f, 0.2f, 0.2f, 1f);
        else if (severity > 0.4f)
            ImGui.pushStyleColor(ImGuiCol.PlotHistogram, 1f, 0.6f, 0.1f, 1f);
        else
            ImGui.pushStyleColor(ImGuiCol.PlotHistogram, 0.2f, 0.8f, 0.2f, 1f);
    }

    private String formatLayerName(String layer) {
        switch (layer) {
            case "temperature": case "global_warming":  return "Temperature";
            case "forest":      case "deforestation":   return "Deforestation";
            case "sea_level":                           return "Sea Level Rise";
            case "disasters":   case "extreme_weather": return "Extreme Weather";
            case "co2":         case "ocean_acid":      return "CO2 Emissions";
            case "ocean_ph":                            return "Ocean Acidification";
            case "arctic_ice":                          return "Arctic Ice";
            default:                                    return layer;
        }
    }

    public void setVisible(boolean v) { panelVisible = v; }
    public boolean isVisible()        { return panelVisible; }
    public int getSelectedYear()      { return selectedYear; }
    public void setSelectedYear(int y){ this.selectedYear = y; }
}