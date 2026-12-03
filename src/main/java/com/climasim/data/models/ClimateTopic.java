package com.climasim.data.models;

public enum ClimateTopic {
    WARMING("Global Warming"),
    DEFORESTATION("Deforestation"),
    SEA_LEVEL("Sea Level Rise"),
    CO2_OCEAN("CO2 & Ocean Acidification"),
    EXTREME_WEATHER("Extreme Weather"),
    ARCTIC_ICE("Arctic Ice Loss");

    private final String displayName;
    ClimateTopic(String displayName) { this.displayName = displayName; }
    public String getDisplayName() { return displayName; }
}