package com.climasim.visualization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.lwjgl.glfw.GLFW.GLFW_CONTEXT_VERSION_MAJOR;
import static org.lwjgl.glfw.GLFW.GLFW_CONTEXT_VERSION_MINOR;
import static org.lwjgl.glfw.GLFW.GLFW_FALSE;
import static org.lwjgl.glfw.GLFW.GLFW_OPENGL_CORE_PROFILE;
import static org.lwjgl.glfw.GLFW.GLFW_OPENGL_PROFILE;
import static org.lwjgl.glfw.GLFW.GLFW_VISIBLE;
import static org.lwjgl.glfw.GLFW.glfwCreateWindow;
import static org.lwjgl.glfw.GLFW.glfwDefaultWindowHints;
import static org.lwjgl.glfw.GLFW.glfwDestroyWindow;
import static org.lwjgl.glfw.GLFW.glfwInit;
import static org.lwjgl.glfw.GLFW.glfwMakeContextCurrent;
import static org.lwjgl.glfw.GLFW.glfwTerminate;
import static org.lwjgl.glfw.GLFW.glfwWindowHint;
import static org.lwjgl.opengl.GL11.GL_TRUE;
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
import static org.lwjgl.opengl.GL20.glLinkProgram;
import static org.lwjgl.opengl.GL20.glShaderSource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.climasim.globe.PointShader;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.lwjgl.opengl.GL;
import org.lwjgl.system.MemoryUtil;

class BlackHoleRenderingTest {
    private static final float TILT = (float) Math.toRadians(12.0);
    private static final Pattern GLSL_FUNCTION_DECLARATION = Pattern.compile(
            "(?m)^\\s*(void|float|int|uint|bool|[biu]?vec[234]|mat[234](?:x[234])?)"
            + "\\s+([A-Za-z_]\\w*)\\s*\\([^;{}]*\\)\\s*(?=\\{|;)");

    @Test
    void diskMeshSpansBothSidesOfEquatorWithFiniteUnitNormalsAndUvs() {
        int segments = 64;
        float[] vertices = AccretionDiskGeometry.createVertices(1.72f, 4.2f, segments, TILT);
        int[] indices = AccretionDiskGeometry.createIndices(segments);
        boolean above = false;
        boolean below = false;

        for (int i = 0; i < vertices.length; i += AccretionDiskGeometry.FLOATS_PER_VERTEX) {
            float x = vertices[i];
            float y = vertices[i + 1];
            float z = vertices[i + 2];
            float nx = vertices[i + 3];
            float ny = vertices[i + 4];
            float nz = vertices[i + 5];
            float radialUv = vertices[i + 6];
            float angularUv = vertices[i + 7];

            assertTrue(Float.isFinite(x) && Float.isFinite(y) && Float.isFinite(z));
            assertTrue(Float.isFinite(nx) && Float.isFinite(ny) && Float.isFinite(nz));
            assertEquals(1.0f, (float) Math.sqrt(nx * nx + ny * ny + nz * nz), 1.0e-5f);
            assertTrue(radialUv >= 0.0f && radialUv <= 1.0f);
            assertTrue(angularUv >= 0.0f && angularUv <= 1.0f);
            above |= y > 0.0f;
            below |= y < 0.0f;
        }
        assertTrue(above, "tilted disk must have vertices above the equator");
        assertTrue(below, "tilted disk must have vertices below the equator");
        assertEquals(segments * 6, indices.length);

        // The first triangle's geometric normal must agree with the supplied
        // tilted plane normal, so ordinary GL_CCW/GL_BACK rendering is valid.
        float[] a = vertex(vertices, indices[0]);
        float[] b = vertex(vertices, indices[1]);
        float[] c = vertex(vertices, indices[2]);
        float abx = b[0] - a[0], aby = b[1] - a[1], abz = b[2] - a[2];
        float acx = c[0] - a[0], acy = c[1] - a[1], acz = c[2] - a[2];
        float faceNormalDot = (aby * acz - abz * acy) * vertices[3]
                + (abz * acx - abx * acz) * vertices[4]
                + (abx * acy - aby * acx) * vertices[5];
        assertTrue(faceNormalDot > 0.0f, "disk triangles should wind outward");
    }

    @Test
    void blackHoleShaderResourcesHaveExpectedEntryPointsUniformsAndSafeMath() throws IOException {
        List<String> shaders = blackHoleShaderNames();
        for (String shader : shaders) {
            String source = readShader(shader);
            assertTrue(source.startsWith("#version 330 core"), shader + " version");
            assertTrue(source.contains("void main()"), shader + " main entry point");
        }

        String horizonVertex = readShader("black_hole.vert");
        assertTrue(horizonVertex.contains("uniform mat4 model"));
        assertTrue(horizonVertex.contains("uniform mat4 view"));
        assertTrue(horizonVertex.contains("uniform mat4 projection"));
        String horizonFragment = readShader("black_hole.frag");
        assertTrue(horizonFragment.contains("uniform vec3 viewPos"));
        assertTrue(horizonFragment.contains("uniform float time"));

        String diskVertex = readShader("black_hole_disk.vert");
        assertTrue(diskVertex.contains("uniform mat4 model"));
        assertTrue(diskVertex.contains("uniform mat4 view"));
        assertTrue(diskVertex.contains("uniform mat4 projection"));

        String diskFragment = readShader("black_hole_disk.frag");
        assertTrue(diskFragment.contains("uniform float time"));
        assertTrue(diskFragment.contains("uniform float diskRotSpeed"));
        assertTrue(diskFragment.contains("uniform float glowBoost"));
        assertTrue(diskFragment.contains("uniform float turbAmount"));
        assertTrue(diskFragment.contains("uniform vec3 diskCenter"));
        assertTrue(diskFragment.contains("uniform vec3 viewPos"));
        assertTrue(diskFragment.contains("float fbm(vec2 p)"));
        assertTrue(diskFragment.contains("concentricBand"));
        assertTrue(diskFragment.contains("orbitalBeta"));
        assertTrue(diskFragment.contains("smoothstep(0.94, 1.0, radial)"));
        assertFalse(diskFragment.contains("smoothstep(1.0, 0.92"));

        String lensVertex = readShader("black_hole_lensing.vert");
        assertTrue(lensVertex.contains("layout(location = 0) in vec2 aNdc"));
        String lensFragment = readShader("black_hole_lensing.frag");
        assertTrue(lensFragment.contains("uniform vec2 centerNdc"));
        assertTrue(lensFragment.contains("uniform float viewportAspect"));
        assertTrue(lensFragment.contains("uniform float diskInnerScale"));
        assertTrue(lensFragment.contains("uniform sampler2D sceneColor"));
        assertTrue(lensFragment.contains("bentBackground"));
        assertTrue(lensFragment.contains("radius > 1.0e-6 ? atan"));
        assertTrue(lensFragment.contains("max(shadowRadius, 1.0e-6)"));
    }

    @Test
    void blackHoleShaderFunctionNamesHaveConsistentReturnTypes() throws IOException {
        Map<String, Set<String>> returnTypesByFunction = new HashMap<>();
        Set<String> reservedNoiseFunctions = Set.of("noise1", "noise2", "noise3", "noise4");

        for (String shader : blackHoleShaderNames()) {
            String source = readShader(shader)
                    .replaceAll("(?s)/\\*.*?\\*/", "")
                    .replaceAll("(?m)//.*$", "");
            assertFalse(source.matches("(?s).*\\bnoise[1-4]\\s*\\(.*"),
                    shader + " must not call GLSL's built-in noise functions by a user helper name");
            Matcher matcher = GLSL_FUNCTION_DECLARATION.matcher(source);
            while (matcher.find()) {
                String returnType = matcher.group(1);
                String functionName = matcher.group(2);
                returnTypesByFunction.computeIfAbsent(functionName, ignored -> new HashSet<>())
                        .add(returnType);
                assertFalse(reservedNoiseFunctions.contains(functionName),
                        shader + " declares GLSL built-in noise function " + functionName);
            }
        }

        returnTypesByFunction.forEach((function, returnTypes) -> assertEquals(1, returnTypes.size(),
                "function " + function + " has conflicting return types " + returnTypes));
    }

    @Test
    void shaderProgramsCompileAndLinkWhenGlContextIsAvailable() throws IOException {
        boolean glfwReady;
        try {
            glfwReady = glfwInit();
        } catch (LinkageError | RuntimeException unavailable) {
            Assumptions.assumeTrue(false, "GLFW unavailable for live shader validation: " + unavailable);
            return;
        }
        Assumptions.assumeTrue(glfwReady, "GLFW could not initialize; running source-level shader checks only");

        glfwDefaultWindowHints();
        glfwWindowHint(GLFW_VISIBLE, GLFW_FALSE);
        glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR, 3);
        glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR, 3);
        glfwWindowHint(GLFW_OPENGL_PROFILE, GLFW_OPENGL_CORE_PROFILE);
        long window = glfwCreateWindow(32, 32, "ClimaSim shader validation", MemoryUtil.NULL, MemoryUtil.NULL);
        if (window == MemoryUtil.NULL) {
            glfwTerminate();
            Assumptions.assumeTrue(false, "No hidden OpenGL 3.3 context is available");
            return;
        }

        try {
            glfwMakeContextCurrent(window);
            GL.createCapabilities();
            compileAndLink("black_hole.vert", "black_hole.frag");
            compileAndLink("black_hole_disk.vert", "black_hole_disk.frag");
            compileAndLink("black_hole_lensing.vert", "black_hole_lensing.frag");

            PointShader pointShader = new PointShader();
            BlackHoleRenderer renderer = null;
            try {
                renderer = new BlackHoleRenderer(pointShader);
                assertFalse(renderer.isEnabled(), "renderer should initialize before the journey is enabled");
            } finally {
                if (renderer != null) renderer.cleanup();
                pointShader.cleanup();
            }
        } finally {
            GL.setCapabilities(null);
            glfwDestroyWindow(window);
            glfwTerminate();
        }
    }

    @Test
    void opaqueHorizonDepthIsDrawnBeforeTranslucentDisk() throws IOException {
        String renderer = Files.readString(Path.of(
                "src/main/java/com/climasim/visualization/BlackHoleRenderer.java"), StandardCharsets.UTF_8);
        int horizonPass = renderer.indexOf("renderEventHorizon(viewMatrix, projectionMatrix);");
        int diskPass = renderer.indexOf("renderAccretionDisk(viewMatrix, projectionMatrix);");
        assertTrue(horizonPass >= 0 && diskPass > horizonPass,
                "horizon depth must be established before near/far disk fragments are drawn");
        assertTrue(renderer.contains("private static final float DISK_INNER_RADIUS_SCALE = 1.72f;"));
        assertTrue(renderer.contains("private static final float DISK_OUTER_RADIUS_SCALE = 4.2f;"));
    }

    @Test
    void lensingMathRemainsFiniteAndSymmetricAcrossAllFourQuadrants() {
        float radius = 0.1f;
        float coordinate = (float) (1.72 * radius / Math.sqrt(2.0));
        BlackHoleLensingMath.Weights topRight = BlackHoleLensingMath.evaluate(
                coordinate, coordinate, 0.0f, 0.0f, 1.6f, radius);
        BlackHoleLensingMath.Weights topLeft = BlackHoleLensingMath.evaluate(
                -coordinate, coordinate, 0.0f, 0.0f, 1.6f, radius);
        BlackHoleLensingMath.Weights bottomLeft = BlackHoleLensingMath.evaluate(
                -coordinate, -coordinate, 0.0f, 0.0f, 1.6f, radius);
        BlackHoleLensingMath.Weights bottomRight = BlackHoleLensingMath.evaluate(
                coordinate, -coordinate, 0.0f, 0.0f, 1.6f, radius);

        for (BlackHoleLensingMath.Weights weights : List.of(topRight, topLeft, bottomLeft, bottomRight)) {
            assertTrue(Float.isFinite(weights.photonRing()));
            assertTrue(Float.isFinite(weights.lensedArch()));
            assertTrue(weights.lensedArch() > 0.0f, "upper and lower arches should exist in every quadrant");
        }
        assertEquals(topRight.lensedArch(), topLeft.lensedArch(), 1.0e-6f);
        assertEquals(topRight.lensedArch(), bottomLeft.lensedArch(), 1.0e-6f);
        assertEquals(topRight.lensedArch(), bottomRight.lensedArch(), 1.0e-6f);

        BlackHoleLensingMath.Weights diskEndpoint = BlackHoleLensingMath.evaluate(
                1.72f * radius, 0.0f, 0.0f, 0.0f, 1.0f, radius);
        assertTrue(diskEndpoint.lensedArch() > 0.3f,
                "lensed arch should retain visible intensity where it joins the equatorial disk");

        float ringCoordinate = (float) (1.055 * radius / Math.sqrt(2.0));
        BlackHoleLensingMath.Weights ring = BlackHoleLensingMath.evaluate(
                ringCoordinate, ringCoordinate, 0.0f, 0.0f, 1.0f, radius);
        assertTrue(ring.photonRing() > 0.99f, "thin photon ring should peak at its target radius");
        BlackHoleLensingMath.Weights center = BlackHoleLensingMath.evaluate(
                0.0f, 0.0f, 0.0f, 0.0f, 1.0f, radius);
        assertTrue(Float.isFinite(center.photonRing()) && Float.isFinite(center.lensedArch()));
    }

    private static float[] vertex(float[] vertices, int index) {
        int offset = index * AccretionDiskGeometry.FLOATS_PER_VERTEX;
        return new float[] {vertices[offset], vertices[offset + 1], vertices[offset + 2]};
    }

    private static String readShader(String name) throws IOException {
        String path = "/shaders/" + name;
        try (InputStream stream = BlackHoleRenderingTest.class.getResourceAsStream(path)) {
            assertNotNull(stream, "missing shader resource " + path);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static List<String> blackHoleShaderNames() throws IOException {
        try (Stream<Path> paths = Files.list(Path.of("src/main/resources/shaders"))) {
            return paths.map(path -> path.getFileName().toString())
                    .filter(name -> name.startsWith("black_hole")
                            && (name.endsWith(".vert") || name.endsWith(".frag")))
                    .sorted()
                    .toList();
        }
    }

    private static void compileAndLink(String vertexName, String fragmentName) throws IOException {
        int vertex = compileShader(GL_VERTEX_SHADER, vertexName);
        int fragment = compileShader(GL_FRAGMENT_SHADER, fragmentName);
        int program = glCreateProgram();
        try {
            glAttachShader(program, vertex);
            glAttachShader(program, fragment);
            glLinkProgram(program);
            assertEquals(GL_TRUE, glGetProgrami(program, GL_LINK_STATUS),
                    vertexName + " + " + fragmentName + " link log: " + glGetProgramInfoLog(program));
        } finally {
            glDeleteProgram(program);
            glDeleteShader(vertex);
            glDeleteShader(fragment);
        }
    }

    private static int compileShader(int shaderType, String resourceName) throws IOException {
        int shader = glCreateShader(shaderType);
        glShaderSource(shader, readShader(resourceName));
        glCompileShader(shader);
        if (glGetShaderi(shader, GL_COMPILE_STATUS) != GL_TRUE) {
            String log = glGetShaderInfoLog(shader);
            glDeleteShader(shader);
            throw new AssertionError(resourceName + " compile failed: " + log);
        }
        return shader;
    }
}
