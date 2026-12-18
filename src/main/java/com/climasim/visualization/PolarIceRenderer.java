package com.climasim.visualization;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.Random;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import static org.lwjgl.opengl.GL11.GL_BLEND;
import static org.lwjgl.opengl.GL11.GL_CULL_FACE;
import static org.lwjgl.opengl.GL11.GL_DEPTH_TEST;
import static org.lwjgl.opengl.GL11.GL_FLOAT;
import static org.lwjgl.opengl.GL11.GL_LINEAR;
import static org.lwjgl.opengl.GL11.GL_ONE_MINUS_SRC_ALPHA;
import static org.lwjgl.opengl.GL11.GL_RGBA;
import static org.lwjgl.opengl.GL11.GL_SRC_ALPHA;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_2D;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_MAG_FILTER;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_MIN_FILTER;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_WRAP_S;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_WRAP_T;
import static org.lwjgl.opengl.GL11.GL_TRIANGLES;
import static org.lwjgl.opengl.GL11.GL_UNSIGNED_BYTE;
import static org.lwjgl.opengl.GL11.GL_UNSIGNED_INT;
import static org.lwjgl.opengl.GL11.glBindTexture;
import static org.lwjgl.opengl.GL11.glBlendFunc;
import static org.lwjgl.opengl.GL11.glDeleteTextures;
import static org.lwjgl.opengl.GL11.glDisable;
import static org.lwjgl.opengl.GL11.glDrawElements;
import static org.lwjgl.opengl.GL11.glEnable;
import static org.lwjgl.opengl.GL11.glGenTextures;
import static org.lwjgl.opengl.GL11.glTexImage2D;
import static org.lwjgl.opengl.GL11.glTexParameteri;
import static org.lwjgl.opengl.GL12.GL_CLAMP_TO_EDGE;
import static org.lwjgl.opengl.GL13.GL_TEXTURE0;
import static org.lwjgl.opengl.GL13.glActiveTexture;
import static org.lwjgl.opengl.GL15.GL_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15.GL_DYNAMIC_DRAW;
import static org.lwjgl.opengl.GL15.GL_ELEMENT_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15.GL_STATIC_DRAW;
import static org.lwjgl.opengl.GL15.glBindBuffer;
import static org.lwjgl.opengl.GL15.glBufferData;
import static org.lwjgl.opengl.GL15.glDeleteBuffers;
import static org.lwjgl.opengl.GL15.glGenBuffers;
import static org.lwjgl.opengl.GL20.GL_FRAGMENT_SHADER;
import static org.lwjgl.opengl.GL20.GL_VERTEX_SHADER;
import static org.lwjgl.opengl.GL20.glAttachShader;
import static org.lwjgl.opengl.GL20.glCompileShader;
import static org.lwjgl.opengl.GL20.glCreateProgram;
import static org.lwjgl.opengl.GL20.glCreateShader;
import static org.lwjgl.opengl.GL20.glDeleteProgram;
import static org.lwjgl.opengl.GL20.glDeleteShader;
import static org.lwjgl.opengl.GL20.glEnableVertexAttribArray;
import static org.lwjgl.opengl.GL20.glGetUniformLocation;
import static org.lwjgl.opengl.GL20.glLinkProgram;
import static org.lwjgl.opengl.GL20.glShaderSource;
import static org.lwjgl.opengl.GL20.glUniform1f;
import static org.lwjgl.opengl.GL20.glUniform1i;
import static org.lwjgl.opengl.GL20.glUniform3f;
import static org.lwjgl.opengl.GL20.glUniformMatrix4fv;
import static org.lwjgl.opengl.GL20.glUseProgram;
import static org.lwjgl.opengl.GL20.glVertexAttribPointer;
import static org.lwjgl.opengl.GL30.glBindVertexArray;
import static org.lwjgl.opengl.GL30.glDeleteVertexArrays;
import static org.lwjgl.opengl.GL30.glGenVertexArrays;
import static org.lwjgl.stb.STBImage.stbi_image_free;
import static org.lwjgl.stb.STBImage.stbi_load;
import static org.lwjgl.stb.STBImage.stbi_set_flip_vertically_on_load;
import static org.lwjgl.system.MemoryUtil.memAllocFloat;
import static org.lwjgl.system.MemoryUtil.memAllocInt;
import static org.lwjgl.system.MemoryUtil.memFree;

import com.climasim.data.models.PolarIceData;
import com.climasim.globe.PointShader;
import com.climasim.state.StateManager;

public class PolarIceRenderer {
    private final PointShader pointShader;
    private final PolarIceData iceData;
    private int iceCapShader;
    private int northCapVao, northCapVbo, northCapEbo;
    private int southCapVao, southCapVbo, southCapEbo;
    private int northIndexCount, southIndexCount;
    private static final int CAP_RINGS = 60;
    private static final int CAP_SEGMENTS = 90;
    private int currentNorthTexture = 0;
    private int currentSouthTexture = 0;
    private int lastLoadedYear = -1;
    private boolean northImageLoaded = false;
    private boolean southImageLoaded = false;
    private int displayYear = 1979;
    private float meltN = 0f;
    private float meltS = 0f;
    private float time = 0f;
    private boolean enabled = false;
    private boolean showNorth = true;
    private boolean showSouth = true;
    private static final float EARTH_RADIUS = com.climasim.globe.GeoMath.EARTH_RADIUS * 1.01f;
    private final Random rng = new Random(77);

    public PolarIceRenderer(PointShader shader, PolarIceData data) {
        this.pointShader = shader;
        this.iceData = data;
        createIceCapShader();
        System.out.println(" Building polar ice cap meshes...");
        buildCapMesh(true);
        buildCapMesh(false);
        System.out.println(" PolarIceRenderer initialized");
        StateManager.getInstance().addYearChangeListener(this::onYearChanged);
    }
    private void onYearChanged(int newYear) {
        // StateManager's listener fires on EVERY year change (playback, slider,
        // any setSelectedYear call) — not just while Polar Ice is visible.
        // setYear() does real file I/O (stbi_load) + GL texture uploads, so
        // running it unconditionally meant constant background texture churn
        // during ordinary timeline playback, on top of the OOM pressure already
        // found in texture loading elsewhere.
        if (!enabled) {
            this.displayYear = newYear;  // stay in sync for when it's re-enabled
            return;
        }
        setYear(newYear);
    }

    private void createIceCapShader() {
        String vs =
            "#version 330 core\n" +
            "layout(location=0) in vec3 aPos;\n" +
            "layout(location=1) in vec3 aNormal;\n" +
            "layout(location=2) in vec2 aUV;\n" +
            "out vec3 Normal, FragPos;\n" +
            "out vec2 UV;\n" +
            "uniform mat4 model, view, projection;\n" +
            "void main() {\n" +
            "    FragPos = vec3(model * vec4(aPos,1.0));\n" +
            "    Normal = mat3(transpose(inverse(model))) * aNormal;\n" +
            "    UV = aUV;\n" +
            "    gl_Position = projection * view * vec4(FragPos,1.0);\n" +
            "}\n";

        String fs =
            "#version 330 core\n" +
            "in vec3 Normal, FragPos;\n" +
            "in vec2 UV;\n" +
            "out vec4 FragColor;\n" +
            "uniform vec3 sunPos;\n" +
            "uniform float meltFraction;\n" +
            "uniform int hasImage;\n" +
            "uniform sampler2D satelliteImage;\n" +
            "void main() {\n" +
            "    vec3 lightDir = normalize(sunPos - FragPos);\n" +
            "    vec3 normal = normalize(Normal);\n" +
            "    if (!gl_FrontFacing) normal = -normal;\n" +
            "    float diff = max(abs(dot(normal, lightDir)), 0.3);\n" +
            "    \n" +
            "    vec3 iceColor;\n" +
            "    if (hasImage == 1) {\n" +
            "        // Polar stereographic projection UV mapping\n" +
            "        // Center of texture (0.5,0.5) maps to pole\n" +
            "        vec2 centeredUV = UV - vec2(0.5, 0.5);\n" +
            "        float dist = length(centeredUV);\n" +
            "        if (dist > 0.5) discard;\n" +
            "        \n" +
            "        // Sample texture directly\n" +
            "        iceColor = texture(satelliteImage, UV).rgb;\n" +
            "        // Boost brightness for ice\n" +
            "        iceColor = iceColor * 1.8;\n" +
            "    } else {\n" +
            "        iceColor = vec3(0.9, 0.95, 1.0);\n" +
            "    }\n" +
            "    \n" +
            "    FragColor = vec4(iceColor * diff, 0.95);\n" +
            "}\n";
            
        iceCapShader = buildShaderProgram(vs, fs);
    }

    private void loadSatelliteImages(int year) {
        if (year == lastLoadedYear) return;

        String northPath = iceData.getImagePath(year, 9, PolarIceData.NORTH);
        if (northPath != null) {
            if (currentNorthTexture != 0) glDeleteTextures(currentNorthTexture);
            currentNorthTexture = loadTexture(northPath);
            northImageLoaded = (currentNorthTexture != 0);
            if (northImageLoaded) System.out.println("    Loaded: " + new java.io.File(northPath).getName());
        } else {
            // No image for this year — clear stale state so the shader's
            // hasImage==0 fallback color renders instead of an outdated photo.
            if (currentNorthTexture != 0) { glDeleteTextures(currentNorthTexture); currentNorthTexture = 0; }
            northImageLoaded = false;
        }

        String southPath = iceData.getImagePath(year, 3, PolarIceData.SOUTH);
        if (southPath != null) {
            if (currentSouthTexture != 0) glDeleteTextures(currentSouthTexture);
            currentSouthTexture = loadTexture(southPath);
            southImageLoaded = (currentSouthTexture != 0);
            if (southImageLoaded) System.out.println("    Loaded: " + new java.io.File(southPath).getName());
        } else {
            if (currentSouthTexture != 0) { glDeleteTextures(currentSouthTexture); currentSouthTexture = 0; }
            southImageLoaded = false;
        }

        lastLoadedYear = year;
    }

    private int loadTexture(String path) {
        IntBuffer w = memAllocInt(1), h = memAllocInt(1), ch = memAllocInt(1);
        stbi_set_flip_vertically_on_load(false);
        java.nio.ByteBuffer data = stbi_load(path, w, h, ch, 4);
        
        if (data != null) {
            int tex = glGenTextures();
            glBindTexture(GL_TEXTURE_2D, tex);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
            glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, w.get(0), h.get(0), 0, GL_RGBA, GL_UNSIGNED_BYTE, data);
            stbi_image_free(data);
            memFree(w); memFree(h); memFree(ch);
            glBindTexture(GL_TEXTURE_2D, 0);
            return tex;
        }
        
        memFree(w); memFree(h); memFree(ch);
        return 0;
    }

    private void buildCapMesh(boolean isNorth) {
        int totalVerts = (CAP_RINGS + 1) * (CAP_SEGMENTS + 1);
        float[] verts = new float[totalVerts * 8];
        int[] indices = new int[CAP_RINGS * CAP_SEGMENTS * 6];
        int vi = 0, ii = 0;
        
        for (int r = 0; r <= CAP_RINGS; r++) {
            float t = (float) r / CAP_RINGS;
            float angle = t * (float) Math.toRadians(35.0);
            float sinAngle = (float) Math.sin(angle);
            float cosAngle = (float) Math.cos(angle);
            
            for (int s = 0; s <= CAP_SEGMENTS; s++) {
                float phi = (float)(2.0 * Math.PI * s / CAP_SEGMENTS);
                
                double latitude = isNorth
                    ? 90.0 - Math.toDegrees(angle)
                    : -90.0 + Math.toDegrees(angle);
                double longitude = Math.toDegrees(phi) - 180.0;
                Vector3f geoPosition = com.climasim.globe.GeoMath.latLonToPosition(
                    latitude, longitude, 1.0f);
                float x = geoPosition.x;
                float y = geoPosition.y;
                float z = geoPosition.z;
                
                // NSIDC charts are viewed from the corresponding pole. The
                // screen-right axis reverses between north and south views, so
                // project geographic east/west with a hemisphere-aware sign.
                float mapRadius = (float) (Math.tan(angle * 0.5)
                    / Math.tan(Math.toRadians(35.0) * 0.5));
                org.joml.Vector2f uv = geographicToTextureUv(isNorth, longitude, mapRadius);
                
                verts[vi++] = x * EARTH_RADIUS;
                verts[vi++] = y * EARTH_RADIUS;
                verts[vi++] = z * EARTH_RADIUS;
                verts[vi++] = x;
                verts[vi++] = y;
                verts[vi++] = z;
                verts[vi++] = uv.x;
                verts[vi++] = uv.y;
            }
        }
        
        System.out.println(" Built " + (isNorth ? "NORTH" : "SOUTH") + " cap mesh");
        System.out.println("   Center Y: " + String.format("%.3f", verts[1]));
        
        // Radial rows run pole-to-edge. North grows southward and uses the
        // standard U/V outward order; the south cap reverses radial orientation.
        for (int r = 0; r < CAP_RINGS; r++) {
            for (int s = 0; s < CAP_SEGMENTS; s++) {
                int base = r * (CAP_SEGMENTS + 1) + s;
                int nextRing = base + CAP_SEGMENTS + 1;
                int nextAngle = base + 1;
                int nextRingAngle = base + CAP_SEGMENTS + 2;
                if (isNorth) {
                    indices[ii++] = base;
                    indices[ii++] = nextRing;
                    indices[ii++] = nextAngle;
                    indices[ii++] = nextAngle;
                    indices[ii++] = nextRing;
                    indices[ii++] = nextRingAngle;
                } else {
                    indices[ii++] = base;
                    indices[ii++] = nextAngle;
                    indices[ii++] = nextRing;
                    indices[ii++] = nextAngle;
                    indices[ii++] = nextRingAngle;
                    indices[ii++] = nextRing;
                }
            }
        }
        
        int indexCount = ii;
        
        int vao = glGenVertexArrays();
        glBindVertexArray(vao);
        
        int vbo = glGenBuffers();
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
        FloatBuffer fb = memAllocFloat(verts.length);
        fb.put(verts).flip();
        glBufferData(GL_ARRAY_BUFFER, fb, GL_DYNAMIC_DRAW);
        memFree(fb);
        
        int ebo = glGenBuffers();
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, ebo);
        IntBuffer ib = memAllocInt(indices.length);
        ib.put(indices).flip();
        glBufferData(GL_ELEMENT_ARRAY_BUFFER, ib, GL_STATIC_DRAW);
        memFree(ib);
        
        glVertexAttribPointer(0, 3, GL_FLOAT, false, 8 * Float.BYTES, 0);
        glEnableVertexAttribArray(0);
        glVertexAttribPointer(1, 3, GL_FLOAT, false, 8 * Float.BYTES, 3 * Float.BYTES);
        glEnableVertexAttribArray(1);
        glVertexAttribPointer(2, 2, GL_FLOAT, false, 8 * Float.BYTES, 6 * Float.BYTES);
        glEnableVertexAttribArray(2);
        
        glBindVertexArray(0);
        
        if (isNorth) {
            northCapVao = vao;
            northCapVbo = vbo;
            northCapEbo = ebo;
            northIndexCount = indexCount;
        } else {
            southCapVao = vao;
            southCapVbo = vbo;
            southCapEbo = ebo;
            southIndexCount = indexCount;
        }
    }

    /**
     * Map longitude onto the NSIDC polar chart axes. STB leaves image row zero
     * at texture v=0, so these V signs also preserve the chart's top/bottom
     * orientation. The opposite U signs keep east and west aligned when viewed
     * from opposite sides of the globe.
     */
    static org.joml.Vector2f geographicToTextureUv(boolean isNorth, double longitudeDegrees,
                                                    float radialFraction) {
        float radius = Math.max(0.0f, Math.min(1.0f, radialFraction)) * 0.5f;
        double longitude = Math.toRadians(longitudeDegrees);
        float east = (float) Math.sin(longitude);
        float primeMeridian = (float) Math.cos(longitude);
        float u = 0.5f + (isNorth ? -radius * east : radius * east);
        float v = 0.5f + (isNorth ? radius * primeMeridian : -radius * primeMeridian);
        return new org.joml.Vector2f(u, v);
    }

    public void setYear(int year) {
        System.out.println("━━━ PolarIceRenderer.setYear(" + year + ") ━━━");
        this.displayYear = year;
        meltN = iceData.getMeltFraction(year, PolarIceData.NORTH);
        meltS = iceData.getMeltFraction(year, PolarIceData.SOUTH);
        if (year > 2025) {
            com.climasim.core.ClimatePrediction prediction =
                com.climasim.core.ClimateModel.getInstance().getCurrentPrediction();
            if (prediction != null && prediction.getArcticIceExtent() >= 0.0) {
                meltN = Math.max(0.0f, Math.min(1.0f,
                    1.0f - (float) prediction.getArcticIceExtent() / iceData.getBaselineNorth()));
                if (prediction.getForecast() != null) {
                    com.climasim.ml.ClimateForecastEngine.Estimate south = prediction.getForecast().estimate(
                        com.climasim.ml.ClimateForecastEngine.Indicator.POLAR_ICE_SOUTH);
                    if (south != null) {
                        meltS = Math.max(0.0f, Math.min(1.0f,
                            1.0f - (float) south.value() / iceData.getBaselineSouth()));
                    }
                }
            }
        }
        loadSatelliteImages(year);
        System.out.println("━━━ Year loaded successfully ━━━");
    }

    public void setVisiblePoles(boolean north, boolean south) {
        this.showNorth = north;
        this.showSouth = south;
        System.out.println("    setVisiblePoles: North=" + north + ", South=" + south);
    }

    public void setEnabled(boolean e) { 
        System.out.println(" PolarIceRenderer.setEnabled(" + e + ") - was " + this.enabled);
        this.enabled = e; 
    }
    
    public boolean isEnabled() { return enabled; }
    public boolean isShowingNorth() { return showNorth; }
    public boolean isShowingSouth() { return showSouth; }

    public void update(float dt) {
        if (!enabled) return;
        time += dt;
    }

    public void render(Matrix4f view, Matrix4f proj, Vector3f sunPos, Matrix4f globeModel) {
        if (!enabled) return;

        boolean depthTestWasEnabled = org.lwjgl.opengl.GL11.glIsEnabled(GL_DEPTH_TEST);
        boolean cullWasEnabled = org.lwjgl.opengl.GL11.glIsEnabled(GL_CULL_FACE);
        boolean blendWasEnabled = org.lwjgl.opengl.GL11.glIsEnabled(GL_BLEND);
        boolean depthMaskWasEnabled = org.lwjgl.opengl.GL11.glGetBoolean(org.lwjgl.opengl.GL11.GL_DEPTH_WRITEMASK);
        int previousProgram = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL20.GL_CURRENT_PROGRAM);
        int previousVao = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_VERTEX_ARRAY_BINDING);
        int previousActiveTexture = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL13.GL_ACTIVE_TEXTURE);
        glActiveTexture(GL_TEXTURE0);
        int previousTexture0Binding = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL11.GL_TEXTURE_BINDING_2D);
        glActiveTexture(previousActiveTexture);
        int blendSrcRgb = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_SRC_RGB);
        int blendDstRgb = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_DST_RGB);
        int blendSrcAlpha = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_SRC_ALPHA);
        int blendDstAlpha = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_DST_ALPHA);
        try {
            glEnable(GL_DEPTH_TEST);
            glEnable(GL_BLEND);
            glDisable(GL_CULL_FACE);
            org.lwjgl.opengl.GL11.glDepthMask(false);
            glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);

            if (showNorth) renderIceCap(true, view, proj, sunPos, meltN, globeModel);
            if (showSouth) renderIceCap(false, view, proj, sunPos, meltS, globeModel);
        } finally {
            org.lwjgl.opengl.GL11.glDepthMask(depthMaskWasEnabled);
            org.lwjgl.opengl.GL14.glBlendFuncSeparate(
                blendSrcRgb, blendDstRgb, blendSrcAlpha, blendDstAlpha);
            if (depthTestWasEnabled) glEnable(GL_DEPTH_TEST); else glDisable(GL_DEPTH_TEST);
            if (cullWasEnabled) glEnable(GL_CULL_FACE); else glDisable(GL_CULL_FACE);
            if (blendWasEnabled) glEnable(GL_BLEND); else glDisable(GL_BLEND);
            glActiveTexture(GL_TEXTURE0);
            glBindTexture(GL_TEXTURE_2D, previousTexture0Binding);
            glActiveTexture(previousActiveTexture);
            glBindVertexArray(previousVao);
            glUseProgram(previousProgram);
        }
    }

    private void renderIceCap(boolean isNorth, Matrix4f view, Matrix4f proj, Vector3f sunPos, float meltFraction, Matrix4f globeModel) {
        glUseProgram(iceCapShader);
        
        // Use globe's model matrix
        Matrix4f model = new Matrix4f(globeModel);
        
        int modelLoc = glGetUniformLocation(iceCapShader, "model");
        int viewLoc = glGetUniformLocation(iceCapShader, "view");
        int projLoc = glGetUniformLocation(iceCapShader, "projection");
        int sunPosLoc = glGetUniformLocation(iceCapShader, "sunPos");
        int meltLoc = glGetUniformLocation(iceCapShader, "meltFraction");
        int hasImageLoc = glGetUniformLocation(iceCapShader, "hasImage");
        int texLoc = glGetUniformLocation(iceCapShader, "satelliteImage");
        
        glUniformMatrix4fv(modelLoc, false, model.get(new float[16]));
        glUniformMatrix4fv(viewLoc, false, view.get(new float[16]));
        glUniformMatrix4fv(projLoc, false, proj.get(new float[16]));
        glUniform3f(sunPosLoc, sunPos.x, sunPos.y, sunPos.z);
        glUniform1f(meltLoc, meltFraction);
        
        int texture = isNorth ? currentNorthTexture : currentSouthTexture;
        boolean hasImage = isNorth ? northImageLoaded : southImageLoaded;
        
        if (hasImage && texture != 0) {
            glActiveTexture(GL_TEXTURE0);
            glBindTexture(GL_TEXTURE_2D, texture);
            glUniform1i(texLoc, 0);
            glUniform1i(hasImageLoc, 1);
        } else {
            glUniform1i(hasImageLoc, 0);
        }
        
        glBindVertexArray(isNorth ? northCapVao : southCapVao);
        glDrawElements(GL_TRIANGLES, isNorth ? northIndexCount : southIndexCount, GL_UNSIGNED_INT, 0);
        glBindVertexArray(0);
        
        if (hasImage && texture != 0) {
            glBindTexture(GL_TEXTURE_2D, 0);
        }
        
        glUseProgram(0);
    }

    private int buildShaderProgram(String vs, String fs) {
        int v = glCreateShader(GL_VERTEX_SHADER);
        glShaderSource(v, vs);
        glCompileShader(v);
        
        int f = glCreateShader(GL_FRAGMENT_SHADER);
        glShaderSource(f, fs);
        glCompileShader(f);
        
        int p = glCreateProgram();
        glAttachShader(p, v);
        glAttachShader(p, f);
        glLinkProgram(p);
        
        glDeleteShader(v);
        glDeleteShader(f);
        
        return p;
    }

    public void cleanup() {
        glDeleteProgram(iceCapShader);
        
        if (northCapVao != 0) glDeleteVertexArrays(northCapVao);
        if (northCapVbo != 0) glDeleteBuffers(northCapVbo);
        if (northCapEbo != 0) glDeleteBuffers(northCapEbo);
        
        if (southCapVao != 0) glDeleteVertexArrays(southCapVao);
        if (southCapVbo != 0) glDeleteBuffers(southCapVbo);
        if (southCapEbo != 0) glDeleteBuffers(southCapEbo);
        
        if (currentNorthTexture != 0) glDeleteTextures(currentNorthTexture);
        if (currentSouthTexture != 0) glDeleteTextures(currentSouthTexture);
        
        System.out.println("PolarIceRenderer cleaned up");
    }
}
