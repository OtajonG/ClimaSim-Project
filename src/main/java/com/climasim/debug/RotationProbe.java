package com.climasim.debug;

import org.joml.Matrix4f;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Frame-scoped diagnostic probe. Every subsystem that computes/uses a
 * "globe orientation" matrix in a given frame calls snapshot(tag, matrix, rotationY).
 * At the end of the frame, endFrameAndCompare() diffs every snapshot against
 * every other snapshot from THAT SAME FRAME. Any nonzero diff means two
 * subsystems disagreed about the globe's orientation within one frame —
 * which can only happen if something mutates rotation.y mid-frame, or a
 * stale/cached matrix is used somewhere instead of a fresh getModelMatrix().
 */
public final class RotationProbe {

    private static final Map<String, float[]> snapshots = new LinkedHashMap<>();
    private static final Map<String, Float>   rotationAtTag = new LinkedHashMap<>();
    private static long frameCounter = 0;

    // Print every-frame detail only every N frames to avoid flooding the console.
    // Mismatches and structural errors ALWAYS print regardless of throttle.
    private static final int LOG_EVERY_N_FRAMES = 60;

    public static void beginFrame() {
        frameCounter++;
        snapshots.clear();
        rotationAtTag.clear();
    }

    public static void snapshot(String tag, Matrix4f m, float rotationY) {
        float[] buf = new float[16];
        m.get(buf);
        snapshots.put(tag, buf);
        rotationAtTag.put(tag, rotationY);
        if (frameCounter % LOG_EVERY_N_FRAMES == 0) {
            System.out.printf("[ROT-PROBE][frame %d][%s] rotation.y=%.4f checksum=%.6f%n",
                frameCounter, tag, rotationY, checksum(buf));
        }
    }
    // Add to RotationProbe.java
    public static void trackLondonAngle(
            com.climasim.globe.CityLabelRenderer cityRenderer,
            Matrix4f globeModel, float rotationY) {
        float[] anchor = com.climasim.visualization.ClimateParticleVisualizer.getAnchorLatLon("London");
        if (anchor == null) return;
        double phi = Math.toRadians(90.0 - anchor[0]);
        double theta = Math.toRadians(anchor[1] + 180.0);
        org.joml.Vector4f local = new org.joml.Vector4f(
            (float)(Math.sin(phi) * Math.cos(theta)),
            (float)  Math.cos(phi),
            (float)(Math.sin(phi) * Math.sin(theta)), 1f);
        org.joml.Vector4f anchorWorld4 = globeModel.transform(new org.joml.Vector4f(local));

        org.joml.Vector3f cityWorld = null;
        for (var city : cityRenderer.getCities()) {
            if ("London".equals(city.name)) {
                org.joml.Vector4f cw = new org.joml.Vector4f(
                    city.localPos.x * 1.2f, city.localPos.y * 1.2f, city.localPos.z * 1.2f, 1f);
                globeModel.transform(cw);
                cityWorld = new org.joml.Vector3f(cw.x, cw.y, cw.z);
                break;
            }
        }
        if (cityWorld == null) return;

        org.joml.Vector3f center = new org.joml.Vector3f(globeModel.m30(), globeModel.m31(), globeModel.m32());
        org.joml.Vector3f dirA = new org.joml.Vector3f(anchorWorld4.x, anchorWorld4.y, anchorWorld4.z).sub(center).normalize();
        org.joml.Vector3f dirB = new org.joml.Vector3f(cityWorld).sub(center).normalize();
        float angleDeg = (float) Math.toDegrees(Math.acos(Math.max(-1f, Math.min(1f, dirA.dot(dirB)))));

        if (frameCounter % 30 == 0) {
            System.out.printf("[ANCHOR-ANGLE] rotY=%.4f angleDiffDeg=%.6f%n", rotationY, angleDeg);
            if (angleDeg > 0.01f) System.out.println("  *** REAL ROTATIONAL MISALIGNMENT ***");
        }
    }
    private static float maxDeltaSeen = 0f;
    private static long lastPrintFrame = -1;

    public static void trackLondonDelta(
            com.climasim.visualization.ClimateParticleVisualizer viz,
            com.climasim.globe.CityLabelRenderer cityRenderer,
            Matrix4f globeModel, float rotationY) {

        // Find London particle
        org.joml.Vector3f particleWorld = null;
        for (var p : viz.getActiveParticles()) {
            if ("London".equals(p.location)) {
                org.joml.Vector4f w = globeModel.transform(
                    new org.joml.Vector4f(p.basePosition.x, p.basePosition.y, p.basePosition.z, 1f));
                particleWorld = new org.joml.Vector3f(w.x, w.y, w.z);
                break;
            }
        }
        if (particleWorld == null) return;

        // Find London city label
        org.joml.Vector3f cityWorld = null;
        for (var city : cityRenderer.getCities()) {
            if ("London".equals(city.name)) {
                org.joml.Vector4f w = new org.joml.Vector4f(
                    city.localPos.x * 1.2f, city.localPos.y * 1.2f, city.localPos.z * 1.2f, 1f);
                globeModel.transform(w);
                cityWorld = new org.joml.Vector3f(w.x, w.y, w.z);
                break;
            }
        }
        if (cityWorld == null) return;

        float delta = particleWorld.distance(cityWorld);
        maxDeltaSeen = Math.max(maxDeltaSeen, delta);

        if (frameCounter - lastPrintFrame >= 30) {
            lastPrintFrame = frameCounter;
            System.out.printf("[LONDON-DELTA] frame=%d rotY=%.4f delta=%.6f maxSeen=%.6f%n",
                frameCounter, rotationY, delta, maxDeltaSeen);
            if (delta > 0.001f) {
                System.out.println("  *** NONZERO DELTA — particle and city-label positions have diverged ***");
            }
        }
    }

    private static float checksum(float[] m) {
        float s = 0f;
        for (float v : m) s += v;
        return s;
    }

    /** Call once at the very end of the frame, after every subsystem has snapshotted. */
    public static void endFrameAndCompare() {
        if (snapshots.size() < 2) return;
        String firstTag = null;
        float[] firstMat = null;
        float firstRot = 0f;

        for (Map.Entry<String, float[]> e : snapshots.entrySet()) {
            if (firstMat == null) {
                firstTag = e.getKey();
                firstMat = e.getValue();
                firstRot = rotationAtTag.get(firstTag);
                continue;
            }
            float[] other = e.getValue();
            float maxDiff = 0f;
            for (int i = 0; i < 16; i++)
                maxDiff = Math.max(maxDiff, Math.abs(firstMat[i] - other[i]));

            if (maxDiff > 1e-5f) {
                System.out.println("========================================");
                System.out.println("[ROT-PROBE] *** MATRIX MISMATCH WITHIN FRAME " + frameCounter + " ***");
                System.out.println("  " + firstTag + "  rotation.y=" + firstRot);
                System.out.println("  " + e.getKey() + "  rotation.y=" + rotationAtTag.get(e.getKey()));
                System.out.println("  maxDiff=" + maxDiff);
                System.out.println("========================================");
            }
        }
    }

    public static void checkGLError(String tag) {
        int err;
        while ((err = org.lwjgl.opengl.GL11.glGetError()) != org.lwjgl.opengl.GL11.GL_NO_ERROR) {
            System.out.println("[GL-ERROR][" + tag + "] 0x" + Integer.toHexString(err));
        }
    }
}