package com.climasim.globe;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.junit.jupiter.api.Test;

/** Headless checks for the CPU transforms shared with the Earth mesh and labels. */
class GeoAlignmentRegressionTest {
    private static final float[] SPINS = {0, 45, 90, 180, 270, -90};
    private static final CityPoint[] CITIES = {
        new CityPoint("London", 51.5, -0.1, true),
        new CityPoint("Quito", -0.18, -78.5, true),
        new CityPoint("Tokyo", 35.6762, 139.6503, true),
        new CityPoint("Sydney", -33.8688, 151.2093, false),
        new CityPoint("Anchorage", 61.2181, -149.9003, false), // coastal site
        new CityPoint("Antimeridian+", 0, 180, false),
        new CityPoint("Antimeridian-", 0, -180, false)
    };

    @Test
    void geographicAxesUseRightHandedEastLongitudeConvention() {
        Vector3f greenwich = GeoMath.latLonToPosition(0.0, 0.0, 1.0f);
        Vector3f east = GeoMath.latLonToPosition(0.0, 90.0, 1.0f);
        Vector3f west = GeoMath.latLonToPosition(0.0, -90.0, 1.0f);

        assertEquals(0.0f, greenwich.x, 1e-6f);
        assertEquals(0.0f, greenwich.y, 1e-6f);
        assertEquals(1.0f, greenwich.z, 1e-6f);
        assertEquals(1.0f, east.x, 1e-6f);
        assertEquals(0.0f, east.y, 1e-6f);
        assertEquals(0.0f, east.z, 1e-6f);
        assertEquals(-1.0f, west.x, 1e-6f);
        assertEquals(0.0f, west.y, 1e-6f);
        assertEquals(0.0f, west.z, 1e-6f);

        double[] eastLatLon = GeoMath.positionToLatLon(east);
        assertEquals(0.0, eastLatLon[0], 1e-5);
        assertEquals(90.0, eastLatLon[1], 1e-5);
        double[] roundTrip = GeoMath.positionToLatLon(
            GeoMath.latLonToPosition(37.25, -122.1, 3.0f));
        assertEquals(37.25, roundTrip[0], 1e-5);
        assertEquals(-122.1, roundTrip[1], 1e-5);

        Vector3f spunGreenwich = GeoMath.globeModel(new Vector3f(), 0.0f, 90.0f, 1.0f)
            .transformPosition(greenwich, new Vector3f());
        assertEquals(1.0f, spunGreenwich.x, 1e-6f);
        assertEquals(0.0f, spunGreenwich.z, 1e-6f);

        int ring = GeoMath.MESH_RINGS / 2;
        int sector = GeoMath.MESH_SECTORS / 2;
        Vector3f topLeft = GeoMath.meshVertexPosition(ring, sector,
            GeoMath.MESH_RINGS, GeoMath.MESH_SECTORS, 1.0f);
        Vector3f bottomLeft = GeoMath.meshVertexPosition(ring + 1, sector,
            GeoMath.MESH_RINGS, GeoMath.MESH_SECTORS, 1.0f);
        Vector3f topRight = GeoMath.meshVertexPosition(ring, sector + 1,
            GeoMath.MESH_RINGS, GeoMath.MESH_SECTORS, 1.0f);
        Vector3f faceNormal = new Vector3f(bottomLeft).sub(topLeft)
            .cross(new Vector3f(topRight).sub(topLeft));
        Vector3f centroid = new Vector3f(topLeft).add(bottomLeft).add(topRight).div(3.0f);
        assertTrue(faceNormal.dot(centroid) > 0.0f,
            "(topLeft, bottomLeft, topRight) must face outward on the +Z hemisphere");
    }

    @Test
    void geographicAnchorMatchesEarthTransformAndScreenProjection() {
        Matrix4f view = new Matrix4f().lookAt(new Vector3f(0, 0, 6), new Vector3f(), new Vector3f(0, 1, 0));
        Matrix4f projection = new Matrix4f().perspective((float) Math.toRadians(45), 16f / 9f, 0.1f, 100f);
        System.out.println("ALIGNMENT city spin tilt worldDelta screenDelta nearestGridDelta");

        for (CityPoint city : CITIES) for (float spin : SPINS) for (boolean tilt : new boolean[]{false, true}) {
            CityLabelRenderer.City label = new CityLabelRenderer.City(
                city.name, (float) city.lat, (float) city.lon, 1);
            Vector3f labelLocal = new Vector3f(label.localPos).mul(GeoMath.EARTH_RADIUS);
            // The mesh vertex function and the label constructor share GeoMath's parametric mapping.
            Vector3f meshContinuous = GeoMath.latLonToPosition(city.lat, city.lon, GeoMath.EARTH_RADIUS);
            Matrix4f earthModel = GeoMath.globeModel(new Vector3f(), tilt ? 23.5f : 0f, spin, 1f);
            Vector3f earthWorld = earthModel.transformPosition(meshContinuous, new Vector3f());
            Vector3f labelWorld = earthModel.transformPosition(labelLocal, new Vector3f());
            Vector3f earthScreen = GeoMath.projectToScreen(earthWorld, view, projection, 1920, 1080);
            Vector3f labelScreen = GeoMath.projectToScreen(labelWorld, view, projection, 1920, 1080);
            float worldDelta = earthWorld.distance(labelWorld);
            float screenDelta = (float) Math.hypot(earthScreen.x - labelScreen.x, earthScreen.y - labelScreen.y);
            float nearestGridDelta = nearestMeshVertexDelta(city.lat, city.lon);
            System.out.printf("%-15s %6.0f %5s %.8f %.6f %.6f%n", city.name, spin, tilt,
                worldDelta, screenDelta, nearestGridDelta);
            assertTrue(worldDelta <= 1e-3f, city.name + " world alignment");
            assertTrue(screenDelta <= 0.5f, city.name + " screen alignment");
            // The nearest tessellated vertex is quantized; it cannot satisfy the exact-anchor tolerance.
            assertTrue(nearestGridDelta < 0.01f, city.name + " mesh grid quantization bound");
        }
    }

    @Test
    void projectedLabelRayPicksBackToTheSameGeographicPoint() throws Exception {
        BufferedImage specular = ImageIO.read(new File("src/main/resources/textures/earth_specular.jpg"));
        int waterSamples = 0;
        int inlandSamples = 0;
        int firstSpinWater = -1;
        for (float spin : SPINS) {
            int spinWater = 0;
            int spinInland = 0;
            for (CityPoint city : CITIES) {
                CityLabelRenderer.City label = new CityLabelRenderer.City(
                    city.name, (float) city.lat, (float) city.lon, 1);
                Vector3f local = new Vector3f(label.localPos).mul(GeoMath.EARTH_RADIUS);
                Matrix4f model = GeoMath.globeModel(new Vector3f(), 23.5f, spin, 1f);
                Vector3f world = model.transformPosition(local, new Vector3f());
                Vector3f normal = new Vector3f(world).normalize();
                Vector3f camera = new Vector3f(normal).mul(6f);
                Matrix4f view = new Matrix4f().lookAt(camera, new Vector3f(), new Vector3f(0, 1, 0));
                Matrix4f projection = new Matrix4f().perspective((float) Math.toRadians(45), 16f / 9f, 0.1f, 100f);
                Vector3f screen = GeoMath.projectToScreen(world, view, projection, 1920, 1080);

                Vector4f near = new Vector4f(screen.x / 1920f * 2f - 1f,
                    1f - screen.y / 1080f * 2f, -1f, 1f);
                Vector4f far = new Vector4f(near.x, near.y, 1f, 1f);
                Matrix4f inverseViewProjection = new Matrix4f(projection).mul(view).invert();
                inverseViewProjection.transform(near).div(near.w);
                inverseViewProjection.transform(far).div(far.w);
                Vector3f rayOrigin = camera;
                Vector3f rayDirection = new Vector3f(far.x - near.x, far.y - near.y, far.z - near.z).normalize();
                float b = 2f * rayOrigin.dot(rayDirection);
                float c = rayOrigin.lengthSquared() - GeoMath.EARTH_RADIUS * GeoMath.EARTH_RADIUS;
                float discriminant = b * b - 4f * c;
                assertTrue(discriminant >= 0f, "label ray intersects globe: " + city.name);
                float t = (-b - (float) Math.sqrt(discriminant)) * 0.5f;
                Vector3f hitWorld = new Vector3f(rayOrigin).fma(t, rayDirection);
                Vector3f hitLocal = model.invert(new Matrix4f()).transformPosition(hitWorld, new Vector3f());
                double[] hitLatLon = GeoMath.positionToLatLon(hitLocal);
                double lonError = Math.abs(normalizeLongitude(hitLatLon[1] - city.lon));
                double latError = Math.abs(hitLatLon[0] - city.lat);
                assertTrue(latError < 1e-3 && lonError < 1e-3,
                    city.name + " ray pick mismatch lat=" + latError + " lon=" + lonError);

                if (city.inland) {
                    int px = Math.min(specular.getWidth() - 1,
                        Math.max(0, (int) ((city.lon + 180.0) / 360.0 * specular.getWidth())));
                    int py = Math.min(specular.getHeight() - 1,
                        Math.max(0, (int) ((90.0 - city.lat) / 180.0 * specular.getHeight())));
                    int rgb = specular.getRGB(px, py);
                    int redMask = (rgb >> 16) & 255;
                    if (spin == SPINS[0])
                        System.out.printf("SPECULAR city=%s texel=(%d,%d) red=%d water=%s%n",
                            city.name, px, py, redMask, redMask > 127);
                    inlandSamples++;
                    spinInland++;
                    if (redMask > 127) {
                        waterSamples++;
                        spinWater++;
                    }
                }
            }
            System.out.printf("RAY-PICK spin=%6.0f: geographic deltas < 0.001 deg for all %d labels; inland-on-water=%d/%d (%.2f%%)%n",
                spin, CITIES.length, spinWater, spinInland, 100.0 * spinWater / Math.max(1, spinInland));
            if (firstSpinWater < 0) firstSpinWater = spinWater;
            else assertEquals(firstSpinWater, spinWater, "fixed texture sample rate must not vary with globe spin");
        }
        System.out.printf("SPECULAR inland water samples: %d/%d (%.2f%%)%n", waterSamples, inlandSamples,
            100.0 * waterSamples / Math.max(1, inlandSamples));
    }

    private static float nearestMeshVertexDelta(double latitude, double longitude) {
        int ring0 = (int) Math.round((90.0 - latitude) / 180.0 * GeoMath.MESH_RINGS);
        int sector0 = (int) Math.round((longitude + 180.0) / 360.0 * GeoMath.MESH_SECTORS);
        Vector3f target = GeoMath.latLonToPosition(latitude, longitude, GeoMath.EARTH_RADIUS);
        float min = Float.POSITIVE_INFINITY;
        for (int r = Math.max(0, ring0 - 1); r <= Math.min(GeoMath.MESH_RINGS, ring0 + 1); r++) {
            for (int s = Math.max(0, sector0 - 1); s <= Math.min(GeoMath.MESH_SECTORS, sector0 + 1); s++) {
                min = Math.min(min, target.distance(GeoMath.meshVertexPosition(
                    r, s, GeoMath.MESH_RINGS, GeoMath.MESH_SECTORS, GeoMath.EARTH_RADIUS)));
            }
        }
        return min;
    }

    private static double normalizeLongitude(double longitude) {
        return ((longitude + 180.0) % 360.0 + 360.0) % 360.0 - 180.0;
    }

    private record CityPoint(String name, double lat, double lon, boolean inland) {}
}
