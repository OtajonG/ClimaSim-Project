package com.climasim.core.input;

import org.joml.Vector2f;
import static org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_1;
import static org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_2;
import static org.lwjgl.glfw.GLFW.GLFW_PRESS;
import static org.lwjgl.glfw.GLFW.GLFW_RELEASE;

/**
 * Handles mouse input for 3D camera controls and UI interaction
 *
 * FIXES:
 *   1. inWindow check removed — was always false, blocking all drag
 *   2. displVec now computed directly in mouseCallback (no separate input() needed)
 *   3. mouseButtonCallback uses PRESS/RELEASE correctly so held drag works
 */
public class MouseInput {

    private final Vector2f previousPos;
    private final Vector2f currentPos;
    private final Vector2f displVec;

    private boolean leftButtonPressed  = false;
    private boolean rightButtonPressed = false;

    private float scrollDelta = 0.0f;

    // Track whether previousPos is valid (first frame has no delta)
    private boolean hasPreviousPos = false;

    public MouseInput() {
        previousPos = new Vector2f(0, 0);
        currentPos  = new Vector2f(0, 0);
        displVec    = new Vector2f(0, 0);
    }

    /**
     * GLFW mouse position callback — called every time mouse moves.
     * Computes displacement here so it's always fresh.
     */
    public void mouseCallback(long window, double xpos, double ypos) {
        if (hasPreviousPos) {
            // FIX: X drag → yaw (left/right),  Y drag → pitch (up/down)
            // Previous code had X and Y swapped
            displVec.x = (float)(xpos - previousPos.x);  // horizontal → yaw
            displVec.y = (float)(ypos - previousPos.y);  // vertical   → pitch
        } else {
            displVec.set(0, 0);
            hasPreviousPos = true;
        }

        previousPos.x = (float) xpos;
        previousPos.y = (float) ypos;
        currentPos.x  = (float) xpos;
        currentPos.y  = (float) ypos;
    }

    /**
     * GLFW mouse button callback.
     * FIX: use PRESS to set true, RELEASE to set false — so held drag works.
     */
    public void mouseButtonCallback(long window, int button, int action, int mods) {
        if (button == GLFW_MOUSE_BUTTON_1) {
            if (action == GLFW_PRESS)   leftButtonPressed = true;
            if (action == GLFW_RELEASE) leftButtonPressed = false;
        }
        if (button == GLFW_MOUSE_BUTTON_2) {
            if (action == GLFW_PRESS)   rightButtonPressed = true;
            if (action == GLFW_RELEASE) rightButtonPressed = false;
        }
    }

    /**
     * GLFW scroll callback
     */
    public void scrollCallback(long window, double xoffset, double yoffset) {
        scrollDelta = (float) yoffset;
    }
    public void resetScroll() { scrollDelta = 0.0f; }

    /**
     * Call once per frame BEFORE camera.update().
     * Resets per-frame values that should only fire once.
     */
    public void input() {
        // displVec is now computed in mouseCallback, not here.
        // Just reset scroll so it doesn't repeat across frames.
        
    }

    // =========================================================================
    // Getters
    // =========================================================================

    public Vector2f getDisplVec() { return displVec; }

    public boolean isLeftButtonPressed()  { return leftButtonPressed; }
    public boolean isRightButtonPressed() { return rightButtonPressed; }

    public float getScrollDelta() { return scrollDelta; }

    public double getX() { return currentPos.x; }
    public double getY() { return currentPos.y; }

    /** Call after consuming displacement (e.g. when ImGui wants the mouse) */
    public void clearDisplacement() {
        displVec.set(0, 0);
        scrollDelta = 0;
    }

    /** No longer needed — kept for compatibility */
    public void setInWindow(boolean inWindow) { /* no-op */ }
}