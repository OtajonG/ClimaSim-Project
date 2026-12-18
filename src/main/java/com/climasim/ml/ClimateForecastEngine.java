package com.climasim.ml;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import smile.data.DataFrame;
import smile.data.formula.Formula;
import smile.regression.LinearModel;
import smile.regression.RidgeRegression;

/**
 * Self-contained annual climate forecaster. Models are trained only from
 * classpath observations and use a chronological holdout for reported errors.
 * The bundled SSP CSVs currently contain formula-generated scenario paths, so
 * their provenance is deliberately reported as a formula fallback.
 */
public final class ClimateForecastEngine {
    private static volatile ClimateForecastEngine instance;
    public enum Scenario {
        SSP126("SSP1-2.6 Low", "ssp126"),
        SSP245("SSP2-4.5 Moderate", "ssp245"),
        SSP585("SSP5-8.5 High", "ssp585");

        private final String displayName;
        private final String resourceName;
        Scenario(String displayName, String resourceName) {
            this.displayName = displayName;
            this.resourceName = resourceName;
        }
        public String displayName() { return displayName; }
        public static Scenario fromDisplayName(String name) {
            if (name != null) for (Scenario scenario : values())
                if (scenario.displayName.equalsIgnoreCase(name) || scenario.name().equalsIgnoreCase(name)) return scenario;
            return SSP245;
        }
    }

    public enum Indicator { TEMPERATURE, CO2, SEA_LEVEL, POLAR_ICE, POLAR_ICE_SOUTH, OCEAN_PH, FOREST, EXTREME_WEATHER }
    public enum Provenance { OBSERVED, SMILE_ML_FORECAST, CMIP6_SSP_SCENARIO, FORMULA_FALLBACK }

    public record Estimate(double value, double lowerBound, double upperBound,
                           double rmse, double mae, Provenance provenance) {}

    public record Forecast(int year, Scenario scenario, Map<Indicator, Estimate> estimates,
                           double annualMitigationGt, double temperatureMitigationDelta,
                           double co2MitigationDelta) {
        public Estimate estimate(Indicator indicator) { return estimates.get(indicator); }
    }

    private record Sample(double time, double value) {}
    private record Validation(double rmse, double mae) {}
    private record ScenarioRow(double temperature, double ice, double co2) {}
    private static final String TEMP_PATH = "/data/climate/generaldataunnecassary/global_temp_anomaly.csv";
    private static final String CO2_PATH = "/data/climate/CO2/co2_annmean_gl.csv";
    private static final String SEA_LEVEL_PATH = "/data/climate/sealevel/sea_level_data.txt";
    private static final String NORTH_ICE_PATH = "/data/polar_ice/north/N_09_extent_v4.0.csv";
    private static final String SOUTH_ICE_PATH = "/data/polar_ice/south/S_09_extent_v4.0.csv";
    private static final String FOREST_PATH = "/data/deforestation/forest_area,_1990_-_2025,_million_ha.csv";
    private static final String DISASTER_PATH = "/data/climate/disaster/emdat_disasters.csv";
    private static final String PH_PATH = "/data/climate/ocean_ph/ocean_ph_ensemble.json";
    private final ObjectMapper json = new ObjectMapper();
    private final EnumMap<Indicator, List<Sample>> series = new EnumMap<>(Indicator.class);
    private final EnumMap<Indicator, LinearModel> models = new EnumMap<>(Indicator.class);
    private final EnumMap<Indicator, Validation> validation = new EnumMap<>(Indicator.class);
    private final Map<Scenario, Map<Integer, ScenarioRow>> scenarios = new EnumMap<>(Scenario.class);

    public static ClimateForecastEngine getInstance() {
        ClimateForecastEngine value = instance;
        if (value == null) {
            synchronized (ClimateForecastEngine.class) {
                value = instance;
                if (value == null) instance = value = new ClimateForecastEngine();
            }
        }
        return value;
    }

    public ClimateForecastEngine() {
        loadTemperature();
        loadCo2();
        loadSeaLevel();
        loadIce();
        loadForest();
        loadDisasters();
        loadPH();
        for (Indicator indicator : Indicator.values()) fit(indicator);
        for (Scenario scenario : Scenario.values()) scenarios.put(scenario, loadScenario(scenario));
    }

    public Forecast forecast(int year, Scenario scenario, double annualMitigationGt) {
        Scenario selected = scenario == null ? Scenario.SSP245 : scenario;
        double mitigation = sanitizeAnnualMitigationGt(annualMitigationGt);
        int projectionYear = Math.max(2025, year);
        double yearsMitigated = Math.max(0, projectionYear - 2025);
        double cumulativeAvoidedGt = mitigation * yearsMitigated;
        double co2Delta = -cumulativeAvoidedGt * 0.0602;
        double temperatureDelta = -cumulativeAvoidedGt * 0.00045;

        EnumMap<Indicator, Estimate> estimates = new EnumMap<>(Indicator.class);
        Estimate temperatureBase = estimate(Indicator.TEMPERATURE, year, Provenance.OBSERVED);
        Estimate co2Base = estimate(Indicator.CO2, year, Provenance.OBSERVED);
        Estimate iceBase = estimate(Indicator.POLAR_ICE, year, Provenance.OBSERVED);
        Estimate seaBase = estimate(Indicator.SEA_LEVEL, year, Provenance.OBSERVED);
        Estimate phBase = estimate(Indicator.OCEAN_PH, year, Provenance.OBSERVED);
        Estimate forestBase = estimate(Indicator.FOREST, year, Provenance.OBSERVED);
        Estimate weatherBase = estimate(Indicator.EXTREME_WEATHER, year, Provenance.OBSERVED);
        Estimate southIceBase = estimate(Indicator.POLAR_ICE_SOUTH, year, Provenance.OBSERVED);
        double temperature = temperatureBase.value();
        double co2 = co2Base.value();
        double ice = iceBase.value();
        double sea = seaBase.value();
        double ph = phBase.value();
        double forest = forestBase.value();
        double weather = weatherBase.value();
        double southIce = southIceBase.value();
        Provenance temperatureProvenance = temperatureBase.provenance();
        Provenance co2Provenance = co2Base.provenance();
        Provenance iceProvenance = iceBase.provenance();
        Provenance seaProvenance = seaBase.provenance();
        Provenance phProvenance = phBase.provenance();
        Provenance forestProvenance = forestBase.provenance();
        Provenance weatherProvenance = weatherBase.provenance();
        Provenance southIceProvenance = southIceBase.provenance();
        if (year > lastYear(Indicator.TEMPERATURE)) {
            ScenarioRow row = scenarioRow(selected, year);
            ScenarioRow base = scenarioRow(selected, Math.min(2024, lastScenarioYear(selected)));
            if (row != null && base != null) {
                temperature = latest(Indicator.TEMPERATURE) + row.temperature - base.temperature;
                co2 = latest(Indicator.CO2) + row.co2 - base.co2;
                ice = Math.max(0.0, latest(Indicator.POLAR_ICE) + row.ice - base.ice);
                temperatureProvenance = Provenance.FORMULA_FALLBACK;
                co2Provenance = Provenance.FORMULA_FALLBACK;
                iceProvenance = Provenance.FORMULA_FALLBACK;
            } else {
                temperature = predict(Indicator.TEMPERATURE, year);
                co2 = predict(Indicator.CO2, year);
                ice = predict(Indicator.POLAR_ICE, year);
                temperatureProvenance = modelProvenance(Indicator.TEMPERATURE);
                co2Provenance = modelProvenance(Indicator.CO2);
                iceProvenance = modelProvenance(Indicator.POLAR_ICE);
            }

            temperature += temperatureDelta;
            co2 = Math.max(0.0, co2 + co2Delta);
            // Explicit transparent response proxies driven by the mitigated temperature / CO2 change.
            sea = Math.max(0.0, predict(Indicator.SEA_LEVEL, year) + temperatureDelta * 35.0);
            ph = predict(Indicator.OCEAN_PH, year) - co2Delta * 0.00067;
            ice = Math.max(0.0, ice - temperatureDelta * 0.75);
            southIce = Math.max(0.0, predict(Indicator.POLAR_ICE_SOUTH, year) - temperatureDelta * 0.35);
            forest = predict(Indicator.FOREST, year);
            weather = Math.max(0.0, predict(Indicator.EXTREME_WEATHER, year) + temperatureDelta * 20.0);
            seaProvenance = modelProvenance(Indicator.SEA_LEVEL);
            phProvenance = modelProvenance(Indicator.OCEAN_PH);
            southIceProvenance = modelProvenance(Indicator.POLAR_ICE_SOUTH);
            forestProvenance = modelProvenance(Indicator.FOREST);
            weatherProvenance = modelProvenance(Indicator.EXTREME_WEATHER);
        }

        estimates.put(Indicator.TEMPERATURE, makeEstimate(Indicator.TEMPERATURE, temperature, year, temperatureProvenance));
        estimates.put(Indicator.CO2, makeEstimate(Indicator.CO2, co2, year, co2Provenance));
        estimates.put(Indicator.POLAR_ICE, makeEstimate(Indicator.POLAR_ICE, ice, year, iceProvenance));
        estimates.put(Indicator.POLAR_ICE_SOUTH, makeEstimate(Indicator.POLAR_ICE_SOUTH, southIce, year, southIceProvenance));
        estimates.put(Indicator.SEA_LEVEL, makeEstimate(Indicator.SEA_LEVEL, sea, year, seaProvenance));
        estimates.put(Indicator.OCEAN_PH, makeEstimate(Indicator.OCEAN_PH, ph, year, phProvenance));
        estimates.put(Indicator.FOREST, makeEstimate(Indicator.FOREST, forest, year, forestProvenance));
        estimates.put(Indicator.EXTREME_WEATHER, makeEstimate(Indicator.EXTREME_WEATHER, weather, year, weatherProvenance));

        return new Forecast(year, selected, Map.copyOf(estimates), mitigation, temperatureDelta, co2Delta);
    }

    /** Non-finite adoption totals are treated as no mitigation; finite totals are capped. */
    public static double sanitizeAnnualMitigationGt(double annualMitigationGt) {
        if (!Double.isFinite(annualMitigationGt)) return 0.0;
        return clamp(annualMitigationGt, 0.0, 50.0);
    }

    public ValidationMetrics metrics(Indicator indicator) {
        Validation value = validation.getOrDefault(indicator, new Validation(0.0, 0.0));
        return new ValidationMetrics(value.rmse, value.mae);
    }
    public record ValidationMetrics(double rmse, double mae) {}

    private Provenance modelProvenance(Indicator indicator) {
        return models.containsKey(indicator) ? Provenance.SMILE_ML_FORECAST : Provenance.FORMULA_FALLBACK;
    }

    private Estimate estimate(Indicator indicator, int year, Provenance provenance) {
        double observed = findExact(indicator, year);
        if (Double.isFinite(observed)) return makeEstimate(indicator, observed, year, provenance);
        double value = predict(indicator, year);
        Provenance actual = year > lastYear(indicator) ? Provenance.SMILE_ML_FORECAST : Provenance.FORMULA_FALLBACK;
        return makeEstimate(indicator, value, year, actual);
    }

    private Estimate makeEstimate(Indicator indicator, double value, int year, Provenance provenance) {
        if (!Double.isFinite(value)) value = latest(indicator);
        Validation v = validation.getOrDefault(indicator, new Validation(0.0, 0.0));
        double margin = year > lastYear(indicator) ? 1.96 * v.rmse : 0.0;
        return new Estimate(value, value - margin, value + margin, v.rmse, v.mae, provenance);
    }

    private void fit(Indicator indicator) {
        List<Sample> values = series.getOrDefault(indicator, List.of()).stream()
            .filter(s -> Double.isFinite(s.time) && Double.isFinite(s.value)).sorted(Comparator.comparingDouble(Sample::time)).toList();
        if (values.size() < 5) return;
        int holdout = isSeasonal(indicator)
            ? Math.min(8 * 12, Math.max(2, values.size() / 5))
            : Math.min(10, Math.max(2, values.size() / 5));
        int split = values.size() - holdout;
        if (indicator == Indicator.FOREST || indicator == Indicator.EXTREME_WEATHER) {
            double squared = 0.0, absolute = 0.0;
            List<Sample> training = values.subList(0, split);
            for (int i = split; i < values.size(); i++) {
                double error = formulaTrend(indicator, training, values.get(i).time) - values.get(i).value;
                squared += error * error;
                absolute += Math.abs(error);
            }
            validation.put(indicator, new Validation(Math.sqrt(squared / holdout), absolute / holdout));
            return;
        }
        LinearModel validationModel = train(indicator, values.subList(0, split));
        double squared = 0, absolute = 0;
        for (int i = split; i < values.size(); i++) {
            Sample sample = values.get(i);
            double error = validationModel.predict(features(indicator, sample.time)) - sample.value;
            squared += error * error;
            absolute += Math.abs(error);
        }
        validation.put(indicator, new Validation(Math.sqrt(squared / holdout), absolute / holdout));
        models.put(indicator, train(indicator, values));
    }

    private LinearModel train(Indicator indicator, List<Sample> values) {
        int featureCount = isSeasonal(indicator) ? 4 : 2;
        double[][] rows = new double[values.size()][featureCount + 1];
        for (int i = 0; i < values.size(); i++) {
            double[] x = features(indicator, values.get(i).time);
            System.arraycopy(x, 0, rows[i], 0, x.length);
            rows[i][featureCount] = values.get(i).value;
        }
        DataFrame frame = isSeasonal(indicator)
            ? DataFrame.of(rows, "t", "t2", "seasonSin", "seasonCos", "value")
            : DataFrame.of(rows, "t", "t2", "value");
        return RidgeRegression.fit(Formula.lhs("value"), frame, 0.001);
    }

    private double predict(Indicator indicator, int year) {
        LinearModel model = models.get(indicator);
        if (model == null) return formulaTrend(indicator,
            series.getOrDefault(indicator, List.of()), year);
        double modelTime = isPolarIce(indicator) ? year + 8.0 / 12.0 : year;
        double value = model.predict(features(indicator, modelTime));
        return Double.isFinite(value) ? value : latest(indicator);
    }

    private static double formulaTrend(Indicator indicator, List<Sample> history, double time) {
        List<Sample> values = history.stream().sorted(Comparator.comparingDouble(Sample::time)).toList();
        if (values.isEmpty()) return 0.0;
        Sample last = values.get(values.size() - 1);
        if (values.size() < 2 || time <= last.time) return last.value;
        if (indicator == Indicator.EXTREME_WEATHER) {
            // EM-DAT's latest year may be partial; use a recent multi-year baseline
            // instead of extrapolating that incomplete count as a steep decline.
            int from = Math.max(0, values.size() - 10);
            return values.subList(from, values.size()).stream().mapToDouble(Sample::value).average().orElse(last.value);
        }
        Sample previous = values.get(values.size() - 2);
        double years = last.time - previous.time;
        double slope = years <= 0 ? 0.0 : (last.value - previous.value) / years;
        return Math.max(0.0, last.value + slope * (time - last.time));
    }

    private static double[] features(Indicator indicator, double time) {
        double t = (time - 2000.0) / 100.0;
        if (!isSeasonal(indicator)) return new double[] { t, t * t };
        double season = 2.0 * Math.PI * (time - Math.floor(time));
        return new double[] { t, t * t, Math.sin(season), Math.cos(season) };
    }

    private static boolean isSeasonal(Indicator indicator) {
        return indicator == Indicator.SEA_LEVEL || isPolarIce(indicator);
    }

    private static boolean isPolarIce(Indicator indicator) {
        return indicator == Indicator.POLAR_ICE || indicator == Indicator.POLAR_ICE_SOUTH;
    }

    private double findExact(Indicator indicator, int year) {
        if (isPolarIce(indicator)) {
            return series.getOrDefault(indicator, List.of()).stream()
                .filter(s -> (int) Math.floor(s.time + 1e-9) == year
                    && Math.abs((s.time - Math.floor(s.time)) - 8.0 / 12.0) < 0.001)
                .mapToDouble(Sample::value).findFirst().orElse(Double.NaN);
        }
        return series.getOrDefault(indicator, List.of()).stream()
            .filter(s -> (int) Math.floor(s.time + 1e-9) == year)
            .mapToDouble(Sample::value).average().orElse(Double.NaN);
    }
    private int lastYear(Indicator indicator) {
        return series.getOrDefault(indicator, List.of()).stream().mapToInt(s -> (int) Math.floor(s.time)).max().orElse(0);
    }
    private double latest(Indicator indicator) {
        if (isPolarIce(indicator)) {
            return series.getOrDefault(indicator, List.of()).stream()
                .filter(s -> Math.abs((s.time - Math.floor(s.time)) - 8.0 / 12.0) < 0.001)
                .max(Comparator.comparingDouble(Sample::time)).map(Sample::value).orElse(0.0);
        }
        return series.getOrDefault(indicator, List.of()).stream().max(Comparator.comparingDouble(Sample::time))
            .map(Sample::value).orElse(0.0);
    }

    private void loadTemperature() {
        List<Sample> values = new ArrayList<>();
        try (BufferedReader r = reader(TEMP_PATH)) {
            r.readLine(); // GISTEMP title row
            String header = r.readLine();
            if (header == null) return;
            String[] headings = header.split(",", -1);
            int jd = indexOf(headings, "J-D");
            String line;
            while ((line = r.readLine()) != null) {
                String[] p = line.split(",", -1);
                try {
                    int year = Integer.parseInt(p[0].trim());
                    Double anomaly = jd >= 0 && jd < p.length ? number(p[jd]) : null;
                    if (anomaly == null) {
                        double sum = 0; int count = 0;
                        for (int i = 1; i <= 12 && i < p.length; i++) {
                            Double month = number(p[i]); if (month != null) { sum += month; count++; }
                        }
                        if (count > 0) anomaly = sum / count;
                    }
                    if (anomaly != null) values.add(new Sample(year, anomaly));
                } catch (RuntimeException ignored) {}
            }
        } catch (Exception e) { warn(TEMP_PATH, e); }
        series.put(Indicator.TEMPERATURE, values);
    }

    private void loadCo2() {
        List<Sample> values = new ArrayList<>();
        try (BufferedReader r = reader(CO2_PATH)) {
            String line; r.readLine();
            while ((line = r.readLine()) != null) {
                String[] p = line.split(",", -1);
                try { values.add(new Sample(Double.parseDouble(p[0].trim()), Double.parseDouble(p[1].trim()))); }
                catch (RuntimeException ignored) {}
            }
        } catch (Exception e) { warn(CO2_PATH, e); }
        series.put(Indicator.CO2, values);
    }

    private void loadSeaLevel() {
        List<Sample> monthly = new ArrayList<>();
        try (BufferedReader r = reader(SEA_LEVEL_PATH)) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.startsWith("HDR") || line.isBlank()) continue;
                String[] p = line.trim().split("\\s+");
                try {
                    double decimalYear = Double.parseDouble(p[0]);
                    double millimeters = Double.parseDouble(p[1]) * 10.0;
                    monthly.add(new Sample(decimalYear, millimeters));
                } catch (RuntimeException ignored) {}
            }
        } catch (Exception e) { warn(SEA_LEVEL_PATH, e); }
        // Keep monthly observations for fitting; findExact() uses their true annual means.
        series.put(Indicator.SEA_LEVEL, monthly);
        monthly.sort(Comparator.comparingDouble(Sample::time));
    }

    private void loadIce() {
        series.put(Indicator.POLAR_ICE, loadIceHemisphere(NORTH_ICE_PATH, "N_09"));
        series.put(Indicator.POLAR_ICE_SOUTH, loadIceHemisphere(SOUTH_ICE_PATH, "S_09"));
    }

    private List<Sample> loadIceHemisphere(String septemberPath, String monthPrefix) {
        List<Sample> values = new ArrayList<>();
        for (int month = 1; month <= 12; month++) {
            String path = septemberPath.replace(monthPrefix, String.format("%s%02d", monthPrefix.substring(0, 2), month));
            try (BufferedReader r = reader(path)) {
                String line = r.readLine();
                String[] headings = line == null ? new String[0] : line.split(",", -1);
                int yearIndex = indexOf(headings, "year");
                int extentIndex = indexOf(headings, "extent");
                while ((line = r.readLine()) != null) {
                    String[] p = line.split(",", -1);
                    try {
                        int year = Integer.parseInt(p[Math.max(0, yearIndex)].trim());
                        double extent = Double.parseDouble(p[Math.max(0, extentIndex)].trim());
                        if (extent > 0.0 && extent < 20.0)
                            values.add(new Sample(year + (month - 1) / 12.0, extent));
                    } catch (RuntimeException ignored) {}
                }
            } catch (Exception e) { warn(path, e); }
        }
        values.sort(Comparator.comparingDouble(Sample::time));
        return values;
    }

    private void loadForest() {
        List<Sample> values = new ArrayList<>();
        try (BufferedReader r = reader(FOREST_PATH)) {
            String line = r.readLine();
            String[] headers = line == null ? new String[0] : line.replace("\"", "").split(",", -1);
            int yearIndex = indexOf(headers, "column");
            int valueIndex = indexOf(headers, "value");
            while ((line = r.readLine()) != null) {
                String[] p = line.replace("\"", "").split(",", -1);
                try { values.add(new Sample(Double.parseDouble(p[Math.max(0, yearIndex)].trim()),
                    Double.parseDouble(p[Math.max(0, valueIndex)].trim()))); }
                catch (RuntimeException ignored) {}
            }
        } catch (Exception e) { warn(FOREST_PATH, e); }
        series.put(Indicator.FOREST, values);
    }

    private void loadDisasters() {
        Map<Integer, Integer> counts = new TreeMap<>();
        try (BufferedReader r = reader(DISASTER_PATH)) {
            String header = r.readLine();
            int yearIndex = indexOf(header == null ? new String[0] : csvFields(header), "Start Year");
            String line;
            while ((line = r.readLine()) != null) {
                String[] p = csvFields(line);
                if (yearIndex < 0 || yearIndex >= p.length) continue;
                try { counts.merge(Integer.parseInt(p[yearIndex].trim()), 1, Integer::sum); }
                catch (RuntimeException ignored) {}
            }
        } catch (Exception e) { warn(DISASTER_PATH, e); }
        series.put(Indicator.EXTREME_WEATHER, counts.entrySet().stream()
            .map(e -> new Sample(e.getKey(), e.getValue())).toList());
    }

    private void loadPH() {
        List<Sample> values = new ArrayList<>();
        try (InputStream is = resource(PH_PATH)) {
            if (is == null) return;
            JsonNode root = json.readTree(is);
            root.fields().forEachRemaining(e -> {
                try {
                    int year = Integer.parseInt(e.getKey());
                    if (year <= 2025) values.add(new Sample(year, e.getValue().asDouble()));
                }
                catch (RuntimeException ignored) {}
            });
        } catch (Exception e) { warn(PH_PATH, e); }
        series.put(Indicator.OCEAN_PH, values);
    }

    private Map<Integer, ScenarioRow> loadScenario(Scenario scenario) {
        Map<Integer, ScenarioRow> rows = new TreeMap<>();
        String path = "/data/cmip6/CMIP6_" + scenario.resourceName + ".csv";
        try (BufferedReader r = reader(path)) {
            String line; r.readLine();
            while ((line = r.readLine()) != null) {
                String[] p = line.split(",", -1);
                try { rows.put(Integer.parseInt(p[0]), new ScenarioRow(Double.parseDouble(p[1]),
                    Double.parseDouble(p[2]), Double.parseDouble(p[3]))); }
                catch (RuntimeException ignored) {}
            }
        } catch (Exception e) { warn(path, e); }
        return rows;
    }
    private ScenarioRow scenarioRow(Scenario scenario, int year) { return scenarios.getOrDefault(scenario, Map.of()).get(year); }
    private int lastScenarioYear(Scenario scenario) { return scenarios.getOrDefault(scenario, Map.of()).keySet().stream().mapToInt(Integer::intValue).max().orElse(2024); }

    private static BufferedReader reader(String path) throws IOException {
        InputStream is = resource(path);
        if (is == null) throw new IOException("Classpath resource missing: " + path);
        return new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
    }
    private static InputStream resource(String path) { return ClimateForecastEngine.class.getResourceAsStream(path); }
    private static Double number(String text) {
        if (text == null || text.isBlank() || text.contains("*")) return null;
        try { double d = Double.parseDouble(text.trim()); return Double.isFinite(d) ? d : null; }
        catch (NumberFormatException ex) { return null; }
    }
    private static int indexOf(String[] values, String key) {
        for (int i = 0; i < values.length; i++) if (values[i].trim().equalsIgnoreCase(key)) return i;
        return -1;
    }
    private static String[] csvFields(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    field.append('"');
                    i++;
                } else {
                    quoted = !quoted;
                }
            } else if (c == ',' && !quoted) {
                fields.add(field.toString());
                field.setLength(0);
            } else {
                field.append(c);
            }
        }
        fields.add(field.toString());
        return fields.toArray(String[]::new);
    }
    private static double clamp(double x, double lo, double hi) { return Math.max(lo, Math.min(hi, x)); }
    private static void warn(String path, Exception e) { System.err.println("[Forecast] Could not load " + path + ": " + e.getMessage()); }
}
