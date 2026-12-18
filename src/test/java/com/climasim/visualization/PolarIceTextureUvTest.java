package com.climasim.visualization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Vector2f;
import org.junit.jupiter.api.Test;

class PolarIceTextureUvTest {
    @Test
    void northAndSouthMapEastWestToTheirCorrectScreenSides() {
        Vector2f northEast = PolarIceRenderer.geographicToTextureUv(true, 90.0, 1.0f);
        Vector2f northWest = PolarIceRenderer.geographicToTextureUv(true, -90.0, 1.0f);
        Vector2f southEast = PolarIceRenderer.geographicToTextureUv(false, 90.0, 1.0f);
        Vector2f southWest = PolarIceRenderer.geographicToTextureUv(false, -90.0, 1.0f);

        // Viewed from the north, screen-right points toward -X; viewed from the
        // south it points toward +X. East/west therefore use opposite U signs.
        assertTrue(northEast.x < northWest.x);
        assertTrue(southEast.x > southWest.x);
        for (Vector2f uv : new Vector2f[] {northEast, northWest, southEast, southWest}) {
            assertTrue(Float.isFinite(uv.x) && Float.isFinite(uv.y));
            assertTrue(uv.x >= 0.0f && uv.x <= 1.0f);
            assertTrue(uv.y >= 0.0f && uv.y <= 1.0f);
        }
    }

    @Test
    void polarCenterAndPrimeMeridianMatchEachChartOrientation() {
        Vector2f northPole = PolarIceRenderer.geographicToTextureUv(true, 123.0, 0.0f);
        Vector2f southPole = PolarIceRenderer.geographicToTextureUv(false, -73.0, 0.0f);
        Vector2f northGreenwich = PolarIceRenderer.geographicToTextureUv(true, 0.0, 1.0f);
        Vector2f southGreenwich = PolarIceRenderer.geographicToTextureUv(false, 0.0, 1.0f);

        assertEquals(0.5f, northPole.x, 1e-6f);
        assertEquals(0.5f, northPole.y, 1e-6f);
        assertEquals(0.5f, southPole.x, 1e-6f);
        assertEquals(0.5f, southPole.y, 1e-6f);
        assertEquals(1.0f, northGreenwich.y, 1e-6f);
        assertEquals(0.0f, southGreenwich.y, 1e-6f);
    }
}
