package com.climasim.core;

import org.joml.Matrix4f;
import static org.lwjgl.opengl.GL11.GL_COLOR_BUFFER_BIT;
import static org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT;
import static org.lwjgl.opengl.GL11.GL_DEPTH_TEST;
import static org.lwjgl.opengl.GL11.GL_LESS;
import static org.lwjgl.opengl.GL11.glClear;
import static org.lwjgl.opengl.GL11.glClearColor;
import static org.lwjgl.opengl.GL11.glDepthFunc;
import static org.lwjgl.opengl.GL11.glDepthMask;
import static org.lwjgl.opengl.GL11.glEnable;

import com.climasim.globe.Globe;

/**
 * Handles all OpenGL rendering operations
 * 
 * FIXED VERSION - ensures depth buffer is always writable before globe render
 */
public class Renderer {

    public Renderer() {
        System.out.println("\ud83c\udfa8 Renderer initialized");
    }

    /**
     * Render the 3D globe
     */
    public void renderGlobe(Globe globe, Camera camera, float brightness) {
        renderGlobe(globe, camera, brightness, globe.getModelMatrix());
    }

    public void renderGlobe(Globe globe, Camera camera, float brightness, Matrix4f modelSnapshot) {
        // Enable depth testing for 3D rendering
        glEnable(GL_DEPTH_TEST);
        glDepthMask(true);   // ← CRITICAL: ensure depth buffer is writable
        glDepthFunc(GL_LESS);

        // Get view and projection matrices from camera
        Matrix4f viewMatrix = camera.getViewMatrix();
        Matrix4f projectionMatrix = camera.getProjectionMatrix();

        // Render the globe
        globe.render(viewMatrix, projectionMatrix, brightness, modelSnapshot);
    }

    /**
     * Clear the screen with background color
     */
    public void clear() {
        glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
    }

    /**
     * Set the background color
     */
    public void setBackgroundColor(float r, float g, float b, float a) {
        glClearColor(r, g, b, a);
    }

    /**
     * Cleanup renderer resources
     */
    public void cleanup() {
        System.out.println("\ud83e\uddf9 Renderer cleaned up");
    }
}
