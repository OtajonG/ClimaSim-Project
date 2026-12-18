package com.climasim.globe;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;

import static org.lwjgl.opengl.GL11.GL_FLOAT;
import static org.lwjgl.opengl.GL11.GL_CCW;
import static org.lwjgl.opengl.GL11.GL_TRIANGLES;
import static org.lwjgl.opengl.GL11.GL_UNSIGNED_INT;
import static org.lwjgl.opengl.GL11.glDrawElements;
import static org.lwjgl.opengl.GL11.glFrontFace;
import static org.lwjgl.opengl.GL15.GL_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15.GL_ELEMENT_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15.GL_STATIC_DRAW;
import static org.lwjgl.opengl.GL15.glBindBuffer;
import static org.lwjgl.opengl.GL15.glBufferData;
import static org.lwjgl.opengl.GL15.glDeleteBuffers;
import static org.lwjgl.opengl.GL15.glGenBuffers;
import static org.lwjgl.opengl.GL20.glEnableVertexAttribArray;
import static org.lwjgl.opengl.GL20.glVertexAttribPointer;
import static org.lwjgl.opengl.GL30.glBindVertexArray;
import static org.lwjgl.opengl.GL30.glDeleteVertexArrays;
import static org.lwjgl.opengl.GL30.glGenVertexArrays;
import static org.lwjgl.system.MemoryUtil.memAllocFloat;
import static org.lwjgl.system.MemoryUtil.memAllocInt;
import static org.lwjgl.system.MemoryUtil.memFree;

/**
 * Generates and renders textured UV sphere meshes
 * Used for Sun, Moon, Planets
 */
public class SphereRenderer {
    
    private int vao, vbo, ebo;
    private int vertexCount, indexCount;
    
    /**
     * Create a UV sphere mesh
     * @param segments Number of latitude/longitude divisions (higher = smoother)
     */
    public SphereRenderer(int segments) {
        generate(segments);
    }
    
    private void generate(int segments) {
        int rings = segments;
        int sectors = segments * 2;
        vertexCount = (rings + 1) * (sectors + 1);
        
        // Vertex format: pos(3) + normal(3) + uv(2) = 8 floats
        float[] vertices = new float[vertexCount * 8];
        
        int idx = 0;
        for (int r = 0; r <= rings; r++) {
            for (int s = 0; s <= sectors; s++) {
                var spherePosition = GeoMath.meshVertexPosition(r, s, rings, sectors, 1.0f);
                float x = spherePosition.x;
                float y = spherePosition.y;
                float z = spherePosition.z;
                
                // Position
                vertices[idx++] = x;
                vertices[idx++] = y;
                vertices[idx++] = z;
                
                // Normal (same as position for sphere)
                vertices[idx++] = x;
                vertices[idx++] = y;
                vertices[idx++] = z;
                
                // UV
                vertices[idx++] = (float)s / sectors;
                vertices[idx++] = (float)r / rings;
            }
        }
        
        // Generate indices
        int[] indices = new int[rings * sectors * 6];
        int indIdx = 0;
        for (int r = 0; r < rings; r++) {
            for (int s = 0; s < sectors; s++) {
                int current = r * (sectors + 1) + s;
                int next = current + sectors + 1;
                
                // Match GeoMath's north-to-south rows and eastward columns,
                // so the visible outside of each sphere has outward CCW winding.
                indices[indIdx++] = current;
                indices[indIdx++] = next;
                indices[indIdx++] = current + 1;
                
                indices[indIdx++] = current + 1;
                indices[indIdx++] = next;
                indices[indIdx++] = next + 1;
            }
        }
        indexCount = indices.length;
        
        // Create VAO/VBO/EBO
        vao = glGenVertexArrays();
        glBindVertexArray(vao);
        
        vbo = glGenBuffers();
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
        FloatBuffer vb = memAllocFloat(vertices.length);
        vb.put(vertices).flip();
        glBufferData(GL_ARRAY_BUFFER, vb, GL_STATIC_DRAW);
        memFree(vb);
        
        ebo = glGenBuffers();
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, ebo);
        IntBuffer ib = memAllocInt(indices.length);
        ib.put(indices).flip();
        glBufferData(GL_ELEMENT_ARRAY_BUFFER, ib, GL_STATIC_DRAW);
        memFree(ib);
        
        // Position
        glVertexAttribPointer(0, 3, GL_FLOAT, false, 8 * Float.BYTES, 0);
        glEnableVertexAttribArray(0);
        // Normal
        glVertexAttribPointer(1, 3, GL_FLOAT, false, 8 * Float.BYTES, 3 * Float.BYTES);
        glEnableVertexAttribArray(1);
        // UV
        glVertexAttribPointer(2, 2, GL_FLOAT, false, 8 * Float.BYTES, 6 * Float.BYTES);
        glEnableVertexAttribArray(2);
        
        glBindVertexArray(0);
    }
    
    /**
     * Render the sphere
     */
    public void render() {
        glFrontFace(GL_CCW);
        glBindVertexArray(vao);
        glDrawElements(GL_TRIANGLES, indexCount, GL_UNSIGNED_INT, 0);
        glBindVertexArray(0);
    }
    
    public void cleanup() {
        glDeleteVertexArrays(vao);
        glDeleteBuffers(vbo);
        glDeleteBuffers(ebo);
    }
}
