package com.climasim.visualization;

import java.nio.FloatBuffer;
import java.util.List;
import java.util.Random;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import static org.lwjgl.opengl.GL11.GL_BLEND;
import static org.lwjgl.opengl.GL11.GL_DEPTH_TEST;
import static org.lwjgl.opengl.GL11.GL_FLOAT;
import static org.lwjgl.opengl.GL11.GL_ONE_MINUS_SRC_ALPHA;
import static org.lwjgl.opengl.GL11.GL_POINTS;
import static org.lwjgl.opengl.GL11.GL_SRC_ALPHA;
import static org.lwjgl.opengl.GL11.glBlendFunc;
import static org.lwjgl.opengl.GL11.glDisable;
import static org.lwjgl.opengl.GL11.glDrawArrays;
import static org.lwjgl.opengl.GL11.glEnable;
import static org.lwjgl.opengl.GL15.GL_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15.GL_DYNAMIC_DRAW;
import static org.lwjgl.opengl.GL15.glBindBuffer;
import static org.lwjgl.opengl.GL15.glBufferData;
import static org.lwjgl.opengl.GL15.glBufferSubData;
import static org.lwjgl.opengl.GL15.glDeleteBuffers;
import static org.lwjgl.opengl.GL15.glGenBuffers;
import static org.lwjgl.opengl.GL20.glEnableVertexAttribArray;
import static org.lwjgl.opengl.GL20.glVertexAttribPointer;
import static org.lwjgl.opengl.GL30.glBindVertexArray;
import static org.lwjgl.opengl.GL30.glDeleteVertexArrays;
import static org.lwjgl.opengl.GL30.glGenVertexArrays;
import static org.lwjgl.system.MemoryUtil.memAllocFloat;
import static org.lwjgl.system.MemoryUtil.memFree;

import com.climasim.globe.PointShader;
import com.climasim.state.StateManager;

/**
 * INTEGRATED TEMPERATURE CLOUD RENDERER
 * Generates clouds FROM HeatMap data points
 * Creates smooth 3D temperature visualization
 */
public class TemperatureCloudRenderer {

    private final PointShader pointShader;
    private HeatMap heatMap;  // ✅ Reference to data source

    private static final int   POINTS_PER_DATA = 30;   // Points per data location
    private static final int   MAX_TOTAL_POINTS = 30000;  // Safety limit
    private static final float EARTH_RADIUS = 1.2f;
    private static final float CLOUD_HEIGHT_MIN = 0.03f;
    private static final float CLOUD_HEIGHT_MAX = 0.12f;
    private static final float SPREAD_RADIUS = 15.0f;  // How far clouds spread from data point

    private int cloudVao, cloudVbo;
    private int currentPointCount = 0;

    private float time = 0.0f;
    private boolean enabled = false;
    private float opacity = 0.8f;

    private final Random rng = new Random(77);

    // Pre-generated offsets for cloud particles
    private final float[] offsetLat;
    private final float[] offsetLon;
    private final float[] offsetHeight;
    private final float[] offsetPhase;
    private final float[] colorVariation;

    public TemperatureCloudRenderer(PointShader shader) {
        this.pointShader = shader;

        // Pre-generate particle offsets
        offsetLat = new float[POINTS_PER_DATA];
        offsetLon = new float[POINTS_PER_DATA];
        offsetHeight = new float[POINTS_PER_DATA];
        offsetPhase = new float[POINTS_PER_DATA];
        colorVariation = new float[POINTS_PER_DATA];
        
        Random offRng = new Random(42);
        for (int p = 0; p < POINTS_PER_DATA; p++) {
            // Gaussian-like distribution for natural cloud spread
            offsetLat[p] = (offRng.nextFloat() - 0.5f) * SPREAD_RADIUS;
            offsetLon[p] = (offRng.nextFloat() - 0.5f) * SPREAD_RADIUS;
            offsetHeight[p] = offRng.nextFloat() * (CLOUD_HEIGHT_MAX - CLOUD_HEIGHT_MIN) + CLOUD_HEIGHT_MIN;
            offsetPhase[p] = offRng.nextFloat() * (float) Math.PI * 2.0f;
            colorVariation[p] = 0.8f + offRng.nextFloat() * 0.4f;
        }

        buildVAO();
        System.out.println(" TemperatureCloudRenderer initialized (INTEGRATED MODE)");
        System.out.println("   Generates " + POINTS_PER_DATA + " particles per data point");
        StateManager.getInstance().addYearChangeListener(this::onYearChanged);
    }
    private void onYearChanged(int newYear) {
        updateForYear(newYear);
    }

    // ✅ SET REFERENCE TO HEATMAP
    public void setHeatMap(HeatMap heatMap) {
        this.heatMap = heatMap;
        System.out.println(" Cloud renderer linked to HeatMap data source");
    }

    private void buildVAO() {
        cloudVao = glGenVertexArrays();
        glBindVertexArray(cloudVao);
        
        cloudVbo = glGenBuffers();
        glBindBuffer(GL_ARRAY_BUFFER, cloudVbo);
        glBufferData(GL_ARRAY_BUFFER, (long) MAX_TOTAL_POINTS * 7 * Float.BYTES, GL_DYNAMIC_DRAW);

        glVertexAttribPointer(0, 3, GL_FLOAT, false, 7 * Float.BYTES, 0);
        glEnableVertexAttribArray(0);
        glVertexAttribPointer(1, 4, GL_FLOAT, false, 7 * Float.BYTES, 3 * Float.BYTES);
        glEnableVertexAttribArray(1);
        
        glBindVertexArray(0);
    }

    public void update(float dt) {
        if (!enabled) return;
        time += dt;
    }

    public void updateForYear(int year) {
        // Year data comes from HeatMap
    }

    public void render(Matrix4f viewMatrix, Matrix4f projectionMatrix, Matrix4f globeModelMatrix) {
        if (!enabled || heatMap == null) return;

        List<HeatMap.TemperatureDataPoint> dataPoints = heatMap.getDataPoints();
        if (dataPoints.isEmpty()) return;

        // Calculate total points needed
        int totalPoints = Math.min(dataPoints.size() * POINTS_PER_DATA, MAX_TOTAL_POINTS);
        currentPointCount = totalPoints;

        FloatBuffer buf = memAllocFloat(totalPoints * 7);

        // Generate cloud particles around each data point
        for (int d = 0; d < dataPoints.size(); d++) {
            HeatMap.TemperatureDataPoint dataPoint = dataPoints.get(d);
            
            // Get color for this temperature
            float[] baseColor = temperatureToColor(dataPoint.temperatureChange);
            
            // Pulsing animation
            float pulse = 0.85f + 0.15f * (float) Math.sin(time * 1.5f + d * 0.3f);

            // Generate cloud particles around this data point
            for (int p = 0; p < POINTS_PER_DATA; p++) {
                if (d * POINTS_PER_DATA + p >= totalPoints) break;
                
                // Spread particles around the data point
                float lat = Math.max(-89.9f, Math.min(89.9f, 
                    dataPoint.latitude + offsetLat[p]));
                float lon = dataPoint.longitude + offsetLon[p];
                
                // Vary height for 3D cloud effect
                float heightVariation = (float) Math.sin(time * 0.8f + offsetPhase[p]) * 0.02f;
                float radius = EARTH_RADIUS + offsetHeight[p] + heightVariation;
                
                Vector3f pos = latLonToSphere(lat, lon, radius);

                // Apply color variation and pulse
                float v = colorVariation[p];
                float r = Math.min(1.0f, baseColor[0] * v * pulse);
                float g = Math.min(1.0f, baseColor[1] * v * pulse);
                float b = Math.min(1.0f, baseColor[2] * v * pulse);
                float a = Math.min(1.0f, baseColor[3] * pulse * opacity);

                buf.put(pos.x).put(pos.y).put(pos.z)
                   .put(r).put(g).put(b).put(a);
            }
        }
        
        buf.flip();

        glBindVertexArray(cloudVao);
        glBindBuffer(GL_ARRAY_BUFFER, cloudVbo);
        glBufferSubData(GL_ARRAY_BUFFER, 0, buf);
        memFree(buf);

        boolean depthTestWasEnabled = org.lwjgl.opengl.GL11.glIsEnabled(GL_DEPTH_TEST);
        boolean blendWasEnabled = org.lwjgl.opengl.GL11.glIsEnabled(GL_BLEND);
        boolean depthMaskWasEnabled = org.lwjgl.opengl.GL11.glGetBoolean(org.lwjgl.opengl.GL11.GL_DEPTH_WRITEMASK);
        int previousProgram = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL20.GL_CURRENT_PROGRAM);
        int previousVao = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_VERTEX_ARRAY_BINDING);
        int blendSrc = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL11.GL_BLEND_SRC);
        int blendDst = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL11.GL_BLEND_DST);
        try {
            glEnable(GL_DEPTH_TEST);
            glEnable(GL_BLEND);
            org.lwjgl.opengl.GL11.glDepthMask(false);
            glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);

            pointShader.use();
            pointShader.setModel(globeModelMatrix);
            pointShader.setView(viewMatrix);
            pointShader.setProjection(projectionMatrix);
            pointShader.setPointSize(12.0f);  // Medium-large soft clouds
            pointShader.setGlowFactor(0.6f);
            glDrawArrays(GL_POINTS, 0, currentPointCount);
        } finally {
            org.lwjgl.opengl.GL20.glUseProgram(previousProgram);
            org.lwjgl.opengl.GL30.glBindVertexArray(previousVao);
            org.lwjgl.opengl.GL11.glDepthMask(depthMaskWasEnabled);
            glBlendFunc(blendSrc, blendDst);
            if (blendWasEnabled) glEnable(GL_BLEND); else glDisable(GL_BLEND);
            if (depthTestWasEnabled) glEnable(GL_DEPTH_TEST); else glDisable(GL_DEPTH_TEST);
        }
    }

    private static Vector3f latLonToSphere(float latDeg, float lonDeg, float radius) {
        return com.climasim.globe.GeoMath.latLonToPosition(latDeg, lonDeg, radius);
    }

    // ✅ SAME COLOR FUNCTION AS HEATMAP
    private static float[] temperatureToColor(float tc) {
        float r, g, b, a;
        
        if (tc < -0.3f) {
            r = 0.4f; g = 0.7f; b = 1.0f; a = 0.7f;
        } else if (tc < 0.0f) {
            float t = (tc + 0.3f) / 0.3f;
            r = 0.4f + t*0.6f; g = 0.7f + t*0.3f; b = 1.0f; a = 0.7f + t*0.1f;
        } else if (tc < 1.0f) {
            float t = tc;
            r = 1.0f; g = 1.0f; b = 1.0f - t*0.4f; a = 0.8f;
        } else if (tc < 2.0f) {
            float t = tc - 1.0f;
            r = 1.0f; g = 1.0f - t*0.4f; b = 0.6f - t*0.5f; a = 0.85f;
        } else {
            float t = Math.min(1.0f, (tc - 2.0f) / 1.5f);
            r = 1.0f; g = 0.6f - t*0.5f; b = 0.1f; a = 0.9f;
        }
        
        return new float[] { r, g, b, a };
    }

    public void setEnabled(boolean e) {
        enabled = e;
        System.out.println(" TemperatureCloudRenderer " + (e ? "enabled" : "disabled"));
    }
    
    public boolean isEnabled() { return enabled; }
    public void setOpacity(float o) { opacity = Math.max(0.1f, Math.min(1.0f, o)); }
    public float getOpacity() { return opacity; }

    public void cleanup() {
        glDeleteVertexArrays(cloudVao);
        glDeleteBuffers(cloudVbo);
        System.out.println("TemperatureCloudRenderer cleaned up");
    }
}
