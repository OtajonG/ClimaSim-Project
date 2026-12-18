package com.climasim.ui;

import java.util.List;

/** Shared labels and routing keys for the climate issue pickers. */
public record ClimateIssueOption(String label, String panelName, String particleLayer) {
    private static final List<ClimateIssueOption> ALL = List.of(
        new ClimateIssueOption("Global Warming", "global_warming", "temperature"),
        new ClimateIssueOption("CO2 Emissions", "co2", "co2"),
        new ClimateIssueOption("Country Emissions", "emissions", "emissions"),
        new ClimateIssueOption("Sea Level Rise", "sea_level", "sea_level"),
        new ClimateIssueOption("Deforestation", "deforestation", "forest"),
        new ClimateIssueOption("Ocean Acidification", "ocean_acid", "ocean_ph"),
        new ClimateIssueOption("Extreme Weather", "extreme_weather", "disasters"),
        // Arctic and Antarctic temperature hotspots are the available ranked
        // regional proxy for polar amplification in the particle explorer.
        new ClimateIssueOption("Polar Ice / Arctic Ice Loss", "arctic_ice", "temperature")
    );

    public static List<ClimateIssueOption> all() { return ALL; }

    public static ClimateIssueOption forPanel(String panelName) {
        return ALL.stream().filter(option -> option.panelName.equals(panelName)).findFirst().orElse(null);
    }

    public static ClimateIssueOption forLayer(String layerName) {
        return ALL.stream().filter(option -> option.particleLayer != null
            && option.particleLayer.equals(layerName)).findFirst().orElse(null);
    }
}
