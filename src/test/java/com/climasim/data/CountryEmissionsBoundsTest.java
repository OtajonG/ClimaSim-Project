package com.climasim.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.climasim.data.models.CountryEmissions;

class CountryEmissionsBoundsTest {
    @Test
    void unsupportedTimelineYearsReturnUnavailableValues() {
        CountryEmissions country = new CountryEmissions("AAA", "Testland");
        country.addEmission("Historical", 1990, 100.0);
        country.addEmission("Current Policy, Max", 2035, 110.0);
        country.addEmission("Current Policy, Min", 2035, 90.0);

        assertEquals(100.0, country.getEmissionForYear(1990));
        assertEquals(100.0, country.getEmissionForYear(2035));
        assertFalse(Double.isFinite(country.getEmissionForYear(1989)));
        assertFalse(Double.isFinite(country.getEmissionForYear(2036)));
        assertTrue(CountryEmissions.isYearSupported(1990));
        assertFalse(CountryEmissions.isYearSupported(2100));
    }
}
