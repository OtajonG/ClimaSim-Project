package com.climasim.visualization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class KesslerSimulationTest {
    @Test
    void orbitalStepKeepsPositionsAndVelocitiesFinite() {
        KesslerSimulation simulation = new KesslerSimulation();
        float radius = 1.1f;
        simulation.reset(List.of(new KesslerSimulation.Seed(0, KesslerSimulation.Kind.SATELLITE,
            new Vector3f(radius, 0, 0), new Vector3f(0, 0, (float) Math.sqrt(1.0 / radius)), true)));
        simulation.start();
        simulation.update(0.05f, 3000.0f, true);

        KesslerSimulation.BodySnapshot body = simulation.getSatellite(0);
        assertTrue(body.active);
        assertFinite(body.position);
        assertFinite(body.velocity);
    }

    @Test
    void impactBreaksUpBodiesWithVelocitySpreadAndCountsCollision() {
        KesslerSimulation simulation = new KesslerSimulation();
        Vector3f p = new Vector3f(1.08f, 0, 0);
        simulation.reset(List.of(
            new KesslerSimulation.Seed(1, KesslerSimulation.Kind.SATELLITE, p, new Vector3f(0, 0, 0.96f), true),
            new KesslerSimulation.Seed(2, KesslerSimulation.Kind.SATELLITE, p, new Vector3f(0, 0, -0.96f), true)));

        assertTrue(simulation.forceCollision(1, 2));
        assertEquals(1, simulation.totalCollisions());
        assertEquals(42, simulation.fragmentCount());
        assertFalse(simulation.getSatellite(1).active);
        List<KesslerSimulation.BodySnapshot> fragments = simulation.getBodySnapshots().stream()
            .filter(body -> body.kind == KesslerSimulation.Kind.FRAGMENT).toList();
        assertTrue(fragments.stream().anyMatch(body -> body.velocity.lengthSquared() > 0.0f));
        Vector3f first = fragments.get(0).velocity;
        assertTrue(fragments.stream().anyMatch(body -> body.velocity.distance(first) > 1.0e-5f),
            "breakup fragments should have a non-zero delta-v spread");
    }

    @Test
    void sweptBroadPhaseFindsFastCrossingBodiesBetweenFrameEndpoints() {
        KesslerSimulation simulation = new KesslerSimulation();
        simulation.reset(List.of(
            new KesslerSimulation.Seed(10, KesslerSimulation.Kind.SATELLITE,
                new Vector3f(1.1f, 0, -0.005f), new Vector3f(0, 0, 1.0f), true),
            new KesslerSimulation.Seed(11, KesslerSimulation.Kind.SATELLITE,
                new Vector3f(1.1f, 0, 0.005f), new Vector3f(0, 0, -1.0f), true)));
        simulation.start();

        simulation.update(0.05f, 3000.0f, true);

        assertTrue(simulation.totalCollisions() > 0,
            "swept collision detection must catch trajectories that cross within an integration step");
        assertTrue(simulation.fragmentCount() >= 10);
    }

    @Test
    void denseCrossingPopulationReachesEndgameWithoutExceedingFragmentCap() {
        KesslerSimulation simulation = new KesslerSimulation();
        List<KesslerSimulation.Seed> denseShell = new ArrayList<>();
        for (int i = 0; i < 60; i++)
            denseShell.add(new KesslerSimulation.Seed(i, KesslerSimulation.Kind.SATELLITE,
                new Vector3f(1.05f, 0, 0), new Vector3f(0, 0, (float) Math.sqrt(1.0 / 1.05)), true));
        simulation.reset(denseShell);
        simulation.start();

        for (int frame = 0; frame < 20 && simulation.phase() != KesslerSimulation.Phase.ENDGAME; frame++)
            simulation.update(0.05f, 3000.0f, true);

        assertEquals(KesslerSimulation.Phase.ENDGAME, simulation.phase());
        assertTrue(simulation.totalCollisions() > 0);
        assertTrue(simulation.fragmentCount() <= KesslerSimulation.MAX_FRAGMENTS);
        float probability = simulation.collisionProbabilityPerStep(0.01f);
        assertTrue(Float.isFinite(probability) && probability >= 0.0f && probability <= 1.0f);
    }

    @Test
    void resetRestoresBaselineAndRemovesBreakupState() {
        KesslerSimulation simulation = new KesslerSimulation();
        List<KesslerSimulation.Seed> baseline = List.of(
            new KesslerSimulation.Seed(1, KesslerSimulation.Kind.SATELLITE,
                new Vector3f(1.08f, 0, 0), new Vector3f(0, 0, 0.96f), true),
            new KesslerSimulation.Seed(2, KesslerSimulation.Kind.SATELLITE,
                new Vector3f(1.08f, 0.01f, 0), new Vector3f(0, 0, 0.96f), true));
        simulation.reset(baseline);
        simulation.forceCollision(1, 2);
        simulation.reset(baseline);

        assertEquals(2, simulation.activeSatelliteCount());
        assertEquals(0, simulation.fragmentCount());
        assertEquals(0, simulation.totalCollisions());
        assertEquals(KesslerSimulation.Phase.STABLE, simulation.phase());
    }

    @Test
    void triggerCollisionPacesFirstImpactAndAdvancesOrbitAtBaselineSpeed() {
        KesslerSimulation simulation = new KesslerSimulation();
        List<KesslerSimulation.Seed> seeds = List.of(
            new KesslerSimulation.Seed(1, KesslerSimulation.Kind.SATELLITE,
                new Vector3f(1.08f, 0.0f, 0.01f), new Vector3f(0.0f, 0.0f, 0.96f), true),
            new KesslerSimulation.Seed(2, KesslerSimulation.Kind.SATELLITE,
                new Vector3f(1.08f, 0.0f, -0.01f), new Vector3f(0.0f, 0.0f, -0.96f), true),
            new KesslerSimulation.Seed(3, KesslerSimulation.Kind.SATELLITE,
                new Vector3f(-1.08f, 0.02f, 0.0f), new Vector3f(0.0f, 0.0f, 0.96f), true),
            new KesslerSimulation.Seed(4, KesslerSimulation.Kind.SATELLITE,
                new Vector3f(0.0f, -1.08f, 0.0f), new Vector3f(0.96f, 0.0f, 0.0f), true));
        simulation.reset(seeds);
        Vector3f target = new Vector3f(0.0f, 0.0f, 1.08f);

        assertTrue(simulation.triggerCollisionAt(target));
        assertEquals(1, simulation.totalCollisions());
        assertEquals(42, simulation.fragmentCount(), "one click creates one paced seed breakup");
        assertEquals(KesslerSimulation.Phase.ONSET, simulation.phase(),
            "one impact must not immediately mark endgame");
        Vector3f before = new Vector3f(simulation.getSatellite(3).position);
        simulation.update(1.0f / 60.0f, 1.0f, true);
        Vector3f after = simulation.getSatellite(3).position;
        assertTrue(before.distance(after) > 1.0e-6f, "1x orbit time should visibly advance positions");
        assertTrue(simulation.fragmentCount() < KesslerSimulation.MAX_FRAGMENTS);
        assertTrue(simulation.collisionProbabilityPerStep(0.01f) > 0.0f,
            "live collision probability remains a nonzero value even when displayed in compact form");
    }

    @Test
    void manualImpactUsesRequestedHemisphereAndFlashLivesForThreeWallSeconds() {
        KesslerSimulation simulation = new KesslerSimulation();
        Vector3f cameraDirection = new Vector3f(0.3f, 0.2f, 0.93f).normalize();
        simulation.reset(List.of(
            new KesslerSimulation.Seed(1, KesslerSimulation.Kind.SATELLITE,
                new Vector3f(1.08f, 0.0f, 0.01f), new Vector3f(0.0f, 0.0f, 0.96f), true),
            new KesslerSimulation.Seed(2, KesslerSimulation.Kind.SATELLITE,
                new Vector3f(1.08f, 0.0f, -0.01f), new Vector3f(0.0f, 0.0f, -0.96f), true)));

        assertTrue(simulation.triggerCollision(cameraDirection));
        KesslerSimulation.ImpactSnapshot impact = simulation.getLastImpactSnapshot();
        assertTrue(impact.position.dot(cameraDirection) > 0.0f,
            "manual impact should be staged on the camera-facing hemisphere");
        assertTrue(impact.position.length() > KesslerSimulation.EARTH_RADIUS,
            "impact must sit outside the physical Earth surface");
        assertEquals(42, impact.fragmentCount);

        List<KesslerSimulation.BodySnapshot> fragments = simulation.getBodySnapshots().stream()
            .filter(body -> body.kind == KesslerSimulation.Kind.FRAGMENT).toList();
        assertEquals(42, fragments.size());
        assertTrue(fragments.stream().allMatch(body -> finite(body.position) && finite(body.velocity)));
        Vector3f referenceVelocity = fragments.get(0).velocity;
        assertTrue(fragments.stream().anyMatch(body -> body.velocity.distance(referenceVelocity) > 1.0e-5f),
            "breakup fragments need visible velocity spread");
        assertTrue(fragments.stream().anyMatch(body -> body.velocity.length() >= 0.10f),
            "direct demo ejecta should have enough velocity to spread visibly over several seconds");

        simulation.start();
        for (int i = 0; i < 40; i++) simulation.update(0.05f, 3000.0f, true);
        assertEquals(2.0f, simulation.getImpactSnapshots().get(0).age, 1.0e-4f,
            "flash age follows elapsed wall time, independent of simulation speed");
        assertFalse(simulation.getImpactSnapshots().isEmpty(), "flash must remain active for multiple seconds");

        for (int i = 0; i < 21; i++) simulation.update(0.05f, 1.0f, true);
        assertTrue(simulation.getImpactSnapshots().isEmpty(), "flash expires after its three-second lifetime");
        assertTrue(simulation.getLastImpactSnapshot().age >= KesslerSimulation.IMPACT_FLASH_DURATION_SECONDS,
            "last-impact telemetry remains available after the visible flash expires");
    }

    @Test
    void allFragmentsContinueMovingAtThePoolCapWithinBoundedTime() {
        KesslerSimulation simulation = new KesslerSimulation();
        List<KesslerSimulation.Seed> fragments = new ArrayList<>(KesslerSimulation.MAX_FRAGMENTS);
        for (int i = 0; i < KesslerSimulation.MAX_FRAGMENTS; i++) {
            double angle = i * (Math.PI * 2.0 / KesslerSimulation.MAX_FRAGMENTS);
            Vector3f position = new Vector3f((float) (1.15 * Math.cos(angle)),
                (float) (1.15 * Math.sin(angle)), 0.0f);
            Vector3f velocity = new Vector3f((float) -Math.sin(angle), (float) Math.cos(angle), 0.0f)
                .mul((float) Math.sqrt(1.0 / 1.15));
            fragments.add(new KesslerSimulation.Seed(1_000_000 + i,
                KesslerSimulation.Kind.FRAGMENT, position, velocity, true));
        }
        simulation.reset(fragments);
        simulation.start();
        Vector3f before = new Vector3f(simulation.getBodySnapshots().get(0).position);
        long started = System.nanoTime();

        simulation.update(1.0f / 60.0f, 1.0f, true);

        long elapsedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
        Vector3f after = simulation.getBodySnapshots().get(0).position;
        assertTrue(before.distance(after) > 1.0e-6f, "active fragments keep integrating at the cap");
        assertTrue(elapsedMillis < 5000, "4096-fragment broad phase should finish within five seconds");
        assertEquals(KesslerSimulation.MAX_FRAGMENTS, simulation.fragmentCount());
        for (KesslerSimulation.BodySnapshot body : simulation.getBodySnapshots()) {
            if (body.active) {
                assertFinite(body.position);
                assertFinite(body.velocity);
            }
        }
    }

    @Test
    void orbitalShellsAreVisibleByDefault() {
        SatelliteRenderOptions options = new SatelliteRenderOptions();
        assertTrue(options.showSatellites());
        assertTrue(options.showDebris());
        assertTrue(options.showTrails());
        assertTrue(options.showImpactFlashes());
        assertTrue(options.showShellRings());
        assertTrue(options.showLeo());
        assertTrue(options.showMeo());
        assertTrue(options.showGeo());
    }

    private static void assertFinite(Vector3f vector) {
        assertTrue(Float.isFinite(vector.x) && Float.isFinite(vector.y) && Float.isFinite(vector.z));
    }

    private static boolean finite(Vector3f vector) {
        return Float.isFinite(vector.x) && Float.isFinite(vector.y) && Float.isFinite(vector.z);
    }
}
