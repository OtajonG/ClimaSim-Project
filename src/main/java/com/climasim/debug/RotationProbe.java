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

    public static long currentFrame() { return frameCounter; }

    public static void markStage(String stage) {
        if (Boolean.getBoolean("climasim.debug.matrixTrace")) {
            long stageFrame = stage.startsWith("update-") ? frameCounter + 1 : frameCounter;
            System.out.printf("[MATRIX-TRACE][frame %d] stage=%s%n", stageFrame, stage);
        }
    }

    public static void snapshot(String tag, Matrix4f m, float rotationY) {
        float[] buf = new float[16];
        m.get(buf);
        snapshots.put(tag, buf);
        rotationAtTag.put(tag, rotationY);
        if (Boolean.getBoolean("climasim.debug.matrixTrace")
                && ("earth-upload".equals(tag) || "city-labels".equals(tag))) {
            System.out.printf("[MATRIX-TRACE][frame %d] %s rotationY=%.6f floats=%s%n",
                frameCounter, tag, rotationY, java.util.Arrays.toString(buf));
        }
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
        org.joml.Vector3f anchorPosition = com.climasim.globe.GeoMath.latLonToPosition(
            anchor[0], anchor[1], 1.0f);
        org.joml.Vector4f local = new org.joml.Vector4f(anchorPosition, 1f);
        org.joml.Vector4f anchorWorld4 = globeModel.transform(new org.joml.Vector4f(local));

        org.joml.Vector3f cityWorld = null;
        for (var city : cityRenderer.getCities()) {
            if ("London".equals(city.name)) {
                org.joml.Vector4f cw = new org.joml.Vector4f(
                    city.localPos.x * com.climasim.globe.GeoMath.EARTH_RADIUS,
                    city.localPos.y * com.climasim.globe.GeoMath.EARTH_RADIUS,
                    city.localPos.z * com.climasim.globe.GeoMath.EARTH_RADIUS, 1f);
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

        // A location has many particles, and each layer deliberately jitters its
        // coordinates. Validate the particle's stored anchor against the exact
        // lat/lon used to create it; comparing it directly with the fixed city
        // label measures that intentional jitter, not matrix/rotation drift.
        com.climasim.visualization.ClimateParticleVisualizer.DataParticle londonParticle = null;
        for (var p : viz.getActiveParticles()) {
            if ("London".equals(p.location)) {
                londonParticle = p;
                break;
            }
        }
        if (londonParticle == null) return;

        com.climasim.globe.CityLabelRenderer.City londonCity = null;
        for (var city : cityRenderer.getCities()) {
            if ("London".equals(city.name)) {
                londonCity = city;
                break;
            }
        }
        if (londonCity == null) return;

        float particleRadius = londonParticle.basePosition.length();
        org.joml.Vector3f expectedLocal = com.climasim.globe.GeoMath.latLonToPosition(
            londonParticle.lat, londonParticle.lon, particleRadius);
        org.joml.Vector3f actualWorld = globeModel.transformPosition(londonParticle.basePosition, new org.joml.Vector3f());
        org.joml.Vector3f expectedWorld = globeModel.transformPosition(expectedLocal, new org.joml.Vector3f());
        float delta = actualWorld.distance(expectedWorld);

        org.joml.Vector3f particleDirection = new org.joml.Vector3f(actualWorld)
            .sub(globeModel.m30(), globeModel.m31(), globeModel.m32()).normalize();
        org.joml.Vector3f cityLocal = new org.joml.Vector3f(londonCity.localPos)
            .mul(com.climasim.globe.GeoMath.EARTH_RADIUS);
        org.joml.Vector3f cityWorld = globeModel.transformPosition(cityLocal, new org.joml.Vector3f());
        org.joml.Vector3f cityDirection = cityWorld
            .sub(globeModel.m30(), globeModel.m31(), globeModel.m32()).normalize();
        float geographicOffset = particleDirection.distance(cityDirection);

        org.joml.Vector3f markerWorld = globeModel.transformPosition(londonParticle.position, new org.joml.Vector3f());
        float markerLabelSeparation = markerWorld.distance(actualWorld);
        maxDeltaSeen = Math.max(maxDeltaSeen, delta);

        if (frameCounter - lastPrintFrame >= 30) {
            lastPrintFrame = frameCounter;
            System.out.printf("[LONDON-DELTA] frame=%d rotY=%.4f delta=%.6f maxSeen=%.6f layer=%s particleLatLon=(%.5f,%.5f) cityLatLon=(%.5f,%.5f) particleCityChord=%.6f markerLabelSeparation=%.6f%n",
                frameCounter, rotationY, delta, maxDeltaSeen, londonParticle.dataType,
                londonParticle.lat, londonParticle.lon, londonCity.lat, londonCity.lon,
                geographicOffset, markerLabelSeparation);
            if (delta > 0.001f) {
                System.out.println("  *** PARTICLE ANCHOR DOES NOT MATCH ITS STORED LAT/LON ***");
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
            boolean bitIdentical = true;
            for (int i = 0; i < 16; i++) {
                maxDiff = Math.max(maxDiff, Math.abs(firstMat[i] - other[i]));
                bitIdentical &= Float.floatToIntBits(firstMat[i]) == Float.floatToIntBits(other[i]);
            }

            if (("earth-upload".equals(firstTag) && "city-labels".equals(e.getKey())
                    || "city-labels".equals(firstTag) && "earth-upload".equals(e.getKey()))
                    && !bitIdentical) {
                System.out.println("[ROT-PROBE] earth-upload and city-labels are not bit-identical on frame "
                    + frameCounter + " (maxDiff=" + maxDiff + ")");
            }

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
