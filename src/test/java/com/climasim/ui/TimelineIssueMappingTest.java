package com.climasim.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.climasim.ml.ClimateForecastEngine;

class TimelineIssueMappingTest {
    @Test
    void oceanAcidificationUsesOceanPHIndicator() {
        assertEquals(ClimateForecastEngine.Indicator.OCEAN_PH,
            TimelineSimulationPanel.indicatorForLayer("ocean_acid"));
        assertEquals(ClimateForecastEngine.Indicator.OCEAN_PH,
            TimelineSimulationPanel.indicatorForLayer("ocean_ph"));
        assertEquals(ClimateForecastEngine.Indicator.CO2,
            TimelineSimulationPanel.indicatorForLayer("co2"));
    }
}
