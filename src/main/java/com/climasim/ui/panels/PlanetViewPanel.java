package com.climasim.ui.panels;

import org.joml.Vector3f;

import com.climasim.core.Camera;
import com.climasim.visualization.CelestialRenderer;

import imgui.ImGui;
import imgui.flag.ImGuiWindowFlags;

/**
 * Bottom bar panel for selecting and orbiting individual planets.
 * Switches camera to ORBIT mode centered on the chosen planet.
 */
public class PlanetViewPanel {

    private final Camera camera;
    private final CelestialRenderer celestialRenderer;
    private java.util.function.Consumer<Boolean> blackHoleCallback;

    // Planet data
    private static final String[] PLANET_EMOJIS = {"☿", "♀", "♂", "♃", "♄"};
    private static final String[] PLANET_NAMES  = {"Mercury", "Venus", "Mars", "Jupiter", "Saturn"};

    // -1 = no planet selected (viewing Sun/Earth area)
    private int selectedPlanetIndex = -1;

    // Smooth fly-to animation state
    private boolean blackHoleActive = false;
    private boolean isAnimating = false;
    private float animProgress = 0.0f;
    private static final float ANIM_DURATION = 1.5f; // seconds

    private Vector3f animStartPos   = new Vector3f();
    private Vector3f animTargetPos  = new Vector3f();
    private float    animStartDist  = 25.0f;
    private float    animTargetDist = 25.0f;

    public PlanetViewPanel(Camera camera, CelestialRenderer celestialRenderer) {
        this.camera = camera;
        this.celestialRenderer = celestialRenderer;
        System.out.println("✅ PlanetViewPanel initialized");
    }

    /**
     * Call this every frame from UIManager (or wherever you render panels).
     * @param deltaTime seconds since last frame
     */
    public void render(float deltaTime) {

        // Only show when celestial renderer is active
        if (!celestialRenderer.isEnabled()) return;

        // Tick animation
        if (isAnimating) {
            tickAnimation(deltaTime);
        }

        // --- Bottom bar window ---
        float screenW = ImGui.getMainViewport().getWorkSizeX();
        float screenH = ImGui.getMainViewport().getWorkSizeY();

        float panelW = screenW;
        float panelH = 90;

        ImGui.setNextWindowPos(0, screenH - panelH);
        ImGui.setNextWindowSize(panelW, panelH);
        ImGui.setNextWindowBgAlpha(0.88f);

        int flags = ImGuiWindowFlags.NoResize
                  | ImGuiWindowFlags.NoMove
                  | ImGuiWindowFlags.NoTitleBar
                  | ImGuiWindowFlags.NoScrollbar;

        if (ImGui.begin("##PlanetViewBar", flags)) {

            ImGui.setCursorPosY(ImGui.getCursorPosY() + 6);

            // "Home" button — return to Earth
            boolean homeSelected = (selectedPlanetIndex == -1);
            if (homeSelected) ImGui.pushStyleColor(imgui.flag.ImGuiCol.Button, 0.2f, 0.5f, 0.9f, 1.0f);
            if (ImGui.button("🌍 Earth##home", 100, 60)) {
                selectEarth();
            }
            if (homeSelected) ImGui.popStyleColor();

            ImGui.sameLine(0, 12);
            ImGui.separator();
            ImGui.sameLine(0, 12);

            // One button per planet
            for (int i = 0; i < 5; i++) {
                boolean isSelected = (selectedPlanetIndex == i);

                if (isSelected) {
                    ImGui.pushStyleColor(imgui.flag.ImGuiCol.Button, 0.8f, 0.4f, 0.1f, 1.0f);
                }

                String label = PLANET_EMOJIS[i] + " " + PLANET_NAMES[i] + "##p" + i;

                if (ImGui.button(label, 100, 60)) {
                    selectPlanet(i);
                }

                if (isSelected) {
                    ImGui.popStyleColor();
                }

                if (i < 4) ImGui.sameLine(0, 8);
            }
            // Black Hole button — right after Saturn
            ImGui.sameLine(0, 12);
            ImGui.separator();
            ImGui.sameLine(0, 12);

            if (blackHoleActive) {
                ImGui.pushStyleColor(imgui.flag.ImGuiCol.Button, 0.05f, 0.0f, 0.15f, 1.0f);
                if (ImGui.button("🕳 Black Hole##bh", 110, 60)) {
                    blackHoleActive = false;
                    onBlackHoleToggle(false);
                }
                ImGui.popStyleColor();
            } else {
                if (ImGui.button("🕳 Black Hole##bh", 110, 60)) {
                    blackHoleActive = true;
                    selectedPlanetIndex = -1;
                    onBlackHoleToggle(true);
                }
            }

            // Right side — show current target info
            if (selectedPlanetIndex >= 0) {
                float infoX = screenW - 260;
                ImGui.sameLine();
                ImGui.setCursorPosX(infoX);
                ImGui.beginGroup();
                ImGui.textColored(1.0f, 0.8f, 0.3f, 1.0f,
                    "Viewing: " + PLANET_NAMES[selectedPlanetIndex]);
                ImGui.text("Press R to return to Earth");
                if (isAnimating) {
                    ImGui.textColored(0.4f, 1.0f, 0.4f, 1.0f, "Flying...");
                } else {
                    ImGui.textColored(0.7f, 0.7f, 0.7f, 1.0f, "Drag to orbit");
                }
                ImGui.endGroup();
            }
        }
        ImGui.end();

        // Keep camera locked on planet while orbiting (planet moves!)
        if (!isAnimating && selectedPlanetIndex >= 0) {
            trackSelectedPlanet();
        }
    }
    public void setBlackHoleCallback(java.util.function.Consumer<Boolean> callback) {
        this.blackHoleCallback = callback;
    }

    private void onBlackHoleToggle(boolean active) {
        if (blackHoleCallback != null) {
            blackHoleCallback.accept(active);
        }
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    private void selectPlanet(int index) {
        selectedPlanetIndex = index;

        Vector3f planetPos = celestialRenderer.getPlanetPosition(index);
        float    size      = celestialRenderer.getPlanetSize(index);

        // Orbit distance = 5× planet visual radius, minimum 4 units
        float orbitDist = Math.max(4.0f, size * 5.0f);

        startFlyTo(planetPos, orbitDist);
        System.out.println("🔭 Viewing planet: " + PLANET_NAMES[index]
            + " | orbit dist = " + orbitDist);
    }

    private void selectEarth() {
        selectedPlanetIndex = -1;
        // Fly back to origin (Earth sits near origin in your setup)
        startFlyTo(new Vector3f(0, 0, 0), 25.0f);
        System.out.println("🌍 Returning to Earth view");
    }

    private void startFlyTo(Vector3f targetPos, float targetDist) {
        isAnimating   = true;
        animProgress  = 0.0f;

        animStartPos.set(camera.getPosition());
        animTargetPos.set(targetPos);
        animStartDist  = camera.getDistance();
        animTargetDist = targetDist;

        // Switch to ORBIT and point at the new target immediately
        camera.setMode(Camera.CameraMode.ORBIT);
        camera.setPanOffset(targetPos.x, targetPos.y, targetPos.z);
    }

    private void tickAnimation(float dt) {
        animProgress += dt / ANIM_DURATION;

        if (animProgress >= 1.0f) {
            animProgress = 1.0f;
            isAnimating  = false;
        }

        // Smooth ease in-out
        float t = smoothStep(animProgress);

        float dist = animStartDist + (animTargetDist - animStartDist) * t;
        camera.setDistance(dist);

        // Keep pan offset tracking the animated midpoint so the globe
        // doesn't suddenly jump
        float px = animStartPos.x + (animTargetPos.x - animStartPos.x) * t;
        float py = animStartPos.y + (animTargetPos.y - animStartPos.y) * t;
        float pz = animStartPos.z + (animTargetPos.z - animStartPos.z) * t;
        camera.setPanOffset(px, py, pz);
    }

    /**
     * While orbiting a planet, continuously update the camera's pan offset
     * so it stays centred on the planet even as it moves along its orbit.
     */
    private void trackSelectedPlanet() {
        Vector3f pos = celestialRenderer.getPlanetPosition(selectedPlanetIndex);
        camera.setPanOffset(pos.x, pos.y, pos.z);
    }

    private static float smoothStep(float t) {
        return t * t * (3.0f - 2.0f * t);
    }

    // -------------------------------------------------------------------------
    // Getters
    // -------------------------------------------------------------------------

    public int getSelectedPlanetIndex() { return selectedPlanetIndex; }
    public boolean isAnimating()        { return isAnimating; }
}