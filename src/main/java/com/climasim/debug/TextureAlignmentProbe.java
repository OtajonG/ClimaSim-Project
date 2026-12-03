// New file: com/climasim/debug/TextureAlignmentProbe.java
package com.climasim.debug;

import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;

/**
 * Loads the day/specular textures independently (CPU-side, via STB) and
 * samples actual pixel color at the UV coordinates our mesh math assigns
 * to well-known landmarks. This tests the texture ASSET's authored
 * convention directly — completely separate from all vertex/rotation
 * math already verified elsewhere.
 */
public final class TextureAlignmentProbe {

    public static void run() {
        System.out.println("=== TEXTURE ALIGNMENT PROBE ===");
        sampleAndReport("src/main/resources/textures/earth_day.jpg",       "DAY");
        sampleAndReport("src/main/resources/textures/earth_specular.jpg",  "SPECULAR");
    }

    private static void sampleAndReport(String path, String label) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer w = stack.mallocInt(1), h = stack.mallocInt(1), ch = stack.mallocInt(1);
            ByteBuffer img = STBImage.stbi_load(path, w, h, ch, 3);
            if (img == null) {
                System.out.println("[" + label + "] FAILED TO LOAD: " + STBImage.stbi_failure_reason());
                return;
            }
            int width = w.get(0), height = h.get(0), channels = ch.get(0);
            System.out.printf("[%s] loaded %dx%d, %d channels%n", label, width, height, channels);

            // Known landmarks: name, lat, lon, expected surface ("LAND" or "WATER")
            Object[][] landmarks = {
                {"Greenwich/Equator (mid-Atlantic, off Ghana)",  0.0f,    0.0f,   "WATER"},
                {"Sahara Desert center",                        23.0f,   13.0f,  "LAND"},
                {"London",                                      51.5f,   -0.1f,  "LAND"},
                {"Mid-Pacific (near Hawaii-ish)",                 0.0f, -160.0f,  "WATER"},
                {"Central Australia (Uluru area)",             -25.0f,  131.0f,  "LAND"},
            };

            for (Object[] lm : landmarks) {
                String name = (String) lm[0];
                float lat = (Float) lm[1], lon = (Float) lm[2];
                String expected = (String) lm[3];

                // Same convention as Globe.generateTextureBasedSphere():
                // u = s/sectors where theta=2*PI*u corresponds to lon+180 per
                // the shared city/particle formula, so u = (lon+180)/360
                float u = (float) ((lon + 180.0) / 360.0);
                float v = (float) ((90.0 - lat) / 180.0);

                int px = Math.min(width  - 1, Math.max(0, (int)(u * width)));
                int py = Math.min(height - 1, Math.max(0, (int)(v * height)));
                int idx = (py * width + px) * channels;

                int r = img.get(idx)     & 0xFF;
                int g = img.get(idx + 1) & 0xFF;
                int b = img.get(idx + 2) & 0xFF;

                System.out.printf("[%s] %-40s lat=%.1f lon=%.1f -> u=%.4f v=%.4f  RGB=(%d,%d,%d)  expected=%s%n",
                    label, name, lat, lon, u, v, r, g, b, expected);
            }

            STBImage.stbi_image_free(img);
            System.out.println("=== END " + label + " PROBE ===");
        } catch (Exception e) {
            System.out.println("[" + label + "] ERROR: " + e.getMessage());
        }
    }
}