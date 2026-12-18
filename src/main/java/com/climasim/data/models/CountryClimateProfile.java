package com.climasim.data.models;

import java.util.List;

/** Country-level emissions and linked climate indicators for one requested year. */
public record CountryClimateProfile(
        String queriedLocation,
        String countryCode,
        String countryName,
        int requestedYear,
        Integer emissionsYear,
        double emissionsMtCo2e,
        double perCapitaTonnesCo2e,
        double globalSharePercent,
        double population,
        String emissionsTrend,
        String yearNote,
        List<ClimateIndicator> indicators) {

    public CountryClimateProfile {
        indicators = indicators == null ? List.of() : List.copyOf(indicators);
    }

    /** scope identifies country/nearby-region measurements versus global context. */
    public record ClimateIndicator(
            String issueKey,
            String issueName,
            String value,
            Integer dataYear,
            String scope) {}
}
