package com.climasim.ml;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

class KesslerForecastEngineTest {
    @Test
    void trainsOnRealCatalogHistoryWithChronologicalAndGroupedHoldouts() throws InterruptedException {
        long startupStarted = System.nanoTime();
        KesslerForecastEngine engine = KesslerForecastEngine.getInstance();
        long startupMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startupStarted);
        assertTrue(startupMillis < 500, "service creation must leave file loading and ML training in background");

        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(40);
        while (!engine.trainingComplete() && System.nanoTime() < deadline) Thread.sleep(20);
        assertTrue(engine.trainingComplete(), "real dataset loading/training did not finish within 40 seconds");
        KesslerDatasetSnapshot data = engine.datasetSnapshot();
        assertTrue(data != null && !data.syntheticFallback());
        assertEquals(2025, data.latestCompleteYear());
        assertTrue(engine.modelsAvailable(), engine.provenance());

        KesslerForecastEngine.Forecast forecast = engine.forecast(2026, 1.0, 0.05);
        assertTrue(forecast.usedSmileModels(), forecast.provenance());
        assertTrue(forecast.provenance().contains(KesslerForecastEngine.HISTORICAL_PROVENANCE));
        assertTrue(forecast.provenance().contains("illustrative, not operational NASA/ESA prediction"));
        assertEquals(8, forecast.historicalMetrics().sampleCount());
        assertEquals(2025, forecast.historicalMetrics().lastHoldoutTargetYear());
        assertTrue(forecast.ridgeLambda() > 0.0, "ridge regularization must be selected from the training-only folds");
        double bestBaselineRmse = Math.min(forecast.historicalMetrics().linearOlsRecursive().rmse(),
            Math.min(forecast.historicalMetrics().persistenceRecursive().rmse(),
                forecast.historicalMetrics().dampedExponentialRecursive().rmse()));
        if (forecast.primaryGrowthModel().equals("SMILE"))
            assertTrue(forecast.historicalMetrics().smileRecursive().rmse() <= bestBaselineRmse * 1.10,
                "Smile is primary only when within 10% of the best recursive baseline");

        assertScore(forecast.historicalMetrics().smile());
        assertScore(forecast.historicalMetrics().linearOls());
        assertScore(forecast.historicalMetrics().persistence());
        assertScore(forecast.historicalMetrics().smileOneStep());
        assertScore(forecast.historicalMetrics().linearOlsOneStep());
        assertScore(forecast.historicalMetrics().persistenceOneStep());
        assertScore(forecast.historicalMetrics().dampedExponentialOneStep());
        assertScore(forecast.historicalMetrics().dampedExponentialRecursive());
        assertFiniteNonNegative(forecast.surrogateMetrics().onsetRmse());
        assertFiniteNonNegative(forecast.surrogateMetrics().onsetMae());
        assertFiniteNonNegative(forecast.surrogateMetrics().cascadeRmse());
        assertFiniteNonNegative(forecast.surrogateMetrics().cascadeMae());
        assertTrue(forecast.surrogateMetrics().testSamples() > 0);
        assertTrue(forecast.surrogateMetrics().onsetTestCrossings() > 0,
            "conditional onset score must have actual test-set crossings");
        assertTrue(forecast.surrogateMetrics().cascadeTestCrossings() > 0,
            "conditional cascade score must have actual test-set crossings");
        assertTrue(forecast.surrogateMetrics().splitDescription().contains("test never used for fitting"));
        assertBrier(forecast.tippingBrierUncalibrated());
        assertBrier(forecast.tippingBrierScore());
        assertBrier(forecast.baseRateBrier());
        assertTrue(forecast.tippingBrierScore() <= forecast.tippingBrierUncalibrated() + 0.03,
            "calibration should improve or stay close on the grouped holdout: raw="
                + forecast.tippingBrierUncalibrated() + " calibrated=" + forecast.tippingBrierScore());
        assertTrue(forecast.loadMillis() > 0 && forecast.trainingMillis() > 0);

        System.out.printf("[KesslerForecast] load=%dms train=%dms primary=%s lambda=%.3f density=%.3f holdout target=%d-%d oneStep RMSE/MAE/MAPE Smile %.3f/%.3f/%.2f OLS %.3f/%.3f/%.2f naive %.3f/%.3f/%.2f damped %.3f/%.3f/%.2f recursive8y Smile %.3f/%.3f/%.2f OLS %.3f/%.3f/%.2f naive %.3f/%.3f/%.2f damped %.3f/%.3f/%.2f; conditional tipping onset n=%d RMSE/MAE %.2f/%.2f cascade n=%d %.2f/%.2f; Brier raw/cal/base %.4f/%.4f/%.4f; 2026 elevated/onset/cascade=%s/%s/%s p2100=%.3f linearOLSIndex2Onset=%s%n",
            forecast.loadMillis(), forecast.trainingMillis(), forecast.primaryGrowthModel(),
            forecast.ridgeLambda(), forecast.startingDensity(), forecast.historicalMetrics().firstHoldoutTargetYear(),
            forecast.historicalMetrics().lastHoldoutTargetYear(),
            forecast.historicalMetrics().smileOneStep().rmse(), forecast.historicalMetrics().smileOneStep().mae(), forecast.historicalMetrics().smileOneStep().mape(),
            forecast.historicalMetrics().linearOlsOneStep().rmse(), forecast.historicalMetrics().linearOlsOneStep().mae(), forecast.historicalMetrics().linearOlsOneStep().mape(),
            forecast.historicalMetrics().persistenceOneStep().rmse(), forecast.historicalMetrics().persistenceOneStep().mae(), forecast.historicalMetrics().persistenceOneStep().mape(),
            forecast.historicalMetrics().dampedExponentialOneStep().rmse(), forecast.historicalMetrics().dampedExponentialOneStep().mae(), forecast.historicalMetrics().dampedExponentialOneStep().mape(),
            forecast.historicalMetrics().smileRecursive().rmse(), forecast.historicalMetrics().smileRecursive().mae(), forecast.historicalMetrics().smileRecursive().mape(),
            forecast.historicalMetrics().linearOlsRecursive().rmse(), forecast.historicalMetrics().linearOlsRecursive().mae(), forecast.historicalMetrics().linearOlsRecursive().mape(),
            forecast.historicalMetrics().persistenceRecursive().rmse(), forecast.historicalMetrics().persistenceRecursive().mae(), forecast.historicalMetrics().persistenceRecursive().mape(),
            forecast.historicalMetrics().dampedExponentialRecursive().rmse(), forecast.historicalMetrics().dampedExponentialRecursive().mae(), forecast.historicalMetrics().dampedExponentialRecursive().mape(),
            forecast.surrogateMetrics().onsetTestCrossings(), forecast.surrogateMetrics().onsetRmse(), forecast.surrogateMetrics().onsetMae(),
            forecast.surrogateMetrics().cascadeTestCrossings(), forecast.surrogateMetrics().cascadeRmse(), forecast.surrogateMetrics().cascadeMae(),
            forecast.tippingBrierUncalibrated(), forecast.tippingBrierScore(), forecast.baseRateBrier(),
            forecast.elevatedRiskLabel(), forecast.onsetLabel(), forecast.cascadeLabel(), forecast.cascadeProbabilityBy2100(),
            forecast.linearOnsetYear() > 2100 ? "Not reached by 2100" : forecast.linearOnsetYear());
    }

    @Test
    void scenarioLeversMoveOnsetInPhysicalDirectionsAndForecastGuardsNonFiniteInputs() throws InterruptedException {
        KesslerForecastEngine engine = KesslerForecastEngine.getInstance();
        waitForTraining(engine);
        KesslerForecastEngine.Forecast baseline = engine.forecast(2026, 1.0, 0.05);
        KesslerForecastEngine.Forecast sustainable = engine.forecast(2026, 0.5, 0.20);
        KesslerForecastEngine.Forecast highGrowth = engine.forecast(2026, 2.0, 0.0);
        assertTrue(highGrowth.onsetYear() <= baseline.onsetYear(), "higher launch growth must not delay onset");
        assertTrue(sustainable.onsetYear() >= baseline.onsetYear(), "more deorbit compliance must not advance onset");
        assertTrue(highGrowth.cascadeYear() <= baseline.cascadeYear(), "higher growth must not delay runaway cascade");
        assertTrue(sustainable.cascadeYear() >= baseline.cascadeYear(), "mitigation must not advance runaway cascade");

        KesslerForecastEngine.Forecast guarded = engine.forecast(Integer.MAX_VALUE,
            Double.NaN, Double.POSITIVE_INFINITY);
        assertEquals(KesslerForecastEngine.LAST_YEAR, guarded.selectedYear());
        assertTrue(Double.isFinite(guarded.startingDensity()) && guarded.startingDensity() >= 0.0);
        assertBrier(guarded.cascadeProbability10Year());
        assertBrier(guarded.cascadeProbability25Year());
        assertBrier(guarded.cascadeProbability50Year());
        assertBrier(guarded.cascadeProbabilityBy2100());
        assertTrue(guarded.timeline().stream().allMatch(point -> Double.isFinite(point.nonlinearDensity())
            && Double.isFinite(point.lowerBound()) && Double.isFinite(point.upperBound())
            && Double.isFinite(point.linearDensity())));
    }

    @Test
    void missingCatalogResourcesUseLabeledFiniteFallbackWithoutThrowing() throws InterruptedException {
        ClassLoader missingResources = new ClassLoader(null) {
            @Override public java.io.InputStream getResourceAsStream(String name) { return null; }
        };
        KesslerForecastEngine fallbackEngine = new KesslerForecastEngine(
            new KesslerDatasetLoader(missingResources));
        waitForCompletion(fallbackEngine);
        assertFalse(fallbackEngine.modelsAvailable());
        KesslerForecastEngine.Forecast fallback = fallbackEngine.forecast(2026, Double.NaN, Double.NaN);
        assertTrue(fallback.provenance().contains(KesslerForecastEngine.FALLBACK_PROVENANCE));
        assertTrue(Double.isFinite(fallback.startingDensity()));
        assertBrier(fallback.cascadeProbability10Year());
        assertBrier(fallback.cascadeProbability25Year());
        assertBrier(fallback.cascadeProbability50Year());
        assertBrier(fallback.cascadeProbabilityBy2100());
    }

    private static void waitForTraining(KesslerForecastEngine engine) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(40);
        while (!engine.trainingComplete() && System.nanoTime() < deadline) Thread.sleep(20);
        assertTrue(engine.trainingComplete());
        assertTrue(engine.modelsAvailable());
    }

    private static void waitForCompletion(KesslerForecastEngine engine) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (!engine.trainingComplete() && System.nanoTime() < deadline) Thread.sleep(10);
        assertTrue(engine.trainingComplete());
    }

    private static void assertScore(KesslerForecastEngine.Score score) {
        assertFiniteNonNegative(score.rmse());
        assertFiniteNonNegative(score.mae());
        assertFiniteNonNegative(score.mape());
    }

    private static void assertFiniteNonNegative(double value) {
        assertTrue(Double.isFinite(value) && value >= 0.0, "expected finite nonnegative value: " + value);
    }

    private static void assertBrier(double value) {
        assertTrue(Double.isFinite(value) && value >= 0.0 && value <= 1.0, "invalid Brier/probability: " + value);
    }
}
