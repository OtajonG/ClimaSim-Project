package com.climasim.globe;

import org.joml.Vector3f;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** Geographic coordinates in a right-handed local frame: +Y north, +Z at Greenwich, +X east. */
public final class GeoMath {
    public static final float EARTH_RADIUS = 1.2f;
    public static final int MESH_RINGS = 400;
    public static final int MESH_SECTORS = MESH_RINGS * 2;

    private GeoMath() {}

    public static Vector3f latLonToPosition(double latitudeDeg, double longitudeDeg, float radius) {
        double latitude = Math.toRadians(latitudeDeg);
        double longitude = Math.toRadians(longitudeDeg);
        return new Vector3f(
            radius * (float) (Math.cos(latitude) * Math.sin(longitude)),
            radius * (float) Math.sin(latitude),
            radius * (float) (Math.cos(latitude) * Math.cos(longitude)));
    }

    /** Position at one vertex in Globe.generateTextureBasedSphere's actual grid. */
    public static Vector3f meshVertexPosition(int ring, int sector, int rings, int sectors, float radius) {
        double latitude = 90.0 - 180.0 * ring / rings;
        double longitude = 360.0 * sector / sectors - 180.0;
        return latLonToPosition(latitude, longitude, radius);
    }

    /** Returns {latitude degrees, longitude degrees}; longitude is in [-180, 180). */
    public static double[] positionToLatLon(Vector3f position) {
        double radius = position.length();
        if (radius == 0.0) throw new IllegalArgumentException("Cannot map the origin to lat/lon");
        double latitude = Math.toDegrees(Math.asin(Math.max(-1.0, Math.min(1.0, position.y / radius))));
        double longitude = Math.toDegrees(Math.atan2(position.x, position.z));
        return new double[] { latitude, longitude };
    }

    /** Build the same local-to-world transform used by the Earth draw call. */
    public static Matrix4f globeModel(Vector3f position, float tiltDeg, float spinDeg, float scale) {
        return new Matrix4f().translate(position)
            .rotateZ((float) Math.toRadians(tiltDeg))
            .rotateY((float) Math.toRadians(spinDeg))
            .scale(scale);
    }

    /** Project a world-space point using the CityLabelRenderer's ImGui pixel convention. */
    public static Vector3f projectToScreen(Vector3f world, Matrix4f view, Matrix4f projection,
                                          float displayWidth, float displayHeight) {
        Vector4f clip = new Vector4f(world, 1.0f);
        new Matrix4f(projection).mul(view).transform(clip);
        if (clip.w == 0.0f) return new Vector3f(Float.NaN, Float.NaN, Float.NaN);
        float ndcX = clip.x / clip.w;
        float ndcY = clip.y / clip.w;
        return new Vector3f((ndcX * 0.5f + 0.5f) * displayWidth,
            (1.0f - (ndcY * 0.5f + 0.5f)) * displayHeight, clip.z / clip.w);
    }
}
