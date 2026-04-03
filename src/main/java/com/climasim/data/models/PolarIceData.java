package com.climasim.data.models;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.*;

import com.climasim.ml.MLPrediction;

/**
 * FULL POLAR ICE DATA LOADER - With ML Predictions Support
 */
public class PolarIceData {

    public static final String NORTH = "N";
    public static final String SOUTH = "S";

    public static final String[] MONTH_NAMES = {
        "January","February","March","April","May","June",
        "July","August","September","October","November","December"
    };

    public static class IceRecord {
        public final int year;
        public final int month;
        public final String region;
        public final float extent;
        public final float area;

        public IceRecord(int year, int month, String region, float extent, float area) {
            this.year = year; this.month = month;
            this.region = region; this.extent = extent; this.area = area;
        }
    }

    private final Map<String, IceRecord> records = new HashMap<>();
    private final Map<String, String> imagePaths = new HashMap<>();

    private int minYear = Integer.MAX_VALUE;
    private int maxYear = Integer.MIN_VALUE;

    private float baselineNorth = 7.20f;
    private float baselineSouth = 18.50f;

    private String northDataDir = "";
    private String southDataDir = "";
    
    // ✅ ML Predictions field
    private MLPrediction mlPredictions;

    public void loadAllData(String northDir, String southDir) {
        this.northDataDir = northDir;
        this.southDataDir = southDir;

        System.out.println("📊 Loading ALL polar ice data...");

        // Load all 12 monthly CSVs for each pole
        for (int month = 1; month <= 12; month++) {
            String monthStr = String.format("%02d", month);
            String northCSV = northDir + "/N_" + monthStr + "_extent_v4.0.csv";
            String southCSV = southDir + "/S_" + monthStr + "_extent_v4.0.csv";
            loadCSV(northCSV, NORTH, month);
            loadCSV(southCSV, SOUTH, month);
        }

        System.out.println("🔍 Scanning for satellite images...");
        int northImages = scanImages(northDir, NORTH);
        int southImages = scanImages(southDir, SOUTH);
        System.out.println("   North images found: " + northImages);
        System.out.println("   South images found: " + southImages);

        // Set September baselines from real data
        IceRecord septNorth = getRecord(1979, 9, NORTH);
        IceRecord septSouth = getRecord(1979, 9, SOUTH);
        if (septNorth != null) baselineNorth = septNorth.extent;
        if (septSouth != null) baselineSouth = septSouth.extent;

        System.out.println("✅ Polar data loaded:");
        System.out.println("   Years: " + getMinYear() + " – " + getMaxYear());
        System.out.println("   Total records: " + records.size());
        System.out.println("   Images indexed: " + imagePaths.size());
        System.out.println("   North Sept baseline (1979): " + baselineNorth + " M km²");
        System.out.println("   South Sept baseline (1979): " + baselineSouth + " M km²");
    }

    private void loadCSV(String filePath, String region, int expectedMonth) {
        try (BufferedReader br = new BufferedReader(new FileReader(filePath))) {
            String line;
            boolean header = true;

            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;
                if (header) { header = false; continue; }

                String[] p = line.split(",");
                if (p.length < 6) continue;

                try {
                    int year = Integer.parseInt(p[0].trim());
                    int month = Integer.parseInt(p[1].trim());
                    float extent = Float.parseFloat(p[4].trim());
                    float area = Float.parseFloat(p[5].trim());

                    if (extent == -9999f || area == -9999f) continue;

                    String key = region + "_" + year + "_" + String.format("%02d", month);
                    records.put(key, new IceRecord(year, month, region, extent, area));
                    minYear = Math.min(minYear, year);
                    maxYear = Math.max(maxYear, year);

                } catch (NumberFormatException ignored) {}
            }
        } catch (IOException e) {
            loadSyntheticMonth(region, expectedMonth);
        }
    }

    private int scanImages(String dir, String region) {
        java.io.File folder = new java.io.File(dir);
        if (!folder.exists() || !folder.isDirectory()) {
            System.err.println("   ⚠️  Directory not found: " + dir);
            return 0;
        }

        java.io.File[] files = folder.listFiles(
            (d, name) -> name.endsWith(".png") && name.contains("extn_hires")
        );
        
        if (files == null || files.length == 0) {
            System.err.println("   ⚠️  No images found in: " + dir);
            return 0;
        }

        int count = 0;
        for (java.io.File f : files) {
            String name = f.getName();
            try {
                String ym = name.substring(2, 8);
                int year = Integer.parseInt(ym.substring(0, 4));
                int month = Integer.parseInt(ym.substring(4, 6));
                String key = region + "_" + year + "_" + String.format("%02d", month);
                imagePaths.put(key, f.getAbsolutePath());
                count++;
                
                if (count <= 3 || count == files.length) {
                    System.out.println("   ✓ " + name + " → key: " + key);
                }
            } catch (Exception e) {
                System.err.println("   ⚠️  Failed to parse: " + name + " (" + e.getMessage() + ")");
            }
        }

        return count;
    }

    private void loadSyntheticMonth(String region, int month) {
        float[] northSeptBase = {
            7.20f,7.55f,7.45f,7.60f,7.52f,7.17f,6.93f,7.49f,
            7.49f,7.04f,6.24f,7.55f,6.74f,6.98f,7.57f,7.88f,
            7.49f,6.74f,6.71f,6.37f,6.59f,5.94f,5.96f,6.18f,
            5.65f,5.32f,4.72f,4.30f,4.59f,4.67f,4.90f,4.61f,
            3.41f,5.10f,4.41f,4.14f,4.64f,4.72f,4.31f,4.87f,
            4.92f,4.61f,4.67f,4.72f,4.28f,4.42f
        };
        float[] southSeptBase = {
            18.50f,18.40f,18.62f,18.73f,18.37f,18.84f,18.71f,19.02f,
            18.97f,18.65f,18.98f,19.10f,19.12f,19.27f,19.38f,19.27f,
            19.21f,19.44f,19.02f,19.52f,19.38f,19.26f,19.29f,19.11f,
            19.22f,19.33f,19.08f,19.19f,19.11f,18.98f,19.07f,18.89f,
            19.13f,18.76f,18.50f,17.97f,18.22f,18.03f,17.81f,17.62f,
            17.74f,17.58f,17.22f,16.95f,16.87f,16.70f
        };

        float[] base = region.equals(NORTH) ? northSeptBase : southSeptBase;
        int startYear = 1979;
        float monthFactor = getMonthFactor(region, month);

        for (int i = 0; i < base.length; i++) {
            int year = startYear + i;
            float ext = base[i] * monthFactor;
            String key = region + "_" + year + "_" + String.format("%02d", month);
            if (!records.containsKey(key)) {
                records.put(key, new IceRecord(year, month, region, ext, ext * 0.82f));
                minYear = Math.min(minYear, year);
                maxYear = Math.max(maxYear, year);
            }
        }
    }

    private float getMonthFactor(String region, int month) {
        if (region.equals(NORTH)) {
            float[] factors = {2.1f,2.3f,2.4f,1.8f,1.3f,0.9f,0.7f,0.75f,1.0f,1.3f,1.7f,2.0f};
            return factors[month - 1];
        } else {
            float[] factors = {0.18f,0.16f,0.22f,0.38f,0.65f,0.85f,0.95f,0.98f,1.0f,0.90f,0.62f,0.35f};
            return factors[month - 1];
        }
    }

    public IceRecord getRecord(int year, int month, String region) {
        return records.get(region + "_" + year + "_" + String.format("%02d", month));
    }
    
    // ✅ SET ML PREDICTIONS
    public void setMLPredictions(MLPrediction predictions) {
        this.mlPredictions = predictions;
        System.out.println("✅ ML predictions loaded for " + predictions.size() + " future years");
    }

    public float getSeptemberExtent(int year, String region) {
        return getExtentForYear(year, 9, region);
    }

    // ✅ FIXED: Use ML predictions for future years
    public float getExtentForYear(int year, int month, String region) {
        // Use ML predictions for future years (North pole, September only)
        if (year > 2025 && region.equals(NORTH) && month == 9 && mlPredictions != null) {
            float prediction = mlPredictions.getPredictionForYear(year);
            if (!Float.isNaN(prediction)) {
                return prediction;
            }
        }
        
        IceRecord exact = getRecord(year, month, region);
        if (exact != null) return exact.extent;

        int prevY = year - 1, nextY = year + 1;
        while (prevY >= minYear && getRecord(prevY, month, region) == null) prevY--;
        while (nextY <= maxYear && getRecord(nextY, month, region) == null) nextY++;

        IceRecord prev = getRecord(prevY, month, region);
        IceRecord next = getRecord(nextY, month, region);

        if (prev == null && next == null) return region.equals(NORTH) ? baselineNorth : baselineSouth;
        if (prev == null) return next.extent;
        if (next == null) return extrapolate(year, month, region);

        float t = (float)(year - prevY) / (nextY - prevY);
        return prev.extent + t * (next.extent - prev.extent);
    }
    
    // =========================================================================
    // ✅ ML INTEGRATION METHODS - ADDED FOR POLAR ICE PANEL
    // =========================================================================
    
    /**
     * Get historical ice extent as array (for ML predictions)
     * Returns September data for north pole from minYear to maxYear
     */
    public double[] getHistoricalExtent() {
        Map<Integer, Double> northData = getDataForPole("north");
        
        if (northData.isEmpty()) {
            System.err.println("⚠️ No historical data available!");
            return new double[]{7.0, 6.9, 6.8};  // Fallback
        }
        
        int minYear = northData.keySet().stream().min(Integer::compare).orElse(1979);
        int maxYear = northData.keySet().stream().max(Integer::compare).orElse(2025);
        
        double[] extent = new double[maxYear - minYear + 1];
        
        for (int i = 0; i < extent.length; i++) {
            int year = minYear + i;
            extent[i] = northData.getOrDefault(year, 7.0);
        }
        
        System.out.println("✅ Historical extent array: " + extent.length + " years (" + minYear + "-" + maxYear + ")");
        return extent;
    }

    /**
     * Get annual data as map (for visualization)
     * Returns September data for north pole
     */
    public Map<Integer, Double> getAnnualData() {
        return getDataForPole("north");
    }

    /**
     * Get September data for specific pole as Map<Year, Extent>
     * Used by ML visualization and predictions
     * 
     * @param pole "north" or "south" (case-insensitive)
     * @return Map where key=year, value=September ice extent in million km²
     */
    public Map<Integer, Double> getDataForPole(String pole) {
        Map<Integer, Double> data = new HashMap<>();
        
        // Convert "north"/"south" to internal "N"/"S" format
        String region = pole.equalsIgnoreCase("north") ? NORTH : SOUTH;
        
        // Get September records (month 9) for this pole
        for (int year = getMinYear(); year <= getMaxYear(); year++) {
            IceRecord record = getRecord(year, 9, region);
            if (record != null) {
                data.put(year, (double) record.extent);
            }
        }
        
        // If no records found, try to generate from synthetic data
        if (data.isEmpty()) {
            System.err.println("⚠️ No records found for pole: " + pole + ", using synthetic data");
            for (int year = 1979; year <= 2025; year++) {
                float extent = getSeptemberExtent(year, region);
                if (extent > 0) {
                    data.put(year, (double) extent);
                }
            }
        }
        
        System.out.println("✅ getDataForPole('" + pole + "'): " + data.size() + " years of data");
        return data;
    }

    private float extrapolate(int targetYear, int month, String region) {
        int count = 0; float sumDelta = 0;
        for (int y = maxYear - 9; y < maxYear; y++) {
            IceRecord a = getRecord(y, month, region);
            IceRecord b = getRecord(y + 1, month, region);
            if (a != null && b != null) { sumDelta += (b.extent - a.extent); count++; }
        }
        float trend = (count > 0) ? (sumDelta / count) : -0.04f;

        IceRecord last = getRecord(maxYear, month, region);
        float lastExt = (last != null) ? last.extent : getExtentForYear(maxYear - 1, month, region);

        return Math.max(lastExt + trend * (targetYear - maxYear), 0.5f);
    }

    public float getMeltFraction(int year, String region) {
        float baseline = region.equals(NORTH) ? baselineNorth : baselineSouth;
        float current = getSeptemberExtent(year, region);
        return Math.max(0f, Math.min(1f, (baseline - current) / baseline));
    }

    public float getNormalized(int year, String region) {
        return 1.0f - getMeltFraction(year, region);
    }

    public float getAnnualTrend(String region, int lastNYears) {
        int count = 0; float sum = 0;
        for (int y = maxYear - lastNYears; y < maxYear; y++) {
            IceRecord a = getRecord(y, 9, region);
            IceRecord b = getRecord(y + 1, 9, region);
            if (a != null && b != null) { sum += (b.extent - a.extent); count++; }
        }
        return count > 0 ? sum / count : 0f;
    }

    public String getImagePath(int year, String region) {
        return getImagePath(year, 9, region);
    }

    public String getImagePath(int year, int month, String region) {
        String key = region + "_" + year + "_" + String.format("%02d", month);
        String path = imagePaths.get(key);
        
        if (path == null && year >= 1979 && year <= 2025) {
            System.err.println("   ⚠️  No image for key: " + key);
        }
        
        return path;
    }

    public boolean hasImage(int year, String region) {
        return getImagePath(year, region) != null;
    }

    public List<Integer> getImageYears(String region) {
        List<Integer> years = new ArrayList<>();
        for (String key : imagePaths.keySet()) {
            if (key.startsWith(region + "_")) {
                try {
                    String[] parts = key.split("_");
                    years.add(Integer.parseInt(parts[1]));
                } catch (Exception ignored) {}
            }
        }
        Collections.sort(years);
        return new ArrayList<>(new LinkedHashSet<>(years));
    }

    public List<IceRecord> getAllRecords(String region, int month) {
        List<IceRecord> list = new ArrayList<>();
        for (int y = minYear; y <= maxYear; y++) {
            IceRecord r = getRecord(y, month, region);
            if (r != null) list.add(r);
        }
        return list;
    }

    public List<IceRecord> getSeptemberRecords(String region) {
        return getAllRecords(region, 9);
    }
    

    public int getMinYear() { return minYear == Integer.MAX_VALUE ? 1979 : minYear; }
    public int getMaxYear() { return maxYear == Integer.MIN_VALUE ? 2025 : maxYear; }
    public int[] getYearRange() { return new int[]{ getMinYear(), getMaxYear() }; }
    public float getBaselineNorth() { return baselineNorth; }
    public float getBaselineSouth() { return baselineSouth; }
}