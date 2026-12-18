package com.climasim.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.climasim.data.models.CountryClimateProfile;

class CountryClimateProfileTest {
    private static DataManager data;

    @BeforeAll
    static void loadSources() {
        data = DataManager.getInstance();
        data.initialize();
    }

    @Test
    void resolvesNationalEmissionsAndLinkedClimateIndicatorsAcrossBoundaryYears() {
        CountryClimateProfile historical = data.getCountryClimateProfile("United States", 1880);
        assertNotNull(historical);
        assertEquals("USA", historical.countryCode());
        assertTrue(Double.isFinite(historical.emissionsMtCo2e()));
        assertEquals(1990, historical.emissionsYear());
        assertTrue(historical.yearNote().contains("1990-2035"));
        assertTrue(historical.indicators().stream().anyMatch(i -> i.issueKey().equals("co2")));
        assertFalse(historical.indicators().stream().anyMatch(i -> i.issueKey().equals("sea_level")),
            "The loaded sea-level series starts in the 1990s; do not invent an 1880 value");

        CountryClimateProfile present = data.getCountryClimateProfile("United States", 2024);
        assertTrue(present.indicators().stream().anyMatch(i -> i.issueKey().equals("sea_level")));

        CountryClimateProfile future = data.getCountryClimateProfile("USA", 2100);
        assertNotNull(future);
        assertEquals("USA", future.countryCode());
        assertTrue(Double.isFinite(future.emissionsMtCo2e()));
        assertEquals(2035, future.emissionsYear());
        assertTrue(future.yearNote().contains("1990-2035"));
        assertFalse(Double.isNaN(future.globalSharePercent()));
    }

    @Test
    void coordinateAwareHotspotResolvesItsParentCountry() {
        CountryClimateProfile profile = data.getCountryClimateProfile("New York", 40.7128f, -74.0060f, 2024);
        assertEquals("USA", profile.countryCode());
        assertTrue(profile.indicators().stream().anyMatch(i -> i.issueKey().equals("global_warming")));
    }
}
