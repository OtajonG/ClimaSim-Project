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

    private boolean panelVisible  = false; // starts hidden — shown by UIManager
    private boolean cameraIsFlying = false;
    private boolean pendingFormationStart = false; // set true right before a fly; consumed once the fly completes
    // Current view mode
    private ViewMode viewMode = ViewMode.GLOBAL;
    private int     selectedYear  = 2024;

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
    private final LocationInsightPanel insightPanel;

    public ThreeViewPanel(ClimateParticleVisualizer visualizer,
                          Globe globe, Camera camera) {
        this.locationManager = LocationManager.getInstance();
        this.visualizer      = visualizer;
        this.globe           = globe;
        this.camera          = camera;
        this.insightPanel    = new LocationInsightPanel(visualizer);
    }

    /** Called by UIManager when a particle layer activates */
    public void onLayerActivated(String layerName) {
        this.activeLayerName      = layerName;
        this.panelVisible         = true;
        this.selectedLocationName = null;
        this.viewMode             = ViewMode.GLOBAL;
        locationManager.setViewMode(ViewMode.GLOBAL);
        // ✅ Reset to global mode when new layer opens
        if (visualizer != null) {
            visualizer.setViewMode(ClimateParticleVisualizer.ViewMode.GLOBAL);
            visualizer.setActiveLocation(null);
            visualizer.endFormation();
        }
        System.out.println("ThreeViewPanel opened for layer: " + layerName);
    }

    /** Called by UIManager when the Climate Issue panel closes */
    public void onLayerDeactivated() {
        this.activeLayerName  = null;
        this.panelVisible     = false;
        this.selectedLocationName = null;
        locationManager.setViewMode(ViewMode.GLOBAL);
        // ✅ Reset visualizer back to global mode
        if (visualizer != null) {
            visualizer.setViewMode(ClimateParticleVisualizer.ViewMode.GLOBAL);
            visualizer.setActiveLocation(null);
            visualizer.endFormation();
        }
        System.out.println("ThreeViewPanel closed");
    }

    public void selectLocation(DataParticle p) {
        if (p == null) return;
        panelVisible = true;
        viewMode = ViewMode.LOCAL;
        locationManager.setViewMode(ViewMode.LOCAL);
        if (visualizer != null) {
            visualizer.setViewMode(ClimateParticleVisualizer.ViewMode.LOCAL);
            visualizer.setActiveLocation(p.location);
        }
        selectedLocationName = p.location;

        // Always retarget, even mid-flight — Camera.flyToLocation() re-tweens cleanly
        // from wherever the camera currently is (confirmed: it captures live
        // position/yaw/pitch/distance at call time, not a cached start state).
        // The previous guard here dropped the camera retarget whenever a click
        // landed during a prior flight, while the label/particle data switched
        // instantly — that gap is the source of the city/earth mismatch.
        pendingFormationStart = true;
        flyCamera(p.lat, p.lon, 2.2f, 35.0f);

        System.out.println("ThreeViewPanel → LOCAL: " + p.location);
    }

    // =========================================================================
    // RENDER — called every frame from UIManager
    // =========================================================================
    public void render(float deltaTime) {
        if (!panelVisible || visualizer == null) return;
        if (cameraIsFlying && camera != null && !camera.isFlyingToLocation()) {
            cameraIsFlying = false;
            if (pendingFormationStart) {
                pendingFormationStart = false;
                if (visualizer != null) visualizer.startFormation(camera);
            }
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

        insightPanel.render(vpW - 320, 80, 310, 520);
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
            // For emissions — use rating color from particle color directly
            if (p.dataType != null && p.dataType.equals("Country Emissions")) {
                ImGui.pushStyleColor(imgui.flag.ImGuiCol.Text,
                    p.color.x, p.color.y, p.color.z, 1.0f);
            } else {
                pushSeverityColor(p.severity);
            }
            ImGui.text(name);
            ImGui.popStyleColor();
            ImGui.sameLine(180);
            ImGui.textDisabled(p.value);
        }
        ImGui.endChild();

        ImGui.spacing();
        if (ImGui.button("Reset Camera View", 290, 28)) {
            if (visualizer != null) {
                visualizer.clearSelection();
                visualizer.endFormation();
            }
            flyCamera(0, 0, 8.0f, 0.0f);
        }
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
                    if (visualizer != null)
                        visualizer.setActiveContinent(toVisualizerContinent(ALL_CONTINENTS[i]));
                    pendingFormationStart = true;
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
        if (ImGui.button("Fly to " + activeCont, 290, 28)) {
            pendingFormationStart = true;
            flyToContinent(activeCont);
        }
    }
    private ClimateParticleVisualizer.Continent toVisualizerContinent(String name) {
        switch (name) {
            case "North America": return ClimateParticleVisualizer.Continent.NORTH_AMERICA;
            case "South America": return ClimateParticleVisualizer.Continent.SOUTH_AMERICA;
            case "Europe":         return ClimateParticleVisualizer.Continent.EUROPE;
            case "Africa":          return ClimateParticleVisualizer.Continent.AFRICA;
            case "Asia":            return ClimateParticleVisualizer.Continent.ASIA;
            case "Oceania":         return ClimateParticleVisualizer.Continent.OCEANIA;
            case "Arctic":
            case "Antarctic":       return ClimateParticleVisualizer.Continent.POLAR;
            default:                return ClimateParticleVisualizer.Continent.ALL;
        }
    }

    // =========================================================================
    // LOCAL MODE — exact data locations from active particle layer only
    // =========================================================================
    private void renderLocalMode() {
        if (locationNames.isEmpty()) {
            ImGui.textColored(1.0f, 0.7f, 0.3f, 1f, "No data locations loaded.");
            ImGui.textWrapped(
                "Enable a Climate Issue layer first " +
                "(Temperature, Forest, Sea Level, etc.)");
            return;
        }
 
        ImGui.text("Data locations (" + locationNames.size() + "):");
        ImGui.beginChild("local_list", 290, 180, true);
 
        for (int i = 0; i < locationNames.size(); i++) {
            String       name = locationNames.get(i);
            DataParticle p    = locationMap.get(name);
            boolean      isSel = name.equals(selectedLocationName);
 
            pushSeverityColor(p != null ? p.severity : 0.5f);
            ImGui.pushID(i);
            if (ImGui.selectable(name, isSel)) {
                if (!name.equals(selectedLocationName)) {
                    selectedLocationName = name;
                    if (visualizer != null)
                        visualizer.setActiveLocation(name);
                        visualizer.selectParticle(p);
                    if (p != null) {
                        // ── FIX 3: Smart angled close-up camera ──────────────
                        // distance=2.2 puts us close enough to see city detail.
                        // angle=35° tilts the camera so we look down from the side
                        // — the user sees the city marker, surrounding terrain,
                        // and particles all in one view.
                        pendingFormationStart = true;
                        flyCamera(p.lat, p.lon, 2.2f, 35.0f);
                    }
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
 
        // ── Selected location detail panel ────────────────────────────────────
        ImGui.separator();
        if (selectedLocationName != null) {
            DataParticle p = locationMap.get(selectedLocationName);
            if (p != null) {
                ImGui.textColored(0.4f, 0.9f, 1.0f, 1f, selectedLocationName);
 
                // Coordinates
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
                // ── Emissions-specific enriched display ──────────────────────────────────
                if (p.dataType != null && p.dataType.equals("Country Emissions")) {
                    renderEmissionsDetail(p);
                } else {
                    ImGui.textWrapped(p.description);
                }
                ImGui.spacing();
 
                // Three camera presets the user can switch between
                if (ImGui.button("Close View", 93, 26)) {
                    // Very close, steep angle — see the particles right above city
                    flyCamera(p.lat, p.lon, 1.6f, 20.0f);
                }
                ImGui.sameLine();
                if (ImGui.button("Angled", 93, 26)) {
                    // Default: good balance of context and detail
                    flyCamera(p.lat, p.lon, 2.2f, 35.0f);
                }
                ImGui.sameLine();
                if (ImGui.button("Pull Back", 93, 26)) {
                    // Show surrounding region
                    flyCamera(p.lat, p.lon, 4.0f, 45.0f);
                }
            }
        } else {
            ImGui.textColored(0.6f, 0.6f, 0.6f, 1f,
                "Click a location above to fly there");
        }
    }
    private void renderEmissionsDetail(DataParticle p) {
        // Parse CAT rating from description — it's already in p.description
        // Format: "CountryName (year)\nRating: X\nEmissions: Y MtCO2e/year\nGap: Z\n\nSource:..."
        ImGui.spacing();

        // Emissions value — already in p.value as "X.X MtCO2e"
        ImGui.text("Emissions: ");
        ImGui.sameLine();
        ImGui.pushStyleColor(ImGuiCol.Text, p.color.x, p.color.y, p.color.z, 1.0f);
        ImGui.text(p.value + " / year");
        ImGui.popStyleColor();

        // CAT rating bar — color matches particle color
        ImGui.spacing();
        ImGui.text("CAT Rating:");
        ImGui.sameLine();
        ImGui.pushStyleColor(ImGuiCol.Text, p.color.x, p.color.y, p.color.z, 1.0f);
        ImGui.text(extractRating(p.description));
        ImGui.popStyleColor();

        // Severity bar
        pushSeverityBarColor(p.severity);
        ImGui.progressBar(p.severity, 290, 10);
        ImGui.popStyleColor();

        ImGui.spacing();
        ImGui.textWrapped(p.description);

        ImGui.spacing();
        // Solutions button — filtered by emissions issue
        ImGui.pushStyleColor(ImGuiCol.Button, 0.1f, 0.6f, 0.3f, 1.0f);
        if (ImGui.button("View Solutions for " + p.location, 290, 30)) {
            onViewSolutionsClicked(p);
        }
        ImGui.popStyleColor();
    }

    private String extractRating(String description) {
        // description contains "Rating: X\n"
        if (description == null) return "Unknown";
        int idx = description.indexOf("Rating: ");
        if (idx < 0) return "Unknown";
        int end = description.indexOf('\n', idx);
        return end > 0 ? description.substring(idx + 8, end).trim()
                    : description.substring(idx + 8).trim();
    }

    private void onViewSolutionsClicked(DataParticle p) {
        String countryCode = null;
        if (p.dataType != null && p.dataType.equals("Country Emissions")) {
            countryCode = com.climasim.data.DataManager.getInstance()
                .getCountryEmissions().values().stream()
                .filter(ce -> ce.getCountryName().equalsIgnoreCase(p.location))
                .map(com.climasim.data.models.CountryEmissions::getCountryCode)
                .findFirst().orElse(null);
        }
        com.climasim.ui.UIManager.getInstance()
            .showSolutionsForIssue(p.dataType, p.location, countryCode);
        System.out.println("Solutions requested: " + p.dataType + " / " + p.location);
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    /** Rebuild location map from live particle data */
    private void rebuildLocationList() {
        List<DataParticle> active = visualizer.getAllActiveParticlesUnfiltered();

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
            if (continentLabelForParticle(p).equals(continent))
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

    private void renderModeButton(String label, ViewMode mode) {
        boolean active = viewMode == mode;
        if (active) ImGui.pushStyleColor(ImGuiCol.Button, 0.2f, 0.5f, 0.8f, 1f);
        if (ImGui.button(label, 93, 26)) {
            if (mode != viewMode) {
                locationManager.setViewMode(mode);
                viewMode = mode;
                //  Tell visualizer which view mode — controls particle filtering
                switch (mode) {
                    case GLOBAL:
                        if (visualizer != null) {
                            visualizer.setViewMode(ClimateParticleVisualizer.ViewMode.GLOBAL);
                            visualizer.setActiveLocation(null);
                            visualizer.setActiveContinent(ClimateParticleVisualizer.Continent.ALL);
                            visualizer.endFormation();
                        }
                        flyCamera(0, 0, 8.0f, 0.0f);
                        break;
                    case CONTINENTAL:
                        if (visualizer != null) {
                            visualizer.setViewMode(ClimateParticleVisualizer.ViewMode.CONTINENTAL);
                            visualizer.setActiveContinent(toVisualizerContinent(ALL_CONTINENTS[selectedContinentIndex]));
                        }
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
        cameraIsFlying = true;
        camera.flyToLocation(lat, lon, dist, angle, globe.getModelMatrix());
    }

    private void flyToContinent(String continent) {
        if (visualizer != null) visualizer.clearSelection();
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
        org.joml.Vector3f c = com.climasim.visualization.ClimateColorScale.severityToRGB(severity);
        ImGui.pushStyleColor(ImGuiCol.Text, c.x, c.y, c.z, 1.0f);
    }
    private void pushSeverityBarColor(float severity) {
        org.joml.Vector3f c = com.climasim.visualization.ClimateColorScale.severityToRGB(severity);
        ImGui.pushStyleColor(ImGuiCol.PlotHistogram, c.x, c.y, c.z, 1f);
    }

    private String formatLayerName(String layer) {
        switch (layer) {
            case "temperature": case "global_warming":  return "Temperature";
            case "forest":      case "deforestation":   return "Deforestation";
            case "sea_level":                           return "Sea Level Rise";
            case "disasters":   case "extreme_weather": return "Extreme Weather";
            case "co2":         case "ocean_acid":      return "CO2 Emissions";
            case "ocean_ph":                            return "Ocean Acidification";
            case "arctic_ice": return "Arctic Ice";
            case "emissions":  return "Country Emissions (CAT)";
            default:           return layer;
        }
    }

    public void setVisible(boolean v) { panelVisible = v; }
    public boolean isVisible()        { return panelVisible; }
    public int getSelectedYear()      { return selectedYear; }
    public ViewMode getViewMode() { return viewMode; }
    public void setSelectedYear(int y){ this.selectedYear = y; }
}