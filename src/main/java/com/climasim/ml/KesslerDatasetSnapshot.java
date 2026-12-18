package com.climasim.ml;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

/** Immutable, compact summary of the real orbital catalogs and annual series. */
public record KesslerDatasetSnapshot(
        Map<String, FileStats> files,
        NavigableMap<Integer, YearSummary> annual,
        List<ShellBin> leoShellBins,
        Map<String, Double> shellShares,
        Map<String, Double> inclinationBandWeights,
        Map<String, Double> annualDecayRatiosByAltitude,
        int latestCompleteYear,
        Integer partialYear,
        String partialYearNote,
        long currentCatalogObjects,
        long currentPayloads,
        long currentRocketBodies,
        long currentDebris,
        double empiricalLaunchGrowthRate,
        long loadMillis,
        String provenance,
        boolean syntheticFallback) {

    public KesslerDatasetSnapshot {
        files = Collections.unmodifiableMap(Map.copyOf(files));
        annual = Collections.unmodifiableNavigableMap(new TreeMap<>(annual));
        leoShellBins = List.copyOf(leoShellBins);
        shellShares = Map.copyOf(shellShares);
        inclinationBandWeights = Map.copyOf(inclinationBandWeights);
        annualDecayRatiosByAltitude = Map.copyOf(annualDecayRatiosByAltitude);
        partialYearNote = partialYearNote == null ? "" : partialYearNote;
        provenance = provenance == null ? "" : provenance;
    }

    public record FileStats(String file, long rows, long skippedRows, long filteredRows,
                            int earliestYear, int latestYear, String note) {
        public FileStats {
            note = note == null ? "" : note;
        }
    }

    public record YearSummary(int year, long annualLaunches, long cumulativeLaunches,
                              long activeObjects, long decays,
                              long lowEarthTrackedObjects, long lowEarthPayloads,
                              long lowEarthRocketBodies, long lowEarthDebris,
                              long meoObjects, long geoObjects, long heoObjects) {}

    public record ShellBin(String name, int minAltitudeKm, int maxAltitudeKm,
                           long total, long payloads, long rocketBodies, long debris,
                           double share, double meanInclinationDegrees) {}
}
