package com.climasim.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;

import com.climasim.data.models.YearlyClimateData;

class ForestCoverAvailabilityTest {
    @Test
    void interpolatesBetweenObservedYearsAndLeavesOutsideYearsUnavailable() {
        Map<Integer, Double> observations = Map.of(
            1990, 4300.0, 2000, 4250.0, 2010, 4200.0, 2020, 4150.0, 2025, 4135.0);

        assertEquals(4275.0, DataManager.interpolateForestCover(observations, 1995), 1e-9);
        assertEquals(4141.0, DataManager.interpolateForestCover(observations, 2023), 1e-9);
        assertNull(DataManager.interpolateForestCover(observations, 1989));
        assertNull(DataManager.interpolateForestCover(observations, 2026));

        YearlyClimateData missing = new YearlyClimateData(1989);
        assertFalse(missing.isGlobalForestCoverAvailable());
        YearlyClimateData observed = new YearlyClimateData(1995);
        observed.setGlobalForestCover(4275.0f);
        observed.setGlobalForestCoverAvailable(true);
        assertTrue(observed.isGlobalForestCoverAvailable());
    }
}
