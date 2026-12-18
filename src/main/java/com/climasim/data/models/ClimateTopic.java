package com.climasim.data.models;

public enum ClimateTopic {
    WARMING("Global Warming"),
    DEFORESTATION("Deforestation"),
    SEA_LEVEL("Sea Level Rise"),
    CO2_OCEAN("Ocean Acidification"),
    EXTREME_WEATHER("Extreme Weather"),
    ARCTIC_ICE("Arctic Ice Loss"),
    CO2_EMISSIONS("CO2 Emissions"),
    COUNTRY_EMISSIONS("Country Emissions");

    private final String displayName;
    ClimateTopic(String displayName) { this.displayName = displayName; }
    public String getDisplayName() { return displayName; }
}
