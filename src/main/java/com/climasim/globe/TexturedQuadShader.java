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
import static org.lwjgl.opengl.GL20.glUniform1i;
import static org.lwjgl.opengl.GL20.glUniformMatrix4fv;
import static org.lwjgl.opengl.GL20.glUseProgram;
import org.lwjgl.system.MemoryStack;

/**
 * Shader for rendering textured billboarded quads (satellites, sprites, etc.)
 * 
 * Vertex layout:
 *   location 0: vec3 aPosition
 *   location 1: vec2 aTexCoord
 * 
 * Uniforms:
 *   mat4 viewProjection
 *   sampler2D textureSampler
 *   float alpha (overall transparency)
 */
public class TexturedQuadShader {

    private int shaderProgram;

    private static final String VERTEX_SOURCE =
            "#version 330 core\n" +
            "layout (location = 0) in vec3 aPosition;\n" +
            "layout (location = 1) in vec2 aTexCoord;\n" +
            "\n" +
            "out vec2 vTexCoord;\n" +
            "\n" +
            "uniform mat4 viewProjection;\n" +
            "\n" +
            "void main() {\n" +
            "    gl_Position = viewProjection * vec4(aPosition, 1.0);\n" +
            "    vTexCoord = aTexCoord;\n" +
            "}\n";

    private static final String FRAGMENT_SOURCE =
            "#version 330 core\n" +
            "out vec4 FragColor;\n" +
            "\n" +
            "in vec2 vTexCoord;\n" +
            "\n" +
            "uniform sampler2D textureSampler;\n" +
            "uniform float alpha;\n" +
            "\n" +
            "void main() {\n" +
            "    vec4 texColor = texture(textureSampler, vTexCoord);\n" +
            "    FragColor = vec4(texColor.rgb, texColor.a * alpha);\n" +
            "}\n";

    private int uViewProjection, uTextureSampler, uAlpha;

    public TexturedQuadShader() {
        compile();
        cacheLocations();
        System.out.println("TexturedQuadShader compiled successfully");
    }

    private void compile() {
        int vertexShader = glCreateShader(GL_VERTEX_SHADER);
        glShaderSource(vertexShader, VERTEX_SOURCE);
        glCompileShader(vertexShader);
        checkError(vertexShader, "TEXTURED VERTEX");

        int fragmentShader = glCreateShader(GL_FRAGMENT_SHADER);
        glShaderSource(fragmentShader, FRAGMENT_SOURCE);
        glCompileShader(fragmentShader);
        checkError(fragmentShader, "TEXTURED FRAGMENT");

        shaderProgram = glCreateProgram();
        glAttachShader(shaderProgram, vertexShader);
        glAttachShader(shaderProgram, fragmentShader);
        glLinkProgram(shaderProgram);
        checkError(shaderProgram, "TEXTURED PROGRAM");

        glDeleteShader(vertexShader);
        glDeleteShader(fragmentShader);
    }

    private void cacheLocations() {
        uViewProjection  = glGetUniformLocation(shaderProgram, "viewProjection");
        uTextureSampler  = glGetUniformLocation(shaderProgram, "textureSampler");
        uAlpha           = glGetUniformLocation(shaderProgram, "alpha");
    }

    public void use() {
        glUseProgram(shaderProgram);
    }

    public void unbind() {
        glUseProgram(0);
    }

    public void setViewProjection(Matrix4f vp) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer buf = stack.mallocFloat(16);
            vp.get(buf);
            glUniformMatrix4fv(uViewProjection, false, buf);
        }
    }

    public void setTextureSampler(int textureUnit) {
        glUniform1i(uTextureSampler, textureUnit);
    }

    public void setAlpha(float alpha) {
        glUniform1f(uAlpha, alpha);
    }

    public void cleanup() {
        glDeleteProgram(shaderProgram);
        System.out.println("TexturedQuadShader cleaned up");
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