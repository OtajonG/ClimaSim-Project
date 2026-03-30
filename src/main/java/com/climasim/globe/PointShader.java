package com.climasim.globe;

import java.nio.FloatBuffer;

import org.joml.Matrix4f;
import static org.lwjgl.opengl.GL11.GL_FALSE;
import static org.lwjgl.opengl.GL20.GL_COMPILE_STATUS;
import static org.lwjgl.opengl.GL20.GL_FRAGMENT_SHADER;
import static org.lwjgl.opengl.GL20.GL_LINK_STATUS;
import static org.lwjgl.opengl.GL20.GL_VERTEX_SHADER;
import static org.lwjgl.opengl.GL20.glAttachShader;
import static org.lwjgl.opengl.GL20.glCompileShader;
import static org.lwjgl.opengl.GL20.glCreateProgram;
import static org.lwjgl.opengl.GL20.glCreateShader;
import static org.lwjgl.opengl.GL20.glDeleteProgram;
import static org.lwjgl.opengl.GL20.glDeleteShader;
import static org.lwjgl.opengl.GL20.glGetProgramInfoLog;
import static org.lwjgl.opengl.GL20.glGetProgrami;
import static org.lwjgl.opengl.GL20.glGetShaderInfoLog;
import static org.lwjgl.opengl.GL20.glGetShaderi;
import static org.lwjgl.opengl.GL20.glGetUniformLocation;
import static org.lwjgl.opengl.GL20.glLinkProgram;
import static org.lwjgl.opengl.GL20.glShaderSource;
import static org.lwjgl.opengl.GL20.glUniform1f;
import static org.lwjgl.opengl.GL20.glUniformMatrix4fv;
import static org.lwjgl.opengl.GL20.glUseProgram;
import org.lwjgl.system.MemoryStack;

/**
 * Shared shader for rendering GL_POINTS with color, size, and glow effects.
 * 
 * Used by: CelestialRenderer, SatelliteRenderer, TemperatureCloudRenderer
 * 
 * Vertex layout (per point):
 *   location 0: vec3 aPosition
 *   location 1: vec4 aColor      (r, g, b, a)
 * 
 * Uniforms:
 *   mat4  model       – object transform (identity for stars/satellites, globe rotation for clouds)
 *   mat4  view        – camera view
 *   mat4  projection  – camera projection
 *   float pointSize   – base point size in pixels
 *   float glowFactor  – 0.0 = hard circle, 1.0 = full soft glow
 */
public class PointShader {

    private int shaderProgram;
    private int vertexShader;
    private int fragmentShader;

    // -----------------------------------------------------------------------
    // Vertex shader: transforms position, sets gl_PointSize
    // -----------------------------------------------------------------------
    private static final String VERTEX_SOURCE =
            "#version 330 core\n" +
            "layout (location = 0) in vec3  aPosition;\n" +
            "layout (location = 1) in vec4  aColor;\n" +
            "\n" +
            "out vec4 vColor;\n" +
            "\n" +
            "uniform mat4  model;\n" +
            "uniform mat4  view;\n" +
            "uniform mat4  projection;\n" +
            "uniform float pointSize;\n" +
            "\n" +
            "void main() {\n" +
            "    vec4 eyePos = view * model * vec4(aPosition, 1.0);\n" +
            "    gl_Position = projection * eyePos;\n" +
            "\n" +
            "    // Scale point size by distance (closer = bigger)\n" +
            "    float dist = max(length(eyePos.xyz), 0.1);\n" +
            "    gl_PointSize = pointSize / dist;\n" +
            "\n" +
            "    // Clamp to reasonable range\n" +
            "    gl_PointSize = clamp(gl_PointSize, 1.0, 64.0);\n" +
            "\n" +
            "    vColor = aColor;\n" +
            "}\n";

    // -----------------------------------------------------------------------
    // Fragment shader: round glow circle using gl_PointCoord
    // -----------------------------------------------------------------------
    private static final String FRAGMENT_SOURCE =
            "#version 330 core\n" +
            "out vec4 FragColor;\n" +
            "\n" +
            "in vec4 vColor;\n" +
            "\n" +
            "uniform float glowFactor;\n" +
            "\n" +
            "void main() {\n" +
            "    // gl_PointCoord is (0,0) top-left to (1,1) bottom-right of the point\n" +
            "    // Convert to distance from center [0 .. 1]\n" +
            "    float dist = length(gl_PointCoord - vec2(0.5));\n" +  // 0.0 center, 0.5 edge
            "\n" +
            "    // Discard pixels outside the circle\n" +
            "    if (dist > 0.5) discard;\n" +
            "\n" +
            "    // Soft glow falloff: mix between hard circle and gaussian-like glow\n" +
            "    float hardAlpha = 1.0;\n" +
            "    float glowAlpha = smoothstep(0.5, 0.0, dist); // 1.0 at center, 0 at edge\n" +
            "    float alpha = mix(hardAlpha, glowAlpha, glowFactor);\n" +
            "\n" +
            "    FragColor = vec4(vColor.rgb, vColor.a * alpha);\n" +
            "}\n";

    // -----------------------------------------------------------------------
    // Cached uniform locations
    // -----------------------------------------------------------------------
    private int uModel, uView, uProjection, uPointSize, uGlowFactor;

    public PointShader() {
        compile();
        cacheLocations();
        System.out.println("PointShader compiled successfully");
    }

    // -----------------------------------------------------------------------
    private void compile() {
        vertexShader = glCreateShader(GL_VERTEX_SHADER);
        glShaderSource(vertexShader, VERTEX_SOURCE);
        glCompileShader(vertexShader);
        checkError(vertexShader, "PointShader VERTEX");

        fragmentShader = glCreateShader(GL_FRAGMENT_SHADER);
        glShaderSource(fragmentShader, FRAGMENT_SOURCE);
        glCompileShader(fragmentShader);
        checkError(fragmentShader, "PointShader FRAGMENT");

        shaderProgram = glCreateProgram();
        glAttachShader(shaderProgram, vertexShader);
        glAttachShader(shaderProgram, fragmentShader);
        glLinkProgram(shaderProgram);
        checkError(shaderProgram, "PointShader PROGRAM");

        glDeleteShader(vertexShader);
        glDeleteShader(fragmentShader);
    }

    private void cacheLocations() {
        uModel      = glGetUniformLocation(shaderProgram, "model");
        uView       = glGetUniformLocation(shaderProgram, "view");
        uProjection = glGetUniformLocation(shaderProgram, "projection");
        uPointSize  = glGetUniformLocation(shaderProgram, "pointSize");
        uGlowFactor = glGetUniformLocation(shaderProgram, "glowFactor");
    }

    // -----------------------------------------------------------------------
    // Public API
    // -----------------------------------------------------------------------

    public void use() {
        glUseProgram(shaderProgram);
    }

    public void unbind() {
        glUseProgram(0);
    }

    public void setModel(Matrix4f m) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer buf = stack.mallocFloat(16);
            m.get(buf);
            glUniformMatrix4fv(uModel, false, buf);
        }
    }

    public void setView(Matrix4f m) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer buf = stack.mallocFloat(16);
            m.get(buf);
            glUniformMatrix4fv(uView, false, buf);
        }
    }

    public void setProjection(Matrix4f m) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer buf = stack.mallocFloat(16);
            m.get(buf);
            glUniformMatrix4fv(uProjection, false, buf);
        }
    }

    public void setPointSize(float size) {
        glUniform1f(uPointSize, size);
    }

    public void setGlowFactor(float glow) {
        glUniform1f(uGlowFactor, glow);
    }

    public void cleanup() {
        glDeleteProgram(shaderProgram);
        System.out.println("PointShader cleaned up");
    }
    // ✅ ADD THESE METHODS TO PointShader.java (after setGlowFactor method)

    /**
     * Set a generic Matrix4f uniform by name
     */
    public void setMatrix4f(String name, Matrix4f matrix) {
        int location = glGetUniformLocation(shaderProgram, name);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer buf = stack.mallocFloat(16);
            matrix.get(buf);
            glUniformMatrix4fv(location, false, buf);
        }
    }

    /**
     * Set a Vector3f uniform by name
     */
    public void setVector3f(String name, org.joml.Vector3f vec) {
        int location = glGetUniformLocation(shaderProgram, name);
        org.lwjgl.opengl.GL20.glUniform3f(location, vec.x, vec.y, vec.z);
    }

    /**
     * Set a float uniform by name
     */
    public void setFloat(String name, float value) {
        int location = glGetUniformLocation(shaderProgram, name);
        glUniform1f(location, value);
    }

    private void checkError(int id, String stage) {
        if (stage.contains("PROGRAM")) {
            int status = glGetProgrami(id, GL_LINK_STATUS);
            if (status == GL_FALSE) {
                String log = glGetProgramInfoLog(id);
                throw new RuntimeException(stage + " link failed: " + log);
            }
        } else {
            int status = glGetShaderi(id, GL_COMPILE_STATUS);
            if (status == GL_FALSE) {
                String log = glGetShaderInfoLog(id);
                throw new RuntimeException(stage + " compile failed: " + log);
            }
        }
    }
}