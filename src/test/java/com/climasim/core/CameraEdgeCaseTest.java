package com.climasim.core;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

class CameraEdgeCaseTest {
    @Test
    void exactPolesAndAntimeridianProduceFiniteCameraMatrices() {
        for (double latitude : new double[] {-90.0, 90.0}) {
            Camera camera = new Camera();
            camera.flyToLocation(latitude, 180.0, 2.2f, new Matrix4f());
            camera.update(null, 3.0f);
            float[] matrix = camera.getViewMatrix().get(new float[16]);
            for (float value : matrix) assertTrue(Float.isFinite(value), "view matrix must be finite");
            assertTrue(Float.isFinite(camera.getPosition().x));
            assertTrue(Float.isFinite(camera.getPosition().y));
            assertTrue(Float.isFinite(camera.getPosition().z));
        }
    }

    @Test
    void focusAcrossAntimeridianUsesTheShortYawArc() {
        Camera camera = new Camera();
        Matrix4f globe = new Matrix4f();
        camera.flyToLocation(0.0, 179.0, 2.2f, globe);
        camera.update(null, 3.0f);
        float initialYaw = camera.getYaw();

        camera.flyToLocation(0.0, -179.0, 2.2f, globe);
        camera.update(null, 1.5f);
        float midFlightYaw = camera.getYaw();
        assertTrue(Math.abs(midFlightYaw - 180.0f) < 1.0f,
            "mid-flight yaw should cross 180 degrees, got " + midFlightYaw);
        assertTrue(Math.abs(midFlightYaw - initialYaw) < 3.0f,
            "antimeridian focus should rotate about 2 degrees");
    }

    @Test
    void viewSnapshotRestoresGlobePoseAfterTemporaryJourney() {
        Camera camera = new Camera();
        camera.flyToLocation(48.02, 66.92, 2.8f, new Matrix4f());
        camera.update(null, 3.0f);
        Camera.ViewSnapshot snapshot = camera.captureViewSnapshot();
        org.joml.Vector3f expectedPosition = new org.joml.Vector3f(camera.getPosition());
        float expectedYaw = camera.getYaw();

        camera.startBlackHoleJourney();
        camera.restoreViewSnapshot(snapshot);

        assertTrue(camera.getPosition().distance(expectedPosition) < 1.0e-5f);
        assertTrue(Math.abs(camera.getYaw() - expectedYaw) < 1.0e-5f);
        assertTrue(camera.getMode() == Camera.CameraMode.ORBIT);
    }
}
