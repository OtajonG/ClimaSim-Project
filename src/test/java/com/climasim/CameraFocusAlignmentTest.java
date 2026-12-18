package com.climasim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import com.climasim.core.Camera;
import com.climasim.globe.GeoMath;

/** Headless regression checks for geographic camera focus in the explorer views. */
class CameraFocusAlignmentTest {
    private static final float[] VIEW_RADII = { 2.2f, 4.5f }; // Local, Continental
    private static final Location[] LOCATIONS = {
        new Location("Kazakhstan", 48.02, 66.92),
        new Location("London", 51.51, -0.13),
        new Location("Tokyo", 35.68, 139.65),
        new Location("Buenos Aires", -34.60, -58.38)
    };

    @Test
    void localAndContinentalFocusRaysHitSelectedCoordinatesAtZeroAndSpunRotation() {
        // Globe.rotationY is stored in degrees; 1.2 radians is converted to the
        // degree argument used by GeoMath.globeModel and Globe.getModelMatrix().
        float[] spinDegrees = { 0.0f, (float) Math.toDegrees(1.2) };
        for (float spin : spinDegrees) {
            Matrix4f globeModel = GeoMath.globeModel(
                new Vector3f(0.3f, -0.15f, 0.2f), 23.5f, spin, 1.0f);
            for (Location location : LOCATIONS) {
                for (float cameraRadius : VIEW_RADII) {
                    assertFocusRayHits(globeModel, location, cameraRadius, spin);
                }
            }
        }
    }

    private static void assertFocusRayHits(Matrix4f globeModel, Location location,
                                           float cameraRadius, float spinDegrees) {
        Camera camera = new Camera();
        camera.flyToLocation(location.latitude, location.longitude, cameraRadius, globeModel);
        camera.update(null, 3.0f); // Complete the normal three-second fly animation headlessly.

        Vector3f rayOrigin = new Vector3f(camera.getPosition());
        Vector3f rayDirection = camera.getForwardVector();
        Vector3f worldCenter = globeModel.transformPosition(new Vector3f(), new Vector3f());
        Vector3f targetLocal = GeoMath.latLonToPosition(
            location.latitude, location.longitude, GeoMath.EARTH_RADIUS);
        Vector3f targetWorld = globeModel.transformPosition(targetLocal, new Vector3f());

        Vector3f toTarget = new Vector3f(targetWorld).sub(rayOrigin).normalize();
        double rayErrorDegrees = Math.toDegrees(Math.acos(clamp(rayDirection.dot(toTarget), -1.0f, 1.0f)));
        assertTrue(rayErrorDegrees < 0.1,
            location.name + " screen-center ray misses at spin " + spinDegrees
                + " degrees, radius " + cameraRadius + ": " + rayErrorDegrees + " deg");

        // The first ordinary orbit update (also the basis for the first drag
        // frame) must preserve the landed camera position.
        camera.updateCameraMatrices();
        assertTrue(rayOrigin.distance(camera.getPosition()) < 1e-5f,
            location.name + " camera position jumped after focus at spin " + spinDegrees);

        // Verify the ray's nearest intersection with the globe maps back to the
        // selected geographic coordinate after undoing the same model transform.
        Vector3f relativeOrigin = new Vector3f(rayOrigin).sub(worldCenter);
        float b = relativeOrigin.dot(rayDirection);
        float c = relativeOrigin.lengthSquared() - GeoMath.EARTH_RADIUS * GeoMath.EARTH_RADIUS;
        float discriminant = b * b - c;
        assertTrue(discriminant >= 0.0f, location.name + " ray must intersect the globe");
        float t = -b - (float) Math.sqrt(discriminant);
        Vector3f worldHit = new Vector3f(rayOrigin).fma(t, rayDirection);
        Vector3f localHit = new Matrix4f(globeModel).invert()
            .transformPosition(worldHit, new Vector3f());
        double[] hitLatLon = GeoMath.positionToLatLon(localHit);
        assertEquals(location.latitude, hitLatLon[0], 0.1,
            location.name + " latitude at spin " + spinDegrees + " degrees");
        assertEquals(location.longitude, hitLatLon[1], 0.1,
            location.name + " longitude at spin " + spinDegrees + " degrees");
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private record Location(String name, double latitude, double longitude) {}
}
