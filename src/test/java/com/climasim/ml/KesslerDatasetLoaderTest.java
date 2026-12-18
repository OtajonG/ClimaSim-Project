package com.climasim.ml;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;

class KesslerDatasetLoaderTest {
    @Test
    void streamsAllBundledFilesAndBuildsRealGlobalAnnualAndShellSummaries() {
        KesslerDatasetLoader coldLoader = new KesslerDatasetLoader();
        KesslerDatasetSnapshot snapshot = coldLoader.load();
        assertEquals(7, snapshot.files().size());
        for (String file : KesslerDatasetLoader.FILES) {
            KesslerDatasetSnapshot.FileStats stats = snapshot.files().get(file);
            assertNotNull(stats, file);
            assertTrue(stats.rows() > 0, file + " should contribute parsed rows");
            assertTrue(stats.skippedRows() >= 0, file + " skipped row count must be visible");
        }
        assertTrue(snapshot.files().get("satcat.csv").rows() > 10_000);
        assertTrue(snapshot.files().get("currentcat.tsv").rows() > 50_000);
        assertTrue(snapshot.files().get("launchlog.tsv").rows() > 10_000);
        assertEquals(2025, snapshot.latestCompleteYear());
        assertEquals(2026, snapshot.partialYear());
        assertFalse(snapshot.partialYearNote().isBlank());

        KesslerDatasetSnapshot.YearSummary recent = snapshot.annual().get(snapshot.latestCompleteYear());
        assertNotNull(recent);
        assertTrue(recent.annualLaunches() >= 1_000 && recent.annualLaunches() <= 6_000,
            "World-only yearly launches should be plausible, not multiplied by country rows: "
                + recent.annualLaunches());
        long previous = 0L;
        for (Map.Entry<Integer, KesslerDatasetSnapshot.YearSummary> entry : snapshot.annual().entrySet()) {
            long cumulative = entry.getValue().cumulativeLaunches();
            assertTrue(cumulative >= previous, "cumulative launches must be monotonic at " + entry.getKey());
            previous = cumulative;
        }
        assertTrue(snapshot.files().get("yearly-number-of-objects-launched-into-outer-space.csv").filteredRows() > 0,
            "country rows should be excluded from the world series");
        double shellWeight = snapshot.leoShellBins().stream().mapToDouble(KesslerDatasetSnapshot.ShellBin::share).sum();
        assertTrue(shellWeight > 0.0);
        assertEquals(1.0, shellWeight, 0.01);
        assertFalse(snapshot.shellShares().isEmpty());
        KesslerDatasetLoader cachedLoader = new KesslerDatasetLoader();
        KesslerDatasetSnapshot cached = cachedLoader.load();
        assertSame(snapshot, cached, "identical classpath signature should reuse the immutable parsed snapshot");
        System.out.printf("[KesslerDatasetTest] latestComplete=%d partial=%s coldParse=%dms cachedRequest=%dms rows=%s%n",
            snapshot.latestCompleteYear(), snapshot.partialYear(), snapshot.loadMillis(), cachedLoader.lastRequestMillis(),
            snapshot.files().entrySet().stream().map(e -> e.getKey() + "=" + e.getValue().rows()
                + "/skip" + e.getValue().skippedRows()).toList());
    }
}
