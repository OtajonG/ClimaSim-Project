package com.climasim.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.climasim.data.DataManager;
import com.climasim.data.models.Solution;
import com.climasim.ml.ClimateForecastEngine;

class ClimateModelMitigationTest {
    @Test
    void nonFiniteMitigationIsIgnoredAndAllSolutionsStayPhysicallyBounded() {
        assertEquals(0.0, ClimateForecastEngine.sanitizeAnnualMitigationGt(Double.NaN));
        assertEquals(0.0, ClimateForecastEngine.sanitizeAnnualMitigationGt(Double.POSITIVE_INFINITY));
        assertEquals(0.0, ClimateForecastEngine.sanitizeAnnualMitigationGt(Double.NEGATIVE_INFINITY));
        assertEquals(50.0, ClimateForecastEngine.sanitizeAnnualMitigationGt(1000.0));

        DataManager data = DataManager.getInstance();
        data.initialize();
        Map<String, Solution> solutions = data.getAllSolutions().stream()
            .collect(Collectors.toMap(Solution::getName, solution -> solution,
                (first, duplicate) -> first, LinkedHashMap::new));
        assertEquals(142, solutions.size(), "stress case should activate every loaded solution");
        Set<String> allActive = Set.copyOf(solutions.keySet());
        double mitigation = ClimateModel.calculateAnnualMitigation(allActive, solutions::get);
        assertTrue(Double.isFinite(mitigation) && mitigation >= 0.0 && mitigation <= 50.0);

        ClimateForecastEngine engine = new ClimateForecastEngine();
        for (ClimateForecastEngine.Scenario scenario : ClimateForecastEngine.Scenario.values()) {
            ClimateForecastEngine.Forecast forecast = engine.forecast(2100, scenario, mitigation);
            assertTrue(forecast.annualMitigationGt() >= 0.0 && forecast.annualMitigationGt() <= 50.0);
            assertTrue(Double.isFinite(forecast.temperatureMitigationDelta()));
            assertTrue(Double.isFinite(forecast.co2MitigationDelta()));
            assertBounded(forecast, ClimateForecastEngine.Indicator.CO2, 0.0, 2000.0);
            assertBounded(forecast, ClimateForecastEngine.Indicator.TEMPERATURE, -2.0, 10.0);
            assertBounded(forecast, ClimateForecastEngine.Indicator.OCEAN_PH, 0.0, 14.0);
            assertBounded(forecast, ClimateForecastEngine.Indicator.POLAR_ICE, 0.0, 100.0);
            assertBounded(forecast, ClimateForecastEngine.Indicator.POLAR_ICE_SOUTH, 0.0, 100.0);
        }
    }

    private static void assertBounded(ClimateForecastEngine.Forecast forecast,
                                      ClimateForecastEngine.Indicator indicator,
                                      double minimum, double maximum) {
        double value = forecast.estimate(indicator).value();
        assertTrue(Double.isFinite(value), indicator + " must stay finite");
        assertTrue(value >= minimum && value <= maximum,
            indicator + " outside expected physical bounds: " + value);
    }
}
