package com.climasim.globe;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

import static org.lwjgl.opengl.GL11.GL_LINEAR;
import static org.lwjgl.opengl.GL11.GL_LINEAR_MIPMAP_LINEAR;
import static org.lwjgl.opengl.GL11.GL_REPEAT;
import static org.lwjgl.opengl.GL11.GL_RGBA;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_2D;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_MAG_FILTER;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_MIN_FILTER;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_WRAP_S;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_WRAP_T;
import static org.lwjgl.opengl.GL11.GL_UNSIGNED_BYTE;
import static org.lwjgl.opengl.GL11.glBindTexture;
import static org.lwjgl.opengl.GL11.glGenTextures;
import static org.lwjgl.opengl.GL11.glTexImage2D;
import static org.lwjgl.opengl.GL11.glTexParameteri;
import static org.lwjgl.opengl.GL12.GL_CLAMP_TO_EDGE;
import static org.lwjgl.opengl.GL30.glGenerateMipmap;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;

import static org.lwjgl.system.MemoryStack.stackMalloc;
import static org.lwjgl.system.MemoryStack.stackMallocInt;

/**
 * Loads textures for celestial bodies
 */
public class TextureLoader {
    
    public static int loadTexture(String path) {
        System.out.println("Loading texture: " + path);

        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer width = stackMallocInt(1);
            IntBuffer height = stackMallocInt(1);
            IntBuffer channels = stackMallocInt(1);
            String fullPath = "src/main/resources/" + path;
            ByteBuffer image = STBImage.stbi_load(fullPath, width, height, channels, 4);
            if (image == null) {
                System.err.println("Failed to load texture: " + path + " - " + STBImage.stbi_failure_reason());
                return createFallbackTexture();
            }
            
            int texID = glGenTextures();
            glBindTexture(GL_TEXTURE_2D, texID);
            
            glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, width.get(0), height.get(0), 
                        0, GL_RGBA, GL_UNSIGNED_BYTE, image);
            
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_REPEAT);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
            
            glGenerateMipmap(GL_TEXTURE_2D);
            
            STBImage.stbi_image_free(image);
            
            System.out.println(" Loaded: " + path + " (" + width.get(0) + "x" + height.get(0) + ")");
            return texID;
            } catch (Exception e) {
                System.err.println("Error loading texture: " + path + " - " + e.getMessage());
                return createFallbackTexture();

            }
    }
    
    private static int createFallbackTexture() {
        int texID = glGenTextures();
        glBindTexture(GL_TEXTURE_2D, texID);
        
        ByteBuffer data = stackMalloc(16); // 2x2 white texture
        for (int i = 0; i < 16; i++) data.put((byte)255);
        data.flip();
        
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, 2, 2, 0, GL_RGBA, GL_UNSIGNED_BYTE, data);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        
        return texID;
    }
}