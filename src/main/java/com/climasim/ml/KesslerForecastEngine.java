package com.climasim.ml;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

import smile.data.DataFrame;
import smile.data.formula.Formula;
import smile.math.MathEx;
import smile.regression.LinearModel;
import smile.regression.RidgeRegression;

/** Real-catalog historical forecaster plus explicitly illustrative scenario surrogate. */
public final class KesslerForecastEngine {
    public static final int FIRST_YEAR = 1957;
    public static final int LAST_YEAR = 2100;
    public static final int NOT_REACHED_YEAR = LAST_YEAR + 1;
    /** Relative-to-current orbital population index, not a physical debris density. */
    public static final double CRITICAL_DENSITY = 2.0;
    public static final double CASCADE_DENSITY = 8.0;
    /** Relative catalog population index used to flag elevated congestion risk. */
    public static final double ELEVATED_RISK_DENSITY = 1.0;
    /** Fragment production must reach half of natural debris decay for persistent onset. */
    public static final double ONSET_FRAGMENT_DECAY_FRACTION = 0.50;
    public static final double MIN_EVENT_PROBABILITY_TO_REPORT_YEAR = 0.50;
    public static final String HISTORICAL_PROVENANCE = KesslerDatasetLoader.PROVENANCE;
    public static final String SURROGATE_PROVENANCE =
        "Smile 3.1.1 ML surrogate on real-seeded multi-shell rollouts (illustrative, not operational NASA/ESA prediction)";
    public static final String FALLBACK_PROVENANCE = "Formula fallback (training / dataset missing)";

    private static final int HOLDOUT_YEARS = 8;
    private static final String[] HISTORICAL_COLUMNS = {
        "yearFraction", "logPopulation", "logLaunches", "netAccumulation", "acceleration",
        "logGrowth", "post2019", "decayShare", "target"
    };
    private static final String[] SURROGATE_COLUMNS = {
        "yearFraction", "logPopulation", "growth", "deorbit", "fragmentation",
        "logLaunches", "densityGrowth", "densityDeorbit", "target"
    };
    private static final double[] GROWTH_GRID = {0.5, 1.0, 1.5, 2.0};
    private static final double[] DEORBIT_GRID = {0.0, 0.05, 0.10, 0.20};
    private static final double[] FRAGMENTATION_GRID = {1.0, 2.0, 4.0};
    private static final int[] START_YEAR_GRID = {1957, 1985, 2000, 2026};
    private static final int[] PROBABILITY_HORIZONS = {10, 25, 50, LAST_YEAR};
    private static final double COLLISION_RATE_SCALE = 1.0e-7;
    private static final int FRAGMENTS_PER_EFFECTIVE_COLLISION = 18;
    private static final int RUNAWAY_PERSISTENCE_YEARS = 5;
    private static final int ONSET_PERSISTENCE_YEARS = 3;

    public record Score(double rmse, double mae, double mape) {}

    public record HistoricalMetrics(Score smileOneStep, Score linearOlsOneStep,
                                    Score persistenceOneStep, Score dampedExponentialOneStep,
                                    Score smileRecursive, Score linearOlsRecursive,
                                    Score persistenceRecursive, Score dampedExponentialRecursive,
                                    int firstHoldoutTargetYear, int lastHoldoutTargetYear,
                                    int sampleCount, double ridgeLambda) {
        // Preserve callers that display a single summary: use the harder recursive score.
        public Score smile() { return smileRecursive; }
        public Score linearOls() { return linearOlsRecursive; }
        public Score persistence() { return persistenceRecursive; }
    }

    public record SurrogateMetrics(double onsetRmse, double onsetMae, double cascadeRmse,
                                   double cascadeMae, double brierUncalibrated,
                                   double brierCalibrated, double baseRateBrier,
                                   double logLoss, int testSamples, int onsetTestCrossings,
                                   int cascadeTestCrossings,
                                   String splitDescription) {}

    public record AnnualProjection(int year, double nonlinearDensity, double lowerBound,
                                   double upperBound, double linearDensity,
                                   double observedDensity, boolean observed, boolean partialYear) {}

    public record Forecast(int selectedYear, double growthMultiplier, double deorbitRate,
                           double startingDensity, int elevatedRiskYear,
                           int onsetYear, int onsetUncertaintyYears,
                           int cascadeYear, int cascadeUncertaintyYears,
                           double cascadeProbability10Year, double cascadeProbability25Year,
                           double cascadeProbability50Year, double cascadeProbabilityBy2100,
                           double densityRmse, double densityMae, double densityMape,
                           double linearDensityRmse, double linearDensityMae, double linearDensityMape,
                           double persistenceDensityRmse, double persistenceDensityMae,
                           double persistenceDensityMape, double tippingRmse, double tippingMae,
                           double tippingBrierScore, double tippingBrierUncalibrated,
                           double baseRateBrier, double tippingLogLoss,
                           double linearOnsetYear, String provenance, long loadMillis,
                           long trainingMillis, boolean smileModelsAvailable,
                           String primaryGrowthModel, double ridgeLambda,
                           KesslerDatasetSnapshot datasetSnapshot,
                           HistoricalMetrics historicalMetrics, SurrogateMetrics surrogateMetrics,
                           List<AnnualProjection> timeline) {
        public Forecast { timeline = List.copyOf(timeline); }
        public boolean usedSmileModels() { return smileModelsAvailable; }
        public String elevatedRiskLabel() { return elevatedRiskYear >= NOT_REACHED_YEAR ? "Not reached by 2100" : Integer.toString(elevatedRiskYear); }
        public String onsetLabel() { return onsetYear >= NOT_REACHED_YEAR ? "Not reached by 2100" : Integer.toString(onsetYear); }
        public String cascadeLabel() { return cascadeYear >= NOT_REACHED_YEAR ? "Not reached by 2100" : Integer.toString(cascadeYear); }
    }

    private record HistoricalPoint(int year, long population, long launches, long decays,
                                   long leoTracked, long leoDebris) {}
    private record ScenarioRow(double[] features, int year, double initialScale,
                               double growth, double deorbit, double fragmentation,
                               int onsetYear, int cascadeYear) {}
    private record Rollout(int onsetYear, int cascadeYear, double endingPopulation) {}
    private record Calibrator(double slope, double intercept) {
        double apply(double logit) { return sigmoid(slope * logit + intercept); }
    }
    /** A fitted Smile model together with its training-only feature projection. */
    private record FittedModel(LinearModel model, int[] featureIndices) {
        FittedModel {
            featureIndices = featureIndices.clone();
        }

        double[] selectFeatures(double[] features) {
            double[] selected = new double[featureIndices.length];
            for (int i = 0; i < featureIndices.length; i++)
                selected[i] = features[featureIndices[i]];
            return selected;
        }
    }
    private record ModelBundle(FittedModel densityModel, FittedModel onsetModel,
                               FittedModel cascadeModel, HistoricalMetrics historicalMetrics,
                               SurrogateMetrics surrogateMetrics, Map<Integer, Calibrator> calibrators,
                               Method primaryGrowthMethod, long trainingMillis,
                               boolean trainingComplete, boolean trained) {
        ModelBundle { calibrators = Map.copyOf(calibrators); }
    }

    private volatile KesslerDatasetSnapshot datasetSnapshot;
    private volatile ModelBundle models = emptyBundle(false, 0L, null);
    private static volatile KesslerForecastEngine instance;

    public static KesslerForecastEngine getInstance() {
        KesslerForecastEngine value = instance;
        if (value == null) {
            synchronized (KesslerForecastEngine.class) {
                value = instance;
                if (value == null) instance = value = new KesslerForecastEngine();
            }
        }
        return value;
    }

    public KesslerForecastEngine() {
        this(new KesslerDatasetLoader());
    }

    KesslerForecastEngine(KesslerDatasetLoader loader) {
        Thread trainer = new Thread(() -> trainModels(loader), "kessler-real-catalog-training");
        trainer.setDaemon(true);
        trainer.setPriority(Thread.MIN_PRIORITY);
        trainer.start();
    }

    private void trainModels(KesslerDatasetLoader loader) {
        KesslerDatasetSnapshot loaded;
        try {
            loaded = loader.load();
        } catch (RuntimeException failure) {
            System.err.println("[KesslerDataset] load failed: " + failure.getMessage());
            loaded = null;
        }
        datasetSnapshot = loaded;
        long started = System.nanoTime();
        FittedModel density = null, onset = null, cascade = null;
        Method primaryGrowthMethod = Method.DAMPED_EXPONENTIAL;
        HistoricalMetrics historical = emptyHistoricalMetrics();
        SurrogateMetrics surrogate = emptySurrogateMetrics();
        Map<Integer, Calibrator> calibrators = Map.of();
        boolean trained = false;
        try {
            if (loaded == null || loaded.syntheticFallback() || loaded.annual().size() < 12)
                throw new IllegalStateException("real annual catalog history is unavailable or too short");
            MathEx.setSeed(0x4B4553534C45524CL);
            List<HistoricalPoint> history = history(loaded);
            HistoricalFit fit = trainHistorical(history, loaded.latestCompleteYear());
            density = fit.model;
            primaryGrowthMethod = fit.primaryMethod;
            historical = fit.metrics;
            ScenarioFit scenarioFit = trainScenarioModels(loaded, history);
            onset = scenarioFit.onset;
            cascade = scenarioFit.cascade;
            surrogate = scenarioFit.metrics;
            calibrators = scenarioFit.calibrators;
            trained = density != null && onset != null && cascade != null;
        } catch (RuntimeException failure) {
            System.err.println("[KesslerForecast] Smile model fit unavailable; formula fallback active: "
                + failure.getClass().getSimpleName() + ": " + failure.getMessage());
        }
        long elapsed = Math.max(0L, (System.nanoTime() - started) / 1_000_000L);
        models = new ModelBundle(density, onset, cascade, historical, surrogate, calibrators, primaryGrowthMethod,
            elapsed, true, trained);
        System.out.printf("[KesslerForecast] load=%d ms train=%d ms mode=%s growthPrimary=%s RidgeLambda=%.3f recursive8yRMSE(Smile/OLS/naive/damped)=%.3f/%.3f/%.3f/%.3f Brier(raw/cal/base)=%.4f/%.4f/%.4f%n",
            loaded == null ? 0L : loaded.loadMillis(), elapsed, trained ? "Smile+real" : "formula fallback",
            primaryGrowthMethod, historical.ridgeLambda(), historical.smileRecursive().rmse(), historical.linearOlsRecursive().rmse(), historical.persistenceRecursive().rmse(), historical.dampedExponentialRecursive().rmse(),
            surrogate.brierUncalibrated(), surrogate.brierCalibrated(), surrogate.baseRateBrier());
    }

    private record HistoricalFit(FittedModel model, HistoricalMetrics metrics, Method primaryMethod,
                                 double ridgeLambda) {}

    private HistoricalFit trainHistorical(List<HistoricalPoint> series, int latestYear) {
        int holdoutFirstInputYear = latestYear - HOLDOUT_YEARS;
        List<double[]> train = new ArrayList<>(), holdout = new ArrayList<>();
        for (int i = 0; i < series.size() - 1; i++) {
            HistoricalPoint current = series.get(i), next = series.get(i + 1);
            if (next.year() != current.year() + 1 || current.year() < FIRST_YEAR) continue;
            double growthTarget = logGrowth(current.population(), next.population());
            double[] row = historicalRow(series, i, growthTarget);
            if (current.year() < holdoutFirstInputYear) train.add(row); else holdout.add(row);
        }
        if (train.size() < 20 || holdout.size() < 5)
            throw new IllegalStateException("insufficient chronological annual samples: train=" + train.size() + " holdout=" + holdout.size());
        double validationLambda = selectRidgeLambda(train);
        FittedModel validation = fitModel(train, HISTORICAL_COLUMNS, validationLambda);
        Score smileOneStep = scoreOneStep(validation, series, holdout, holdoutFirstInputYear, Method.SMILE);
        Score linearOneStep = scoreOneStep(validation, series, holdout, holdoutFirstInputYear, Method.LINEAR_OLS);
        Score persistenceOneStep = scoreOneStep(validation, series, holdout, holdoutFirstInputYear, Method.PERSISTENCE);
        Score dampedOneStep = scoreOneStep(validation, series, holdout, holdoutFirstInputYear, Method.DAMPED_EXPONENTIAL);
        Score smileRecursive = scoreRecursive(validation, series, holdoutFirstInputYear, latestYear, Method.SMILE);
        Score linearRecursive = scoreRecursive(validation, series, holdoutFirstInputYear, latestYear, Method.LINEAR_OLS);
        Score persistenceRecursive = scoreRecursive(validation, series, holdoutFirstInputYear, latestYear, Method.PERSISTENCE);
        Score dampedRecursive = scoreRecursive(validation, series, holdoutFirstInputYear, latestYear, Method.DAMPED_EXPONENTIAL);

        List<double[]> finalRows = new ArrayList<>(train.size() + holdout.size());
        finalRows.addAll(train);
        finalRows.addAll(holdout);
        // The validation-selected penalty is reused for the final fit; holdout rows never
        // participate in hyperparameter selection.
        double finalLambda = validationLambda;
        FittedModel finalModel = fitModel(finalRows, HISTORICAL_COLUMNS, finalLambda);
        int firstTarget = latestYear - holdout.size() + 1;
        HistoricalMetrics metrics = new HistoricalMetrics(smileOneStep, linearOneStep,
            persistenceOneStep, dampedOneStep, smileRecursive, linearRecursive,
            persistenceRecursive, dampedRecursive, firstTarget, latestYear, holdout.size(), finalLambda);
        Method bestBaseline = minimumBaseline(metrics);
        Score bestBaselineScore = recursiveScore(metrics, bestBaseline);
        Method primary = smileRecursive.rmse() <= bestBaselineScore.rmse() * 1.10
            ? Method.SMILE : bestBaseline;
        return new HistoricalFit(finalModel, metrics, primary, finalLambda);
    }

    /** Select ridge strength using expanding, chronological folds within training rows only. */
    private static double selectRidgeLambda(List<double[]> rows) {
        double[] candidates = {0.01, 0.10, 1.0};
        if (rows.size() < 30) return 0.25;
        int block = Math.max(4, rows.size() / 8);
        int firstStart = Math.max(20, rows.size() - 2 * block);
        double bestLambda = candidates[0], bestRmse = Double.POSITIVE_INFINITY;
        for (double lambda : candidates) {
            double squared = 0.0;
            int count = 0;
            for (int start = firstStart; start < rows.size(); start += block) {
                int end = Math.min(rows.size(), start + block);
                if (end <= start) continue;
                FittedModel fold = fitModel(rows.subList(0, start), HISTORICAL_COLUMNS, lambda, false);
                for (int i = start; i < end; i++) {
                    double[] row = rows.get(i);
                    double current = Math.expm1(row[1]);
                    double actual = populationAfterGrowth(current, row[row.length - 1]);
                    double predictedRate = modelPredict(fold, Arrays.copyOf(row, row.length - 1), row[row.length - 1]);
                    double predicted = populationAfterGrowth(current, predictedRate);
                    squared += square(predicted - actual);
                    count++;
                }
            }
            double rmse = count == 0 ? Double.POSITIVE_INFINITY : safeSqrt(squared / count);
            if (rmse < bestRmse) { bestRmse = rmse; bestLambda = lambda; }
        }
        return bestLambda;
    }

    private enum Method { SMILE, LINEAR_OLS, PERSISTENCE, DAMPED_EXPONENTIAL }

    private static Method minimumBaseline(HistoricalMetrics metrics) {
        Method best = Method.LINEAR_OLS;
        double value = metrics.linearOlsRecursive().rmse();
        if (metrics.persistenceRecursive().rmse() < value) {
            best = Method.PERSISTENCE;
            value = metrics.persistenceRecursive().rmse();
        }
        if (metrics.dampedExponentialRecursive().rmse() < value) best = Method.DAMPED_EXPONENTIAL;
        return best;
    }

    private static Score recursiveScore(HistoricalMetrics metrics, Method method) {
        return switch (method) {
            case LINEAR_OLS -> metrics.linearOlsRecursive();
            case PERSISTENCE -> metrics.persistenceRecursive();
            case DAMPED_EXPONENTIAL -> metrics.dampedExponentialRecursive();
            case SMILE -> metrics.smileRecursive();
        };
    }

    private static double[] historicalRow(List<HistoricalPoint> series, int index, double target) {
        HistoricalPoint point = series.get(index);
        HistoricalPoint previous = index > 0 ? series.get(index - 1) : point;
        double population = Math.max(0.0, point.population());
        double previousPopulation = Math.max(0.0, previous.population());
        double launch = Math.max(0.0, point.launches());
        double net = clamp((launch - Math.max(0.0, point.decays())) / (population + 1.0), -1.0, 2.0, 0.0);
        double priorNet = clamp((Math.max(0.0, previous.launches() - previous.decays()))
            / (previousPopulation + 1.0), -1.0, 2.0, 0.0);
        // OWID debris rows are launch-year cohorts, not breakup-year observations.
        double decayShare = clamp(point.decays() / (population + 1.0), 0.0, 1.0, 0.0);
        return new double[] {
            (point.year() - FIRST_YEAR) / (double) (LAST_YEAR - FIRST_YEAR),
            Math.log1p(population), Math.log1p(launch), net, net - priorNet,
            Math.log((population + 1.0) / (previousPopulation + 1.0)),
            point.year() >= 2020 ? 1.0 : 0.0, decayShare, target
        };
    }

    private static Score scoreOneStep(FittedModel model, List<HistoricalPoint> history,
                                      List<double[]> holdout, int firstInputYear, Method method) {
        Line growthTrend = fitLine(history.stream().filter(p -> p.year() > FIRST_YEAR && p.year() <= firstInputYear)
            .map(p -> new double[] {p.year(), observedLogGrowth(history, p.year())}).toList());
        double dampedRate = recentDampedRate(history, firstInputYear);
        double squared = 0.0, absolute = 0.0, percentage = 0.0;
        for (double[] row : holdout) {
            int inputYear = (int) Math.round(row[0] * (LAST_YEAR - FIRST_YEAR) + FIRST_YEAR);
            HistoricalPoint current = findYear(history, inputYear);
            HistoricalPoint target = findYear(history, inputYear + 1);
            double actual = target == null ? 0.0 : target.population();
            double logRate = switch (method) {
                case SMILE -> modelPredict(model, Arrays.copyOf(row, row.length - 1), row[row.length - 1]);
                case LINEAR_OLS -> growthTrend.intercept() + growthTrend.slope() * (inputYear + 1.0);
                case PERSISTENCE -> 0.0;
                case DAMPED_EXPONENTIAL -> dampedRate;
            };
            double predicted = populationAfterGrowth(current == null ? 0.0 : current.population(), logRate);
            double error = predicted - actual;
            squared += error * error;
            absolute += Math.abs(error);
            percentage += Math.abs(error) / Math.max(1.0, Math.abs(actual));
        }
        return score(squared, absolute, percentage, holdout.size());
    }

    private static Score scoreRecursive(FittedModel model, List<HistoricalPoint> history,
                                        int firstInputYear, int lastYear, Method method) {
        List<HistoricalPoint> context = new ArrayList<>(history.stream()
            .filter(point -> point.year() <= firstInputYear).toList());
        List<double[]> knownGrowth = new ArrayList<>();
        for (HistoricalPoint point : context) if (point.year() > FIRST_YEAR)
            knownGrowth.add(new double[] {point.year(), observedLogGrowth(history, point.year())});
        Line growthTrend = fitLine(knownGrowth);
        double dampedRate = recentDampedRate(history, firstInputYear);
        double lastLaunches = context.isEmpty() ? 0.0 : context.get(context.size() - 1).launches();
        double decayRate = estimatedDecay(context);
        double squared = 0.0, absolute = 0.0, percentage = 0.0;
        int count = 0;
        for (int year = firstInputYear + 1; year <= lastYear; year++) {
            if (context.isEmpty()) break;
            HistoricalPoint current = context.get(context.size() - 1);
            double predicted;
            if (method == Method.SMILE) {
                predicted = predictPopulation(model, context, current.year(), current.population(),
                    lastLaunches, 0.0, context.size() < 2 ? 0.0 : netRatio(context.get(context.size() - 2)));
            } else {
                double logRate = switch (method) {
                    case LINEAR_OLS -> growthTrend.intercept() + growthTrend.slope() * year;
                    case PERSISTENCE -> 0.0;
                    case DAMPED_EXPONENTIAL -> dampedRate;
                    default -> 0.0;
                };
                predicted = populationAfterGrowth(current.population(), logRate);
            }
            predicted = clamp(predicted, 0.0, 1.0e9, current.population());
            HistoricalPoint actual = findYear(history, year);
            if (actual != null) {
                double error = predicted - actual.population();
                squared += error * error;
                absolute += Math.abs(error);
                percentage += Math.abs(error) / Math.max(1.0, Math.abs(actual.population()));
                count++;
            }
            long decays = Math.max(0L, Math.round(predicted * decayRate));
            context.add(new HistoricalPoint(year, Math.round(predicted), Math.round(lastLaunches),
                decays, 0L, 0L));
            if (method == Method.DAMPED_EXPONENTIAL) dampedRate *= 0.80;
        }
        return score(squared, absolute, percentage, count);
    }

    private static double recentDampedRate(List<HistoricalPoint> history, int throughYear) {
        List<Double> rates = history.stream().filter(point -> point.year() <= throughYear && point.year() > FIRST_YEAR)
            .sorted((a, b) -> Integer.compare(b.year(), a.year())).limit(5)
            .map(point -> observedLogGrowth(history, point.year())).toList();
        if (rates.isEmpty()) return 0.0;
        return clamp(rates.stream().mapToDouble(Double::doubleValue).average().orElse(0.0), -0.25, 0.35, 0.0);
    }

    private static HistoricalPoint findYear(List<HistoricalPoint> history, int year) {
        for (HistoricalPoint point : history) if (point.year() == year) return point;
        return null;
    }

    private static double observedLogGrowth(List<HistoricalPoint> history, int year) {
        HistoricalPoint previous = findYear(history, year - 1), current = findYear(history, year);
        return previous == null || current == null ? 0.0 : logGrowth(previous.population(), current.population());
    }

    private static double logGrowth(long current, long next) {
        return clamp(Math.log((Math.max(0.0, next) + 1.0) / (Math.max(0.0, current) + 1.0)),
            -1.5, 1.5, 0.0);
    }

    private static double populationAfterGrowth(double population, double logGrowth) {
        return clamp((Math.max(0.0, population) + 1.0) * Math.exp(clamp(logGrowth, -1.5, 1.5, 0.0)) - 1.0,
            0.0, 1.0e9, population);
    }

    private record Line(double intercept, double slope) {}

    private static Line fitLine(List<double[]> points) {
        if (points.size() < 2) return new Line(points.isEmpty() ? 0.0 : points.get(0)[1], 0.0);
        double meanX = points.stream().mapToDouble(p -> p[0]).average().orElse(0.0);
        double meanY = points.stream().mapToDouble(p -> p[1]).average().orElse(0.0);
        double covariance = 0.0, variance = 0.0;
        for (double[] p : points) { covariance += (p[0] - meanX) * (p[1] - meanY); variance += (p[0] - meanX) * (p[0] - meanX); }
        double slope = variance <= 1.0e-12 ? 0.0 : covariance / variance;
        return new Line(meanY - slope * meanX, slope);
    }

    private record ScenarioFit(FittedModel onset, FittedModel cascade,
                               SurrogateMetrics metrics, Map<Integer, Calibrator> calibrators) {}

    private ScenarioFit trainScenarioModels(KesslerDatasetSnapshot snapshot, List<HistoricalPoint> history) {
        List<ScenarioRow> train = new ArrayList<>(), calibration = new ArrayList<>(), test = new ArrayList<>();
        for (int gi = 0; gi < GROWTH_GRID.length; gi++) for (int di = 0; di < DEORBIT_GRID.length; di++)
            for (int fi = 0; fi < FRAGMENTATION_GRID.length; fi++) {
                int group = Math.floorMod(gi * 31 + di * 17 + fi * 13, 10);
                List<ScenarioRow> destination = group < 6 ? train : group < 8 ? calibration : test;
                for (int startYear : START_YEAR_GRID) {
                    double initialScale = historicalScale(snapshot, startYear);
                    Rollout outcome = simulate(snapshot, startYear, initialScale, GROWTH_GRID[gi],
                        DEORBIT_GRID[di], FRAGMENTATION_GRID[fi]);
                    destination.add(new ScenarioRow(surrogateFeatures(snapshot, startYear, initialScale,
                        GROWTH_GRID[gi], DEORBIT_GRID[di], FRAGMENTATION_GRID[fi]), startYear,
                        initialScale, GROWTH_GRID[gi], DEORBIT_GRID[di], FRAGMENTATION_GRID[fi],
                        outcome.onsetYear(), outcome.cascadeYear()));
                }
            }
        if (train.size() < 20 || calibration.size() < 8 || test.size() < 8)
            throw new IllegalStateException("scenario groups insufficient for train/calibration/test split");

        FittedModel validationOnset = fitSurrogate(train, true);
        FittedModel validationCascade = fitSurrogate(train, false);
        if (validationOnset == null || validationCascade == null)
            throw new IllegalStateException("insufficient uncensored threshold crossings for conditional year models");
        Map<Integer, Calibrator> fittedCalibrators = new LinkedHashMap<>();
        for (int horizon : PROBABILITY_HORIZONS) fittedCalibrators.put(horizon,
            fitCalibrator(validationCascade, calibration, horizon));
        SurrogateMetrics metrics = evaluateSurrogate(validationOnset, validationCascade,
            calibration, test, fittedCalibrators);

        List<ScenarioRow> all = new ArrayList<>(train.size() + calibration.size() + test.size());
        all.addAll(train); all.addAll(calibration); all.addAll(test);
        FittedModel finalOnset = fitSurrogate(all, true), finalCascade = fitSurrogate(all, false);
        if (finalOnset == null || finalCascade == null)
            throw new IllegalStateException("full scenario data has too few actual crossings");
        return new ScenarioFit(finalOnset, finalCascade, metrics, fittedCalibrators);
    }

    private static FittedModel fitSurrogate(List<ScenarioRow> rows, boolean onset) {
        List<double[]> matrix = new ArrayList<>(rows.size());
        for (ScenarioRow row : rows) {
            int eventYear = onset ? row.onsetYear() : row.cascadeYear();
            if (eventYear >= NOT_REACHED_YEAR) continue;
            double[] input = row.features();
            double[] values = Arrays.copyOf(input, input.length + 1);
            values[values.length - 1] = eventYear;
            matrix.add(values);
        }
        // A conditional year regressor is undefined without actual crossings.
        if (matrix.size() < 6) return null;
        return fitModel(matrix, SURROGATE_COLUMNS, 1.25);
    }

    private static double[] surrogateFeatures(KesslerDatasetSnapshot snapshot, int year,
                                               double density, double growth, double deorbit,
                                               double fragmentation) {
        double launches = meanRecentLaunches(snapshot, year);
        double logDensity = Math.log1p(Math.max(0.0, density));
        return new double[] {
            (year - FIRST_YEAR) / (double) (LAST_YEAR - FIRST_YEAR), logDensity,
            growth, deorbit, fragmentation, Math.log1p(Math.max(0.0, launches)),
            logDensity * growth, logDensity * deorbit
        };
    }

    private static Calibrator fitCalibrator(FittedModel model, List<ScenarioRow> calibration, int horizon) {
        double a = 1.0, b = 0.0;
        double sigma = scenarioSigma(calibration, model, false);
        double regularization = 2.0;
        for (int iteration = 0; iteration < 80; iteration++) {
            double ga = regularization * (a - 1.0), gb = regularization * b;
            double haa = regularization, hab = 0.0, hbb = regularization;
            for (ScenarioRow row : calibration) {
                double raw = horizonLogit(horizonEndpoint(row.year(), horizon),
                    predictYear(model, row.features(), row.cascadeYear()), sigma);
                double p = sigmoid(a * raw + b);
                double y = row.cascadeYear() <= horizonEndpoint(row.year(), horizon) ? 1.0 : 0.0;
                double residual = p - y;
                double weight = Math.max(1.0e-5, p * (1.0 - p));
                ga += residual * raw; gb += residual;
                haa += weight * raw * raw; hab += weight * raw; hbb += weight;
            }
            double determinant = haa * hbb - hab * hab;
            if (determinant <= 1.0e-12) break;
            double da = (hbb * ga - hab * gb) / determinant;
            double db = (haa * gb - hab * ga) / determinant;
            // Keep Platt calibration monotonic and close to the raw event model on this
            // small grouped calibration set; extreme slopes tend not to generalize.
            a = clamp(a - da, 0.25, 2.0, 1.0);
            b = clamp(b - db, -0.75, 0.75, 0.0);
            if (Math.abs(da) + Math.abs(db) < 1.0e-6) break;
        }
        Calibrator candidate = new Calibrator(a, b);
        double rawBrier = 0.0, candidateBrier = 0.0;
        for (ScenarioRow row : calibration) {
            double rawLogit = horizonLogit(horizonEndpoint(row.year(), horizon),
                predictYear(model, row.features(), NOT_REACHED_YEAR), sigma);
            double actual = row.cascadeYear() <= horizonEndpoint(row.year(), horizon) ? 1.0 : 0.0;
            double raw = sigmoid(rawLogit);
            rawBrier += square(raw - actual);
            candidateBrier += square(candidate.apply(rawLogit) - actual);
        }
        // Use calibration only when it beats the unmodified probabilities by a real margin.
        return candidateBrier + calibration.size() * 0.0025 < rawBrier
            ? candidate : new Calibrator(1.0, 0.0);
    }

    private static SurrogateMetrics evaluateSurrogate(FittedModel onset, FittedModel cascade,
                                                      List<ScenarioRow> calibration,
                                                      List<ScenarioRow> test,
                                                      Map<Integer, Calibrator> calibrators) {
        double onsetSq = 0.0, onsetAbs = 0.0, cascadeSq = 0.0, cascadeAbs = 0.0;
        int onsetCount = 0, cascadeCount = 0;
        for (ScenarioRow row : test) {
            if (row.onsetYear() < NOT_REACHED_YEAR && onset != null) {
                double onsetPrediction = predictYear(onset, row.features(), row.onsetYear());
                onsetSq += square(onsetPrediction - row.onsetYear());
                onsetAbs += Math.abs(onsetPrediction - row.onsetYear());
                onsetCount++;
            }
            if (row.cascadeYear() < NOT_REACHED_YEAR && cascade != null) {
                double cascadePrediction = predictYear(cascade, row.features(), row.cascadeYear());
                cascadeSq += square(cascadePrediction - row.cascadeYear());
                cascadeAbs += Math.abs(cascadePrediction - row.cascadeYear());
                cascadeCount++;
            }
        }
        double rawBrier = 0.0, calibratedBrier = 0.0, baseRateBrier = 0.0, logLoss = 0.0;
        Map<Integer, Double> horizonPositiveCounts = new HashMap<>();
        int count = 0;
        double sigma = scenarioSigma(calibration, cascade, false);
        for (ScenarioRow row : test) for (int horizon : PROBABILITY_HORIZONS) {
            double predictedYear = predictYear(cascade, row.features(), NOT_REACHED_YEAR);
            double endpoint = horizonEndpoint(row.year(), horizon);
            double raw = sigmoid(horizonLogit(endpoint, predictedYear, sigma));
            double calibrated = calibrators.getOrDefault(horizon, new Calibrator(1.0, 0.0))
                .apply(horizonLogit(endpoint, predictedYear, sigma));
            double actual = row.cascadeYear() <= endpoint ? 1.0 : 0.0;
            rawBrier += square(raw - actual); calibratedBrier += square(calibrated - actual);
            logLoss += -(actual * Math.log(Math.max(1.0e-8, calibrated))
                + (1.0 - actual) * Math.log(Math.max(1.0e-8, 1.0 - calibrated)));
            count++;
            horizonPositiveCounts.merge(horizon, actual, Double::sum);
        }
        for (int horizon : PROBABILITY_HORIZONS) {
            double rate = horizonPositiveCounts.getOrDefault(horizon, 0.0) / Math.max(1, test.size());
            baseRateBrier += rate * (1.0 - rate);
        }
        baseRateBrier /= PROBABILITY_HORIZONS.length;
        int probabilityCount = Math.max(1, count);
        return new SurrogateMetrics(safeSqrt(onsetSq / Math.max(1, onsetCount)),
            onsetAbs / Math.max(1, onsetCount), safeSqrt(cascadeSq / Math.max(1, cascadeCount)),
            cascadeAbs / Math.max(1, cascadeCount), rawBrier / probabilityCount,
            calibratedBrier / probabilityCount, baseRateBrier, logLoss / probabilityCount,
            test.size(), onsetCount, cascadeCount,
            "Grouped by growth/deorbit/fragmentation family; conditional event-year scores use only threshold crossers; classifier includes censored/non-crossing rows; test never used for fitting");
    }

    public Forecast forecast(int requestedYear, double requestedGrowthMultiplier,
                             double requestedDeorbitRate) {
        ModelBundle bundle = models;
        KesslerDatasetSnapshot data = datasetSnapshot;
        int selected = clampYear(requestedYear);
        double growth = clamp(requestedGrowthMultiplier, 0.5, 2.5, 1.0);
        double deorbit = clamp(requestedDeorbitRate, 0.0, 0.20, 0.05);
        List<HistoricalPoint> history = data == null ? List.of() : history(data);
        int latest = data == null ? FIRST_YEAR : data.latestCompleteYear();
        double reference = data == null ? 1.0 : Math.max(1.0, latestPopulation(data));
        double populationAtLatest = data == null ? 0.0 : populationAt(data, latest);
        double baseGrowth = data == null ? 0.0 : Math.max(-0.25, Math.min(0.5, data.empiricalLaunchGrowthRate()));
        double baselineLaunches = data == null ? 0.0 : meanRecentLaunches(data, latest);

        double[] future = new double[LAST_YEAR - latest + 1];
        future[0] = populationAtLatest;
        double lastNet = history.size() < 2 ? 0.0 : netRatio(history.get(history.size() - 2));
        Line fullGrowthTrend = fitLine(history.stream().filter(point -> point.year() > FIRST_YEAR)
            .map(point -> new double[] {point.year(), observedLogGrowth(history, point.year())}).toList());
        double fullDampedRate = recentDampedRate(history, latest);
        List<HistoricalPoint> projectionContext = new ArrayList<>(history);
        for (int year = latest + 1; year <= LAST_YEAR; year++) {
            int index = year - latest;
            double launch = baselineLaunches * Math.pow(Math.max(0.01, 1.0 + baseGrowth * Math.max(0.0, growth - 1.0)), index);
            double predicted = switch (bundle.primaryGrowthMethod()) {
                case SMILE -> predictPopulation(bundle.densityModel(), projectionContext, year - 1,
                    future[index - 1], launch, deorbit, lastNet);
                case LINEAR_OLS -> populationAfterGrowth(future[index - 1],
                    fullGrowthTrend.intercept() + fullGrowthTrend.slope() * year);
                case PERSISTENCE -> future[index - 1];
                case DAMPED_EXPONENTIAL -> populationAfterGrowth(future[index - 1],
                    fullDampedRate * Math.pow(0.80, index));
            };
            future[index] = clamp(predicted, 0.0, Math.max(1.0, reference * 100.0), future[index - 1]);
            HistoricalPoint priorPoint = projectionContext.get(projectionContext.size() - 1);
            long projectedDecays = Math.max(0L, Math.round(future[index] * estimatedDecay(projectionContext)));
            projectionContext.add(new HistoricalPoint(year, Math.round(future[index]), Math.round(launch),
                projectedDecays, 0L, 0L));
            lastNet = netRatio(priorPoint);
        }
        double selectedPopulation = selected <= latest ? populationAt(data, selected)
            : future[Math.max(0, Math.min(future.length - 1, selected - latest))];
        double startingDensity = clamp(selectedPopulation / reference, 0.0, 100.0, 0.0);

        List<AnnualProjection> timeline = buildTimeline(data, bundle, future, reference, latest,
            baseGrowth, baselineLaunches, growth, deorbit);
        int elevatedRisk = crossingYear(timeline, ELEVATED_RISK_DENSITY, selected);
        int onset;
        double linearSlope = linearSlope(history, reference, growth, deorbit);
        double linearOnset = linearSlope <= 1.0e-12 ? NOT_REACHED_YEAR
            : Math.min(NOT_REACHED_YEAR, selected + Math.ceil(Math.max(0.0, (CRITICAL_DENSITY - startingDensity) / linearSlope)));

        int cascade = NOT_REACHED_YEAR;
        double rawCascadePrediction = NOT_REACHED_YEAR;
        if (data != null && bundle.onsetModel() != null) {
            double[] features = surrogateFeatures(data, selected, Math.max(0.05, startingDensity), growth, deorbit, 2.0);
            double predictedOnset = predictYear(bundle.onsetModel(), features, NOT_REACHED_YEAR);
            int modeledOnset = clampForecastYear(predictedOnset, selected);
            int physicalOnset = simulate(data, selected, Math.max(0.05, startingDensity), growth, deorbit, 2.0).onsetYear();
            onset = physicalOnset >= NOT_REACHED_YEAR ? NOT_REACHED_YEAR : Math.max(modeledOnset, physicalOnset);
        } else if (data != null) {
            onset = simulate(data, selected, Math.max(0.05, startingDensity), growth, deorbit, 2.0).onsetYear();
        } else {
            onset = NOT_REACHED_YEAR;
        }
        if (data != null && bundle.cascadeModel() != null) {
            double initialScale = Math.max(0.05, startingDensity);
            double[] features = surrogateFeatures(data, selected, initialScale, growth, deorbit, 2.0);
            rawCascadePrediction = predictYear(bundle.cascadeModel(), features, NOT_REACHED_YEAR);
            double probabilityByHorizon = probability(bundle, data, rawCascadePrediction,
                selected, startingDensity, growth, deorbit, LAST_YEAR);
            int modeledCascade = clampForecastYear(rawCascadePrediction, selected);
            int physicalCascade = simulate(data, selected, initialScale, growth, deorbit, 2.0).cascadeYear();
            cascade = probabilityByHorizon < MIN_EVENT_PROBABILITY_TO_REPORT_YEAR
                || physicalCascade >= NOT_REACHED_YEAR ? NOT_REACHED_YEAR
                : Math.max(modeledCascade, physicalCascade);
        } else if (data != null) {
            Rollout formula = simulate(data, selected, Math.max(0.05, startingDensity), growth, deorbit, 2.0);
            cascade = formula.cascadeYear();
        }
        int onsetUncertainty = Math.max(1, (int) Math.ceil(bundle.surrogateMetrics().onsetMae()));
        int cascadeUncertainty = Math.max(1, (int) Math.ceil(bundle.surrogateMetrics().cascadeMae()));
        double p10 = probability(bundle, data, rawCascadePrediction, selected, startingDensity, growth, deorbit, 10);
        double p25 = probability(bundle, data, rawCascadePrediction, selected, startingDensity, growth, deorbit, 25);
        double p50 = probability(bundle, data, rawCascadePrediction, selected, startingDensity, growth, deorbit, 50);
        double p2100 = probability(bundle, data, rawCascadePrediction, selected, startingDensity, growth, deorbit, LAST_YEAR);
        HistoricalMetrics hm = bundle.historicalMetrics();
        SurrogateMetrics sm = bundle.surrogateMetrics();
        String provenance = data == null || data.syntheticFallback() ? FALLBACK_PROVENANCE
            : "Historical: " + HISTORICAL_PROVENANCE + "; Tipping-risk: "
                + (bundle.trained() ? SURROGATE_PROVENANCE : FALLBACK_PROVENANCE);
        return new Forecast(selected, growth, deorbit, startingDensity, elevatedRisk, onset, onsetUncertainty,
            cascade, cascadeUncertainty, p10, p25, p50, p2100,
            hm.smile().rmse(), hm.smile().mae(), hm.smile().mape(),
            hm.linearOls().rmse(), hm.linearOls().mae(), hm.linearOls().mape(),
            hm.persistence().rmse(), hm.persistence().mae(), hm.persistence().mape(),
            (sm.onsetRmse() + sm.cascadeRmse()) * 0.5,
            (sm.onsetMae() + sm.cascadeMae()) * 0.5,
            sm.brierCalibrated(), sm.brierUncalibrated(), sm.baseRateBrier(), sm.logLoss(),
            linearOnset, provenance, data == null ? 0L : data.loadMillis(), bundle.trainingMillis(),
            bundle.trained(), bundle.primaryGrowthMethod().toString(), hm.ridgeLambda(), data, hm, sm, timeline);
    }

    private static List<AnnualProjection> buildTimeline(KesslerDatasetSnapshot data, ModelBundle bundle,
            double[] future, double reference, int latest, double baseGrowth,
            double baselineLaunches, double growth, double deorbit) {
        List<AnnualProjection> points = new ArrayList<>(LAST_YEAR - FIRST_YEAR + 1);
        NavigableMap<Integer, KesslerDatasetSnapshot.YearSummary> annual = data == null
            ? new TreeMap<>() : data.annual();
        List<HistoricalPoint> history = data == null ? List.of() : history(data);
        Line line = fitLine(history.stream().map(p -> new double[] {p.year(), p.population()}).toList());
        for (int year = FIRST_YEAR; year <= latest; year++) {
            double actual = annual.containsKey(year) ? annual.get(year).activeObjects() : 0.0;
            double ratio = clamp(actual / reference, 0.0, 100.0, 0.0);
            points.add(new AnnualProjection(year, ratio, ratio, ratio,
                ratio, ratio, true, false));
        }
        for (int year = latest + 1; year <= LAST_YEAR; year++) {
            int i = year - latest;
            double population = future[Math.min(future.length - 1, i)];
            double density = clamp(population / reference, 0.0, 100.0, 0.0);
            double lower = Math.max(0.0, density * (1.0 - Math.min(0.75, 0.10 + 0.005 * (year - latest))));
            double upper = Math.min(100.0, density * (1.0 + Math.min(3.0, 0.12 + 0.01 * (year - latest))));
            double linearPop = Math.max(0.0, line.intercept() + line.slope() * year);
            double linear = clamp(linearPop / reference, 0.0, 100.0, 0.0);
            points.add(new AnnualProjection(year, density, lower, upper, linear, 0.0, false, false));
        }
        if (data != null && data.partialYear() != null && data.partialYear() > latest
                && data.partialYear() <= LAST_YEAR) {
            int partialYear = data.partialYear();
            KesslerDatasetSnapshot.YearSummary partial = annual.get(partialYear);
            double partialDensity = partial == null ? 0.0 : clamp(partial.activeObjects() / reference, 0.0, 100.0, 0.0);
            int index = partialYear - FIRST_YEAR;
            if (index >= 0 && index < points.size()) {
                AnnualProjection prior = points.get(index);
                points.set(index, new AnnualProjection(prior.year(), prior.nonlinearDensity(),
                    prior.lowerBound(), prior.upperBound(), prior.linearDensity(), partialDensity, true, true));
            }
        }
        return points;
    }

    private static double probability(ModelBundle bundle, KesslerDatasetSnapshot data,
                                      double predictedCascade, int year, double density,
                                      double growth, double deorbit, int horizon) {
        int h = horizon == LAST_YEAR ? LAST_YEAR : horizon;
        double predicted = predictedCascade;
        if (data != null && bundle.cascadeModel() != null && Double.isFinite(predicted)) {
            double sigma = Math.max(1.0, bundle.surrogateMetrics().cascadeMae());
            double logit = horizonLogit(horizonEndpoint(year, h), predicted, sigma);
            return finiteProbability(bundle.calibrators().getOrDefault(h, new Calibrator(1.0, 0.0)).apply(logit));
        }
        if (data != null) {
            Rollout outcome = simulate(data, year, Math.max(0.05, density), growth, deorbit, 2.0);
            double sigma = Math.max(3.0, bundle.surrogateMetrics().cascadeMae());
            return finiteProbability(sigmoid(horizonLogit(horizonEndpoint(year, h),
                outcome.cascadeYear(), sigma)));
        }
        return 0.0;
    }

    private static List<HistoricalPoint> history(KesslerDatasetSnapshot snapshot) {
        List<HistoricalPoint> result = new ArrayList<>();
        for (KesslerDatasetSnapshot.YearSummary row : snapshot.annual().values())
            if (row.year() >= FIRST_YEAR && row.year() <= snapshot.latestCompleteYear())
                result.add(new HistoricalPoint(row.year(), row.activeObjects(), row.annualLaunches(),
                    row.decays(), row.lowEarthTrackedObjects(), row.lowEarthDebris()));
        return result;
    }

    private static double populationAt(KesslerDatasetSnapshot snapshot, int year) {
        if (snapshot == null) return 0.0;
        KesslerDatasetSnapshot.YearSummary row = snapshot.annual().get(year);
        return row == null ? 0.0 : row.activeObjects();
    }

    private static double latestPopulation(KesslerDatasetSnapshot snapshot) {
        double latest = populationAt(snapshot, snapshot.latestCompleteYear());
        return Math.max(1.0, Math.max(latest, snapshot.currentCatalogObjects()));
    }

    private static double predictPopulation(FittedModel model, List<HistoricalPoint> history,
            int currentYear, double currentPopulation, double launches,
            double deorbit, double priorNet) {
        if (model == null) return formulaNextPopulation(currentPopulation, launches, deorbit, priorNet);
        HistoricalPoint current = history.isEmpty() ? new HistoricalPoint(currentYear,
            Math.round(currentPopulation), Math.round(launches), 0L, 0L, 0L)
            : history.get(history.size() - 1);
        double pop = Math.max(0.0, currentPopulation);
        double net = clamp((launches - pop * estimatedDecay(history)) / (pop + 1.0), -0.95, 3.0, priorNet);
        double decayShare = current.population() <= 0 ? 0.0
            : clamp(current.decays() / (double) current.population(), 0.0, 1.0, 0.0);
        HistoricalPoint previous = history.size() < 2 ? current : history.get(history.size() - 2);
        double[] features = new double[] {
            (currentYear - FIRST_YEAR) / (double) (LAST_YEAR - FIRST_YEAR),
            Math.log1p(pop), Math.log1p(Math.max(0.0, launches)), net, net - priorNet,
            Math.log((pop + 1.0) / Math.max(1.0, previous.population())),
            currentYear >= 2020 ? 1.0 : 0.0, decayShare
        };
        double formulaPopulation = formulaNextPopulation(pop, launches, deorbit, priorNet);
        double fallbackGrowth = logGrowth(Math.round(pop), Math.round(formulaPopulation));
        double predictedGrowth = modelPredict(model, features, fallbackGrowth);
        return clamp(populationAfterGrowth(pop, predictedGrowth), 0.0,
            Math.max(1.0, pop * 2.0 + launches * 2.0), pop);
    }

    private static double formulaNextPopulation(double population, double launches, double deorbit, double priorNet) {
        double decay = population * Math.max(0.002, 0.025 - deorbit * 0.06);
        double collisionFeedback = population * population * 1.0e-7;
        return Math.max(0.0, population + Math.max(0.0, launches) + collisionFeedback - decay + priorNet * population * 0.05);
    }

    private static double estimatedDecay(List<HistoricalPoint> history) {
        if (history.isEmpty()) return 0.02;
        HistoricalPoint latest = history.get(history.size() - 1);
        return clamp(latest.decays() / Math.max(1.0, latest.population()), 0.001, 0.25, 0.02);
    }

    private static double netRatio(HistoricalPoint point) {
        return clamp((point.launches() - point.decays()) / (point.population() + 1.0), -1.0, 2.0, 0.0);
    }

    private static double linearSlope(List<HistoricalPoint> history, double reference, double growth, double deorbit) {
        if (history.size() < 2) return 0.0;
        List<double[]> points = history.stream().map(p -> new double[] {p.year(), p.population() / reference}).toList();
        Line line = fitLine(points);
        return Math.max(0.0, line.slope() * Math.max(0.0, growth) * (1.0 - Math.min(0.95, deorbit * 2.0)));
    }

    private static int crossingYear(List<AnnualProjection> points, double threshold, int startYear) {
        for (AnnualProjection point : points)
            if (point.year() >= startYear && point.nonlinearDensity() >= threshold) return point.year();
        return NOT_REACHED_YEAR;
    }

    private static double historicalScale(KesslerDatasetSnapshot snapshot, int year) {
        double latest = latestPopulation(snapshot);
        double historical = populationAt(snapshot, Math.min(year, snapshot.latestCompleteYear()));
        if (historical <= 0.0) historical = latest * 0.02;
        return clamp(historical / latest, 0.02, 3.0, 1.0);
    }

    private static double meanRecentLaunches(KesslerDatasetSnapshot snapshot, int year) {
        if (snapshot == null) return 0.0;
        double sum = 0.0; int n = 0;
        for (int y = Math.max(FIRST_YEAR, Math.min(year, snapshot.latestCompleteYear()) - 4);
             y <= Math.min(year, snapshot.latestCompleteYear()); y++) {
            KesslerDatasetSnapshot.YearSummary row = snapshot.annual().get(y);
            if (row != null && row.annualLaunches() > 0) { sum += row.annualLaunches(); n++; }
        }
        return n == 0 ? 0.0 : sum / n;
    }

    private static Rollout simulate(KesslerDatasetSnapshot snapshot, int requestedStartYear,
                                    double initialScale, double growthMultiplier,
                                    double deorbitCompliance, double fragmentationMultiplier) {
        int startYear = Math.max(FIRST_YEAR, Math.min(LAST_YEAR, requestedStartYear));
        double[] sat = new double[5], debris = new double[5], fractions = new double[5], volumes = new double[5], decay = new double[5];
        double sumCatalog = snapshot.leoShellBins().stream().mapToDouble(KesslerDatasetSnapshot.ShellBin::total).sum();
        double payloadAndBody = snapshot.currentPayloads() + snapshot.currentRocketBodies();
        double debrisShare = snapshot.currentCatalogObjects() == 0 ? 0.25
            : snapshot.currentDebris() / (double) snapshot.currentCatalogObjects();
        double baseWeight = 0.0;
        for (int i = 0; i < sat.length; i++) {
            KesslerDatasetSnapshot.ShellBin bin = snapshot.leoShellBins().get(i);
            fractions[i] = sumCatalog > 0.0 ? bin.share() : new double[] {.12,.22,.26,.24,.16}[i];
            baseWeight += fractions[i];
            volumes[i] = shellVolume(bin.minAltitudeKm(), bin.maxAltitudeKm());
            decay[i] = snapshot.annualDecayRatiosByAltitude().getOrDefault(bin.name(), 0.02);
            double binTotal = bin.total();
            double binDebris = binTotal <= 0.0 ? 0.0 : bin.debris();
            double binSat = binTotal - binDebris;
            if (binTotal <= 0.0) { binSat = fractions[i]; binDebris = 0.0; }
            sat[i] = Math.max(0.0, binSat * initialScale);
            debris[i] = Math.max(0.0, binDebris * initialScale);
        }
        if (baseWeight <= 0.0) baseWeight = 1.0;
        for (int i = 0; i < fractions.length; i++) fractions[i] /= baseWeight;
        if (sumCatalog <= 0.0) {
            double total = Math.max(1.0, snapshot.currentCatalogObjects());
            for (int i = 0; i < sat.length; i++) sat[i] = fractions[i] * total * Math.max(0.05, initialScale);
        }
        if (payloadAndBody <= 0.0) payloadAndBody = Math.max(1.0, snapshot.currentCatalogObjects() * 0.70);
        double payloadShare = snapshot.currentCatalogObjects() <= 0 ? 0.75
            : clamp(snapshot.currentPayloads() / (double) Math.max(1L, payloadAndBody), 0.1, 0.98, 0.75);
        double annualGlobalLaunches = meanRecentLaunches(snapshot, startYear);
        double leoShare = snapshot.shellShares().getOrDefault("LEO", 0.7);
        if (leoShare <= 0.0) leoShare = 0.7;
        double baselineLaunches = annualGlobalLaunches * leoShare * Math.max(0.05, growthMultiplier);
        double baseLaunchGrowth = Math.max(0.0, snapshot.empiricalLaunchGrowthRate())
            * Math.max(0.0, growthMultiplier - 1.0);
        int onset = NOT_REACHED_YEAR, cascade = NOT_REACHED_YEAR;
        int onsetStreak = 0, runawayStreak = 0;
        double previousTotal = sum(sat) + sum(debris);
        for (int year = startYear; year <= LAST_YEAR; year++) {
            double growthFactor = Math.pow(Math.max(0.01, 1.0 + baseLaunchGrowth), year - startYear);
            double annualLaunches = baselineLaunches * growthFactor;
            double totalGenerated = 0.0, totalDebrisDecay = 0.0, totalLosses = 0.0;
            double[] nextSat = new double[sat.length], nextDebris = new double[debris.length];
            for (int i = 0; i < sat.length; i++) {
                double nSat = Math.max(0.0, sat[i]), nDebris = Math.max(0.0, debris[i]);
                double pairDensity = (nSat * nSat * 0.08 + nSat * nDebris + nDebris * nDebris * 0.20)
                    / Math.max(0.05, volumes[i]);
                double events = Math.min(nSat * 0.1 + nDebris * 0.1,
                    Math.max(0.0, pairDensity * COLLISION_RATE_SCALE));
                double fragments = events * FRAGMENTS_PER_EFFECTIVE_COLLISION * fragmentationMultiplier;
                double effectiveDecay = clamp(decay[i] + deorbitCompliance * 0.18, 0.001, 0.60, 0.02);
                double satDecay = nSat * effectiveDecay;
                double debrisDecay = nDebris * clamp(decay[i] * 1.15 + deorbitCompliance * 0.02,
                    0.001, 0.45, 0.02);
                double launch = annualLaunches * fractions[i];
                double launchedPayloads = launch * payloadShare;
                double launchedBodies = launch - launchedPayloads;
                double collisionLoss = Math.min(nSat, events * 0.15);
                nextSat[i] = Math.max(0.0, nSat - satDecay - collisionLoss + launchedPayloads + launchedBodies);
                nextDebris[i] = Math.max(0.0, nDebris - debrisDecay + fragments + collisionLoss);
                totalGenerated += fragments;
                totalDebrisDecay += debrisDecay;
                totalLosses += satDecay + debrisDecay;
            }
            double currentTotal = sum(sat) + sum(debris);
            boolean onsetCondition = totalGenerated >= Math.max(1.0e-6,
                totalDebrisDecay * ONSET_FRAGMENT_DECAY_FRACTION);
            onsetStreak = onsetCondition ? onsetStreak + 1 : 0;
            if (onset == NOT_REACHED_YEAR && onsetStreak >= ONSET_PERSISTENCE_YEARS) onset = year;
            // Preserve the calibrated no-launch net-growth definition for cascade.
            double noLaunchNet = totalGenerated - totalLosses;
            runawayStreak = noLaunchNet > 0.0 ? runawayStreak + 1 : 0;
            if (cascade == NOT_REACHED_YEAR && runawayStreak >= RUNAWAY_PERSISTENCE_YEARS) cascade = year;
            sat = nextSat; debris = nextDebris;
            if (year == startYear && currentTotal <= 0.0) break;
        }
        return new Rollout(onset, cascade, sum(sat) + sum(debris));
    }

    private static double shellVolume(int minAltitudeKm, int maxAltitudeKm) {
        double r1 = 1.0 + minAltitudeKm / 6371.0;
        double r2 = 1.0 + maxAltitudeKm / 6371.0;
        return Math.max(0.05, 4.0 * Math.PI / 3.0 * (r2 * r2 * r2 - r1 * r1 * r1));
    }

    private static double sum(double[] values) { double total = 0; for (double value : values) total += value; return total; }

    private static double scenarioSigma(List<ScenarioRow> rows, FittedModel model, boolean onset) {
        if (rows.isEmpty()) return 10.0;
        double squared = 0.0;
        int count = 0;
        for (ScenarioRow row : rows) {
            int actual = onset ? row.onsetYear() : row.cascadeYear();
            if (actual >= NOT_REACHED_YEAR) continue;
            squared += square(predictYear(model, row.features(), actual) - actual);
            count++;
        }
        return count == 0 ? 10.0 : Math.max(2.0, safeSqrt(squared / count));
    }

    private static double horizonLogit(double horizonYear, double predictedYear, double sigma) {
        return (horizonYear - predictedYear) / Math.max(1.0, sigma);
    }

    private static int horizonEndpoint(int startYear, int horizon) {
        return horizon == LAST_YEAR ? LAST_YEAR : Math.min(LAST_YEAR, startYear + horizon);
    }

    private static double predictYear(FittedModel model, double[] features, int fallback) {
        if (model == null) return fallback;
        double prediction = modelPredict(model, features, fallback);
        return clamp(prediction, FIRST_YEAR, NOT_REACHED_YEAR, fallback);
    }

    private static int clampForecastYear(double value, int selectedYear) {
        if (!Double.isFinite(value) || value >= LAST_YEAR + 0.5) return NOT_REACHED_YEAR;
        return Math.max(selectedYear, Math.min(LAST_YEAR, (int) Math.round(value)));
    }

    private static FittedModel fitModel(List<double[]> rows, String[] columns, double lambda) {
        return fitModel(rows, columns, lambda, true);
    }

    private static FittedModel fitModel(List<double[]> rows, String[] columns, double lambda,
                                        boolean logDroppedFeatures) {
        if (rows.isEmpty() || columns.length < 2)
            throw new IllegalArgumentException("Smile fit needs rows and at least one feature plus target");

        int featureCount = columns.length - 1;
        List<Integer> selected = new ArrayList<>(featureCount);
        List<String> dropped = new ArrayList<>();
        for (int column = 0; column < featureCount; column++) {
            if (hasTrainingVariance(rows, column, columns[column])) selected.add(column);
            else dropped.add(columns[column]);
        }
        if (selected.isEmpty())
            throw new IllegalArgumentException("Smile fit has no varying training features");
        if (logDroppedFeatures && !dropped.isEmpty())
            System.out.printf("[KesslerForecast] dropped constant training feature(s): %s%n", String.join(", ", dropped));

        int[] featureIndices = selected.stream().mapToInt(Integer::intValue).toArray();
        String[] reducedColumns = new String[featureIndices.length + 1];
        double[][] reducedRows = new double[rows.size()][reducedColumns.length];
        for (int i = 0; i < featureIndices.length; i++) reducedColumns[i] = columns[featureIndices[i]];
        reducedColumns[reducedColumns.length - 1] = columns[featureCount];
        for (int rowIndex = 0; rowIndex < rows.size(); rowIndex++) {
            double[] source = rows.get(rowIndex);
            if (source.length != columns.length)
                throw new IllegalArgumentException("Smile row width does not match the feature schema");
            for (int i = 0; i < featureIndices.length; i++)
                reducedRows[rowIndex][i] = source[featureIndices[i]];
            reducedRows[rowIndex][featureIndices.length] = source[featureCount];
        }

        // Positive ridge regularization stabilizes correlated predictors; the
        // training-only mask removes columns that Smile cannot estimate at all.
        LinearModel model = RidgeRegression.fit(Formula.lhs("target"),
            DataFrame.of(reducedRows, reducedColumns), lambda);
        return new FittedModel(model, featureIndices);
    }

    private static boolean hasTrainingVariance(List<double[]> rows, int column, String name) {
        Double first = null;
        for (double[] row : rows) {
            if (column >= row.length - 1)
                throw new IllegalArgumentException("Training row is missing feature " + name);
            double value = row[column];
            if (!Double.isFinite(value))
                throw new IllegalArgumentException("Non-finite training value in feature " + name);
            if (first == null) first = value;
            else if (Double.compare(first, value) != 0) return true;
        }
        // One or zero unique values means this feature is unidentifiable in this split.
        return false;
    }

    private static double modelPredict(FittedModel fitted, double[] features, double fallback) {
        if (fitted == null) return fallback;
        try {
            double value = fitted.model().predict(fitted.selectFeatures(features));
            return Double.isFinite(value) ? value : fallback;
        } catch (RuntimeException ignored) { return fallback; }
    }

    private static Score score(double squared, double absolute, double percentage, int count) {
        if (count <= 0) return new Score(0.0, 0.0, 0.0);
        return new Score(safeSqrt(squared / count), finiteNonNegative(absolute / count),
            finiteNonNegative(percentage / count * 100.0));
    }

    private static double finiteNonNegative(double value) { return Double.isFinite(value) ? Math.max(0.0, value) : 0.0; }
    private static double safeSqrt(double value) { return Double.isFinite(value) && value > 0.0 ? Math.sqrt(value) : 0.0; }
    private static double square(double x) { return x * x; }
    private static double finiteProbability(double value) { return clamp(value, 0.0, 1.0, 0.0); }
    private static double sigmoid(double x) { return 1.0 / (1.0 + Math.exp(-clamp(x, -40.0, 40.0, 0.0))); }
    private static double clamp(double value, double min, double max, double fallback) {
        return Double.isFinite(value) ? Math.max(min, Math.min(max, value)) : fallback;
    }
    private static int clampYear(int year) { return Math.max(FIRST_YEAR, Math.min(LAST_YEAR, year)); }

    private static ModelBundle emptyBundle(boolean complete, long trainingMillis, KesslerDatasetSnapshot snapshot) {
        return new ModelBundle(null, null, null, emptyHistoricalMetrics(), emptySurrogateMetrics(), Map.of(),
            Method.DAMPED_EXPONENTIAL, trainingMillis, complete, false);
    }
    private static HistoricalMetrics emptyHistoricalMetrics() {
        Score zero = new Score(0.0, 0.0, 0.0);
        return new HistoricalMetrics(zero, zero, zero, zero, zero, zero, zero, zero,
            FIRST_YEAR, FIRST_YEAR, 0, 0.0);
    }
    private static SurrogateMetrics emptySurrogateMetrics() {
        return new SurrogateMetrics(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0, 0, 0,
            "Not evaluated: real dataset or Smile training unavailable");
    }

    public KesslerDatasetSnapshot datasetSnapshot() { return datasetSnapshot; }
    public long trainingMillis() { return models.trainingMillis(); }
    public long loadingMillis() { return datasetSnapshot == null ? 0L : datasetSnapshot.loadMillis(); }
    public double densityRmse() { return models.historicalMetrics().smile().rmse(); }
    public double densityMae() { return models.historicalMetrics().smile().mae(); }
    public double densityMape() { return models.historicalMetrics().smile().mape(); }
    public double linearDensityRmse() { return models.historicalMetrics().linearOls().rmse(); }
    public double linearDensityMae() { return models.historicalMetrics().linearOls().mae(); }
    public double linearDensityMape() { return models.historicalMetrics().linearOls().mape(); }
    public double tippingRmse() { return (models.surrogateMetrics().onsetRmse() + models.surrogateMetrics().cascadeRmse()) * 0.5; }
    public double tippingMae() { return (models.surrogateMetrics().onsetMae() + models.surrogateMetrics().cascadeMae()) * 0.5; }
    public double tippingBrierScore() { return models.surrogateMetrics().brierCalibrated(); }
    public String provenance() { return datasetSnapshot == null ? FALLBACK_PROVENANCE : datasetSnapshot.provenance(); }
    public boolean trainingComplete() { return models.trainingComplete(); }
    public boolean modelsAvailable() { return models.trained(); }

    private static double linearSlope(List<HistoricalPoint> history, double reference,
                                      double growth, double deorbit, boolean ignored) {
        return linearSlope(history, reference, growth, deorbit);
    }
}
