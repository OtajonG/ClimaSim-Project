package com.climasim.ui.panels;

import org.joml.Vector3f;

import com.climasim.core.Camera;
import com.climasim.visualization.CelestialRenderer;
import com.climasim.ui.UIManager;
import com.climasim.ui.UILayoutManager;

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
    private static final String[] PLANET_NAMES  = {"Mercury", "Venus", "Mars", "Jupiter", "Saturn"};

    // Moon flag
    private boolean viewingMoon = false;
    private int selectedPlanetIndex = -1;
    private boolean viewingEarth = true;

    // Smooth fly-to animation state
    private boolean blackHoleActive = false;
    private boolean isAnimating = false;
    private float animProgress = 0.0f;
    private static final float ANIM_DURATION = 1.5f;

    private Vector3f animStartPos   = new Vector3f();
    private Vector3f animTargetPos  = new Vector3f();
    private float    animStartDist  = 25.0f;
    private float    animTargetDist = 25.0f;

    public PlanetViewPanel(Camera camera, CelestialRenderer celestialRenderer) {
        this.camera = camera;
        this.celestialRenderer = celestialRenderer;
        System.out.println("PlanetViewPanel initialized");
    }

    public void render(float deltaTime) {

        if (!celestialRenderer.isEnabled()) return;

        if (isAnimating) {
            tickAnimation(deltaTime);
        }

        UIManager.applyPanelBounds(UIManager.getInstance().getUILayoutManager().get().rightContent);

        int flags = ImGuiWindowFlags.NoResize
                  | ImGuiWindowFlags.NoMove
                  | ImGuiWindowFlags.NoTitleBar
                  | ImGuiWindowFlags.NoScrollbar;

        if (ImGui.begin("##PlanetViewBar", flags)) {

            float rowWidth = ImGui.getContentRegionAvailX();
            if (ImGui.button("Back to Globe", rowWidth, 28.0f))
                UIManager.getInstance().returnToGlobe();
            ImGui.separator();
            float pairWidth = UILayoutManager.buttonWidth(rowWidth, 2, ImGui.getStyle().getItemSpacingX());
            float planetWidth = UILayoutManager.buttonWidth(rowWidth, 3, ImGui.getStyle().getItemSpacingX());

            // Earth button
            boolean earthSelected = (viewingEarth && !viewingMoon && selectedPlanetIndex == -1);
            if (earthSelected) ImGui.pushStyleColor(imgui.flag.ImGuiCol.Button, 0.2f, 0.5f, 0.9f, 1.0f);
            if (ImGui.button("Earth##home", pairWidth, 34)) {
                selectEarth();
            }
            if (earthSelected) ImGui.popStyleColor();

            ImGui.sameLine();
            
            // Moon button - NEW!
            boolean moonSelected = viewingMoon;
            if (moonSelected) ImGui.pushStyleColor(imgui.flag.ImGuiCol.Button, 0.8f, 0.4f, 0.1f, 1.0f);
            if (ImGui.button("Moon##moon", pairWidth, 34)) {
                selectMoon();
            }
            if (moonSelected) ImGui.popStyleColor();

            ImGui.spacing();

            // Planet buttons
            for (int i = 0; i < 5; i++) {
                boolean isSelected = (selectedPlanetIndex == i);

                if (isSelected) {
                    ImGui.pushStyleColor(imgui.flag.ImGuiCol.Button, 0.8f, 0.4f, 0.1f, 1.0f);
                }

                String label = PLANET_NAMES[i] + "##p" + i;

                if (ImGui.button(label, planetWidth, 34)) {
                    selectPlanet(i);
                }

                if (isSelected) {
                    ImGui.popStyleColor();
                }

                if (i % 3 != 2 && i < 4) ImGui.sameLine();
            }
            
            // Black Hole button
            ImGui.spacing();

            if (blackHoleActive) {
                ImGui.pushStyleColor(imgui.flag.ImGuiCol.Button, 0.05f, 0.0f, 0.15f, 1.0f);
                if (ImGui.button("Black Hole##bh", rowWidth, 34)) {
                    blackHoleActive = false;
                    onBlackHoleToggle(false);
                }
                ImGui.popStyleColor();
            } else {
                if (ImGui.button("Black Hole##bh", rowWidth, 34)) {
                    blackHoleActive = true;
                    selectedPlanetIndex = -1;
                    viewingEarth = false;
                    viewingMoon = false;
                    onBlackHoleToggle(true);
                }
            }

            ImGui.spacing();
            if (ImGui.button("Satellite Pollution", rowWidth, 34)) {
                com.climasim.state.StateManager.getInstance().enableSatellitePollution(true);
                UIManager.getInstance().setActivePanel("satellites");
            }

            ImGui.spacing();
            ImGui.separator();
            ImGui.beginGroup();
            
            if (viewingMoon) {
                ImGui.textColored(0.8f, 0.8f, 0.9f, 1.0f, "Viewing: Moon");
                ImGui.text("Press R to return to Earth");
            } else if (selectedPlanetIndex >= 0) {
                ImGui.textColored(1.0f, 0.8f, 0.3f, 1.0f, "Viewing: " + PLANET_NAMES[selectedPlanetIndex]);
                ImGui.text("Press R to return to Earth");
            } else if (viewingEarth) {
                ImGui.textColored(0.4f, 0.8f, 1.0f, 1.0f, "Viewing: Earth (with Moon)");
                ImGui.text("Press R to return to Earth view");
            }
            
            if (isAnimating) {
                ImGui.textColored(0.4f, 1.0f, 0.4f, 1.0f, "Flying...");
            } else {
                ImGui.textColored(0.7f, 0.7f, 0.7f, 1.0f, "Drag to orbit");
            }
            ImGui.endGroup();
        }
        ImGui.end();

        // Track current target
        if (!isAnimating) {
            if (viewingMoon) {
                trackMoon();
            } else if (selectedPlanetIndex >= 0) {
                trackSelectedPlanet();
            } else if (viewingEarth) {
                trackEarth();
            }
        }
    }
    
    public void setBlackHoleCallback(java.util.function.Consumer<Boolean> callback) {
        this.blackHoleCallback = callback;
    }

    public void resetBlackHoleToggle() { blackHoleActive = false; }

    private void onBlackHoleToggle(boolean active) {
        if (blackHoleCallback != null) {
            blackHoleCallback.accept(active);
        }
    }

    private void selectMoon() {
        if (blackHoleActive) onBlackHoleToggle(false);
        selectedPlanetIndex = -1;
        viewingEarth = false;
        viewingMoon = true;
        blackHoleActive = false;
        
        Vector3f moonPos = celestialRenderer.getMoonPosition();
        startFlyTo(moonPos, 3.0f);
        System.out.println("Viewing: Moon at position " + moonPos);
    }

    private void selectPlanet(int index) {
        if (blackHoleActive) onBlackHoleToggle(false);
        selectedPlanetIndex = index;
        viewingEarth = false;
        viewingMoon = false;
        blackHoleActive = false;

        Vector3f planetPos = celestialRenderer.getPlanetPosition(index);
        float    size      = celestialRenderer.getPlanetSize(index);

        float orbitDist = Math.max(4.0f, size * 5.0f);
        startFlyTo(planetPos, orbitDist);
        System.out.println("Viewing planet: " + PLANET_NAMES[index] + " | orbit dist = " + orbitDist);
    }

    private void selectEarth() {
        if (blackHoleActive) onBlackHoleToggle(false); // actually stop the journey, not just the UI flag
        selectedPlanetIndex = -1;
        viewingEarth = true;
        viewingMoon = false;
        blackHoleActive = false;
        
        // ✅ FIX: Get Earth's actual position from CelestialRenderer
        Vector3f earthPos = celestialRenderer.getEarthPosition();
        startFlyTo(earthPos, 15.0f);
        System.out.println("Flying to Earth at position: " + earthPos);
    }

    private void startFlyTo(Vector3f targetPos, float targetDist) {
        isAnimating   = true;
        animProgress  = 0.0f;

        animStartPos.set(camera.getPosition());
        animTargetPos.set(targetPos);
        animStartDist  = camera.getDistance();
        animTargetDist = targetDist;

        camera.setMode(Camera.CameraMode.ORBIT);
        camera.setPanOffset(targetPos.x, targetPos.y, targetPos.z);
    }

    private void tickAnimation(float dt) {
        animProgress += dt / ANIM_DURATION;

        if (animProgress >= 1.0f) {
            animProgress = 1.0f;
            isAnimating  = false;
        }

        float t = smoothStep(animProgress);

        // FIX: re-fetch the live position every tick instead of flying toward a
        // spot frozen at click-time. Planets keep moving during the flight, so the
        // old code caused a visible snap right as tracking took over afterward.
        Vector3f liveTarget = getCurrentTrackedPosition();
        if (liveTarget != null) animTargetPos.set(liveTarget);

        float dist = animStartDist + (animTargetDist - animStartDist) * t;
        camera.setDistance(dist);

        float px = animStartPos.x + (animTargetPos.x - animStartPos.x) * t;
        float py = animStartPos.y + (animTargetPos.y - animStartPos.y) * t;
        float pz = animStartPos.z + (animTargetPos.z - animStartPos.z) * t;
        camera.setPanOffset(px, py, pz);
    }

    // NEW helper — add anywhere in the class
    private Vector3f getCurrentTrackedPosition() {
        if (viewingMoon)              return celestialRenderer.getMoonPosition();
        if (selectedPlanetIndex >= 0) return celestialRenderer.getPlanetPosition(selectedPlanetIndex);
        if (viewingEarth)             return celestialRenderer.getEarthPosition();
        return null;
    }

    private void trackSelectedPlanet() {
        Vector3f pos = celestialRenderer.getPlanetPosition(selectedPlanetIndex);
        camera.setPanOffset(pos.x, pos.y, pos.z);
    }
    
    private void trackEarth() {
        // ✅ FIX: Track Earth's actual position, not origin
        Vector3f earthPos = celestialRenderer.getEarthPosition();
        camera.setPanOffset(earthPos.x, earthPos.y, earthPos.z);
    }
    
    private void trackMoon() {
        Vector3f moonPos = celestialRenderer.getMoonPosition();
        camera.setPanOffset(moonPos.x, moonPos.y, moonPos.z);
    }

    private static float smoothStep(float t) {
        return t * t * (3.0f - 2.0f * t);
    }

    public int getSelectedPlanetIndex() { return selectedPlanetIndex; }
    public boolean isAnimating()        { return isAnimating; }
    public boolean isViewingEarth()     { return viewingEarth; }
    public boolean isViewingMoon()      { return viewingMoon; }
}
