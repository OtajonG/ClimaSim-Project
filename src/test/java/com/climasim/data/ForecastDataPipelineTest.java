package com.climasim.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.climasim.data.models.YearlyClimateData;
import com.climasim.data.models.SeaLevelData;

class ForecastDataPipelineTest {
    private static DataManager data;

    @BeforeAll
    static void initializeData() {
        data = DataManager.getInstance();
        data.initialize();
    }

    @Test
    void temperatureUsesAnnualJDAndOceanPHLoadsFullSeries() {
        assertEquals(1.28, data.getAnnualTemperatureAnomalyForYear(2024), 0.001,
            "2024 annual anomaly should use the J-D column, not January");
        assertEquals(1.28, data.getClimateDataForYear(2024).getTemperatureAnomaly(), 0.001,
            "Yearly climate records should use the annual anomaly source");
        assertEquals(15.28, data.getClimateDataForYear(2024).getGlobalTemperature(), 0.01,
            "Global temperature should use the GISTEMP anomaly baseline");
        assertEquals(251, data.getOceanPHObservationCount(), "pH source should cover 1850-2100");
        assertTrue(data.getOceanPHForYear(1850) > 0.0);
        assertTrue(data.getOceanPHForYear(2100) > 0.0);
    }

    @Test
    void rebuiltYearlyCacheHasNonZeroCurrentAndForecastYears() {
        for (int year : new int[] {2024, 2026, 2050}) {
            YearlyClimateData values = data.getClimateDataForYear(year);
            assertNotNull(values, "Missing deep-dive data for " + year);
            assertTrue(values.getGlobalTemperature() > 0f, "Temperature is zero for " + year);
            assertTrue(values.getCo2Level() > 0f, "CO2 is zero for " + year);
            assertTrue(values.getSeaLevelChange() > 0f, "Sea level is zero for " + year);
            assertTrue(values.getOceanPH() > 0f, "Ocean pH is zero for " + year);
            assertTrue(values.getArcticIceExtent() > 0f, "Arctic ice is zero for " + year);
        }
        assertTrue(data.getSeaLevelMonthlyObservations().size() > 300,
            "Monthly sea level observations should remain available for trend analysis");

        double annualMean2020 = data.getSeaLevelMonthlyObservations().stream()
            .filter(row -> (int) row.decimalYear() == 2020)
            .mapToDouble(DataManager.SeaLevelObservation::millimeters).average().orElseThrow();
        assertEquals(annualMean2020, data.getClimateDataForYear(2020).getSeaLevelChange(), 0.01,
            "Yearly sea-level lookup should use the monthly annual mean");
        SeaLevelData serviceData = new SeaLevelData();
        assertTrue(serviceData.getMonthlyObservations().size() > 300);
    }

    @Test
    void sharedOceanPHSourceIncludesFullHistoricalAndProjectionRange() {
        assertEquals(251, data.getOceanPHObservationCount());
        assertTrue(data.getOceanPHForYear(1850) > 0.0);
        assertTrue(data.getOceanPHForYear(2100) > 0.0);
    }
}
