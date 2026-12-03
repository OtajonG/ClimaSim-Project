package com.climasim.core;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.List;
import org.lwjgl.glfw.GLFWImage;
import static org.lwjgl.glfw.GLFW.glfwSetWindowIcon;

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
import org.lwjgl.glfw.GLFWImage;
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
 *
 * Fixes applied in this version:
 *  Bug 1  — narratorController.onBlackHoleJourneyStarted() now only fires for the B key.
 *  Bug 2  — syncRendererStates() tracks blackHoleActive separately; Earth is NOT reset
 *            to origin during a black hole journey.
 *  Bug 3  — polarIcePanel is now properly instantiated with real data.
 *  Bug 7  — particleBuffer is a persistent field, allocated once instead of every frame.
 *  Bug 8  — earthRot.y = 0 line removed from syncRendererStates(); no more jarring snap.
 *  Bug 9  — loadMLPredictions() is called only after startMLServer() confirms the server
 *            is ready, not eagerly at startup.
 *  Bug 10 — ML server process is shut down first in cleanup(), before GL resources.
 *
 * DataManager double-init (Bug 5) is fixed in StateManager and DataManager directly.
 * TTS blocking (Bug 6) is fixed in NarrationController (daemon thread wrapper).
 */
public class Application {

    private final String title;
    private final int    width;
    private final int    height;
    private long window;
    private Renderer renderer;
    private Camera   camera;
    private MouseInput mouseInput;
    private Globe    globe;
    private HeatMap  heatMap;
    private TemperatureVisualizationPanel temperaturePanel;
    private SkyboxRenderer    skyboxRenderer;
    private BlackHoleRenderer blackHoleRenderer;
    private GlobeShader       sharedGlobeShader;

    // ── POLAR ICE ──────────────────────────────────────────────────────────
    private PolarIceData     polarIceData;
    private PolarIceRenderer polarIceRenderer;
    private PolarIcePanel    polarIcePanel;       // Bug 3: properly instantiated in init()

    // ── CLIMATE DATA PARTICLE VISUALIZER ──────────────────────────────────
    private ClimateParticleVisualizer particleVisualizer;

    // Shared shader
    private PointShader pointShader;

    // Renderers
    private CelestialRenderer    celestialRenderer;
    private SatelliteRenderer    satelliteRenderer;
    private TemperatureCloudRenderer cloudRenderer;
    private PolarIceCameraController polarIceCamera;
    private NarrationController  narratorController;
    private MLPredictionClient   mlClient;
    private ThreeViewPanel       threeViewPanel;

    // Timing
    private double  lastTime        = 0.0;
    private final double targetFPS  = 60.0;
    private final double targetFrameTime = 1.0 / targetFPS;
    private boolean isDraggingEarth = false;
    private double  lastMouseX      = 0;
    private double  lastMouseY      = 0;
    private int     lastSatelliteYear = -1;
    private int     lastCloudYear    = -1;
    private int     lastGlobeYear     = -1;
    private int     lastHeatMapYear   = -1;
    private int     lastParticleYear  = -1;
    private int     fbWidth  = 0;
    private int     fbHeight = 0;


    // GPU particle state
    private int particleVao = 0;
    private int particleVbo = 0;
    // Bug 7: persistent native buffer — allocated once, reused every frame
    private java.nio.FloatBuffer particleBuffer = null;

    private boolean debugPrinted = false;

    // Sun orbit for main panel
    private float mainSunOrbitAngle = 0.0f;
    private static final float MAIN_SUN_DISTANCE    = 450.0f;
    private static final float MAIN_SUN_ORBIT_SPEED = 0.008f;
    private Vector3f mainSunPosition = new Vector3f(0f, 30f, -450f);

    // Keyboard
    private boolean[] keysDown = new boolean[512];

    public PolarIcePanel    getPolarIcePanel()    { return polarIcePanel; }
    public PolarIceRenderer getPolarIceRenderer() { return polarIceRenderer; }

    public Application(String title, int width, int height) {
        this.title  = title;
        this.width  = width;
        this.height = height;
    }

    public void run() {
        try {
            init();
            loop();
        } catch (Exception e) {
            System.err.println(" Error: " + e.getMessage());
            e.printStackTrace();
        } finally {
            cleanup();
        }
    }

    private void init() {
        System.out.println(" Initializing...");

        GLFWErrorCallback.createPrint(System.err).set();
        if (!glfwInit()) throw new IllegalStateException("Unable to initialize GLFW");

        glfwDefaultWindowHints();
        glfwWindowHint(GLFW_VISIBLE,                GLFW_FALSE);
        glfwWindowHint(GLFW_RESIZABLE,              GLFW_TRUE);
        glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR,  3);
        glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR,  3);
        glfwWindowHint(GLFW_OPENGL_PROFILE,         GLFW_OPENGL_CORE_PROFILE);

        window = glfwCreateWindow(width, height, title, NULL, NULL);
        if (window == NULL) throw new RuntimeException("Failed to create window");

        setWindowIcon(
            "src/main/resources/textures/icons/earth_32.png",
            "src/main/resources/textures/icons/earth.png",
            "src/main/resources/textures/icons/earth_512.png"
        );

        mouseInput = new MouseInput();
        glfwSetCursorPosCallback(window, mouseInput::mouseCallback);
        glfwSetMouseButtonCallback(window, (win, button, action, mods) -> {
            mouseInput.mouseButtonCallback(win, button, action, mods);
            if (button == GLFW_MOUSE_BUTTON_LEFT && action == GLFW_PRESS)
                handleParticleClick();
        });
        glfwSetScrollCallback(window, mouseInput::scrollCallback);

        glfwSetKeyCallback(window, (win, key, scancode, action, mods) -> {
            if (key >= 0 && key < keysDown.length)
                keysDown[key] = (action == GLFW_PRESS || action == GLFW_REPEAT);

            // F — toggle camera mode
            if (action == GLFW_PRESS && key == GLFW_KEY_F)
                camera.toggleMode();

            // ── B — start black hole journey ───────────────────────────────
            // Bug 1 fix: narratorController call moved INSIDE this block.
            if (action == GLFW_PRESS && key == GLFW_KEY_B) {
                camera.startBlackHoleJourney();
                blackHoleRenderer.setEnabled(true);
                StateManager.getInstance().enableBlackHole(true);
                if (narratorController != null)
                    narratorController.onBlackHoleJourneyStarted();  // ← was outside, now correct
            }

            // ── R — return to Earth ────────────────────────────────────────
            if (action == GLFW_PRESS && key == GLFW_KEY_R) {
                camera.returnToEarth();
                blackHoleRenderer.setEnabled(false);
                StateManager.getInstance().enableBlackHole(false);
            }
            // (narratorController call has been removed from here — Bug 1 fix)

            // ── N — North Pole ────────────────────────────────────────────
            if (action == GLFW_PRESS && key == GLFW_KEY_N) {
                if (polarIceCamera != null && polarIceCamera.isFlying()) {
                    System.out.println(" Camera is still flying, please wait...");
                    return;
                }
                boolean showing = polarIceRenderer.isEnabled() && polarIceRenderer.isShowingNorth();
                if (!showing) {
                    int year = StateManager.getInstance().getSelectedYear();
                    System.out.println("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
                    System.out.println(" N KEY PRESSED - Activating NORTH POLE");
                    System.out.println("   Panel year: " + year);
                    System.out.println("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
                    if (polarIceCamera == null)
                        polarIceCamera = new PolarIceCameraController(camera);
                    globe.setRotation(new Vector3f(0, 0, 0));
                    polarIceRenderer.setVisiblePoles(true, false);
                    polarIceRenderer.setYear(year);
                    polarIceRenderer.setEnabled(true);
                    UIManager.getInstance().showPanel("polarIce");
                    if (polarIcePanel != null) polarIcePanel.setActivePole(true);
                    polarIceCamera.flyToNorthPole();
                    globe.setEarthRotationSpeed(0.0f);
                    globe.setRotation(new Vector3f(0, 0, 0));
                    StateManager.getInstance().setPolarIceActive(true);
                    System.out.println(" NORTH POLE ACTIVATED - enabled=" + polarIceRenderer.isEnabled());
                    if (narratorController != null)
                        narratorController.onPolarIceActivated(true, year);
                } else {
                    polarIceRenderer.setEnabled(false);
                    if (polarIceCamera != null) polarIceCamera.stop();
                    UIManager.getInstance().hidePanel("polarIce");
                    StateManager.getInstance().setPolarIceActive(false);
                    System.out.println(" NORTH POLE deactivated");
                }
            }

            // ── M — South Pole ────────────────────────────────────────────
            if (action == GLFW_PRESS && key == GLFW_KEY_M) {
                if (polarIceCamera != null && polarIceCamera.isFlying()) {
                    System.out.println(" Camera is still flying, please wait...");
                    return;
                }
                boolean showing = polarIceRenderer.isEnabled() && polarIceRenderer.isShowingSouth();
                if (!showing) {
                    int year = StateManager.getInstance().getSelectedYear();
                    System.out.println("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
                    System.out.println(" M KEY PRESSED - Activating SOUTH POLE");
                    System.out.println("   Panel year: " + year);
                    System.out.println("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
                    if (polarIceCamera == null)
                        polarIceCamera = new PolarIceCameraController(camera);
                    globe.setRotation(new Vector3f(0, 0, 0));
                    polarIceRenderer.setVisiblePoles(false, true);
                    polarIceRenderer.setYear(year);
                    polarIceRenderer.setEnabled(true);
                    UIManager.getInstance().showPanel("polarIce");
                    if (polarIcePanel != null) polarIcePanel.setActivePole(false);
                    polarIceCamera.flyToSouthPole();
                    globe.setEarthRotationSpeed(0.0f);
                    StateManager.getInstance().setPolarIceActive(true);
                    System.out.println(" SOUTH POLE ACTIVATED - enabled=" + polarIceRenderer.isEnabled());
                    if (narratorController != null)
                        narratorController.onPolarIceActivated(false, year);
                } else {
                    polarIceRenderer.setEnabled(false);
                    if (polarIceCamera != null) polarIceCamera.stop();
                    UIManager.getInstance().hidePanel("polarIce");
                    StateManager.getInstance().setPolarIceActive(false);
                    System.out.println(" SOUTH POLE deactivated");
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

        renderer = new Renderer();
        camera   = new Camera();
        UIManager.getInstance().setCamera(camera);

        mlClient = new MLPredictionClient();
        if (mlClient.isServerAvailable())
            System.out.println(" ML Predictions enabled!");
        else
            System.out.println(" ML Predictions unavailable - server not running");

        ClimateModel.getInstance(mlClient);
        camera.setPosition(0.0f, 0.0f, 25.0f);

        StateManager.getInstance().initialize();
        DataManager.getInstance().initialize();

        globe = new Globe();
        com.climasim.debug.TextureAlignmentProbe.run();
        UIManager.getInstance().setGlobe(globe);

        sharedGlobeShader = new GlobeShader();
        sharedGlobeShader.setupTextureUnits();

        pointShader = new PointShader();

        heatMap = new HeatMap(pointShader);
        heatMap.setEnabled(false);
        heatMap.setParticleSize(8.0f);
        heatMap.updateForYear(2024);

        int skyboxTexture = TextureLoader.loadTexture("textures/milky_way.jpg");
        skyboxRenderer    = new SkyboxRenderer(skyboxTexture);

        celestialRenderer = new CelestialRenderer();
        celestialRenderer.setEnabled(false);

        blackHoleRenderer = new BlackHoleRenderer(pointShader);
        blackHoleRenderer.setEnabled(false);
        camera.setBlackHoleVisualScale(blackHoleRenderer.getVisualScale());

        satelliteRenderer = new SatelliteRenderer(pointShader);
        satelliteRenderer.setEnabled(false);
        satelliteRenderer.updateForYear(2024);

        cloudRenderer = new TemperatureCloudRenderer(pointShader);
        cloudRenderer.setEnabled(false);
        cloudRenderer.setHeatMap(heatMap);

        UIManager.getInstance().initialize(window);
        UIManager.getInstance().setIssueNarrationCallback((dataType, year) -> {
            if (narratorController != null)
                narratorController.onClimateIssueNarrate(dataType, year, "");
        });

        UIManager.getInstance().setParticleLayerCallback((layer, enable) -> {
            if (particleVisualizer == null) return;
            switch (layer) {
                case "temperature": particleVisualizer.setShowTemperature(enable); break;
                case "forest":      particleVisualizer.setShowForest(enable);      break;
                case "sea_level":   particleVisualizer.setShowSeaLevel(enable);    break;
                case "disasters":   particleVisualizer.setShowDisasters(enable);   break;
                case "co2":         particleVisualizer.setShowCO2(enable);         break;
                // FIX: referenced by toggleIssuePanel()'s clear-all list but had no case here
                case "ocean_ph":    particleVisualizer.setShowOceanPH(enable);     break;
                case "emissions":
                    particleVisualizer.setShowEmissions(enable);
                break;
            }
            if (enable) particleVisualizer.updateForYear(
                StateManager.getInstance().getSelectedYear());
        });

        UIManager.getInstance().setNarrationCallbacks(
            (year, prediction) -> {
                if (narratorController != null)
                    narratorController.onClimateYearChanged(year, prediction);
            },
            () -> { if (narratorController != null) narratorController.stopNarration(); },
            () -> narratorController != null && narratorController.isPlaying()
        );

        UIManager.getInstance().setPlanetViewDependencies(camera, celestialRenderer);
        UIManager.getInstance().setPlanetViewBlackHoleCallback(
            active -> {
                camera.startBlackHoleJourney();
                blackHoleRenderer.setEnabled(active);
                StateManager.getInstance().enableBlackHole(active);
                if (!active) {
                    camera.returnToEarth();
                    blackHoleRenderer.setEnabled(false);
                }
            }
        );

        temperaturePanel = new TemperatureVisualizationPanel(heatMap, globe, camera);

        // ── Polar Ice ──────────────────────────────────────────────────────
        polarIceData = new PolarIceData();
        polarIceData.loadAllData(
            "src/main/resources/data/polar_ice/north",
            "src/main/resources/data/polar_ice/south"
        );
        DataManager.getInstance().setPolarIceData(polarIceData);   // single instance, shared everywhere

        // Bug 9 fix: loadMLPredictions() NOT called here.
        // It will be called by startMLServer() after the server confirms ready.
        narratorController = new NarrationController(polarIceData);

        polarIceRenderer = new PolarIceRenderer(pointShader, polarIceData);
        polarIceRenderer.setEnabled(false);
        polarIceRenderer.setYear(2025);

        polarIcePanel = new PolarIcePanel(polarIceData, StateManager.getInstance(), narratorController);

        UIManager.getInstance().wirePolarIceToTimeline(polarIceRenderer, polarIceData);
        UIManager.getInstance().setTimelineMLCallback(() -> {
            if (mlClient == null || !mlClient.isServerAvailable()) {
                Thread t = new Thread(this::startMLServer, "ml-server-startup");
                t.setDaemon(true);
                t.start();
            }
        });
        UIManager.getInstance().setPolarIceCameraForTimeline(polarIceCamera);
        UIManager.getInstance().setGlobeForTimeline(globe);
        polarIceCamera = new PolarIceCameraController(camera);   // ← the ONLY thing that was left after the duplicate block

        // Register the properly initialised panel (Bug 3: overwrites the null UIManager created)
        UIManager.getInstance().registerPanel("polarIce", polarIcePanel);

        // ── Climate Data Particle Visualizer ──────────────────────────────
        System.out.println(" Initializing Climate Particle Visualizer...");
        particleVisualizer = new ClimateParticleVisualizer();
        UIManager.getInstance().setParticleVisualizer(particleVisualizer);

        threeViewPanel = new ThreeViewPanel(particleVisualizer, globe, camera);
        UIManager.getInstance().setThreeViewPanel(threeViewPanel);
        System.out.println("ThreeViewPanel initialized and connected");
        System.out.println(" Particle Visualizer initialized!");

        System.out.println(" Application initialized!");
    }

    // =========================================================================
    // ML SERVER
    // =========================================================================
    private Process mlServerProcess = null;

    private void startMLServer() {
        System.out.println(" === STARTING ML SERVER ===");
        try {
            java.net.http.HttpClient testClient = java.net.http.HttpClient.newBuilder()
                .connectTimeout(java.time.Duration.ofSeconds(2))
                .build();
            java.net.http.HttpRequest testReq = java.net.http.HttpRequest.newBuilder()
                .uri(java.net.URI.create("http://localhost:5000/health"))
                .GET().build();

            try {
                var response = testClient.send(testReq, java.net.http.HttpResponse.BodyHandlers.ofString());
                System.out.println(" ML Server already running (status: " + response.statusCode() + ")");
                // Bug 9 fix: call loadMLPredictions here if server was already up
                loadMLPredictions();
                return;
            } catch (java.net.ConnectException e) {
                System.out.println(" ML Server not running, will start it...");
            } catch (Exception e) {
                System.out.println(" Could not check ML server: " + e.getMessage());
            }

            String projectDir = System.getProperty("user.dir");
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
            if (pythonExe == null) { System.err.println(" No Python executable found!"); return; }

            String serverScript = projectDir + "\\ml_models\\maximum_ml_server.py";
            if (!new java.io.File(serverScript).exists()) {
                System.err.println(" Server script not found at: " + serverScript); return;
            }

            ProcessBuilder pb = new ProcessBuilder(pythonExe, serverScript);
            pb.directory(new java.io.File(projectDir));
            pb.redirectErrorStream(true);
            pb.redirectOutput(new java.io.File(projectDir + "\\ml_server.log"));
            mlServerProcess = pb.start();
            System.out.println(" ML Server started (PID: " + mlServerProcess.pid() + ")");
            System.out.println("   Waiting for server to be ready...");

            for (int i = 0; i < 20; i++) {
                Thread.sleep(500);
                try {
                    var response = testClient.send(testReq,
                        java.net.http.HttpResponse.BodyHandlers.ofString());
                    if (response.statusCode() == 200) {
                        System.out.println(" ML Server ready after " + ((i + 1) * 500) + "ms");
                        // Bug 9 fix: load predictions now that the server is confirmed ready
                        loadMLPredictions();
                        return;
                    }
                } catch (Exception ignored) {}
            }
            System.out.println(" ML Server started but not responding yet - check ml_server.log");

        } catch (Exception e) {
            System.err.println(" Could not auto-start ML server: " + e.getMessage());
            e.printStackTrace();
        }
    }
    private void setWindowIcon(String... iconPaths) {
        try (MemoryStack stack = stackPush()) {
            GLFWImage.Buffer icons = GLFWImage.malloc(iconPaths.length, stack);

            for (int i = 0; i < iconPaths.length; i++) {
                IntBuffer w = stack.mallocInt(1);
                IntBuffer h = stack.mallocInt(1);
                IntBuffer comp = stack.mallocInt(1);

                ByteBuffer pixels = org.lwjgl.stb.STBImage.stbi_load(iconPaths[i], w, h, comp, 4);
                if (pixels == null) {
                    System.err.println("Failed to load window icon '" + iconPaths[i]
                        + "': " + org.lwjgl.stb.STBImage.stbi_failure_reason());
                    continue;
                }
                icons.get(i).set(w.get(0), h.get(0), pixels);
            }

            glfwSetWindowIcon(window, icons);
            // Note: pixel buffers loaded via stbi_load are NOT freed here — GLFW
            // may still be reading them when glfwSetWindowIcon returns on some
            // platforms. This matches how STBImage is otherwise used in TextureLoader.
        }
    }

    // =========================================================================
    // ML PREDICTIONS
    // Bug 9 fix: method is only called from startMLServer() after the server is
    // confirmed healthy, never from init().
    // =========================================================================
    private void loadMLPredictions() {
        if (mlClient == null || !mlClient.isServerAvailable()) {
            System.out.println(" ML server not available");
            return;
        }

        System.out.println(" Loading ML predictions...");

        float[] historicalIce  = new float[47];
        float[] historicalTemp = new float[47];
        float[] historicalCO2  = new float[47];

        for (int year = 1979; year <= 2025; year++) {
            int idx = year - 1979;
            historicalIce[idx]  = polarIceData.getSeptemberExtent(year, PolarIceData.NORTH);
            historicalTemp[idx] = (float) (0.5 + (year - 1979) * 0.025);
            historicalCO2[idx]  = (float) (339 + (year - 1979) * 1.8);
        }

        MLPrediction icePrediction = mlClient.predictIce(historicalIce, historicalTemp,
            historicalCO2, 75);

        if (icePrediction != null) {
            System.out.println("\n Arctic Ice Predictions:");
            System.out.println("   2030: " + String.format("%.2f", icePrediction.getPredictionForYear(2030)) + " M km²");
            System.out.println("   2050: " + String.format("%.2f", icePrediction.getPredictionForYear(2050)) + " M km²");
            System.out.println("   2075: " + String.format("%.2f", icePrediction.getPredictionForYear(2075)) + " M km²");
            System.out.println("   2100: " + String.format("%.2f", icePrediction.getPredictionForYear(2100)) + " M km²");
            storePredictions(icePrediction);
        } else {
            System.out.println(" Failed to get ice predictions");
        }
    }

    private void storePredictions(MLPrediction icePrediction) {
        if (polarIceData != null && icePrediction != null) {
            polarIceData.setMLPredictions(icePrediction);
            System.out.println(" ML predictions stored in PolarIceData");
        }
    }

    // =========================================================================
    // PARTICLE CLICK
    // =========================================================================
    private void handleParticleClick() {
        if (particleVisualizer == null || !particleVisualizer.isAnyLayerActive()) return;
        ImGuiIO io = ImGui.getIO();
        if (io.getWantCaptureMouse()) return;
        Vector3f camPos = camera.getPosition();
        Vector3f rayDir = camera.getRayDirection(mouseInput.getX(), mouseInput.getY(), fbWidth, fbHeight);
        DataParticle hit = particleVisualizer.checkHover(camPos, rayDir);
        if (hit != null) {
            particleVisualizer.selectParticle(hit);
            System.out.println("Selected: " + hit.location + " — " + hit.dataType);
            if (threeViewPanel != null) threeViewPanel.selectLocation(hit);
            if (narratorController != null)
                narratorController.onLocationSelected(
                    hit.dataType, hit.location,
                    StateManager.getInstance().getSelectedYear(), hit.description);
        }
    }

    // =========================================================================
    // MAIN LOOP
    // =========================================================================
    private void loop() {
        System.out.println(" Starting render loop...");
        lastTime = glfwGetTime();
        while (!glfwWindowShouldClose(window)) {
            double now = glfwGetTime();
            double dt  = now - lastTime;
            if (dt >= targetFrameTime) {
                update((float) dt);
                render();
                lastTime = now;
            }
            glfwPollEvents();
        }
    }

    // =========================================================================
    // UPDATE
    // =========================================================================
    private void update(float dt) {
        mouseInput.input();
        handleCameraKeyboard(dt);

        ImGuiIO io = ImGui.getIO();
        boolean imguiWantsMouse = io.getWantCaptureMouse();
        if (imguiWantsMouse && !mouseInput.isLeftButtonPressed()) {
            mouseInput.clearDisplacement();
            mouseInput.resetScroll();
        }

        camera.update(mouseInput, dt);

        mouseInput.clearDisplacement();
        mouseInput.resetScroll();

        boolean shouldPause = com.climasim.state.StateManager.getInstance().isPolarIceActive();
        if (threeViewPanel != null && threeViewPanel.isVisible()) {
            if (threeViewPanel.getViewMode() ==
                    com.climasim.core.LocationManager.ViewMode.LOCAL)
                shouldPause = true;
        }

        boolean isDragging = glfwGetMouseButton(window, GLFW_MOUSE_BUTTON_LEFT) == GLFW_PRESS
            && !ImGui.getIO().getWantCaptureMouse();
        boolean isFlying = camera.isFlyingToLocation();

        if (shouldPause || isDragging || isFlying) globe.setEarthRotationSpeed(0.0f);
        else                                       globe.setEarthRotationSpeed(0.5f);

        if (polarIceCamera != null) polarIceCamera.update(dt);

        if (!celestialRenderer.isEnabled())
            mainSunPosition.set(computeSubsolarSunPosition());
        globe.setSunPosition(mainSunPosition);

        globe.update(dt);

        if (celestialRenderer != null && celestialRenderer.isEnabled()) {
            celestialRenderer.update(dt);
            org.joml.Vector3f earthPos = celestialRenderer.getEarthPosition();
            globe.setPosition(earthPos);
            globe.setSunPosition(celestialRenderer.getSunPosition());
            if (satelliteRenderer != null) satelliteRenderer.setEarthPosition(earthPos);
        }

        syncRendererStates();
        ClimateModel.getInstance().update(StateManager.getInstance().getSelectedYear());
        if (satelliteRenderer  != null) satelliteRenderer.update(dt);
        if (cloudRenderer      != null) cloudRenderer.update(dt);
        if (blackHoleRenderer  != null) blackHoleRenderer.update(dt);
        if (polarIceRenderer   != null) polarIceRenderer.update(dt);
        if (polarIcePanel      != null) polarIcePanel.update(dt);
        if (particleVisualizer != null) particleVisualizer.update(dt);

        if (StateManager.getInstance().getCurrentState() == AppState.TEMPERATURE_VISUALIZATION)
            temperaturePanel.update(dt);

        UIManager.getInstance().update(dt);
    }

    private Vector3f computeSubsolarSunPosition() {
        java.time.ZonedDateTime utcNow = java.time.ZonedDateTime.now(java.time.ZoneOffset.UTC);
        int    dayOfYear = utcNow.getDayOfYear();
        double hourUTC   = utcNow.getHour() + utcNow.getMinute() / 60.0 + utcNow.getSecond() / 3600.0;
        double sunLat    = 23.45 * Math.sin(Math.toRadians(360.0 / 365.0 * (dayOfYear - 80)));
        double sunLon    = (12.0 - hourUTC) * 15.0;
        double phi       = Math.toRadians(90.0 - sunLat);
        double theta     = Math.toRadians(sunLon + 180.0);

        // This is the geographic direction, in Globe's LOCAL/object-space phi/theta
        // convention (see generateTextureBasedSphere()) — NOT world space yet.
        float lx = (float) (Math.sin(phi) * Math.cos(theta));
        float ly = (float)  Math.cos(phi);
        float lz = (float) (Math.sin(phi) * Math.sin(theta));

        
        org.joml.Vector4f worldDir = (globe != null)
            ? globe.getTiltMatrix().transform(new org.joml.Vector4f(lx, ly, lz, 0f))
            : new org.joml.Vector4f(lx, ly, lz, 0f);

        return new Vector3f(worldDir.x, worldDir.y, worldDir.z).normalize().mul(MAIN_SUN_DISTANCE);
    }

    // =========================================================================
    // SYNC RENDERER STATES
    // Bug 2 + Bug 8 fixes applied here.
    // =========================================================================
    private void syncRendererStates() {
        StateManager sm = StateManager.getInstance();

        // ── Heat map ─────────────────────────────────────────────────────────
        boolean wantHeat = (sm.getCurrentState() == AppState.TEMPERATURE_VISUALIZATION);
        if (heatMap.isEnabled() != wantHeat) {
            heatMap.setEnabled(wantHeat);
            if (wantHeat) heatMap.updateForYear(sm.getSelectedYear());
        }

        // ── Bug 2: black hole — fully driven by StateManager flag ─────────────
        // The flag is set by both the B key handler and UIManager's panel toggle,
        // so there is a single authoritative source of truth.
        boolean blackHoleWanted = sm.isBlackHoleActive();
        if (blackHoleRenderer != null && blackHoleRenderer.isEnabled() != blackHoleWanted) {
            blackHoleRenderer.setEnabled(blackHoleWanted);
            if (blackHoleWanted) camera.startBlackHoleJourney();
            else                  camera.returnToEarth();
        }

        // ── Bug 2 + Bug 8: celestial renderer ────────────────────────────────
        boolean celestialActive = sm.isCelestialObjectsActive();
        if (celestialRenderer.isEnabled() != celestialActive) {
            celestialRenderer.setEnabled(celestialActive);
            if (celestialActive) {
                globe.setExplorerMode(false);
            } else if (!blackHoleWanted) {
                // Bug 2: only reset Earth if the black hole journey is NOT the reason
                // celestial objects are being disabled. During a BH journey we want
                // Earth to stay wherever the celestial renderer had placed it.
                globe.setPosition(new org.joml.Vector3f(0, 0, 0));
                // Bug 8: earthRot.y = 0 line removed — prevented jarring rotation
                // snap when returning from the solar system view.
                globe.setExplorerMode(true);
                System.out.println(" Earth returned to origin");
            }
        }

        // ── Satellite renderer ────────────────────────────────────────────────
        if (celestialRenderer.isEnabled() && satelliteRenderer != null)
            satelliteRenderer.setEarthPosition(celestialRenderer.getEarthPosition());
        else if (satelliteRenderer != null)
            satelliteRenderer.setEarthPosition(new org.joml.Vector3f(0, 0, 0));

        if (satelliteRenderer.isEnabled() != sm.isSatellitePollutionActive()) {
            satelliteRenderer.setEnabled(sm.isSatellitePollutionActive());
            if (sm.isSatellitePollutionActive()) lastSatelliteYear = -1;
        }
        if (satelliteRenderer.isEnabled()) {
            int yr = sm.getSelectedYear();
            if (yr != lastSatelliteYear) { satelliteRenderer.updateForYear(yr); lastSatelliteYear = yr; }
        }

        // ── Cloud renderer ───────────────────────────────────────────────────
        if (cloudRenderer.isEnabled() != sm.isCloudsVisualizationActive()) {
            cloudRenderer.setEnabled(sm.isCloudsVisualizationActive());
            if (sm.isCloudsVisualizationActive()) lastCloudYear = -1;
        }
        if (cloudRenderer.isEnabled()) {
            int yr = sm.getSelectedYear();
            if (yr != lastCloudYear) { cloudRenderer.updateForYear(yr); lastCloudYear = yr; }
        }

        // ── Globe surface (temperature/forest/ocean shader uniforms) ────────
        // Bug fix: globe.updateForYear() was never called from the per-frame
        // loop at all, so the globe's climate shader uniforms never refreshed
        // as the timeline played.
        {
            int yr = sm.getSelectedYear();
            if (yr != lastGlobeYear) { globe.updateForYear(yr); lastGlobeYear = yr; }
        }

        // ── Heat map data (only meaningful while enabled) ────────────────────
        if (heatMap.isEnabled()) {
            int yr = sm.getSelectedYear();
            if (yr != lastHeatMapYear) { heatMap.updateForYear(yr); lastHeatMapYear = yr; }
        }

        // ── Climate particle visualizer ──────────────────────────────────────
        // Bug fix: particleVisualizer.updateForYear() was previously only
        // called once, at the moment a layer was switched ON (in the
        // particleLayerCallback lambda in init()). Nothing refreshed it again
        // as the year changed afterward — so particles stayed frozen at
        // whatever year the layer was first enabled at, which is exactly the
        // "particles not reacting to the timeline" symptom.
        if (particleVisualizer != null && particleVisualizer.isAnyLayerActive()) {
            int yr = sm.getSelectedYear();
            if (yr != lastParticleYear) { particleVisualizer.updateForYear(yr); lastParticleYear = yr; }
        }
    }

    private void handleCameraKeyboard(float dt) {
        if (keysDown[GLFW_KEY_UP])           camera.processKeyboard(GLFW_KEY_UP,           dt, true);
        if (keysDown[GLFW_KEY_DOWN])         camera.processKeyboard(GLFW_KEY_DOWN,         dt, true);
        if (keysDown[GLFW_KEY_LEFT])         camera.processKeyboard(GLFW_KEY_LEFT,         dt, true);
        if (keysDown[GLFW_KEY_RIGHT])        camera.processKeyboard(GLFW_KEY_RIGHT,        dt, true);
        if (keysDown[GLFW_KEY_W])            camera.processKeyboard(GLFW_KEY_W,            dt, true);
        if (keysDown[GLFW_KEY_S])            camera.processKeyboard(GLFW_KEY_S,            dt, true);
        if (keysDown[GLFW_KEY_A])            camera.processKeyboard(GLFW_KEY_A,            dt, true);
        if (keysDown[GLFW_KEY_D])            camera.processKeyboard(GLFW_KEY_D,            dt, true);
        if (keysDown[GLFW_KEY_Q])            camera.processKeyboard(GLFW_KEY_Q,            dt, true);
        if (keysDown[GLFW_KEY_E])            camera.processKeyboard(GLFW_KEY_E,            dt, true);
        if (keysDown[GLFW_KEY_SPACE])        camera.processKeyboard(GLFW_KEY_SPACE,        dt, true);
        if (keysDown[GLFW_KEY_LEFT_CONTROL]) camera.processKeyboard(GLFW_KEY_LEFT_CONTROL, dt, true);
        if (keysDown[GLFW_KEY_LEFT_SHIFT])   camera.processKeyboard(GLFW_KEY_LEFT_SHIFT,   dt, true);
    }

    // =========================================================================
    // RENDER
    // =========================================================================
    private void render() {
        com.climasim.debug.RotationProbe.beginFrame();
        glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
        int[] ww = new int[1], wh = new int[1];
        glfwGetFramebufferSize(window, ww, wh);
        glViewport(0, 0, ww[0], wh[0]);
        camera.updateProjection(ww[0], wh[0]);
        UIManager.getInstance().setFramebufferSize(ww[0], wh[0]);
        fbWidth  = ww[0];
        fbHeight = wh[0];

        AppState state = StateManager.getInstance().getCurrentState();
        switch (state) {
            case WELCOME: renderWelcomeScreen();     break;
            default:      renderMainApplication();   break;
        }

        UIManager.getInstance().render();
        com.climasim.debug.RotationProbe.endFrameAndCompare();
        glfwSwapBuffers(window);
    }

    private void renderWelcomeScreen() {
        Matrix4f view = camera.getViewMatrix();
        Matrix4f proj = camera.getProjectionMatrix();
        if (skyboxRenderer  != null) skyboxRenderer.render(view, proj);
        if (celestialRenderer != null && celestialRenderer.isEnabled())
            celestialRenderer.render(view, proj);
        renderer.renderGlobe(globe, camera, 0.7f);
        globe.renderAtmosphere(view, proj);
        if (satelliteRenderer != null && satelliteRenderer.isEnabled())
            satelliteRenderer.render(view, proj);
    }

    private void renderMainSun(Matrix4f view, Matrix4f proj) {
        if (celestialRenderer == null) return;
        celestialRenderer.renderMainPanelSun(view, proj, mainSunPosition);
    }

    private void renderMainApplication() {
        Matrix4f view = camera.getViewMatrix();
        Matrix4f proj = camera.getProjectionMatrix();

        if (skyboxRenderer  != null) skyboxRenderer.render(view, proj);
        if (celestialRenderer != null && celestialRenderer.isEnabled())
            celestialRenderer.render(view, proj);

        renderer.renderGlobe(globe, camera, 1.0f);

        if (celestialRenderer == null || !celestialRenderer.isEnabled())
            renderMainSun(view, proj);

        globe.renderAtmosphere(view, proj);

        if (blackHoleRenderer != null && blackHoleRenderer.isEnabled())
            blackHoleRenderer.render(view, proj);

        renderTemperatureClouds();
        renderHeatMap();
        renderClimateParticles();

        if (polarIceRenderer != null && polarIceRenderer.isEnabled()) {
            Vector3f sunPos = (celestialRenderer != null && celestialRenderer.isEnabled())
                ? celestialRenderer.getSunPosition() : mainSunPosition;
            Matrix4f gm = globe.getModelMatrix();
            com.climasim.debug.RotationProbe.snapshot("polarice", gm, globe.getRotationY());
            polarIceRenderer.render(camera.getViewMatrix(), camera.getProjectionMatrix(),
                sunPos, globe.getModelMatrix());
        }

        if (satelliteRenderer != null && satelliteRenderer.isEnabled())
            satelliteRenderer.render(view, proj);

        if (StateManager.getInstance().getCurrentState() == AppState.TEMPERATURE_VISUALIZATION)
            temperaturePanel.render3D(view, proj, 1.0f);
    }

    private void renderTemperatureClouds() {
        if (cloudRenderer == null || !cloudRenderer.isEnabled()) return;
        Matrix4f gm = globe.getModelMatrix();
        com.climasim.debug.RotationProbe.snapshot("clouds", gm, globe.getRotationY());
        cloudRenderer.render(camera.getViewMatrix(), camera.getProjectionMatrix(), gm);
    }

    private void renderHeatMap() {
        if (heatMap == null || !heatMap.isEnabled() || heatMap.getParticleCount() == 0) return;
        Matrix4f gm = globe.getModelMatrix();
        com.climasim.debug.RotationProbe.snapshot("heatmap", gm, globe.getRotationY());
        heatMap.render(camera.getViewMatrix(), camera.getProjectionMatrix(), gm);
    }

    /**
     * Bug 7 fix: particleBuffer is now a persistent class field (allocated once).
     * Previously a new native buffer was malloc'd and free'd every frame (~60 times/s),
     * causing GC pressure and native heap fragmentation.
     */
    private void renderClimateParticles() {
        if (particleVisualizer == null || !particleVisualizer.isAnyLayerActive()) return;
        
        List<DataParticle> particles = particleVisualizer.getActiveParticles();
        if (particles.isEmpty()) return;

        Matrix4f view       = camera.getViewMatrix();
        Matrix4f proj       = camera.getProjectionMatrix();
        Matrix4f globeModel = globe.getModelMatrix();
        com.climasim.debug.RotationProbe.snapshot("particles", globeModel, globe.getRotationY());

        particleVisualizer.setGlobeModelMatrix(globeModel);

        int     particleCount = particles.size();
        int     floatCount    = particleCount * 7;  // x, y, z, r, g, b, a
        float[] vertexData    = new float[floatCount];

        int idx = 0;
        for (DataParticle p : particles) {
            vertexData[idx++] = p.position.x;
            vertexData[idx++] = p.position.y;
            vertexData[idx++] = p.position.z;
            vertexData[idx++] = p.color.x;
            vertexData[idx++] = p.color.y;
            vertexData[idx++] = p.color.z;
            vertexData[idx++] = 0.92f;
        }

        // Allocate GPU buffers once
        if (particleVao == 0) {
            particleVao = org.lwjgl.opengl.GL30.glGenVertexArrays();
            particleVbo = org.lwjgl.opengl.GL15.glGenBuffers();
        }

        // Bug 7: grow the persistent buffer only if particle count exceeds capacity
        if (particleBuffer == null || particleBuffer.capacity() < floatCount) {
            if (particleBuffer != null)
                org.lwjgl.system.MemoryUtil.memFree(particleBuffer);
            // Allocate with headroom so we don't reallocate on minor particle count changes
            particleBuffer = org.lwjgl.system.MemoryUtil.memAllocFloat(floatCount + 700);
        }
        particleBuffer.clear();
        particleBuffer.put(vertexData).flip();

        org.lwjgl.opengl.GL30.glBindVertexArray(particleVao);
        org.lwjgl.opengl.GL15.glBindBuffer(
            org.lwjgl.opengl.GL15.GL_ARRAY_BUFFER, particleVbo);
        org.lwjgl.opengl.GL15.glBufferData(
            org.lwjgl.opengl.GL15.GL_ARRAY_BUFFER, particleBuffer,
            org.lwjgl.opengl.GL15.GL_DYNAMIC_DRAW);

        // position: location 0, 3 floats
        org.lwjgl.opengl.GL20.glVertexAttribPointer(
            0, 3, org.lwjgl.opengl.GL11.GL_FLOAT, false, 7 * Float.BYTES, 0);
        org.lwjgl.opengl.GL20.glEnableVertexAttribArray(0);

        // color+alpha: location 1, 4 floats
        org.lwjgl.opengl.GL20.glVertexAttribPointer(
            1, 4, org.lwjgl.opengl.GL11.GL_FLOAT, false, 7 * Float.BYTES, 3 * Float.BYTES);
        org.lwjgl.opengl.GL20.glEnableVertexAttribArray(1);

        pointShader.use();
        pointShader.setMatrix4f("model", globeModel);
        pointShader.setView(view);
        pointShader.setProjection(proj);

        float dist = camera.getDistance();
        pointShader.setPointSize(dist * 6.0f);
        pointShader.setGlowFactor(0.5f);

        org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_BLEND);
        org.lwjgl.opengl.GL11.glBlendFunc(
            org.lwjgl.opengl.GL11.GL_SRC_ALPHA,
            org.lwjgl.opengl.GL11.GL_ONE_MINUS_SRC_ALPHA);
        org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_DEPTH_TEST);
        org.lwjgl.opengl.GL11.glDepthMask(true);
        org.lwjgl.opengl.GL11.glDepthFunc(org.lwjgl.opengl.GL11.GL_LESS);
        org.lwjgl.opengl.GL11.glDrawArrays(org.lwjgl.opengl.GL11.GL_POINTS, 0, particleCount);
        com.climasim.debug.RotationProbe.checkGLError("particles-draw");
        org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_BLEND);
        org.lwjgl.opengl.GL11.glDepthMask(true);
        org.lwjgl.opengl.GL30.glBindVertexArray(0);
        pointShader.unbind();
    }

    public void updateYearVisualization(int year) {
        if (globe    != null) globe.updateForYear(year);
        if (heatMap  != null) heatMap.updateForYear(year);
        if (satelliteRenderer != null) satelliteRenderer.updateForYear(year);
        if (cloudRenderer     != null) cloudRenderer.updateForYear(year);
        if (particleVisualizer != null) particleVisualizer.updateForYear(year);
    }

    // =========================================================================
    // CLEANUP
    // Bug 10 fix: ML server is shut down FIRST, before any GL/audio cleanup.
    // =========================================================================
    private void cleanup() {
        System.out.println(" Cleaning up...");

        // Bug 10: stop ML server before anything else so it doesn't receive
        // requests from other subsystems during their own teardown.
        if (mlServerProcess != null && mlServerProcess.isAlive()) {
            mlServerProcess.destroy();
            System.out.println(" ML Server stopped");
        }

        if (narratorController != null) narratorController.shutdown();
        if (heatMap            != null) heatMap.cleanup();
        if (celestialRenderer  != null) celestialRenderer.cleanup();
        if (satelliteRenderer  != null) satelliteRenderer.cleanup();
        if (cloudRenderer      != null) cloudRenderer.cleanup();
        if (pointShader        != null) pointShader.cleanup();
        if (globe              != null) globe.cleanup();
        if (renderer           != null) renderer.cleanup();
        if (skyboxRenderer     != null) skyboxRenderer.cleanup();
        if (blackHoleRenderer  != null) blackHoleRenderer.cleanup();
        if (polarIceRenderer   != null) polarIceRenderer.cleanup();

        // Free GPU particle buffers
        if (particleVao != 0) {
            org.lwjgl.opengl.GL15.glDeleteBuffers(particleVbo);
            org.lwjgl.opengl.GL30.glDeleteVertexArrays(particleVao);
        }

        // Bug 7: free persistent native buffer (would leak without this)
        if (particleBuffer != null) {
            org.lwjgl.system.MemoryUtil.memFree(particleBuffer);
            particleBuffer = null;
        }

        if (sharedGlobeShader != null) sharedGlobeShader.cleanup();
        UIManager.getInstance().cleanup();

        if (window != 0) {
            glfwFreeCallbacks(window);
            glfwDestroyWindow(window);
        }
        glfwTerminate();
        glfwSetErrorCallback(null).free();

        System.out.println(" Cleanup complete!");
    }

    public long   getWindow()   { return window; }
    public Camera getCamera()   { return camera; }
    public Globe  getGlobe()    { return globe; }
    public HeatMap getHeatMap() { return heatMap; }
}