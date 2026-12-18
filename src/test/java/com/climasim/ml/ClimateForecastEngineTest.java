package com.climasim.ml;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeAll;

class ClimateForecastEngineTest {
    private static ClimateForecastEngine engine;

    @BeforeAll
    static void trainModelsOnce() {
        engine = new ClimateForecastEngine();
    }

    @Test
    void forecastsHaveFiniteChronologicalValidationAndIntervals() {
        ClimateForecastEngine.Forecast forecast = engine.forecast(2050,
            ClimateForecastEngine.Scenario.SSP245, 0.0);

        assertEquals(ClimateForecastEngine.Provenance.FORMULA_FALLBACK,
            forecast.estimate(ClimateForecastEngine.Indicator.TEMPERATURE).provenance());
        assertEquals(ClimateForecastEngine.Provenance.SMILE_ML_FORECAST,
            forecast.estimate(ClimateForecastEngine.Indicator.SEA_LEVEL).provenance());
        assertEquals(ClimateForecastEngine.Provenance.SMILE_ML_FORECAST,
            forecast.estimate(ClimateForecastEngine.Indicator.OCEAN_PH).provenance());
        assertEquals(ClimateForecastEngine.Provenance.FORMULA_FALLBACK,
            forecast.estimate(ClimateForecastEngine.Indicator.FOREST).provenance());
        assertEquals(ClimateForecastEngine.Provenance.FORMULA_FALLBACK,
            forecast.estimate(ClimateForecastEngine.Indicator.EXTREME_WEATHER).provenance());

        assertEquals(ClimateForecastEngine.Provenance.SMILE_ML_FORECAST,
            engine.forecast(2025, ClimateForecastEngine.Scenario.SSP245, 0.0)
                .estimate(ClimateForecastEngine.Indicator.CO2).provenance());

        for (ClimateForecastEngine.Indicator indicator : ClimateForecastEngine.Indicator.values()) {
            ClimateForecastEngine.Estimate estimate = forecast.estimate(indicator);
            System.out.printf("[Forecast validation] %s RMSE=%.6f MAE=%.6f%n",
                indicator, estimate.rmse(), estimate.mae());
            assertTrue(Double.isFinite(estimate.value()), indicator + " forecast must be finite");
            assertTrue(Double.isFinite(estimate.rmse()) && estimate.rmse() >= 0.0,
                indicator + " validation RMSE must be finite");
            assertTrue(Double.isFinite(estimate.mae()) && estimate.mae() >= 0.0,
                indicator + " validation MAE must be finite");
            assertTrue(estimate.lowerBound() <= estimate.value(), indicator + " lower bound");
            assertTrue(estimate.value() <= estimate.upperBound(), indicator + " upper bound");
        }
        ClimateForecastEngine.Estimate disaster = forecast.estimate(ClimateForecastEngine.Indicator.EXTREME_WEATHER);
        assertTrue(disaster.value() > 0.0, "EM-DAT disaster history should produce a non-zero fallback forecast");
        assertTrue(disaster.rmse() > 0.0, "The disaster fallback should report its chronological holdout error");
    }

    @Test
    void pathwaysAndMitigationChangeLongRangeForecasts() {
        ClimateForecastEngine.Forecast low = engine.forecast(2050,
            ClimateForecastEngine.Scenario.SSP126, 0.0);
        ClimateForecastEngine.Forecast high = engine.forecast(2050,
            ClimateForecastEngine.Scenario.SSP585, 0.0);
        ClimateForecastEngine.Forecast mitigated = engine.forecast(2050,
            ClimateForecastEngine.Scenario.SSP245, 10.0);
        ClimateForecastEngine.Forecast baseline = engine.forecast(2050,
            ClimateForecastEngine.Scenario.SSP245, 0.0);

        assertFalse(Math.abs(low.estimate(ClimateForecastEngine.Indicator.TEMPERATURE).value()
            - high.estimate(ClimateForecastEngine.Indicator.TEMPERATURE).value()) < 0.05,
            "SSP1-2.6 and SSP5-8.5 should produce distinct 2050 temperatures");
        assertTrue(mitigated.estimate(ClimateForecastEngine.Indicator.CO2).value()
            < engine.forecast(2050, ClimateForecastEngine.Scenario.SSP245, 0.0)
                .estimate(ClimateForecastEngine.Indicator.CO2).value());
        assertTrue(mitigated.estimate(ClimateForecastEngine.Indicator.TEMPERATURE).value()
            < baseline.estimate(ClimateForecastEngine.Indicator.TEMPERATURE).value());
        assertTrue(mitigated.estimate(ClimateForecastEngine.Indicator.SEA_LEVEL).value()
            < baseline.estimate(ClimateForecastEngine.Indicator.SEA_LEVEL).value());
        assertTrue(mitigated.estimate(ClimateForecastEngine.Indicator.OCEAN_PH).value()
            > baseline.estimate(ClimateForecastEngine.Indicator.OCEAN_PH).value());
        assertTrue(mitigated.estimate(ClimateForecastEngine.Indicator.POLAR_ICE).value()
            > baseline.estimate(ClimateForecastEngine.Indicator.POLAR_ICE).value());
    }
}
