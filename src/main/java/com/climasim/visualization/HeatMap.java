package com.climasim.visualization;

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import static org.lwjgl.opengl.GL11.GL_BLEND;
import static org.lwjgl.opengl.GL11.GL_DEPTH_TEST;
import static org.lwjgl.opengl.GL11.GL_FLOAT;
import static org.lwjgl.opengl.GL11.GL_ONE;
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

import com.climasim.data.DataManager;
import com.climasim.data.models.GlobalHeatmapData;
import com.climasim.data.models.GlobalHeatmapData.RegionHeatPoint;
import com.climasim.globe.PointShader;
import com.climasim.state.StateManager;

/**
 * FIXED HEATMAP - Now uses PointShader properly
 */
public class HeatMap {
    
    private DataManager dataManager;
    private PointShader pointShader;  // ✅ ADD SHADER
    
    private int vao, vbo;
    private FloatBuffer particleBuffer;
    private int particleCount;
    private static final int MAX_PARTICLES = 1000;
    private int currentYear = 2024;
    
    private static final float MIN_TEMP_CHANGE = -0.5f;
    private static final float MAX_TEMP_CHANGE = 3.5f;
    
    private float particleSize = 20.0f;
    private boolean enabled = true;
    
    private List<TemperatureDataPoint> currentDataPoints = new ArrayList<>();
    
    public static class TemperatureDataPoint {
        public float latitude;
        public float longitude;
        public float temperatureChange;
        public String name;
        
        public TemperatureDataPoint(float lat, float lon, float temp, String name) {
            this.latitude = lat;
            this.longitude = lon;
            this.temperatureChange = temp;
            this.name = name;
        }
    }
    
    // ✅ CONSTRUCTOR NOW TAKES POINTSHADER
    public HeatMap(PointShader shader) {
        this.dataManager = DataManager.getInstance();
        this.pointShader = shader;
        setupParticleSystem();
        System.out.println(" HeatMap initialized (with PointShader)");
        StateManager.getInstance().addYearChangeListener(this::onYearChanged);
    }
    private void onYearChanged(int newYear) {
        updateForYear(newYear);
    }
    private void setupParticleSystem() {
        vao = glGenVertexArrays();
        glBindVertexArray(vao);
        
        vbo = glGenBuffers();
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
        
        particleBuffer = memAllocFloat(MAX_PARTICLES * 7);
        glBufferData(GL_ARRAY_BUFFER, (long) MAX_PARTICLES * 7 * Float.BYTES, GL_DYNAMIC_DRAW);
        
        glVertexAttribPointer(0, 3, GL_FLOAT, false, 7 * Float.BYTES, 0);
        glEnableVertexAttribArray(0);
        
        glVertexAttribPointer(1, 4, GL_FLOAT, false, 7 * Float.BYTES, 3 * Float.BYTES);
        glEnableVertexAttribArray(1);
        
        glBindVertexArray(0);
    }
    
    public void updateForYear(int year) {
        this.currentYear = year;
        GlobalHeatmapData heatmapData = dataManager.getHeatmapForYear(year);
        
        if (heatmapData == null) {
            particleCount = 0;
            currentDataPoints.clear();
            System.out.println(" No heatmap data for year " + year);
            return;
        }
        
        List<RegionHeatPoint> regions = heatmapData.getRegions();
        particleCount = Math.min(regions.size(), MAX_PARTICLES);
        
        if (particleCount == 0) {
            currentDataPoints.clear();
            return;
        }
        
        System.out.println(" HeatMap " + year + ": " + particleCount + " data points");
        
        currentDataPoints.clear();
        particleBuffer.clear();
        
        for (int i = 0; i < particleCount; i++) {
            RegionHeatPoint point = regions.get(i);
            
            currentDataPoints.add(new TemperatureDataPoint(
                (float) point.getLatitude(),
                (float) point.getLongitude(),
                (float) point.getTemperatureChange(),
                point.getName()
            ));
            
            // Position on Earth surface
            Vector3f position = latLonToSphere(
                point.getLatitude(), 
                point.getLongitude(), 
                1.22f  // Just above surface
            );
            
            Vector3f c = ClimateColorScale.temperatureToRGB((float) point.getTemperatureChange());
            float[] color = { c.x, c.y, c.z };
            
            // Debug first point
            if (i == 0) {
                System.out.println("  First point: " + point.getName());
                System.out.println("    Position: " + position);
                System.out.println("    Temp: " + point.getTemperatureChange() + "°C");
            }
            
            particleBuffer.put(position.x).put(position.y).put(position.z);
            particleBuffer.put(color[0]).put(color[1]).put(color[2]).put(1.0f); // RGBA
        }
        
        particleBuffer.flip();
        
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
        glBufferSubData(GL_ARRAY_BUFFER, 0, particleBuffer);
        glBindBuffer(GL_ARRAY_BUFFER, 0);
        
        System.out.println(" " + particleCount + " particles ready");
    }
    
    private Vector3f latLonToSphere(double latitude, double longitude, float radius) {
        return com.climasim.globe.GeoMath.latLonToPosition(latitude, longitude, radius);
    }
    
    
    
    public String getTemperatureColorHex(double tempChange) {
        Vector3f c = ClimateColorScale.temperatureToRGB((float)tempChange);
        float[] color = { c.x, c.y, c.z };
        int r = (int) (color[0] * 255);
        int g = (int) (color[1] * 255);
        int b = (int) (color[2] * 255);
        return String.format("#%02X%02X%02X", r, g, b);
    }
    
    // ✅ NEW RENDER METHOD - Takes view and projection separately
    // ✅ NEW SIGNATURE: Takes model matrix from globe
    public void render(Matrix4f viewMatrix, Matrix4f projectionMatrix, Matrix4f modelMatrix) {
        if (!enabled || particleCount == 0) return;
        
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
            glBlendFunc(GL_SRC_ALPHA, GL_ONE);

            pointShader.use();
            pointShader.setModel(modelMatrix);
            pointShader.setView(viewMatrix);
            pointShader.setProjection(projectionMatrix);
            pointShader.setPointSize(particleSize);
            pointShader.setGlowFactor(0.7f);

            glBindVertexArray(vao);
            glDrawArrays(GL_POINTS, 0, particleCount);
        } finally {
            org.lwjgl.opengl.GL30.glBindVertexArray(previousVao);
            org.lwjgl.opengl.GL20.glUseProgram(previousProgram);
            org.lwjgl.opengl.GL11.glDepthMask(depthMaskWasEnabled);
            glBlendFunc(blendSrc, blendDst);
            if (blendWasEnabled) glEnable(GL_BLEND); else glDisable(GL_BLEND);
            if (depthTestWasEnabled) glEnable(GL_DEPTH_TEST); else glDisable(GL_DEPTH_TEST);
        }
    }

    // Keep old signature for compatibility
    public void render(Matrix4f viewMatrix, Matrix4f projectionMatrix) {
        render(viewMatrix, projectionMatrix, new Matrix4f());  // Identity if no model given
    }
    
    public List<TemperatureDataPoint> getDataPoints() {
        return currentDataPoints;
    }
    
    public Vector3f getInterpolatedColor(double latitude, double longitude) {
        if (currentDataPoints.isEmpty()) {
            return new Vector3f(1.0f, 1.0f, 1.0f);
        }
        
        TemperatureDataPoint nearest = null;
        double minDistance = Double.MAX_VALUE;
        
        for (TemperatureDataPoint point : currentDataPoints) {
            double distance = calculateDistance(latitude, longitude, 
                                               point.latitude, point.longitude);
            if (distance < minDistance) {
                minDistance = distance;
                nearest = point;
            }
        }
        
        if (nearest != null) {
            Vector3f c = ClimateColorScale.temperatureToRGB(nearest.temperatureChange);
            return new Vector3f(c.x, c.y, c.z);
        }
        
        return new Vector3f(1.0f, 1.0f, 1.0f);
    }
    
    private double calculateDistance(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                   Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                   Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
    
    public void setEnabled(boolean enabled) { 
        this.enabled = enabled;
        System.out.println(" HeatMap " + (enabled ? "ENABLED" : "DISABLED"));
    }
    public boolean isEnabled() { return enabled; }
    public void setParticleSize(float size) { this.particleSize = size; }
    public float getParticleSize() { return particleSize; }
    public int getCurrentYear() { return currentYear; }
    public int getParticleCount() { return particleCount; }
    
    public void cleanup() {
        glDeleteVertexArrays(vao);
        glDeleteBuffers(vbo);
        memFree(particleBuffer);
        System.out.println("HeatMap cleaned up");
    }
}
