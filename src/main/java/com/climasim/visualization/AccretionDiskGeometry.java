package com.climasim.visualization;

/** Pure CPU geometry helpers shared by the black-hole renderer and headless tests. */
public final class AccretionDiskGeometry {
    public static final int FLOATS_PER_VERTEX = 8; // position, normal, UV

    private AccretionDiskGeometry() {}

    /**
     * Creates a complete, slightly tilted annulus. Vertex layout is xyz, normal xyz,
     * radial UV, angular UV. The tilt gives the projected disk visible extent on
     * both sides of the equatorial line even when the camera approaches edge-on.
     */
    public static float[] createVertices(float innerRadius, float outerRadius,
                                         int angularSegments, float tiltRadians) {
        if (angularSegments < 3) throw new IllegalArgumentException("angularSegments must be >= 3");
        if (!(innerRadius > 0.0f) || !(outerRadius > innerRadius))
            throw new IllegalArgumentException("radii must satisfy 0 < innerRadius < outerRadius");

        float sinTilt = (float) Math.sin(tiltRadians);
        float cosTilt = (float) Math.cos(tiltRadians);
        float[] vertices = new float[(angularSegments + 1) * 2 * FLOATS_PER_VERTEX];
        int offset = 0;
        for (int i = 0; i <= angularSegments; i++) {
            float v = (float) i / angularSegments;
            double angle = Math.PI * 2.0 * v;
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);
            for (int radial = 0; radial <= 1; radial++) {
                float radius = radial == 0 ? innerRadius : outerRadius;
                vertices[offset++] = radius * cos;
                vertices[offset++] = -radius * sin * sinTilt;
                vertices[offset++] = radius * sin * cosTilt;
                vertices[offset++] = 0.0f;
                vertices[offset++] = cosTilt;
                vertices[offset++] = sinTilt;
                vertices[offset++] = (float) radial;
                vertices[offset++] = v;
            }
        }
        return vertices;
    }

    public static int[] createIndices(int angularSegments) {
        if (angularSegments < 3) throw new IllegalArgumentException("angularSegments must be >= 3");
        int[] indices = new int[angularSegments * 6];
        int offset = 0;
        for (int i = 0; i < angularSegments; i++) {
            int inner = i * 2;
            int outer = inner + 1;
            int nextInner = inner + 2;
            int nextOuter = inner + 3;
            indices[offset++] = inner;
            indices[offset++] = nextInner;
            indices[offset++] = outer;
            indices[offset++] = outer;
            indices[offset++] = nextOuter;
            indices[offset++] = nextInner;
        }
        return indices;
    }
}
