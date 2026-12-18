package com.climasim.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PolarIceCameraControllerTest {
    @Test
    void northPoleFocusUsesPositiveLatitude() {
        Camera camera = new Camera();
        PolarIceCameraController controller = new PolarIceCameraController(camera);

        controller.flyToNorthPole();
        controller.update(2.0f);

        assertFalse(controller.isFlying());
        assertEquals(90.0f, camera.getPitch(), 1e-4f);
        assertTrue(camera.getPosition().y > 0.0f, "north focus must place camera above +Y");
    }

    @Test
    void southPoleFocusUsesNegativeLatitude() {
        Camera camera = new Camera();
        PolarIceCameraController controller = new PolarIceCameraController(camera);

        controller.flyToSouthPole();
        controller.update(2.0f);

        assertFalse(controller.isFlying());
        assertEquals(-90.0f, camera.getPitch(), 1e-4f);
        assertTrue(camera.getPosition().y < 0.0f, "south focus must place camera below -Y");
    }
}
