package com.climasim.visualization;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import static org.lwjgl.opengl.GL11.GL_BLEND;
import static org.lwjgl.opengl.GL11.GL_CULL_FACE;
import static org.lwjgl.opengl.GL11.GL_LINE_WIDTH_RANGE;
import static org.lwjgl.opengl.GL14.GL_BLEND_DST_RGB;
import static org.lwjgl.opengl.GL14.GL_BLEND_DST_ALPHA;
import static org.lwjgl.opengl.GL14.GL_BLEND_SRC_RGB;
import static org.lwjgl.opengl.GL14.GL_BLEND_SRC_ALPHA;
import static org.lwjgl.opengl.GL11.GL_DEPTH_TEST;
import static org.lwjgl.opengl.GL11.GL_DEPTH_WRITEMASK;
import static org.lwjgl.opengl.GL11.GL_FLOAT;
import static org.lwjgl.opengl.GL11.GL_LINE_LOOP;
import static org.lwjgl.opengl.GL11.GL_LINE_WIDTH;
import static org.lwjgl.opengl.GL11.GL_LINE_STRIP;
import static org.lwjgl.opengl.GL11.GL_LINEAR;
import static org.lwjgl.opengl.GL11.GL_LINEAR_MIPMAP_LINEAR;
import static org.lwjgl.opengl.GL11.GL_ONE;
import static org.lwjgl.opengl.GL11.GL_ONE_MINUS_SRC_ALPHA;
import static org.lwjgl.opengl.GL11.GL_POINTS;
import static org.lwjgl.opengl.GL11.GL_RGBA;
import static org.lwjgl.opengl.GL11.GL_SRC_ALPHA;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_2D;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_BINDING_2D;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_MAG_FILTER;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_MIN_FILTER;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_WRAP_S;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_WRAP_T;
import static org.lwjgl.opengl.GL11.GL_TRIANGLES;
import static org.lwjgl.opengl.GL11.GL_UNSIGNED_BYTE;
import static org.lwjgl.opengl.GL11.glBindTexture;
import static org.lwjgl.opengl.GL11.glBlendFunc;
import static org.lwjgl.opengl.GL14.glBlendFuncSeparate;
import static org.lwjgl.opengl.GL11.glDeleteTextures;
import static org.lwjgl.opengl.GL11.glDisable;
import static org.lwjgl.opengl.GL11.glDepthMask;
import static org.lwjgl.opengl.GL11.glDrawArrays;
import static org.lwjgl.opengl.GL11.glEnable;
import static org.lwjgl.opengl.GL11.glGenTextures;
import static org.lwjgl.opengl.GL11.glGetBoolean;
import static org.lwjgl.opengl.GL11.glGetFloat;
import static org.lwjgl.opengl.GL11.glGetFloatv;
import static org.lwjgl.opengl.GL11.glGetInteger;
import static org.lwjgl.opengl.GL11.glIsEnabled;
import static org.lwjgl.opengl.GL11.glLineWidth;
import static org.lwjgl.opengl.GL11.glTexImage2D;
import static org.lwjgl.opengl.GL11.glTexParameteri;
import static org.lwjgl.opengl.GL12.GL_CLAMP_TO_EDGE;
import static org.lwjgl.opengl.GL13.GL_TEXTURE0;
import static org.lwjgl.opengl.GL13.GL_ACTIVE_TEXTURE;
import static org.lwjgl.opengl.GL13.glActiveTexture;
import static org.lwjgl.opengl.GL15.GL_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15.GL_ARRAY_BUFFER_BINDING;
import static org.lwjgl.opengl.GL15.GL_DYNAMIC_DRAW;
import static org.lwjgl.opengl.GL15.glBindBuffer;
import static org.lwjgl.opengl.GL15.glBufferData;
import static org.lwjgl.opengl.GL15.glBufferSubData;
import static org.lwjgl.opengl.GL15.glDeleteBuffers;
import static org.lwjgl.opengl.GL15.glGenBuffers;
import static org.lwjgl.opengl.GL20.glEnableVertexAttribArray;
import static org.lwjgl.opengl.GL20.GL_CURRENT_PROGRAM;
import static org.lwjgl.opengl.GL20.glUseProgram;
import static org.lwjgl.opengl.GL20.glVertexAttribPointer;
import static org.lwjgl.opengl.GL30.glBindVertexArray;
import static org.lwjgl.opengl.GL30.GL_VERTEX_ARRAY_BINDING;
import static org.lwjgl.opengl.GL30.glDeleteVertexArrays;
import static org.lwjgl.opengl.GL30.glGenVertexArrays;
import static org.lwjgl.opengl.GL30.glGenerateMipmap;
import static org.lwjgl.opengl.GL32.GL_PROGRAM_POINT_SIZE;
import static org.lwjgl.stb.STBImage.stbi_image_free;
import static org.lwjgl.stb.STBImage.stbi_load;
import static org.lwjgl.stb.STBImage.stbi_set_flip_vertically_on_load;
import static org.lwjgl.system.MemoryUtil.memAllocFloat;
import static org.lwjgl.system.MemoryUtil.memAllocInt;
import static org.lwjgl.system.MemoryUtil.memFree;
import org.lwjgl.system.MemoryStack;

import com.climasim.globe.PointShader;
import com.climasim.globe.TexturedQuadShader;
import com.climasim.state.StateManager;

public class SatelliteRenderer {

    private final PointShader        pointShader;
    private final TexturedQuadShader texturedShader;

    // Real-world active-satellite population (~2024, order of magnitude from
    // public catalogs such as the UCS Satellite Database / Space-Track) is
    // roughly LEO 85%, MEO 3%, GEO 12% — LEO is now dominated by mega-
    // constellations like Starlink, MEO by the four GNSS constellations
    // (GPS/GLONASS/Galileo/BeiDou), and GEO by comms/weather/relay birds.
    // 60 satellites can't reproduce that ratio and still show a MEO or GEO
    // shell (85/3/12 of 60 rounds MEO down to ~2 satellites total). Bumping
    // the budget to 300 keeps every named shell visibly populated while still
    // being trivial for point/quad rendering. Tune this single constant if
    // you want it sparser or denser — nothing else needs to change.
    private static final int   MAX_SATELLITES = 300;
    private static final int   MAX_DEBRIS     = 300;
    private static final int   TRAIL_POINTS   = 30;
    private static final int   MAX_TRAILS     = 8;
    private static final float SATELLITE_SIZE = 0.04f;
    private static final float EARTH_RADIUS   = 1.2f;
    private static final int RING_POINTS = 48;
    private static final float[] PHYSICAL_ORBIT_RADII = {
        1.063f, 1.066f, 1.082f, 1.045f, 1.11f, 1.12f,
        4.16f, 4.18f, 4.20f, 6.61f, 6.62f
    };

    // =========================================================================
    // ORBITAL SHELL DEFINITIONS — LEO / MEO / GEO
    // =========================================================================
    // Each shell: { orbitRadius, inclination_degrees, count, speed_multiplier }
    // LEO  ~160-2000 km  → radius 1.35-1.55  fast
    // MEO  ~2000-35786km → radius 1.6-1.9    medium
    // GEO  ~35786 km     → radius 2.0-2.1    slow, equatorial
    private static final float[][] ORBITAL_SHELLS = {
        // LEO — 6 planes, high inclination, fast
        { 1.35f,  51.6f, 0 },   // ISS-like
        { 1.40f,  53.0f, 0 },   // Starlink-like
        { 1.45f,  97.6f, 0 },   // Sun-synchronous
        { 1.50f,  28.5f, 0 },   // Cape Canaveral inclination
        { 1.55f,  70.0f, 0 },   // High-inclination LEO
        { 1.38f,  87.0f, 0 },   // Near-polar LEO

        // MEO — GPS/Galileo-like, medium inclination
        { 1.70f,  55.0f, 0 },   // GPS Block II
        { 1.75f,  56.0f, 0 },   // Galileo
        { 1.80f,  64.8f, 0 },   // GLONASS

        // GEO — equatorial, slow
        { 2.05f,   0.0f, 0 },   // GEO belt
        { 2.10f,   2.0f, 0 },   // Near-GEO
    };

    // =========================================================================
    // SATELLITE DATA
    // =========================================================================
    private static class SatelliteData {
        float   radius;
        float   speed;
        float   inclination;   // radians
        float   longitude;     // RAAN — right ascension of ascending node
        float   phase;         // initial orbital phase
        boolean active;
        int     shellIndex;    // which orbital shell
        Vector3f position;

        SatelliteData() {
            this.active   = true;
            this.position = new Vector3f();
        }
    }

    private SatelliteData[]      satellites;
    private final KesslerSimulation kesslerSimulation = new KesslerSimulation();
    private final SatelliteRenderOptions renderOptions = new SatelliteRenderOptions();
    private boolean simulationPaused;
    private float simulationSpeed = 1.0f;
    private int simulationYear = 2026;
    private float launchGrowthMultiplier = 1.0f;
    private float annualDeorbitRate = 0.05f;

    // Background debris (space junk, always present)
    private float[] debrisRadius;
    private float[] debrisSpeed;
    private float[] debrisInclination;
    private float[] debrisPhase;

    private int satVao, satVbo;
    private int debrisVao, debrisVbo;
    private int trailVao, trailVbo;
    private int collisionDebrisVao, collisionDebrisVbo;

    private int     satelliteTexture;
    private boolean textureLoaded = false;
    private Vector3f earthPosition = new Vector3f(0, 0, 0);

    private float   time           = 0.0f;
    private boolean enabled        = false;
    private int     activeSatCount = 0;
    private int     configuredSatelliteCount = 0;
    private int     debrisCount    = 0;

    // Kessler state
    private boolean kesslerEventTriggered = false;
    private int     totalCollisions       = 0;

    private float[][][] trailPositions;
    private final Random rng = new Random(123);

    // =========================================================================
    // CONSTRUCTOR
    // =========================================================================
    public SatelliteRenderer(PointShader pShader) {
        this.pointShader    = pShader;
        this.texturedShader = new TexturedQuadShader();
        this.satellites     = new SatelliteData[MAX_SATELLITES];

        generateOrbitalData();
        initTrailStorage();
        loadSatelliteTexture();
        buildVAOs();
        setupCollisionDebrisVAO();

        StateManager.getInstance().addYearChangeListener(this::onYearChanged);
        System.out.println("SatelliteRenderer initialized with LEO/MEO/GEO orbital shells");
    }

    // =========================================================================
    // ORBITAL DATA GENERATION — realistic shells
    // =========================================================================
    private void generateOrbitalData() {
        // Distribute MAX_SATELLITES across shells to roughly match the real-world
        // active-satellite population (~2024): LEO ~85%, MEO ~3%, GEO ~12%.
        // Within LEO, weight is skewed toward the 53°/97.6° planes because
        // that's where Starlink + most sun-synchronous earth-observation
        // traffic actually sits. Within MEO, the three GNSS constellations
        // (GPS/Galileo/GLONASS) get roughly equal shares, matching their
        // real constellation sizes (~30 each). Within GEO, the belt itself
        // holds the vast majority of geostationary birds.
        int[] shellCounts = {  13, 140,  51,  20,  18,  13,   // LEO shells (255 total = 85%)
                                 3,   3,   3,                  // MEO shells (9 total = 3%)
                                30,   6 };                     // GEO shells (36 total = 12%)
        // Total = 255 + 9 + 36 = 300 = MAX_SATELLITES
        // (must always sum to exactly MAX_SATELLITES, or trailing slots in
        // the satellites[] array are left null and NPE later in updateForYear)

        int satIdx = 0;
        for (int shell = 0; shell < ORBITAL_SHELLS.length && satIdx < MAX_SATELLITES; shell++) {
            float radius      = ORBITAL_SHELLS[shell][0];
            float incDeg      = ORBITAL_SHELLS[shell][1];
            float incRad      = (float) Math.toRadians(incDeg);
            int   countInShell = shellCounts[shell];

            // Speed from Kepler: v ∝ 1/sqrt(r)
            // GEO is slowest, LEO is fastest
            float speed = 0.6f / (float) Math.sqrt(radius - EARTH_RADIUS + 0.15f);

            // Distribute satellites evenly around the orbital plane
            for (int k = 0; k < countInShell && satIdx < MAX_SATELLITES; k++) {
                SatelliteData sat = new SatelliteData();
                sat.radius     = radius + rng.nextFloat() * 0.03f; // tiny variation
                sat.speed = speed * (1.0f + rng.nextFloat() * 0.05f); // relative, not absolute jitter
                float inclinationJitter = (shell >= 9) ? 0.005f : 0.05f; // GEO stays nearly flat
                sat.inclination = incRad + (float)(rng.nextGaussian() * inclinationJitter);
                // Spread RAAN across 360 degrees for the shell
                sat.longitude  = (float)(2.0 * Math.PI * k / countInShell)
                                 + rng.nextFloat() * 0.3f;
                sat.phase      = rng.nextFloat() * (float)(2.0 * Math.PI);
                sat.shellIndex = shell;
                sat.active     = false; // start inactive, enabled by year
                satellites[satIdx++] = sat;
            }
        }

        // Background debris — distributed across LEO/MEO shell radii
        debrisRadius      = new float[MAX_DEBRIS];
        debrisSpeed       = new float[MAX_DEBRIS];
        debrisInclination = new float[MAX_DEBRIS];
        debrisPhase       = new float[MAX_DEBRIS];

        for (int i = 0; i < MAX_DEBRIS; i++) {
            // Concentrate debris in LEO where most junk is
            float r = EARTH_RADIUS + 0.05f + rng.nextFloat() * 0.55f;
            debrisRadius[i]      = r;
            debrisSpeed[i]       = 0.4f + rng.nextFloat() * 0.9f;
            debrisInclination[i] = rng.nextFloat() * (float) Math.PI;
            debrisPhase[i]       = rng.nextFloat() * (float)(2.0 * Math.PI);
        }
    }

    // =========================================================================
    // POSITION COMPUTATION
    // =========================================================================

    /**
     * Compute satellite position using proper orbital mechanics.
     * Orbit is in the XZ plane, then rotated by inclination around X axis,
     * then rotated by RAAN (longitude) around Y axis.
     */
    private float earthRotationSpeedRad = (float) Math.toRadians(15.0f); // ~Earth's real sidereal rate scaled to match your sim's day length
    private Vector3f computeSatellitePosition(SatelliteData sat, float t) {
        float angle;
        if (sat.shellIndex >= 9) { // GEO shells
            angle = sat.phase + earthRotationSpeedRad * t; // locked to Earth's spin, not its own Kepler speed
        } else {
            angle = sat.phase + sat.speed * t;
        }

        // Position in orbital plane (XZ)
        float xOrb =  sat.radius * (float) Math.cos(angle);
        float zOrb =  sat.radius * (float) Math.sin(angle);

        // Rotate by inclination around X axis
        float cosI = (float) Math.cos(sat.inclination);
        float sinI = (float) Math.sin(sat.inclination);
        float y    = -zOrb * sinI;
        float z    =  zOrb * cosI;
        float x    =  xOrb;

        // Rotate by RAAN (longitude of ascending node) around Y axis
        float cosL = (float) Math.cos(sat.longitude);
        float sinL = (float) Math.sin(sat.longitude);
        float xf   =  x * cosL + z * sinL;
        float zf   = -x * sinL + z * cosL;

        return new Vector3f(xf, y, zf);
    }

    private Vector3f computeDebrisPosition(int i, float t) {
        float angle  = debrisPhase[i] + debrisSpeed[i] * t;
        float radius = debrisRadius[i] * (0.92f + 0.08f * (float) Math.sin(angle * 1.7f));

        float cosI = (float) Math.cos(debrisInclination[i]);
        float sinI = (float) Math.sin(debrisInclination[i]);

        float x = radius * (float) Math.cos(angle);
        float y = radius * (float) Math.sin(angle) * sinI;
        float z = radius * (float) Math.sin(angle) * cosI;

        return new Vector3f(x, y, z);
    }

    // =========================================================================
    // YEAR UPDATE
    // =========================================================================
    private void onYearChanged(int newYear) {
        updateForYear(newYear);
    }

    public void updateForYear(int year) {
        updateForYear(year, true);
    }

    private void updateForYear(int year, boolean allowAutomaticEvent) {
        simulationYear = Math.max(1957, Math.min(2100, year));
        kesslerSimulation.setScenarioParameters(simulationYear, launchGrowthMultiplier, annualDeorbitRate);
        if (year < 1957) {
            activeSatCount = 0;
            configuredSatelliteCount = 0;
            debrisCount    = 0;
            resetKessler();
            for (SatelliteData sat : satellites) sat.active = false;
            return;
        }

        // Reset Kessler if user scrubs back before 2040
        if (year < 2040 && kesslerEventTriggered) {
            resetKessler();
            System.out.println("Kessler state reset — year moved before 2040");
        }

        // Satellite count grows quadratically from 1957 to 2024
        float progress      = Math.min(1.0f, (year - 1957) / (2024f - 1957f));
        int   newSatCount   = Math.min(MAX_SATELLITES, (int)(progress * progress * MAX_SATELLITES));
        int   newDebrisCount = Math.min(MAX_DEBRIS, (int)(progress * 0.6f * MAX_DEBRIS));
        if (year > 2026) {
            double years = year - 2026.0;
            double netRate = (launchGrowthMultiplier - 1.0) * 0.012
                - (annualDeorbitRate - 0.05) * 0.08;
            double populationScale = Math.exp(Math.max(-2.0, Math.min(2.0, netRate * years)));
            newSatCount = (int) Math.round(Math.min(MAX_SATELLITES, newSatCount * populationScale));
            newDebrisCount = (int) Math.round(Math.min(MAX_DEBRIS, newDebrisCount * populationScale));
        }
        configuredSatelliteCount = newSatCount;

        if (!kesslerEventTriggered) {
            activeSatCount = newSatCount;
            for (int i = 0; i < MAX_SATELLITES; i++) {
                satellites[i].active = activeForPopulationSlot(i, activeSatCount);
            }
        }
        debrisCount = newDebrisCount;

        // Probabilistic Kessler trigger between 2040-2050
        if (allowAutomaticEvent && year >= 2040 && !kesslerEventTriggered && totalCollisions == 0) {
            float prob = (year - 2040) * 0.15f;
            if (rng.nextFloat() < prob) {
                triggerKesslerEvent();
            }
        }
        if (!kesslerEventTriggered) rebuildKesslerBaseline();
    }

    private static boolean activeForPopulationSlot(int index, int requestedCount) {
        if (requestedCount <= 0) return false;
        return ((long) (index + 1) * requestedCount) / MAX_SATELLITES
            > ((long) index * requestedCount) / MAX_SATELLITES;
    }

    /** Applies the panel's year and scenario levers while preserving an active cascade. */
    public void setScenarioParameters(int year, float growthMultiplier, float deorbitRate) {
        int safeYear = Math.max(1957, Math.min(2100, year));
        float safeGrowth = Float.isFinite(growthMultiplier)
            ? Math.max(0.5f, Math.min(2.5f, growthMultiplier)) : 1.0f;
        float safeDeorbit = Float.isFinite(deorbitRate)
            ? Math.max(0.0f, Math.min(0.20f, deorbitRate)) : 0.05f;
        boolean changed = safeYear != simulationYear || safeGrowth != launchGrowthMultiplier
            || safeDeorbit != annualDeorbitRate;
        simulationYear = safeYear;
        launchGrowthMultiplier = safeGrowth;
        annualDeorbitRate = safeDeorbit;
        kesslerSimulation.setScenarioParameters(simulationYear, launchGrowthMultiplier, annualDeorbitRate);
        if ((changed || kesslerSimulation.bodyCount() == 0) && !kesslerEventTriggered)
            updateForYear(simulationYear, false);
    }

    private void resetKessler() {
        kesslerEventTriggered = false;
        totalCollisions       = 0;
        simulationPaused = false;
        time = 0.0f;
        // Re-activate satellites
        activeSatCount = configuredSatelliteCount;
        for (int i = 0; i < MAX_SATELLITES; i++) {
            satellites[i].active = activeForPopulationSlot(i, configuredSatelliteCount);
        }
        rebuildKesslerBaseline();
    }

    // =========================================================================
    // KESSLER SYNDROME
    // =========================================================================
    public void triggerKesslerEvent() {
        if (!kesslerEventTriggered) {
            kesslerEventTriggered = true;
            rebuildKesslerBaseline();
            kesslerSimulation.start();
            if (activeSatCount >= 2) {
                kesslerSimulation.triggerCollision(new Vector3f(0.0f, 0.0f, 1.0f));
                syncKesslerBodies();
            }
            System.out.println("KESSLER SYNDROME ACTIVATED — chain reaction started!");
        }
    }

    public boolean isKesslerActive() { return kesslerEventTriggered; }

    public boolean triggerCollisionInFront(Vector3f cameraPosition) {
        if (cameraPosition == null) return false;
        boolean startingEvent = !kesslerEventTriggered;
        if (startingEvent) rebuildKesslerBaseline();
        Vector3f cameraDirection = new Vector3f(cameraPosition).sub(earthPosition);
        if (cameraDirection.lengthSquared() < 1.0e-6f) cameraDirection.set(0, 0, 1);
        boolean triggered = kesslerSimulation.triggerCollision(cameraDirection);
        if (triggered) {
            kesslerEventTriggered = true;
            syncKesslerBodies();
        } else if (startingEvent) {
            // Leave the renderer in its stable state if a historical year has fewer
            // than two active satellites available for a collision.
            rebuildKesslerBaseline();
        }
        return triggered;
    }

    public KesslerSimulation.ImpactSnapshot getLastImpactSnapshot() {
        return kesslerSimulation.getLastImpactSnapshot();
    }

    /** Returns the latest impact transformed into the same display/world space as the orbit pass. */
    public Vector3f getLastImpactWorldPosition() {
        KesslerSimulation.ImpactSnapshot impact = getLastImpactSnapshot();
        return impact == null ? null : toDisplayPosition(impact.position).add(earthPosition);
    }

    public void setPhase(KesslerSimulation.Phase phase) {
        if (phase == KesslerSimulation.Phase.STABLE) {
            resetKessler();
            return;
        }
        if (!kesslerEventTriggered) {
            kesslerEventTriggered = true;
            rebuildKesslerBaseline();
        }
        kesslerSimulation.forcePhase(phase,
            new Vector3f(0.0f, 0.0f, KesslerSimulation.MANUAL_IMPACT_RADIUS));
        syncKesslerBodies();
    }

    public void resetOrbit() { resetKessler(); }

    private void rebuildKesslerBaseline() {
        List<KesslerSimulation.Seed> seeds = new ArrayList<>(MAX_SATELLITES + MAX_DEBRIS);
        for (int i = 0; i < MAX_SATELLITES; i++) {
            SatelliteData sat = satellites[i];
            Vector3f[] state = computePhysicalState(sat, time / 806.0f);
            seeds.add(new KesslerSimulation.Seed(i, KesslerSimulation.Kind.SATELLITE,
                state[0], state[1], sat.active));
        }
        for (int i = 0; i < Math.min(debrisCount, MAX_DEBRIS); i++) {
            Vector3f position = computePhysicalDebrisPosition(i, time / 806.0f);
            Vector3f tangent = new Vector3f(-position.z, 0.0f, position.x).normalize()
                .mul((float) Math.sqrt(1.0 / Math.max(1.01f, position.length())));
            seeds.add(new KesslerSimulation.Seed(10000 + i,
                KesslerSimulation.Kind.TRACKED_DEBRIS, position, tangent, true));
        }
        kesslerSimulation.reset(seeds);
        totalCollisions = 0;
    }

    private Vector3f[] computePhysicalState(SatelliteData sat, float normalizedTime) {
        float radius = PHYSICAL_ORBIT_RADII[sat.shellIndex] + (sat.radius - ORBITAL_SHELLS[sat.shellIndex][0]) * 0.15f;
        float omega = (float) Math.sqrt(1.0 / (radius * radius * radius));
        float angle = sat.phase + omega * normalizedTime;
        float x = radius * (float) Math.cos(angle);
        float z = radius * (float) Math.sin(angle);
        float vx = -radius * omega * (float) Math.sin(angle);
        float vz = radius * omega * (float) Math.cos(angle);
        float cosI = (float) Math.cos(sat.inclination), sinI = (float) Math.sin(sat.inclination);
        float yI = -z * sinI, zI = z * cosI;
        float vyI = -vz * sinI, vzI = vz * cosI;
        float cosN = (float) Math.cos(sat.longitude), sinN = (float) Math.sin(sat.longitude);
        Vector3f position = new Vector3f(x * cosN + zI * sinN, yI, -x * sinN + zI * cosN);
        Vector3f velocity = new Vector3f(vx * cosN + vzI * sinN, vyI, -vx * sinN + vzI * cosN);
        return new Vector3f[] { position, velocity };
    }

    private Vector3f computePhysicalDebrisPosition(int index, float normalizedTime) {
        float radialFraction = (debrisRadius[index] - EARTH_RADIUS) / 0.6f;
        float radius = 1.035f + Math.max(0.0f, Math.min(1.0f, radialFraction)) * 0.16f;
        float angle = debrisPhase[index] + (float) Math.sqrt(1.0 / (radius * radius * radius)) * normalizedTime;
        float x = radius * (float) Math.cos(angle);
        float z = radius * (float) Math.sin(angle);
        float cosI = (float) Math.cos(debrisInclination[index]), sinI = (float) Math.sin(debrisInclination[index]);
        return new Vector3f(x, -z * sinI, z * cosI);
    }

    private void syncKesslerBodies() {
        totalCollisions = kesslerSimulation.totalCollisions();
        Vector3f physicalPosition = new Vector3f();
        for (int i = 0; i < MAX_SATELLITES; i++) {
            boolean exists = kesslerSimulation.copySatellitePosition(i, physicalPosition);
            if (exists) {
                satellites[i].active = kesslerSimulation.isSatelliteActive(i);
                toDisplayPosition(physicalPosition, satellites[i].position);
            }
        }
        activeSatCount = kesslerSimulation.activeSatelliteCount();
    }

    private Vector3f satelliteDisplayPosition(int index) {
        if (kesslerEventTriggered) {
            KesslerSimulation.BodySnapshot body = kesslerSimulation.getSatellite(index);
            if (body != null && body.active) return toDisplayPosition(body.position);
        }
        return computeSatellitePosition(satellites[index], time);
    }

    private Vector3f toDisplayPosition(Vector3f physicalPosition) {
        return toDisplayPosition(physicalPosition, new Vector3f());
    }

    private Vector3f toDisplayPosition(Vector3f physicalPosition, Vector3f destination) {
        float radius = physicalPosition.length();
        if (!Float.isFinite(radius) || radius < 1.0e-6f) return destination.set(0, 0, EARTH_RADIUS + 0.08f);
        float visibleRadius = EARTH_RADIUS + 0.42f * (float) Math.sqrt(Math.max(0.0f, radius - 1.0f));
        return destination.set(physicalPosition).mul(visibleRadius / radius);
    }

    private int getActiveSatelliteCountInternal() {
        int c = 0;
        for (SatelliteData sat : satellites) if (sat.active) c++;
        return c;
    }

    private int getVisibleSatelliteCount() {
        int count = 0;
        for (SatelliteData sat : satellites)
            if (sat.active && renderOptions.showShell(sat.shellIndex)) count++;
        return count;
    }

    // =========================================================================
    // UPDATE LOOP
    // =========================================================================
    public void update(float dt) {
        if (!enabled) return;
        float safeDt = Float.isFinite(dt) ? Math.max(0.0f, Math.min(0.05f, dt)) : 0.0f;
        if (!simulationPaused) time += safeDt * simulationSpeed;
        if (kesslerEventTriggered) {
            kesslerSimulation.update(safeDt, simulationSpeed, !simulationPaused);
            syncKesslerBodies();
        }

        // Update trails for first MAX_TRAILS active satellites
        int trailSatCount = 0;
        for (int i = 0; i < MAX_SATELLITES && trailSatCount < MAX_TRAILS; i++) {
            if (!satellites[i].active) continue;
            Vector3f pos = satelliteDisplayPosition(i);
            for (int t = TRAIL_POINTS - 1; t > 0; t--) {
                trailPositions[i][t][0] = trailPositions[i][t-1][0];
                trailPositions[i][t][1] = trailPositions[i][t-1][1];
                trailPositions[i][t][2] = trailPositions[i][t-1][2];
            }
            trailPositions[i][0][0] = pos.x;
            trailPositions[i][0][1] = pos.y;
            trailPositions[i][0][2] = pos.z;
            trailSatCount++;
        }
    }

    // =========================================================================
    // RENDER
    // =========================================================================
    public void render(Matrix4f viewMatrix, Matrix4f projectionMatrix) {
        if (!enabled) return;
        boolean depthWasEnabled = glIsEnabled(GL_DEPTH_TEST);
        boolean blendWasEnabled = glIsEnabled(GL_BLEND);
        boolean pointSizeWasEnabled = glIsEnabled(GL_PROGRAM_POINT_SIZE);
        boolean depthMaskWasEnabled = glGetBoolean(GL_DEPTH_WRITEMASK);
        int vaoBefore = glGetInteger(GL_VERTEX_ARRAY_BINDING);
        int arrayBufferBefore = glGetInteger(GL_ARRAY_BUFFER_BINDING);
        int programBefore = glGetInteger(GL_CURRENT_PROGRAM);
        int activeTextureBefore = glGetInteger(GL_ACTIVE_TEXTURE);
        glActiveTexture(GL_TEXTURE0);
        int texture0Before = glGetInteger(GL_TEXTURE_BINDING_2D);
        glActiveTexture(activeTextureBefore);
        int blendSource = glGetInteger(GL_BLEND_SRC_RGB);
        int blendDestination = glGetInteger(GL_BLEND_DST_RGB);
        int blendSourceAlpha = glGetInteger(GL_BLEND_SRC_ALPHA);
        int blendDestinationAlpha = glGetInteger(GL_BLEND_DST_ALPHA);
        try {
            glEnable(GL_DEPTH_TEST);
            // The shared PointShader writes gl_PointSize. If this OpenGL state is
            // disabled, drivers silently render all breakup fragments as 1 px dots.
            glEnable(GL_PROGRAM_POINT_SIZE);
            glDepthMask(true);
            renderShellRings(viewMatrix, projectionMatrix);
            if (renderOptions.showTrails()) renderTrails(viewMatrix, projectionMatrix);
            if (renderOptions.showSatellites()) renderActiveSatellites(viewMatrix, projectionMatrix);
            if (renderOptions.showDebris()) {
                if (kesslerEventTriggered) renderSimulationDebris(viewMatrix, projectionMatrix);
                else renderDebris(viewMatrix, projectionMatrix);
            }
            if (renderOptions.showImpactFlashes()) renderImpacts(viewMatrix, projectionMatrix);
        } finally {
            // PointShader is shared with climate overlays. Restore its point-sprite mode and
            // world-space model after the satellite line passes so later renderers do not inherit it.
            pointShader.use();
            pointShader.setPointSpriteMode(true);
            pointShader.setModel(new Matrix4f());
            glDepthMask(depthMaskWasEnabled);
            glBlendFuncSeparate(blendSource, blendDestination, blendSourceAlpha, blendDestinationAlpha);
            if (depthWasEnabled) glEnable(GL_DEPTH_TEST); else glDisable(GL_DEPTH_TEST);
            if (blendWasEnabled) glEnable(GL_BLEND); else glDisable(GL_BLEND);
            if (pointSizeWasEnabled) glEnable(GL_PROGRAM_POINT_SIZE); else glDisable(GL_PROGRAM_POINT_SIZE);
            glActiveTexture(GL_TEXTURE0);
            glBindTexture(GL_TEXTURE_2D, texture0Before);
            glActiveTexture(activeTextureBefore);
            glBindVertexArray(vaoBefore);
            glBindBuffer(GL_ARRAY_BUFFER, arrayBufferBefore);
            glUseProgram(programBefore);
        }
    }

    private void renderActiveSatellites(Matrix4f viewMatrix, Matrix4f projectionMatrix) {
        int count = getVisibleSatelliteCount();
        if (count == 0) return; // ✅ no satellites = nothing rendered here

        Vector3f camRight = new Vector3f(viewMatrix.m00(), viewMatrix.m10(), viewMatrix.m20()).normalize();
        Vector3f camUp    = new Vector3f(viewMatrix.m01(), viewMatrix.m11(), viewMatrix.m21()).normalize();

        if (textureLoaded) {
            FloatBuffer buf = memAllocFloat(count * 6 * 5);
            for (int i = 0; i < MAX_SATELLITES; i++) {
                if (!satellites[i].active || !renderOptions.showShell(satellites[i].shellIndex)) continue;
                Vector3f center = satelliteDisplayPosition(i);
                center.add(earthPosition);

                Vector3f v0 = new Vector3f(center).add(new Vector3f(camRight).mul(-SATELLITE_SIZE)).add(new Vector3f(camUp).mul(-SATELLITE_SIZE));
                Vector3f v1 = new Vector3f(center).add(new Vector3f(camRight).mul( SATELLITE_SIZE)).add(new Vector3f(camUp).mul(-SATELLITE_SIZE));
                Vector3f v2 = new Vector3f(center).add(new Vector3f(camRight).mul( SATELLITE_SIZE)).add(new Vector3f(camUp).mul( SATELLITE_SIZE));
                Vector3f v3 = new Vector3f(center).add(new Vector3f(camRight).mul(-SATELLITE_SIZE)).add(new Vector3f(camUp).mul( SATELLITE_SIZE));

                buf.put(v0.x).put(v0.y).put(v0.z).put(0f).put(0f);
                buf.put(v1.x).put(v1.y).put(v1.z).put(1f).put(0f);
                buf.put(v2.x).put(v2.y).put(v2.z).put(1f).put(1f);
                buf.put(v0.x).put(v0.y).put(v0.z).put(0f).put(0f);
                buf.put(v2.x).put(v2.y).put(v2.z).put(1f).put(1f);
                buf.put(v3.x).put(v3.y).put(v3.z).put(0f).put(1f);
            }
            buf.flip();

            glEnable(GL_DEPTH_TEST);
            glEnable(GL_BLEND);
            glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);

            Matrix4f vp = new Matrix4f(projectionMatrix).mul(viewMatrix);
            texturedShader.use();
            texturedShader.setViewProjection(vp);
            texturedShader.setTextureSampler(0);
            texturedShader.setAlpha(1.0f);

            glActiveTexture(GL_TEXTURE0);
            glBindTexture(GL_TEXTURE_2D, satelliteTexture);

            glBindVertexArray(satVao);
            glBindBuffer(GL_ARRAY_BUFFER, satVbo);
            glBufferSubData(GL_ARRAY_BUFFER, 0, buf);
            memFree(buf);
            glDrawArrays(GL_TRIANGLES, 0, count * 6);

            texturedShader.unbind();
            glBindVertexArray(0);
            glBindTexture(GL_TEXTURE_2D, 0);
            glDisable(GL_BLEND);
        } else {
            renderActiveSatellitesAsDots(viewMatrix, projectionMatrix, count);
        }
    }

    private void renderActiveSatellitesAsDots(Matrix4f view, Matrix4f proj, int count) {
        FloatBuffer buf = memAllocFloat(count * 7);
        for (int i = 0; i < MAX_SATELLITES; i++) {
            if (!satellites[i].active || !renderOptions.showShell(satellites[i].shellIndex)) continue;
            Vector3f pos = satelliteDisplayPosition(i);
            pos.add(earthPosition);
            float flicker = 0.7f + 0.3f * (float) Math.sin(time * 8f + i);
            buf.put(pos.x).put(pos.y).put(pos.z)
               .put(0.5f * flicker).put(0.9f * flicker).put(1f * flicker).put(0.85f);
        }
        buf.flip();

        glEnable(GL_DEPTH_TEST);
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE);

        pointShader.use();
        pointShader.setModel(new Matrix4f());
        pointShader.setView(view);
        pointShader.setProjection(proj);
        pointShader.setPointSpriteMode(true);
        
        pointShader.setPointSize(90.0f);
        pointShader.setGlowFactor(0.72f);

        glBindVertexArray(debrisVao);
        glBindBuffer(GL_ARRAY_BUFFER, debrisVbo);
        glBufferSubData(GL_ARRAY_BUFFER, 0, buf);
        memFree(buf);
        glDrawArrays(GL_POINTS, 0, count);
        glBindVertexArray(0);

        pointShader.unbind();
        glDisable(GL_BLEND);
        glEnable(GL_DEPTH_TEST);
    }

    private void renderDebris(Matrix4f view, Matrix4f proj) {
        // Background debris — always rendered when enabled, grows after Kessler
        int count = Math.min(debrisCount, MAX_DEBRIS);
        // After Kessler, show ALL background debris
        if (kesslerEventTriggered) count = MAX_DEBRIS;
        if (count <= 0) return;

        FloatBuffer buf = memAllocFloat(count * 7);
        for (int i = 0; i < count; i++) {
            Vector3f pos = computeDebrisPosition(i, time);
            pos.add(earthPosition);
            // Orange-grey junk color
            buf.put(pos.x).put(pos.y).put(pos.z)
               .put(0.8f).put(0.5f).put(0.2f).put(0.55f);
        }
        buf.flip();

        glEnable(GL_DEPTH_TEST);
        glEnable(GL_BLEND);
        glDepthMask(false);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);

        pointShader.use();
        pointShader.setModel(new Matrix4f());
        pointShader.setView(view);
        pointShader.setProjection(proj);
        pointShader.setPointSpriteMode(true);
        
        pointShader.setPointSize(70.0f);
        pointShader.setGlowFactor(0.48f);

        glBindVertexArray(debrisVao);
        glBindBuffer(GL_ARRAY_BUFFER, debrisVbo);
        glBufferSubData(GL_ARRAY_BUFFER, 0, buf);
        memFree(buf);
        glDrawArrays(GL_POINTS, 0, count);
        glBindVertexArray(0);

        pointShader.unbind();
        glDisable(GL_BLEND);
        glDepthMask(true);
    }

    private void renderSimulationDebris(Matrix4f view, Matrix4f proj) {
        int trackedCount = 0;
        int fragmentCount = 0;
        int bodyCount = kesslerSimulation.bodyCount();
        for (int i = 0; i < bodyCount; i++) {
            if (!kesslerSimulation.isBodyActive(i)) continue;
            KesslerSimulation.Kind kind = kesslerSimulation.bodyKind(i);
            if (kind == KesslerSimulation.Kind.TRACKED_DEBRIS) trackedCount++;
            else if (kind == KesslerSimulation.Kind.FRAGMENT) fragmentCount++;
        }
        int count = trackedCount + fragmentCount;
        if (count == 0) return;
        FloatBuffer buf = memAllocFloat(count * 7);
        Vector3f physicalPosition = new Vector3f();
        Vector3f displayPosition = new Vector3f();
        for (KesslerSimulation.Kind passKind : List.of(
                KesslerSimulation.Kind.TRACKED_DEBRIS, KesslerSimulation.Kind.FRAGMENT)) {
            for (int i = 0; i < bodyCount; i++) {
                if (!kesslerSimulation.isBodyActive(i) || kesslerSimulation.bodyKind(i) != passKind) continue;
                kesslerSimulation.copyBodyPosition(i, physicalPosition);
                Vector3f pos = toDisplayPosition(physicalPosition, displayPosition).add(earthPosition);
                if (passKind == KesslerSimulation.Kind.TRACKED_DEBRIS) {
                    buf.put(pos.x).put(pos.y).put(pos.z).put(1.0f).put(0.72f).put(0.25f).put(0.85f);
                } else {
                    int palette = i % 3;
                    float green = palette == 0 ? 0.92f : palette == 1 ? 0.46f : 0.20f;
                    float blue = palette == 0 ? 0.42f : 0.05f;
                    buf.put(pos.x).put(pos.y).put(pos.z).put(1.0f).put(green).put(blue).put(1.0f);
                }
            }
        }
        buf.flip();
        glEnable(GL_DEPTH_TEST);
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE);
        glDepthMask(false);
        pointShader.use();
        pointShader.setModel(new Matrix4f());
        pointShader.setView(view);
        pointShader.setProjection(proj);
        pointShader.setPointSpriteMode(true);
        glBindVertexArray(collisionDebrisVao);
        glBindBuffer(GL_ARRAY_BUFFER, collisionDebrisVbo);
        glBufferSubData(GL_ARRAY_BUFFER, 0, buf);
        memFree(buf);
        if (trackedCount > 0) {
            pointShader.setPointSize(70.0f);
            pointShader.setGlowFactor(0.50f);
            glDrawArrays(GL_POINTS, 0, trackedCount);
        }
        if (fragmentCount > 0) {
            pointShader.setPointSize(180.0f);
            pointShader.setGlowFactor(0.58f);
            glDrawArrays(GL_POINTS, trackedCount, fragmentCount);
        }
        pointShader.unbind();
        glBindVertexArray(0);
        glDepthMask(true);
        glDisable(GL_BLEND);
    }

    private void renderShellRings(Matrix4f view, Matrix4f proj) {
        if (!renderOptions.showShellRings()) return;
        FloatBuffer buf = memAllocFloat(ORBITAL_SHELLS.length * RING_POINTS * 7);
        int visibleRings = 0;
        for (int shell = 0; shell < ORBITAL_SHELLS.length; shell++) {
            if (!renderOptions.showShell(shell)) continue;
            float radius = displayRadius(PHYSICAL_ORBIT_RADII[shell]);
            float inclination = (float) Math.toRadians(ORBITAL_SHELLS[shell][1]);
            float cosI = (float) Math.cos(inclination), sinI = (float) Math.sin(inclination);
            float red = shell < 6 ? 0.22f : shell < 9 ? 0.95f : 0.45f;
            float green = shell < 6 ? 0.70f : shell < 9 ? 0.70f : 0.82f;
            float blue = shell < 6 ? 1.0f : shell < 9 ? 0.25f : 1.0f;
            for (int point = 0; point < RING_POINTS; point++) {
                float angle = (float) (point * Math.PI * 2.0 / RING_POINTS);
                float x = radius * (float) Math.cos(angle);
                float z = radius * (float) Math.sin(angle);
                float y = -z * sinI;
                z *= cosI;
                buf.put(x + earthPosition.x).put(y + earthPosition.y).put(z + earthPosition.z)
                    .put(red).put(green).put(blue).put(0.20f);
            }
            visibleRings++;
        }
        buf.flip();
        if (visibleRings == 0) { memFree(buf); return; }
        glEnable(GL_DEPTH_TEST);
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
        glDepthMask(false);
        pointShader.use();
        pointShader.setModel(new Matrix4f());
        pointShader.setView(view);
        pointShader.setProjection(proj);
        pointShader.setPointSpriteMode(false);
        pointShader.setPointSize(1.0f);
        pointShader.setGlowFactor(0.0f);
        glBindVertexArray(collisionDebrisVao);
        glBindBuffer(GL_ARRAY_BUFFER, collisionDebrisVbo);
        glBufferSubData(GL_ARRAY_BUFFER, 0, buf);
        memFree(buf);
        for (int ring = 0; ring < visibleRings; ring++)
            glDrawArrays(GL_LINE_LOOP, ring * RING_POINTS, RING_POINTS);
        pointShader.unbind();
        glBindVertexArray(0);
        glDepthMask(true);
        glDisable(GL_BLEND);
        pointShader.use();
        pointShader.setPointSpriteMode(true);
        pointShader.unbind();
    }

    private void renderImpacts(Matrix4f view, Matrix4f proj) {
        List<KesslerSimulation.ImpactSnapshot> impacts = kesslerSimulation.getImpactSnapshots();
        if (impacts.isEmpty()) return;
        int firstImpact = Math.max(0, impacts.size() - 64);
        int ringCount = impacts.size() - firstImpact;
        FloatBuffer ringBuffer = memAllocFloat(ringCount * RING_POINTS * 7);
        FloatBuffer coreBuffer = memAllocFloat(ringCount * 7);
        Matrix4f inverseView = new Matrix4f(view).invert();
        Vector3f cameraRight = new Vector3f(1.0f, 0.0f, 0.0f);
        Vector3f cameraUp = new Vector3f(0.0f, 1.0f, 0.0f);
        inverseView.transformDirection(cameraRight).normalize();
        inverseView.transformDirection(cameraUp).normalize();
        for (int i = firstImpact; i < impacts.size(); i++) {
            KesslerSimulation.ImpactSnapshot impact = impacts.get(i);
            Vector3f center = toDisplayPosition(impact.position).add(earthPosition);
            float age = Math.max(0.0f, Math.min(1.0f,
                impact.age / KesslerSimulation.IMPACT_FLASH_DURATION_SECONDS));
            float radius = 0.06f + age * 0.54f;
            float alpha = 1.0f - age;
            coreBuffer.put(center.x).put(center.y).put(center.z)
                .put(1.0f).put(0.96f - age * 0.58f).put(0.70f - age * 0.56f).put(alpha);
            for (int point = 0; point < RING_POINTS; point++) {
                float angle = (float) (point * Math.PI * 2.0 / RING_POINTS);
                Vector3f ringPoint = new Vector3f(center)
                    .fma(radius * (float) Math.cos(angle), cameraRight)
                    .fma(radius * (float) Math.sin(angle), cameraUp);
                ringBuffer.put(ringPoint.x).put(ringPoint.y).put(ringPoint.z)
                    .put(1.0f).put(0.78f - age * 0.55f).put(0.34f - age * 0.27f).put(alpha * 0.95f);
            }
        }
        ringBuffer.flip();
        coreBuffer.flip();

        boolean depthWasEnabled = glIsEnabled(GL_DEPTH_TEST);
        boolean blendWasEnabled = glIsEnabled(GL_BLEND);
        boolean cullWasEnabled = glIsEnabled(GL_CULL_FACE);
        boolean pointSizeWasEnabled = glIsEnabled(GL_PROGRAM_POINT_SIZE);
        boolean depthMaskWasEnabled = glGetBoolean(GL_DEPTH_WRITEMASK);
        int blendSource = glGetInteger(GL_BLEND_SRC_RGB);
        int blendDestination = glGetInteger(GL_BLEND_DST_RGB);
        int blendSourceAlpha = glGetInteger(GL_BLEND_SRC_ALPHA);
        int blendDestinationAlpha = glGetInteger(GL_BLEND_DST_ALPHA);
        float lineWidthWas = glGetFloat(GL_LINE_WIDTH);
        try {
            glEnable(GL_DEPTH_TEST);
            glEnable(GL_BLEND);
            glBlendFunc(GL_SRC_ALPHA, GL_ONE);
            glDepthMask(false);
            glDisable(GL_CULL_FACE);
            glEnable(GL_PROGRAM_POINT_SIZE);

            try (MemoryStack stack = MemoryStack.stackPush()) {
                FloatBuffer lineWidthRange = stack.mallocFloat(2);
                glGetFloatv(GL_LINE_WIDTH_RANGE, lineWidthRange);
                glLineWidth(Math.max(lineWidthRange.get(0), Math.min(2.5f, lineWidthRange.get(1))));
            }

            pointShader.use();
            pointShader.setModel(new Matrix4f());
            pointShader.setView(view);
            pointShader.setProjection(proj);
            glBindVertexArray(collisionDebrisVao);
            glBindBuffer(GL_ARRAY_BUFFER, collisionDebrisVbo);

            // Line primitives have no defined gl_PointCoord; use the shader's line path.
            pointShader.setPointSpriteMode(false);
            glBufferSubData(GL_ARRAY_BUFFER, 0, ringBuffer);
            glDrawArrays(GL_LINE_LOOP, 0, RING_POINTS);
            for (int ring = 1; ring < ringCount; ring++)
                glDrawArrays(GL_LINE_LOOP, ring * RING_POINTS, RING_POINTS);

            pointShader.setPointSpriteMode(true);
            pointShader.setGlowFactor(0.96f);
            glBufferSubData(GL_ARRAY_BUFFER, 0, coreBuffer);
            pointShader.setPointSize(1300.0f); // high contrast even from the default orbit distance
            glDrawArrays(GL_POINTS, 0, ringCount);
            pointShader.setPointSize(60.0f); // crisp white-yellow center inside the warm corona
            pointShader.setGlowFactor(0.08f);
            glDrawArrays(GL_POINTS, 0, ringCount);
        } finally {
            memFree(ringBuffer);
            memFree(coreBuffer);
            pointShader.use();
            pointShader.setPointSpriteMode(true);
            pointShader.unbind();
            glLineWidth(lineWidthWas);
            glDepthMask(depthMaskWasEnabled);
            glBlendFuncSeparate(blendSource, blendDestination, blendSourceAlpha, blendDestinationAlpha);
            if (depthWasEnabled) glEnable(GL_DEPTH_TEST); else glDisable(GL_DEPTH_TEST);
            if (blendWasEnabled) glEnable(GL_BLEND); else glDisable(GL_BLEND);
            if (cullWasEnabled) glEnable(GL_CULL_FACE); else glDisable(GL_CULL_FACE);
            if (pointSizeWasEnabled) glEnable(GL_PROGRAM_POINT_SIZE); else glDisable(GL_PROGRAM_POINT_SIZE);
            glBindVertexArray(0);
        }
    }

    private float displayRadius(float physicalRadius) {
        return EARTH_RADIUS + 0.42f * (float) Math.sqrt(Math.max(0.0f, physicalRadius - 1.0f));
    }

    private void renderTrails(Matrix4f view, Matrix4f proj) {
        if (activeSatCount < 1) return;
        int trailCount  = Math.min(MAX_TRAILS, activeSatCount);
        int totalPoints = trailCount * TRAIL_POINTS;
        if (totalPoints <= 0) return;

        FloatBuffer buf = memAllocFloat(totalPoints * 7);
        int trailIdx = 0;
        for (int i = 0; i < MAX_SATELLITES && trailIdx < trailCount; i++) {
            if (!satellites[i].active || !renderOptions.showShell(satellites[i].shellIndex)) continue;
            for (int p = 0; p < TRAIL_POINTS; p++) {
                Vector3f pos = new Vector3f(
                    trailPositions[i][p][0],
                    trailPositions[i][p][1],
                    trailPositions[i][p][2]
                ).add(earthPosition);
                float alpha = (float)(TRAIL_POINTS - p) / TRAIL_POINTS * 0.35f;
                buf.put(pos.x).put(pos.y).put(pos.z)
                   .put(0.4f).put(0.75f).put(1f).put(alpha);
            }
            trailIdx++;
        }
        buf.flip();

        glEnable(GL_DEPTH_TEST);
        glEnable(GL_BLEND);
        glDepthMask(false);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);

        pointShader.use();
        pointShader.setModel(new Matrix4f());
        pointShader.setView(view);
        pointShader.setProjection(proj);
        pointShader.setPointSpriteMode(false);
        pointShader.setPointSize(2f);
        pointShader.setGlowFactor(0f);

        glBindVertexArray(trailVao);
        glBindBuffer(GL_ARRAY_BUFFER, trailVbo);
        glBufferSubData(GL_ARRAY_BUFFER, 0, buf);
        memFree(buf);
        for (int trail = 0; trail < trailCount; trail++)
            glDrawArrays(GL_LINE_STRIP, trail * TRAIL_POINTS, TRAIL_POINTS);
        glBindVertexArray(0);

        pointShader.unbind();
        glDisable(GL_BLEND);
        glDepthMask(true);
        pointShader.use();
        pointShader.setPointSpriteMode(true);
        pointShader.unbind();
    }

    // =========================================================================
    // INIT HELPERS
    // =========================================================================
    private void initTrailStorage() {
        trailPositions = new float[MAX_SATELLITES][TRAIL_POINTS][3];
    }

    private void setupCollisionDebrisVAO() {
        collisionDebrisVao = glGenVertexArrays();
        glBindVertexArray(collisionDebrisVao);
        collisionDebrisVbo = glGenBuffers();
        glBindBuffer(GL_ARRAY_BUFFER, collisionDebrisVbo);
        glBufferData(GL_ARRAY_BUFFER,
            (long) (MAX_DEBRIS + KesslerSimulation.MAX_FRAGMENTS) * 7 * Float.BYTES,
            GL_DYNAMIC_DRAW);
        glVertexAttribPointer(0, 3, GL_FLOAT, false, 7 * Float.BYTES, 0);
        glEnableVertexAttribArray(0);
        glVertexAttribPointer(1, 4, GL_FLOAT, false, 7 * Float.BYTES, 3 * Float.BYTES);
        glEnableVertexAttribArray(1);
        glBindVertexArray(0);
    }

    private void loadSatelliteTexture() {
        String path = "src/main/resources/textures/satellite.png";
        IntBuffer w = memAllocInt(1), h = memAllocInt(1), ch = memAllocInt(1);
        stbi_set_flip_vertically_on_load(true);
        java.nio.ByteBuffer img = stbi_load(path, w, h, ch, 4);
        if (img != null) {
            satelliteTexture = glGenTextures();
            glBindTexture(GL_TEXTURE_2D, satelliteTexture);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
            glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, w.get(0), h.get(0), 0, GL_RGBA, GL_UNSIGNED_BYTE, img);
            glGenerateMipmap(GL_TEXTURE_2D);
            stbi_image_free(img);
            textureLoaded = true;
        } else {
            System.err.println("WARNING: satellite.png not found, using dots");
        }
        memFree(w); memFree(h); memFree(ch);
        glBindTexture(GL_TEXTURE_2D, 0);
    }

    private void buildVAOs() {
        satVao = glGenVertexArrays(); glBindVertexArray(satVao);
        satVbo = glGenBuffers();      glBindBuffer(GL_ARRAY_BUFFER, satVbo);
        glBufferData(GL_ARRAY_BUFFER, (long) MAX_SATELLITES * 6 * 5 * Float.BYTES, GL_DYNAMIC_DRAW);
        glVertexAttribPointer(0, 3, GL_FLOAT, false, 5 * Float.BYTES, 0); glEnableVertexAttribArray(0);
        glVertexAttribPointer(1, 2, GL_FLOAT, false, 5 * Float.BYTES, 3 * Float.BYTES); glEnableVertexAttribArray(1);
        glBindVertexArray(0);

        debrisVao = glGenVertexArrays(); glBindVertexArray(debrisVao);
        debrisVbo = glGenBuffers();      glBindBuffer(GL_ARRAY_BUFFER, debrisVbo);
        glBufferData(GL_ARRAY_BUFFER, (long) MAX_DEBRIS * 7 * Float.BYTES, GL_DYNAMIC_DRAW);
        glVertexAttribPointer(0, 3, GL_FLOAT, false, 7 * Float.BYTES, 0); glEnableVertexAttribArray(0);
        glVertexAttribPointer(1, 4, GL_FLOAT, false, 7 * Float.BYTES, 3 * Float.BYTES); glEnableVertexAttribArray(1);
        glBindVertexArray(0);

        trailVao = glGenVertexArrays(); glBindVertexArray(trailVao);
        trailVbo = glGenBuffers();      glBindBuffer(GL_ARRAY_BUFFER, trailVbo);
        glBufferData(GL_ARRAY_BUFFER, (long) MAX_TRAILS * TRAIL_POINTS * 7 * Float.BYTES, GL_DYNAMIC_DRAW);
        glVertexAttribPointer(0, 3, GL_FLOAT, false, 7 * Float.BYTES, 0); glEnableVertexAttribArray(0);
        glVertexAttribPointer(1, 4, GL_FLOAT, false, 7 * Float.BYTES, 3 * Float.BYTES); glEnableVertexAttribArray(1);
        glBindVertexArray(0);
    }

    // =========================================================================
    // GETTERS / SETTERS
    // =========================================================================
    public void setEnabled(boolean e)          { enabled = e; }
    public boolean isEnabled()                 { return enabled; }
    public void setEarthPosition(Vector3f pos) { earthPosition.set(pos); }
    public int getDebrisCount()                { return kesslerEventTriggered
        ? kesslerSimulation.trackedDebrisCount() + kesslerSimulation.fragmentCount() : debrisCount; }
    public int getFragmentCount()              { return kesslerSimulation.fragmentCount(); }
    public int getActiveSatelliteCount()        { return kesslerEventTriggered
        ? kesslerSimulation.activeSatelliteCount() : getActiveSatelliteCountInternal(); }
    public int getTotalCollisions()            { return totalCollisions; }
    public KesslerSimulation.Phase getPhase()   { return kesslerSimulation.phase(); }
    public String getPhaseDescription()         { return kesslerSimulation.phaseDescription(); }
    public float getCollisionProbability()       { return kesslerSimulation.collisionProbabilityPerStep(0.01f); }
    public float getSpatialDensity()            { return kesslerSimulation.spatialDensity(); }
    public boolean isPaused()                   { return simulationPaused; }
    public void setPaused(boolean paused)       { simulationPaused = paused; }
    public float getSimulationSpeed()           { return simulationSpeed; }
    public void setSimulationSpeed(float speed) {
        if (Float.isFinite(speed)) simulationSpeed = Math.max(0.0f, Math.min(3000.0f, speed));
    }
    public int getSimulationYear() { return simulationYear; }
    public float getLaunchGrowthMultiplier() { return launchGrowthMultiplier; }
    public float getAnnualDeorbitRate() { return annualDeorbitRate; }
    public SatelliteRenderOptions getRenderOptions() { return renderOptions; }

    public void cleanup() {
        glDeleteVertexArrays(satVao);          glDeleteBuffers(satVbo);
        glDeleteVertexArrays(debrisVao);       glDeleteBuffers(debrisVbo);
        glDeleteVertexArrays(trailVao);        glDeleteBuffers(trailVbo);
        glDeleteVertexArrays(collisionDebrisVao); glDeleteBuffers(collisionDebrisVbo);
        if (textureLoaded) glDeleteTextures(satelliteTexture);
        texturedShader.cleanup();
        System.out.println("SatelliteRenderer cleaned up");
    }
}
