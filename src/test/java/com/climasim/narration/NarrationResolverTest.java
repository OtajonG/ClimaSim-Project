package com.climasim.narration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

class NarrationResolverTest {
    private static final Path NARRATION_DIR = Path.of("src", "main", "resources", "narration");
    private static final int[] REPRESENTATIVE_YEARS = {1985, 1995, 2005, 2015, 2023};

    @Test
    void everyRecordedClimateIssueResolvesWithinItsOwnFolder() throws IOException {
        Map<String, String> issues = Map.of(
            "global_warming", "temperature",
            "temperature", "temperature",
            "deforestation", "deforestation",
            "sea_level_rise", "sea_level",
            "co2_emissions", "co2",
            "extreme_weather", "weather",
            "arctic_ice_loss", "arctic_ice",
            "north_pole", "north",
            "south_pole", "south");

        Set<String> discoveredFolders;
        try (Stream<Path> children = Files.list(NARRATION_DIR)) {
            discoveredFolders = children.filter(Files::isDirectory)
                .map(path -> path.getFileName().toString()).collect(Collectors.toSet());
        }
        assertEquals(Set.of("arctic_ice", "co2", "deforestation", "north", "south",
            "sea_level", "temperature", "weather"), discoveredFolders);

        List<Path> audioFiles;
        try (Stream<Path> files = Files.walk(NARRATION_DIR)) {
            audioFiles = files.filter(Files::isRegularFile).toList();
        }
        assertFalse(audioFiles.isEmpty());
        assertTrue(audioFiles.stream().allMatch(path -> path.getFileName().toString()
            .toLowerCase().endsWith(".wav")), "current narration assets are WAV files");

        for (Map.Entry<String, String> issue : issues.entrySet()) {
            for (int year : REPRESENTATIVE_YEARS) {
                var resolved = NarrationController.resolveNarration(issue.getKey(), year, null);
                assertTrue(resolved.isPresent(), issue.getKey() + " should resolve for " + year);
                NarrationController.ResolvedNarration asset = resolved.orElseThrow();
                assertTrue(asset.resourcePath().startsWith("narration/" + issue.getValue() + "/"),
                    issue.getKey() + " resolved to a different issue: " + asset.resourcePath());
                assertNotNull(getClass().getClassLoader().getResource(asset.resourcePath()),
                    "missing classpath audio " + asset.resourcePath());

                boolean hasYear = containsYearRange(issue.getValue(), year);
                assertEquals(hasYear, asset.exactYear(),
                    issue.getKey() + " year-match status for " + year);
            }
        }

        for (String pole : List.of("north", "south")) {
            var pole1979 = NarrationController.resolveNarration(pole, 1979, null).orElseThrow();
            assertTrue(pole1979.exactYear(), pole + " has a dedicated 1979 recording");
            assertTrue(pole1979.resourcePath().endsWith("/1979.wav"));
        }
    }

    @Test
    void issuesWithoutTheirOwnRecordingsDoNotBorrowAnotherIssueAudio() {
        assertTrue(NarrationController.resolveNarration("Ocean Acidification", 2024, null).isEmpty());
        assertTrue(NarrationController.resolveNarration("Country Emissions", 2024, null).isEmpty());
        assertEquals("temperature", NarrationController.normalizeIssueKey("Global Warming"));
        assertEquals("sea_level", NarrationController.normalizeIssueKey("Sea Level Rise"));
    }

    private static boolean containsYearRange(String folder, int year) throws IOException {
        try (Stream<Path> files = Files.list(NARRATION_DIR.resolve(folder))) {
            return files.filter(Files::isRegularFile).anyMatch(path -> {
                String name = path.getFileName().toString().replaceFirst("(?i)\\.wav$", "");
                String[] range = name.split("-");
                try {
                    int start = Integer.parseInt(range[0]);
                    int end = range.length == 1 ? start : Integer.parseInt(range[1]);
                    return year >= start && year <= end;
                } catch (NumberFormatException ignored) {
                    return false;
                }
            });
        }
    }
}
