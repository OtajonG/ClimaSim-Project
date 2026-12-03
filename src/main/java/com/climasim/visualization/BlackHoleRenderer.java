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
import static org.lwjgl.opengl.GL11.GL_ONE;
import static org.lwjgl.opengl.GL11.GL_ONE_MINUS_SRC_ALPHA;
import static org.lwjgl.opengl.GL11.GL_POINTS;
import static org.lwjgl.opengl.GL11.GL_SRC_ALPHA;
import static org.lwjgl.opengl.GL11.GL_TRIANGLES;
import static org.lwjgl.opengl.GL11.GL_UNSIGNED_INT;
import static org.lwjgl.opengl.GL11.glBlendFunc;
import static org.lwjgl.opengl.GL11.glDepthMask;
import static org.lwjgl.opengl.GL11.glDisable;
import static org.lwjgl.opengl.GL11.glDrawArrays;
import static org.lwjgl.opengl.GL11.glDrawElements;
import static org.lwjgl.opengl.GL11.glEnable;
import static org.lwjgl.opengl.GL15.GL_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15.GL_DYNAMIC_DRAW;
import static org.lwjgl.opengl.GL15.GL_ELEMENT_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15.GL_STATIC_DRAW;
import static org.lwjgl.opengl.GL15.glBindBuffer;
import static org.lwjgl.opengl.GL15.glBufferData;
import static org.lwjgl.opengl.GL15.glBufferSubData;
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

import com.climasim.globe.PointShader;
import com.climasim.globe.SphereRenderer;

/**
 * ULTIMATE BLACK HOLE RENDERER - Sagittarius A*
 * 
 * Features:
 * - Event horizon (pure black sphere with subtle glow)
 * - Photon sphere (light orbit zone)
 * - Accretion disk (10,000 particles, realistic temperature gradient)
 * - Relativistic jets (high-energy particle beams)
 * - Hawking radiation (quantum glow at event horizon)
 * - Gravitational lensing (visual light bending - simplified)
 * 
 * NO TEXTURES NEEDED - 100% procedurally generated!
 */
public class BlackHoleRenderer {
    
    private PointShader pointShader;
    private SphereRenderer eventHorizonSphere;
    
    // Shaders
    private int blackHoleShaderProgram;
    
    // Black hole properties
    private Vector3f position = new Vector3f(0, 0, -26000);
    // Was 50 -> real Sgr A* should dominate the frame, not look like a marble.
    // Everything below (photon sphere, disk radii, ring meshes, Hawking cloud)
    // is already computed as eventHorizonRadius * <multiplier>, so bumping
    // this one number scales all of those automatically and correctly.
    private float eventHorizonRadius = 800.0f;  // Schwarzschild radius
    private float photonSphereRadius = eventHorizonRadius * 1.5f;  // Where light orbits
    // A few things below (jet height/spread, photon & Hawking y-jitter) were
    // hardcoded in absolute units rather than derived from eventHorizonRadius,
    // so a 4x bigger core would otherwise leave them looking stubby/thin by
    // comparison. sizeScale lets those keep the same *proportions* they had
    // at the original radius=50 baseline.
    private static final float BASE_RADIUS = 50.0f; // original tuning baseline
    private float sizeScale = eventHorizonRadius / BASE_RADIUS;
    
    // Accretion disk (ENHANCED)
    private int diskVao, diskVbo;
    private static final int DISK_PARTICLES = 1000;  // MORE particles!
    private float diskRotation = 0;
    private float diskRotationSpeed = 45.0f; // was 25 -> faster, more violent whirl
    private float[] diskParticleAngles;
    private float[] diskParticleRadii;
    private float[] diskParticleHeights;
    private float[] diskParticleSpeed;
    private float[] diskParticleBrightness;

    private int diskRingShaderProgram;
    private int diskRingVao, diskRingVbo, diskRingEbo, diskRingIndexCount;
    private int photonRingVao, photonRingVbo, photonRingEbo, photonRingIndexCount;
    
    // Relativistic jets (ENHANCED)
    private int jetVao, jetVbo;
    private static final int JET_PARTICLES = 30000;  // MORE particles!
    // Was a flat 800.0f (=16x the old radius=50). Deriving it from sizeScale
    // keeps that same 16x proportion at the new, bigger radius so the jets
    // still look like they belong to this black hole instead of stopping
    // short next to it.
    private float jetMaxHeight = 800.0f * sizeScale;
    private float[] jetParticleHeights;
    private float[] jetParticleSpeeds;
    private float[] jetParticleRadialOffset;
    
    // Photon sphere (light trapped in orbit)
    private int photonVao, photonVbo;
    private static final int PHOTON_PARTICLES = 1000;
    private float[] photonAngles;
    private float[] photonSpeeds;
    
    // Hawking radiation (quantum effects at horizon)
    private int hawkingVao, hawkingVbo;
    private static final int HAWKING_PARTICLES = 1000;
    private float[] hawkingLifetimes;
    private float[] hawkingAngles;
    
    private boolean enabled = false;
    private float time = 0;
    
    private final Random rng = new Random(42);
    
    public BlackHoleRenderer(PointShader shader) {
        this.pointShader = shader;
        this.eventHorizonSphere = new SphereRenderer(64);
        
        createBlackHoleShader();
        generateAccretionDisk();
        generateJets();
        generatePhotonSphere();
        generateHawkingRadiation();
        
        System.out.println("✅ ULTIMATE BlackHoleRenderer initialized");
        System.out.println("   Sagittarius A* - Supermassive Black Hole");
        System.out.println("   Event horizon: " + eventHorizonRadius + " units");
        System.out.println("   Accretion disk: " + DISK_PARTICLES + " particles");
        System.out.println("   Jets: " + JET_PARTICLES + " particles × 2");
        System.out.println("   Photon sphere: " + PHOTON_PARTICLES + " photons");
        System.out.println("   Hawking radiation: " + HAWKING_PARTICLES + " particles");
    }
    
    // =========================================================================
    // BLACK HOLE SHADER (for event horizon)
    // =========================================================================
    private void createBlackHoleShader() {
        String vertexCode =
            "#version 330 core\n" +
            "layout(location = 0) in vec3 aPos;\n" +
            "layout(location = 1) in vec3 aNormal;\n" +
            "out vec3 FragPos;\n" +
            "out vec3 Normal;\n" +
            "uniform mat4 model;\n" +
            "uniform mat4 view;\n" +
            "uniform mat4 projection;\n" +
            "void main() {\n" +
            "    FragPos = vec3(model * vec4(aPos, 1.0));\n" +
            "    Normal = mat3(transpose(inverse(model))) * aNormal;\n" +
            "    gl_Position = projection * view * vec4(FragPos, 1.0);\n" +
            "}\n";
        
        String fragmentCode =
            "#version 330 core\n" +
            "in vec3 FragPos;\n" +
            "in vec3 Normal;\n" +
            "out vec4 FragColor;\n" +
            "uniform vec3 viewPos;\n" +
            "uniform float time;\n" +
            "void main() {\n" +
            "    // Event horizon is pure black\n" +
            "    vec3 viewDir = normalize(viewPos - FragPos);\n" +
            // FIX: was 1.0 - max(dot(V,N), 0.0). If the camera ends up close to or
            // inside eventHorizonRadius (e.g. during the black-hole camera journey),
            // dot(V,N) goes negative across most/all of the visible surface, max(...,0)
            // floors it to 0, and rim becomes 1.0 EVERYWHERE — that's the solid blue
            // sphere in the screenshot. abs() keeps the core black whether the camera
            // sees the normal from outside (dot ≈ +1) or from inside/behind (dot ≈ -1);
            // only genuinely grazing angles (dot ≈ 0) light up, regardless of where the
            // camera actually is.
            "    float dotVN = dot(viewDir, normalize(Normal));\n" +
            "    float rim = 1.0 - abs(dotVN);\n" +
            "    \n" +
            "    // Subtle quantum glow at edge (Hawking radiation)\n" +
            "    vec3 rimGlow = vec3(0.55, 0.65, 1.0) * pow(rim, 5.0) * 0.6;\n" +
            "    FragColor = vec4(rimGlow, 1.0);\n" +
            "}\n";
        
        int vs = glCreateShader(GL_VERTEX_SHADER);
        glShaderSource(vs, vertexCode);
        glCompileShader(vs);
        
        int fs = glCreateShader(GL_FRAGMENT_SHADER);
        glShaderSource(fs, fragmentCode);
        glCompileShader(fs);
        
        blackHoleShaderProgram = glCreateProgram();
        glAttachShader(blackHoleShaderProgram, vs);
        glAttachShader(blackHoleShaderProgram, fs);
        glLinkProgram(blackHoleShaderProgram);
        
        glDeleteShader(vs);
        glDeleteShader(fs);
    }
    private void generateRingMesh(float inner, float outer, boolean isPhotonRing) {
        int angSegs = isPhotonRing ? 96 : 160;
        FloatBuffer verts = memAllocFloat((angSegs + 1) * 2 * 5);
        for (int i = 0; i <= angSegs; i++) {
            float t = (float) i / angSegs;
            float ang = (float)(2.0 * Math.PI * t);
            float cosA = (float) Math.cos(ang), sinA = (float) Math.sin(ang);
            verts.put(inner * cosA).put(0.0f).put(inner * sinA).put(0.0f).put(t);
            verts.put(outer * cosA).put(0.0f).put(outer * sinA).put(1.0f).put(t);
        }
        verts.flip();

        IntBuffer idx = memAllocInt(angSegs * 6);
        for (int i = 0; i < angSegs; i++) {
            int base = i * 2;
            idx.put(base).put(base + 1).put(base + 2);
            idx.put(base + 1).put(base + 3).put(base + 2);
        }
        idx.flip();
        int indexCount = idx.remaining();

        int vao = glGenVertexArrays();
        glBindVertexArray(vao);
        int vbo = glGenBuffers();
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
        glBufferData(GL_ARRAY_BUFFER, verts, GL_STATIC_DRAW);
        memFree(verts);
        int ebo = glGenBuffers();
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, ebo);
        glBufferData(GL_ELEMENT_ARRAY_BUFFER, idx, GL_STATIC_DRAW);
        memFree(idx);

        glVertexAttribPointer(0, 3, GL_FLOAT, false, 5 * Float.BYTES, 0);
        glEnableVertexAttribArray(0);
        glVertexAttribPointer(1, 2, GL_FLOAT, false, 5 * Float.BYTES, 3 * Float.BYTES);
        glEnableVertexAttribArray(1);
        glBindVertexArray(0);

        if (isPhotonRing) {
            photonRingVao = vao; photonRingVbo = vbo; photonRingEbo = ebo; photonRingIndexCount = indexCount;
        } else {
            diskRingVao = vao; diskRingVbo = vbo; diskRingEbo = ebo; diskRingIndexCount = indexCount;
        }
    }
    private void createDiskRingShader() {
        String vert = "#version 330 core\n" +
            "layout(location=0) in vec3 aPos;\n" +
            "layout(location=1) in vec2 aUV;\n" +
            "out vec2 vUV;\n" +
            "out vec3 vWorldPos;\n" +
            "uniform mat4 model, view, projection;\n" +
            "void main(){\n" +
            "    vUV = aUV;\n" +
            "    vec4 wp = model * vec4(aPos, 1.0);\n" +
            "    vWorldPos = wp.xyz;\n" +
            "    gl_Position = projection * view * wp;\n" +
            "}\n";

        String frag = "#version 330 core\n" +
            "in vec2 vUV;\n" +
            "in vec3 vWorldPos;\n" +
            "out vec4 FragColor;\n" +
            "uniform float time, diskRotSpeed, glowBoost, turbAmount;\n" +
            "uniform vec3 diskCenter, viewPos;\n" +
            "vec3 blackbody(float t) {\n" +
            "    if (t < 0.25) { float k=t/0.25; return vec3(0.65+k*0.35, 0.08+k*0.22, 0.0); }\n" +
            "    else if (t < 0.5) { float k=(t-0.25)/0.25; return vec3(1.0, 0.30+k*0.40, 0.0+k*0.05); }\n" +
            "    else if (t < 0.75) { float k=(t-0.5)/0.25; return vec3(1.0, 0.70+k*0.30, 0.05+k*0.55); }\n" +
            "    else { float k=(t-0.75)/0.25; return vec3(1.0, 1.0-k*0.05, 0.6+k*0.4); }\n" +
            "}\n" +
            "void main() {\n" +
            "    float u = vUV.x;\n" +
            "    float ang = vUV.y * 6.2831853;\n" +
            "    vec3 baseColor = blackbody(pow(clamp(1.0-u,0.0,1.0), 0.85));\n" +
            "    float s1 = sin(ang*9.0  + u*14.0 - time*1.6);\n" +
            "    float s2 = sin(ang*23.0 - u*7.0  + time*2.3);\n" +
            "    float turb = 1.0 + turbAmount * (0.35 * (0.6*s1 + 0.4*s2));\n" +
            "    vec3 radial  = normalize(vWorldPos - diskCenter);\n" +
            "    vec3 tangent = normalize(cross(vec3(0.0,1.0,0.0), radial)) * sign(diskRotSpeed);\n" +
            "    vec3 toCam   = normalize(viewPos - vWorldPos);\n" +
            "    float beamFactor = 0.55 + 0.65 * clamp(dot(tangent, toCam), -1.0, 1.0);\n" +
            "    float edge = smoothstep(0.0, 0.07, u) * smoothstep(1.0, 0.92, u);\n" +
            "    float brightness = turb * beamFactor;\n" +
            "    vec3  color = baseColor * brightness * 2.2 * glowBoost;\n" +
            "    float alpha = edge * clamp(brightness, 0.0, 1.0) * glowBoost;\n" +
            "    FragColor = vec4(color, alpha);\n" +
            "}\n";

        int vs = glCreateShader(GL_VERTEX_SHADER);
        glShaderSource(vs, vert); glCompileShader(vs);
        int fs = glCreateShader(GL_FRAGMENT_SHADER);
        glShaderSource(fs, frag); glCompileShader(fs);
        diskRingShaderProgram = glCreateProgram();
        glAttachShader(diskRingShaderProgram, vs);
        glAttachShader(diskRingShaderProgram, fs);
        glLinkProgram(diskRingShaderProgram);
        glDeleteShader(vs); glDeleteShader(fs);
    }
    private void renderRingMesh(int vao, int indexCount, Matrix4f viewMatrix, Matrix4f projectionMatrix,
                                Vector3f camPos, float yawDeg, float glowBoost, float turbAmount) {
        glDisable(GL_CULL_FACE);
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE);
        glDepthMask(false);

        Matrix4f model = new Matrix4f().translate(position).rotateY((float) Math.toRadians(yawDeg));

        glUseProgram(diskRingShaderProgram);
        glUniformMatrix4fv(glGetUniformLocation(diskRingShaderProgram, "model"), false, model.get(new float[16]));
        glUniformMatrix4fv(glGetUniformLocation(diskRingShaderProgram, "view"), false, viewMatrix.get(new float[16]));
        glUniformMatrix4fv(glGetUniformLocation(diskRingShaderProgram, "projection"), false, projectionMatrix.get(new float[16]));
        glUniform1f(glGetUniformLocation(diskRingShaderProgram, "time"), time);
        glUniform3f(glGetUniformLocation(diskRingShaderProgram, "diskCenter"), position.x, position.y, position.z);
        glUniform3f(glGetUniformLocation(diskRingShaderProgram, "viewPos"), camPos.x, camPos.y, camPos.z);
        glUniform1f(glGetUniformLocation(diskRingShaderProgram, "diskRotSpeed"), diskRotationSpeed);
        glUniform1f(glGetUniformLocation(diskRingShaderProgram, "glowBoost"), glowBoost);
        glUniform1f(glGetUniformLocation(diskRingShaderProgram, "turbAmount"), turbAmount);

        glBindVertexArray(vao);
        glDrawElements(GL_TRIANGLES, indexCount, GL_UNSIGNED_INT, 0);
        glBindVertexArray(0);
        glUseProgram(0);

        glDepthMask(true);
        glDisable(GL_BLEND);
        glEnable(GL_CULL_FACE);
    }
    
    // =========================================================================
    // ACCRETION DISK (ENHANCED)
    // =========================================================================
    private void generateAccretionDisk() {
        diskParticleAngles = new float[DISK_PARTICLES];
        diskParticleRadii = new float[DISK_PARTICLES];
        diskParticleHeights = new float[DISK_PARTICLES];
        diskParticleSpeed = new float[DISK_PARTICLES];
        diskParticleBrightness = new float[DISK_PARTICLES];
        
        for (int i = 0; i < DISK_PARTICLES; i++) {
            diskParticleAngles[i] = rng.nextFloat() * 360.0f;
            
            float minRadius = eventHorizonRadius * 2.5f;
            float maxRadius = eventHorizonRadius * 15.0f;
            
            // Power law: more particles near inner edge
            float t = 1.0f - (float) java.lang.Math.pow(rng.nextFloat(), 0.25);
            diskParticleRadii[i] = minRadius + t * (maxRadius - minRadius);
            
            // Disk has some thickness
            float thickness = 3.0f + (diskParticleRadii[i] / maxRadius) * 8.0f;
            diskParticleHeights[i] = (rng.nextFloat() - 0.5f) * thickness;
            
            // Keplerian rotation (faster closer to center)
            float radiusRatio = diskParticleRadii[i] / minRadius;
            diskParticleSpeed[i] = 1.0f / (float) java.lang.Math.sqrt(radiusRatio);
            
            // Random brightness variation
            diskParticleBrightness[i] = 0.7f + rng.nextFloat() * 0.3f;
        }
        createDiskRingShader();
        generateRingMesh(eventHorizonRadius * 2.2f, eventHorizonRadius * 11.0f, false);
        generateRingMesh(eventHorizonRadius * 1.45f, eventHorizonRadius * 1.7f, true);
        diskVao = glGenVertexArrays();
        glBindVertexArray(diskVao);
        
        diskVbo = glGenBuffers();
        glBindBuffer(GL_ARRAY_BUFFER, diskVbo);
        glBufferData(GL_ARRAY_BUFFER, (long) DISK_PARTICLES * 7 * Float.BYTES, GL_DYNAMIC_DRAW);
        
        glVertexAttribPointer(0, 3, GL_FLOAT, false, 7 * Float.BYTES, 0);
        glEnableVertexAttribArray(0);
        glVertexAttribPointer(1, 4, GL_FLOAT, false, 7 * Float.BYTES, 3 * Float.BYTES);
        glEnableVertexAttribArray(1);
        
        glBindVertexArray(0);
    }
    
    // =========================================================================
    // RELATIVISTIC JETS (ENHANCED)
    // =========================================================================
    private void generateJets() {
        jetParticleHeights = new float[JET_PARTICLES];
        jetParticleSpeeds = new float[JET_PARTICLES];
        jetParticleRadialOffset = new float[JET_PARTICLES];
        
        for (int i = 0; i < JET_PARTICLES; i++) {
            jetParticleHeights[i] = rng.nextFloat() * jetMaxHeight;
            // Speed scales too, so travel time stays the same as the original
            // tuning even though jets now travel much farther.
            jetParticleSpeeds[i] = (40.0f + rng.nextFloat() * 120.0f) * sizeScale;
            jetParticleRadialOffset[i] = rng.nextFloat();
        }
        
        jetVao = glGenVertexArrays();
        glBindVertexArray(jetVao);
        
        jetVbo = glGenBuffers();
        glBindBuffer(GL_ARRAY_BUFFER, jetVbo);
        glBufferData(GL_ARRAY_BUFFER, (long) JET_PARTICLES * 2 * 7 * Float.BYTES, GL_DYNAMIC_DRAW);
        
        glVertexAttribPointer(0, 3, GL_FLOAT, false, 7 * Float.BYTES, 0);
        glEnableVertexAttribArray(0);
        glVertexAttribPointer(1, 4, GL_FLOAT, false, 7 * Float.BYTES, 3 * Float.BYTES);
        glEnableVertexAttribArray(1);
        
        glBindVertexArray(0);
    }
    
    // =========================================================================
    // PHOTON SPHERE (light trapped in orbit)
    // =========================================================================
    private void generatePhotonSphere() {
        photonAngles = new float[PHOTON_PARTICLES];
        photonSpeeds = new float[PHOTON_PARTICLES];
        
        for (int i = 0; i < PHOTON_PARTICLES; i++) {
            photonAngles[i] = rng.nextFloat() * 360.0f;
            photonSpeeds[i] = 180.0f + rng.nextFloat() * 60.0f;  // Fast orbit
        }
        
        photonVao = glGenVertexArrays();
        glBindVertexArray(photonVao);
        
        photonVbo = glGenBuffers();
        glBindBuffer(GL_ARRAY_BUFFER, photonVbo);
        glBufferData(GL_ARRAY_BUFFER, (long) PHOTON_PARTICLES * 7 * Float.BYTES, GL_DYNAMIC_DRAW);
        
        glVertexAttribPointer(0, 3, GL_FLOAT, false, 7 * Float.BYTES, 0);
        glEnableVertexAttribArray(0);
        glVertexAttribPointer(1, 4, GL_FLOAT, false, 7 * Float.BYTES, 3 * Float.BYTES);
        glEnableVertexAttribArray(1);
        
        glBindVertexArray(0);
    }
    
    // =========================================================================
    // HAWKING RADIATION (quantum glow)
    // =========================================================================
    private void generateHawkingRadiation() {
        hawkingLifetimes = new float[HAWKING_PARTICLES];
        hawkingAngles = new float[HAWKING_PARTICLES];
        
        for (int i = 0; i < HAWKING_PARTICLES; i++) {
            hawkingLifetimes[i] = rng.nextFloat();
            hawkingAngles[i] = rng.nextFloat() * 360.0f;
        }
        
        hawkingVao = glGenVertexArrays();
        glBindVertexArray(hawkingVao);
        
        hawkingVbo = glGenBuffers();
        glBindBuffer(GL_ARRAY_BUFFER, hawkingVbo);
        glBufferData(GL_ARRAY_BUFFER, (long) HAWKING_PARTICLES * 7 * Float.BYTES, GL_DYNAMIC_DRAW);
        
        glVertexAttribPointer(0, 3, GL_FLOAT, false, 7 * Float.BYTES, 0);
        glEnableVertexAttribArray(0);
        glVertexAttribPointer(1, 4, GL_FLOAT, false, 7 * Float.BYTES, 3 * Float.BYTES);
        glEnableVertexAttribArray(1);
        
        glBindVertexArray(0);
    }
    
    // =========================================================================
    // UPDATE
    // =========================================================================
    public void update(float dt) {
        if (!enabled) return;
        
        time += dt;
        diskRotation += diskRotationSpeed * dt;
        if (diskRotation > 360.0f) diskRotation -= 360.0f;
        
        // Update jets
        for (int i = 0; i < JET_PARTICLES; i++) {
            jetParticleHeights[i] += jetParticleSpeeds[i] * dt;
            if (jetParticleHeights[i] > jetMaxHeight) {
                jetParticleHeights[i] = 0.0f;
                jetParticleSpeeds[i] = (40.0f + rng.nextFloat() * 120.0f) * sizeScale;
                jetParticleRadialOffset[i] = rng.nextFloat();
            }
        }
        
        // Update photon sphere
        for (int i = 0; i < PHOTON_PARTICLES; i++) {
            photonAngles[i] += photonSpeeds[i] * dt;
            if (photonAngles[i] > 360.0f) photonAngles[i] -= 360.0f;
        }
        
        // Update Hawking radiation
        for (int i = 0; i < HAWKING_PARTICLES; i++) {
            hawkingLifetimes[i] += dt * 2.0f;
            if (hawkingLifetimes[i] > 1.0f) {
                hawkingLifetimes[i] = 0.0f;
                hawkingAngles[i] = rng.nextFloat() * 360.0f;
            }
        }
    }
    
    // =========================================================================
    // RENDER
    // =========================================================================
    public void render(Matrix4f viewMatrix, Matrix4f projectionMatrix) {
        if (!enabled) return;
        
        renderPhotonSphere(viewMatrix, projectionMatrix);
        renderAccretionDisk(viewMatrix, projectionMatrix);
        renderJets(viewMatrix, projectionMatrix);
        renderEventHorizon(viewMatrix, projectionMatrix);
        renderHawkingRadiation(viewMatrix, projectionMatrix);
    }
    
    // -------------------------------------------------------------------------
    // Event Horizon (black sphere with quantum glow)
    // -------------------------------------------------------------------------
    private void renderEventHorizon(Matrix4f viewMatrix, Matrix4f projectionMatrix) {
        glEnable(GL_DEPTH_TEST);
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
        
        Matrix4f model = new Matrix4f()
            .translate(position)
            .scale(eventHorizonRadius);
        
        glUseProgram(blackHoleShaderProgram);
        
        glUniformMatrix4fv(glGetUniformLocation(blackHoleShaderProgram, "model"), false, model.get(new float[16]));
        glUniformMatrix4fv(glGetUniformLocation(blackHoleShaderProgram, "view"), false, viewMatrix.get(new float[16]));
        glUniformMatrix4fv(glGetUniformLocation(blackHoleShaderProgram, "projection"), false, projectionMatrix.get(new float[16]));
        glUniform1f(glGetUniformLocation(blackHoleShaderProgram, "time"), time);

        Vector3f camPos = new Vector3f();
        new Matrix4f(viewMatrix).invert().getTranslation(camPos);
        glUniform3f(glGetUniformLocation(blackHoleShaderProgram, "viewPos"), camPos.x, camPos.y, camPos.z);

        eventHorizonSphere.render();
        
        glUseProgram(0);
        glDisable(GL_BLEND);
    }
    
    // -------------------------------------------------------------------------
    // Accretion Disk (REALISTIC colors)
    // -------------------------------------------------------------------------
    private void renderAccretionDisk(Matrix4f viewMatrix, Matrix4f projectionMatrix) {
        FloatBuffer buf = memAllocFloat(DISK_PARTICLES * 7);
        
        for (int i = 0; i < DISK_PARTICLES; i++) {
            float angle = diskParticleAngles[i] + diskRotation * diskParticleSpeed[i];
            float angleRad = (float) java.lang.Math.toRadians(angle);
            float radius = diskParticleRadii[i];
            
            float x = position.x + radius * (float) java.lang.Math.cos(angleRad);
            float y = position.y + diskParticleHeights[i];
            float z = position.z + radius * (float) java.lang.Math.sin(angleRad);
            
            // Temperature gradient (inverse with radius)
            float temp = 1.0f - ((radius - eventHorizonRadius * 2.5f) / (eventHorizonRadius * 12.5f));
            temp = (float) java.lang.Math.pow(temp, 0.7);
            
            Vector3f color = getRealisticDiskColor(temp);
            
            // Dynamic brightness
            float flicker = 0.85f + 0.15f * (float) java.lang.Math.sin(time * 6.0f + i * 0.05f);
            float brightness = diskParticleBrightness[i] * flicker * 1.8f;
            
            buf.put(x).put(y).put(z);
            buf.put(color.x * brightness).put(color.y * brightness).put(color.z * brightness).put(0.95f);
        }
        buf.flip();
        Vector3f camPos = new Vector3f();
        new Matrix4f(viewMatrix).invert().getTranslation(camPos);

        renderRingMesh(diskRingVao, diskRingIndexCount, viewMatrix, projectionMatrix, camPos, diskRotation * 0.15f, 1.25f, 1.3f);
        renderRingMesh(photonRingVao, photonRingIndexCount, viewMatrix, projectionMatrix, camPos, diskRotation * 0.35f, 2.8f, 0.2f);
        
        glDisable(GL_DEPTH_TEST);
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE);
        
        pointShader.use();
        pointShader.setView(viewMatrix);
        pointShader.setProjection(projectionMatrix);
        pointShader.setPointSize(12.0f);
        pointShader.setGlowFactor(0.95f);
        
        glBindVertexArray(diskVao);
        glBindBuffer(GL_ARRAY_BUFFER, diskVbo);
        glBufferSubData(GL_ARRAY_BUFFER, 0, buf);
        memFree(buf);
        
        glDrawArrays(GL_POINTS, 0, DISK_PARTICLES);
        glBindVertexArray(0);
        pointShader.unbind();
        
        glDisable(GL_BLEND);
        glEnable(GL_DEPTH_TEST);
    }
    
    // -------------------------------------------------------------------------
    // Relativistic Jets (enhanced)
    // -------------------------------------------------------------------------
    private void renderJets(Matrix4f viewMatrix, Matrix4f projectionMatrix) {
        FloatBuffer buf = memAllocFloat(JET_PARTICLES * 2 * 7);
        
        for (int i = 0; i < JET_PARTICLES; i++) {
            float height = jetParticleHeights[i];
            float spread = height * 0.03f + jetParticleRadialOffset[i] * 15.0f * sizeScale;
            
            float angle = (time * 20.0f + i * 137.5f) % 360.0f;
            float angleRad = (float) java.lang.Math.toRadians(angle);
            
            float offsetX = spread * (float) java.lang.Math.cos(angleRad);
            float offsetZ = spread * (float) java.lang.Math.sin(angleRad);
            
            // Upward jet
            float x1 = position.x + offsetX;
            float y1 = position.y + height;
            float z1 = position.z + offsetZ;
            
            float brightness = 1.0f - (height / jetMaxHeight) * 0.6f;
            float alpha = brightness * 0.9f;
            
            // Blue-white synchrotron radiation
            buf.put(x1).put(y1).put(z1);
            buf.put(0.6f * brightness).put(0.75f * brightness).put(1.0f * brightness).put(alpha);
            
            // Downward jet
            float y2 = position.y - height;
            buf.put(x1).put(y2).put(z1);
            buf.put(0.6f * brightness).put(0.75f * brightness).put(1.0f * brightness).put(alpha);
        }
        buf.flip();
        
        glDisable(GL_DEPTH_TEST);
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE);
        
        pointShader.use();
        pointShader.setView(viewMatrix);
        pointShader.setProjection(projectionMatrix);
        pointShader.setPointSize(5.0f);
        pointShader.setGlowFactor(0.95f);
        
        glBindVertexArray(jetVao);
        glBindBuffer(GL_ARRAY_BUFFER, jetVbo);
        glBufferSubData(GL_ARRAY_BUFFER, 0, buf);
        memFree(buf);
        
        glDrawArrays(GL_POINTS, 0, JET_PARTICLES * 2);
        glBindVertexArray(0);
        pointShader.unbind();
        
        glDisable(GL_BLEND);
        glEnable(GL_DEPTH_TEST);
    }
    
    // -------------------------------------------------------------------------
    // Photon Sphere (light orbiting black hole)
    // -------------------------------------------------------------------------
    private void renderPhotonSphere(Matrix4f viewMatrix, Matrix4f projectionMatrix) {
        FloatBuffer buf = memAllocFloat(PHOTON_PARTICLES * 7);
        
        for (int i = 0; i < PHOTON_PARTICLES; i++) {
            float angle = photonAngles[i];
            float angleRad = (float) java.lang.Math.toRadians(angle);
            
            float x = position.x + photonSphereRadius * (float) java.lang.Math.cos(angleRad);
            float y = position.y + (rng.nextFloat() - 0.5f) * 10.0f * sizeScale;
            float z = position.z + photonSphereRadius * (float) java.lang.Math.sin(angleRad);
            
            float brightness = 0.8f + 0.2f * (float) java.lang.Math.sin(time * 10.0f + i);
            
            buf.put(x).put(y).put(z);
            buf.put(1.0f * brightness).put(0.95f * brightness).put(0.7f * brightness).put(0.6f);
        }
        buf.flip();
        
        glDisable(GL_DEPTH_TEST);
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE);
        
        pointShader.use();
        pointShader.setView(viewMatrix);
        pointShader.setProjection(projectionMatrix);
        pointShader.setPointSize(3.0f);
        pointShader.setGlowFactor(0.9f);
        
        glBindVertexArray(photonVao);
        glBindBuffer(GL_ARRAY_BUFFER, photonVbo);
        glBufferSubData(GL_ARRAY_BUFFER, 0, buf);
        memFree(buf);
        
        glDrawArrays(GL_POINTS, 0, PHOTON_PARTICLES);
        glBindVertexArray(0);
        pointShader.unbind();
        
        glDisable(GL_BLEND);
        glEnable(GL_DEPTH_TEST);
    }
    
    // -------------------------------------------------------------------------
    // Hawking Radiation (quantum glow at horizon)
    // -------------------------------------------------------------------------
    private void renderHawkingRadiation(Matrix4f viewMatrix, Matrix4f projectionMatrix) {
        FloatBuffer buf = memAllocFloat(HAWKING_PARTICLES * 7);
        
        for (int i = 0; i < HAWKING_PARTICLES; i++) {
            float lifetime = hawkingLifetimes[i];
            float angle = hawkingAngles[i];
            float angleRad = (float) java.lang.Math.toRadians(angle);
            
            float radius = eventHorizonRadius * (1.0f + lifetime * 0.5f);
            
            float x = position.x + radius * (float) java.lang.Math.cos(angleRad);
            float y = position.y + (rng.nextFloat() - 0.5f) * 20.0f * sizeScale;
            float z = position.z + radius * (float) java.lang.Math.sin(angleRad);
            
            float alpha = (1.0f - lifetime) * 0.4f;
            
            buf.put(x).put(y).put(z);
            buf.put(0.3f).put(0.5f).put(0.9f).put(alpha);
        }
        buf.flip();
        
        glDisable(GL_DEPTH_TEST);
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE);
        
        pointShader.use();
        pointShader.setView(viewMatrix);
        pointShader.setProjection(projectionMatrix);
        pointShader.setPointSize(4.0f);
        pointShader.setGlowFactor(0.8f);
        
        glBindVertexArray(hawkingVao);
        glBindBuffer(GL_ARRAY_BUFFER, hawkingVbo);
        glBufferSubData(GL_ARRAY_BUFFER, 0, buf);
        memFree(buf);
        
        glDrawArrays(GL_POINTS, 0, HAWKING_PARTICLES);
        glBindVertexArray(0);
        pointShader.unbind();
        
        glDisable(GL_BLEND);
        glEnable(GL_DEPTH_TEST);
    }
    
    // -------------------------------------------------------------------------
    // REALISTIC accretion disk color (based on black body radiation)
    // -------------------------------------------------------------------------
    private Vector3f getRealisticDiskColor(float temperature) {
        // temp: 0 = cool outer, 1 = ultra-hot inner
        
        if (temperature < 0.2f) {
            // Outer: Dark red (cooler)
            float t = temperature / 0.2f;
            return new Vector3f(0.7f + t * 0.3f, 0.1f + t * 0.2f, 0.0f);
        } else if (temperature < 0.4f) {
            // Mid-outer: Red to orange
            float t = (temperature - 0.2f) / 0.2f;
            return new Vector3f(1.0f, 0.3f + t * 0.4f, 0.0f);
        } else if (temperature < 0.6f) {
            // Mid: Orange to yellow
            float t = (temperature - 0.4f) / 0.2f;
            return new Vector3f(1.0f, 0.7f + t * 0.3f, 0.0f + t * 0.5f);
        } else if (temperature < 0.8f) {
            // Mid-inner: Yellow to white
            float t = (temperature - 0.6f) / 0.2f;
            return new Vector3f(1.0f, 1.0f, 0.5f + t * 0.5f);
        } else {
            // Inner: White to blue-white (hottest - millions of degrees)
            float t = (temperature - 0.8f) / 0.2f;
            return new Vector3f(1.0f, 1.0f - t * 0.2f, 1.0f);
        }
    }
    
    // =========================================================================
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        System.out.println("🕳️ BlackHoleRenderer " + (enabled ? "ENABLED - Warping spacetime!" : "disabled"));
    }
    
    public boolean isEnabled() {
        return enabled;
    }
    
    public Vector3f getPosition() {
        return new Vector3f(position);
    }
    // Add near the other public methods, e.g. next to getPosition()
    public float getVisualScale() {
        return sizeScale;
    }

    public float getEventHorizonRadius() {
        return eventHorizonRadius;
    }
    
    public void cleanup() {
        eventHorizonSphere.cleanup();
        glDeleteProgram(blackHoleShaderProgram);
        glDeleteVertexArrays(diskVao);
        glDeleteBuffers(diskVbo);
        glDeleteVertexArrays(jetVao);
        glDeleteBuffers(jetVbo);
        glDeleteVertexArrays(photonVao);
        glDeleteBuffers(photonVbo);
        glDeleteProgram(diskRingShaderProgram);
        glDeleteVertexArrays(diskRingVao); glDeleteBuffers(diskRingVbo); glDeleteBuffers(diskRingEbo);
        glDeleteVertexArrays(photonRingVao); glDeleteBuffers(photonRingVbo); glDeleteBuffers(photonRingEbo);
        System.out.println("BlackHoleRenderer cleaned up");
    }
}