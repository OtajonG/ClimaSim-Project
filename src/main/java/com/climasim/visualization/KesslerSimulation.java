package com.climasim.visualization;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.joml.Vector3f;

/**
 * Bounded, headless orbital-cascade model. Positions use Earth radii and time
 * uses sqrt(R_earth^3 / mu_earth) (~806 seconds), so mu=1 in the integrator.
 * The collision radius is deliberately enlarged for this representative scene.
 */
public final class KesslerSimulation {
    public static final int MAX_FRAGMENTS = 4096;
    public static final float EARTH_RADIUS = 1.0f;
    public static final float EARTH_RADIUS_KM = 6371.0f;
    /** Physical radius used for the deliberately staged, camera-facing demo impact. */
    public static final float MANUAL_IMPACT_RADIUS = 1.10f;
    public static final float COLLISION_RADIUS = 0.0025f;
    public static final float IMPACT_FLASH_DURATION_SECONDS = 3.0f;
    private static final float MU = 1.0f;
    private static final float TIME_UNIT_SECONDS = 806.0f;
    /** Baseline visual time compression: one wall-clock second advances one simulation minute. */
    public static final float BASE_TIME_COMPRESSION = 60.0f;
    private static final float MAX_FRAME_SECONDS = 0.05f;
    private static final float MAX_NORMALIZED_STEP = 0.16f;
    private static final int MAX_SUBSTEPS = 16;
    private static final int MAX_COLLISIONS_PER_STEP = 3;
    private static final float FRAGMENT_IMMUNITY_SECONDS = 120.0f;
    private static final float CELL_SIZE = COLLISION_RADIUS * 20.0f;

    public enum Phase { STABLE, ONSET, CASCADE, ENDGAME }
    public enum Kind { SATELLITE, TRACKED_DEBRIS, FRAGMENT }

    public static final class Seed {
        public final int id;
        public final Kind kind;
        public final Vector3f position;
        public final Vector3f velocity;
        public final boolean active;

        public Seed(int id, Kind kind, Vector3f position, Vector3f velocity, boolean active) {
            this.id = id;
            this.kind = kind;
            this.position = new Vector3f(position);
            this.velocity = new Vector3f(velocity);
            this.active = active;
        }
    }

    public static final class BodySnapshot {
        public final int id;
        public final Kind kind;
        public final Vector3f position;
        public final Vector3f velocity;
        public final boolean active;

        private BodySnapshot(Body body) {
            id = body.id;
            kind = body.kind;
            position = new Vector3f(body.position);
            velocity = new Vector3f(body.velocity);
            active = body.active;
        }
    }

    public static final class ImpactSnapshot {
        public final Vector3f position;
        public final float age;
        public final int fragmentCount;

        private ImpactSnapshot(Impact impact) {
            position = new Vector3f(impact.position);
            age = impact.age;
            fragmentCount = impact.fragmentCount;
        }
    }

    private static final class Body {
        final int id;
        final Kind kind;
        final Vector3f previousPosition;
        final Vector3f position;
        final Vector3f velocity;
        boolean active;
        double immuneUntil;
        int collisionGroup;

        Body(Seed seed) {
            id = seed.id;
            kind = seed.kind;
            position = new Vector3f(seed.position);
            previousPosition = new Vector3f(seed.position);
            velocity = new Vector3f(seed.velocity);
            active = seed.active;
        }
    }

    private static final class Impact {
        final Vector3f position;
        float age;
        int fragmentCount;
        Impact(Vector3f position) { this.position = new Vector3f(position); }
    }

    private record Cell(int x, int y, int z) {}

    private final List<Body> bodies = new ArrayList<>();
    private final Map<Integer, Body> bodiesById = new HashMap<>();
    private final List<Impact> impacts = new ArrayList<>();
    private final Map<Cell, List<Body>> collisionGrid = new HashMap<>();
    private final ArrayDeque<List<Body>> bucketPool = new ArrayDeque<>();
    private final Set<Long> checkedPairs = new HashSet<>();
    private Impact lastImpact;
    private List<Seed> baseline = List.of();
    private final Random random = new Random(0x4B4553534C45524CL);
    private Phase phase = Phase.STABLE;
    private boolean running;
    private float simulatedTime;
    private int initialSatelliteCount;
    private int totalCollisions;
    private int activeSatelliteCount;
    private int activeTrackedDebrisCount;
    private int activeFragmentCount;
    private int nextFragmentId = 1_000_000;
    private int nextCollisionGroup = 1;
    private float launchGrowthMultiplier = 1.0f;
    private float annualDeorbitRate = 0.05f;
    private int scenarioYear = 2026;

    public void reset(List<Seed> baseline) {
        List<Seed> saved = new ArrayList<>();
        if (baseline != null) for (Seed seed : baseline)
            saved.add(new Seed(seed.id, seed.kind, seed.position, seed.velocity, seed.active));
        this.baseline = List.copyOf(saved);
        bodies.clear();
        bodiesById.clear();
        recycleGridBuckets();
        impacts.clear();
        lastImpact = null;
        simulatedTime = 0.0f;
        totalCollisions = 0;
        nextFragmentId = 1_000_000;
        nextCollisionGroup = 1;
        activeSatelliteCount = 0;
        activeTrackedDebrisCount = 0;
        activeFragmentCount = 0;
        phase = Phase.STABLE;
        running = false;
        for (Seed seed : this.baseline) addBody(new Body(seed));
        initialSatelliteCount = activeSatelliteCount;
    }

    /** Scenario controls alter breakup yield and low-orbit drag without changing orbital integrator state. */
    public void setScenarioParameters(int year, float growthMultiplier, float deorbitRate) {
        scenarioYear = Math.max(1957, Math.min(2100, year));
        launchGrowthMultiplier = Float.isFinite(growthMultiplier)
            ? Math.max(0.5f, Math.min(2.5f, growthMultiplier)) : 1.0f;
        annualDeorbitRate = Float.isFinite(deorbitRate)
            ? Math.max(0.0f, Math.min(0.20f, deorbitRate)) : 0.05f;
    }

    private void addBody(Body body) {
        bodies.add(body);
        bodiesById.put(body.id, body);
        if (body.active) incrementCount(body.kind, 1);
    }

    private void incrementCount(Kind kind, int amount) {
        switch (kind) {
            case SATELLITE -> activeSatelliteCount += amount;
            case TRACKED_DEBRIS -> activeTrackedDebrisCount += amount;
            case FRAGMENT -> activeFragmentCount += amount;
        }
    }

    private void deactivate(Body body) {
        if (!body.active) return;
        body.active = false;
        incrementCount(body.kind, -1);
    }

    public void start() {
        running = true;
        if (phase == Phase.STABLE) phase = Phase.ONSET;
    }

    public boolean triggerCollisionAt(Vector3f position) {
        if (position == null || !finite(position)
                || position.lengthSquared() < EARTH_RADIUS * EARTH_RADIUS) return false;
        start();
        Body first = null;
        Body second = null;
        double nearest = Double.POSITIVE_INFINITY;
        double nextNearest = Double.POSITIVE_INFINITY;
        for (Body body : bodies) {
            if (!body.active || body.kind != Kind.SATELLITE) continue;
            double score = body.position.distanceSquared(position);
            if (score < nearest) {
                second = first;
                nextNearest = nearest;
                first = body;
                nearest = score;
            } else if (score < nextNearest) {
                second = body;
                nextNearest = score;
            }
        }
        if (first == null || second == null) return false;
        Vector3f normal = safeNormal(position, new Vector3f(0, 0, 1));
        Vector3f tangent = orbitalTangent(normal);
        first.position.set(position).fma(-COLLISION_RADIUS * 0.15f, normal);
        second.position.set(position).fma(COLLISION_RADIUS * 0.15f, normal);
        first.previousPosition.set(first.position);
        second.previousPosition.set(second.position);
        first.velocity.set(tangent).mul((float) Math.sqrt(MU / Math.max(position.length(), 1.01f)));
        second.velocity.set(first.velocity).fma(0.0005f, normal).negate();
        resolveCollision(first, second, position, true);
        return true;
    }

    /** Triggers an immediate demo impact along the supplied outward camera direction. */
    public boolean triggerCollision(Vector3f cameraDirection) {
        Vector3f outward = safeNormal(cameraDirection, new Vector3f(0.0f, 0.0f, 1.0f));
        return triggerCollisionAt(outward.mul(MANUAL_IMPACT_RADIUS));
    }

    public boolean forceCollision(int firstId, int secondId) {
        Body first = find(firstId);
        Body second = find(secondId);
        if (first == null || second == null || first == second || !first.active || !second.active) return false;
        Vector3f point = new Vector3f(first.position).add(second.position).mul(0.5f);
        resolveCollision(first, second, point, true);
        return true;
    }

    public void forcePhase(Phase requested, Vector3f impactPoint) {
        if (requested == null) return;
        if (requested == Phase.STABLE) {
            reset(baseline);
            return;
        }
        start();
        if (totalCollisions == 0) triggerCollisionAt(impactPoint == null
            ? new Vector3f(0, 0, 1.08f) : impactPoint);
        while (phase.ordinal() < requested.ordinal() && activeSatelliteCount() > 1
                && totalCollisions < (requested == Phase.ENDGAME ? 80 : 8)) {
            Body first = null;
            Body second = null;
            for (Body body : bodies) {
                if (body.active && body.kind == Kind.SATELLITE) {
                    if (first == null) first = body;
                    else { second = body; break; }
                }
            }
            if (first == null || second == null) break;
            forceCollision(first.id, second.id);
            if (requested == Phase.CASCADE && phase == Phase.CASCADE) break;
        }
        if (requested.ordinal() > phase.ordinal()) phase = requested;
    }

    public void update(float frameDeltaSeconds, float speedMultiplier, boolean playing) {
        if (!running || !playing || !Float.isFinite(frameDeltaSeconds) || frameDeltaSeconds <= 0.0f) return;
        float safeSeconds = Math.min(frameDeltaSeconds, MAX_FRAME_SECONDS);
        float speed = Float.isFinite(speedMultiplier) ? Math.max(0.0f, Math.min(3000.0f, speedMultiplier)) : 1.0f;
        float simulatedSeconds = safeSeconds * speed * BASE_TIME_COMPRESSION;
        float normalizedDelta = Math.min(MAX_NORMALIZED_STEP, simulatedSeconds / TIME_UNIT_SECONDS);
        int steps = Math.max(1, Math.min(MAX_SUBSTEPS, (int) Math.ceil(normalizedDelta / 0.01f)));
        float dt = normalizedDelta / steps;
        int collisionsThisFrame = 0;
        for (int step = 0; step < steps; step++) {
            integrate(dt);
            if (collisionsThisFrame < MAX_COLLISIONS_PER_STEP)
                collisionsThisFrame += resolveNearbyCollisions(MAX_COLLISIONS_PER_STEP - collisionsThisFrame);
            simulatedTime += dt * TIME_UNIT_SECONDS;
            updatePhase();
        }
        updateImpacts(safeSeconds);
    }

    private void integrate(float dt) {
        for (Body body : bodies) {
            if (!body.active) continue;
            float r2 = body.position.lengthSquared();
            if (!Float.isFinite(r2) || r2 < EARTH_RADIUS * EARTH_RADIUS || r2 > 100.0f) {
                deactivate(body);
                continue;
            }
            float invR3 = 1.0f / (r2 * (float) Math.sqrt(r2));
            body.previousPosition.set(body.position);
            body.velocity.fma(-MU * invR3 * dt, body.position);
            body.position.fma(dt, body.velocity);
            // Simple upper-atmosphere drag: low per orbit, significant only near decay.
            float altitude = body.position.length() - EARTH_RADIUS;
            if (altitude < 0.025f) {
                float drag = 0.08f + annualDeorbitRate * 1.5f;
                body.velocity.mul(1.0f - Math.min(0.025f, dt * drag));
            }
            if (!finite(body.position) || !finite(body.velocity)) deactivate(body);
        }
    }

    private int resolveNearbyCollisions(int collisionBudget) {
        recycleGridBuckets();
        for (Body body : bodies) {
            if (!body.active || body.immuneUntil > simulatedTime) continue;
            int minX = cellAxis(Math.min(body.previousPosition.x, body.position.x));
            int minY = cellAxis(Math.min(body.previousPosition.y, body.position.y));
            int minZ = cellAxis(Math.min(body.previousPosition.z, body.position.z));
            int maxX = cellAxis(Math.max(body.previousPosition.x, body.position.x));
            int maxY = cellAxis(Math.max(body.previousPosition.y, body.position.y));
            int maxZ = cellAxis(Math.max(body.previousPosition.z, body.position.z));
            for (int x = minX; x <= maxX; x++) for (int y = minY; y <= maxY; y++)
                for (int z = minZ; z <= maxZ; z++)
                    bucket(new Cell(x, y, z)).add(body);
        }
        int impactsThisStep = 0;
        checkedPairs.clear();
        outer:
        for (Map.Entry<Cell, List<Body>> entry : collisionGrid.entrySet()) {
            Cell cell = entry.getKey();
            for (Body first : entry.getValue()) {
                for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                    List<Body> neighbors = collisionGrid.get(new Cell(cell.x + dx, cell.y + dy, cell.z + dz));
                    if (neighbors == null) continue;
                    for (Body second : neighbors) {
                        if (first.id >= second.id || !second.active || second.immuneUntil > simulatedTime
                                || (first.collisionGroup != 0 && first.collisionGroup == second.collisionGroup)) continue;
                        long pairKey = ((long) first.id << 32) ^ (second.id & 0xffffffffL);
                        if (!checkedPairs.add(pairKey)) continue;
                        float maxDistance = bodyContactRadius(first) + bodyContactRadius(second);
                        float closestTime = closestApproachTime(first, second);
                        Vector3f separation = relativePositionAt(first, second, closestTime);
                        if (separation.lengthSquared() <= maxDistance * maxDistance) {
                            Vector3f firstAt = new Vector3f(first.previousPosition)
                                .lerp(first.position, closestTime);
                            Vector3f secondAt = new Vector3f(second.previousPosition)
                                .lerp(second.position, closestTime);
                            Vector3f point = firstAt.add(secondAt).mul(0.5f);
                            resolveCollision(first, second, point, false);
                            if (++impactsThisStep >= collisionBudget) break outer;
                        }
                    }
                }
            }
        }
        if (bodies.size() > baseline.size() + MAX_FRAGMENTS * 2)
            compactInactiveBodies();
        return impactsThisStep;
    }

    private void compactInactiveBodies() {
        bodies.removeIf(body -> !body.active);
        bodiesById.values().removeIf(body -> !body.active);
    }

    private List<Body> bucket(Cell key) {
        List<Body> bucket = collisionGrid.get(key);
        if (bucket == null) {
            bucket = bucketPool.pollFirst();
            if (bucket == null) bucket = new ArrayList<>(8);
            collisionGrid.put(key, bucket);
        }
        return bucket;
    }

    private void recycleGridBuckets() {
        for (List<Body> bucket : collisionGrid.values()) {
            bucket.clear();
            bucketPool.addLast(bucket);
        }
        collisionGrid.clear();
    }

    private float bodyContactRadius(Body body) {
        return body.kind == Kind.SATELLITE ? COLLISION_RADIUS * 0.75f : COLLISION_RADIUS * 0.25f;
    }

    private void resolveCollision(Body first, Body second, Vector3f point, boolean direct) {
        if (!first.active || !second.active) return;
        deactivate(first);
        deactivate(second);
        totalCollisions++;
        Impact impact = new Impact(point);
        impacts.add(impact);
        lastImpact = impact;
        int baseYield = direct ? 42 : 10;
        if (!direct) baseYield = Math.max(2, Math.min(16,
            Math.round(baseYield * (0.65f + launchGrowthMultiplier * 0.35f))));
        int budget = Math.min(MAX_FRAGMENTS - activeFragmentCount, baseYield);
        if (budget > 0) {
            spawnFragments(point, new Vector3f(first.velocity).add(second.velocity).mul(0.5f), budget, direct);
            impact.fragmentCount = budget;
        }
        updatePhase();
    }

    private void spawnFragments(Vector3f origin, Vector3f parentVelocity, int count, boolean direct) {
        Vector3f radial = safeNormal(origin, new Vector3f(0, 0, 1));
        Vector3f tangent = orbitalTangent(radial);
        Vector3f bitangent = new Vector3f(radial).cross(tangent).normalize();
        int group = nextCollisionGroup++;
        for (int i = 0; i < count && activeFragmentCount < MAX_FRAGMENTS; i++) {
            float a = random.nextFloat() * (float) (Math.PI * 2.0);
            float b = (random.nextFloat() - 0.5f) * 0.9f;
            Vector3f direction = new Vector3f(radial).mul(b)
                .fma((float) Math.cos(a), tangent).fma((float) Math.sin(a), bitangent).normalize();
            // Direct demo impacts use high-speed ejecta (roughly 1-2.5 km/s in this
            // Earth-radius/time unit system) so the burst spreads visibly in 3-6 s.
            // Natural cascade impacts retain the smaller physical perturbation so
            // their collision rate and endgame progression stay stable.
            float deltaV = direct
                ? 0.12f + random.nextFloat() * 0.20f
                : 0.008f + random.nextFloat() * 0.016f;
            Vector3f position = new Vector3f(origin).fma(0.0002f + random.nextFloat() * 0.002f, direction);
            Vector3f velocity = new Vector3f(parentVelocity).fma(deltaV, direction);
            if (finite(position) && finite(velocity)) {
                Body fragment = new Body(new Seed(nextFragmentId++, Kind.FRAGMENT, position, velocity, true));
                fragment.immuneUntil = simulatedTime + FRAGMENT_IMMUNITY_SECONDS;
                fragment.collisionGroup = group;
                addBody(fragment);
            }
        }
    }

    private void updatePhase() {
        int active = activeSatelliteCount;
        int fragments = activeFragmentCount;
        if (phase == Phase.STABLE || phase == Phase.ONSET) {
            if (totalCollisions >= 4 || (totalCollisions >= 2 && fragments >= 120)) phase = Phase.CASCADE;
        }
        if (phase == Phase.CASCADE && (active <= Math.max(1, initialSatelliteCount / 5)
                || totalCollisions >= Math.max(24, initialSatelliteCount / 2)))
            phase = Phase.ENDGAME;
    }

    private void updateImpacts(float realDeltaSeconds) {
        if (lastImpact != null && !impacts.contains(lastImpact))
            lastImpact.age += realDeltaSeconds;
        for (Impact impact : impacts) impact.age += realDeltaSeconds;
        impacts.removeIf(impact -> impact.age >= IMPACT_FLASH_DURATION_SECONDS);
    }

    private static int cellAxis(float coordinate) {
        return (int) Math.floor(coordinate / CELL_SIZE);
    }

    private static float closestApproachTime(Body first, Body second) {
        Vector3f start = new Vector3f(first.previousPosition).sub(second.previousPosition);
        Vector3f firstTravel = new Vector3f(first.position).sub(first.previousPosition);
        Vector3f secondTravel = new Vector3f(second.position).sub(second.previousPosition);
        Vector3f relativeTravel = firstTravel.sub(secondTravel);
        float denominator = relativeTravel.lengthSquared();
        if (!Float.isFinite(denominator) || denominator < 1.0e-12f) return 1.0f;
        return Math.max(0.0f, Math.min(1.0f, -start.dot(relativeTravel) / denominator));
    }

    private static Vector3f relativePositionAt(Body first, Body second, float t) {
        Vector3f firstAt = new Vector3f(first.previousPosition).lerp(first.position, t);
        Vector3f secondAt = new Vector3f(second.previousPosition).lerp(second.position, t);
        return firstAt.sub(secondAt);
    }

    private Body find(int id) {
        return bodiesById.get(id);
    }

    private static Vector3f safeNormal(Vector3f value, Vector3f fallback) {
        if (value == null || !finite(value) || value.lengthSquared() < 1.0e-10f) return new Vector3f(fallback);
        return new Vector3f(value).normalize();
    }

    private static Vector3f orbitalTangent(Vector3f radial) {
        Vector3f axis = Math.abs(radial.y) > 0.92f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
        return new Vector3f(axis).cross(radial).normalize();
    }

    private static boolean finite(Vector3f v) {
        return Float.isFinite(v.x) && Float.isFinite(v.y) && Float.isFinite(v.z);
    }

    public List<BodySnapshot> getBodySnapshots() {
        List<BodySnapshot> result = new ArrayList<>(bodies.size());
        for (Body body : bodies) result.add(new BodySnapshot(body));
        return result;
    }

    public List<ImpactSnapshot> getImpactSnapshots() {
        List<ImpactSnapshot> result = new ArrayList<>(impacts.size());
        for (Impact impact : impacts) result.add(new ImpactSnapshot(impact));
        return result;
    }

    public ImpactSnapshot getLastImpactSnapshot() {
        return lastImpact == null ? null : new ImpactSnapshot(lastImpact);
    }

    public BodySnapshot getSatellite(int id) {
        Body body = find(id);
        return body == null || body.kind != Kind.SATELLITE ? null : new BodySnapshot(body);
    }
    public boolean isSatelliteActive(int id) {
        Body body = find(id);
        return body != null && body.kind == Kind.SATELLITE && body.active;
    }
    public boolean copySatellitePosition(int id, Vector3f destination) {
        Body body = find(id);
        if (body == null || body.kind != Kind.SATELLITE) return false;
        destination.set(body.position);
        return true;
    }

    public int activeSatelliteCount() { return activeSatelliteCount; }
    public int fragmentCount() { return activeFragmentCount; }
    public int trackedDebrisCount() { return activeTrackedDebrisCount; }
    public int totalCollisions() { return totalCollisions; }
    public Phase phase() { return phase; }
    public boolean isRunning() { return running; }
    public float simulatedTime() { return simulatedTime; }

    public float spatialDensity() {
        double shellsVolume = 4.0 / 3.0 * Math.PI * (Math.pow(6.7, 3) - Math.pow(1.01, 3));
        double density = (activeSatelliteCount + activeTrackedDebrisCount + activeFragmentCount) / shellsVolume;
        return Double.isFinite(density) ? (float) Math.max(0.0, density) : 0.0f;
    }

    public float collisionProbabilityPerStep(float normalizedStep) {
        int count = activeSatelliteCount + activeTrackedDebrisCount + activeFragmentCount;
        if (count < 2 || !Float.isFinite(normalizedStep) || normalizedStep <= 0.0f) return 0.0f;
        Vector3f meanVelocity = new Vector3f();
        int sampled = 0;
        int stride = Math.max(1, bodies.size() / 512);
        for (int i = 0; i < bodies.size(); i += stride) {
            Body body = bodies.get(i);
            if (body.active && finite(body.velocity)) { meanVelocity.add(body.velocity); sampled++; }
        }
        if (sampled == 0) return 0.0f;
        meanVelocity.div(sampled);
        double variance = 0.0;
        for (int i = 0; i < bodies.size(); i += stride) {
            Body body = bodies.get(i);
            if (body.active && finite(body.velocity)) variance += body.velocity.distanceSquared(meanVelocity);
        }
        double meanRelativeSpeed = Math.sqrt(Math.max(0.0, 2.0 * variance / sampled));
        double volume = 4.0 / 3.0 * Math.PI * (Math.pow(6.7, 3) - Math.pow(1.01, 3));
        double numberDensity = count / volume;
        double crossSection = Math.PI * Math.pow(2.0 * COLLISION_RADIUS, 2);
        double expectedPairs = (double) count * (count - 1) * 0.5;
        double hazard = expectedPairs * crossSection * meanRelativeSpeed
            * Math.max(0.0, normalizedStep) / volume;
        if (!Double.isFinite(numberDensity) || !Double.isFinite(hazard)) return 0.0f;
        double probability = 1.0 - Math.exp(-Math.max(0.0, hazard));
        return (float) Math.max(0.0, Math.min(1.0, probability));
    }

    public int bodyCount() { return bodies.size(); }
    public boolean isBodyActive(int index) { return index >= 0 && index < bodies.size() && bodies.get(index).active; }
    public Kind bodyKind(int index) { return bodies.get(index).kind; }
    public void copyBodyPosition(int index, Vector3f destination) { destination.set(bodies.get(index).position); }
    public void copyBodyVelocity(int index, Vector3f destination) { destination.set(bodies.get(index).velocity); }
    public int scenarioYear() { return scenarioYear; }
    public float launchGrowthMultiplier() { return launchGrowthMultiplier; }
    public float annualDeorbitRate() { return annualDeorbitRate; }

    public String phaseDescription() {
        return switch (phase) {
            case STABLE -> "Stable shells: satellites and tracked objects follow inclined orbits.";
            case ONSET -> "First breakup: fragments now cross active orbital paths.";
            case CASCADE -> "Cascade: collisions add fragments and increase the encounter rate.";
            case ENDGAME -> "Endgame: dense debris bands threaten continued use of low orbit.";
        };
    }

    private int countActive(Kind kind) {
        return switch (kind) {
            case SATELLITE -> activeSatelliteCount;
            case TRACKED_DEBRIS -> activeTrackedDebrisCount;
            case FRAGMENT -> activeFragmentCount;
        };
    }
}
