package com.climasim.visualization;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.ByteBuffer;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Random;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import static org.lwjgl.opengl.GL11.GL_BLEND;
import static org.lwjgl.opengl.GL11.GL_CCW;
import static org.lwjgl.opengl.GL11.GL_CULL_FACE;
import static org.lwjgl.opengl.GL11.GL_CULL_FACE_MODE;
import static org.lwjgl.opengl.GL11.GL_DEPTH_FUNC;
import static org.lwjgl.opengl.GL11.GL_DEPTH_WRITEMASK;
import static org.lwjgl.opengl.GL11.GL_DEPTH_TEST;
import static org.lwjgl.opengl.GL11.GL_FLOAT;
import static org.lwjgl.opengl.GL11.GL_FRONT_FACE;
import static org.lwjgl.opengl.GL11.GL_LESS;
import static org.lwjgl.opengl.GL11.GL_ONE;
import static org.lwjgl.opengl.GL11.GL_ONE_MINUS_SRC_ALPHA;
import static org.lwjgl.opengl.GL11.GL_POINTS;
import static org.lwjgl.opengl.GL11.GL_RGBA;
import static org.lwjgl.opengl.GL11.GL_RGBA8;
import static org.lwjgl.opengl.GL11.GL_SRC_ALPHA;
import static org.lwjgl.opengl.GL11.GL_SCISSOR_TEST;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_2D;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_BINDING_2D;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_MAG_FILTER;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_MIN_FILTER;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_WRAP_S;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_WRAP_T;
import static org.lwjgl.opengl.GL11.GL_TRIANGLE_STRIP;
import static org.lwjgl.opengl.GL11.GL_TRIANGLES;
import static org.lwjgl.opengl.GL11.GL_UNSIGNED_INT;
import static org.lwjgl.opengl.GL11.GL_UNSIGNED_BYTE;
import static org.lwjgl.opengl.GL11.glBlendFunc;
import static org.lwjgl.opengl.GL11.glBindTexture;
import static org.lwjgl.opengl.GL11.glCopyTexSubImage2D;
import static org.lwjgl.opengl.GL11.glCullFace;
import static org.lwjgl.opengl.GL11.glDepthFunc;
import static org.lwjgl.opengl.GL11.glDepthMask;
import static org.lwjgl.opengl.GL11.glDisable;
import static org.lwjgl.opengl.GL11.glDrawArrays;
import static org.lwjgl.opengl.GL11.glDrawElements;
import static org.lwjgl.opengl.GL11.glEnable;
import static org.lwjgl.opengl.GL11.glGetBoolean;
import static org.lwjgl.opengl.GL11.glGetInteger;
import static org.lwjgl.opengl.GL11.glGenTextures;
import static org.lwjgl.opengl.GL11.glIsEnabled;
import static org.lwjgl.opengl.GL11.glFrontFace;
import static org.lwjgl.opengl.GL11.glTexImage2D;
import static org.lwjgl.opengl.GL11.glTexParameteri;
import static org.lwjgl.opengl.GL15.GL_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15.GL_DYNAMIC_DRAW;
import static org.lwjgl.opengl.GL15.GL_ELEMENT_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15.GL_STATIC_DRAW;
import static org.lwjgl.opengl.GL15.glBindBuffer;
import static org.lwjgl.opengl.GL15.glBufferData;
import static org.lwjgl.opengl.GL15.glBufferSubData;
import static org.lwjgl.opengl.GL15.glDeleteBuffers;
import static org.lwjgl.opengl.GL15.glGenBuffers;
import static org.lwjgl.opengl.GL14.GL_BLEND_DST_ALPHA;
import static org.lwjgl.opengl.GL14.GL_BLEND_DST_RGB;
import static org.lwjgl.opengl.GL14.GL_BLEND_SRC_ALPHA;
import static org.lwjgl.opengl.GL14.GL_BLEND_SRC_RGB;
import static org.lwjgl.opengl.GL14.glBlendFuncSeparate;
import static org.lwjgl.opengl.GL20.GL_FRAGMENT_SHADER;
import static org.lwjgl.opengl.GL20.GL_COMPILE_STATUS;
import static org.lwjgl.opengl.GL20.GL_LINK_STATUS;
import static org.lwjgl.opengl.GL20.GL_CURRENT_PROGRAM;
import static org.lwjgl.opengl.GL20.GL_VERTEX_SHADER;
import static org.lwjgl.opengl.GL20.glAttachShader;
import static org.lwjgl.opengl.GL20.glCompileShader;
import static org.lwjgl.opengl.GL20.glCreateProgram;
import static org.lwjgl.opengl.GL20.glCreateShader;
import static org.lwjgl.opengl.GL20.glDeleteProgram;
import static org.lwjgl.opengl.GL20.glDeleteShader;
import static org.lwjgl.opengl.GL20.glEnableVertexAttribArray;
import static org.lwjgl.opengl.GL20.glGetProgramInfoLog;
import static org.lwjgl.opengl.GL20.glGetProgrami;
import static org.lwjgl.opengl.GL20.glGetShaderInfoLog;
import static org.lwjgl.opengl.GL20.glGetShaderi;
import static org.lwjgl.opengl.GL20.glGetUniformLocation;
import static org.lwjgl.opengl.GL20.glLinkProgram;
import static org.lwjgl.opengl.GL20.glShaderSource;
import static org.lwjgl.opengl.GL20.glUniform1f;
import static org.lwjgl.opengl.GL20.glUniform1i;
import static org.lwjgl.opengl.GL20.glUniform2f;
import static org.lwjgl.opengl.GL20.glUniform3f;
import static org.lwjgl.opengl.GL20.glUniformMatrix4fv;
import static org.lwjgl.opengl.GL20.glUseProgram;
import static org.lwjgl.opengl.GL20.glVertexAttribPointer;
import static org.lwjgl.opengl.GL30.glBindVertexArray;
import static org.lwjgl.opengl.GL30.glDeleteVertexArrays;
import static org.lwjgl.opengl.GL30.glGenVertexArrays;
import static org.lwjgl.opengl.GL30.GL_VERTEX_ARRAY_BINDING;
import static org.lwjgl.opengl.GL15.GL_ARRAY_BUFFER_BINDING;
import static org.lwjgl.opengl.GL11.GL_LINEAR;
import static org.lwjgl.opengl.GL11.glDeleteTextures;
import static org.lwjgl.opengl.GL13.GL_ACTIVE_TEXTURE;
import static org.lwjgl.opengl.GL13.GL_TEXTURE0;
import static org.lwjgl.opengl.GL13.glActiveTexture;
import static org.lwjgl.opengl.GL12.GL_CLAMP_TO_EDGE;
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
 * - Gravitational lensing (framebuffer-sampled light bending and procedural plasma)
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
    private int lensingShaderProgram;
    private int lensingVao, lensingVbo, lensingSceneTexture;
    private int lensingTextureWidth, lensingTextureHeight;
    private static final float DISK_TILT_RADIANS = (float) Math.toRadians(12.0);
    private static final float DISK_INNER_RADIUS_SCALE = 1.72f;
    private static final float DISK_OUTER_RADIUS_SCALE = 4.2f;
    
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
        createDiskRingShader();
        createLensingShader();
        createLensingQuad();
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
        blackHoleShaderProgram = createProgram("black_hole.vert", "black_hole.frag");
    }

    private void createDiskRingShader() {
        diskRingShaderProgram = createProgram("black_hole_disk.vert", "black_hole_disk.frag");
    }

    private void createLensingShader() {
        lensingShaderProgram = createProgram("black_hole_lensing.vert", "black_hole_lensing.frag");
    }

    private int createProgram(String vertexResource, String fragmentResource) {
        int vertex = compileShader(GL_VERTEX_SHADER, vertexResource);
        int fragment = compileShader(GL_FRAGMENT_SHADER, fragmentResource);
        int program = glCreateProgram();
        glAttachShader(program, vertex);
        glAttachShader(program, fragment);
        glLinkProgram(program);
        glDeleteShader(vertex);
        glDeleteShader(fragment);
        if (glGetProgrami(program, GL_LINK_STATUS) == 0) {
            String log = glGetProgramInfoLog(program);
            glDeleteProgram(program);
            throw new IllegalStateException("Black-hole shader link failed (" + vertexResource
                + ", " + fragmentResource + "): " + log);
        }
        return program;
    }

    private int compileShader(int shaderType, String resourceName) {
        int shader = glCreateShader(shaderType);
        glShaderSource(shader, readShaderResource(resourceName));
        glCompileShader(shader);
        if (glGetShaderi(shader, GL_COMPILE_STATUS) == 0) {
            String log = glGetShaderInfoLog(shader);
            glDeleteShader(shader);
            throw new IllegalStateException("Black-hole shader compile failed (" + resourceName + "): " + log);
        }
        return shader;
    }

    private String readShaderResource(String resourceName) {
        String path = "/shaders/" + resourceName;
        try (InputStream stream = BlackHoleRenderer.class.getResourceAsStream(path)) {
            if (stream == null) throw new IllegalStateException("Missing shader resource: " + path);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Unable to read shader resource: " + path, e);
        }
    }

    private void generateRingMesh(float inner, float outer) {
        int angularSegments = 192;
        float[] vertices = AccretionDiskGeometry.createVertices(
            inner, outer, angularSegments, DISK_TILT_RADIANS);
        int[] indices = AccretionDiskGeometry.createIndices(angularSegments);
        FloatBuffer verts = memAllocFloat(vertices.length);
        verts.put(vertices).flip();
        IntBuffer idx = memAllocInt(indices.length);
        idx.put(indices).flip();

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

        int stride = AccretionDiskGeometry.FLOATS_PER_VERTEX * Float.BYTES;
        glVertexAttribPointer(0, 3, GL_FLOAT, false, stride, 0);
        glEnableVertexAttribArray(0);
        glVertexAttribPointer(1, 3, GL_FLOAT, false, stride, 3L * Float.BYTES);
        glEnableVertexAttribArray(1);
        glVertexAttribPointer(2, 2, GL_FLOAT, false, stride, 6L * Float.BYTES);
        glEnableVertexAttribArray(2);
        glBindVertexArray(0);

        diskRingVao = vao;
        diskRingVbo = vbo;
        diskRingEbo = ebo;
        diskRingIndexCount = indices.length;
    }

    private void createLensingQuad() {
        float[] vertices = {-1.0f, -1.0f, 1.0f, -1.0f, -1.0f, 1.0f, 1.0f, 1.0f};
        FloatBuffer buffer = memAllocFloat(vertices.length);
        buffer.put(vertices).flip();
        lensingVao = glGenVertexArrays();
        glBindVertexArray(lensingVao);
        lensingVbo = glGenBuffers();
        glBindBuffer(GL_ARRAY_BUFFER, lensingVbo);
        glBufferData(GL_ARRAY_BUFFER, buffer, GL_STATIC_DRAW);
        memFree(buffer);
        glVertexAttribPointer(0, 2, GL_FLOAT, false, 2 * Float.BYTES, 0);
        glEnableVertexAttribArray(0);
        glBindVertexArray(0);

        int activeTexture = glGetInteger(GL_ACTIVE_TEXTURE);
        glActiveTexture(GL_TEXTURE0);
        int previousBinding = glGetInteger(GL_TEXTURE_BINDING_2D);
        lensingSceneTexture = glGenTextures();
        glBindTexture(GL_TEXTURE_2D, lensingSceneTexture);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, 1, 1, 0, GL_RGBA, GL_UNSIGNED_BYTE, (ByteBuffer) null);
        glBindTexture(GL_TEXTURE_2D, previousBinding);
        glActiveTexture(activeTexture);
    }

    private void renderRingMesh(int vao, int indexCount, Matrix4f viewMatrix, Matrix4f projectionMatrix,
                                Vector3f camPos, float yawDeg, float glowBoost, float turbAmount) {
        glEnable(GL_DEPTH_TEST);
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
    }

    private void renderLensing(Matrix4f viewMatrix, Matrix4f projectionMatrix) {
        Vector4f viewCenter = new Vector4f(position, 1.0f).mul(viewMatrix);
        if (!(viewCenter.z < -1.0e-4f)) return;
        Vector4f clipCenter = new Vector4f(viewCenter).mul(projectionMatrix);
        if (!(clipCenter.w > 1.0e-5f)) return;

        float centerX = clipCenter.x / clipCenter.w;
        float centerY = clipCenter.y / clipCenter.w;
        float shadowRadius = Math.abs(projectionMatrix.m11() * eventHorizonRadius / viewCenter.z);
        if (!Float.isFinite(centerX) || !Float.isFinite(centerY)
                || !Float.isFinite(shadowRadius) || shadowRadius <= 0.0f) return;
        shadowRadius = Math.min(shadowRadius, 0.45f);

        try (org.lwjgl.system.MemoryStack stack = org.lwjgl.system.MemoryStack.stackPush()) {
            IntBuffer viewport = stack.mallocInt(4);
            org.lwjgl.opengl.GL11.glGetIntegerv(org.lwjgl.opengl.GL11.GL_VIEWPORT, viewport);
            int x = viewport.get(0);
            int y = viewport.get(1);
            int width = Math.max(viewport.get(2), 1);
            int height = Math.max(viewport.get(3), 1);
            float aspect = (float) width / height;

            int activeTexture = glGetInteger(GL_ACTIVE_TEXTURE);
            glActiveTexture(GL_TEXTURE0);
            int previousTexture = glGetInteger(GL_TEXTURE_BINDING_2D);
            try {
                glBindTexture(GL_TEXTURE_2D, lensingSceneTexture);
                if (width != lensingTextureWidth || height != lensingTextureHeight) {
                    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, width, height, 0,
                        GL_RGBA, GL_UNSIGNED_BYTE, (ByteBuffer) null);
                    lensingTextureWidth = width;
                    lensingTextureHeight = height;
                }
                glCopyTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, x, y, width, height);

                glDisable(GL_DEPTH_TEST);
                glDisable(GL_CULL_FACE);
                glDisable(GL_SCISSOR_TEST);
                glDisable(GL_BLEND);
                glDepthMask(false);
                glUseProgram(lensingShaderProgram);
                glUniform2f(glGetUniformLocation(lensingShaderProgram, "centerNdc"), centerX, centerY);
                glUniform1f(glGetUniformLocation(lensingShaderProgram, "shadowRadius"), shadowRadius);
                glUniform1f(glGetUniformLocation(lensingShaderProgram, "viewportAspect"), aspect);
                glUniform1f(glGetUniformLocation(lensingShaderProgram, "diskInnerScale"), DISK_INNER_RADIUS_SCALE);
                glUniform1f(glGetUniformLocation(lensingShaderProgram, "time"), time);
                glUniform1i(glGetUniformLocation(lensingShaderProgram, "sceneColor"), 0);
                glBindVertexArray(lensingVao);
                glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
                glBindVertexArray(0);
                glUseProgram(0);
            } finally {
                glBindTexture(GL_TEXTURE_2D, previousTexture);
                glActiveTexture(activeTexture);
            }
        }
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
            
            float minRadius = eventHorizonRadius * DISK_INNER_RADIUS_SCALE;
            float maxRadius = eventHorizonRadius * DISK_OUTER_RADIUS_SCALE;
            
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
        generateRingMesh(eventHorizonRadius * DISK_INNER_RADIUS_SCALE,
                         eventHorizonRadius * DISK_OUTER_RADIUS_SCALE);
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

        GlStateSnapshot state = GlStateSnapshot.capture();
        try {
            glEnable(GL_DEPTH_TEST);
            glDepthFunc(GL_LESS);
            glDepthMask(true);
            renderPhotonSphere(viewMatrix, projectionMatrix);
            renderJets(viewMatrix, projectionMatrix);
            renderLensing(viewMatrix, projectionMatrix);
            renderEventHorizon(viewMatrix, projectionMatrix);
            // Draw the translucent disk after the horizon depth pass: near-side
            // plasma passes in front, while far-side plasma fails against the shadow.
            renderAccretionDisk(viewMatrix, projectionMatrix);
            renderHawkingRadiation(viewMatrix, projectionMatrix);
        } finally {
            state.restore();
        }
    }
    
    // -------------------------------------------------------------------------
    // Event Horizon (black sphere with quantum glow)
    // -------------------------------------------------------------------------
    private void renderEventHorizon(Matrix4f viewMatrix, Matrix4f projectionMatrix) {
        glEnable(GL_DEPTH_TEST);
        glDepthMask(true);
        glDisable(GL_CULL_FACE); // The journey camera can pass inside the horizon.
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
            float temp = 1.0f - (radius - eventHorizonRadius * DISK_INNER_RADIUS_SCALE)
                / (eventHorizonRadius * (DISK_OUTER_RADIUS_SCALE - DISK_INNER_RADIUS_SCALE));
            temp = (float) java.lang.Math.pow(Math.max(0.0f, Math.min(1.0f, temp)), 0.68);
            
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

        renderRingMesh(diskRingVao, diskRingIndexCount, viewMatrix, projectionMatrix,
            camPos, diskRotation * 0.15f, 1.8f, 1.0f);
        
        glEnable(GL_DEPTH_TEST);
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE);
        glDepthMask(false);
        
        configureWorldPointShader(viewMatrix, projectionMatrix, 12.0f, 0.95f);
        
        glBindVertexArray(diskVao);
        glBindBuffer(GL_ARRAY_BUFFER, diskVbo);
        glBufferSubData(GL_ARRAY_BUFFER, 0, buf);
        memFree(buf);
        
        glDrawArrays(GL_POINTS, 0, DISK_PARTICLES);
        glBindVertexArray(0);
        pointShader.unbind();
        
        glDisable(GL_BLEND);
        glDepthMask(true);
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
        
        configureWorldPointShader(viewMatrix, projectionMatrix, 5.0f, 0.95f);
        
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
        
        configureWorldPointShader(viewMatrix, projectionMatrix, 3.0f, 0.9f);
        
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
        
        configureWorldPointShader(viewMatrix, projectionMatrix, 4.0f, 0.8f);
        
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
    private void configureWorldPointShader(Matrix4f viewMatrix, Matrix4f projectionMatrix,
                                           float pointSize, float glowFactor) {
        pointShader.use();
        // Particle positions are already in world space. Without this assignment,
        // the shared shader's zero-initialized model matrix makes clip coordinates undefined.
        pointShader.setMatrix4f("model", new Matrix4f());
        pointShader.setView(viewMatrix);
        pointShader.setProjection(projectionMatrix);
        pointShader.setPointSize(pointSize);
        pointShader.setGlowFactor(glowFactor);
    }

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
        glDeleteProgram(lensingShaderProgram);
        glDeleteVertexArrays(lensingVao);
        glDeleteBuffers(lensingVbo);
        glDeleteVertexArrays(diskVao);
        glDeleteBuffers(diskVbo);
        glDeleteVertexArrays(jetVao);
        glDeleteBuffers(jetVbo);
        glDeleteVertexArrays(photonVao);
        glDeleteBuffers(photonVbo);
        glDeleteVertexArrays(hawkingVao);
        glDeleteBuffers(hawkingVbo);
        glDeleteProgram(diskRingShaderProgram);
        glDeleteVertexArrays(diskRingVao); glDeleteBuffers(diskRingVbo); glDeleteBuffers(diskRingEbo);
        glDeleteTextures(lensingSceneTexture);
        System.out.println("BlackHoleRenderer cleaned up");
    }

    /** Captures state this pass changes so returning to Earth is deterministic. */
    private static final class GlStateSnapshot {
        private final boolean depthTest;
        private final boolean blend;
        private final boolean cullFace;
        private final boolean scissorTest;
        private final boolean depthWrite;
        private final int depthFunction;
        private final int blendSrcRgb;
        private final int blendDstRgb;
        private final int blendSrcAlpha;
        private final int blendDstAlpha;
        private final int cullFaceMode;
        private final int frontFace;
        private final int currentProgram;
        private final int vertexArray;
        private final int arrayBuffer;

        private GlStateSnapshot() {
            depthTest = glIsEnabled(GL_DEPTH_TEST);
            blend = glIsEnabled(GL_BLEND);
            cullFace = glIsEnabled(GL_CULL_FACE);
            scissorTest = glIsEnabled(GL_SCISSOR_TEST);
            depthWrite = glGetBoolean(GL_DEPTH_WRITEMASK);
            depthFunction = glGetInteger(GL_DEPTH_FUNC);
            blendSrcRgb = glGetInteger(GL_BLEND_SRC_RGB);
            blendDstRgb = glGetInteger(GL_BLEND_DST_RGB);
            blendSrcAlpha = glGetInteger(GL_BLEND_SRC_ALPHA);
            blendDstAlpha = glGetInteger(GL_BLEND_DST_ALPHA);
            cullFaceMode = glGetInteger(GL_CULL_FACE_MODE);
            frontFace = glGetInteger(GL_FRONT_FACE);
            currentProgram = glGetInteger(GL_CURRENT_PROGRAM);
            vertexArray = glGetInteger(GL_VERTEX_ARRAY_BINDING);
            arrayBuffer = glGetInteger(GL_ARRAY_BUFFER_BINDING);
        }

        static GlStateSnapshot capture() {
            return new GlStateSnapshot();
        }

        void restore() {
            setEnabled(GL_DEPTH_TEST, depthTest);
            setEnabled(GL_BLEND, blend);
            setEnabled(GL_CULL_FACE, cullFace);
            setEnabled(GL_SCISSOR_TEST, scissorTest);
            glDepthMask(depthWrite);
            glDepthFunc(depthFunction);
            glBlendFuncSeparate(blendSrcRgb, blendDstRgb, blendSrcAlpha, blendDstAlpha);
            glCullFace(cullFaceMode);
            glFrontFace(frontFace);
            glUseProgram(currentProgram);
            glBindVertexArray(vertexArray);
            glBindBuffer(GL_ARRAY_BUFFER, arrayBuffer);
        }

        private static void setEnabled(int capability, boolean enabled) {
            if (enabled) glEnable(capability);
            else glDisable(capability);
        }
    }
}
