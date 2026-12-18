package com.climasim.data;

import java.io.IOException;
import java.io.InputStream;
import java.net.JarURLConnection;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

import com.climasim.data.models.YearlyClimateData;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

/** Versioned, source-fingerprinted storage for the generated yearly climate cache. */
public final class ClimateDataCacheStore {
    public static final int SCHEMA_VERSION = 2;
    public static final String CACHE_FILE_NAME = "climate_data_1980_2050.json";
    private static final String METADATA_KEY = "_cacheMetadata";
    private static final String DATA_KEY = "years";

    private final ObjectMapper mapper;
    private final Path cacheFile;

    public ClimateDataCacheStore(ObjectMapper mapper, Path cacheFile) {
        this.mapper = mapper;
        this.cacheFile = cacheFile;
    }

    public static Path defaultCacheFile() {
        String configuredDirectory = System.getProperty("climasim.cache.dir");
        Path cacheDirectory = configuredDirectory == null || configuredDirectory.isBlank()
            ? Path.of(System.getProperty("user.home", "."), ".climasim", "cache")
            : Path.of(configuredDirectory);
        return cacheDirectory.resolve(CACHE_FILE_NAME);
    }

    public Path cacheFile() {
        return cacheFile;
    }

    public Map<Integer, YearlyClimateData> loadUserCache(String sourceFingerprint) throws IOException {
        if (!Files.isRegularFile(cacheFile)) return null;
        try (InputStream input = Files.newInputStream(cacheFile)) {
            return readValidated(input, sourceFingerprint);
        }
    }

    public Map<Integer, YearlyClimateData> loadBundledCache(InputStream input,
                                                             String sourceFingerprint) throws IOException {
        if (input == null) return null;
        try (input) {
            return readValidated(input, sourceFingerprint);
        }
    }

    private Map<Integer, YearlyClimateData> readValidated(InputStream input,
                                                           String sourceFingerprint) throws IOException {
        JsonNode root = mapper.readTree(input);
        if (root == null || !root.isObject()) return null;
        JsonNode metadata = root.get(METADATA_KEY);
        if (metadata == null || metadata.path("schemaVersion").asInt(-1) != SCHEMA_VERSION
                || !sourceFingerprint.equals(metadata.path("sourceFingerprint").asText())) {
            return null;
        }
        JsonNode years = root.get(DATA_KEY);
        if (years == null || !years.isObject()) return null;
        return mapper.convertValue(years, new TypeReference<Map<Integer, YearlyClimateData>>() {});
    }

    public void save(Map<Integer, YearlyClimateData> years, String sourceFingerprint) throws IOException {
        Files.createDirectories(cacheFile.getParent());
        ObjectNode root = mapper.createObjectNode();
        ObjectNode metadata = root.putObject(METADATA_KEY);
        metadata.put("schemaVersion", SCHEMA_VERSION);
        metadata.put("sourceFingerprint", sourceFingerprint);
        root.set(DATA_KEY, mapper.valueToTree(years));

        Path temporaryFile = Files.createTempFile(cacheFile.getParent(), "climate-cache-", ".tmp");
        try {
            mapper.writerWithDefaultPrettyPrinter().writeValue(temporaryFile.toFile(), root);
            try {
                Files.move(temporaryFile, cacheFile, StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporaryFile, cacheFile, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporaryFile);
        }
    }

    /** Fingerprint every bundled data input except the generated cache and its temporary files. */
    public static String fingerprintClasspathData(ClassLoader loader) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            List<URL> roots = new ArrayList<>();
            Enumeration<URL> resources = loader.getResources("data");
            while (resources.hasMoreElements()) roots.add(resources.nextElement());
            roots.sort(Comparator.comparing(URL::toExternalForm));
            int filesHashed = 0;
            for (URL root : roots) {
                URLConnection connection = root.openConnection();
                connection.setUseCaches(false);
                if (connection instanceof JarURLConnection jarConnection) {
                    try (JarFile jar = jarConnection.getJarFile()) {
                        List<JarEntry> entries = jar.stream()
                            .filter(entry -> !entry.isDirectory() && entry.getName().startsWith("data/"))
                            .filter(entry -> isSourceDataPath(entry.getName().substring("data/".length())))
                            .sorted(Comparator.comparing(JarEntry::getName)).toList();
                        for (JarEntry entry : entries) {
                            try (InputStream input = jar.getInputStream(entry)) {
                                updateDigest(digest, entry.getName(), input);
                            }
                            filesHashed++;
                        }
                    }
                } else if ("file".equalsIgnoreCase(root.getProtocol())) {
                    Path directory;
                    try {
                        directory = Path.of(root.toURI());
                    } catch (Exception e) {
                        throw new IOException("Invalid classpath data directory: " + root, e);
                    }
                    List<Path> files;
                    try (var paths = Files.walk(directory)) {
                        files = paths.filter(Files::isRegularFile)
                            .filter(path -> isSourceDataPath(directory.relativize(path).toString().replace('\\', '/')))
                            .sorted(Comparator.comparing(path -> directory.relativize(path).toString()))
                            .toList();
                    }
                    for (Path file : files) {
                        String name = "data/" + directory.relativize(file).toString().replace('\\', '/');
                        try (InputStream input = Files.newInputStream(file)) {
                            updateDigest(digest, name, input);
                        }
                        filesHashed++;
                    }
                }
            }
            if (filesHashed == 0) throw new IOException("No bundled climate source data found on classpath");
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by the Java runtime", e);
        }
    }

    /** Directory equivalent used by regression tests and development tooling. */
    public static String fingerprintDirectory(Path dataDirectory) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            List<Path> files;
            try (var paths = Files.walk(dataDirectory)) {
                files = paths.filter(Files::isRegularFile)
                    .filter(path -> isSourceDataPath(dataDirectory.relativize(path).toString().replace('\\', '/')))
                    .sorted(Comparator.comparing(path -> dataDirectory.relativize(path).toString().replace('\\', '/')))
                    .toList();
            }
            for (Path file : files) {
                String name = dataDirectory.relativize(file).toString().replace('\\', '/');
                try (InputStream input = Files.newInputStream(file)) {
                    updateDigest(digest, name, input);
                }
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by the Java runtime", e);
        }
    }

    private static boolean isSourceDataPath(String path) {
        return !path.equals(CACHE_FILE_NAME)
            && !path.endsWith(CACHE_FILE_NAME + ".tmp")
            && !path.endsWith(".meta.json");
    }

    private static void updateDigest(MessageDigest digest, String name, InputStream input) throws IOException {
        digest.update(name.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        digest.update((byte) 0);
        byte[] buffer = new byte[8192];
        int count;
        while ((count = input.read(buffer)) >= 0) digest.update(buffer, 0, count);
        digest.update((byte) 0xff);
    }
}
