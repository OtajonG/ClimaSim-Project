package com.climasim.visualization;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import static org.lwjgl.opengl.GL11.GL_BLEND;
import static org.lwjgl.opengl.GL11.GL_CULL_FACE;
import static org.lwjgl.opengl.GL11.GL_DEPTH_TEST;
import static org.lwjgl.opengl.GL11.GL_FLOAT;
import static org.lwjgl.opengl.GL11.GL_ONE_MINUS_SRC_ALPHA;
import static org.lwjgl.opengl.GL11.GL_SRC_ALPHA;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_2D;
import static org.lwjgl.opengl.GL11.GL_TRIANGLES;
import static org.lwjgl.opengl.GL11.GL_UNSIGNED_INT;
import static org.lwjgl.opengl.GL11.glBindTexture;
import static org.lwjgl.opengl.GL11.glBlendFunc;
import static org.lwjgl.opengl.GL11.glDeleteTextures;
import static org.lwjgl.opengl.GL11.glDisable;
import static org.lwjgl.opengl.GL11.glDrawElements;
import static org.lwjgl.opengl.GL11.glEnable;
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

/**
 * PROPERLY SCALED SOLAR SYSTEM
 */
public class CelestialRenderer {
    
    private SphereRenderer sunSphere, earthSphere, moonSphere, planetSphere;
    private int shaderProgram;
    private int ringShaderProgram;
    private int earthTexture;
    
    private int sunTexture, moonTexture;
    private int mercuryTex, venusTex, marsTex, jupiterTex, saturnTex;
    private int saturnRingTex;
    
    private int ringVao, ringVbo, ringEbo;
    private static final int SATURN_INDEX = 4;
    
    // ✅ FIXED: Sun at origin, FAR from camera
    private Vector3f sunPosition = new Vector3f(0, 0, 0);
    private float sunRotation = 0;
    
    // ✅ Earth orbits Sun
    private float earthOrbitAngle = 0;
    private float earthOrbitDistance = 25.0f;  // ✅ CLOSER to Sun (was 150)
    private float earthOrbitSpeed = 15.0f;  // Degrees per second
    private Vector3f earthPosition = new Vector3f(25, 0, 0);
    private float earthRotationToSun = 0;
    
    // Moon orbits Earth
    private Vector3f moonPosition = new Vector3f();
    private float moonOrbitAngle = 0;
    private float moonRotation = 0;
    
    // ✅ Planets MUCH closer
    private float[] planetAngles = new float[5];
    private float[] planetSelfRotation = new float[5];
    private float[] planetDistances = {15, 20, 30, 45, 60};
    private float[] planetSpeeds = {4.15f, 1.62f, 0.53f, 0.3f, 0.2f};
    private float[] planetSelfRotationSpeeds = {58.6f, 35.0f, 24.6f, 43.2f, 38.0f};
    private float[] planetSizes = {0.4f, 0.9f, 0.6f, 1.8f, 1.6f};
    
    private boolean enabled = false;
    private float time = 0;
    
    public CelestialRenderer() {
        loadTextures();
        createShader();
        createRingShader();
        createRingGeometry();
        
        sunSphere = new SphereRenderer(64);
        earthSphere = new SphereRenderer(128);
        moonSphere = new SphereRenderer(48);
        planetSphere = new SphereRenderer(32);
        
        System.out.println("✅ CelestialRenderer initialized");
        System.out.println("   Sun at ORIGIN");
        System.out.println("   Earth orbits at " + earthOrbitDistance + " units");
    }
    
    private void loadTextures() {
        sunTexture = TextureLoader.loadTexture("textures/sun.jpg");
        moonTexture = TextureLoader.loadTexture("textures/moon.jpg");
        mercuryTex = TextureLoader.loadTexture("textures/mercury.jpg");
        venusTex = TextureLoader.loadTexture("textures/venus.jpg");
        marsTex = TextureLoader.loadTexture("textures/mars.jpg");
        jupiterTex = TextureLoader.loadTexture("textures/jupiter.jpg");
        saturnTex = TextureLoader.loadTexture("textures/saturn.jpg");
        saturnRingTex = TextureLoader.loadTexture("textures/saturn_ring.png");
        earthTexture = TextureLoader.loadTexture("textures/earth_day.jpg");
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
            "uniform vec3 lightPos;\n" +
            "uniform float emissive;\n" +
            "void main() {\n" +
            "    vec4 texColor = texture(textureSampler, TexCoord);\n" +
            "    if (emissive > 0.5) {\n" +
            "        FragColor = texColor * 3.0;\n" +  // Brighter sun
            "    } else {\n" +
            "        vec3 norm = normalize(Normal);\n" +
            "        vec3 lightDir = normalize(lightPos - FragPos);\n" +
            "        float diff = max(dot(norm, lightDir), 0.0);\n" +
            "        vec3 ambient = vec3(0.15);\n" +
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
    
    public void update(float dt) {
        if (!enabled) return;
        time += dt;
        
        sunRotation += dt * 5.0f;
        
        // ✅ Earth orbits Sun
        earthOrbitAngle += dt * earthOrbitSpeed;
        if (earthOrbitAngle > 360.0f) earthOrbitAngle -= 360.0f;
        
        float angleRad = (float) Math.toRadians(earthOrbitAngle);
        earthPosition.set(
            earthOrbitDistance * (float) Math.cos(angleRad),
            0.0f,
            earthOrbitDistance * (float) Math.sin(angleRad)
        );
        
        // ✅ Earth rotation to face Sun
        earthRotationToSun = earthOrbitAngle + 180.0f;
        
        // Moon orbits Earth
        updateMoonPosition();
        
        for (int i = 0; i < 5; i++) {
            planetAngles[i] += dt * planetSpeeds[i] * 0.05f;
            planetSelfRotation[i] += dt * planetSelfRotationSpeeds[i] * 0.3f; // ← ADD
        }
    }
    
    public void render(Matrix4f viewMatrix, Matrix4f projectionMatrix) {
        if (!enabled) return;
        
        glEnable(GL_DEPTH_TEST);
        glEnable(GL_CULL_FACE);
        
        glUseProgram(shaderProgram);
        
        glUniformMatrix4fv(glGetUniformLocation(shaderProgram, "view"), false, viewMatrix.get(new float[16]));
        glUniformMatrix4fv(glGetUniformLocation(shaderProgram, "projection"), false, projectionMatrix.get(new float[16]));
        glUniform3f(glGetUniformLocation(shaderProgram, "lightPos"), sunPosition.x, sunPosition.y, sunPosition.z);
        
        // ✅ Sun - properly sized
        renderSphere(sunTexture, sunSphere, sunPosition, 8.0f, sunRotation, 1.0f);
        // ✅ Earth - render BEFORE Moon so Moon is visible
        renderSphere(earthTexture, earthSphere, earthPosition, 1.2f, earthRotationToSun, 0.0f);
        updateMoonPosition();
        // Moon
        renderSphere(moonTexture, moonSphere, moonPosition, 0.27f, moonRotation, 0.0f);
        
        // Planets
        int[] planetTextures = {mercuryTex, venusTex, marsTex, jupiterTex, saturnTex};
        for (int i = 0; i < 5; i++) {
            Vector3f pos = new Vector3f(
                sunPosition.x + planetDistances[i] * (float)Math.cos(planetAngles[i]),
                sunPosition.y,
                sunPosition.z + planetDistances[i] * (float)Math.sin(planetAngles[i])
            );
            renderSphere(planetTextures[i], planetSphere, pos, planetSizes[i], planetSelfRotation[i], 0.0f);
            
            if (i == SATURN_INDEX) {
                renderSaturnRings(viewMatrix, projectionMatrix, pos, planetSizes[i], planetAngles[i]);
            }
        }
        
        glUseProgram(0);
    }
    private void updateMoonPosition() {
        // Moon orbits Earth
        moonOrbitAngle += 0.02f; // Slow orbit speed
        if (moonOrbitAngle > 360) moonOrbitAngle -= 360;
        
        float moonDist = 2.5f;
        float angleRad = (float) Math.toRadians(moonOrbitAngle);
        
        moonPosition.set(
            earthPosition.x + moonDist * (float)Math.cos(angleRad),
            earthPosition.y + moonDist * 0.2f * (float)Math.sin(angleRad * 2),
            earthPosition.z + moonDist * (float)Math.sin(angleRad)
        );
        
        moonRotation += 5.0f;
        if (moonRotation > 360) moonRotation -= 360;
    }
    
    private void renderSphere(int texture, SphereRenderer sphere, Vector3f position, float scale, float rotation, float emissive) {
        Matrix4f model = new Matrix4f()
            .translate(position)
            .rotateY((float)Math.toRadians(rotation))
            .scale(scale);
        
        glUniformMatrix4fv(glGetUniformLocation(shaderProgram, "model"), false, model.get(new float[16]));
        glUniform1f(glGetUniformLocation(shaderProgram, "emissive"), emissive);
        
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, texture);
        glUniform1i(glGetUniformLocation(shaderProgram, "textureSampler"), 0);
        
        sphere.render();
    }
    
    private void renderSaturnRings(Matrix4f viewMatrix, Matrix4f projectionMatrix, Vector3f position, float planetScale, float rotation) {
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
        glDisable(GL_CULL_FACE);
        
        Matrix4f model = new Matrix4f()
            .translate(position)
            .rotateY((float)Math.toRadians(rotation))
            .rotateX((float)Math.toRadians(26.7f))
            .scale(planetScale);
        
        glUseProgram(ringShaderProgram);
        
        glUniformMatrix4fv(glGetUniformLocation(ringShaderProgram, "model"), false, model.get(new float[16]));
        glUniformMatrix4fv(glGetUniformLocation(ringShaderProgram, "view"), false, viewMatrix.get(new float[16]));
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
    
    public Vector3f getEarthPosition() {
        return new Vector3f(earthPosition);
    }
    
    public float getEarthRotationToSun() {
        return earthRotationToSun;
    }
    public Vector3f getMoonPosition() {
        return moonPosition;
    }
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        System.out.println("🌍 CelestialRenderer " + (enabled ? "enabled" : "disabled"));
    }
    
    public boolean isEnabled() { return enabled; }
    public Vector3f getSunPosition() { return sunPosition; }

        /**
     * Returns the current world position of a planet by index.
     * 0=Mercury, 1=Venus, 2=Mars, 3=Jupiter, 4=Saturn
     */
    public Vector3f getPlanetPosition(int index) {
        if (index < 0 || index >= 5) return new Vector3f(sunPosition);
        return new Vector3f(
            sunPosition.x + planetDistances[index] * (float) Math.cos(planetAngles[index]),
            sunPosition.y,
            sunPosition.z + planetDistances[index] * (float) Math.sin(planetAngles[index])
        );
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
        glDeleteVertexArrays(ringVao);
        glDeleteBuffers(ringVbo);
        glDeleteBuffers(ringEbo);
        glDeleteTextures(sunTexture);
        glDeleteTextures(moonTexture);
        glDeleteTextures(mercuryTex);
        glDeleteTextures(venusTex);
        glDeleteTextures(marsTex);
        glDeleteTextures(jupiterTex);
        glDeleteTextures(saturnTex);
        glDeleteTextures(saturnRingTex);
    }
}