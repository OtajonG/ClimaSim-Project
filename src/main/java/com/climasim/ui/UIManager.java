package com.climasim.ui;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.joml.Matrix4f;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_F1;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_F3;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_H;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_CONTROL;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_SHIFT;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_D;
import static org.lwjgl.glfw.GLFW.GLFW_PRESS;
import static org.lwjgl.glfw.GLFW.glfwGetKey;
import static org.lwjgl.glfw.GLFW.glfwSetWindowShouldClose;
import static org.lwjgl.opengl.GL11.glViewport;

import com.climasim.core.Camera;
import com.climasim.data.DataManager;
import com.climasim.data.models.ClimateTopic;
import com.climasim.data.models.SolutionType;
import com.climasim.globe.Globe;
import com.climasim.state.AppViewMode;
import com.climasim.state.AppState;
import com.climasim.state.StateManager;
import com.climasim.ui.panels.CelestialObjectsPanel;
import com.climasim.ui.panels.DataVisualizationPanel;
import com.climasim.ui.panels.DonationsPanel;
import com.climasim.ui.panels.ImpactVisualizationPanel;
import com.climasim.ui.panels.IssueDeepDivePanel;
import com.climasim.ui.panels.IssueSelectionPanel;
import com.climasim.ui.panels.LocationInsightPanel;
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
    private final ImGui imguiApi = new ImGui();
    private long    window;
    private Runnable exitCallback;
    private boolean initialized = false;
    private com.climasim.globe.CityLabelRenderer cityLabelRenderer;
    private Matrix4f globeModelSnapshot;
    private int[] framebufferSize = {1400, 900}; // updated each frame
    private String activePanelName = null;
    private AppState stashedGlobeState;
    private AppViewMode stashedGlobeMode;
    private String stashedGlobePanelName;
    private boolean stashedThreeViewVisible;
    private boolean hasStashedGlobeWorkspace;
    private Camera.ViewSnapshot stashedCameraView;
    private final java.util.Set<String> activeParticleLayers = new java.util.LinkedHashSet<>();
    private final java.util.Set<String> stashedParticleLayers = new java.util.LinkedHashSet<>();
    private java.util.function.Consumer<Boolean> polarPoleSelectionCallback;
    private final UILayoutManager layoutManager = new UILayoutManager();
    private boolean debugUiEnabled = Boolean.getBoolean("climasim.debug");
    private String notificationText;
    private long notificationExpiryMillis;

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
    
    private java.util.function.Consumer<com.climasim.narration.NarrationRequest> issueNarrationCallback;
    private java.util.function.BiPredicate<String, Integer> issueNarrationPlayingCallback;

    public void setIssueNarrationCallback(
            java.util.function.Consumer<com.climasim.narration.NarrationRequest> callback) {
        this.issueNarrationCallback = callback;
    }

    public void setIssueNarrationPlayingCallback(
            java.util.function.BiPredicate<String, Integer> callback) {
        this.issueNarrationPlayingCallback = callback;
    }

    public void setExitCallback(Runnable callback) { this.exitCallback = callback; }

    /** Request the normal GLFW close path; Application then owns cleanup. */
    public void requestExit() {
        if (exitCallback != null) exitCallback.run();
        else if (window != 0L) glfwSetWindowShouldClose(window, true);
    }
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

    private void setParticleLayer(String layer, boolean enabled) {
        if (layer == null) return;
        if (enabled) activeParticleLayers.add(layer);
        else activeParticleLayers.remove(layer);
        if (particleLayerCallback != null) particleLayerCallback.accept(layer, enabled);
    }

    private static String[] climateParticleLayerNames() {
        return new String[] {"temperature", "forest", "sea_level", "disasters",
            "co2", "ocean_ph", "emissions"};
    }

    public void setSatelliteRenderer(com.climasim.visualization.SatelliteRenderer renderer) {
        if (satellitePollutionPanel != null) satellitePollutionPanel.setRenderer(renderer);
    }

    public Camera getCamera() { return camera; }

    /** Close one UI layer, keeping the globe context available underneath. */
    public void closeSecondaryPanel() {
        StateManager state = StateManager.getInstance();
        if (state.getCurrentState() == AppState.DONATION_VIEW) {
            state.setState(AppState.SOLUTIONS_VIEW);
            return;
        }
        if (isRightDockState()) {
            closeRightDock();
            return;
        }
        if (activePanelName != null && !"threeview".equals(activePanelName)) {
            setActivePanel(null);
            return;
        }
        if (state.getActiveViewMode() == AppViewMode.POLAR_ICE)
            setActiveViewMode(AppViewMode.GLOBE);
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
        cityLabelRenderer = new com.climasim.globe.CityLabelRenderer();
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
        ImGui.getStyle().setColor(imgui.flag.ImGuiCol.WindowBg,       0.06f, 0.10f, 0.17f, 0.94f);
        ImGui.getStyle().setColor(imgui.flag.ImGuiCol.ChildBg,        0.06f, 0.10f, 0.17f, 0.94f);
        ImGui.getStyle().setColor(imgui.flag.ImGuiCol.PopupBg,        0.06f, 0.10f, 0.17f, 0.96f);
        ImGui.getStyle().setColor(imgui.flag.ImGuiCol.Border,         0.2f,  0.4f,  0.6f,  0.8f);
        ImGui.getStyle().setColor(imgui.flag.ImGuiCol.FrameBg,        0.15f, 0.2f,  0.3f,  0.8f);
        ImGui.getStyle().setColor(imgui.flag.ImGuiCol.FrameBgHovered, 0.2f,  0.3f,  0.4f,  0.9f);
        ImGui.getStyle().setColor(imgui.flag.ImGuiCol.FrameBgActive,  0.25f, 0.35f, 0.45f, 1.0f);
        ImGui.getStyle().setColor(imgui.flag.ImGuiCol.TitleBg,        0.1f,  0.15f, 0.25f, 0.9f);
        ImGui.getStyle().setColor(imgui.flag.ImGuiCol.TitleBgActive,  0.15f, 0.25f, 0.35f, 0.9f);
        ImGui.getStyle().setColor(imgui.flag.ImGuiCol.Header,         0.2f,  0.4f,  0.6f,  0.8f);
        ImGui.getStyle().setColor(imgui.flag.ImGuiCol.HeaderHovered,  0.25f, 0.5f,  0.7f,  0.9f);
        ImGui.getStyle().setColor(imgui.flag.ImGuiCol.HeaderActive,   0.3f,  0.6f,  0.8f,  1.0f);
        ImGui.getStyle().setColor(imgui.flag.ImGuiCol.Button,         0.12f, 0.24f, 0.37f, 1.0f);
        ImGui.getStyle().setColor(imgui.flag.ImGuiCol.ButtonHovered,  0.18f, 0.43f, 0.61f, 1.0f);
        ImGui.getStyle().setColor(imgui.flag.ImGuiCol.ButtonActive,   0.10f, 0.34f, 0.51f, 1.0f);
        ImGui.getStyle().setColor(imgui.flag.ImGuiCol.Text,           0.92f, 0.95f, 0.99f, 1.0f);
        ImGui.getStyle().setWindowRounding(8.0f);
        ImGui.getStyle().setFrameRounding(8.0f);
        ImGui.getStyle().setWindowBorderSize(1.0f);
        ImGui.getStyle().setWindowPadding(12.0f, 8.0f);
        ImGui.getStyle().setFramePadding(14.0f, 8.0f);
        ImGui.getStyle().setItemSpacing(10.0f, 8.0f);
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
            
            // In createPanels(), after visualizer is created:
            
            panels.put("polarIce",   polarIcePanel);
           
            
        } catch (Exception e) {
            System.out.println("Warning: Some panels not yet implemented: " + e.getMessage());
        }
    }
    public void setCamera(Camera camera) {
        this.camera = camera;
    }

    public void setPolarPoleSelectionCallback(java.util.function.Consumer<Boolean> callback) {
        this.polarPoleSelectionCallback = callback;
    }

    public void syncPolarPoleSelection(boolean north) {
        if (timelineSimulationPanel != null) timelineSimulationPanel.setSelectedPole(north);
        if (polarIcePanel != null) polarIcePanel.setActivePole(north);
    }

    public UILayoutManager getUILayoutManager() { return layoutManager; }

    public static void applyPanelBounds(UILayoutManager.Rect bounds) {
        ImGui.setNextWindowPos(bounds.x, bounds.y, imgui.flag.ImGuiCond.Always);
        ImGui.setNextWindowSize(bounds.width, bounds.height, imgui.flag.ImGuiCond.Always);
        ImGui.setNextWindowBgAlpha(0.94f);
    }
  
    // showSolutionsForIssue():
    public void showSolutionsForIssue(String issueType, String country, String countryCode) {
        ClimateTopic topic        = LocationInsightPanel.mapDataTypeToClimateTopic(issueType);
        SolutionType donationType = topic == null ? null
            : LocationInsightPanel.mapDataTypeToSolutionType(issueType);
        StateManager.getInstance().setSolutionsContext(country, countryCode, topic, donationType);
        StateManager.getInstance().setSelectedIssue(null);
        StateManager.getInstance().setState(AppState.SOLUTIONS_VIEW);
    }
    private ClimateTopic titleToClimateTopic(String title) {
        return DataManager.getInstance().resolveClimateTopic(title);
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
        com.climasim.debug.RotationProbe.markStage("UIManager.render");
        if (!initialized) return;
        imGuiGlfw.newFrame();
        ImGui.newFrame();
        imgui.ImGuiViewport viewport = ImGui.getMainViewport();
        layoutManager.update(viewport.getWorkPosX(), viewport.getWorkPosY(),
            viewport.getWorkSizeX(), viewport.getWorkSizeY());
        AppViewMode mode = StateManager.getInstance().getActiveViewMode();
        if (mode.isSpaceMode()) {
            renderSpaceModePanel(mode);
            renderTopNavigationBar();
            ImGui.render();
            imGuiGl3.renderDrawData(ImGui.getDrawData());
            return;
        }
        if (Boolean.getBoolean("climasim.isolateGlobe")) {
            if (cityLabelRenderer != null && globe != null && camera != null) {
                Matrix4f globeModel = globeModelSnapshot != null
                    ? new Matrix4f(globeModelSnapshot) : globe.getModelMatrix();
                com.climasim.debug.RotationProbe.snapshot("city-labels", globeModel, globe.getRotationY());
                cityLabelRenderer.render(
                    globeModel,
                    camera.getViewMatrix(),
                    camera.getProjectionMatrix(),
                    camera.getPosition(),
                    framebufferSize[0], framebufferSize[1],
                    camera.getDistance()
                );
            }
            ImGui.render();
            imGuiGl3.renderDrawData(ImGui.getDrawData());
            return;
        }
        if (isTransitioning) ImGui.pushStyleVar(imgui.flag.ImGuiStyleVar.Alpha, fadeInAlpha);
        renderCurrentPanel();
        renderLeftPrimaryFallback();
        if (debugUiEnabled && showDemoWindow) ImGui.showDemoWindow(new ImBoolean(true));
        renderActivePanel();
        renderLocationInsight();
        if (StateManager.getInstance().getCurrentState() != AppState.WELCOME)
            renderDockHeader();
        renderTopNavigationBar();
        if (mode.allowsClimateOverlays() && cityLabelRenderer != null && globe != null && camera != null) {
            Matrix4f globeModel = globeModelSnapshot != null
                ? new Matrix4f(globeModelSnapshot) : globe.getModelMatrix();
            com.climasim.debug.RotationProbe.snapshot("city-labels", globeModel, globe.getRotationY());
            // ── ADD THIS LINE ──
            if (particleVisualizer != null) {
                com.climasim.debug.RotationProbe.trackLondonDelta(
                    particleVisualizer, cityLabelRenderer, globeModel, globe.getRotationY());
            }

            // City labels — use full model matrix including axial tilt
            cityLabelRenderer.render(
                globeModel,
                camera.getViewMatrix(),
                camera.getProjectionMatrix(),
                camera.getPosition(),
                framebufferSize[0],
                framebufferSize[1],
                camera.getDistance()
            );

            // Particle labels — same matrix, rendered on top
            if (particleVisualizer != null && particleVisualizer.isAnyLayerActive()) {
                cityLabelRenderer.renderParticleLabels(
                    particleVisualizer.getActiveParticles(),
                    globeModel,
                    camera.getViewMatrix(),
                    camera.getProjectionMatrix(),
                    camera.getPosition(),
                    framebufferSize[0],
                    framebufferSize[1],
                    camera.getDistance()
                );

                List<com.climasim.visualization.ClimateParticleVisualizer.DataParticle> formed =
                    particleVisualizer.getFormationParticles();
                if (!formed.isEmpty()) {
                    cityLabelRenderer.renderFormationIcons(
                        formed, globeModel,
                        camera.getViewMatrix(), camera.getProjectionMatrix(),
                        camera.getPosition(),
                        framebufferSize[0], framebufferSize[1]
                    );
                }
            }
        }
        if (isTransitioning) ImGui.popStyleVar();
        ImGui.render();
        imGuiGl3.renderDrawData(ImGui.getDrawData());

    }

    private void renderSpaceModePanel(AppViewMode mode) {
        switch (mode) {
            case SPACE_JOURNEY:
                if (planetViewPanel != null) planetViewPanel.render(deltaTime);
                else if (celestialObjectsPanel != null) celestialObjectsPanel.render(deltaTime);
                break;
            case BLACK_HOLE:
                renderBlackHolePanel();
                break;
            case SATELLITE_KESSLER:
                if (satellitePollutionPanel != null) satellitePollutionPanel.render(deltaTime);
                break;
            default:
                break;
        }
    }

    // =========================================================================
    // ACTIVE PANEL
    // =========================================================================
    private void renderActivePanel() {
        if (activePanelName == null) return;
        boolean stateOwnsDock = isRightDockState();

        switch (activePanelName) {

            case "visualization":
                if (!stateOwnsDock) renderVisualizationControlPanel();
                break;

            case "polarIce":
                PolarIcePanel pip = (PolarIcePanel) panels.get("polarIce");
                if (!stateOwnsDock && pip != null) pip.render();
                break;
            case "planets":
                if (!stateOwnsDock && planetViewPanel != null) planetViewPanel.render(deltaTime);
                break;

            case "celestial":
                if (!stateOwnsDock && celestialObjectsPanel != null) celestialObjectsPanel.render(deltaTime);
                break;

            case "clouds":
                showTemperatureClouds = true;
                StateManager.getInstance().enableCloudsVisualization(true);
                break;

            case "satellites":
                showSatellitePollution = true;
                StateManager.getInstance().enableSatellitePollution(true);
                if (!stateOwnsDock && satellitePollutionPanel != null)
                    satellitePollutionPanel.render(deltaTime);
                break;

            case "blackhole":
                // Bug 12 fix: this used to be `break;` — an empty case that rendered
                // nothing, giving no feedback that anything had happened. Now shows
                // a small info panel with a way back, like the other Space panels.
                if (!stateOwnsDock) renderBlackHolePanel();
                break;

            // ── Climate Issues ────────────────────────────────────────────────
            case "global_warming":
                renderClimateIssuePanel(
                    "Global Warming", "temperature",
                    "Heat map particles show temperature anomalies\n" +
                    "across regions using real NASA data.\n\n" +
                    "Red = warming   Blue = cooling\n" +
                    "Arctic amplification shown at poles.");
                if (shouldRenderClimateExplorer())
                    threeViewPanel.render(deltaTime, layoutManager.get().rightContent);
                break;

            case "deforestation":
                renderClimateIssuePanel(
                    "Deforestation", "forest",
                    "Green = healthy forest   Red = deforested\n\n" +
                    "Data: FAO Global Forest Resources Assessment.\n" +
                    "Regions: Amazon, Congo Basin, SE Asia.");
                if (shouldRenderClimateExplorer())
                    threeViewPanel.render(deltaTime, layoutManager.get().rightContent);
                break;

            case "sea_level":
                renderClimateIssuePanel(
                    "Sea Level Rise", "sea_level",
                    "Blue particles mark at-risk coastal cities.\n\n" +
                    "Data: NASA satellite altimetry.\n" +
                    "Baseline: 1993. Values in mm of rise.");
                if (shouldRenderClimateExplorer())
                    threeViewPanel.render(deltaTime, layoutManager.get().rightContent);
                break;

            case "ocean_acid":
                renderClimateIssuePanel(
                    "Ocean Acidification", "ocean_ph",
                    "Ocean pH data shows changes in seawater acidity.\n\n" +
                    "Data: NOAA ocean chemistry observations.");
                if (shouldRenderClimateExplorer())
                    threeViewPanel.render(deltaTime, layoutManager.get().rightContent);
                break;

            case "extreme_weather":
                renderClimateIssuePanel(
                    "Extreme Weather", "disasters",
                    "Orange particles show global disaster hotspots.\n\n" +
                    "Data: EM-DAT International Disaster Database.\n" +
                    "Includes hurricanes, floods, droughts.");
                if (shouldRenderClimateExplorer())
                    threeViewPanel.render(deltaTime, layoutManager.get().rightContent);
                break;

            case "arctic_ice":
                renderClimateIssuePanel(
                    "Arctic Ice Loss", "temperature",
                    "Arctic ice has declined 13% per decade.\n" +
                    "Summer ice may disappear before 2050.\n\n" +
                    "Press N - North Pole view\n" +
                    "Press M - South Pole view");
                if (shouldRenderClimateExplorer())
                    threeViewPanel.render(deltaTime, layoutManager.get().rightContent);
                break;
            case "co2":
                renderClimateIssuePanel(
                    "CO2 Emissions", "co2",
                    "Atmospheric CO2 and national emissions link the source with the global concentration.");
                if (shouldRenderClimateExplorer())
                    threeViewPanel.render(deltaTime, layoutManager.get().rightContent);
                break;
            case "emissions":
                renderClimateIssuePanel(
                    "Country Emissions",
                    "emissions",
                    "Particle COLOR = climate action rating:\n" +
                    "  Green = 1.5C compatible\n" +
                    "  Yellow = Insufficient\n" +
                    "  Red = Critically insufficient\n\n" +
                    "Particle SIZE = emissions volume\n\n" +
                    "Source: Climate Action Tracker 2026");
                if (shouldRenderClimateExplorer())
                    threeViewPanel.render(deltaTime, layoutManager.get().rightContent);
                break;

            case "threeview":
                if (shouldRenderClimateExplorer())
                    threeViewPanel.render(deltaTime, layoutManager.get().rightContent);
                break;
        }
            
    }

    private boolean shouldRenderClimateExplorer() {
        if (threeViewPanel == null || !threeViewPanel.isVisible()) return false;
        AppState state = StateManager.getInstance().getCurrentState();
        return state == AppState.MAIN_VIEW || state == AppState.MAIN_GLOBE
            || state == AppState.ISSUE_SELECTION;
    }

    private boolean isRightDockState() {
        AppState state = StateManager.getInstance().getCurrentState();
        return state == AppState.SOLUTIONS_VIEW || state == AppState.TIMELINE_VIEW
            || state == AppState.TIMELINE_SIMULATION || state == AppState.ISSUE_DEEP_DIVE
            || state == AppState.DATA_VISUALIZATION || state == AppState.IMPACT_VISUALIZATION
            || state == AppState.DONATION_VIEW || state == AppState.SETTINGS
            || state == AppState.TEMPERATURE_VISUALIZATION;
    }
    
    // =========================================================================
    // BLACK HOLE PANEL — Bug 12 fix: previously this case rendered nothing at all
    // =========================================================================
    private void renderBlackHolePanel() {
        applyPanelBounds(layoutManager.get().rightContent);
 
        if (ImGui.begin("Black Hole Journey", imgui.flag.ImGuiWindowFlags.NoResize)) {
            if (ImGui.button("[X] Back to Globe", ImGui.getContentRegionAvailX(), 28.0f))
                returnToGlobe();
            ImGui.spacing();
            ImGui.textWrapped(
                "Traveling toward Sagittarius A*, the supermassive black hole " +
                "at the center of the Milky Way.");
            ImGui.spacing();
            ImGui.separator();
            ImGui.text("Press R at any time to return to Earth");
            ImGui.spacing();
 
            // Bug 12 fix: only flips the StateManager flag — Application's
            // syncRendererStates() owns starting/stopping the camera journey,
            // the renderer, and the narration, exactly like the B key does.
            if (ImGui.button("Return to Earth", ImGui.getContentRegionAvailX(), 30)) {
                returnToGlobe();
            }
        }
        ImGui.end();
    }

    // =========================================================================
    // CLIMATE ISSUE PANEL — live data + particle toggle + narration button
    // =========================================================================
    private void renderClimateIssuePanel(String title, String particleLayer,
                                          String description) {
        applyPanelBounds(layoutManager.get().leftPrimary);

        if (ImGui.begin(title, imgui.flag.ImGuiWindowFlags.NoResize)) {

            if (mainGlobePanel != null) mainGlobePanel.renderGlobeViewControls();

            // Live indicator from ClimateModel
            com.climasim.core.ClimatePrediction p =
                com.climasim.core.ClimateModel.getInstance().getCurrentPrediction();
            int year = StateManager.getInstance().getSelectedYear();

            String provenance = "Observed";
            if (year > 2024 && p != null && p.getForecast() != null) {
                com.climasim.ml.ClimateForecastEngine.Estimate estimate = p.getForecast().estimate(
                    com.climasim.ml.ClimateForecastEngine.Indicator.TEMPERATURE);
                if (estimate != null) provenance = estimate.provenance().toString().replace('_', ' ');
            }
            ImGui.textColored(0.4f, 0.8f, 1f, 1f, "Year: " + year + "  [" + provenance + "]");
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
            float rowWidth = ImGui.getContentRegionAvailX();
            float halfWidth = UILayoutManager.buttonWidth(rowWidth, 2, ImGui.getStyle().getItemSpacingX());
            if (particleLayer != null && particleLayerCallback != null) {
                if (ImGui.button("Show on Globe", halfWidth, 28)) {
                    ClimateIssueOption option = ClimateIssueOption.forLayer(particleLayer);
                    activateClimateIssue(option == null ? panelNameForTitle(title) : option.panelName(),
                        particleLayer, null);
                }
                ImGui.sameLine();
                if (ImGui.button("Hide Particles", halfWidth, 28)) {
                    for (String l : climateParticleLayerNames()) setParticleLayer(l, false);
                }
            }

            // Narration state is keyed to this issue and year. A track from
            // another panel/year leaves this button ready to replace it.
            String issueKey = titleToNarrationDataType(title);
            boolean playing = issueNarrationPlayingCallback != null
                ? issueNarrationPlayingCallback.test(issueKey, year)
                : narrationPlayingCallback != null && Boolean.TRUE.equals(narrationPlayingCallback.get());

            if (playing) {
                ImGui.pushStyleColor(imgui.flag.ImGuiCol.Button, 0.7f, 0.2f, 0.2f, 1f);
                if (ImGui.button("Stop Narration", rowWidth, 28))
                    if (stopNarrationCallback != null) stopNarrationCallback.run();
                ImGui.popStyleColor();
            } else {
                ImGui.pushStyleColor(imgui.flag.ImGuiCol.Button, 0.15f, 0.5f, 0.15f, 1f);
                if (ImGui.button("Narrate", rowWidth, 28) && issueNarrationCallback != null) {
                    issueNarrationCallback.accept(new com.climasim.narration.NarrationRequest(
                        issueKey, year, null, buildIssueNarration(title, p, year)));
                }
                ImGui.popStyleColor();
            }

            ImGui.spacing();
            float footerWidth = UILayoutManager.buttonWidth(ImGui.getContentRegionAvailX(), 3,
                ImGui.getStyle().getItemSpacingX());
            if (ImGui.button("Close", footerWidth, 28)) {
                setActivePanel("threeview");
                if (threeViewPanel != null) threeViewPanel.setVisible(true);
            }
            ImGui.sameLine();
            if (ImGui.button("Timeline", footerWidth, 28)) {
                navigateToTimeline();
            }
            ImGui.sameLine();
            if (ImGui.button("Solutions", footerWidth, 28)) {
                ClimateTopic topic = titleToClimateTopic(title);
                SolutionType type  = topic == null ? null : titleToSolutionType(title);
                StateManager.getInstance().setSolutionsContext(null, null, topic, type);
                StateManager.getInstance().setSelectedIssue(null);
                StateManager.getInstance().showSolutionsView();
                setActivePanel(null);
            }
        }
        ImGui.end();
    }
    private String titleToNarrationDataType(String title) {
        switch (title) {
            case "Global Warming":        return "global_warming";
            case "CO2 Emissions":         return "co2";
            case "Deforestation":         return "deforestation";
            case "Sea Level Rise":        return "sea_level_rise";
            case "Ocean Acidification":   return "ocean_ph";
            case "Extreme Weather":       return "extreme_weather";
            case "Arctic Ice Loss":       return "arctic_ice";
            case "Country Emissions":     return "country_emissions";
            default:                      return title;
        }
    }

    private String panelNameForTitle(String title) {
        for (ClimateIssueOption option : ClimateIssueOption.all())
            if (option.label().equals(title)) return option.panelName();
        return "global_warming";
    }

    private boolean isClimateIssuePanel(String panelName) {
        return "global_warming".equals(panelName) || "emissions".equals(panelName)
            || "co2".equals(panelName)
            || "deforestation".equals(panelName) || "sea_level".equals(panelName)
            || "ocean_acid".equals(panelName) || "extreme_weather".equals(panelName)
            || "arctic_ice".equals(panelName);
    }

    private void renderLeftPrimaryFallback() {
        AppState state = StateManager.getInstance().getCurrentState();
        boolean panelStateOwnsLeft = state == AppState.WELCOME
            || state == AppState.MAIN_VIEW || state == AppState.MAIN_GLOBE
            || state == AppState.ISSUE_SELECTION;
        if (panelStateOwnsLeft || isClimateIssuePanel(activePanelName)) return;
        if (mainGlobePanel != null) mainGlobePanel.render();
    }

    private void renderLocationInsight() {
        AppState state = StateManager.getInstance().getCurrentState();
        if (state == AppState.WELCOME || threeViewPanel == null || particleVisualizer == null) return;
        if (particleVisualizer.getSelectedParticle() != null || threeViewPanel.hasPinnedLocationProfile())
            threeViewPanel.renderLocationInsight(layoutManager.get().leftInsight);
    }

    private String rightDockTitle() {
        AppState state = StateManager.getInstance().getCurrentState();
        switch (state) {
            case SOLUTIONS_VIEW: return "Solutions";
            case TIMELINE_VIEW: case TIMELINE_SIMULATION: return "Timeline & Forecast";
            case ISSUE_DEEP_DIVE: return "Issue Analysis";
            case DATA_VISUALIZATION: return "Climate Data";
            case IMPACT_VISUALIZATION: return "Impact Analysis";
            case DONATION_VIEW: return "Climate Action";
            case SETTINGS: return "Settings";
            case TEMPERATURE_VISUALIZATION: return "Temperature Analysis";
            default: break;
        }
        if ("polarIce".equals(activePanelName)) return "Polar Ice Analysis";
        if ("visualization".equals(activePanelName)) return "Visualization Controls";
        if ("planets".equals(activePanelName)) return "Solar System";
        if ("satellites".equals(activePanelName)) return "Satellite Pollution";
        if ("blackhole".equals(activePanelName)) return "Black Hole Journey";
        return "Climate Explorer";
    }

    private void renderDockHeader() {
        UILayoutManager.Layout layout = layoutManager.get();
        applyPanelBounds(layout.dockHeader);
        if (!ImGui.begin("##RightDockHeader",
                imgui.flag.ImGuiWindowFlags.NoTitleBar | imgui.flag.ImGuiWindowFlags.NoResize
                    | imgui.flag.ImGuiWindowFlags.NoMove | imgui.flag.ImGuiWindowFlags.NoScrollbar
                    | imgui.flag.ImGuiWindowFlags.NoSavedSettings)) {
            ImGui.end();
            return;
        }

        String title = rightDockTitle();
        boolean docked = !"Climate Explorer".equals(title);
        if (docked) {
            float headerWidth = ImGui.getContentRegionAvailX();
            float backWidth = Math.min(142.0f, headerWidth * 0.46f);
            if (ImGui.button("< Climate Explorer", backWidth, 28.0f)) openExplorerDock();
            ImGui.sameLine();
            String shortTitle = title.length() > 9 ? title.substring(0, 8) + "..." : title;
            ImGui.textDisabled(shortTitle);
            ImGui.sameLine();
            float closeWidth = Math.min(52.0f, ImGui.getContentRegionAvailX());
            ImGui.setCursorPosX(Math.max(ImGui.getCursorPosX(),
                ImGui.getWindowWidth() - closeWidth - ImGui.getStyle().getWindowPaddingX()));
            if (ImGui.button("Close", closeWidth, 28.0f)) closeRightDock();
        } else {
            ImGui.textColored(0.55f, 0.86f, 1.0f, 1.0f, "CLIMATE EXPLORER");
        }
        ImGui.end();
    }

    private void openExplorerDock() {
        StateManager.getInstance().setState(AppState.MAIN_GLOBE);
        if (!isClimateIssuePanel(activePanelName) && !"threeview".equals(activePanelName))
            setActivePanel(null);
        activePanelName = "threeview";
        if (threeViewPanel != null) threeViewPanel.setVisible(true);
    }

    private void closeRightDock() {
        StateManager.getInstance().setState(AppState.MAIN_GLOBE);
        if (activePanelName != null && !isClimateIssuePanel(activePanelName)
                && !"threeview".equals(activePanelName)) setActivePanel(null);
        if (activePanelName == null) activePanelName = "threeview";
        if (threeViewPanel != null) threeViewPanel.setVisible(true);
    }

    private boolean navButton(String label, boolean active) {
        float measuredWidth = UILayoutManager.measuredNavButtonWidth(ImGui.calcTextSize(label).x, 1.18f);
        return navButton(label, active, measuredWidth);
    }

    private boolean navButton(String label, boolean active, float width) {
        if (active) ImGui.pushStyleColor(imgui.flag.ImGuiCol.Button, 0.12f, 0.48f, 0.68f, 1.0f);
        else ImGui.pushStyleColor(imgui.flag.ImGuiCol.Button, 0.12f, 0.20f, 0.31f, 1.0f);
        ImGui.pushStyleColor(imgui.flag.ImGuiCol.ButtonHovered, 0.20f, 0.56f, 0.76f, 1.0f);
        ImGui.pushStyleColor(imgui.flag.ImGuiCol.ButtonActive, 0.09f, 0.38f, 0.56f, 1.0f);
        boolean clicked = ImGui.button(label, width, 30.0f);
        ImGui.popStyleColor(3);
        return clicked;
    }

    private boolean exitNavButton() {
        ImGui.pushStyleColor(imgui.flag.ImGuiCol.Button, 0.30f, 0.10f, 0.14f, 1.0f);
        ImGui.pushStyleColor(imgui.flag.ImGuiCol.ButtonHovered, 0.72f, 0.16f, 0.22f, 1.0f);
        ImGui.pushStyleColor(imgui.flag.ImGuiCol.ButtonActive, 0.55f, 0.08f, 0.12f, 1.0f);
        boolean clicked = ImGui.button("Exit", UILayoutManager.EXIT_BUTTON_WIDTH, 30.0f);
        ImGui.popStyleColor(3);
        return clicked;
    }

    private void renderTopNavigationBar() {
        imgui.ImGuiViewport viewport = ImGui.getMainViewport();
        ImGui.pushStyleVar(imgui.flag.ImGuiStyleVar.WindowRounding, 0.0f);
        ImGui.pushStyleVar(imgui.flag.ImGuiStyleVar.WindowPadding, 8.0f, 4.0f);
        ImGui.setNextWindowPos(viewport.getWorkPosX(), viewport.getWorkPosY(), imgui.flag.ImGuiCond.Always);
        ImGui.setNextWindowSize(viewport.getWorkSizeX(), UILayoutManager.TOP_BAR_HEIGHT,
            imgui.flag.ImGuiCond.Always);
        ImGui.setNextWindowBgAlpha(1.0f);
        int flags = imgui.flag.ImGuiWindowFlags.NoTitleBar | imgui.flag.ImGuiWindowFlags.NoResize
            | imgui.flag.ImGuiWindowFlags.NoMove | imgui.flag.ImGuiWindowFlags.NoScrollbar
            | imgui.flag.ImGuiWindowFlags.NoScrollWithMouse | imgui.flag.ImGuiWindowFlags.NoSavedSettings;
        if (ImGui.begin("##ClimaSimTopNavigation", flags)) {
            imguiApi.setWindowFontScale(1.18f);
            AppState state = StateManager.getInstance().getCurrentState();
            AppViewMode mode = StateManager.getInstance().getActiveViewMode();
            if (mode.isSpaceMode()) {
                if (navButton("Back to Globe", false)) returnToGlobe();
                ImGui.sameLine();
                if (navButton("Space Journey", mode == AppViewMode.SPACE_JOURNEY))
                    setActiveViewMode(AppViewMode.SPACE_JOURNEY);
            } else {
                boolean climateActive = state == AppState.ISSUE_SELECTION || isClimateIssuePanel(activePanelName);
                if (navButton("Climate Issues", climateActive)) openClimateIssuePicker();
                ImGui.sameLine();
                if (navButton("Timeline & Forecast",
                        state == AppState.TIMELINE_VIEW || state == AppState.TIMELINE_SIMULATION))
                    navigateToTimeline();
                ImGui.sameLine();
                if (navButton("Polar Ice", mode == AppViewMode.POLAR_ICE || "polarIce".equals(activePanelName))) {
                    setActiveViewMode(AppViewMode.POLAR_ICE);
                    if (polarPoleSelectionCallback != null) polarPoleSelectionCallback.accept(true);
                }
                ImGui.sameLine();
                if (navButton("Space Journey", false)) setActiveViewMode(AppViewMode.SPACE_JOURNEY);
            }

            if (debugUiEnabled) {
                ImGui.sameLine();
                if (navButton("Debug", false)) ImGui.openPopup("##debugNavPopup");
                if (ImGui.beginPopup("##debugNavPopup")) {
                    if (ImGui.menuItem("FPS Overlay", "F3", showFPSOverlay)) showFPSOverlay = !showFPSOverlay;
                    if (ImGui.menuItem("Demo Window", "F1", showDemoWindow)) showDemoWindow = !showDemoWindow;
                    if (ImGui.menuItem("Visualization Controls", "", "visualization".equals(activePanelName)))
                        setActivePanel("visualization".equals(activePanelName) ? null : "visualization");
                    ImGui.endPopup();
                }
            }

            if (notificationText != null && System.currentTimeMillis() < notificationExpiryMillis) {
                ImGui.sameLine();
                ImGui.textDisabled(notificationText.length() > 34
                    ? notificationText.substring(0, 31) + "..." : notificationText);
            }
            if (showFPSOverlay) {
                ImGui.sameLine();
                ImGui.textDisabled(String.format("%.1f FPS", fps));
            }

            ImGui.setCursorPosX(Math.max(ImGui.getCursorPosX() + 8.0f,
                UILayoutManager.topBarRightGroupStart(ImGui.getWindowWidth())));
            if (navButton("Reset View [R]", false, UILayoutManager.RESET_BUTTON_WIDTH) && camera != null)
                camera.resetToEarthView();
            ImGui.sameLine();
            if (navButton("Welcome", false, UILayoutManager.WELCOME_BUTTON_WIDTH)) {
                setActiveViewMode(AppViewMode.WELCOME);
            }
            ImGui.sameLine();
            if (exitNavButton()) requestExit();
            imguiApi.setWindowFontScale(1.0f);
            imgui.ImVec2 pos = ImGui.getWindowPos();
            imgui.ImVec2 size = ImGui.getWindowSize();
            ImGui.getWindowDrawList().addLine(pos.x, pos.y + size.y - 1.0f,
                pos.x + size.x, pos.y + size.y - 1.0f, 0xFF48B9E8, 2.0f);
        }
        ImGui.end();
        ImGui.popStyleVar(2);
    }

    private String buildIssueNarration(String title,
            com.climasim.core.ClimatePrediction prediction, int year) {
        if (prediction == null) return title + " climate data for " + year + " is being analyzed.";
        switch (title) {
            case "Global Warming":
                return String.format("In %d, the global temperature anomaly is %+.2f degrees Celsius. %s",
                    year, prediction.getTemperatureAnomaly(), safeSummary(prediction));
            case "Deforestation":
                return String.format("In %d, estimated forest cover is %.0f million hectares. %s",
                    year, prediction.getForestCover(), safeSummary(prediction));
            case "Sea Level Rise":
                return String.format("In %d, global sea level rise is %.0f millimeters. %s",
                    year, prediction.getSeaLevelRise(), safeSummary(prediction));
            case "Ocean Acidification":
                return String.format("In %d, atmospheric carbon dioxide is %.1f parts per million. Rising carbon dioxide contributes to ocean acidification. %s",
                    year, prediction.getCo2Level(), safeSummary(prediction));
            case "Extreme Weather":
                return String.format("In %d, extreme weather and climate-related disasters continue to affect communities worldwide. %s",
                    year, safeSummary(prediction));
            case "Arctic Ice Loss":
                return String.format("In %d, Arctic sea ice extent is %.1f million square kilometers. %s",
                    year, prediction.getArcticIceExtent(), safeSummary(prediction));
            case "Country Emissions":
                return String.format("In %d, carbon dioxide levels are %.1f parts per million. %s",
                    year, prediction.getCo2Level(), safeSummary(prediction));
            default:
                return title + " climate data for " + year + ". " + safeSummary(prediction);
        }
    }

    private String safeSummary(com.climasim.core.ClimatePrediction prediction) {
        String summary = prediction.getSummary();
        return summary == null || summary.isBlank() ? "" : summary;
    }
    // =========================================================================
    // MENU BAR
    // =========================================================================
    private void renderMenuBar() {
        if (!ImGui.beginMainMenuBar()) return;

        if (ImGui.beginMenu("Globe")) {
            if (ImGui.menuItem("Welcome Screen")) {
                setActiveViewMode(AppViewMode.WELCOME);
            }
            if (ImGui.menuItem("Main View")) {
                returnToGlobe();
            }
            ImGui.separator();
            // ── View mode toggle ──────────────────────────────────────────────
            // Explorer = full daylight, NASA-style (default for climate analysis)
            // Realistic = real day/night terminator (used in space/orbital view)
            boolean isExplorer = (globe != null && globe.isExplorerMode());
            if (ImGui.menuItem("Explorer Mode (Full Daylight)", "", isExplorer)) {
                if (globe != null) globe.setExplorerMode(true);
            }
            if (ImGui.menuItem("Realistic Mode (Day/Night)", "", !isExplorer)) {
                if (globe != null) globe.setExplorerMode(false);
            }
            ImGui.separator();
            if (ImGui.menuItem("Exit")) requestExit();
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
            if (ImGui.menuItem("CO2 Emissions",       "", "co2".equals(activePanelName)))
                toggleIssuePanel("co2", "co2");
            if (ImGui.menuItem("Country Emissions", "", "emissions".equals(activePanelName)))
                toggleIssuePanel("emissions", "emissions");
            if (ImGui.menuItem("Deforestation",       "", "deforestation".equals(activePanelName)))
                toggleIssuePanel("deforestation",   "forest");
            if (ImGui.menuItem("Sea Level Rise",      "", "sea_level".equals(activePanelName)))
                toggleIssuePanel("sea_level",       "sea_level");
            if (ImGui.menuItem("Ocean Acidification", "", "ocean_acid".equals(activePanelName)))
                toggleIssuePanel("ocean_acid",      "ocean_ph");
            if (ImGui.menuItem("Extreme Weather",     "", "extreme_weather".equals(activePanelName)))
                toggleIssuePanel("extreme_weather", "disasters");
            if (ImGui.menuItem("Arctic Ice",          "", "arctic_ice".equals(activePanelName)))
                toggleIssuePanel("arctic_ice",      "temperature");
            ImGui.separator();
            // menu bar's "View Solutions" — deliberate browse-everything, not tied to one issue:
            if (ImGui.menuItem("View Solutions")) {
                StateManager.getInstance().clearSolutionsFilter();
                StateManager.getInstance().setSelectedIssue(null);
                StateManager.getInstance().setSolutionsBrowseAll(true);
                StateManager.getInstance().showSolutionsView();
                setActivePanel(null);
            }
            ImGui.endMenu();
        }

        if (ImGui.beginMenu("Space")) {
            if (ImGui.menuItem("Solar System", "", modeIs(AppViewMode.SPACE_JOURNEY)))
                setActiveViewMode(AppViewMode.SPACE_JOURNEY);
            if (ImGui.menuItem("Satellites & Kessler", "", modeIs(AppViewMode.SATELLITE_KESSLER)))
                setActiveViewMode(AppViewMode.SATELLITE_KESSLER);
            if (ImGui.menuItem("Black Hole Journey", "", modeIs(AppViewMode.BLACK_HOLE)))
                setActiveViewMode(AppViewMode.BLACK_HOLE);
            ImGui.endMenu();
        }

        if (ImGui.beginMenu("Polar Ice")) {
            if (ImGui.menuItem("North Pole (N key)")) {
                setActiveViewMode(AppViewMode.POLAR_ICE);
                if (polarPoleSelectionCallback != null) polarPoleSelectionCallback.accept(true);
                else setActivePanel("polarIce");
            }
            if (ImGui.menuItem("South Pole (M key)")) {
                setActiveViewMode(AppViewMode.POLAR_ICE);
                if (polarPoleSelectionCallback != null) polarPoleSelectionCallback.accept(false);
                else setActivePanel("polarIce");
            }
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
    private SolutionType titleToSolutionType(String title) {
        switch (title) {
            case "Global Warming":      return SolutionType.RENEWABLE_ENERGY;
            case "Deforestation":       return SolutionType.CONSERVATION;   // was REFORESTATION
            case "Sea Level Rise":      return SolutionType.CONSERVATION;
            case "Ocean Acidification": return SolutionType.CARBON_CAPTURE;
            case "Extreme Weather":     return SolutionType.TECHNOLOGY;     // was POLICY_CHANGE
            case "Arctic Ice Loss":     return SolutionType.CONSERVATION;
            case "Country Emissions":   return SolutionType.RENEWABLE_ENERGY;
            case "CO2":                 return SolutionType.CARBON_CAPTURE;
            default:                    return SolutionType.TECHNOLOGY;
        }
    }

    // =========================================================================
    // ISSUE TOGGLE HELPER
    // =========================================================================
    public void toggleIssuePanel(String panelName, String particleLayer) {
        boolean closing = panelName.equals(activePanelName);
 
        // Clear all particle layers first
        for (String l : climateParticleLayerNames()) setParticleLayer(l, false);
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
            if (particleLayer != null) {
                setParticleLayer(particleLayer, true);
                int yr = com.climasim.state.StateManager.getInstance().getSelectedYear();
                com.climasim.state.StateManager.getInstance().setSelectedYear(yr);
            }
 
            // ✅ Open ThreeViewPanel automatically
            if (threeViewPanel != null)
                threeViewPanel.onLayerActivated(panelName);
 
            // ✅ Set timeline active layer
            if (timelineSimulationPanel != null)
                timelineSimulationPanel.setActiveLayer(
                    particleLayer != null ? particleLayer : panelName);
 
            setActivePanel(panelName);
        }
    }
    public void setGlobeForTimeline(com.climasim.globe.Globe g) {
        if (timelineSimulationPanel != null)
            timelineSimulationPanel.setGlobe(g);
    }
    public void setFramebufferSize(int w, int h) {
      framebufferSize[0] = w;
      framebufferSize[1] = h;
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
                if (!isClimateIssuePanel(activePanelName)) {
                    if (mainGlobePanel != null) mainGlobePanel.render();
                    else renderMainViewFallback();
                }
                break;
            case ISSUE_SELECTION:
                if (issueSelectionPanel != null) issueSelectionPanel.render();
                else renderIssueSelectionFallback(); break;
            case ISSUE_DEEP_DIVE:
                if (issueDeepDivePanel != null) issueDeepDivePanel.render();
                else renderMainViewFallback(); break;
            case DATA_VISUALIZATION:
                if (dataVisualizationPanel != null) dataVisualizationPanel.render();
                else renderDataVisualizationFallback(); break;
            case TIMELINE_VIEW: case TIMELINE_SIMULATION:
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
            case IMPACT_VISUALIZATION:
                if (impactVisualizationPanel != null) impactVisualizationPanel.render(deltaTime);
                else renderMainViewFallback(); break;
            case SETTINGS:
                if (settingsPanel != null) settingsPanel.render();
                else renderMainViewFallback(); break;
            case LOADING:
                renderLoadingFallback(); break;
            case ERROR:
                renderErrorFallback(); break;
        }
    }

    private void renderLoadingFallback() {
        applyPanelBounds(layoutManager.get().rightContent);
        if (ImGui.begin("Loading",
                imgui.flag.ImGuiWindowFlags.NoResize | imgui.flag.ImGuiWindowFlags.NoTitleBar)) {
            ImGui.text("Loading...");
        }
        ImGui.end();
    }

    private void renderErrorFallback() {
        applyPanelBounds(layoutManager.get().rightContent);
        if (ImGui.begin("Error", imgui.flag.ImGuiWindowFlags.NoResize)) {
            ImGui.textColored(1f, 0.3f, 0.3f, 1f, "Something went wrong.");
            if (ImGui.button("Back to Main View", ImGui.getContentRegionAvailX(), 30))
                StateManager.getInstance().setState(AppState.MAIN_VIEW);
        }
        ImGui.end();
    }

    // =========================================================================
    // FALLBACKS
    // =========================================================================
    private void renderFallbackWelcomeScreen() {
        applyPanelBounds(layoutManager.get().rightContent);
        if (ImGui.begin("Welcome to ClimaSim",
                imgui.flag.ImGuiWindowFlags.NoResize |
                imgui.flag.ImGuiWindowFlags.NoMove   |
                imgui.flag.ImGuiWindowFlags.NoCollapse)) {
            ImGui.text("Welcome to ClimaSim");
            ImGui.separator();
            ImGui.text("Interactive Climate Visualization Platform");
            ImGui.spacing();
            if (ImGui.button("Start Exploring", ImGui.getContentRegionAvailX(), 40))
                setActiveViewMode(AppViewMode.GLOBE);
        }
        ImGui.end();
    }

    private void renderMainViewFallback() {
        applyPanelBounds(layoutManager.get().leftPrimary);
        if (ImGui.begin("ClimaSim Controls", imgui.flag.ImGuiWindowFlags.NoResize)) {
            ImGui.text("State: " + StateManager.getInstance().getCurrentState().name());
            if (ImGui.button("Back to Welcome", ImGui.getContentRegionAvailX(), 30))
                setActiveViewMode(AppViewMode.WELCOME);
        }
        ImGui.end();
    }

    private void renderIssueSelectionFallback() {
        applyPanelBounds(layoutManager.get().leftPrimary);
        if (ImGui.begin("Issue Selection", imgui.flag.ImGuiWindowFlags.NoResize)) {
            ImGui.text("Climate Issues");
            ImGui.separator();
            if (ImGui.button("Back to Main View", ImGui.getContentRegionAvailX(), 30))
                StateManager.getInstance().setState(AppState.MAIN_VIEW);
        }
        ImGui.end();
    }

    private void renderSolutionsFallback() {
        applyPanelBounds(layoutManager.get().rightContent);
        if (ImGui.begin("Solutions", imgui.flag.ImGuiWindowFlags.NoResize)) {
            ImGui.text("Climate Solutions");
            if (ImGui.button("Back to Main View", ImGui.getContentRegionAvailX(), 30))
                StateManager.getInstance().setState(AppState.MAIN_VIEW);
        }
        ImGui.end();
    }

    private void renderDonationsFallback() {
        applyPanelBounds(layoutManager.get().rightContent);
        if (ImGui.begin("Donations", imgui.flag.ImGuiWindowFlags.NoResize)) {
            ImGui.text("Climate Donations");
            if (ImGui.button("Back to Main View", ImGui.getContentRegionAvailX(), 30))
                StateManager.getInstance().setState(AppState.MAIN_VIEW);
        }
        ImGui.end();
    }

    private void renderTemperatureVisualizationFallback() {
        applyPanelBounds(layoutManager.get().rightContent);
        if (ImGui.begin("Temperature Visualization")) {
            ImGui.text("Global Temperature Analysis");
            ImGui.separator();
            ImGui.textWrapped("Heat map particles show temperature changes.");
            if (ImGui.button("Exit Temperature View", ImGui.getContentRegionAvailX(), 30))
                StateManager.getInstance().exitTemperatureVisualization();
        }
        ImGui.end();
    }

    private void renderDataVisualizationFallback() {
        applyPanelBounds(layoutManager.get().rightContent);
        if (ImGui.begin("Climate Issues - Select to Explore")) {
            ImGui.text("Available Climate Issues");
            ImGui.separator();
            if (ImGui.button("Global Temperature Rise", ImGui.getContentRegionAvailX(), 40))
                StateManager.getInstance().setState(AppState.ISSUE_DEEP_DIVE);
            if (ImGui.button("Sea Level Rise", ImGui.getContentRegionAvailX(), 40))
                StateManager.getInstance().setState(AppState.ISSUE_DEEP_DIVE);
            if (ImGui.button("Arctic Ice Melting", ImGui.getContentRegionAvailX(), 40))
                StateManager.getInstance().setState(AppState.ISSUE_DEEP_DIVE);
            if (ImGui.button("Back to Main View", ImGui.getContentRegionAvailX(), 30))
                StateManager.getInstance().setState(AppState.MAIN_VIEW);
        }
        ImGui.end();
    }

    private void renderVisualizationControlPanel() {
        applyPanelBounds(layoutManager.get().rightContent);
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
    public void setParticleVisualizer(ClimateParticleVisualizer visualizer) {
        this.particleVisualizer = visualizer;
    }
    // =========================================================================
    // PANEL MANAGEMENT
    // =========================================================================
    public void setActivePanel(String panelName) {
        if ("satellites".equals(panelName)) {
            setActiveViewMode(AppViewMode.SATELLITE_KESSLER);
            return;
        }
        if ("blackhole".equals(panelName)) {
            setActiveViewMode(AppViewMode.BLACK_HOLE);
            return;
        }
        if ("planets".equals(panelName) || "celestial".equals(panelName)) {
            setActiveViewMode(AppViewMode.SPACE_JOURNEY);
            return;
        }
        if ("polarIce".equals(panelName)
                && StateManager.getInstance().getActiveViewMode() != AppViewMode.POLAR_ICE) {
            setActiveViewMode(AppViewMode.POLAR_ICE);
            return;
        } else if (panelName != null && StateManager.getInstance().getActiveViewMode().isSpaceMode()) {
            returnToGlobe();
        }

        if (isNarrationPanel(activePanelName) && stopNarrationCallback != null)
            stopNarrationCallback.run();

        // ── Determine context ─────────────────────────────────────────────────
        boolean isClimateIssue = panelName != null && (
            panelName.equals("global_warming")  ||
            panelName.equals("co2")             ||
            panelName.equals("deforestation")   ||
            panelName.equals("sea_level")       ||
            panelName.equals("ocean_acid")      ||
            panelName.equals("extreme_weather") ||
            panelName.equals("arctic_ice")      ||
            panelName.equals("emissions"));

        // Switching TO timeline while a climate issue was active —
        // keep ThreeViewPanel alive (user is still in climate context)
        boolean wasClimateIssue = activePanelName != null && (
            activePanelName.equals("global_warming")  ||
            activePanelName.equals("co2")             ||
            activePanelName.equals("deforestation")   ||
            activePanelName.equals("sea_level")       ||
            activePanelName.equals("ocean_acid")      ||
            activePanelName.equals("extreme_weather") ||
            activePanelName.equals("arctic_ice")      ||
            activePanelName.equals("emissions"));

        boolean isTimelineSwitch = panelName == null && wasClimateIssue;
        AppState currentState = StateManager.getInstance().getCurrentState();
        boolean rightDockSwitch = currentState == AppState.SOLUTIONS_VIEW
            || currentState == AppState.TIMELINE_VIEW || currentState == AppState.TIMELINE_SIMULATION
            || currentState == AppState.ISSUE_DEEP_DIVE;

        // ── Close ThreeViewPanel ONLY when leaving climate context entirely ───
        // Guard: only call onLayerDeactivated if ThreeViewPanel is actually open
        if (!isClimateIssue && !isTimelineSwitch && !rightDockSwitch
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
        if ("blackhole".equals(activePanelName) && !"blackhole".equals(panelName)) {
            StateManager.getInstance().enableBlackHole(false);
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

    public void setActiveViewMode(AppViewMode nextMode) {
        if (nextMode == null) return;
        StateManager state = StateManager.getInstance();
        AppViewMode previous = state.getActiveViewMode();
        if (previous == nextMode) return;
        if (previous.isSpaceMode() && nextMode == AppViewMode.POLAR_ICE) {
            setActiveViewMode(AppViewMode.GLOBE);
            setActiveViewMode(AppViewMode.POLAR_ICE);
            return;
        }
        if (previous == AppViewMode.BLACK_HOLE && nextMode != AppViewMode.BLACK_HOLE
                && planetViewPanel != null) planetViewPanel.resetBlackHoleToggle();
        if (previous == AppViewMode.POLAR_ICE && nextMode != AppViewMode.POLAR_ICE)
            state.setPolarIceActive(false);

        if (previous.allowsClimateOverlays() && nextMode.isSpaceMode() && !hasStashedGlobeWorkspace) {
            stashedGlobeMode = previous;
            stashedGlobeState = state.getCurrentState();
            stashedGlobePanelName = activePanelName;
            stashedThreeViewVisible = threeViewPanel != null && threeViewPanel.isVisible();
            stashedCameraView = camera == null ? null : camera.captureViewSnapshot();
            stashedParticleLayers.clear();
            stashedParticleLayers.addAll(activeParticleLayers);
            hasStashedGlobeWorkspace = true;
            if (isNarrationPanel(activePanelName) && stopNarrationCallback != null)
                stopNarrationCallback.run();
            for (String layer : climateParticleLayerNames()) setParticleLayer(layer, false);
            state.exitTemperatureVisualization();
            state.enableCloudsVisualization(false);
            showTemperatureClouds = false;
            if (threeViewPanel != null) threeViewPanel.setVisible(false);
            activePanelName = null;
        }

        state.setActiveViewMode(nextMode);
        switch (nextMode) {
            case WELCOME:
                if (camera != null) {
                    if (stashedCameraView != null) camera.restoreViewSnapshot(stashedCameraView);
                    else if (previous.isSpaceMode()) camera.returnToEarth();
                }
                stashedCameraView = null;
                for (String layer : climateParticleLayerNames()) setParticleLayer(layer, false);
                state.exitTemperatureVisualization();
                state.enableCloudsVisualization(false);
                showTemperatureClouds = false;
                if (threeViewPanel != null) threeViewPanel.setVisible(false);
                state.enableCelestialObjects(false);
                state.enableSatellitePollution(false);
                state.enableBlackHole(false);
                state.returnToWelcome();
                activePanelName = null;
                hasStashedGlobeWorkspace = false;
                stashedParticleLayers.clear();
                break;
            case GLOBE:
                state.enableCelestialObjects(false);
                state.enableSatellitePollution(false);
                state.enableBlackHole(false);
                if (hasStashedGlobeWorkspace) {
                    AppViewMode restoredMode = stashedGlobeMode == AppViewMode.POLAR_ICE
                        ? AppViewMode.POLAR_ICE : AppViewMode.GLOBE;
                    state.setActiveViewMode(restoredMode);
                    state.setPolarIceActive(restoredMode == AppViewMode.POLAR_ICE);
                    state.setState(stashedGlobeState == null || stashedGlobeState == AppState.WELCOME
                        ? AppState.MAIN_GLOBE : stashedGlobeState);
                    if (camera != null && stashedCameraView != null)
                        camera.restoreViewSnapshot(stashedCameraView);
                    activePanelName = stashedGlobePanelName;
                    if (threeViewPanel != null) {
                        threeViewPanel.setVisible(stashedThreeViewVisible);
                        if (isClimateIssuePanel(activePanelName)) threeViewPanel.onLayerActivated(activePanelName);
                    }
                    for (String layer : stashedParticleLayers) setParticleLayer(layer, true);
                    stashedParticleLayers.clear();
                    stashedCameraView = null;
                    hasStashedGlobeWorkspace = false;
                } else {
                    state.setActiveViewMode(AppViewMode.GLOBE);
                    state.setState(AppState.MAIN_GLOBE);
                    if (previous == AppViewMode.POLAR_ICE && camera != null)
                        camera.resetToEarthView();
                    else if (previous.isSpaceMode() && camera != null) camera.returnToEarth();
                    activePanelName = null;
                }
                break;
            case POLAR_ICE:
                state.setPolarIceActive(true);
                activePanelName = "polarIce";
                break;
            case SPACE_JOURNEY:
                state.enableBlackHole(false);
                state.enableSatellitePollution(false);
                state.enableCelestialObjects(true);
                showCelestialObjects = true;
                showSatellitePollution = false;
                activePanelName = "planets";
                break;
            case BLACK_HOLE:
                state.enableCelestialObjects(false);
                state.enableSatellitePollution(false);
                state.enableBlackHole(true);
                showCelestialObjects = false;
                showSatellitePollution = false;
                activePanelName = "blackhole";
                break;
            case SATELLITE_KESSLER:
                state.enableCelestialObjects(false);
                state.enableBlackHole(false);
                state.enableSatellitePollution(true);
                showCelestialObjects = false;
                showSatellitePollution = true;
                activePanelName = "satellites";
                break;
        }
    }

    public void returnToGlobe() { setActiveViewMode(AppViewMode.GLOBE); }
    public AppViewMode getActiveViewMode() { return StateManager.getInstance().getActiveViewMode(); }
    public boolean isClimateOverlayRenderingEnabled() { return getActiveViewMode().allowsClimateOverlays(); }
    private boolean modeIs(AppViewMode mode) { return getActiveViewMode() == mode; }

    public void openClimateIssuePicker() {
        if (StateManager.getInstance().getActiveViewMode().isSpaceMode()) returnToGlobe();
        StateManager.getInstance().setActiveViewMode(AppViewMode.GLOBE);
        if (StateManager.getInstance().getCurrentState() == AppState.ISSUE_SELECTION) {
            StateManager.getInstance().setState(AppState.MAIN_GLOBE);
            if (activePanelName == null) activePanelName = "threeview";
            return;
        }
        if (activePanelName != null && !"threeview".equals(activePanelName)) setActivePanel(null);
        StateManager.getInstance().setState(AppState.ISSUE_SELECTION);
        activePanelName = "threeview";
        if (threeViewPanel != null) threeViewPanel.setVisible(true);
    }

    /** Idempotent issue selection shared by the top bar, rails, and profile links. */
    public void activateClimateIssue(String panelName, String particleLayer,
            com.climasim.visualization.ClimateParticleVisualizer.DataParticle keepFocus) {
        if (panelName == null) return;
        if (StateManager.getInstance().getActiveViewMode().isSpaceMode()) returnToGlobe();
        StateManager.getInstance().setActiveViewMode(AppViewMode.GLOBE);
        if (isNarrationPanel(activePanelName) && stopNarrationCallback != null)
            stopNarrationCallback.run();
        for (String layer : climateParticleLayerNames()) setParticleLayer(layer, false);
        StateManager.getInstance().exitTemperatureVisualization();
        if (particleLayer != null) setParticleLayer(particleLayer, true);
        StateManager.getInstance().setState(AppState.MAIN_GLOBE);
        if (threeViewPanel != null) {
            threeViewPanel.onLayerActivated(panelName);
            threeViewPanel.setVisible(true);
            if (keepFocus != null) threeViewPanel.pinLocationProfile(keepFocus);
        }
        if (keepFocus != null && globe != null) globe.setRotationPaused(true);
        if (timelineSimulationPanel != null)
            timelineSimulationPanel.setActiveLayer(particleLayer != null ? particleLayer : panelName);
        activePanelName = panelName;
    }

    private boolean isNarrationPanel(String panelName) {
        return "polarIce".equals(panelName)
            || "global_warming".equals(panelName)
            || "co2".equals(panelName)
            || "deforestation".equals(panelName)
            || "sea_level".equals(panelName)
            || "ocean_acid".equals(panelName)
            || "extreme_weather".equals(panelName)
            || "arctic_ice".equals(panelName)
            || "emissions".equals(panelName);
    }

    public String  getActivePanelName()              { return activePanelName; }
    public Object  getPanel(String name)             { return panels.get(name); }
    public void    registerPanel(String n, Object p) { panels.put(n, p); }
    public void showPanel(String name) {
        // Idempotent open. Do NOT delegate to setActivePanel's toggle logic here —
        // the N/M key handlers call showPanel("polarIce") every time either pole
        // is activated, even when "polarIce" is already the active panel from the
        // other pole. Using setActivePanel directly would toggle it closed.
        if (!name.equals(activePanelName)) {
            setActivePanel(name);
        }
    }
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
        if (panel != null) {
            panel.setVisible(true);
            if (activePanelName == null) activePanelName = "threeview";
        }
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

    public Globe getGlobe() { return globe; }

    public String getActiveClimateIssueLabel() {
        ClimateIssueOption option = ClimateIssueOption.forPanel(activePanelName);
        return option == null ? "Select Climate Issue" : option.label();
    }

    public void setGlobeModelSnapshot(Matrix4f model) {
        this.globeModelSnapshot = model == null ? null : new Matrix4f(model);
    }
    public void setPolarIceCameraForTimeline(
            com.climasim.core.PolarIceCameraController cam) {
        if (timelineSimulationPanel != null)
            timelineSimulationPanel.setPolarIceCamera(cam);
    }
    
    public void navigateToTimeline() {
        String currentPanel = activePanelName;
        // Pass active layer to timeline BEFORE state change
        if (timelineSimulationPanel != null)
            timelineSimulationPanel.setActiveLayer(isClimateIssuePanel(currentPanel)
                ? layerNameFromPanel(currentPanel) : null);
        StateManager.getInstance().showTimelineView();
        // Restore so ThreeViewPanel stays open
        activePanelName = currentPanel;
    }
    private String layerNameFromPanel(String panelName) {
        switch (panelName) {
            case "global_warming":  return "temperature";
            case "co2":             return "co2";
            case "deforestation":   return "forest";
            case "sea_level":       return "sea_level";
            case "extreme_weather": return "disasters";
            case "ocean_acid":      return "ocean_ph";
            case "arctic_ice":      return "arctic_ice";
            case "emissions":       return "emissions";
            default:                return panelName;
        }
    }

    public void initializeVisualizationPanels(Object hm, Object g, Object c) {}

    public void handleKeyInput(int key, int action) {
        if (action == GLFW_PRESS) {
            if (key == GLFW_KEY_D
                    && glfwGetKey(window, GLFW_KEY_LEFT_CONTROL) == GLFW_PRESS
                    && glfwGetKey(window, GLFW_KEY_LEFT_SHIFT) == GLFW_PRESS) {
                debugUiEnabled = !debugUiEnabled;
                return;
            }
            switch (key) {
                case GLFW_KEY_F1:     if (debugUiEnabled) showDemoWindow = !showDemoWindow; break;
                case GLFW_KEY_F3:     if (debugUiEnabled) showFPSOverlay = !showFPSOverlay; break;
                case GLFW_KEY_ESCAPE:
                    closeTopmostPanel();
                    break;
                case GLFW_KEY_H:
                    if (glfwGetKey(window, GLFW_KEY_LEFT_CONTROL) == GLFW_PRESS)
                        setActiveViewMode(AppViewMode.WELCOME);
                    break;
            }
        }
    }

    private void closeTopmostPanel() {
        StateManager state = StateManager.getInstance();
        if (state.getActiveViewMode().isSpaceMode()) {
            returnToGlobe();
        } else if (state.getCurrentState() == AppState.WELCOME) {
            return;
        } else if (state.getCurrentState() == AppState.DONATION_VIEW) {
            state.setState(AppState.SOLUTIONS_VIEW);
        } else if (isRightDockState()) {
            closeRightDock();
        } else if (state.getActiveViewMode() == AppViewMode.POLAR_ICE) {
            setActiveViewMode(AppViewMode.GLOBE);
        } else if (state.getCurrentState() == AppState.ISSUE_SELECTION
                || "threeview".equals(activePanelName)) {
            state.setState(AppState.MAIN_GLOBE);
            activePanelName = null;
            if (threeViewPanel != null) threeViewPanel.setVisible(false);
        } else if (activePanelName != null) {
            setActivePanel(null);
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
        notificationText = title == null || title.isBlank() ? message : title + ": " + message;
        notificationExpiryMillis = System.currentTimeMillis() + 3500L;
        System.out.println("[UI] " + notificationText);
    }
}
