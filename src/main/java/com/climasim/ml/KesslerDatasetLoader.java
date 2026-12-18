package com.climasim.ml;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URL;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.function.Consumer;

/** Streaming parsers for the bundled SATCAT, GCAT, and OWID orbital datasets. */
public final class KesslerDatasetLoader {
    public static final String RESOURCE_ROOT = "/data/kessler/";
    public static final String PROVENANCE =
        "Real Catalogs (CelesTrak SATCAT, GCAT, OWID/US Space Force/UNOOSA)";

    public static final List<String> FILES = List.of(
        "satcat.csv", "currentcat.tsv", "launchlog.tsv", "low-earth-orbits-objects.csv",
        "space-objects-by-orbit.csv", "yearly-number-of-objects-launched-into-outer-space.csv",
        "cumulative-number-of-objects-launched-into-outer-space.csv");

    private static final String[] ALTITUDE_BINS = {"<450 km", "450-650 km", "650-850 km",
        "850-1200 km", "1200-2000 km"};
    private static final int[] BIN_EDGES = {0, 450, 650, 850, 1200, 2000};
    private static final String MISSING = "-";
    private static final ConcurrentMap<String, CompletableFuture<KesslerDatasetSnapshot>> SNAPSHOT_CACHE =
        new ConcurrentHashMap<>();

    private final ClassLoader classLoader;
    private volatile long lastRequestMillis;

    public KesslerDatasetLoader() { this(Thread.currentThread().getContextClassLoader()); }

    public KesslerDatasetLoader(ClassLoader classLoader) {
        this.classLoader = classLoader == null ? KesslerDatasetLoader.class.getClassLoader() : classLoader;
    }

    public KesslerDatasetSnapshot load() {
        long started = System.nanoTime();
        String signature = classpathSignature();
        if (signature == null) {
            KesslerDatasetSnapshot snapshot = parseSnapshot();
            lastRequestMillis = elapsedMillis(started);
            return snapshot;
        }
        CompletableFuture<KesslerDatasetSnapshot> candidate = new CompletableFuture<>();
        CompletableFuture<KesslerDatasetSnapshot> existing = SNAPSHOT_CACHE.putIfAbsent(signature, candidate);
        if (existing == null) {
            try {
                KesslerDatasetSnapshot snapshot = parseSnapshot();
                candidate.complete(snapshot);
                lastRequestMillis = elapsedMillis(started);
                return snapshot;
            } catch (RuntimeException failure) {
                SNAPSHOT_CACHE.remove(signature, candidate);
                candidate.completeExceptionally(failure);
                lastRequestMillis = elapsedMillis(started);
                throw failure;
            }
        }
        try {
            KesslerDatasetSnapshot snapshot = existing.join();
            lastRequestMillis = elapsedMillis(started);
            return snapshot;
        } catch (CompletionException failure) {
            lastRequestMillis = elapsedMillis(started);
            Throwable cause = failure.getCause();
            if (cause instanceof RuntimeException runtime) throw runtime;
            throw failure;
        }
    }

    /** Time spent on this call; cached calls are typically below one millisecond. */
    public long lastRequestMillis() { return lastRequestMillis; }

    static void clearCacheForTests() { SNAPSHOT_CACHE.clear(); }

    private KesslerDatasetSnapshot parseSnapshot() {
        long started = System.nanoTime();
        Builder data = new Builder();
        parseSatcat(data);
        parseCurrentcat(data);
        parseLaunchLog(data);
        parseLowEarth(data);
        parseOrbitCounts(data);
        parseWorldSeries(data, "yearly-number-of-objects-launched-into-outer-space.csv", false);
        parseWorldSeries(data, "cumulative-number-of-objects-launched-into-outer-space.csv", true);
        return data.build(elapsedMillis(started));
    }

    private static long elapsedMillis(long started) {
        return Math.max(0L, (System.nanoTime() - started) / 1_000_000L);
    }

    private String classpathSignature() {
        StringBuilder signature = new StringBuilder();
        for (String file : FILES) {
            String resource = RESOURCE_ROOT.substring(1) + file;
            URL url = classLoader.getResource(resource);
            if (url == null) return null;
            try {
                URLConnection connection = url.openConnection();
                connection.setUseCaches(true);
                signature.append(url.toExternalForm()).append('|')
                    .append(connection.getLastModified()).append('|')
                    .append(connection.getContentLengthLong()).append(';');
            } catch (IOException failure) {
                signature.append(url.toExternalForm()).append("|unknown;");
            }
        }
        return signature.toString();
    }

    private void parseSatcat(Builder b) {
        readCsv(b, "satcat.csv", rows -> {
            Map<String, Integer> h = rows.header;
            String launch = field(rows.cells, h, "LAUNCH_DATE");
            String decay = field(rows.cells, h, "DECAY_DATE");
            int launchYear = year(launch);
            int decayYear = year(decay);
            String type = field(rows.cells, h, "OBJECT_TYPE");
            String status = field(rows.cells, h, "OPS_STATUS_CODE");
            double perigee = number(field(rows.cells, h, "PERIGEE"));
            double apogee = number(field(rows.cells, h, "APOGEE"));
            double inclination = number(field(rows.cells, h, "INCLINATION"));
            int objectYear = launchYear > 0 ? launchYear : decayYear;
            if (objectYear > 0) b.noteYear("satcat.csv", objectYear);
            if (launchYear > 0) {
                b.launchedByYear.merge(launchYear, 1L, Long::sum);
                String altitudeBin = altitudeBin(meanAltitude(perigee, apogee));
                if (altitudeBin != null) {
                    double exposureYears = Math.max(1.0, (decayYear > 0 ? decayYear : b.snapshotYear) - launchYear);
                    b.exposureYears.merge(altitudeBin, exposureYears, Double::sum);
                    if (decayYear > 0 && decayYear <= b.snapshotYear)
                        b.decayedByAltitude.merge(altitudeBin, 1L, Long::sum);
                }
            }
            if (decayYear > 0) {
                b.decaysByYear.merge(decayYear, 1L, Long::sum);
                b.noteYear("satcat.csv", decayYear);
            }

            boolean onOrbit = decayYear == 0 && !status.equalsIgnoreCase("D");
            if (!onOrbit) return;
            b.currentCatalogObjects++;
            String category = objectCategory(type);
            if (category.equals("payload")) b.currentPayloads++;
            else if (category.equals("rocket body")) b.currentRocketBodies++;
            else if (category.equals("debris")) b.currentDebris++;
            String regime = orbitRegime(perigee, apogee, field(rows.cells, h, "ORBIT_TYPE"));
            if (regime != null) b.currentOrbitCounts.merge(regime, 1L, Long::sum);
            int altitude = (int) Math.round(meanAltitude(perigee, apogee));
            String binName = altitudeBin(altitude);
            if (binName != null) {
                MutableBin bin = b.shellBins.get(binName);
                bin.total++;
                if (category.equals("payload")) bin.payloads++;
                if (category.equals("rocket body")) bin.rocketBodies++;
                if (category.equals("debris")) bin.debris++;
                if (Double.isFinite(inclination)) {
                    bin.inclinationSum += inclination;
                    bin.inclinationCount++;
                    String band = inclinationBand(inclination);
                    b.inclinationCounts.merge(band, 1L, Long::sum);
                }
            }
        });
    }

    private void parseCurrentcat(Builder b) {
        readTsv(b, "currentcat.tsv", rows -> {
            Map<String, Integer> h = rows.header;
            String launch = field(rows.cells, h, "LDate");
            String decay = field(rows.cells, h, "DDate");
            int launchYear = year(launch), decayYear = year(decay);
            if (launchYear > 0) b.noteYear("currentcat.tsv", launchYear);
            if (decayYear > 0) b.noteYear("currentcat.tsv", decayYear);
            // GCAT Active column is an object class (P/R/D); DDate is the lifecycle decay date.
            if (decayYear > 0) return;
            String status = field(rows.cells, h, "ExpandedStatus").toLowerCase(Locale.ROOT);
            if (!status.isEmpty() && !status.contains("earth orbit")
                    && !status.contains("in orbit") && !status.contains("operational")) return;
            b.currentcatOnOrbit++;
            String kind = objectCategory(field(rows.cells, h, "Active"));
            double perigee = number(field(rows.cells, h, "Perigee"));
            double apogee = number(field(rows.cells, h, "Apogee"));
            int altitude = (int) Math.round(meanAltitude(perigee, apogee));
            String binName = altitudeBin(altitude);
            if (binName == null || b.currentCatalogObjects > 0) return;
            MutableBin bin = b.shellBins.get(binName);
            bin.total++;
            if (kind.equals("payload")) bin.payloads++;
            if (kind.equals("rocket body")) bin.rocketBodies++;
            if (kind.equals("debris")) bin.debris++;
            double inclination = number(field(rows.cells, h, "Inc"));
            if (Double.isFinite(inclination)) {
                bin.inclinationSum += inclination;
                bin.inclinationCount++;
                b.inclinationCounts.merge(inclinationBand(inclination), 1L, Long::sum);
            }
        });
    }

    private void parseLaunchLog(Builder b) {
        Map<Integer, java.util.Set<String>> unique = new HashMap<>();
        readTsv(b, "launchlog.tsv", rows -> {
            String tag = field(rows.cells, rows.header, "Launch_Tag");
            int year = year(field(rows.cells, rows.header, "Launch_Date"));
            if (year <= 0) return;
            b.noteYear("launchlog.tsv", year);
            if (!tag.isBlank()) unique.computeIfAbsent(year, ignored -> new java.util.HashSet<>()).add(tag);
        });
        unique.forEach((year, tags) -> b.launchEventsByYear.put(year, (long) tags.size()));
    }

    private void parseLowEarth(Builder b) {
        readCsv(b, "low-earth-orbits-objects.csv", rows -> {
            String entity = field(rows.cells, rows.header, "Entity");
            int year = year(field(rows.cells, rows.header, "Year"));
            double count = number(field(rows.cells, rows.header, "Number of tracked objects in lower Earth orbit"));
            if (year <= 0 || !Double.isFinite(count)) return;
            b.noteYear("low-earth-orbits-objects.csv", year);
            MutableYear annual = b.years.computeIfAbsent(year, MutableYear::new);
            long rounded = Math.max(0L, Math.round(count));
            String kind = objectCategory(entity);
            if (kind.equals("debris")) annual.leoDebris = rounded;
            else if (kind.equals("payload")) annual.leoPayloads = rounded;
            else if (kind.equals("rocket body")) annual.leoRocketBodies = rounded;
            else if (entity.equalsIgnoreCase("World") || entity.toLowerCase(Locale.ROOT).contains("total"))
                annual.leoTracked = rounded;
        });
    }

    private void parseOrbitCounts(Builder b) {
        readCsv(b, "space-objects-by-orbit.csv", rows -> {
            String entity = field(rows.cells, rows.header, "Entity").toLowerCase(Locale.ROOT);
            int year = year(field(rows.cells, rows.header, "Year"));
            double count = number(field(rows.cells, rows.header, "Payloads and rocket bodies in space, by orbit"));
            if (year <= 0 || !Double.isFinite(count)) return;
            b.noteYear("space-objects-by-orbit.csv", year);
            MutableYear annual = b.years.computeIfAbsent(year, MutableYear::new);
            long value = Math.max(0L, Math.round(count));
            if (entity.contains("medium earth") || entity.equals("meo")) annual.meoObjects = value;
            else if (entity.contains("geostationary") || entity.equals("geo")) annual.geoObjects = value;
            else if (entity.contains("high earth") || entity.equals("heo")) annual.heoObjects = value;
        });
    }

    private void parseWorldSeries(Builder b, String file, boolean cumulative) {
        readCsv(b, file, rows -> {
            String entity = field(rows.cells, rows.header, "Entity");
            if (!entity.equalsIgnoreCase("World")) {
                b.stats.get(file).filteredRows++;
                return;
            }
            int year = year(field(rows.cells, rows.header, "Year"));
            String valueColumn = cumulative ? "Cumulative number of objects launched into outer space"
                : "Annual number of objects launched into outer space";
            double count = number(field(rows.cells, rows.header, valueColumn));
            if (year <= 0 || !Double.isFinite(count)) return;
            b.noteYear(file, year);
            if (cumulative) b.cumulativeLaunches.put(year, Math.max(0L, Math.round(count)));
            else b.owidLaunches.put(year, Math.max(0L, Math.round(count)));
        });
    }

    private void readCsv(Builder b, String file, Consumer<Row> consumer) {
        readDelimited(b, file, ',', consumer);
    }

    private void readTsv(Builder b, String file, Consumer<Row> consumer) {
        readDelimited(b, file, '\t', consumer);
    }

    private void readDelimited(Builder b, String file, char delimiter, Consumer<Row> consumer) {
        FileAccumulator stats = b.stats.computeIfAbsent(file, FileAccumulator::new);
        String resource = RESOURCE_ROOT + file;
        try (InputStream stream = classLoader.getResourceAsStream(resource.substring(1))) {
            if (stream == null) {
                stats.note = "resource missing";
                return;
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8), 64 * 1024)) {
                Map<String, Integer> header = null;
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.isBlank()) continue;
                    String trimmed = line.stripLeading();
                    boolean gcatHeader = trimmed.startsWith("#JCAT") || trimmed.startsWith("#Launch_Tag");
                    if (trimmed.startsWith("#") && !gcatHeader) {
                        if (file.equals("currentcat.tsv") && trimmed.startsWith("# Updated")) stats.note = trimmed.substring(2).trim();
                        continue;
                    }
                    List<String> cells = parseLine(line, delimiter);
                    if (cells.isEmpty()) continue;
                    if (header == null) {
                        if (gcatHeader) cells.set(0, cells.get(0).replaceFirst("^#", ""));
                        header = headerMap(cells);
                        stats.header = header;
                        continue;
                    }
                    stats.rows++;
                    if (cells.size() < header.size()) {
                        stats.skippedRows++;
                        continue;
                    }
                    try {
                        consumer.accept(new Row(cells, header));
                    } catch (RuntimeException malformed) {
                        stats.skippedRows++;
                    }
                }
                if (header == null) stats.note = stats.note.isBlank() ? "header missing" : stats.note + "; header missing";
            }
        } catch (IOException | RuntimeException failure) {
            stats.note = stats.note.isBlank() ? "read error: " + failure.getClass().getSimpleName()
                : stats.note + "; read error: " + failure.getClass().getSimpleName();
        }
    }

    private static List<String> parseLine(String line, char delimiter) {
        List<String> cells = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    cell.append('"');
                    i++;
                } else quoted = !quoted;
            } else if (c == delimiter && !quoted) {
                cells.add(cell.toString().trim());
                cell.setLength(0);
            } else cell.append(c);
        }
        cells.add(cell.toString().trim());
        return cells;
    }

    private static Map<String, Integer> headerMap(List<String> header) {
        Map<String, Integer> map = new HashMap<>();
        for (int i = 0; i < header.size(); i++) map.put(header.get(i).trim().toLowerCase(Locale.ROOT), i);
        return map;
    }

    private static String field(List<String> cells, Map<String, Integer> header, String name) {
        if (header == null) return "";
        Integer index = header.get(name.toLowerCase(Locale.ROOT));
        return index == null || index >= cells.size() ? "" : cells.get(index).trim();
    }

    private static int year(String value) {
        if (value == null || value.length() < 4 || !Character.isDigit(value.charAt(0))) return 0;
        try { return Integer.parseInt(value.substring(0, 4)); }
        catch (NumberFormatException ignored) { return 0; }
    }

    private static double number(String value) {
        if (value == null) return Double.NaN;
        String token = value.trim().replace(",", "");
        if (token.isEmpty() || token.equals(MISSING) || token.equals("?") || token.equalsIgnoreCase("NA"))
            return Double.NaN;
        try {
            double parsed = Double.parseDouble(token);
            return Double.isFinite(parsed) ? parsed : Double.NaN;
        } catch (NumberFormatException ignored) { return Double.NaN; }
    }

    private static double meanAltitude(double perigee, double apogee) {
        if (Double.isFinite(perigee) && Double.isFinite(apogee)) return Math.max(0.0, (perigee + apogee) * 0.5);
        if (Double.isFinite(perigee)) return Math.max(0.0, perigee);
        if (Double.isFinite(apogee)) return Math.max(0.0, apogee);
        return Double.NaN;
    }

    private static String altitudeBin(double altitude) {
        if (!Double.isFinite(altitude) || altitude < 0.0 || altitude >= 2000.0) return null;
        for (int i = 0; i < ALTITUDE_BINS.length; i++)
            if (altitude >= BIN_EDGES[i] && altitude < BIN_EDGES[i + 1]) return ALTITUDE_BINS[i];
        return null;
    }

    private static String objectCategory(String raw) {
        String value = raw == null ? "" : raw.toLowerCase(Locale.ROOT).trim();
        if (value.contains("deb") || value.equals("d")) return "debris";
        if (value.contains("r/b") || value.contains("rocket") || value.equals("r")) return "rocket body";
        if (value.contains("pay") || value.contains("payload") || value.equals("p")) return "payload";
        return "other";
    }

    private static String orbitRegime(double perigee, double apogee, String raw) {
        String text = raw == null ? "" : raw.toUpperCase(Locale.ROOT);
        if (text.contains("HEO") || text.contains("MOLNIYA")) return "HEO";
        double altitude = meanAltitude(perigee, apogee);
        if (!Double.isFinite(altitude)) return null;
        if (altitude < 2000.0) return "LEO";
        if (altitude < 33000.0) return "MEO";
        if (altitude < 40000.0) return "GEO";
        return "HEO";
    }

    private static String inclinationBand(double value) {
        if (value < 30.0) return "0-30 deg";
        if (value < 60.0) return "30-60 deg";
        if (value <= 180.0) return "60-180 deg";
        return "unknown";
    }

    private record Row(List<String> cells, Map<String, Integer> header) {}

    private static final class FileAccumulator {
        final String file;
        long rows, skippedRows, filteredRows;
        int earliestYear = Integer.MAX_VALUE, latestYear;
        Map<String, Integer> header = Map.of();
        String note = "";
        FileAccumulator(String file) { this.file = file; }
    }

    private static final class MutableBin {
        long total, payloads, rocketBodies, debris, inclinationCount;
        double inclinationSum;
    }

    private static final class MutableYear {
        final int year;
        long annualLaunches, cumulativeLaunches, activeObjects, decays;
        long leoTracked, leoPayloads, leoRocketBodies, leoDebris, meoObjects, geoObjects, heoObjects;
        MutableYear(int year) { this.year = year; }
    }

    private static final class Builder {
        final Map<String, FileAccumulator> stats = new LinkedHashMap<>();
        final NavigableMap<Integer, MutableYear> years = new TreeMap<>();
        final Map<Integer, Long> launchedByYear = new TreeMap<>(), decaysByYear = new TreeMap<>();
        final Map<Integer, Long> launchEventsByYear = new TreeMap<>(), owidLaunches = new TreeMap<>();
        final NavigableMap<Integer, Long> cumulativeLaunches = new TreeMap<>();
        final Map<String, MutableBin> shellBins = new LinkedHashMap<>();
        final Map<String, Long> currentOrbitCounts = new HashMap<>(), inclinationCounts = new HashMap<>(), decayedByAltitude = new HashMap<>();
        final Map<String, Double> exposureYears = new HashMap<>();
        long currentCatalogObjects, currentcatOnOrbit, currentPayloads, currentRocketBodies, currentDebris;
        final int snapshotYear = 2026;
        Builder() { for (String name : ALTITUDE_BINS) shellBins.put(name, new MutableBin()); }

        void noteYear(String file, int year) {
            FileAccumulator s = stats.computeIfAbsent(file, FileAccumulator::new);
            s.earliestYear = Math.min(s.earliestYear, year);
            s.latestYear = Math.max(s.latestYear, year);
        }

        KesslerDatasetSnapshot build(long loadMillis) {
            int launchSeriesLatest = owidLaunches.keySet().stream().mapToInt(Integer::intValue).max().orElse(0);
            if (launchSeriesLatest == 0) launchSeriesLatest = launchEventsByYear.keySet().stream().mapToInt(Integer::intValue).max().orElse(0);
            int latestComplete = Math.max(1957, Math.min(2025, launchSeriesLatest));
            int latestObserved = stats.values().stream().mapToInt(s -> s.latestYear).max().orElse(latestComplete);
            Integer partialYear = latestObserved > latestComplete ? latestObserved : null;

            long active = 0L, runningLaunches = 0L;
            for (MutableYear y : years.values()) {
                if (y.leoTracked == 0L)
                    y.leoTracked = y.leoPayloads + y.leoRocketBodies + y.leoDebris;
            }
            for (int year = 1957; year <= latestObserved; year++) {
                long launchedObjects = launchedByYear.getOrDefault(year, 0L);
                long decays = decaysByYear.getOrDefault(year, 0L);
                active = Math.max(0L, active + launchedObjects - decays);
                MutableYear y = years.computeIfAbsent(year, MutableYear::new);
                y.annualLaunches = owidLaunches.getOrDefault(year, launchEventsByYear.getOrDefault(year, 0L));
                runningLaunches = this.cumulativeLaunches.getOrDefault(year, runningLaunches + y.annualLaunches);
                y.cumulativeLaunches = runningLaunches;
                y.activeObjects = active;
                y.decays = decays;
            }

            int availableEnd = Math.max(latestComplete, years.isEmpty() ? latestComplete : years.lastKey());
            for (int year = 1957; year <= availableEnd; year++) {
                MutableYear y = years.computeIfAbsent(year, MutableYear::new);
                if (owidLaunches.containsKey(year)) y.annualLaunches = owidLaunches.get(year);
                if (cumulativeLaunches.containsKey(year)) y.cumulativeLaunches = cumulativeLaunches.get(year);
                if (launchSeriesLatest > 0 && y.cumulativeLaunches == 0) {
                    Map.Entry<Integer, Long> prior = this.cumulativeLaunches.floorEntry(year);
                    if (prior != null) y.cumulativeLaunches = prior.getValue();
                }
            }
            // Use the global cumulative series exactly where present; otherwise derive it only from global launches.
            long running = 0L;
            for (int year = 1957; year <= latestObserved; year++) {
                MutableYear y = years.computeIfAbsent(year, MutableYear::new);
                running += y.annualLaunches;
                if (cumulativeLaunches.containsKey(year)) y.cumulativeLaunches = cumulativeLaunches.get(year);
                else y.cumulativeLaunches = running;
            }

            long totalShell = shellBins.values().stream().mapToLong(bin -> bin.total).sum();
            List<KesslerDatasetSnapshot.ShellBin> bins = new ArrayList<>();
            for (int i = 0; i < ALTITUDE_BINS.length; i++) {
                MutableBin bin = shellBins.get(ALTITUDE_BINS[i]);
                bins.add(new KesslerDatasetSnapshot.ShellBin(ALTITUDE_BINS[i], BIN_EDGES[i], BIN_EDGES[i + 1],
                    bin.total, bin.payloads, bin.rocketBodies, bin.debris,
                    totalShell == 0 ? 0.0 : bin.total / (double) totalShell,
                    bin.inclinationCount == 0 ? 0.0 : bin.inclinationSum / bin.inclinationCount));
            }
            Map<String, Double> shellShares = new LinkedHashMap<>();
            long orbitTotal = currentOrbitCounts.values().stream().mapToLong(Long::longValue).sum();
            for (String shell : List.of("LEO", "MEO", "GEO", "HEO"))
                shellShares.put(shell, orbitTotal == 0 ? 0.0 : currentOrbitCounts.getOrDefault(shell, 0L) / (double) orbitTotal);
            Map<String, Double> inclinationWeights = normalized(inclinationCounts);
            Map<String, Double> decayRates = new LinkedHashMap<>();
            for (String name : ALTITUDE_BINS) {
                double exposure = exposureYears.getOrDefault(name, 0.0);
                double rate = exposure <= 0.0 ? 0.02 : decayedByAltitude.getOrDefault(name, 0L) / exposure;
                decayRates.put(name, clamp(rate, 0.001, 0.35));
            }

            NavigableMap<Integer, KesslerDatasetSnapshot.YearSummary> annual = new TreeMap<>();
            for (MutableYear y : years.values()) {
                annual.put(y.year, new KesslerDatasetSnapshot.YearSummary(y.year, y.annualLaunches,
                    y.cumulativeLaunches, y.activeObjects, y.decays, y.leoTracked, y.leoPayloads,
                    y.leoRocketBodies, y.leoDebris, y.meoObjects, y.geoObjects, y.heoObjects));
            }
            double launchGrowth = launchGrowth(annual, latestComplete);
            Map<String, KesslerDatasetSnapshot.FileStats> fileStats = new LinkedHashMap<>();
            for (String file : FILES) {
                FileAccumulator s = stats.computeIfAbsent(file, FileAccumulator::new);
                if (s.earliestYear == Integer.MAX_VALUE) s.earliestYear = 0;
                String note = s.note;
                if (file.equals("low-earth-orbits-objects.csv")) note = append(note, "Debris rows are grouped by parent-object launch year, not breakup year");
                if (file.equals("yearly-number-of-objects-launched-into-outer-space.csv")
                        || file.equals("cumulative-number-of-objects-launched-into-outer-space.csv"))
                    note = append(note, "Only Entity=World contributes to the global series; country rows filtered=" + s.filteredRows);
                fileStats.put(file, new KesslerDatasetSnapshot.FileStats(file, s.rows, s.skippedRows,
                    s.filteredRows, s.earliestYear, s.latestYear, note));
            }
            long catalogDelta = currentCatalogObjects - currentcatOnOrbit;
            System.out.printf("[KesslerDataset] SATCAT current=%d vs GCAT current=%d (delta=%+d); annual launch source=%s; latest complete=%d partial=%s%n",
                currentCatalogObjects, currentcatOnOrbit, catalogDelta,
                owidLaunches.isEmpty() ? "GCAT launchlog" : "OWID World", latestComplete,
                partialYear == null ? "none" : partialYear);
            String cutoff = partialYear == null ? "No later partial year identified"
                : "Calendar year " + partialYear + " is partial (catalog/launch snapshot); excluded from complete-year training";
            boolean allMissing = fileStats.values().stream().allMatch(s -> s.rows() == 0L);
            String provenance = allMissing ? "Formula fallback (training / dataset missing)" : PROVENANCE;
            return new KesslerDatasetSnapshot(fileStats, annual, bins, shellShares, inclinationWeights,
                decayRates, latestComplete, partialYear, cutoff, currentCatalogObjects,
                currentPayloads, currentRocketBodies, currentDebris, launchGrowth, loadMillis,
                provenance, allMissing);
        }

        private static Map<String, Double> normalized(Map<String, Long> counts) {
            long total = counts.values().stream().mapToLong(Long::longValue).sum();
            Map<String, Double> result = new LinkedHashMap<>();
            counts.forEach((key, count) -> result.put(key, total == 0 ? 0.0 : count / (double) total));
            return result;
        }

        private static double launchGrowth(NavigableMap<Integer, KesslerDatasetSnapshot.YearSummary> annual, int latest) {
            List<Long> values = new ArrayList<>();
            for (int year = Math.max(1957, latest - 10); year <= latest; year++) {
                KesslerDatasetSnapshot.YearSummary row = annual.get(year);
                if (row != null && row.annualLaunches() > 0) values.add(row.annualLaunches());
            }
            if (values.size() < 2) return 0.04;
            double first = values.get(0), last = values.get(values.size() - 1);
            return clamp(Math.pow(last / first, 1.0 / (values.size() - 1)) - 1.0, -0.25, 0.50);
        }
    }

    private static double clamp(double value, double min, double max) {
        return Double.isFinite(value) ? Math.max(min, Math.min(max, value)) : min;
    }

    private static String append(String original, String addition) {
        return original == null || original.isBlank() ? addition : original + "; " + addition;
    }
}
