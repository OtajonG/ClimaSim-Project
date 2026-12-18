package com.climasim.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.climasim.globe.Globe;
import com.climasim.state.AppState;
import com.climasim.state.AppViewMode;
import com.climasim.state.StateManager;

class ClimateControlsTest {
    @Test
    void globeModesAndNightSideUpdateRenderStateWithoutAnOpenGLContext() {
        Globe globe = new Globe(false);
        assertFalse(globe.isScientificView());
        globe.setScientificView(true);
        assertTrue(globe.isScientificView());

        globe.setNightSideEnabled(true);
        assertTrue(globe.isNightSideEnabled());
        assertFalse(globe.isExplorerMode());
        globe.setNightSideEnabled(false);
        assertFalse(globe.isNightSideEnabled());
        assertTrue(globe.isExplorerMode());
    }

    @Test
    void exitUsesTheRegisteredWindowCloseCallback() {
        UIManager ui = UIManager.getInstance();
        int[] requests = {0};
        ui.setExitCallback(() -> requests[0]++);
        for (AppViewMode mode : AppViewMode.values()) {
            ui.setActiveViewMode(mode);
            ui.requestExit();
        }
        ui.setActiveViewMode(AppViewMode.WELCOME);
        ui.setExitCallback(null);
        assertEquals(AppViewMode.values().length, requests[0],
            "the same shutdown callback remains reachable in every top-bar view mode");
        assertTrue(ui.getActivePanelName() == null);
    }

    @Test
    void climateIssuePickerOwnsTheLeftRailUntilAnIssueIsSelected() {
        StateManager state = StateManager.getInstance();
        UIManager ui = UIManager.getInstance();
        state.setState(AppState.MAIN_GLOBE);
        ui.openClimateIssuePicker();
        assertEquals(AppState.ISSUE_SELECTION, state.getCurrentState());
        assertEquals("threeview", ui.getActivePanelName());

        state.setState(AppState.WELCOME);
    }
}
