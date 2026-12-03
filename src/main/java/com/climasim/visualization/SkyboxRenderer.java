package com.climasim.visualization;

import org.joml.Matrix4f;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;

import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL12.GL_CLAMP_TO_EDGE;
import static org.lwjgl.opengl.GL13.*;
import static org.lwjgl.opengl.GL15.*;
import static org.lwjgl.opengl.GL20.*;
import static org.lwjgl.opengl.GL30.*;
import static org.lwjgl.stb.STBImage.*;
import static org.lwjgl.system.MemoryUtil.*;

/**
 * Renders a skybox (infinite background sphere) with Milky Way texture
 * FIXED: Proper radius, depth handling, and triangle count
 */
public class SkyboxRenderer {

    private int vao, vbo, ebo;
    private int texture;
    private int shaderProgram;
    private boolean enabled = true;
    private boolean textureLoaded = false;

    private int uViewProjection, uTextureSampler, uBrightness;

    private static final int SEGMENTS = 48;
    private static final float RADIUS = 400.0f;  // ✅ Smaller than camera far plane (500)
    private int indexCount;

    public SkyboxRenderer(int providedTexture) {
        this.texture = providedTexture;
        this.textureLoaded = (providedTexture > 0);
        
        if (!textureLoaded) {
            createFallbackTexture();
        }
        
        createShader();
        generateSphere();
        System.out.println(" SkyboxRenderer initialized" + 
                          (textureLoaded ? " (Milky Way texture)" : " (fallback gradient)"));
    }

    // =========================================================================
    // FALLBACK TEXTURE
    // =========================================================================
    private void createFallbackTexture() {
        int size = 512;
        java.nio.ByteBuffer data = memAlloc(size * size * 4);

        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                // Dark blue to black gradient
                float t = (float) y / size;
                int r = (int) (5 * (1.0f - t));
                int g = (int) (10 * (1.0f - t));
                int b = (int) (30 * (1.0f - t));
                
                data.put((byte) r);
                data.put((byte) g);
                data.put((byte) b);
                data.put((byte) 255);
            }
        }
        data.flip();

        texture = glGenTextures();
        glBindTexture(GL_TEXTURE_2D, texture);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_REPEAT);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, size, size, 0, GL_RGBA, GL_UNSIGNED_BYTE, data);

        memFree(data);
        glBindTexture(GL_TEXTURE_2D, 0);
        textureLoaded = true;
    }

    // =========================================================================
    // SHADER
    // =========================================================================
    private void createShader() {
        String vertexSource =
            "#version 330 core\n" +
            "layout (location = 0) in vec3 aPosition;\n" +
            "layout (location = 1) in vec2 aTexCoord;\n" +
            "out vec2 vTexCoord;\n" +
            "uniform mat4 viewProjection;\n" +
            "void main() {\n" +
            "    vTexCoord = aTexCoord;\n" +
            "    vec4 pos = viewProjection * vec4(aPosition, 1.0);\n" +
            "    gl_Position = pos.xyww;\n" +  // Force to far plane
            "}\n";

        String fragmentSource =
            "#version 330 core\n" +
            "out vec4 FragColor;\n" +
            "in vec2 vTexCoord;\n" +
            "uniform sampler2D textureSampler;\n" +
            "uniform float brightness;\n" +
            "void main() {\n" +
            "    vec4 texColor = texture(textureSampler, vTexCoord);\n" +
            "    FragColor = vec4(texColor.rgb * brightness, 1.0);\n" +
            "}\n";

        int vertShader = glCreateShader(GL_VERTEX_SHADER);
        glShaderSource(vertShader, vertexSource);
        glCompileShader(vertShader);
        checkShaderError(vertShader, "SKYBOX VERTEX");

        int fragShader = glCreateShader(GL_FRAGMENT_SHADER);
        glShaderSource(fragShader, fragmentSource);
        glCompileShader(fragShader);
        checkShaderError(fragShader, "SKYBOX FRAGMENT");

        shaderProgram = glCreateProgram();
        glAttachShader(shaderProgram, vertShader);
        glAttachShader(shaderProgram, fragShader);
        glLinkProgram(shaderProgram);
        checkProgramError(shaderProgram, "SKYBOX PROGRAM");

        glDeleteShader(vertShader);
        glDeleteShader(fragShader);

        uViewProjection = glGetUniformLocation(shaderProgram, "viewProjection");
        uTextureSampler = glGetUniformLocation(shaderProgram, "textureSampler");
        uBrightness = glGetUniformLocation(shaderProgram, "brightness");
    }

    private void checkShaderError(int shader, String stage) {
        if (glGetShaderi(shader, GL_COMPILE_STATUS) == GL_FALSE) {
            throw new RuntimeException(stage + " compile failed: " + glGetShaderInfoLog(shader));
        }
    }

    private void checkProgramError(int program, String stage) {
        if (glGetProgrami(program, GL_LINK_STATUS) == GL_FALSE) {
            throw new RuntimeException(stage + " link failed: " + glGetProgramInfoLog(program));
        }
    }

    // =========================================================================
    // GEOMETRY - UV SPHERE INVERTED (view from inside)
    // =========================================================================
    private void generateSphere() {
        int rings = SEGMENTS;
        int sectors = SEGMENTS * 2;
        int vertexCount = (rings + 1) * (sectors + 1);

        FloatBuffer vertices = memAllocFloat(vertexCount * 5);

        for (int r = 0; r <= rings; r++) {
            for (int s = 0; s <= sectors; s++) {
                double phi = java.lang.Math.PI * r / rings;
                double theta = 2.0 * java.lang.Math.PI * s / sectors;

                float x = (float) (java.lang.Math.sin(phi) * java.lang.Math.cos(theta));
                float y = (float) java.lang.Math.cos(phi);
                float z = (float) (java.lang.Math.sin(phi) * java.lang.Math.sin(theta));

                // Position
                vertices.put(x * RADIUS).put(y * RADIUS).put(z * RADIUS);
                
                // UV coordinates
                vertices.put((float) s / sectors);
                vertices.put((float) r / rings);
            }
        }
        vertices.flip();

        // ✅ CORRECT index count calculation
        indexCount = rings * sectors * 6;
        IntBuffer indices = memAllocInt(indexCount);

        // ✅ INVERTED winding order (CW instead of CCW) so we see inside of sphere
        for (int r = 0; r < rings; r++) {
            for (int s = 0; s < sectors; s++) {
                int current = r * (sectors + 1) + s;
                int next = current + sectors + 1;

                // Triangle 1 (INVERTED)
                indices.put(current).put(current + 1).put(next);
                
                // Triangle 2 (INVERTED)
                indices.put(current + 1).put(next + 1).put(next);
            }
        }
        indices.flip();

        vao = glGenVertexArrays();
        glBindVertexArray(vao);

        vbo = glGenBuffers();
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
        glBufferData(GL_ARRAY_BUFFER, vertices, GL_STATIC_DRAW);
        memFree(vertices);

        ebo = glGenBuffers();
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, ebo);
        glBufferData(GL_ELEMENT_ARRAY_BUFFER, indices, GL_STATIC_DRAW);
        memFree(indices);

        // Position attribute
        glVertexAttribPointer(0, 3, GL_FLOAT, false, 5 * Float.BYTES, 0);
        glEnableVertexAttribArray(0);

        // UV attribute
        glVertexAttribPointer(1, 2, GL_FLOAT, false, 5 * Float.BYTES, 3 * Float.BYTES);
        glEnableVertexAttribArray(1);

        glBindVertexArray(0);
        
        System.out.println("   Skybox sphere: " + vertexCount + " vertices, " + indexCount + " indices");
    }

    // =========================================================================
    // RENDER
    // =========================================================================
    public void render(Matrix4f viewMatrix, Matrix4f projectionMatrix) {
        if (!enabled) return;

        // Remove translation from view matrix (skybox follows camera)
        Matrix4f viewNoTranslation = new Matrix4f(viewMatrix);
        viewNoTranslation.m30(0);
        viewNoTranslation.m31(0);
        viewNoTranslation.m32(0);

        Matrix4f vp = new Matrix4f(projectionMatrix).mul(viewNoTranslation);

        // ✅ Depth state for skybox
        glDepthFunc(GL_LEQUAL);  // Allow drawing at max depth
        glDepthMask(false);      // Don't write to depth buffer
        glDisable(GL_CULL_FACE); // See inside of sphere

        glUseProgram(shaderProgram);

        // Set uniforms
        try (org.lwjgl.system.MemoryStack stack = org.lwjgl.system.MemoryStack.stackPush()) {
            FloatBuffer buf = stack.mallocFloat(16);
            vp.get(buf);
            glUniformMatrix4fv(uViewProjection, false, buf);
        }
        glUniform1i(uTextureSampler, 0);
        glUniform1f(uBrightness, 0.25f);  // ✅ Brighten stars

        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, texture);

        glBindVertexArray(vao);
        glDrawElements(GL_TRIANGLES, indexCount, GL_UNSIGNED_INT, 0);  // ✅ Use calculated count
        glBindVertexArray(0);

        glUseProgram(0);
        
        // ✅ Restore state for Earth rendering
        glDepthMask(true);
        glDepthFunc(GL_LESS);
        glEnable(GL_CULL_FACE);
    }

    public void setEnabled(boolean e) { 
        enabled = e; 
    }
    
    public boolean isEnabled() { 
        return enabled; 
    }

    public void cleanup() {
        glDeleteVertexArrays(vao);
        glDeleteBuffers(vbo);
        glDeleteBuffers(ebo);
        if (texture > 0) glDeleteTextures(texture);
        glDeleteProgram(shaderProgram);
        System.out.println("SkyboxRenderer cleaned up");
    }
}