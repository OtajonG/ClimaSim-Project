package com.climasim.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.climasim.state.AppState;
import com.climasim.state.AppViewMode;
import com.climasim.state.StateManager;

class ViewModeLifecycleTest {
    @Test
    void climateWorkspaceAndParticlesAreStashedAcrossSpaceModes() {
        UIManager ui = UIManager.getInstance();
        StateManager state = StateManager.getInstance();
        ui.setActiveViewMode(AppViewMode.WELCOME);
        state.setState(AppState.WELCOME);
        ui.setActiveViewMode(AppViewMode.GLOBE);

        Map<String, Boolean> layerState = new HashMap<>();
        ui.setParticleLayerCallback((layer, enabled) -> layerState.put(layer, enabled));
        ui.activateClimateIssue("global_warming", "temperature", null);
        state.setState(AppState.DONATION_VIEW);

        ui.setActiveViewMode(AppViewMode.SPACE_JOURNEY);
        assertFalse(ui.isClimateOverlayRenderingEnabled());
        assertTrue(ui.getActivePanelName() == null || "planets".equals(ui.getActivePanelName()));
        assertFalse(layerState.getOrDefault("temperature", false));

        ui.setActiveViewMode(AppViewMode.SATELLITE_KESSLER);
        assertEquals("satellites", ui.getActivePanelName());
        assertFalse(ui.isClimateOverlayRenderingEnabled());
        assertFalse(layerState.getOrDefault("temperature", false));

        ui.returnToGlobe();
        assertTrue(ui.isClimateOverlayRenderingEnabled());
        assertEquals("global_warming", ui.getActivePanelName());
        assertEquals(AppState.DONATION_VIEW, state.getCurrentState());
        assertTrue(layerState.getOrDefault("temperature", false));
        assertFalse("satellites".equals(ui.getActivePanelName()));

        ui.setActiveViewMode(AppViewMode.WELCOME);
        ui.setParticleLayerCallback(null);
    }
}
