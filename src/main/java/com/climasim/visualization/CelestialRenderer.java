package com.climasim.visualization;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import static org.lwjgl.opengl.GL11.GL_BLEND;
import static org.lwjgl.opengl.GL11.GL_CULL_FACE;
import static org.lwjgl.opengl.GL11.GL_DEPTH_TEST;
import static org.lwjgl.opengl.GL11.GL_FLOAT;
import static org.lwjgl.opengl.GL11.GL_LINE_LOOP;
import static org.lwjgl.opengl.GL11.GL_LINE_SMOOTH;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_2D;
import static org.lwjgl.opengl.GL11.GL_TRIANGLES;
import static org.lwjgl.opengl.GL11.GL_UNSIGNED_INT;
import static org.lwjgl.opengl.GL11.glBindTexture;
import static org.lwjgl.opengl.GL11.glBlendFunc;
import static org.lwjgl.opengl.GL11.glDeleteTextures;
import static org.lwjgl.opengl.GL11.glDisable;
import static org.lwjgl.opengl.GL11.glDrawArrays;
import static org.lwjgl.opengl.GL11.glDrawElements;
import static org.lwjgl.opengl.GL11.glEnable;
import static org.lwjgl.opengl.GL11.glLineWidth;
import static org.lwjgl.opengl.GL13.GL_TEXTURE0;
import static org.lwjgl.opengl.GL13.glActiveTexture;
import static org.lwjgl.opengl.GL15.GL_ARRAY_BUFFER;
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
import static org.lwjgl.system.MemoryUtil.memAllocFloat;
import static org.lwjgl.system.MemoryUtil.memAllocInt;
import static org.lwjgl.system.MemoryUtil.memFree;

import com.climasim.globe.SphereRenderer;
import com.climasim.globe.TextureLoader;
 

public class CelestialRenderer {
 
    private SphereRenderer sunSphere, earthSphere, moonSphere, planetSphere;
    private int shaderProgram;
    private int ringShaderProgram;
 
    // ── Billboard glow shader for the main-panel sun ──────────────────────────
    private int billboardShaderProgram;
    private int billboardVao, billboardVbo;
 
    private int earthTexture;
 
    private int sunTexture, moonTexture;
    private int mercuryTex, venusTex, marsTex, jupiterTex, saturnTex;
    private int saturnRingTex;
    private int venusAtmosphereTex;
 
    private int ringVao, ringVbo, ringEbo;
    private static final int SATURN_INDEX = 4;
 
    // Sun at origin, FAR from camera
    private Vector3f sunPosition = new Vector3f(0, 0, 0);
    private float sunRotation = 0;
 
    // Earth orbits Sun
    // Arbitrary starting phase (not tied to a real date/epoch) purely so Earth and the
    // planets below don't all launch lined up on the same ray from the Sun.
    private float earthOrbitAngle = 200f;
    private static final float DISTANCE_SCALE = 2.5f;  // uniform zoom — doesn't affect ratios
    // earthOrbitDistance's pre-scale base (45.0f) is the AU=1 anchor: every other
    // planet's distance below is that same 45.0f multiplied by its real semi-major
    // axis in AU, so relative spacing is now true-to-ratio.
    private float earthOrbitDistance = 45.0f * DISTANCE_SCALE;
 
    // Real orbital eccentricities — same order as planetDistances[]: Mercury, Venus, Mars, Jupiter, Saturn
    private static final float[] PLANET_ECCENTRICITIES = {0.2056f, 0.0068f, 0.0934f, 0.0484f, 0.0542f};
    private static final float EARTH_ECCENTRICITY = 0.0167f;

    /**
     * Solves Kepler's equation: M = E - e*sin(E), via Newton-Raphson.
     * The mean anomaly M grows linearly with time — this is what automatically
     * gives Kepler's 2nd Law (equal areas in equal time) "for free".
     */
    private float solveEccentricAnomaly(float meanAnomalyRad, float eccentricity) {
        float E = meanAnomalyRad;
        for (int i = 0; i < 6; i++) {
            float f  = E - eccentricity * (float) Math.sin(E) - meanAnomalyRad;
            float fp = 1.0f - eccentricity * (float) Math.cos(E);
            E -= f / fp;
        }
        return E;
    }

    /**
     * Computes a position on an elliptical orbit around the given center (the Sun).
     * The Sun sits at the ellipse's FOCUS, not its center — Kepler's 1st Law.
     */
    private Vector3f computeKeplerPosition(Vector3f center, float semiMajorAxis,
                                            float eccentricity, float meanAnomalyDeg) {
        float M = (float) Math.toRadians(meanAnomalyDeg);
        float E = solveEccentricAnomaly(M, eccentricity);

        float a = semiMajorAxis;
        float b = a * (float) Math.sqrt(1.0f - eccentricity * eccentricity);
        float c = a * eccentricity; // focus offset

        float x = a * (float) Math.cos(E) - c;
        float z = b * (float) Math.sin(E);

        return new Vector3f(center.x + x, center.y, center.z + z);
    }
    private int orbitLineShaderProgram;
    private int orbitLineVao, orbitLineVbo;
    private static final int ORBIT_LINE_SEGMENTS = 128;   // smooth circle at any zoom
    private float[] planetDistances = {
        17.4f  * DISTANCE_SCALE,   // Mercury: 0.387 AU × 45 = 17.4
        32.5f  * DISTANCE_SCALE,   // Venus:   0.723 AU × 45 = 32.5
        68.6f  * DISTANCE_SCALE,   // Mars:    1.524 AU × 45 = 68.6
        234.1f * DISTANCE_SCALE,   // Jupiter: 5.203 AU × 45 = 234.1
        429.2f * DISTANCE_SCALE    // Saturn:  9.537 AU × 45 = 429.2
    };
    private float earthOrbitSpeed = 15.0f;  // degrees per second
    private Vector3f earthPosition = new Vector3f(25, 0, 0);
    private float earthRotationToSun = 0;
 
    // Moon orbits Earth
    private Vector3f moonPosition = new Vector3f();
    private float moonOrbitAngle = 0;
    private float moonRotation = 0;
 
    // Planets
    // Arbitrary spread of starting angles (not a real epoch date) so Mercury/Venus/Mars/
    // Jupiter/Saturn don't all start collinear with Earth at angle 0.
    private float[] planetAngles = {15f, 260f, 95f, 310f, 140f};
    private float[] planetSelfRotation = new float[5];
 

    // Angular speed relative to Earth = 1 / (orbital period in years).
    // Real periods: Mercury 0.241y, Venus 0.615y, Mars 1.881y, Jupiter 11.86y, Saturn 29.46y.
    // Jupiter/Saturn were previously 0.3 / 0.2 — 3.6x and 5.9x too fast. Fixed below.
    private float[] planetSpeeds = {4.15f, 1.62f, 0.53f, 0.0843f, 0.0340f};
 

    private float[] planetSelfRotationSpeeds = {0.017f, 0.004f, 0.972f, 2.41f, 2.25f};
 

    private float[] planetSizes = {0.46f, 1.14f, 0.64f, 13.45f, 11.34f};
 
    private boolean enabled = false;
    private float time = 0;

    public CelestialRenderer() {
        loadTextures();
        createShader();
        createRingShader();
        createBillboardShader();   // NEW
        createRingGeometry();
        createBillboardGeometry(); // NEW
        createOrbitLineShader();
        createOrbitLineGeometry();

        sunSphere    = new SphereRenderer(64);
        earthSphere  = new SphereRenderer(128);
        moonSphere   = new SphereRenderer(48);
        planetSphere = new SphereRenderer(32);

        System.out.println("✅ CelestialRenderer initialized");
        System.out.println("   Sun at ORIGIN");
        System.out.println("   Earth orbits at " + earthOrbitDistance + " units");
    }


    private void createBillboardShader() {
        String vert =
            "#version 330 core\n" +
            "layout(location = 0) in vec2 aPos;\n" +       // unit quad [-1..1]
            "out vec2 vUV;\n" +
            "uniform vec3 sunWorldPos;\n" +
            "uniform vec3 camRight;\n" +
            "uniform vec3 camUp;\n" +
            "uniform float billboardRadius;\n" +            // world-space half-size
            "uniform mat4 view;\n" +
            "uniform mat4 projection;\n" +
            "void main() {\n" +
            "    vUV = aPos;\n" +
            "    vec3 worldPos = sunWorldPos\n" +
            "                   + camRight * aPos.x * billboardRadius\n" +
            "                   + camUp    * aPos.y * billboardRadius;\n" +
            "    gl_Position = projection * view * vec4(worldPos, 1.0);\n" +
            "}\n";

        // Fragment: bright yellow-white radial gradient, fades to transparent
        // Uses smoothstep to make a soft, wide halo.
        String frag =
            "#version 330 core\n" +
            "in  vec2 vUV;\n" +
            "out vec4 FragColor;\n" +
            "uniform vec3  glowColor;\n" +
            "uniform float glowIntensity;\n" +
            "void main() {\n" +
            "    float r = length(vUV);\n" +
            // Core: very bright inside 0.18, fades over 0.18-1.0
            "    float core  = 1.0 - smoothstep(0.0, 0.18, r);\n" +
            // Halo: broad soft glow from 0.0 to 1.0
            "    float halo  = 1.0 - smoothstep(0.0, 1.0, r);\n" +
            "    halo  = pow(halo, 2.5);\n" +
            // Combine: white-hot core, warm-yellow halo
            "    vec3  coreCol = vec3(1.0, 0.97, 0.88);\n" +
            "    vec3  haloCol = glowColor;\n" +
            "    vec3  color   = mix(haloCol, coreCol, core);\n" +
            "    float alpha   = clamp((halo + core * 2.0) * glowIntensity, 0.0, 1.0);\n" +
            "    if (alpha < 0.005) discard;\n" +
            "    FragColor = vec4(color, alpha);\n" +
            "}\n";

        int vs = glCreateShader(GL_VERTEX_SHADER);
        glShaderSource(vs, vert);
        glCompileShader(vs);

        int fs = glCreateShader(GL_FRAGMENT_SHADER);
        glShaderSource(fs, frag);
        glCompileShader(fs);

        billboardShaderProgram = glCreateProgram();
        glAttachShader(billboardShaderProgram, vs);
        glAttachShader(billboardShaderProgram, fs);
        glLinkProgram(billboardShaderProgram);

        glDeleteShader(vs);
        glDeleteShader(fs);
    }

    /** Two triangles forming a unit quad in [-1,1] x [-1,1]. */
    private void createBillboardGeometry() {
        float[] verts = {
            -1f, -1f,
             1f, -1f,
             1f,  1f,
            -1f,  1f
        };
        billboardVao = glGenVertexArrays();
        glBindVertexArray(billboardVao);

        billboardVbo = glGenBuffers();
        glBindBuffer(GL_ARRAY_BUFFER, billboardVbo);
        FloatBuffer fb = memAllocFloat(verts.length);
        fb.put(verts).flip();
        glBufferData(GL_ARRAY_BUFFER, fb, GL_STATIC_DRAW);
        memFree(fb);

        glVertexAttribPointer(0, 2, GL_FLOAT, false, 2 * Float.BYTES, 0);
        glEnableVertexAttribArray(0);

        glBindVertexArray(0);
    }

    private void renderSunCorona(Matrix4f viewMatrix, Matrix4f projectionMatrix) {
        glEnable(GL_BLEND);
        glBlendFunc(
            org.lwjgl.opengl.GL11.GL_SRC_ALPHA,
            org.lwjgl.opengl.GL11.GL_ONE);   // additive — pure glow, no dark fringe
        glDisable(GL_CULL_FACE);
        org.lwjgl.opengl.GL11.glDepthMask(false);  // glow shouldn't occlude or self-shadow
 
        float[] vm = viewMatrix.get(new float[16]);
        Vector3f camRight = new Vector3f(vm[0], vm[4], vm[8]);
        Vector3f camUp    = new Vector3f(vm[1], vm[5], vm[9]);
 
        // Sun sphere here is drawn at scale 8.0f; a 2.5x corona radius (20 units)
        // gives a convincing halo while staying well inside Mercury's real-ratio
        // distance (~43.5 units with DISTANCE_SCALE — see Bug 24 fix) so the
        // glow doesn't swallow the innermost planet.
        float billboardRadius = 8.0f * 2.5f;
 
        glUseProgram(billboardShaderProgram);
        glUniform3f(glGetUniformLocation(billboardShaderProgram, "sunWorldPos"),
            sunPosition.x, sunPosition.y, sunPosition.z);
        glUniform3f(glGetUniformLocation(billboardShaderProgram, "camRight"),
            camRight.x, camRight.y, camRight.z);
        glUniform3f(glGetUniformLocation(billboardShaderProgram, "camUp"),
            camUp.x, camUp.y, camUp.z);
        glUniform1f(glGetUniformLocation(billboardShaderProgram, "billboardRadius"),
            billboardRadius);
        glUniformMatrix4fv(glGetUniformLocation(billboardShaderProgram, "view"),
            false, vm);
        glUniformMatrix4fv(glGetUniformLocation(billboardShaderProgram, "projection"),
            false, projectionMatrix.get(new float[16]));
        glUniform3f(glGetUniformLocation(billboardShaderProgram, "glowColor"),
            1.0f, 0.82f, 0.38f);
        glUniform1f(glGetUniformLocation(billboardShaderProgram, "glowIntensity"),
            0.95f);
 
        glBindVertexArray(billboardVao);
        org.lwjgl.opengl.GL11.glDrawArrays(org.lwjgl.opengl.GL11.GL_TRIANGLE_FAN, 0, 4);
        glBindVertexArray(0);
 
        glUseProgram(0);
 
        org.lwjgl.opengl.GL11.glDepthMask(true);
        glDisable(GL_BLEND);
        glEnable(GL_CULL_FACE);
    }

    // =========================================================================
    // MAIN-PANEL SUN  — core sphere + billboard glow
    // =========================================================================


    public void renderMainPanelSun(Matrix4f viewMatrix, Matrix4f projectionMatrix,
                                   Vector3f sunPos) {

        // ── 1. Solid sphere (the bright disc) ─────────────────────────────────
        glEnable(GL_DEPTH_TEST);
        glEnable(GL_CULL_FACE);
        glUseProgram(shaderProgram);

        glUniformMatrix4fv(glGetUniformLocation(shaderProgram, "view"),
            false, viewMatrix.get(new float[16]));
        glUniformMatrix4fv(glGetUniformLocation(shaderProgram, "projection"),
            false, projectionMatrix.get(new float[16]));
        glUniform3f(glGetUniformLocation(shaderProgram, "lightPos"),
            sunPos.x, sunPos.y, sunPos.z);

        renderSphere(sunTexture, sunSphere, sunPos, 3.0f, sunRotation, 1.0f);

        glUseProgram(0);

        // ── 2. Billboard glow (additive, depth-write off) ─────────────────────
        glEnable(GL_BLEND);
        glBlendFunc(
            org.lwjgl.opengl.GL11.GL_SRC_ALPHA,
            org.lwjgl.opengl.GL11.GL_ONE);   // additive = pure glow, no dark fringe
        glDisable(GL_CULL_FACE);

        // Depth-write off: the billboard is purely luminous — it shouldn't occlude
        // anything behind it or write a depth shadow.
        org.lwjgl.opengl.GL11.glDepthMask(false);

        // Extract camera right/up from the view matrix rows
        // view[0..2] = right, view[4..6] = up  (row-major in JOML .get())
        float[] vm = viewMatrix.get(new float[16]);
        Vector3f camRight = new Vector3f(vm[0], vm[4], vm[8]);
        Vector3f camUp    = new Vector3f(vm[1], vm[5], vm[9]);

        // Billboard radius in world space.
        // We want the glow to always appear roughly the same screen size.
        // distance * tan(angle) = world radius.
        // TAN_2_5_DEG ≈ 0.0437  → at d=450 → radius ≈ 19.7 units.
        // That gives a nicely visible but not overwhelming corona.
        float dist           = sunPos.length();  // distance from world origin (camera is near origin)
        float billboardRadius = dist * 0.048f;   // ~2.75° half-angle

        glUseProgram(billboardShaderProgram);

        glUniform3f(glGetUniformLocation(billboardShaderProgram, "sunWorldPos"),
            sunPos.x, sunPos.y, sunPos.z);
        glUniform3f(glGetUniformLocation(billboardShaderProgram, "camRight"),
            camRight.x, camRight.y, camRight.z);
        glUniform3f(glGetUniformLocation(billboardShaderProgram, "camUp"),
            camUp.x, camUp.y, camUp.z);
        glUniform1f(glGetUniformLocation(billboardShaderProgram, "billboardRadius"),
            billboardRadius);
        glUniformMatrix4fv(glGetUniformLocation(billboardShaderProgram, "view"),
            false, vm);
        glUniformMatrix4fv(glGetUniformLocation(billboardShaderProgram, "projection"),
            false, projectionMatrix.get(new float[16]));

        // Warm yellow-white glow colour
        glUniform3f(glGetUniformLocation(billboardShaderProgram, "glowColor"),
            1.0f, 0.82f, 0.38f);
        glUniform1f(glGetUniformLocation(billboardShaderProgram, "glowIntensity"),
            0.92f);

        glBindVertexArray(billboardVao);
        // Draw the two triangles of the quad (4 verts, fan order: 0-1-2, 0-2-3)
        org.lwjgl.opengl.GL11.glDrawArrays(org.lwjgl.opengl.GL11.GL_TRIANGLE_FAN, 0, 4);
        glBindVertexArray(0);

        glUseProgram(0);

        // Restore state
        org.lwjgl.opengl.GL11.glDepthMask(true);
        glDisable(GL_BLEND);
        glEnable(GL_CULL_FACE);
    }
    private void createOrbitLineShader() {
        String vert = "#version 330 core\n" +
            "layout(location=0) in vec3 aPos;\n" +
            "uniform mat4 model, view, projection;\n" +
            "void main(){ gl_Position = projection * view * model * vec4(aPos,1.0); }\n";
        String frag = "#version 330 core\n" +
            "out vec4 FragColor;\n" +
            "uniform vec3 lineColor;\n" +
            "uniform float lineAlpha;\n" +
            "void main(){ FragColor = vec4(lineColor, lineAlpha); }\n";

        int vs = glCreateShader(GL_VERTEX_SHADER);
        glShaderSource(vs, vert); glCompileShader(vs);
        int fs = glCreateShader(GL_FRAGMENT_SHADER);
        glShaderSource(fs, frag); glCompileShader(fs);
        orbitLineShaderProgram = glCreateProgram();
        glAttachShader(orbitLineShaderProgram, vs);
        glAttachShader(orbitLineShaderProgram, fs);
        glLinkProgram(orbitLineShaderProgram);
        glDeleteShader(vs); glDeleteShader(fs);
    }

    private void createOrbitLineGeometry() {
        FloatBuffer verts = memAllocFloat(ORBIT_LINE_SEGMENTS * 3);
        for (int i = 0; i < ORBIT_LINE_SEGMENTS; i++) {
            float a = (float)(2.0 * Math.PI * i / ORBIT_LINE_SEGMENTS);
            verts.put((float)Math.cos(a)).put(0.0f).put((float)Math.sin(a));
        }
        verts.flip();
        orbitLineVao = glGenVertexArrays();
        glBindVertexArray(orbitLineVao);
        orbitLineVbo = glGenBuffers();
        glBindBuffer(GL_ARRAY_BUFFER, orbitLineVbo);
        glBufferData(GL_ARRAY_BUFFER, verts, GL_STATIC_DRAW);
        memFree(verts);
        glVertexAttribPointer(0, 3, GL_FLOAT, false, 3 * Float.BYTES, 0);
        glEnableVertexAttribArray(0);
        glBindVertexArray(0);
    }

    private void renderOrbitLines(Matrix4f viewMatrix, Matrix4f projectionMatrix) {
        glEnable(GL_BLEND);
        glBlendFunc(org.lwjgl.opengl.GL11.GL_SRC_ALPHA, org.lwjgl.opengl.GL11.GL_ONE_MINUS_SRC_ALPHA);
        glDisable(GL_CULL_FACE);
        glEnable(GL_LINE_SMOOTH);
        glLineWidth(1.25f);

        glUseProgram(orbitLineShaderProgram);
        glUniformMatrix4fv(glGetUniformLocation(orbitLineShaderProgram, "view"), false, viewMatrix.get(new float[16]));
        glUniformMatrix4fv(glGetUniformLocation(orbitLineShaderProgram, "projection"), false, projectionMatrix.get(new float[16]));
        glUniform3f(glGetUniformLocation(orbitLineShaderProgram, "lineColor"), 0.55f, 0.65f, 0.75f);
        glUniform1f(glGetUniformLocation(orbitLineShaderProgram, "lineAlpha"), 0.30f);

        glBindVertexArray(orbitLineVao);

        drawOrbitEllipse(earthOrbitDistance, EARTH_ECCENTRICITY);
        for (int i = 0; i < planetDistances.length; i++) {
            drawOrbitEllipse(planetDistances[i], PLANET_ECCENTRICITIES[i]);
        }

        glBindVertexArray(0);
        glUseProgram(0);
        glEnable(GL_CULL_FACE);
        glDisable(GL_BLEND);
    }

    /** Draws one orbit ring as a true ellipse (Sun at the focus). */
    private void drawOrbitEllipse(float semiMajorAxis, float eccentricity) {
        float a = semiMajorAxis;
        float b = a * (float) Math.sqrt(1.0f - eccentricity * eccentricity);
        float c = a * eccentricity;

        Matrix4f m = new Matrix4f()
            .translate(-c, 0.0f, 0.0f)
            .scale(a, 1.0f, b);
        glUniformMatrix4fv(glGetUniformLocation(orbitLineShaderProgram, "model"), false, m.get(new float[16]));
        glDrawArrays(GL_LINE_LOOP, 0, ORBIT_LINE_SEGMENTS);
    }

    // =========================================================================
    // update()  — FIX: removed the erroneous +180 from earthRotationToSun
    // =========================================================================

    public void update(float dt) {
        if (!enabled) return;
        time += dt;
 
        sunRotation += dt * 0.5f;  // slow, majestic sun rotation
 
        // Earth orbits Sun
        // Earth orbits Sun
        earthOrbitAngle += dt * earthOrbitSpeed;
        if (earthOrbitAngle > 360.0f) earthOrbitAngle -= 360.0f;

        // FIX: this used to compute the correct elliptical Kepler position above,
        // then immediately overwrite it with a plain circle below, discarding the
        // eccentricity entirely. Now we just keep the Kepler result.
        earthPosition.set(computeKeplerPosition(sunPosition, earthOrbitDistance,
                                                  EARTH_ECCENTRICITY, earthOrbitAngle));
 
        float toSunRad = (float) Math.atan2(-earthPosition.z, -earthPosition.x);
        earthRotationToSun = (float) Math.toDegrees(toSunRad) + 90.0f;
 
        updateMoonPosition(dt);
 
        for (int i = 0; i < 5; i++) {
            planetAngles[i] += dt * earthOrbitSpeed * planetSpeeds[i];
            if (planetAngles[i] > 360.0f) planetAngles[i] -= 360.0f;
            planetSelfRotation[i] += dt * planetSelfRotationSpeeds[i] * 0.3f;
        }
    }

    // =========================================================================
    // Everything below is UNCHANGED from the original
    // =========================================================================

    private void loadTextures() {
        sunTexture       = TextureLoader.loadTexture("textures/sun.jpg");
        moonTexture      = TextureLoader.loadTexture("textures/moon.jpg");
        mercuryTex       = TextureLoader.loadTexture("textures/mercury.jpg");
        venusTex         = TextureLoader.loadTexture("textures/venus.jpg");
        marsTex          = TextureLoader.loadTexture("textures/mars.jpg");
        jupiterTex       = TextureLoader.loadTexture("textures/jupiter.jpg");
        saturnTex        = TextureLoader.loadTexture("textures/saturn.jpg");
        saturnRingTex    = TextureLoader.loadTexture("textures/saturn_ring.png");
        earthTexture     = TextureLoader.loadTexture("textures/earth_day.jpg");
        venusAtmosphereTex = TextureLoader.loadTexture("textures/venus_atmosphere.jpg");
    }

    private void createShader() {
        String vertexCode =
            "#version 330 core\n" +
            "layout(location = 0) in vec3 aPos;\n" +
            "layout(location = 1) in vec3 aNormal;\n" +
            "layout(location = 2) in vec2 aTexCoord;\n" +
            "out vec2 TexCoord;\n" +
            "out vec3 Normal;\n" +
            "out vec3 FragPos;\n" +
            "uniform mat4 model;\n" +
            "uniform mat4 view;\n" +
            "uniform mat4 projection;\n" +
            "void main() {\n" +
            "    FragPos = vec3(model * vec4(aPos, 1.0));\n" +
            "    Normal = mat3(transpose(inverse(model))) * aNormal;\n" +
            "    TexCoord = aTexCoord;\n" +
            "    gl_Position = projection * view * vec4(FragPos, 1.0);\n" +
            "}\n";

        String fragmentCode =
            "#version 330 core\n" +
            "in vec2 TexCoord;\n" +
            "in vec3 Normal;\n" +
            "in vec3 FragPos;\n" +
            "out vec4 FragColor;\n" +
            "uniform sampler2D textureSampler;\n" +
            "uniform sampler2D atmosphereSampler;\n" +
            "uniform vec3 lightPos;\n" +
            "uniform float emissive;\n" +
            "void main() {\n" +
            "    vec4 texColor = texture(textureSampler, TexCoord);\n" +
            "    if (emissive > 0.5) {\n" +
            "        FragColor = texColor * 3.0;\n" +
            "    } else {\n" +
            "        vec3 norm = normalize(Normal);\n" +
            "        vec3 lightDir = normalize(lightPos - FragPos);\n" +
            "        float diff = max(dot(norm, lightDir), 0.0);\n" +
            "        vec3 ambient = vec3(0.3);\n" +
            "        vec3 result = (ambient + diff) * texColor.rgb;\n" +
            "        FragColor = vec4(result, 1.0);\n" +
            "    }\n" +
            "}\n";

        int vs = glCreateShader(GL_VERTEX_SHADER);
        glShaderSource(vs, vertexCode);
        glCompileShader(vs);

        int fs = glCreateShader(GL_FRAGMENT_SHADER);
        glShaderSource(fs, fragmentCode);
        glCompileShader(fs);

        shaderProgram = glCreateProgram();
        glAttachShader(shaderProgram, vs);
        glAttachShader(shaderProgram, fs);
        glLinkProgram(shaderProgram);

        glDeleteShader(vs);
        glDeleteShader(fs);
    }

    private void createRingShader() {
        String vertexCode =
            "#version 330 core\n" +
            "layout(location = 0) in vec3 aPos;\n" +
            "layout(location = 1) in vec2 aTexCoord;\n" +
            "out vec2 TexCoord;\n" +
            "uniform mat4 model;\n" +
            "uniform mat4 view;\n" +
            "uniform mat4 projection;\n" +
            "void main() {\n" +
            "    TexCoord = aTexCoord;\n" +
            "    gl_Position = projection * view * model * vec4(aPos, 1.0);\n" +
            "}\n";

        String fragmentCode =
            "#version 330 core\n" +
            "in vec2 TexCoord;\n" +
            "out vec4 FragColor;\n" +
            "uniform sampler2D textureSampler;\n" +
            "void main() {\n" +
            "    vec4 texColor = texture(textureSampler, TexCoord);\n" +
            "    if (texColor.a < 0.1) discard;\n" +
            "    FragColor = texColor;\n" +
            "}\n";

        int vs = glCreateShader(GL_VERTEX_SHADER);
        glShaderSource(vs, vertexCode);
        glCompileShader(vs);

        int fs = glCreateShader(GL_FRAGMENT_SHADER);
        glShaderSource(fs, fragmentCode);
        glCompileShader(fs);

        ringShaderProgram = glCreateProgram();
        glAttachShader(ringShaderProgram, vs);
        glAttachShader(ringShaderProgram, fs);
        glLinkProgram(ringShaderProgram);

        glDeleteShader(vs);
        glDeleteShader(fs);
    }

    private void createRingGeometry() {
        int segments = 64;
        float innerRadius = 1.2f;
        float outerRadius = 2.3f;

        FloatBuffer vertices = memAllocFloat((segments + 1) * 2 * 5);

        for (int i = 0; i <= segments; i++) {
            float angle = (float) (2.0 * Math.PI * i / segments);
            float cosA = (float) Math.cos(angle);
            float sinA = (float) Math.sin(angle);

            vertices.put(innerRadius * cosA).put(0.0f).put(innerRadius * sinA);
            vertices.put(0.0f).put((float) i / segments);

            vertices.put(outerRadius * cosA).put(0.0f).put(outerRadius * sinA);
            vertices.put(1.0f).put((float) i / segments);
        }
        vertices.flip();

        IntBuffer indices = memAllocInt(segments * 6);
        for (int i = 0; i < segments; i++) {
            int base = i * 2;
            indices.put(base).put(base + 1).put(base + 2);
            indices.put(base + 1).put(base + 3).put(base + 2);
        }
        indices.flip();

        ringVao = glGenVertexArrays();
        glBindVertexArray(ringVao);

        ringVbo = glGenBuffers();
        glBindBuffer(GL_ARRAY_BUFFER, ringVbo);
        glBufferData(GL_ARRAY_BUFFER, vertices, GL_STATIC_DRAW);
        memFree(vertices);

        ringEbo = glGenBuffers();
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, ringEbo);
        glBufferData(GL_ELEMENT_ARRAY_BUFFER, indices, GL_STATIC_DRAW);
        memFree(indices);

        glVertexAttribPointer(0, 3, GL_FLOAT, false, 5 * Float.BYTES, 0);
        glEnableVertexAttribArray(0);
        glVertexAttribPointer(1, 2, GL_FLOAT, false, 5 * Float.BYTES, 3 * Float.BYTES);
        glEnableVertexAttribArray(1);

        glBindVertexArray(0);
    }

    public void render(Matrix4f viewMatrix, Matrix4f projectionMatrix) {
        if (!enabled) return;
        renderOrbitLines(viewMatrix, projectionMatrix);

        glEnable(GL_DEPTH_TEST);
        glEnable(GL_CULL_FACE);

        glUseProgram(shaderProgram);

        glUniformMatrix4fv(glGetUniformLocation(shaderProgram, "view"),       false, viewMatrix.get(new float[16]));
        glUniformMatrix4fv(glGetUniformLocation(shaderProgram, "projection"), false, projectionMatrix.get(new float[16]));
        glUniform3f(glGetUniformLocation(shaderProgram, "lightPos"), sunPosition.x, sunPosition.y, sunPosition.z);

        renderSphere(sunTexture, sunSphere, sunPosition, 8.0f, sunRotation, 1.0f);

        renderSphere(moonTexture, moonSphere, moonPosition, 0.27f, moonRotation, 0.0f);


        int[] planetTextures = {mercuryTex, venusTex, marsTex, jupiterTex, saturnTex};
        for (int i = 0; i < 5; i++) {
            Vector3f pos = computeKeplerPosition(sunPosition, planetDistances[i],
                                                   PLANET_ECCENTRICITIES[i], planetAngles[i]);
            renderSphereWithTilt(planetTextures[i], planetSphere, pos, planetSizes[i],
                planetSelfRotation[i], PLANET_TILTS[i], 0.0f, viewMatrix, projectionMatrix);
            if (i == 1) {
                renderVenusAtmosphere(viewMatrix, projectionMatrix, pos, planetSizes[i], planetSelfRotation[i]);
            }
            if (i == SATURN_INDEX) {
                renderSaturnRings(viewMatrix, projectionMatrix, pos, planetSizes[i], planetAngles[i]);
            }
        }

        glUseProgram(0);

        // FIX: renderSunCorona() existed but was never called from here, so the Sun rendered
        // as a flat textured ball with no glow. This adds the additive halo on top.
        renderSunCorona(viewMatrix, projectionMatrix);
    }

    private void renderVenusAtmosphere(Matrix4f viewMatrix, Matrix4f projectionMatrix,
                                       Vector3f venusPos, float venusScale, float rotation) {
        glEnable(GL_BLEND);
        glBlendFunc(
            org.lwjgl.opengl.GL11.GL_SRC_ALPHA,
            org.lwjgl.opengl.GL11.GL_ONE_MINUS_SRC_ALPHA);
        glDisable(GL_CULL_FACE);

        float atmScale = venusScale * 1.08f;

        Matrix4f model = new Matrix4f()
            .translate(venusPos)
            .rotateY((float) Math.toRadians(rotation))
            .scale(atmScale);

        glUseProgram(shaderProgram);
        glUniformMatrix4fv(glGetUniformLocation(shaderProgram, "model"),      false, model.get(new float[16]));
        glUniformMatrix4fv(glGetUniformLocation(shaderProgram, "view"),       false, viewMatrix.get(new float[16]));
        glUniformMatrix4fv(glGetUniformLocation(shaderProgram, "projection"), false, projectionMatrix.get(new float[16]));
        glUniform1f(glGetUniformLocation(shaderProgram, "emissive"), 0.3f);

        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, venusAtmosphereTex);
        glUniform1i(glGetUniformLocation(shaderProgram, "textureSampler"), 0);

        planetSphere.render();

        glDisable(GL_BLEND);
        glEnable(GL_CULL_FACE);
    }

    // NOTE: Earth itself isn't rendered in this file, so EARTH_RENDER_RADIUS is an assumption
    // based on how planetSizes below is scaled relative to Earth (every value in that array is
    // (real planet radius / real Earth radius) * 1.2 — so Earth's own radius elsewhere is very
    // likely ~1.2 units). If your actual Earth mesh uses a different scale, change this constant
    // to match and moonDist below will follow automatically.
    private static final float EARTH_RENDER_RADIUS = 1.2f;

    // True Earth-Moon distance is ~60x Earth's radius. At that literal ratio the Moon would sit
    // at ~72 units from Earth — farther out than Mercury's own orbit around the Sun (43.5 units)
    // — because planet SIZES are exaggerated here for visibility while orbital DISTANCES are kept
    // true-to-AU-scale (see the DISTANCE_SCALE comment above). Those two conventions can't both be
    // literally true at once, so 12x is a compromise: clearly, obviously separated from Earth
    // (previously 2.5 units ≈ ~2x Earth's radius, i.e. nearly touching) without wandering into
    // interplanetary space. Raise this constant if you want the Moon to read as farther away.
    private float moonDist = EARTH_RENDER_RADIUS * 12.0f; // = 14.4 units

    // Real sidereal month (27.32 days) vs Earth year (365.25 days) → the Moon's angular speed
    // should be ~13.365x Earth's. earthOrbitSpeed = 15 deg/sec, so 15 * 13.365 ≈ 200.5 deg/sec.
    private float moonOrbitSpeed = 200.5f;

    private static final float MOON_ORBIT_INCLINATION_DEG = 5.145f; // real inclination to the ecliptic

    private void updateMoonPosition(float dt) {
        // FIX: was a flat +0.02f per call regardless of dt, so speed depended on framerate.
        moonOrbitAngle += dt * moonOrbitSpeed;
        if (moonOrbitAngle > 360) moonOrbitAngle -= 360;

        float angleRad = (float) Math.toRadians(moonOrbitAngle);
        float incRad   = (float) Math.toRadians(MOON_ORBIT_INCLINATION_DEG);

        // FIX: was an exaggerated double-frequency "bob" (sin(angle*2)) that looked like a wobble
        // rather than an orbit. This is a proper circular orbit tilted by the Moon's real
        // inclination — single frequency, physically motivated.
        moonPosition.set(
            earthPosition.x + moonDist * (float) Math.cos(angleRad),
            earthPosition.y + moonDist * (float) Math.sin(angleRad) * (float) Math.sin(incRad),
            earthPosition.z + moonDist * (float) Math.sin(angleRad) * (float) Math.cos(incRad)
        );

        moonRotation = moonOrbitAngle; // tidally locked — same face always toward Earth, this is correct
    }

        // Real axial tilts: Mercury=0.03, Venus=177(retrograde), Earth=23.5, Mars=25.2, Jupiter=3.1, Saturn=26.7
        private static final float[] PLANET_TILTS = {0.03f, 177.4f, 25.2f, 3.1f, 26.7f};

        private void renderSphere(int texture, SphereRenderer sphere, Vector3f position,
                                float scale, float rotation, float emissive) {
            Matrix4f model = new Matrix4f()
                .translate(position)
                .rotateY((float) Math.toRadians(rotation))
                .scale(scale);

        glUniformMatrix4fv(glGetUniformLocation(shaderProgram, "model"), false, model.get(new float[16]));
        glUniform1f(glGetUniformLocation(shaderProgram, "emissive"), emissive);

        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, texture);
        glUniform1i(glGetUniformLocation(shaderProgram, "textureSampler"), 0);

        sphere.render();
    }

    private void renderSphereWithTilt(int texture, SphereRenderer sphere, Vector3f position,
                                    float scale, float rotation, float tiltDeg,
                                    float emissive, Matrix4f viewMatrix, Matrix4f projectionMatrix) {
        Matrix4f model = new Matrix4f()
            .translate(position)
            .rotateZ((float) Math.toRadians(tiltDeg))   // axial tilt
            .rotateY((float) Math.toRadians(rotation))   // self rotation
            .scale(scale);

        glUniformMatrix4fv(glGetUniformLocation(shaderProgram, "model"), false, model.get(new float[16]));
        glUniform1f(glGetUniformLocation(shaderProgram, "emissive"), emissive);

        glActiveTexture(GL_TEXTURE0);
        glBindTexture(org.lwjgl.opengl.GL11.GL_TEXTURE_2D, texture);
        glUniform1i(glGetUniformLocation(shaderProgram, "textureSampler"), 0);

        sphere.render();
    }

    private void renderSaturnRings(Matrix4f viewMatrix, Matrix4f projectionMatrix,
                                   Vector3f position, float planetScale, float rotation) {
        glEnable(GL_BLEND);
        glBlendFunc(
            org.lwjgl.opengl.GL11.GL_SRC_ALPHA,
            org.lwjgl.opengl.GL11.GL_ONE_MINUS_SRC_ALPHA);
        glDisable(GL_CULL_FACE);

        Matrix4f model = new Matrix4f()
            .translate(position)
            .rotateY((float) Math.toRadians(rotation))
            .rotateX((float) Math.toRadians(26.7f))
            .scale(planetScale);

        glUseProgram(ringShaderProgram);

        glUniformMatrix4fv(glGetUniformLocation(ringShaderProgram, "model"),      false, model.get(new float[16]));
        glUniformMatrix4fv(glGetUniformLocation(ringShaderProgram, "view"),       false, viewMatrix.get(new float[16]));
        glUniformMatrix4fv(glGetUniformLocation(ringShaderProgram, "projection"), false, projectionMatrix.get(new float[16]));

        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, saturnRingTex);
        glUniform1i(glGetUniformLocation(ringShaderProgram, "textureSampler"), 0);

        glBindVertexArray(ringVao);
        glDrawElements(GL_TRIANGLES, 64 * 6, GL_UNSIGNED_INT, 0);
        glBindVertexArray(0);

        glUseProgram(0);
        glDisable(GL_BLEND);
        glEnable(GL_CULL_FACE);
    }

    // =========================================================================
    // Getters / setters — UNCHANGED
    // =========================================================================

    public Vector3f getEarthPosition()    { return new Vector3f(earthPosition); }
    public float    getEarthRotationToSun() { return earthRotationToSun; }
    public Vector3f getMoonPosition()     { return moonPosition; }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        System.out.println(" CelestialRenderer " + (enabled ? "enabled" : "disabled"));
    }

    public boolean isEnabled()   { return enabled; }
    public Vector3f getSunPosition() { return sunPosition; }

    public Vector3f getPlanetPosition(int index) {
        if (index < 0 || index >= 5) return new Vector3f(sunPosition);
        return computeKeplerPosition(sunPosition, planetDistances[index],
                                       PLANET_ECCENTRICITIES[index], planetAngles[index]);
    }

    public String getPlanetName(int index) {
        String[] names = {"Mercury", "Venus", "Mars", "Jupiter", "Saturn"};
        if (index < 0 || index >= names.length) return "Unknown";
        return names[index];
    }

    public float getPlanetSize(int index) {
        if (index < 0 || index >= 5) return 1.0f;
        return planetSizes[index];
    }

    public void cleanup() {
        sunSphere.cleanup();
        moonSphere.cleanup();
        planetSphere.cleanup();

        glDeleteProgram(shaderProgram);
        glDeleteProgram(ringShaderProgram);
        glDeleteProgram(billboardShaderProgram);  // NEW
        glDeleteProgram(orbitLineShaderProgram);
        glDeleteVertexArrays(orbitLineVao);
        glDeleteBuffers(orbitLineVbo);

        glDeleteVertexArrays(ringVao);
        glDeleteBuffers(ringVbo);
        glDeleteBuffers(ringEbo);

        glDeleteVertexArrays(billboardVao);       // NEW
        glDeleteBuffers(billboardVbo);             // NEW

        glDeleteTextures(sunTexture);
        glDeleteTextures(moonTexture);
        glDeleteTextures(mercuryTex);
        glDeleteTextures(venusTex);
        glDeleteTextures(marsTex);
        glDeleteTextures(jupiterTex);
        glDeleteTextures(saturnTex);
        glDeleteTextures(saturnRingTex);
        glDeleteTextures(venusAtmosphereTex);
    }
}
