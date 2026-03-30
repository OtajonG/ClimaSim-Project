package com.climasim.globe;

import org.joml.*;
import static org.lwjgl.opengl.GL20.*;
import java.nio.FloatBuffer;
import static org.lwjgl.system.MemoryUtil.*;

/**
 * Shader for rendering textured billboards (satellites)
 */
public class BillboardShader {
    
    private int programID;
    
    public BillboardShader() {
        String vertexCode =
            "#version 330 core\n" +
            "layout(location = 0) in vec3 aPos;\n" +
            "layout(location = 1) in vec2 aTexCoord;\n" +
            "out vec2 TexCoord;\n" +
            "uniform mat4 view;\n" +
            "uniform mat4 projection;\n" +
            "void main() {\n" +
            "    TexCoord = aTexCoord;\n" +
            "    gl_Position = projection * view * vec4(aPos, 1.0);\n" +
            "}\n";
        
        String fragmentCode =
            "#version 330 core\n" +
            "in vec2 TexCoord;\n" +
            "out vec4 FragColor;\n" +
            "uniform sampler2D textureSampler;\n" +
            "uniform float brightness;\n" +
            "void main() {\n" +
            "    vec4 texColor = texture(textureSampler, TexCoord);\n" +
            "    if (texColor.a < 0.1) discard;\n" +
            "    FragColor = vec4(texColor.rgb * brightness, texColor.a);\n" +
            "}\n";
        
        int vs = glCreateShader(GL_VERTEX_SHADER);
        glShaderSource(vs, vertexCode);
        glCompileShader(vs);
        
        int fs = glCreateShader(GL_FRAGMENT_SHADER);
        glShaderSource(fs, fragmentCode);
        glCompileShader(fs);
        
        programID = glCreateProgram();
        glAttachShader(programID, vs);
        glAttachShader(programID, fs);
        glLinkProgram(programID);
        
        glDeleteShader(vs);
        glDeleteShader(fs);
    }
    
    public void use() {
        glUseProgram(programID);
    }
    
    public void unbind() {
        glUseProgram(0);
    }
    
    public void setView(Matrix4f view) {
        FloatBuffer fb = memAllocFloat(16);
        glUniformMatrix4fv(glGetUniformLocation(programID, "view"), false, view.get(fb));
        memFree(fb);
    }
    
    public void setProjection(Matrix4f proj) {
        FloatBuffer fb = memAllocFloat(16);
        glUniformMatrix4fv(glGetUniformLocation(programID, "projection"), false, proj.get(fb));
        memFree(fb);
    }
    
    public void setBrightness(float b) {
        glUniform1f(glGetUniformLocation(programID, "brightness"), b);
    }
    
    public void cleanup() {
        glDeleteProgram(programID);
    }
}