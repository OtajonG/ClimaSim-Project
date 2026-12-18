package com.climasim.data;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.climasim.data.models.ClimateTopic;
import com.climasim.data.models.Solution;

class SolutionIssueIndexTest {
    private static DataManager dataManager;

    @BeforeAll
    static void loadDrawdownData() {
        dataManager = DataManager.getInstance();
        dataManager.initialize();
    }

    @Test
    void climateIssuesResolveToDistinctCuratedSolutionSets() {
        Map<String, Set<String>> issueSets = new LinkedHashMap<>();
        for (String issue : new String[] {
                "Extreme Weather", "Sea Level Rise", "Deforestation",
                "Ocean Acidification", "Global Warming" }) {
            var solutions = dataManager.getSolutionsForIssue(issue);
            assertFalse(solutions.isEmpty(), issue + " should have relevant Drawdown records");
            assertTrue(solutions.size() <= 8, issue + " should use the curated limit");
            assertTrue(solutions.size() < dataManager.getAllSolutions().size(),
                    issue + " must not return the complete solution catalog");
            issueSets.put(issue, solutions.stream().map(Solution::getName).collect(Collectors.toSet()));
        }

        assertNotEquals(issueSets.get("Global Warming"), issueSets.get("Sea Level Rise"));
        assertNotEquals(issueSets.get("Global Warming"), issueSets.get("Deforestation"));
        assertNotEquals(issueSets.get("Global Warming"), issueSets.get("Ocean Acidification"));
        assertNotEquals(issueSets.get("Global Warming"), issueSets.get("Extreme Weather"));

        assertTrue(dataManager.getSolutionsForTopic(ClimateTopic.SEA_LEVEL).stream()
                .allMatch(s -> s.getName().toLowerCase().matches(".*(coastal|mangrove|marsh|seagrass|wetland|seafloor|shoreline).*")));
        assertTrue(dataManager.getSolutionsForTopic(ClimateTopic.DEFORESTATION).stream()
                .allMatch(s -> s.getName().toLowerCase().matches(".*(forest|forestry|agroforestry|tree intercropping|silvopasture).*")));
        assertTrue(dataManager.getSolutionsForTopic(ClimateTopic.EXTREME_WEATHER).stream()
                .allMatch(s -> s.getClimateAdaptationBenefits().stream().anyMatch(b ->
                        b.toLowerCase().matches(".*(extreme weather|flood|drought|wildfire|heat stress).*"))));
        assertTrue(dataManager.getSolutionsForTopic(ClimateTopic.CO2_OCEAN).stream()
                .allMatch(s -> s.getSector().toLowerCase().contains("carbon removal")
                        || s.getName().toLowerCase().matches(".*(ocean alkalinity|coastal|mangrove|seagrass|salt marsh).*")));
        assertTrue(dataManager.getSolutionsForTopic(ClimateTopic.WARMING).stream()
                .allMatch(s -> s.getGhgReductionHigh() > 0
                        && s.getSector().toLowerCase().matches(".*(electricity|transportation|buildings|industry|energy).*")));
    }

    @Test
    void aliasesResolveToTheirClimateIssue() {
        assertTrue(dataManager.resolveClimateTopic("Arctic Ice") == ClimateTopic.ARCTIC_ICE);
        assertTrue(dataManager.resolveClimateTopic("Disasters") == ClimateTopic.EXTREME_WEATHER);
        assertTrue(dataManager.resolveClimateTopic("Ocean pH") == ClimateTopic.CO2_OCEAN);
        assertTrue(dataManager.resolveClimateTopic("CO2") == ClimateTopic.CO2_EMISSIONS);
        assertTrue(dataManager.resolveClimateTopic("Country Emissions") == ClimateTopic.COUNTRY_EMISSIONS);
        assertTrue(dataManager.getSolutionsForIssue("unmapped topic").isEmpty());
    }
}
