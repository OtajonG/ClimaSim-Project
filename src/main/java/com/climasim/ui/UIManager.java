package com.climasim.ui;

import java.util.HashMap;
import java.util.Map;

import static org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_F1;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_F3;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_H;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_CONTROL;
import static org.lwjgl.glfw.GLFW.GLFW_PRESS;
import static org.lwjgl.glfw.GLFW.glfwGetKey;
import static org.lwjgl.glfw.GLFW.glfwSetWindowShouldClose;
import static org.lwjgl.opengl.GL11.glViewport;

import com.climasim.core.Camera;
import com.climasim.globe.Globe;
import com.climasim.state.AppState;
import com.climasim.state.StateManager;
import com.climasim.ui.panels.CelestialObjectsPanel;
import com.climasim.ui.panels.DataLayersPanel;
import com.climasim.ui.panels.DataVisualizationPanel;
import com.climasim.ui.panels.DonationsPanel;
import com.climasim.ui.panels.ImpactVisualizationPanel;
import com.climasim.ui.panels.IssueDeepDivePanel;
import com.climasim.ui.panels.IssueSelectionPanel;
import com.climasim.ui.panels.MainGlobePanel;
import com.climasim.ui.panels.PlanetViewPanel;
import com.climasim.ui.panels.PolarIcePanel;
import com.climasim.ui.panels.SatellitePollutionPanel;
import com.climasim.ui.panels.SettingsPanel;
import com.climasim.ui.panels.SolutionsPanel;
import com.climasim.ui.panels.TemperatureVisualizationPanel;
import com.climasim.ui.panels.ThreeViewPanel;
import com.climasim.ui.panels.VisualizationControlPanel;
import com.climasim.ui.panels.WelcomePanel;
import com.climasim.visualization.ClimateParticleVisualizer;

import imgui.ImGui;
import imgui.ImGuiIO;
import imgui.flag.ImGuiConfigFlags;
import imgui.gl3.ImGuiImplGl3;
import imgui.glfw.ImGuiImplGlfw;
import imgui.type.ImBoolean;

public class UIManager {
    private static UIManager instance;

    private ImGuiImplGlfw imGuiGlfw;
    private ImGuiImplGl3  imGuiGl3;
    private long    window;
    private boolean initialized = false;

    private String activePanelName = null;

    // Panels
    private WelcomePanel                  welcomePanel;
    private MainGlobePanel                mainGlobePanel;
    private IssueSelectionPanel           issueSelectionPanel;
    private IssueDeepDivePanel            issueDeepDivePanel;
    private DataVisualizationPanel        dataVisualizationPanel;
    private SolutionsPanel                solutionsPanel;
    private ImpactVisualizationPanel      impactVisualizationPanel;
    private TimelineSimulationPanel       timelineSimulationPanel;
    private DonationsPanel                donationsPanel;
    private SettingsPanel                 settingsPanel;
    private TemperatureVisualizationPanel temperatureVisualizationPanel;
    private CelestialObjectsPanel         celestialObjectsPanel;
    private SatellitePollutionPanel       satellitePollutionPanel;
    private VisualizationControlPanel     visualizationControlPanel;
    private PolarIcePanel                 polarIcePanel;
    private DataLayersPanel               dataLayersPanel;
    private PlanetViewPanel               planetViewPanel;
    // Add with other panel fields
    private ThreeViewPanel threeViewPanel;
    // Add with other fields
    private ClimateParticleVisualizer particleVisualizer;
    private Globe globe;
    private Camera camera;
    // UI state
    private boolean showDemoWindow       = false;
    private boolean showFPSOverlay       = false;
    private float   deltaTime            = 0.0f;
    private int     frameCount           = 0;
    private float   fps                  = 0.0f;
    private long    lastFPSTime          = System.currentTimeMillis();
    private float   fadeInAlpha          = 1.0f;
    private boolean isTransitioning      = false;
    private boolean showCelestialObjects  = false;
    private boolean showSatellitePollution = false;
    private boolean showTemperatureClouds  = false;
    private Map<String, Object> panels   = new HashMap<>();

    // =========================================================================
    // CALLBACKS — registered by Application so UIManager can reach
    // ClimateParticleVisualizer and NarrationController
    // =========================================================================

    /** (layerName, enabled) — layer names: "temperature","forest","sea_level","disasters","co2" */
    private java.util.function.BiConsumer<String, Boolean> particleLayerCallback = null;

    /** (year, prediction) — triggers narration for current climate state */
    private java.util.function.BiConsumer<Integer,
        com.climasim.core.ClimatePrediction> narrationCallback = null;

    /** Stop narration immediately */
    private Runnable stopNarrationCallback = null;

    /** Returns true if narration is currently playing */
    private java.util.function.Supplier<Boolean> narrationPlayingCallback = null;

    // Singleton
    private UIManager() {}

    public static UIManager getInstance() {
        if (instance == null) instance = new UIManager();
        return instance;
    }

    // =========================================================================
    // CALLBACK REGISTRATION — call from Application.init() after all objects ready
    // =========================================================================

    public void setParticleLayerCallback(
            java.util.function.BiConsumer<String, Boolean> callback) {
        this.particleLayerCallback = callback;
    }

    public void setNarrationCallbacks(
            java.util.function.BiConsumer<Integer,
                com.climasim.core.ClimatePrediction> onNarrate,
            Runnable onStop,
            java.util.function.Supplier<Boolean> isPlaying) {
        this.narrationCallback        = onNarrate;
        this.stopNarrationCallback    = onStop;
        this.narrationPlayingCallback = isPlaying;
        // Wire to timeline panel too
        if (timelineSimulationPanel != null)
            timelineSimulationPanel.setNarrationCallbacks(onNarrate, onStop, isPlaying);
    }

    // =========================================================================
    // INIT
    // =========================================================================
    public void initialize(long window) {
        if (initialized) return;
        this.window = window;
        initializeImGui();
        createPanels();
        initialized = true;
        System.out.println("UIManager initialized successfully");
    }

    private void initializeImGui() {
        ImGui.createContext();
        ImGuiIO io = ImGui.getIO();
        io.addConfigFlags(ImGuiConfigFlags.NavEnableKeyboard);
        io.addConfigFlags(ImGuiConfigFlags.DockingEnable);
        imGuiGlfw = new ImGuiImplGlfw();
        imGuiGlfw.init(window, true);
        imGuiGl3 = new ImGuiImplGl3();
        imGuiGl3.init("#version 330 core");
        setupUIStyle();
    }

    private void setupUIStyle() {
        ImGui.styleColorsDark();
        ImGui.getStyle().setColor(imgui.flag.ImGuiCol.WindowBg,       0.08f, 0.12f, 0.20f, 0.95f);
        ImGui.getStyle().setColor(imgui.flag.ImGuiCol.ChildBg,        0.08f, 0.12f, 0.20f, 0.95f);
        ImGui.getStyle().setColor(imgui.flag.ImGuiCol.PopupBg,        0.08f, 0.12f, 0.20f, 0.95f);
        ImGui.getStyle().setColor(imgui.flag.ImGuiCol.Border,         0.2f,  0.4f,  0.6f,  0.8f);
        ImGui.getStyle().setColor(imgui.flag.ImGuiCol.FrameBg,        0.15f, 0.2f,  0.3f,  0.8f);
        ImGui.getStyle().setColor(imgui.flag.ImGuiCol.FrameBgHovered, 0.2f,  0.3f,  0.4f,  0.9f);
        ImGui.getStyle().setColor(imgui.flag.ImGuiCol.FrameBgActive,  0.25f, 0.35f, 0.45f, 1.0f);
        ImGui.getStyle().setColor(imgui.flag.ImGuiCol.TitleBg,        0.1f,  0.15f, 0.25f, 0.9f);
        ImGui.getStyle().setColor(imgui.flag.ImGuiCol.TitleBgActive,  0.15f, 0.25f, 0.35f, 0.9f);
        ImGui.getStyle().setColor(imgui.flag.ImGuiCol.Header,         0.2f,  0.4f,  0.6f,  0.8f);
        ImGui.getStyle().setColor(imgui.flag.ImGuiCol.HeaderHovered,  0.25f, 0.5f,  0.7f,  0.9f);
        ImGui.getStyle().setColor(imgui.flag.ImGuiCol.HeaderActive,   0.3f,  0.6f,  0.8f,  1.0f);
        ImGui.getStyle().setWindowRounding(8.0f);
        ImGui.getStyle().setFrameRounding(4.0f);
        ImGui.getStyle().setWindowPadding(12.0f, 8.0f);
        ImGui.getStyle().setFramePadding(8.0f, 4.0f);
        ImGui.getStyle().setItemSpacing(8.0f, 4.0f);
    }

    private void createPanels() {
        try {
            StateManager sm = StateManager.getInstance();
            welcomePanel              = new WelcomePanel(sm);
            mainGlobePanel            = new MainGlobePanel(sm);
            issueSelectionPanel       = new IssueSelectionPanel(sm);
            issueDeepDivePanel        = new IssueDeepDivePanel(sm);
            timelineSimulationPanel   = new TimelineSimulationPanel(sm);
            solutionsPanel            = new SolutionsPanel();
            donationsPanel            = new DonationsPanel();
            visualizationControlPanel = new VisualizationControlPanel(sm);
            dataVisualizationPanel    = new DataVisualizationPanel(sm);
            impactVisualizationPanel  = new ImpactVisualizationPanel(sm);
            settingsPanel             = new SettingsPanel(sm);
            celestialObjectsPanel     = new CelestialObjectsPanel(sm);
            satellitePollutionPanel   = new SatellitePollutionPanel(sm);
            polarIcePanel             = new PolarIcePanel(null, sm, null);
            dataLayersPanel           = new DataLayersPanel(particleVisualizer, globe, camera);
            // In createPanels(), after visualizer is created:
            
            panels.put("polarIce",   polarIcePanel);
            panels.put("dataLayers", dataLayersPanel);
            
        } catch (Exception e) {
            System.out.println("Warning: Some panels not yet implemented: " + e.getMessage());
        }
    }
    public void setCamera(Camera camera) {
        this.camera = camera;
    }

    // =========================================================================
    // UPDATE & RENDER
    // =========================================================================
    public void update(float deltaTime) {
        if (!initialized) return;
        this.deltaTime = deltaTime;
        updateFPS();
        updateFadeAnimation(deltaTime);
    }

    public void render() {
        if (!initialized) return;
        imGuiGlfw.newFrame();
        ImGui.newFrame();
        if (isTransitioning) ImGui.pushStyleVar(imgui.flag.ImGuiStyleVar.Alpha, fadeInAlpha);
        renderCurrentPanel();
        if (showFPSOverlay) renderFPSOverlay();
        if (showDemoWindow) ImGui.showDemoWindow(new ImBoolean(true));
        renderActivePanel();
        renderMenuBar();
        if (isTransitioning) ImGui.popStyleVar();
        ImGui.render();
        imGuiGl3.renderDrawData(ImGui.getDrawData());
    }

    // =========================================================================
    // ACTIVE PANEL
    // =========================================================================
    private void renderActivePanel() {
        if (activePanelName == null) return;

        switch (activePanelName) {

            case "visualization":
                renderVisualizationControlPanel();
                break;

            case "polarIce":
                PolarIcePanel pip = (PolarIcePanel) panels.get("polarIce");
                if (pip != null) pip.render();
                break;

            case "dataLayers":
                DataLayersPanel dlp = (DataLayersPanel) panels.get("dataLayers");
                if (dlp != null) dlp.render(deltaTime);
                break;

            case "planets":
                if (planetViewPanel != null) planetViewPanel.render(deltaTime);
                break;

            case "celestial":
                if (celestialObjectsPanel != null) celestialObjectsPanel.render(deltaTime);
                break;

            case "clouds":
                showTemperatureClouds = true;
                StateManager.getInstance().enableCloudsVisualization(true);
                break;

            case "satellites":
                showSatellitePollution = true;
                StateManager.getInstance().enableSatellitePollution(true);
                break;

            case "blackhole":
                break;

            // ── Climate Issues ────────────────────────────────────────────────
            case "global_warming":
                renderClimateIssuePanel(
                    "Global Warming", "temperature",
                    "Heat map particles show temperature anomalies\n" +
                    "across regions using real NASA data.\n\n" +
                    "Red = warming   Blue = cooling\n" +
                    "Arctic amplification shown at poles.");
                if (threeViewPanel != null && threeViewPanel.isVisible())
                    threeViewPanel.render(deltaTime);
                break;

            case "deforestation":
                renderClimateIssuePanel(
                    "Deforestation", "forest",
                    "Green = healthy forest   Red = deforested\n\n" +
                    "Data: FAO Global Forest Resources Assessment.\n" +
                    "Regions: Amazon, Congo Basin, SE Asia.");
                if (threeViewPanel != null && threeViewPanel.isVisible())
                    threeViewPanel.render(deltaTime);
                break;

            case "sea_level":
                renderClimateIssuePanel(
                    "Sea Level Rise", "sea_level",
                    "Blue particles mark at-risk coastal cities.\n\n" +
                    "Data: NASA satellite altimetry.\n" +
                    "Baseline: 1993. Values in mm of rise.");
                if (threeViewPanel != null && threeViewPanel.isVisible())
                    threeViewPanel.render(deltaTime);
                break;

            case "ocean_acid":
                renderClimateIssuePanel(
                    "Ocean Acidification", "co2",
                    "CO2 particles show industrial emission hotspots\n" +
                    "driving ocean acidification.\n\n" +
                    "Data: NOAA Mauna Loa Observatory.");
                if (threeViewPanel != null && threeViewPanel.isVisible())
                    threeViewPanel.render(deltaTime);
                break;

            case "extreme_weather":
                renderClimateIssuePanel(
                    "Extreme Weather", "disasters",
                    "Orange particles show global disaster hotspots.\n\n" +
                    "Data: EM-DAT International Disaster Database.\n" +
                    "Includes hurricanes, floods, droughts.");
                if (threeViewPanel != null && threeViewPanel.isVisible())
                    threeViewPanel.render(deltaTime);
                break;

            case "arctic_ice":
                renderClimateIssuePanel(
                    "Arctic Ice Loss", null,
                    "Arctic ice has declined 13% per decade.\n" +
                    "Summer ice may disappear before 2050.\n\n" +
                    "Press N - North Pole view\n" +
                    "Press M - South Pole view");
                if (threeViewPanel != null && threeViewPanel.isVisible())
                    threeViewPanel.render(deltaTime);
                break;

            case "threeview":
                if (threeViewPanel != null) threeViewPanel.render(deltaTime);
                break;
        }
            // ✅ REMOVED: threeViewPanel.render() was here, firing every frame
            // ThreeViewPanel now ONLY renders when opened by a climate issue
            // It renders itself via onLayerActivated — UIManager calls render
            // only inside the switch case above AND via the climate issue panels
    }

    // =========================================================================
    // CLIMATE ISSUE PANEL — live data + particle toggle + narration button
    // =========================================================================
    private void renderClimateIssuePanel(String title, String particleLayer,
                                          String description) {
        ImGui.setNextWindowPos(50, 80);
        ImGui.setNextWindowSize(440, 265);
        ImGui.setNextWindowBgAlpha(0.93f);

        if (ImGui.begin(title, imgui.flag.ImGuiWindowFlags.NoResize)) {

            // Live indicator from ClimateModel
            com.climasim.core.ClimatePrediction p =
                com.climasim.core.ClimateModel.getInstance().getCurrentPrediction();
            int year = StateManager.getInstance().getSelectedYear();

            ImGui.textColored(0.4f, 0.8f, 1f, 1f, "Year: " + year +
                (year > 2024 ? "  [ML prediction]" : "  [Real data]"));
            ImGui.separator();

            if (p != null) {
                switch (title) {
                    case "Global Warming":
                        ImGui.text(String.format("Temperature anomaly: %+.2f C",
                            p.getTemperatureAnomaly())); break;
                    case "Deforestation":
                        ImGui.text(String.format("Forest cover: %.0f M ha",
                            p.getForestCover())); break;
                    case "Sea Level Rise":
                        ImGui.text(String.format("Sea level rise: +%.0f mm",
                            p.getSeaLevelRise())); break;
                    case "Ocean Acidification":
                        ImGui.text(String.format("CO2: %.1f ppm",
                            p.getCo2Level())); break;
                    case "Extreme Weather":
                        ImGui.text("Disaster frequency increasing with warming"); break;
                    case "Arctic Ice Loss":
                        ImGui.text(String.format("Arctic ice: %.1f M km2",
                            p.getArcticIceExtent())); break;
                }
            }

            ImGui.spacing();
            ImGui.textWrapped(description);
            ImGui.spacing();
            ImGui.separator();

            // Particle layer buttons
            if (particleLayer != null && particleLayerCallback != null) {
                if (ImGui.button("Show on Globe", 130, 28)) {
                    // Disable all layers then enable just this one
                    for (String l : new String[]
                            {"temperature","forest","sea_level","disasters","co2"}) {
                        particleLayerCallback.accept(l, l.equals(particleLayer));
                    }
                    // Re-trigger year so visualizer regenerates particles
                    int yr = StateManager.getInstance().getSelectedYear();
                    StateManager.getInstance().setSelectedYear(yr);
                    System.out.println("Particle layer enabled: " + particleLayer);
                }
                ImGui.sameLine();
                if (ImGui.button("Hide Particles", 130, 28)) {
                    for (String l : new String[]
                            {"temperature","forest","sea_level","disasters","co2"}) {
                        particleLayerCallback.accept(l, false);
                    }
                }
                ImGui.sameLine();
            }

            // Narration button
            boolean playing = narrationPlayingCallback != null
                && Boolean.TRUE.equals(narrationPlayingCallback.get());

            if (playing) {
                ImGui.pushStyleColor(imgui.flag.ImGuiCol.Button, 0.7f, 0.2f, 0.2f, 1f);
                if (ImGui.button("Stop Audio", 110, 28))
                    if (stopNarrationCallback != null) stopNarrationCallback.run();
                ImGui.popStyleColor();
            } else {
                ImGui.pushStyleColor(imgui.flag.ImGuiCol.Button, 0.15f, 0.5f, 0.15f, 1f);
                if (ImGui.button("Narrate", 110, 28)) {
                    System.out.println("=== NARRATE BUTTON CLICKED ===");
                    System.out.println("narrationCallback null? " + (narrationCallback == null));
                    System.out.println("p null? " + (p == null));
                    System.out.println("year: " + year);
                    if (stopNarrationCallback != null) stopNarrationCallback.run();
                    // Build data-type specific narration text from real data
                    String narText = buildIssueNarration(title, p, year);
                    // Trigger via TTS directly with the right text
                    if (narrationCallback != null && p != null) {
                        // Create a synthetic prediction with summary set to narText
                        narrationCallback.accept(year,
                            new com.climasim.core.ClimatePrediction(
                                year,
                                p.getTemperatureAnomaly(), p.getCo2Level(),
                                p.getSeaLevelRise(), p.getArcticIceExtent(),
                                p.getForestCover(), p.getSatelliteCount(),
                                p.isKesslerActive(), narText,
                                p.isMLPrediction()));
                    }
                }
                ImGui.popStyleColor();
            }

            ImGui.spacing();
            if (ImGui.button("Close", 100, 28))    setActivePanel(null);
            ImGui.sameLine();
            if (ImGui.button("Timeline", 100, 28)) {
                StateManager.getInstance().showTimelineView();
                setActivePanel(null);
            }
            ImGui.sameLine();
            if (ImGui.button("Solutions", 100, 28)) {
                StateManager.getInstance().showSolutionsView();
                setActivePanel(null);
            }
        }
        ImGui.end();
    }
    private String buildIssueNarration(String title, 
            com.climasim.core.ClimatePrediction p, int year) {
        switch (title) {
            case "Global Warming":
                return String.format(
                    "Year %d. Global temperature anomaly is %+.2f degrees Celsius " +
                    "above the 1981 to 2010 baseline. %s",
                    year, p.getTemperatureAnomaly(),
                    p.getTemperatureAnomaly() > 1.5
                        ? "The Paris Agreement 1.5 degree limit has been exceeded."
                        : "Warming is accelerating driven by greenhouse gas emissions.");
            case "Deforestation":
                return String.format(
                    "Year %d. Global forest cover stands at %.0f million hectares. " +
                    "%.0f million hectares have been lost since 1990. " +
                    "The Amazon, Congo Basin, and Southeast Asia are most affected.",
                    year, p.getForestCover(), 4343.0 - p.getForestCover());
            case "Sea Level Rise":
                return String.format(
                    "Year %d. Sea levels have risen %.0f millimeters since 1993. " +
                    "Coastal cities including Miami, Jakarta, and Amsterdam face " +
                    "increasing flood risk.",
                    year, p.getSeaLevelRise());
            case "Ocean Acidification":
                return String.format(
                    "Year %d. Atmospheric CO2 is at %.1f parts per million. " +
                    "Ocean pH has dropped significantly from pre-industrial levels. " +
                    "Coral reefs and shellfish are under severe threat.",
                    year, p.getCo2Level());
            case "Extreme Weather":
                return String.format(
                    "Year %d. With a temperature anomaly of %+.2f degrees, " +
                    "extreme weather events are intensifying globally. " +
                    "Hurricanes, floods, and droughts are becoming more frequent and severe.",
                    year, p.getTemperatureAnomaly());
            case "Arctic Ice Loss":
                return String.format(
                    "Year %d. Arctic sea ice extent is %.1f million square kilometers. " +
                    "This represents a dramatic decline from the 1979 baseline of 7 million square kilometers. " +
                    "Ice-free Arctic summers may occur before 2050.",
                    year, p.getArcticIceExtent());
            default:
                return p.getSummary();
        }
    }

    // =========================================================================
    // MENU BAR
    // =========================================================================
    private void renderMenuBar() {
        if (!ImGui.beginMainMenuBar()) return;

        if (ImGui.beginMenu("Globe")) {
            if (ImGui.menuItem("Welcome Screen")) {
                StateManager.getInstance().returnToWelcome(); setActivePanel(null);
            }
            if (ImGui.menuItem("Main View")) {
                StateManager.getInstance().setState(AppState.MAIN_GLOBE); setActivePanel(null);
            }
            ImGui.separator();
            if (ImGui.menuItem("Exit")) glfwSetWindowShouldClose(window, true);
            ImGui.endMenu();
        }

        if (ImGui.beginMenu("Timeline")) {
            if (ImGui.menuItem("Timeline Simulation", "",
                    StateManager.getInstance().getCurrentState() == AppState.TIMELINE_VIEW)) {
                navigateToTimeline();
            }
            ImGui.endMenu();
        }

        if (ImGui.beginMenu("Climate Issues")) {
            if (ImGui.menuItem("Global Warming",      "", "global_warming".equals(activePanelName)))
                toggleIssuePanel("global_warming",  "temperature");
            if (ImGui.menuItem("Deforestation",       "", "deforestation".equals(activePanelName)))
                toggleIssuePanel("deforestation",   "forest");
            if (ImGui.menuItem("Sea Level Rise",      "", "sea_level".equals(activePanelName)))
                toggleIssuePanel("sea_level",       "sea_level");
            if (ImGui.menuItem("Ocean Acidification", "", "ocean_acid".equals(activePanelName)))
                toggleIssuePanel("ocean_acid",      "co2");
            if (ImGui.menuItem("Extreme Weather",     "", "extreme_weather".equals(activePanelName)))
                toggleIssuePanel("extreme_weather", "disasters");
            if (ImGui.menuItem("Arctic Ice",          "", "arctic_ice".equals(activePanelName)))
                toggleIssuePanel("arctic_ice",      null);
            ImGui.separator();
            if (ImGui.menuItem("View Solutions")) {
                StateManager.getInstance().showSolutionsView(); setActivePanel(null);
            }
            ImGui.endMenu();
        }

        if (ImGui.beginMenu("Space")) {
            if (ImGui.menuItem("Solar System", "", "planets".equals(activePanelName))) {
                boolean open = !"planets".equals(activePanelName);
                showCelestialObjects = open;
                StateManager.getInstance().enableCelestialObjects(open);
                setActivePanel(open ? "planets" : null);
            }
            if (ImGui.menuItem("Satellites & Kessler", "", "satellites".equals(activePanelName))) {
                boolean open = !"satellites".equals(activePanelName);
                showSatellitePollution = open;
                StateManager.getInstance().enableSatellitePollution(open);
                setActivePanel(open ? "satellites" : null);
            }
            if (ImGui.menuItem("Black Hole Journey", "", "blackhole".equals(activePanelName)))
                setActivePanel("blackhole".equals(activePanelName) ? null : "blackhole");
            ImGui.endMenu();
        }

        if (ImGui.beginMenu("Polar Ice")) {
            if (ImGui.menuItem("North Pole (N key)"))
                setActivePanel("arctic_ice".equals(activePanelName) ? null : "arctic_ice");
            ImGui.endMenu();
        }

        if (ImGui.beginMenu("Debug")) {
            if (ImGui.menuItem("FPS Overlay", "", showFPSOverlay))
                showFPSOverlay = !showFPSOverlay;
            if (ImGui.menuItem("Visualization Controls",
                    "", "visualization".equals(activePanelName)))
                setActivePanel("visualization".equals(activePanelName) ? null : "visualization");
            ImGui.endMenu();
        }

        ImGui.endMainMenuBar();
    }

    // =========================================================================
    // ISSUE TOGGLE HELPER
    // =========================================================================
    public void toggleIssuePanel(String panelName, String particleLayer) {
        boolean closing = panelName.equals(activePanelName);
 
        // Clear all particle layers first
        if (particleLayerCallback != null) {
            for (String l : new String[]
                    {"temperature","forest","sea_level","disasters","co2","ocean_ph"})
                particleLayerCallback.accept(l, false);
        }
        // Also exit temperature visualization state so heatmap clears
        StateManager.getInstance().exitTemperatureVisualization();
 
        if (closing) {
            // Closing — exit temperature vis if needed
            if ("global_warming".equals(panelName))
                com.climasim.state.StateManager.getInstance()
                    .exitTemperatureVisualization();
 
            // ✅ Close ThreeViewPanel when issue panel closes
            if (threeViewPanel != null) threeViewPanel.onLayerDeactivated();
 
            // ✅ Clear timeline active layer
            if (timelineSimulationPanel != null)
                timelineSimulationPanel.setActiveLayer(null);
 
            setActivePanel(null);
 
        } else {
            // Opening — enable particle layer
            if (particleLayer != null && particleLayerCallback != null) {
                particleLayerCallback.accept(particleLayer, true);
                // Force visualizer refresh
                int yr = com.climasim.state.StateManager.getInstance().getSelectedYear();
                com.climasim.state.StateManager.getInstance().setSelectedYear(yr);
            }
            if ("global_warming".equals(panelName) && !closing) {
                if (particleLayerCallback != null) {
                    particleLayerCallback.accept("temperature", true);
                    particleLayerCallback.accept("emissions", true); // ← ADD
                }
            }
 
            // ✅ Open ThreeViewPanel automatically
            if (threeViewPanel != null)
                threeViewPanel.onLayerActivated(
                    particleLayer != null ? particleLayer : panelName);
 
            // ✅ Set timeline active layer
            if (timelineSimulationPanel != null)
                timelineSimulationPanel.setActiveLayer(
                    particleLayer != null ? particleLayer : panelName);
 
            setActivePanel(panelName);
        }
    }
    // =========================================================================
    // STATE PANEL ROUTING
    // =========================================================================
    private void renderCurrentPanel() {
        StateManager sm = StateManager.getInstance();
        switch (sm.getCurrentState()) {
            case WELCOME:
                if (welcomePanel != null) welcomePanel.render(deltaTime);
                else renderFallbackWelcomeScreen(); break;
            case MAIN_VIEW: case MAIN_GLOBE:
                if (mainGlobePanel != null) mainGlobePanel.render();
                else renderMainViewFallback(); break;
            case ISSUE_SELECTION:
                if (issueSelectionPanel != null) issueSelectionPanel.render();
                else renderIssueSelectionFallback(); break;
            case ISSUE_DEEP_DIVE:
                if (issueDeepDivePanel != null) issueDeepDivePanel.render();
                else renderMainViewFallback(); break;
            case DATA_VISUALIZATION:
                renderDataVisualizationFallback(); break;
            case TIMELINE_VIEW:
                if (timelineSimulationPanel != null) timelineSimulationPanel.render(deltaTime);
                else renderMainViewFallback(); break;
            case SOLUTIONS_VIEW:
                if (solutionsPanel != null) solutionsPanel.render(deltaTime);
                else renderSolutionsFallback(); break;
            case DONATION_VIEW:
                if (donationsPanel != null) donationsPanel.render();
                else renderDonationsFallback(); break;
            case TEMPERATURE_VISUALIZATION:
                if (temperatureVisualizationPanel != null)
                    temperatureVisualizationPanel.render(deltaTime);
                else renderTemperatureVisualizationFallback(); break;
        }
    }

    // =========================================================================
    // FALLBACKS
    // =========================================================================
    private void renderFallbackWelcomeScreen() {
        ImGui.setNextWindowPos(ImGui.getMainViewport().getWorkSizeX()*0.5f-200,
                               ImGui.getMainViewport().getWorkSizeY()*0.5f-100);
        ImGui.setNextWindowSize(400, 200);
        if (ImGui.begin("Welcome to ClimaSim",
                imgui.flag.ImGuiWindowFlags.NoResize |
                imgui.flag.ImGuiWindowFlags.NoMove   |
                imgui.flag.ImGuiWindowFlags.NoCollapse)) {
            ImGui.text("Welcome to ClimaSim");
            ImGui.separator();
            ImGui.text("Interactive Climate Visualization Platform");
            ImGui.spacing();
            if (ImGui.button("Start Exploring", 200, 40))
                StateManager.getInstance().setState(AppState.MAIN_VIEW);
        }
        ImGui.end();
    }

    private void renderMainViewFallback() {
        ImGui.setNextWindowPos(50, 50); ImGui.setNextWindowSize(300, 200);
        if (ImGui.begin("ClimaSim Controls", imgui.flag.ImGuiWindowFlags.NoResize)) {
            ImGui.text("State: " + StateManager.getInstance().getCurrentState().name());
            if (ImGui.button("Back to Welcome", 200, 30))
                StateManager.getInstance().setState(AppState.WELCOME);
        }
        ImGui.end();
    }

    private void renderIssueSelectionFallback() {
        ImGui.setNextWindowPos(50, 50); ImGui.setNextWindowSize(400, 300);
        if (ImGui.begin("Issue Selection", imgui.flag.ImGuiWindowFlags.NoResize)) {
            ImGui.text("Climate Issues");
            ImGui.separator();
            if (ImGui.button("Back to Main View", 200, 30))
                StateManager.getInstance().setState(AppState.MAIN_VIEW);
        }
        ImGui.end();
    }

    private void renderSolutionsFallback() {
        ImGui.setNextWindowPos(50, 50); ImGui.setNextWindowSize(400, 300);
        if (ImGui.begin("Solutions", imgui.flag.ImGuiWindowFlags.NoResize)) {
            ImGui.text("Climate Solutions");
            if (ImGui.button("Back to Main View", 200, 30))
                StateManager.getInstance().setState(AppState.MAIN_VIEW);
        }
        ImGui.end();
    }

    private void renderDonationsFallback() {
        ImGui.setNextWindowPos(50, 50); ImGui.setNextWindowSize(400, 300);
        if (ImGui.begin("Donations", imgui.flag.ImGuiWindowFlags.NoResize)) {
            ImGui.text("Climate Donations");
            if (ImGui.button("Back to Main View", 200, 30))
                StateManager.getInstance().setState(AppState.MAIN_VIEW);
        }
        ImGui.end();
    }

    private void renderTemperatureVisualizationFallback() {
        ImGui.setNextWindowPos(50, 50); ImGui.setNextWindowSize(500, 200);
        if (ImGui.begin("Temperature Visualization")) {
            ImGui.text("Global Temperature Analysis");
            ImGui.separator();
            ImGui.textWrapped("Heat map particles show temperature changes.");
            if (ImGui.button("Exit Temperature View", 200, 30))
                StateManager.getInstance().exitTemperatureVisualization();
        }
        ImGui.end();
    }

    private void renderDataVisualizationFallback() {
        ImGui.setNextWindowPos(50, 50); ImGui.setNextWindowSize(500, 400);
        if (ImGui.begin("Climate Issues - Select to Explore")) {
            ImGui.text("Available Climate Issues");
            ImGui.separator();
            if (ImGui.button("Global Temperature Rise", 400, 40))
                StateManager.getInstance().setState(AppState.ISSUE_DEEP_DIVE);
            if (ImGui.button("Sea Level Rise", 400, 40))
                StateManager.getInstance().setState(AppState.ISSUE_DEEP_DIVE);
            if (ImGui.button("Arctic Ice Melting", 400, 40))
                StateManager.getInstance().setState(AppState.ISSUE_DEEP_DIVE);
            if (ImGui.button("Back to Main View", 200, 30))
                StateManager.getInstance().setState(AppState.MAIN_VIEW);
        }
        ImGui.end();
    }

    private void renderFPSOverlay() {
        ImGui.setNextWindowPos(ImGui.getMainViewport().getWorkSizeX()-200, 30);
        ImGui.setNextWindowBgAlpha(0.7f);
        if (ImGui.begin("FPS",
                imgui.flag.ImGuiWindowFlags.NoDecoration       |
                imgui.flag.ImGuiWindowFlags.AlwaysAutoResize   |
                imgui.flag.ImGuiWindowFlags.NoSavedSettings    |
                imgui.flag.ImGuiWindowFlags.NoFocusOnAppearing |
                imgui.flag.ImGuiWindowFlags.NoNav)) {
            ImGui.text("FPS: " + String.format("%.1f", fps));
            ImGui.text("Frame: " + String.format("%.2f ms", deltaTime * 1000));
            ImGui.text("State: " + StateManager.getInstance().getCurrentState().name());
        }
        ImGui.end();
    }

    private void renderVisualizationControlPanel() {
        ImGui.setNextWindowPos(ImGui.getMainViewport().getWorkSizeX()-320, 80);
        ImGui.setNextWindowSize(300, 320);
        ImGui.setNextWindowBgAlpha(0.85f);
        if (ImGui.begin("Visualization Controls", imgui.flag.ImGuiWindowFlags.NoResize)) {
            ImGui.text("Layer Visibility"); ImGui.separator();
            boolean heatOn = StateManager.getInstance().isTemperatureVisualizationEnabled();
            if (ImGui.checkbox("Heat Map Particles", heatOn)) {
                if (heatOn) StateManager.getInstance().exitTemperatureVisualization();
                else        StateManager.getInstance().enterTemperatureVisualization();
            }
            if (ImGui.checkbox("Temperature Clouds", showTemperatureClouds)) {
                showTemperatureClouds = !showTemperatureClouds;
                StateManager.getInstance().enableCloudsVisualization(showTemperatureClouds);
            }
            ImGui.spacing();
            ImGui.text("Space Objects"); ImGui.separator();
            if (ImGui.checkbox("Sun & Moon", showCelestialObjects)) {
                showCelestialObjects = !showCelestialObjects;
                StateManager.getInstance().enableCelestialObjects(showCelestialObjects);
            }
            if (ImGui.checkbox("Satellites & Debris", showSatellitePollution)) {
                showSatellitePollution = !showSatellitePollution;
                StateManager.getInstance().enableSatellitePollution(showSatellitePollution);
            }
            ImGui.spacing();
            ImGui.text("Camera Controls"); ImGui.separator();
            ImGui.textWrapped("Left Click+Drag: Rotate   Scroll: Zoom");
            ImGui.textWrapped("W/S: Zoom   Q/E: Roll   R: Reset");
        }
        ImGui.end();
    }
    private boolean panelVisible_threeView() {
        return threeViewPanel != null && threeViewPanel.isVisible();
    }
    // =========================================================================
    // PANEL MANAGEMENT
    // =========================================================================
    public void setActivePanel(String panelName) {

        // ── Determine context ─────────────────────────────────────────────────
        boolean isClimateIssue = panelName != null && (
            panelName.equals("global_warming")  ||
            panelName.equals("deforestation")   ||
            panelName.equals("sea_level")       ||
            panelName.equals("ocean_acid")      ||
            panelName.equals("extreme_weather") ||
            panelName.equals("arctic_ice"));

        // Switching TO timeline while a climate issue was active —
        // keep ThreeViewPanel alive (user is still in climate context)
        boolean wasClimateIssue = activePanelName != null && (
            activePanelName.equals("global_warming")  ||
            activePanelName.equals("deforestation")   ||
            activePanelName.equals("sea_level")       ||
            activePanelName.equals("ocean_acid")      ||
            activePanelName.equals("extreme_weather") ||
            activePanelName.equals("arctic_ice"));

        boolean isTimelineSwitch = panelName == null && wasClimateIssue;

        // ── Close ThreeViewPanel ONLY when leaving climate context entirely ───
        // Guard: only call onLayerDeactivated if ThreeViewPanel is actually open
        if (!isClimateIssue && !isTimelineSwitch
                && threeViewPanel != null && threeViewPanel.isVisible()) {
            threeViewPanel.onLayerDeactivated();
            if (timelineSimulationPanel != null)
                timelineSimulationPanel.setActiveLayer(null);
        }

        // ── Standard cleanup for other panels ────────────────────────────────
        if ("temperature".equals(activePanelName) && !"temperature".equals(panelName))
            StateManager.getInstance().exitTemperatureVisualization();

        if ("clouds".equals(activePanelName) && !"clouds".equals(panelName)) {
            showTemperatureClouds = false;
            StateManager.getInstance().enableCloudsVisualization(false);
        }
        if ("satellites".equals(activePanelName) && !"satellites".equals(panelName)) {
            showSatellitePollution = false;
            StateManager.getInstance().enableSatellitePollution(false);
        }
        if ("planets".equals(activePanelName) && !"planets".equals(panelName)) {
            showCelestialObjects = false;
            StateManager.getInstance().enableCelestialObjects(false);
        }

        // ── Toggle logic ──────────────────────────────────────────────────────
        if (panelName != null && panelName.equals(activePanelName)) {
            activePanelName = null;
            System.out.println("Panel closed: " + panelName);
        } else {
            activePanelName = panelName;
            System.out.println("Panel opened: " + panelName);
        }
    }

    public String  getActivePanelName()              { return activePanelName; }
    public Object  getPanel(String name)             { return panels.get(name); }
    public void    registerPanel(String n, Object p) { panels.put(n, p); }
    public void    showPanel(String name)            { setActivePanel(name); }
    public void hidePanel(String name) {
        if (name.equals(activePanelName)) {
            activePanelName = null;
            System.out.println("Panel hidden: " + name);
            // Stop narration when any panel closes
            if (stopNarrationCallback != null) stopNarrationCallback.run();
        }
    }
    public void setThreeViewPanel(
            com.climasim.ui.panels.ThreeViewPanel panel) {
        this.threeViewPanel = panel;
    }
    public void setPlanetViewBlackHoleCallback(java.util.function.Consumer<Boolean> cb) {
        if (planetViewPanel != null) planetViewPanel.setBlackHoleCallback(cb);
    }

    public void setPlanetViewDependencies(com.climasim.core.Camera camera,
                                          com.climasim.visualization.CelestialRenderer cr) {
        if (camera != null && cr != null) {
            planetViewPanel = new PlanetViewPanel(camera, cr);
            System.out.println("PlanetViewPanel initialized");
        }
    }
    public void setGlobe(Globe globe) {
        this.globe = globe;
    }
   
    public void navigateToTimeline() {
        // Keep active panel name so timeline knows which layer
        String currentPanel = activePanelName;
        StateManager.getInstance().showTimelineView();
        // Re-set active panel so timeline still knows the layer
        activePanelName = currentPanel;
        // Make sure ThreeViewPanel stays visible
        // (don't call setActivePanel — that would trigger onLayerDeactivated)
    }

    public void initializeVisualizationPanels(Object hm, Object g, Object c) {}

    public void handleKeyInput(int key, int action) {
        if (action == GLFW_PRESS) {
            switch (key) {
                case GLFW_KEY_F1:     showDemoWindow = !showDemoWindow; break;
                case GLFW_KEY_F3:     showFPSOverlay = !showFPSOverlay; break;
                case GLFW_KEY_ESCAPE: StateManager.getInstance().setState(AppState.WELCOME); break;
                case GLFW_KEY_H:
                    if (glfwGetKey(window, GLFW_KEY_LEFT_CONTROL) == GLFW_PRESS)
                        StateManager.getInstance().setState(AppState.WELCOME);
                    break;
            }
        }
    }
    public void wirePolarIceToTimeline(
            com.climasim.visualization.PolarIceRenderer renderer,
            com.climasim.data.models.PolarIceData data) {
        if (timelineSimulationPanel != null)
            timelineSimulationPanel.setPolarIceDependencies(renderer, data);
    }

    public void handleMouseInput(int button, int action, double xpos, double ypos) {
        if (ImGui.getIO().getWantCaptureMouse()) return;
    }

    public void onWindowResize(int w, int h) { glViewport(0, 0, w, h); }

    private void updateFPS() {
        frameCount++;
        long now = System.currentTimeMillis();
        if (now - lastFPSTime >= 1000) {
            fps = frameCount * 1000.0f / (now - lastFPSTime);
            frameCount = 0;
            lastFPSTime = now;
        }
    }

    private void updateFadeAnimation(float dt) {
        if (isTransitioning) {
            fadeInAlpha += dt * 2.0f;
            if (fadeInAlpha >= 1.0f) { fadeInAlpha = 1.0f; isTransitioning = false; }
        }
    }

    public void cleanup() {
        if (!initialized) return;
        if (imGuiGl3  != null) imGuiGl3.dispose();
        if (imGuiGlfw != null) imGuiGlfw.dispose();
        if (ImGui.getCurrentContext() != null) ImGui.destroyContext();
        initialized = false;
        System.out.println("UIManager cleaned up");
    }

    public boolean shouldShowFPS()        { return showFPSOverlay; }
    public float   getGlobeQuality()      { return 1.0f; }
    public boolean areAnimationsEnabled() { return true; }
    public float   getUIScale()           { return 1.0f; }
    public void    refreshPanels()        { createPanels(); }
    public void    printUIState()         {
        System.out.println("State: " + StateManager.getInstance().getCurrentState());
        System.out.println("Panel: " + activePanelName);
    }

    public void showNotification(String title, String message) {
        ImGui.openPopup(title);
        if (ImGui.beginPopupModal(title, imgui.flag.ImGuiWindowFlags.AlwaysAutoResize)) {
            ImGui.text(message);
            if (ImGui.button("OK", 120, 30)) ImGui.closeCurrentPopup();
            ImGui.endPopup();
        }
    }
}