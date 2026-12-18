package com.climasim.narration;

import com.climasim.data.models.PolarIceData;

import java.io.IOException;
import java.net.JarURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class NarrationController {

    private static final String NARRATION_ROOT = "narration";
    private static final Pattern YEAR_TOKEN = Pattern.compile("(?<!\\d)(\\d{4})(?:[-_](\\d{4}))?(?!\\d)");
    private static final Set<String> AUDIO_EXTENSIONS = Set.of("wav", "aif", "aiff", "au", "mp3", "ogg");
    private static final Map<String, List<String>> RESOURCE_CACHE = new ConcurrentHashMap<>();

    private final CoquiTTSNarrator narrator;
    private final PolarIceData polarIceData;
    private boolean enabled = true;
    private long lastNarrationTime = 0;
    private static final long NARRATION_COOLDOWN = 5000; // 5 seconds
    private volatile String activeIssueKey;
    private volatile int activeIssueYear;

    public NarrationController(PolarIceData iceData) {
        this.polarIceData = iceData;
        this.narrator = new CoquiTTSNarrator();
        System.out.println("NarrationController ready");
    }

    // ── Polar ice (pre-recorded WAV) ──────────────────────────────────────────
    public void onPolarIceActivated(boolean isNorth, int year) {
        if (!enabled) return;
        String pole = isNorth ? "north" : "south";
        String text = polarIceData == null
            ? "Polar ice conditions for " + year + " are changing rapidly."
            : new DataNarrationEngine(polarIceData).generatePolarIceNarration(year, isNorth);
        onClimateIssueNarrate(pole, year, null, text);
    }

    // ── Climate year narration (called from Timeline "Narrate Year" button) ───
    public void onClimateYearChanged(int year,
            com.climasim.core.ClimatePrediction prediction) {
        if (!enabled || !canNarrate()) return;
        if (prediction == null) return;
        String text = prediction.getSummary();
        if (text == null || text.isEmpty()) return;
        System.out.println("Narrating year " + year);
        // Try weather WAVs as general timeline fallback since they have real climate content
        narrator.narrateTimeline(year, text);
        lastNarrationTime = System.currentTimeMillis();
    }

    // ── Particle location narration (called when user clicks a particle) ──────
    public void onLocationSelected(String dataType, String locationName,
                                   int year, String description) {
        if (!enabled) return;
        if (description == null || description.isEmpty()) return;
        onClimateIssueNarrate(dataType, year, locationName, description);
    }

    // ── Climate issue narration (called from Climate Issue panel button) ──────
    public void onClimateIssueNarrate(String dataType, int year, String text) {
        onClimateIssueNarrate(dataType, year, null, text);
    }

    public void onClimateIssueNarrate(String rawIssue, int year,
                                      String selectedLocation, String text) {
        if (!enabled) return;

        // Every new request replaces the previous clip or pending TTS generation.
        narrator.stop();
        IssueIdentity issue = identifyIssue(rawIssue);
        Optional<ResolvedNarration> resolved = resolveNarration(rawIssue, year, selectedLocation);
        if (resolved.isPresent()) {
            ResolvedNarration asset = resolved.get();
            System.out.printf("[NARRATION] issue=%s normalized=%s year=%d -> file=%s%n",
                rawIssue, issue.normalizedKey(), year, asset.resourcePath());
            if (!asset.exactYear()) {
                System.err.printf("[NARRATION] warning: no recording for %s in %d; using closest same-issue file %s (%d-%d)%n",
                    issue.normalizedKey(), year, asset.resourcePath(), asset.startYear(), asset.endYear());
            }
            activeIssueKey = issue.normalizedKey();
            activeIssueYear = year;
            narrator.playNarrationResource(asset.resourcePath());
        } else {
            System.out.printf("[NARRATION] issue=%s normalized=%s year=%d -> file=<none; CoquiTTS fallback>%n",
                rawIssue, issue.normalizedKey(), year);
            if (text == null || text.isBlank()) {
                System.err.printf("[NARRATION] no recording or fallback text for issue=%s year=%d%n",
                    issue.normalizedKey(), year);
                activeIssueKey = null;
                return;
            }
            activeIssueKey = issue.normalizedKey();
            activeIssueYear = year;
            String cacheName = sanitize(issue.normalizedKey()) + "_" + year + ".wav";
            narrator.narrateViaTTS(text, Paths.get(NarrationConfig.OUTPUT_DIR, cacheName).toString());
        }
        lastNarrationTime = System.currentTimeMillis();
    }

    public boolean isPlayingIssue(String rawIssue, int year) {
        return narrator.isPlaying()
            && identifyIssue(rawIssue).normalizedKey().equals(activeIssueKey)
            && year == activeIssueYear;
    }


    // ── Control ───────────────────────────────────────────────────────────────
    public void stopNarration() {
        narrator.stop();
        activeIssueKey = null;
        System.out.println("Narration stopped");
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) narrator.stop();
        System.out.println("Narrator " + (enabled ? "enabled" : "disabled"));
    }

    public boolean isEnabled()   { return enabled; }
    public boolean isNarrating() { return narrator != null && narrator.isPlaying(); }
    public boolean isPlaying()   { return isNarrating(); }

    public void shutdown() {
        stopNarration();
        if (narrator != null) narrator.shutdown();
        System.out.println("NarrationController shutdown complete");
    }

    private boolean canNarrate() {
        return System.currentTimeMillis() - lastNarrationTime > NARRATION_COOLDOWN;
    }

    /**
     * Resolve a resource without opening an audio device. Decade range files count
     * as an exact year match when the requested year lies inside that range.
     */
    public static Optional<ResolvedNarration> resolveNarration(
            String rawIssue, int year, String selectedLocation) {
        IssueIdentity issue = identifyIssue(rawIssue);
        List<AudioCandidate> candidates = listAudioCandidates(issue);

        if (selectedLocation != null && !selectedLocation.isBlank()) {
            Optional<AudioCandidate> locationMatch = candidates.stream()
                .filter(candidate -> candidate.locationSpecific(selectedLocation))
                .filter(candidate -> candidate.contains(year))
                .sorted(Comparator.comparing(AudioCandidate::resourcePath))
                .findFirst();
            if (locationMatch.isPresent()) return Optional.of(toResolved(issue, locationMatch.get(), true));
        }

        Optional<AudioCandidate> exact = candidates.stream()
            .filter(candidate -> candidate.contains(year))
            .sorted(Comparator.comparingInt(AudioCandidate::startYear)
                .thenComparing(AudioCandidate::resourcePath))
            .findFirst();
        if (exact.isPresent()) return Optional.of(toResolved(issue, exact.get(), true));

        return candidates.stream()
            .min(Comparator.comparingInt((AudioCandidate candidate) -> candidate.distanceTo(year))
                .thenComparingInt(AudioCandidate::startYear)
                .thenComparing(AudioCandidate::resourcePath))
            .map(candidate -> toResolved(issue, candidate, false));
    }

    public static String normalizeIssueKey(String rawIssue) {
        return identifyIssue(rawIssue).normalizedKey();
    }

    private static ResolvedNarration toResolved(
            IssueIdentity issue, AudioCandidate candidate, boolean exactYear) {
        return new ResolvedNarration(issue.normalizedKey(), candidate.resourcePath(),
            candidate.startYear(), candidate.endYear(), exactYear);
    }

    private static List<AudioCandidate> listAudioCandidates(IssueIdentity issue) {
        List<AudioCandidate> result = new ArrayList<>();
        for (String resourcePath : listResourceFiles(NARRATION_ROOT)) {
            if (!isSupportedAudio(resourcePath)) continue;
            String tail = issueRelativeTail(resourcePath, issue);
            if (tail == null) continue;
            int slash = tail.lastIndexOf('/');
            String filename = tail.substring(slash + 1);
            Matcher matcher = YEAR_TOKEN.matcher(filename.substring(0, filename.lastIndexOf('.')));
            int start = -1;
            int end = -1;
            while (matcher.find()) {
                start = Integer.parseInt(matcher.group(1));
                end = matcher.group(2) == null ? start : Integer.parseInt(matcher.group(2));
            }
            if (start < 0 || end < start) continue;
            result.add(new AudioCandidate(resourcePath, tail, start, end));
        }
        result.sort(Comparator.comparing(AudioCandidate::resourcePath));
        return result;
    }

    /** Returns the location/year portion for resources belonging to this issue. */
    private static String issueRelativeTail(String resourcePath, IssueIdentity issue) {
        String prefix = NARRATION_ROOT + "/";
        if (!resourcePath.startsWith(prefix)) return null;
        String relative = resourcePath.substring(prefix.length());
        if (issue.folder() != null && relative.startsWith(issue.folder() + "/"))
            return relative.substring(issue.folder().length() + 1);

        if (relative.indexOf('/') >= 0) return null;
        String normalizedFile = normalizeToken(relative.substring(0, relative.lastIndexOf('.')));
        for (String alias : issue.fileAliases().stream()
                .sorted(Comparator.comparingInt(String::length).reversed()).toList()) {
            if (normalizedFile.startsWith(alias + "_"))
                return normalizedFile.substring(alias.length() + 1) + relative.substring(relative.lastIndexOf('.'));
        }
        return null;
    }

    private static List<String> listResourceFiles(String prefix) {
        return RESOURCE_CACHE.computeIfAbsent(prefix, NarrationController::scanResourceFiles);
    }

    private static List<String> scanResourceFiles(String prefix) {
        Set<String> paths = new java.util.TreeSet<>();
        ClassLoader loader = NarrationController.class.getClassLoader();
        try {
            Enumeration<URL> urls = loader.getResources(prefix);
            while (urls.hasMoreElements()) {
                URL url = urls.nextElement();
                if ("file".equalsIgnoreCase(url.getProtocol())) {
                    Path root = Paths.get(url.toURI());
                    if (Files.isDirectory(root)) {
                        try (var walk = Files.walk(root)) {
                            walk.filter(Files::isRegularFile).forEach(file -> {
                                String relative = root.relativize(file).toString().replace('\\', '/');
                                paths.add(prefix + "/" + relative);
                            });
                        }
                    }
                } else if ("jar".equalsIgnoreCase(url.getProtocol())) {
                    JarURLConnection connection = (JarURLConnection) url.openConnection();
                    JarFile jar = connection.getJarFile();
                    String root = prefix + "/";
                    Enumeration<JarEntry> entries = jar.entries();
                    while (entries.hasMoreElements()) {
                        JarEntry entry = entries.nextElement();
                        if (!entry.isDirectory() && entry.getName().startsWith(root))
                            paths.add(entry.getName());
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("[NARRATION] classpath scan failed for " + prefix + ": " + e.getMessage());
        }

        // Running from an IDE or an unpackaged checkout may expose resources only here.
        Path sourceRoot = Paths.get("src", "main", "resources", prefix);
        if (Files.isDirectory(sourceRoot)) {
            try (var walk = Files.walk(sourceRoot)) {
                walk.filter(Files::isRegularFile).forEach(file -> {
                    String relative = sourceRoot.relativize(file).toString().replace('\\', '/');
                    paths.add(prefix + "/" + relative);
                });
            } catch (IOException e) {
                System.err.println("[NARRATION] filesystem scan failed for " + sourceRoot + ": " + e.getMessage());
            }
        }
        return List.copyOf(paths);
    }

    private static boolean isSupportedAudio(String resourcePath) {
        int dot = resourcePath.lastIndexOf('.');
        return dot >= 0 && AUDIO_EXTENSIONS.contains(resourcePath.substring(dot + 1).toLowerCase(Locale.ROOT));
    }

    private static IssueIdentity identifyIssue(String rawIssue) {
        String key = normalizeToken(rawIssue);
        String normalized = key;
        String folder = key;
        Set<String> aliases = new LinkedHashSet<>();
        aliases.add(key);
        switch (key) {
            case "global_warming": case "global_warming_temperature": case "temperature":
            case "temperature_anomaly": case "global_temperature": case "warming": case "temp":
                normalized = "temperature"; folder = "temperature";
                aliases.addAll(Set.of("global_warming", "global_warming_temperature", "temperature", "temperature_anomaly", "global_temperature", "warming", "temp"));
                break;
            case "sea_level_rise": case "sea_level": case "sea_levels": case "rising_sea_levels":
                normalized = "sea_level"; folder = "sea_level";
                aliases.addAll(Set.of("sea_level_rise", "sea_level", "sea_levels", "rising_sea_levels"));
                break;
            case "deforestation": case "forest": case "forest_loss": case "forest_cover":
                normalized = "deforestation"; folder = "deforestation";
                aliases.addAll(Set.of("deforestation", "forest", "forest_loss", "forest_cover"));
                break;
            case "co2": case "co2_level": case "co2_emissions": case "carbon_dioxide": case "carbon_emissions":
                normalized = "co2"; folder = "co2";
                aliases.addAll(Set.of("co2", "co2_level", "co2_emissions", "carbon_dioxide", "carbon_emissions"));
                break;
            case "extreme_weather": case "extreme_weather_zone": case "weather": case "disaster": case "disasters": case "weather_events":
                normalized = "weather"; folder = "weather";
                aliases.addAll(Set.of("extreme_weather", "extreme_weather_zone", "weather", "disaster", "disasters", "weather_events"));
                break;
            case "arctic": case "arctic_ice": case "arctic_ice_loss": case "north_ice_loss":
                normalized = "arctic_ice"; folder = "arctic_ice";
                aliases.addAll(Set.of("arctic", "arctic_ice", "arctic_ice_loss", "north_ice_loss"));
                break;
            case "north_pole": case "north_polar_ice": case "north":
                normalized = "north"; folder = "north";
                aliases.addAll(Set.of("north_pole", "north_polar_ice", "north"));
                break;
            case "antarctic": case "south_pole": case "south_polar_ice": case "south":
                normalized = "south"; folder = "south";
                aliases.addAll(Set.of("antarctic", "south_pole", "south_polar_ice", "south"));
                break;
            case "ocean_acidification": case "ocean_acid": case "ocean_ph": case "ocean_ph_change":
                normalized = "ocean_ph"; folder = "ocean_ph";
                aliases.addAll(Set.of("ocean_acidification", "ocean_acid", "ocean_ph", "ocean_ph_change"));
                break;
            case "emissions": case "country_emissions":
                normalized = "country_emissions"; folder = "country_emissions";
                aliases.addAll(Set.of("emissions", "country_emissions"));
                break;
            default:
                break;
        }
        aliases.add(normalized);
        return new IssueIdentity(normalized, folder, Set.copyOf(aliases));
    }

    private static String normalizeToken(String value) {
        if (value == null) return "";
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFKD)
            .replaceAll("\\p{M}+", "")
            .toLowerCase(Locale.ROOT)
            .replaceAll("[^a-z0-9]+", "_")
            .replaceAll("^_+|_+$", "");
        return normalized;
    }

    private static String sanitize(String input) {
        String sanitized = normalizeToken(input);
        return sanitized.length() > 40 ? sanitized.substring(0, 40) : sanitized;
    }

    public record ResolvedNarration(String normalizedIssue, String resourcePath,
                                    int startYear, int endYear, boolean exactYear) {}

    private record IssueIdentity(String normalizedKey, String folder, Set<String> fileAliases) {}

    private record AudioCandidate(String resourcePath, String relativeTail,
                                  int startYear, int endYear) {
        boolean contains(int year) { return year >= startYear && year <= endYear; }
        int distanceTo(int year) {
            return year < startYear ? startYear - year : year > endYear ? year - endYear : 0;
        }
        boolean locationSpecific(String location) {
            String wanted = normalizeToken(location);
            if (wanted.isEmpty()) return false;
            String withoutYears = YEAR_TOKEN.matcher(relativeTail).replaceAll("_");
            String searchable = "_" + normalizeToken(withoutYears) + "_";
            return searchable.contains("_" + wanted + "_");
        }
    }
    // ADD these methods to NarrationController.java:

    public void onBlackHoleJourneyStarted() {
        if (!enabled || !canNarrate()) return;
        narrator.narrateClimateIssue("blackhole", 0,
            "You are approaching Sagittarius A-star, the supermassive black hole " +
            "at the center of our galaxy. Its mass is 4 million times that of our Sun. " +
            "At the event horizon, time itself slows. Nothing, not even light, escapes. " +
            "You are witnessing one of the universe's most extreme phenomena.");
        lastNarrationTime = System.currentTimeMillis();
    }

    public void onPlanetSelected(String planetName) {
        if (!enabled || !canNarrate()) return;
        narrator.narrateClimateIssue(planetName.toLowerCase(), 0,
            getPlanetNarration(planetName));
        lastNarrationTime = System.currentTimeMillis();
    }

    private String getPlanetNarration(String planet) {
        switch (planet.toLowerCase()) {
            case "sun":
                return "The Sun. A G-type main-sequence star 4.6 billion years old. " +
                    "Its surface temperature is 5,500 degrees Celsius. " +
                    "Every second it converts 600 million tonnes of hydrogen into helium. " +
                    "Without it, Earth's surface temperature would be minus 270 degrees.";
            case "moon":
                return "Earth's Moon. Formed 4.5 billion years ago when a Mars-sized body " +
                    "struck the early Earth. It stabilizes Earth's axial tilt, " +
                    "making our climate predictable enough for life. " +
                    "Its gravitational pull drives Earth's tides.";
            case "mercury":
                return "Mercury. The smallest planet and closest to the Sun. " +
                    "Its surface reaches 430 degrees Celsius by day " +
                    "and drops to minus 180 degrees at night. " +
                    "No atmosphere to retain heat. A world of extremes.";
            case "venus":
                return "Venus. Earth's twin in size, but a cautionary tale. " +
                    "Its thick carbon dioxide atmosphere creates a runaway greenhouse effect. " +
                    "Surface temperature: 465 degrees Celsius. " +
                    "The hottest planet in the solar system. " +
                    "What Earth could become if warming continues unchecked.";
            case "mars":
                return "Mars. The red planet. Once warmer and wetter, " +
                    "it lost its magnetic field and atmosphere billions of years ago. " +
                    "Its surface shows ancient riverbeds and polar ice caps. " +
                    "A reminder that planetary climates are not permanent.";
            case "jupiter":
                return "Jupiter. The solar system's largest planet, " +
                    "a gas giant 1,300 times Earth's volume. " +
                    "Its Great Red Spot is a storm larger than Earth " +
                    "that has raged for at least 350 years. " +
                    "Its gravity shields the inner planets from asteroid impacts.";
            case "saturn":
                return "Saturn. The ringed giant. Its iconic rings are made of " +
                    "ice and rock, spanning 282,000 kilometers but only 10 meters thick. " +
                    "Saturn is less dense than water. " +
                    "Its moon Titan has a thick nitrogen atmosphere and liquid methane lakes, " +
                    "the only known body besides Earth with stable surface liquids.";
            default:
                return planet + ". A world beyond our own, " +
                    "reminding us how rare and precious Earth's conditions are.";
        }
    }
}
