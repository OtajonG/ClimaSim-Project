package com.climasim;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

class ShaderAndUiTextRegressionTest {
    private static final Pattern NUMERIC_SMOOTHSTEP = Pattern.compile(
        "smoothstep\\s*\\(\\s*(-?(?:\\d+(?:\\.\\d*)?|\\.\\d+))\\s*,\\s*(-?(?:\\d+(?:\\.\\d*)?|\\.\\d+))\\s*,");
    private static final Pattern JAVA_STRING = Pattern.compile("\"(?:\\\\.|[^\"\\\\])*\"");

    @Test
    void allShaderSourcesUseAscendingLiteralSmoothstepEdges() throws IOException {
        List<Path> sources = new ArrayList<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/resources/shaders"))) {
            files.filter(Files::isRegularFile)
                .filter(path -> path.toString().endsWith(".vert") || path.toString().endsWith(".frag"))
                .forEach(sources::add);
        }
        sources.addAll(List.of(
            Path.of("src/main/java/com/climasim/globe/GlobeShader.java"),
            Path.of("src/main/java/com/climasim/globe/PointShader.java"),
            Path.of("src/main/java/com/climasim/visualization/CelestialRenderer.java")));
        assertFalse(sources.isEmpty());

        for (Path source : sources) {
            String text = Files.readString(source);
            Matcher matcher = NUMERIC_SMOOTHSTEP.matcher(text);
            while (matcher.find()) {
                double edge0 = Double.parseDouble(matcher.group(1));
                double edge1 = Double.parseDouble(matcher.group(2));
                assertTrue(edge0 < edge1,
                    source + " has reverse or equal smoothstep edges: " + matcher.group());
            }
            assertFalse(text.contains("smoothstep(arcticThresh, 0.07"),
                source + " must express the polar fade using ascending edges");
        }
    }

    @Test
    void targetedImguiFilesContainOnlyAsciiStringLiterals() throws IOException {
        for (Path path : List.of(
                Path.of("src/main/java/com/climasim/ui/UIManager.java"),
                Path.of("src/main/java/com/climasim/ui/panels/YearInputPanel.java"))) {
            Matcher strings = JAVA_STRING.matcher(Files.readString(path));
            while (strings.find()) {
                String literal = strings.group();
                assertTrue(literal.chars().allMatch(ch -> ch < 128),
                    path + " contains a non-ASCII string literal: " + literal);
            }
        }
    }

    @Test
    void pointAndPolarPassesUploadTransformsKeepDepthAndRestoreOwnedState() throws IOException {
        String pointShader = Files.readString(Path.of("src/main/java/com/climasim/globe/PointShader.java"));
        String clouds = Files.readString(Path.of("src/main/java/com/climasim/visualization/TemperatureCloudRenderer.java"));
        String heatMap = Files.readString(Path.of("src/main/java/com/climasim/visualization/HeatMap.java"));
        String polar = Files.readString(Path.of("src/main/java/com/climasim/visualization/PolarIceRenderer.java"));
        String blackHole = Files.readString(Path.of("src/main/java/com/climasim/visualization/BlackHoleRenderer.java"));

        assertTrue(pointShader.contains("setModel(new Matrix4f())"));
        assertTrue(clouds.contains("pointShader.setModel(globeModelMatrix)"));
        assertTrue(heatMap.contains("pointShader.setModel(modelMatrix)"));
        assertTrue(clouds.contains("glEnable(GL_DEPTH_TEST)") && clouds.contains("glDepthMask(false)"));
        assertTrue(heatMap.contains("glEnable(GL_DEPTH_TEST)") && heatMap.contains("glDepthMask(false)"));
        assertTrue(polar.contains("GL_DEPTH_WRITEMASK") && polar.contains("glDepthMask(false)"));
        assertTrue(polar.contains("glBlendFuncSeparate("));

        int cleanupStart = blackHole.indexOf("public void cleanup()");
        int cleanupEnd = blackHole.indexOf("private static final class GlStateSnapshot", cleanupStart);
        assertTrue(cleanupStart >= 0 && cleanupEnd > cleanupStart);
        String cleanup = blackHole.substring(cleanupStart, cleanupEnd);
        assertTrue(cleanup.contains("glDeleteVertexArrays(hawkingVao)"));
        assertTrue(cleanup.contains("glDeleteBuffers(hawkingVbo)"));
    }
}
