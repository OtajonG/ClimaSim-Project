package com.climasim.core;

import java.nio.IntBuffer;
import java.util.List;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import static org.lwjgl.glfw.Callbacks.glfwFreeCallbacks;
import static org.lwjgl.glfw.GLFW.GLFW_CONTEXT_VERSION_MAJOR;
import static org.lwjgl.glfw.GLFW.GLFW_CONTEXT_VERSION_MINOR;
import static org.lwjgl.glfw.GLFW.GLFW_FALSE;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_A;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_B;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_D;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_E;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_F;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_L;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_CONTROL;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_SHIFT;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_M;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_N;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_Q;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_R;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_S;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_SPACE;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_UP;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_W;
import static org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT;
import static org.lwjgl.glfw.GLFW.GLFW_OPENGL_CORE_PROFILE;
import static org.lwjgl.glfw.GLFW.GLFW_OPENGL_PROFILE;
import static org.lwjgl.glfw.GLFW.GLFW_PRESS;
import static org.lwjgl.glfw.GLFW.GLFW_REPEAT;
import static org.lwjgl.glfw.GLFW.GLFW_RESIZABLE;
import static org.lwjgl.glfw.GLFW.GLFW_TRUE;
import static org.lwjgl.glfw.GLFW.GLFW_VISIBLE;
import static org.lwjgl.glfw.GLFW.glfwCreateWindow;
import static org.lwjgl.glfw.GLFW.glfwDefaultWindowHints;
import static org.lwjgl.glfw.GLFW.glfwDestroyWindow;
import static org.lwjgl.glfw.GLFW.glfwGetCursorPos;
import static org.lwjgl.glfw.GLFW.glfwGetFramebufferSize;
import static org.lwjgl.glfw.GLFW.glfwGetMouseButton;
import static org.lwjgl.glfw.GLFW.glfwGetPrimaryMonitor;
import static org.lwjgl.glfw.GLFW.glfwGetTime;
import static org.lwjgl.glfw.GLFW.glfwGetVideoMode;
import static org.lwjgl.glfw.GLFW.glfwGetWindowSize;
import static org.lwjgl.glfw.GLFW.glfwInit;
import static org.lwjgl.glfw.GLFW.glfwMakeContextCurrent;
import static org.lwjgl.glfw.GLFW.glfwPollEvents;
import static org.lwjgl.glfw.GLFW.glfwSetCursorPosCallback;
import static org.lwjgl.glfw.GLFW.glfwSetErrorCallback;
import static org.lwjgl.glfw.GLFW.glfwSetKeyCallback;
import static org.lwjgl.glfw.GLFW.glfwSetMouseButtonCallback;
import static org.lwjgl.glfw.GLFW.glfwSetScrollCallback;
import static org.lwjgl.glfw.GLFW.glfwSetWindowPos;
import static org.lwjgl.glfw.GLFW.glfwShowWindow;
import static org.lwjgl.glfw.GLFW.glfwSwapBuffers;
import static org.lwjgl.glfw.GLFW.glfwSwapInterval;
import static org.lwjgl.glfw.GLFW.glfwTerminate;
import static org.lwjgl.glfw.GLFW.glfwWindowHint;
import static org.lwjgl.glfw.GLFW.glfwWindowShouldClose;
import org.lwjgl.glfw.GLFWErrorCallback;
import org.lwjgl.glfw.GLFWVidMode;
import org.lwjgl.opengl.GL;
import static org.lwjgl.opengl.GL11.GL_BACK;
import static org.lwjgl.opengl.GL11.GL_COLOR_BUFFER_BIT;
import static org.lwjgl.opengl.GL11.GL_CULL_FACE;
import static org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT;
import static org.lwjgl.opengl.GL11.GL_DEPTH_TEST;
import static org.lwjgl.opengl.GL11.GL_LESS;
import static org.lwjgl.opengl.GL11.glClear;
import static org.lwjgl.opengl.GL11.glClearColor;
import static org.lwjgl.opengl.GL11.glCullFace;
import static org.lwjgl.opengl.GL11.glDepthFunc;
import static org.lwjgl.opengl.GL11.glEnable;
import static org.lwjgl.opengl.GL11.glViewport;
import org.lwjgl.system.MemoryStack;
import static org.lwjgl.system.MemoryStack.stackPush;
import static org.lwjgl.system.MemoryUtil.NULL;

import com.climasim.core.input.MouseInput;
import com.climasim.data.DataManager;
import com.climasim.data.models.PolarIceData;
import com.climasim.globe.Globe;
import com.climasim.globe.GlobeShader;
import com.climasim.globe.PointShader;
import com.climasim.globe.TextureLoader;
import com.climasim.ml.MLPrediction;
import com.climasim.ml.MLPredictionClient;
import com.climasim.narration.NarrationController;
import com.climasim.state.AppState;
import com.climasim.state.StateManager;
import com.climasim.ui.UIManager;
import com.climasim.ui.panels.DataLayersPanel;
import com.climasim.ui.panels.PolarIcePanel;
import com.climasim.ui.panels.TemperatureVisualizationPanel;
import com.climasim.ui.panels.ThreeViewPanel;
import com.climasim.visualization.BlackHoleRenderer;
import com.climasim.visualization.CelestialRenderer;
import com.climasim.visualization.ClimateParticleVisualizer;
import com.climasim.visualization.ClimateParticleVisualizer.DataParticle;
import com.climasim.visualization.HeatMap;
import com.climasim.visualization.PolarIceRenderer;
import com.climasim.visualization.SatelliteRenderer;
import com.climasim.visualization.SkyboxRenderer;
import com.climasim.visualization.TemperatureCloudRenderer;

import imgui.ImGui;
import imgui.ImGuiIO;
/**
 * COMPLETE APPLICATION WITH PARTICLE VISUALIZER
 * - Climate data particles with geographic locations
 * - Earth rotation control (pauses when data active)
 * - Interactive tooltips on hover
 * - Click to see detailed info
 */
public class Application {

    private final String title;
    private final int width;
    private final int height;
    private long window;
    private Renderer renderer;
    private Camera camera;
    private MouseInput mouseInput;
    private Globe globe;
    private HeatMap heatMap;
    private TemperatureVisualizationPanel temperaturePanel;
    private SkyboxRenderer skyboxRenderer;
    private BlackHoleRenderer blackHoleRenderer;
    private GlobeShader sharedGlobeShader; // Need access to the shader
    // ── POLAR ICE ──────────────────────────────────────────────────────────
    private PolarIceData     polarIceData;
    private PolarIceRenderer polarIceRenderer;
    private PolarIcePanel    polarIcePanel;

    // ── NEW: CLIMATE DATA PARTICLE VISUALIZER ──────────────────────────────
    private ClimateParticleVisualizer particleVisualizer;
    private DataLayersPanel dataLayersPanel;

    // Shared shader
    private PointShader pointShader;

    // Renderers
    private CelestialRenderer celestialRenderer;
    private SatelliteRenderer satelliteRenderer;
    private TemperatureCloudRenderer cloudRenderer;
    private PolarIceCameraController polarIceCamera;
    private NarrationController narratorController;
    private MLPredictionClient mlClient;
    private ThreeViewPanel threeViewPanel;

    // Timing
    private double lastTime = 0.0;
    private final double targetFPS = 60.0;
    private final double targetFrameTime = 1.0 / targetFPS;
    private boolean isDraggingEarth = false;
    private double lastMouseX = 0;
    private double lastMouseY = 0;
    private int lastSatelliteYear = -1;
    private int lastCloudYear = -1;
    private float lastRenderSeasonalTilt = 23.5f;
    private float lastRenderRotationY = 0.0f;

    public PolarIcePanel getPolarIcePanel() { return polarIcePanel; }
    public PolarIceRenderer getPolarIceRenderer() { return polarIceRenderer; }
    
    // Keyboard
    private boolean[] keysDown = new boolean[512];

    public Application(String title, int width, int height) {
        this.title = title;
        this.width = width;
        this.height = height;
    }

    public void run() {
        try {
            init();
            loop();
        } catch (Exception e) {
            System.err.println("❌ Error: " + e.getMessage());
            e.printStackTrace();
        } finally {
            cleanup();
        }
    }

    private void init() {
        System.out.println("🔧 Initializing...");

        GLFWErrorCallback.createPrint(System.err).set();
        if (!glfwInit()) throw new IllegalStateException("Unable to initialize GLFW");

        glfwDefaultWindowHints();
        glfwWindowHint(GLFW_VISIBLE, GLFW_FALSE);
        glfwWindowHint(GLFW_RESIZABLE, GLFW_TRUE);
        glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR, 3);
        glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR, 3);
        glfwWindowHint(GLFW_OPENGL_PROFILE, GLFW_OPENGL_CORE_PROFILE);

        window = glfwCreateWindow(width, height, title, NULL, NULL);
        if (window == NULL) throw new RuntimeException("Failed to create window");

        mouseInput = new MouseInput();
        glfwSetCursorPosCallback(window, mouseInput::mouseCallback);
        glfwSetMouseButtonCallback(window, (win, button, action, mods) -> {
            mouseInput.mouseButtonCallback(win, button, action, mods);
            
            // Handle particle clicks
            if (button == GLFW_MOUSE_BUTTON_LEFT && action == GLFW_PRESS) {
                handleParticleClick();
            }
        });
        glfwSetScrollCallback(window, mouseInput::scrollCallback);

        glfwSetKeyCallback(window, (win, key, scancode, action, mods) -> {
            if (key >= 0 && key < keysDown.length)
                keysDown[key] = (action == GLFW_PRESS || action == GLFW_REPEAT);

            // F key toggles camera mode
            if (action == GLFW_PRESS && key == GLFW_KEY_F) {
                camera.toggleMode();
            }
            
            // B key for black hole journey
            if (action == GLFW_PRESS && key == GLFW_KEY_B) {
                camera.startBlackHoleJourney();
                blackHoleRenderer.setEnabled(true);
            }
            
            // R key to return to Earth
            if (action == GLFW_PRESS && key == GLFW_KEY_R) {
                camera.returnToEarth();
                blackHoleRenderer.setEnabled(false);  
            }
            if (particleVisualizer != null) {
                particleVisualizer.setShowTemperature(false);
                particleVisualizer.setShowForest(false);
                particleVisualizer.setShowSeaLevel(false);
                particleVisualizer.setShowDisasters(false);
                particleVisualizer.setShowCO2(false);
                particleVisualizer.setShowOceanPH(false);
            }
            if (threeViewPanel != null) threeViewPanel.onLayerDeactivated();
            UIManager.getInstance().setActivePanel(null);

            // FIXED N KEY - NORTH POLE
            if (action == GLFW_PRESS && key == GLFW_KEY_N) {
                if (polarIceCamera != null && polarIceCamera.isFlying()) {
                    System.out.println("⏳ Camera is still flying, please wait...");
                    return;
                }
                
                boolean showing = polarIceRenderer.isEnabled() && polarIceRenderer.isShowingNorth();
                
                if (!showing) {
                    int year = StateManager.getInstance().getSelectedYear();
                    System.out.println("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
                    System.out.println("🧊 N KEY PRESSED - Activating NORTH POLE");
                    System.out.println("   Panel year: " + year);
                    System.out.println("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
                    
                    if (polarIceCamera == null) {
                        System.out.println("⚠️ polarIceCamera was null, creating now...");
                        polarIceCamera = new PolarIceCameraController(camera);
                    }
                    
                    globe.setRotation(new Vector3f(0, 0, 0));
                    polarIceRenderer.setVisiblePoles(true, false);
                    polarIceRenderer.setYear(year);
                    polarIceRenderer.setEnabled(true);
                    UIManager.getInstance().showPanel("polarIce");
                    if (polarIcePanel != null) polarIcePanel.setActivePole(true);
                    polarIceCamera.flyToNorthPole();
                    StateManager.getInstance().setPolarIceActive(true);
                    System.out.println("✅ NORTH POLE ACTIVATED - enabled=" + polarIceRenderer.isEnabled());
                    
                    if (narratorController != null) {
                        narratorController.onPolarIceActivated(true, year);
                    }
                } else {
                    polarIceRenderer.setEnabled(false);
                    if (polarIceCamera != null) polarIceCamera.stop();
                    UIManager.getInstance().hidePanel("polarIce");
                    StateManager.getInstance().setPolarIceActive(false);
                    System.out.println("🧊 NORTH POLE deactivated");
                }
            }
            if (particleVisualizer != null) {
                particleVisualizer.setShowTemperature(false);
                particleVisualizer.setShowForest(false);
                particleVisualizer.setShowSeaLevel(false);
                particleVisualizer.setShowDisasters(false);
                particleVisualizer.setShowCO2(false);
                particleVisualizer.setShowOceanPH(false);
            }
            if (threeViewPanel != null) threeViewPanel.onLayerDeactivated();
            UIManager.getInstance().setActivePanel(null);

            // FIXED M KEY - SOUTH POLE
            if (action == GLFW_PRESS && key == GLFW_KEY_M) {
                if (polarIceCamera != null && polarIceCamera.isFlying()) {
                    System.out.println("⏳ Camera is still flying, please wait...");
                    return;
                }
                
                boolean showing = polarIceRenderer.isEnabled() && polarIceRenderer.isShowingSouth();
                
                if (!showing) {
                    int year = StateManager.getInstance().getSelectedYear();
                    System.out.println("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
                    System.out.println("🧊 M KEY PRESSED - Activating SOUTH POLE");
                    System.out.println("   Panel year: " + year);
                    System.out.println("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
                    
                    if (polarIceCamera == null) {
                        System.out.println("⚠️ polarIceCamera was null, creating now...");
                        polarIceCamera = new PolarIceCameraController(camera);
                    }
                    
                    globe.setRotation(new Vector3f(0, 0, 0));
                    polarIceRenderer.setVisiblePoles(false, true);
                    polarIceRenderer.setYear(year);
                    polarIceRenderer.setEnabled(true);
                    UIManager.getInstance().showPanel("polarIce");
                    if (polarIcePanel != null) polarIcePanel.setActivePole(false);
                    polarIceCamera.flyToSouthPole();
                    StateManager.getInstance().setPolarIceActive(true);
                    System.out.println("✅ SOUTH POLE ACTIVATED - enabled=" + polarIceRenderer.isEnabled());
                    
                    if (narratorController != null) {
                        narratorController.onPolarIceActivated(false, year);
                    }
                } else {
                    polarIceRenderer.setEnabled(false);
                    if (polarIceCamera != null) polarIceCamera.stop();
                    UIManager.getInstance().hidePanel("polarIce");
                    StateManager.getInstance().setPolarIceActive(false);
                    System.out.println("🧊 SOUTH POLE deactivated");
                }
            }
        
            // L KEY - TOGGLE DATA LAYERS PANEL
            if (action == GLFW_PRESS && key == GLFW_KEY_L) {
                if (particleVisualizer != null) {
                    // Toggle temperature layer (main layer)
                    boolean showing = particleVisualizer.isShowingTemperature();
                    particleVisualizer.setShowTemperature(!showing);
                    
                    if (!showing) {
                        // Turning ON - update for current year
                        particleVisualizer.updateForYear(dataLayersPanel.getSelectedYear());
                        System.out.println("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
                        System.out.println("📊 L KEY PRESSED - Data Layers ENABLED");
                        System.out.println("   Panel will appear in top-left corner");
                        System.out.println("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
                        UIManager.getInstance().showPanel("dataLayers");
                    } else {
                        // Turning OFF - disable all layers
                        particleVisualizer.setShowTemperature(false);
                        particleVisualizer.setShowForest(false);
                        particleVisualizer.setShowSeaLevel(false);
                        particleVisualizer.setShowDisasters(false);
                        particleVisualizer.setShowCO2(false);
                        System.out.println("📊 Data Layers DISABLED");
                    }
                }
            }
                
            if (action == GLFW_PRESS)
                UIManager.getInstance().handleKeyInput(key, action);
        });

        try (MemoryStack stack = stackPush()) {
            IntBuffer pW = stack.mallocInt(1), pH = stack.mallocInt(1);
            glfwGetWindowSize(window, pW, pH);
            GLFWVidMode vid = glfwGetVideoMode(glfwGetPrimaryMonitor());
            glfwSetWindowPos(window, (vid.width() - pW.get(0)) / 2, (vid.height() - pH.get(0)) / 2);
        }

        glfwMakeContextCurrent(window);
        glfwSwapInterval(1);
        glfwShowWindow(window);
        GL.createCapabilities();

        glEnable(org.lwjgl.opengl.GL32.GL_PROGRAM_POINT_SIZE);
        glClearColor(0.02f, 0.02f, 0.08f, 1.0f);
        glEnable(GL_DEPTH_TEST);
        glDepthFunc(GL_LESS);
        glEnable(GL_CULL_FACE);
        glCullFace(GL_BACK);

        // ... inside your init() method ...
        renderer = new Renderer();
        camera = new Camera();
        UIManager.getInstance().setCamera(camera);
        
        // MUST ADD THIS LINE SO THE SERVER ACTUALLY STARTS!
        startMLServer(); 
        
        mlClient = new MLPredictionClient();
        
        if (mlClient.isServerAvailable()) {
            System.out.println("✅ ML Predictions enabled!");
        } else {
            System.out.println("⚠️ ML Predictions unavailable - server not running");
        }
        ClimateModel.getInstance(mlClient);

        camera.setPosition(0.0f, 0.0f, 25.0f);

        StateManager.getInstance().initialize();
        DataManager.getInstance().initialize();
        // After DataManager initialization, add:
        

        globe = new Globe();
        UIManager.getInstance().setGlobe(globe);
        
        // ✅ Initialize Terrain Renderer (We create a new shader instance for it to share the Earth's lighting)
        
        sharedGlobeShader = new GlobeShader(); 
        sharedGlobeShader.setupTextureUnits();

        pointShader = new PointShader();

        heatMap = new HeatMap(pointShader);
        heatMap.setEnabled(false);
        heatMap.setParticleSize(8.0f);
        heatMap.updateForYear(2024);
        
        int skyboxTexture = TextureLoader.loadTexture("textures/stars_milky_way.jpg");
        skyboxRenderer = new SkyboxRenderer(skyboxTexture);

        celestialRenderer = new CelestialRenderer();
        celestialRenderer.setEnabled(false);
        
        blackHoleRenderer = new BlackHoleRenderer(pointShader);
        blackHoleRenderer.setEnabled(false);

        satelliteRenderer = new SatelliteRenderer(pointShader);
        satelliteRenderer.setEnabled(false);
        satelliteRenderer.updateForYear(2024);

        cloudRenderer = new TemperatureCloudRenderer(pointShader);
        cloudRenderer.setEnabled(false);
        cloudRenderer.setHeatMap(heatMap);

        UIManager.getInstance().initialize(window);
        // ── Wire particle layer callbacks to UIManager ──────────────────────────
        UIManager.getInstance().setParticleLayerCallback((layer, enable) -> {
            if (particleVisualizer == null) return;
            switch (layer) {
                case "temperature": particleVisualizer.setShowTemperature(enable); break;
                case "forest":      particleVisualizer.setShowForest(enable);      break;
                case "sea_level":   particleVisualizer.setShowSeaLevel(enable);    break;
                case "disasters":   particleVisualizer.setShowDisasters(enable);   break;
                case "co2":         particleVisualizer.setShowCO2(enable);         break;
            }
            if (enable) particleVisualizer.updateForYear(
                StateManager.getInstance().getSelectedYear());
        });

        // ── Wire narration callbacks ─────────────────────────────────────────────
        UIManager.getInstance().setNarrationCallbacks(
            (year, prediction) -> {
                if (narratorController != null)
                    narratorController.onClimateYearChanged(year, prediction);
            },
            () -> { if (narratorController != null) narratorController.stopNarration(); },
            () -> narratorController != null && narratorController.isPlaying()
        );
        UIManager.getInstance().setPlanetViewDependencies(camera, celestialRenderer); // ← ADD THIS
        // Get the panel back and set black hole callback
        UIManager.getInstance().setPlanetViewBlackHoleCallback(
            active -> {
                camera.startBlackHoleJourney();
                blackHoleRenderer.setEnabled(active);
                if (!active) {
                    camera.returnToEarth();
                    blackHoleRenderer.setEnabled(false);
                }
            }
        );
        temperaturePanel = new TemperatureVisualizationPanel(heatMap, globe, camera);

        // ── Polar Ice ──────────────────────────────────────────────────────────
        polarIceData = new PolarIceData();
        polarIceData.loadAllData(
            "src/main/resources/data/polar_ice/north",
            "src/main/resources/data/polar_ice/south"
        );
        // Load ML predictions
        loadMLPredictions();

        narratorController = new NarrationController(polarIceData);

        polarIceRenderer = new PolarIceRenderer(pointShader, polarIceData);
        polarIceRenderer.setEnabled(false);
        polarIceRenderer.setYear(2025);
        // After: timelineSimulationPanel is created inside UIManager
        // Wire polar ice into timeline panel
        UIManager.getInstance().wirePolarIceToTimeline(polarIceRenderer, polarIceData);
        
        polarIceCamera = new PolarIceCameraController(camera);

    

        UIManager.getInstance().registerPanel("polarIce", polarIcePanel);

        // ── NEW: CLIMATE DATA PARTICLE VISUALIZER ──────────────────────────────
        System.out.println("🌍 Initializing Climate Particle Visualizer...");
        
        particleVisualizer = new ClimateParticleVisualizer();
        dataLayersPanel = new DataLayersPanel(particleVisualizer, globe, camera);
        UIManager.getInstance().registerPanel("dataLayers", dataLayersPanel);
        // ✅ Create ThreeViewPanel with real references and register it
        threeViewPanel =
            new ThreeViewPanel(particleVisualizer, globe, camera);
        UIManager.getInstance().setThreeViewPanel(threeViewPanel);
        System.out.println("ThreeViewPanel initialized and connected");
        System.out.println("✅ Particle Visualizer initialized!");

        System.out.println("✅ Application initialized!");
    }
    
    /**
     * Handle mouse drag for Earth rotation
     */
    private void handleEarthDrag() {
        double[] xpos = new double[1];
        double[] ypos = new double[1];
        glfwGetCursorPos(window, xpos, ypos);
        
        // Check if left mouse button is pressed
        boolean leftButtonPressed = glfwGetMouseButton(window, GLFW_MOUSE_BUTTON_LEFT) == GLFW_PRESS;
        
        // Check if we should allow Earth dragging (not on UI)
        ImGuiIO io = ImGui.getIO();
        boolean mouseOverUI = io.getWantCaptureMouse();
        
        if (leftButtonPressed && !mouseOverUI) {
            if (!isDraggingEarth) {
                // Start dragging
                isDraggingEarth = true;
                lastMouseX = xpos[0];
                lastMouseY = ypos[0];
            } else {
                // Continue dragging
                double deltaX = xpos[0] - lastMouseX;
                double deltaY = ypos[0] - lastMouseY;
                
                // Only rotate if Earth is paused
                if (globe.getEarthRotationSpeed() == 0.0f) {
                    globe.addManualRotation((float)deltaX, (float)deltaY);
                }
                
                lastMouseX = xpos[0];
                lastMouseY = ypos[0];
            }
        } else {
            isDraggingEarth = false;
        }
    }
    /**
 * Load historical climate data and get ML predictions
 * 
 */
    private Process mlServerProcess = null;

    private void startMLServer() {
        System.out.println("🔧 === STARTING ML SERVER ===");
        try {
            // First check if already running
            java.net.http.HttpClient testClient = java.net.http.HttpClient.newBuilder()
                .connectTimeout(java.time.Duration.ofSeconds(2))
                .build();
            java.net.http.HttpRequest testReq = java.net.http.HttpRequest.newBuilder()
                .uri(java.net.URI.create("http://localhost:5000/health"))
                .GET().build();
            try {
                var response = testClient.send(testReq, java.net.http.HttpResponse.BodyHandlers.ofString());
                System.out.println("✅ ML Server already running (status: " + response.statusCode() + ")");
                return;
            } catch (java.net.ConnectException e) {
                System.out.println("📡 ML Server not running, will start it...");
            } catch (Exception e) {
                System.out.println("⚠️ Could not check ML server: " + e.getMessage());
            }

            // Not running — start it
            String projectDir = System.getProperty("user.dir");
            System.out.println("Project directory: " + projectDir);
            
            // Try different Python paths
            String[] pythonPaths = {
                projectDir + "\\tts_env\\Scripts\\python.exe",
                "python",
                "python3"
            };
            
            String pythonExe = null;
            for (String path : pythonPaths) {
                java.io.File f = new java.io.File(path);
                if (f.exists() || path.equals("python") || path.equals("python3")) {
                    pythonExe = path;
                    System.out.println("Using Python: " + path);
                    break;
                }
            }
            
            if (pythonExe == null) {
                System.err.println("❌ No Python executable found!");
                return;
            }
            
            String serverScript = projectDir + "\\ml_models\\maximum_ml_server.py";
            System.out.println("Server script: " + serverScript);
            
            if (!new java.io.File(serverScript).exists()) {
                System.err.println("❌ Server script not found at: " + serverScript);
                return;
            }
            
            ProcessBuilder pb = new ProcessBuilder(pythonExe, serverScript);
            pb.directory(new java.io.File(projectDir));
            pb.redirectErrorStream(true);
            pb.redirectOutput(new java.io.File(projectDir + "\\ml_server.log"));
            
            mlServerProcess = pb.start();
            System.out.println("🚀 ML Server started (PID: " + mlServerProcess.pid() + ")");
            System.out.println("   Waiting for server to be ready...");

            // Wait up to 10 seconds for it to be ready
            for (int i = 0; i < 20; i++) {
                Thread.sleep(500);
                try {
                    var response = testClient.send(testReq, java.net.http.HttpResponse.BodyHandlers.ofString());
                    if (response.statusCode() == 200) {
                        System.out.println("✅ ML Server ready after " + ((i+1)*500) + "ms");
                        return;
                    }
                } catch (Exception ignored) {}
            }
            System.out.println("⚠️ ML Server started but not responding yet - check " + projectDir + "\\ml_server.log");

        } catch (Exception e) {
            System.err.println("❌ Could not auto-start ML server: " + e.getMessage());
            e.printStackTrace();
        }
    }
    private void loadMLPredictions() {
        if (mlClient == null || !mlClient.isServerAvailable()) {
            System.out.println("⚠️ ML server not available");
            return;
        }
        
        System.out.println("🤖 Loading ML predictions...");
        
        // 1. Get historical ice data (1979-2025)
        float[] historicalIce = new float[47];
        for (int year = 1979; year <= 2025; year++) {
            int idx = year - 1979;
            historicalIce[idx] = polarIceData.getSeptemberExtent(year, PolarIceData.NORTH);
        }
        
        // 2. Create dummy temperature and CO2 data (since your ML model needs them)
        float[] historicalTemp = new float[47];
        float[] historicalCO2 = new float[47];
        for (int i = 0; i < 47; i++) {
            int year = 1979 + i;
            // Simple trend approximations
            historicalTemp[i] = (float)(0.5 + (year - 1979) * 0.025);
            historicalCO2[i] = (float)(339 + (year - 1979) * 1.8);
        }
        
        // 3. Get predictions using the correct method
        // Use predictIce with 3 parameters (ice, temp, co2)
        MLPrediction icePrediction = mlClient.predictIce(historicalIce, historicalTemp, historicalCO2, 75);
        
        if (icePrediction != null) {
            System.out.println("\n📈 Arctic Ice Predictions:");
            System.out.println("   2030: " + String.format("%.2f", icePrediction.getPredictionForYear(2030)) + " M km²");
            System.out.println("   2050: " + String.format("%.2f", icePrediction.getPredictionForYear(2050)) + " M km²");
            System.out.println("   2075: " + String.format("%.2f", icePrediction.getPredictionForYear(2075)) + " M km²");
            System.out.println("   2100: " + String.format("%.2f", icePrediction.getPredictionForYear(2100)) + " M km²");
            
            storePredictions(icePrediction);
        } else {
            System.out.println("❌ Failed to get ice predictions");
        }
    }

    /**
     * Store predictions for later use in polar ice renderer
     */
    private void storePredictions(MLPrediction icePrediction) {
        // Pass predictions to PolarIceData so it can use them for future years
        if (polarIceData != null && icePrediction != null) {
            polarIceData.setMLPredictions(icePrediction);
            System.out.println("✅ ML predictions stored in PolarIceData");
        }
    }

    private void handleParticleClick() {
        if (particleVisualizer == null || !particleVisualizer.isAnyLayerActive()) return;
        Vector3f camPos = camera.getPosition();
        Vector3f rayDir = camera.getRayDirection(
            mouseInput.getX(), mouseInput.getY(), width, height);
        DataParticle hit = particleVisualizer.checkHover(camPos, rayDir);
        if (hit != null) {
            particleVisualizer.selectParticle(hit);
            System.out.println("✅ Selected: " + hit.location + " — " + hit.dataType);
            // Trigger location narration
            if (narratorController != null) {
                narratorController.onLocationSelected(
                    hit.dataType,
                    hit.location,
                    StateManager.getInstance().getSelectedYear(),
                    hit.description
                );
            }
        }
    }

    private void loop() {
        System.out.println("🔄 Starting render loop...");
        lastTime = glfwGetTime();

        while (!glfwWindowShouldClose(window)) {
            double now = glfwGetTime();
            double dt = now - lastTime;

            if (dt >= targetFrameTime) {
                update((float) dt);
                render();
                lastTime = now;
            }
            glfwPollEvents();
        }
    }

    /**
     *  includes Earth rotation control and particle hover detection
     */
    private void update(float dt) {
        handleCameraKeyboard(dt);
        
        // Handle Earth dragging
        handleEarthDrag();
        ImGuiIO io = ImGui.getIO();
        if (io.getWantCaptureMouse()) {
            // Clear mouse displacement so camera doesn't rotate
            mouseInput.clearDisplacement();
        }
        camera.update(mouseInput, dt);
        
        // ✅ THE FIX: Single, unified check for pausing the globe.
        // Pause if particles are active OR if the ThreeViewPanel/DataLayersPanel is open and exploring.
        boolean shouldPause = false;
        
        if (particleVisualizer != null && particleVisualizer.isAnyLayerActive()) {
            shouldPause = true;
        }
        if (threeViewPanel != null && threeViewPanel.isVisible() && 
            com.climasim.core.LocationManager.getInstance().getCurrentViewMode() != com.climasim.core.LocationManager.ViewMode.GLOBAL) {
            shouldPause = true; // Pause when zooming in on continents or local cities
        }
        
        if (shouldPause) {
            globe.setEarthRotationSpeed(0.0f);
        } else {
            globe.setEarthRotationSpeed(8.0f);
            // Reset manual rotation when auto-rotation resumes
            globe.resetManualRotation();
        }
        
        // Update polar ice camera animation FIRST
        if (polarIceCamera != null) {
            polarIceCamera.update(dt);
        }
        
        // Update globe
        globe.update(dt);
        
        // ✅ THE FIX: Run the flying particle engine!
        if (particleVisualizer != null) {
            particleVisualizer.update(dt);
        }

        // Celestial system updates
        
        if (particleVisualizer != null && particleVisualizer.isAnyLayerActive()) {}
        
        // Celestial system updates
        if (celestialRenderer != null && celestialRenderer.isEnabled()) {
            celestialRenderer.update(dt);
            
            org.joml.Vector3f earthPos = celestialRenderer.getEarthPosition();
            globe.setPosition(earthPos);
            
            float rotationToSun = celestialRenderer.getEarthRotationToSun();
            org.joml.Vector3f earthRot = globe.getRotation();
            earthRot.y = rotationToSun;
            globe.setRotation(earthRot);
            
            if (satelliteRenderer != null) {
                satelliteRenderer.setEarthPosition(earthPos);
            }
        }

        syncRendererStates();
        // Sync ClimateModel with current year
        ClimateModel.getInstance().update(StateManager.getInstance().getSelectedYear());
        // Update all renderers
        if (satelliteRenderer != null) satelliteRenderer.update(dt);
        if (cloudRenderer != null) cloudRenderer.update(dt);
        if (blackHoleRenderer != null) blackHoleRenderer.update(dt);
        if (polarIceRenderer != null) polarIceRenderer.update(dt);
        if (polarIcePanel != null) polarIcePanel.update(dt);
        
        

        if (StateManager.getInstance().getCurrentState() == AppState.TEMPERATURE_VISUALIZATION) {
            temperaturePanel.update(dt);
        }

        UIManager.getInstance().update(dt);
    }


    private void syncRendererStates() {
        StateManager sm = StateManager.getInstance();

        boolean wantHeat = (sm.getCurrentState() == AppState.TEMPERATURE_VISUALIZATION);
        if (heatMap.isEnabled() != wantHeat) {
            heatMap.setEnabled(wantHeat);
            if (wantHeat) heatMap.updateForYear(sm.getSelectedYear());
        }

        boolean celestialActive = sm.isCelestialObjectsActive();
        if (celestialRenderer.isEnabled() != celestialActive) {
            celestialRenderer.setEnabled(celestialActive);
            if (!celestialActive) {
                globe.setPosition(new org.joml.Vector3f(0, 0, 0));
                org.joml.Vector3f earthRot = globe.getRotation();
                earthRot.y = 0.0f;
                globe.setRotation(earthRot);
                System.out.println("🌍 Earth returned to origin");
            }
        }

        if (celestialRenderer.isEnabled() && satelliteRenderer != null) {
            satelliteRenderer.setEarthPosition(celestialRenderer.getEarthPosition());
        } else if (satelliteRenderer != null) {
            satelliteRenderer.setEarthPosition(new org.joml.Vector3f(0, 0, 0));
        }

        // ✅ FIXED: Enable/disable sync is back + year only updates on change
        if (satelliteRenderer.isEnabled() != sm.isSatellitePollutionActive()) {
            satelliteRenderer.setEnabled(sm.isSatellitePollutionActive());
            if (sm.isSatellitePollutionActive()) {
                lastSatelliteYear = -1; // force year update on next frame
            }
        }
        if (satelliteRenderer.isEnabled()) {
            int currentYear = sm.getSelectedYear();
            if (currentYear != lastSatelliteYear) {
                satelliteRenderer.updateForYear(currentYear);
                lastSatelliteYear = currentYear;
            }
        }

        // ✅ FIXED: Same for cloud renderer
        if (cloudRenderer.isEnabled() != sm.isCloudsVisualizationActive()) {
            cloudRenderer.setEnabled(sm.isCloudsVisualizationActive());
            if (sm.isCloudsVisualizationActive()) {
                lastCloudYear = -1; // force year update on next frame
            }
        }
        if (cloudRenderer.isEnabled()) {
            int currentYear = sm.getSelectedYear();
            if (currentYear != lastCloudYear) {
                cloudRenderer.updateForYear(currentYear);
                lastCloudYear = currentYear;
            }
        }
    }
    private void handleCameraKeyboard(float dt) {
        if (keysDown[GLFW_KEY_UP]) camera.processKeyboard(GLFW_KEY_UP, dt, true);
        if (keysDown[GLFW_KEY_DOWN]) camera.processKeyboard(GLFW_KEY_DOWN, dt, true);
        if (keysDown[GLFW_KEY_LEFT]) camera.processKeyboard(GLFW_KEY_LEFT, dt, true);
        if (keysDown[GLFW_KEY_RIGHT]) camera.processKeyboard(GLFW_KEY_RIGHT, dt, true);
        if (keysDown[GLFW_KEY_W]) camera.processKeyboard(GLFW_KEY_W, dt, true);
        if (keysDown[GLFW_KEY_S]) camera.processKeyboard(GLFW_KEY_S, dt, true);
        if (keysDown[GLFW_KEY_A]) camera.processKeyboard(GLFW_KEY_A, dt, true);
        if (keysDown[GLFW_KEY_D]) camera.processKeyboard(GLFW_KEY_D, dt, true);
        if (keysDown[GLFW_KEY_Q]) camera.processKeyboard(GLFW_KEY_Q, dt, true);
        if (keysDown[GLFW_KEY_E]) camera.processKeyboard(GLFW_KEY_E, dt, true);
        if (keysDown[GLFW_KEY_SPACE]) camera.processKeyboard(GLFW_KEY_SPACE, dt, true);
        if (keysDown[GLFW_KEY_LEFT_CONTROL]) camera.processKeyboard(GLFW_KEY_LEFT_CONTROL, dt, true);
        if (keysDown[GLFW_KEY_LEFT_SHIFT]) camera.processKeyboard(GLFW_KEY_LEFT_SHIFT, dt, true);
    }

    private void render() {
        glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);

        int[] ww = new int[1], wh = new int[1];
        glfwGetFramebufferSize(window, ww, wh);
        glViewport(0, 0, ww[0], wh[0]);
        camera.updateProjection(ww[0], wh[0]);

        AppState state = StateManager.getInstance().getCurrentState();

        switch (state) {
            case WELCOME:
                renderWelcomeScreen();
                break;
            default:
                renderMainApplication();
                break;
        }

        UIManager.getInstance().render();
        glfwSwapBuffers(window);
    }

    private void renderWelcomeScreen() {
        Matrix4f view = camera.getViewMatrix();
        Matrix4f proj = camera.getProjectionMatrix();

        if (skyboxRenderer != null) skyboxRenderer.render(view, proj);
        if (celestialRenderer != null && celestialRenderer.isEnabled())
            celestialRenderer.render(view, proj);

        renderer.renderGlobe(globe, camera, 0.7f);
        globe.renderAtmosphere(view, proj);
        if (satelliteRenderer != null && satelliteRenderer.isEnabled())
            satelliteRenderer.render(view, proj);
    }

    /**
     * UPDATED: Now renders climate data particles
     */
    private void renderMainApplication() {
        Matrix4f view = camera.getViewMatrix();
        Matrix4f proj = camera.getProjectionMatrix();

        if (skyboxRenderer != null) skyboxRenderer.render(view, proj);
        if (celestialRenderer != null && celestialRenderer.isEnabled())
            celestialRenderer.render(view, proj);

        renderer.renderGlobe(globe, camera, 1.0f);
        
        // ✅ 1. Calculate Sun Position ONCE for all renderers that need it
        Vector3f sunPos = (celestialRenderer != null && celestialRenderer.isEnabled())
            ? celestialRenderer.getSunPosition()
            : new Vector3f(0f, 30f, -150f);

        // Render atmosphere glow — must be AFTER globe & terrain, BEFORE other transparent objects
        globe.renderAtmosphere(view, proj);
        
        if (blackHoleRenderer != null && blackHoleRenderer.isEnabled())
            blackHoleRenderer.render(view, proj);
            
        renderTemperatureClouds();
        renderHeatMap();
        
        // RENDER CLIMATE DATA PARTICLES
        renderClimateParticles();

        if (polarIceRenderer != null && polarIceRenderer.isEnabled()) {
            // ✅ 3. Re-use the sunPos we calculated above
            polarIceRenderer.render(camera.getViewMatrix(), camera.getProjectionMatrix(), sunPos, globe.getModelMatrix());
        }

        if (satelliteRenderer != null && satelliteRenderer.isEnabled())
            satelliteRenderer.render(view, proj);

        AppState state = StateManager.getInstance().getCurrentState();
        if (state == AppState.TEMPERATURE_VISUALIZATION) {
            temperaturePanel.render3D(view, proj, 1.0f);
        }
    }

    private void renderTemperatureClouds() {
        if (cloudRenderer == null || !cloudRenderer.isEnabled()) return;
        cloudRenderer.render(camera.getViewMatrix(), camera.getProjectionMatrix(), globe.getModelMatrix());
    }

    private void renderHeatMap() {
        if (heatMap == null || !heatMap.isEnabled() || heatMap.getParticleCount() == 0) return;

        Matrix4f view = camera.getViewMatrix();
        Matrix4f proj = camera.getProjectionMatrix();
        Matrix4f globeModel = globe.getModelMatrix();
        
        heatMap.render(view, proj, globeModel);
    }

    private void renderClimateParticles() {
        if (particleVisualizer == null || !particleVisualizer.isAnyLayerActive()) {
            return;
        }
        
        List<DataParticle> particles = particleVisualizer.getActiveParticles();
        if (particles.isEmpty()) {
            return;
        }
        
        Matrix4f view = camera.getViewMatrix();
        Matrix4f proj = camera.getProjectionMatrix();
        
        // ✅ THE FIX: Stop trying to rebuild the matrix manually. 
        // Just grab the exact one the Globe is already using!
        Matrix4f model = globe.getModelMatrix();

        // Tell visualizer what model matrix we're using for rendering
        particleVisualizer.setGlobeModelMatrix(model);
        // ✅ Tell visualizer what model matrix we're using for rendering
        particleVisualizer.setGlobeModelMatrix(model);
        // Prepare vertex data — send ORIGINAL local-space positions, GPU transforms them
        int particleCount = particles.size();
        float[] vertexData = new float[particleCount * 7];
        
        int idx = 0;
        for (DataParticle particle : particles) {
            // ✅ NO CPU transform — send raw local positions
            vertexData[idx++] = particle.position.x;
            vertexData[idx++] = particle.position.y;
            vertexData[idx++] = particle.position.z;
            vertexData[idx++] = particle.color.x;
            vertexData[idx++] = particle.color.y;
            vertexData[idx++] = particle.color.z;
            vertexData[idx++] = 0.8f;
        }
        
        // Upload to GPU
        int vao = org.lwjgl.opengl.GL30.glGenVertexArrays();
        int vbo = org.lwjgl.opengl.GL15.glGenBuffers();
        
        org.lwjgl.opengl.GL30.glBindVertexArray(vao);
        org.lwjgl.opengl.GL15.glBindBuffer(org.lwjgl.opengl.GL15.GL_ARRAY_BUFFER, vbo);
        
        java.nio.FloatBuffer buffer = org.lwjgl.system.MemoryUtil.memAllocFloat(vertexData.length);
        buffer.put(vertexData).flip();
        org.lwjgl.opengl.GL15.glBufferData(
            org.lwjgl.opengl.GL15.GL_ARRAY_BUFFER,
            buffer,
            org.lwjgl.opengl.GL15.GL_DYNAMIC_DRAW
        );
        org.lwjgl.system.MemoryUtil.memFree(buffer);
        
        org.lwjgl.opengl.GL20.glVertexAttribPointer(0, 3, org.lwjgl.opengl.GL11.GL_FLOAT, false, 7 * Float.BYTES, 0);
        org.lwjgl.opengl.GL20.glEnableVertexAttribArray(0);
        org.lwjgl.opengl.GL20.glVertexAttribPointer(1, 4, org.lwjgl.opengl.GL11.GL_FLOAT, false, 7 * Float.BYTES, 3 * Float.BYTES);
        org.lwjgl.opengl.GL20.glEnableVertexAttribArray(1);
        
        // ✅ Pass the matched model matrix to GPU
        pointShader.use();
        pointShader.setModel(model);
        pointShader.setView(view);
        pointShader.setProjection(proj);
        pointShader.setPointSize(8.0f);
        pointShader.setGlowFactor(0.6f);
        
        org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_BLEND);
        org.lwjgl.opengl.GL11.glBlendFunc(
            org.lwjgl.opengl.GL11.GL_SRC_ALPHA,
            org.lwjgl.opengl.GL11.GL_ONE_MINUS_SRC_ALPHA
        );
        org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_DEPTH_TEST);
        
        org.lwjgl.opengl.GL11.glDrawArrays(org.lwjgl.opengl.GL11.GL_POINTS, 0, particleCount);
        
        org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_BLEND);
        org.lwjgl.opengl.GL30.glBindVertexArray(0);
        pointShader.unbind();
        
        org.lwjgl.opengl.GL15.glDeleteBuffers(vbo);
        org.lwjgl.opengl.GL30.glDeleteVertexArrays(vao);
    }

    public void updateYearVisualization(int year) {
        if (globe != null) globe.updateForYear(year);
        if (heatMap != null) heatMap.updateForYear(year);
        if (satelliteRenderer != null) satelliteRenderer.updateForYear(year);
        if (cloudRenderer != null) cloudRenderer.updateForYear(year);
        
        // ✅ NEW: Update particle visualizer
        if (particleVisualizer != null) {
            particleVisualizer.updateForYear(year);
        }
    }

    private void cleanup() {
        System.out.println("🧹 Cleaning up...");
        if (narratorController != null) {
            narratorController.shutdown();
        }
        if (heatMap != null) heatMap.cleanup();
        if (celestialRenderer != null) celestialRenderer.cleanup();
        if (satelliteRenderer != null) satelliteRenderer.cleanup();
        if (cloudRenderer != null) cloudRenderer.cleanup();
        if (pointShader != null) pointShader.cleanup();
        if (globe != null) globe.cleanup();
        if (renderer != null) renderer.cleanup();
        if (skyboxRenderer != null) skyboxRenderer.cleanup();
        if (blackHoleRenderer != null) blackHoleRenderer.cleanup();
        if (polarIceRenderer != null) polarIceRenderer.cleanup();
        // Add at the top of cleanup():
        if (mlServerProcess != null && mlServerProcess.isAlive()) {
            mlServerProcess.destroy();
            System.out.println("🛑 ML Server stopped");
        }
        if (sharedGlobeShader != null) sharedGlobeShader.cleanup();
        UIManager.getInstance().cleanup();

        glfwFreeCallbacks(window);
        glfwDestroyWindow(window);
        glfwTerminate();
        glfwSetErrorCallback(null).free();

        System.out.println("✅ Cleanup complete!");
    }

    public long getWindow() { return window; }
    public Camera getCamera() { return camera; }
    public Globe getGlobe() { return globe; }
    public HeatMap getHeatMap() { return heatMap; }
}