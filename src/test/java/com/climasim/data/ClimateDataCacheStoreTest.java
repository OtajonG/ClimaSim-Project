package com.climasim.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.file.Files;
import java.nio.file.Path;
import java.io.InputStream;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.climasim.data.models.YearlyClimateData;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

class ClimateDataCacheStoreTest {
    @TempDir Path temporaryDirectory;

    @Test
    void cachePersistsInUserDirectoryAndRejectsSchemaOrSourceChanges() throws Exception {
        Path sources = temporaryDirectory.resolve("data");
        Files.createDirectories(sources);
        Path csv = sources.resolve("temperature.csv");
        Files.writeString(csv, "year,value\n2024,1.2\n");
        String sourceFingerprint = ClimateDataCacheStore.fingerprintDirectory(sources);
        Path cachePath = temporaryDirectory.resolve("user-cache/climate_data_1980_2050.json");
        ClimateDataCacheStore store = new ClimateDataCacheStore(new ObjectMapper(), cachePath);

        YearlyClimateData year = new YearlyClimateData(2024);
        year.setCo2Level(426.0f);
        store.save(Map.of(2024, year), sourceFingerprint);
        Map<Integer, YearlyClimateData> loaded = store.loadUserCache(sourceFingerprint);
        assertNotNull(loaded);
        assertEquals(426.0f, loaded.get(2024).getCo2Level());
        try (InputStream bundledStyleCache = Files.newInputStream(cachePath)) {
            assertNotNull(store.loadBundledCache(bundledStyleCache, sourceFingerprint));
        }

        ObjectMapper mapper = new ObjectMapper();
        ObjectNode root = (ObjectNode) mapper.readTree(cachePath.toFile());
        ((ObjectNode) root.get("_cacheMetadata")).put("schemaVersion",
            ClimateDataCacheStore.SCHEMA_VERSION - 1);
        mapper.writeValue(cachePath.toFile(), root);
        assertNull(store.loadUserCache(sourceFingerprint), "older schemas must be rebuilt");

        store.save(Map.of(2024, year), sourceFingerprint);
        Files.writeString(csv, "year,value\n2024,1.3\n");
        String changedFingerprint = ClimateDataCacheStore.fingerprintDirectory(sources);
        assertNotEquals(sourceFingerprint, changedFingerprint);
        assertNull(store.loadUserCache(changedFingerprint), "changed source data must invalidate cache");
    }
}
