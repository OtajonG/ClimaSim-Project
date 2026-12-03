package com.climasim.visualization;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import static org.lwjgl.opengl.GL11.GL_BLEND;
import static org.lwjgl.opengl.GL11.GL_DEPTH_TEST;
import static org.lwjgl.opengl.GL11.GL_FLOAT;
import static org.lwjgl.opengl.GL11.GL_LINEAR;
import static org.lwjgl.opengl.GL11.GL_LINEAR_MIPMAP_LINEAR;
import static org.lwjgl.opengl.GL11.GL_ONE;
import static org.lwjgl.opengl.GL11.GL_ONE_MINUS_SRC_ALPHA;
import static org.lwjgl.opengl.GL11.GL_POINTS;
import static org.lwjgl.opengl.GL11.GL_RGBA;
import static org.lwjgl.opengl.GL11.GL_SRC_ALPHA;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_2D;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_MAG_FILTER;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_MIN_FILTER;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_WRAP_S;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_WRAP_T;
import static org.lwjgl.opengl.GL11.GL_TRIANGLES;
import static org.lwjgl.opengl.GL11.GL_UNSIGNED_BYTE;
import static org.lwjgl.opengl.GL11.glBindTexture;
import static org.lwjgl.opengl.GL11.glBlendFunc;
import static org.lwjgl.opengl.GL11.glDeleteTextures;
import static org.lwjgl.opengl.GL11.glDisable;
import static org.lwjgl.opengl.GL11.glDrawArrays;
import static org.lwjgl.opengl.GL11.glEnable;
import static org.lwjgl.opengl.GL11.glGenTextures;
import static org.lwjgl.opengl.GL11.glTexImage2D;
import static org.lwjgl.opengl.GL11.glTexParameteri;
import static org.lwjgl.opengl.GL12.GL_CLAMP_TO_EDGE;
import static org.lwjgl.opengl.GL13.GL_TEXTURE0;
import static org.lwjgl.opengl.GL13.glActiveTexture;
import static org.lwjgl.opengl.GL15.GL_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15.GL_DYNAMIC_DRAW;
import static org.lwjgl.opengl.GL15.glBindBuffer;
import static org.lwjgl.opengl.GL15.glBufferData;
import static org.lwjgl.opengl.GL15.glBufferSubData;
import static org.lwjgl.opengl.GL15.glDeleteBuffers;
import static org.lwjgl.opengl.GL15.glGenBuffers;
import static org.lwjgl.opengl.GL20.glEnableVertexAttribArray;
import static org.lwjgl.opengl.GL20.glVertexAttribPointer;
import static org.lwjgl.opengl.GL30.glBindVertexArray;
import static org.lwjgl.opengl.GL30.glDeleteVertexArrays;
import static org.lwjgl.opengl.GL30.glGenVertexArrays;
import static org.lwjgl.opengl.GL30.glGenerateMipmap;
import static org.lwjgl.stb.STBImage.stbi_image_free;
import static org.lwjgl.stb.STBImage.stbi_load;
import static org.lwjgl.stb.STBImage.stbi_set_flip_vertically_on_load;
import static org.lwjgl.system.MemoryUtil.memAllocFloat;
import static org.lwjgl.system.MemoryUtil.memAllocInt;
import static org.lwjgl.system.MemoryUtil.memFree;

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
    private static final int   MAX_DEBRIS     = 150;
    private static final int   TRAIL_POINTS   = 30;
    private static final int   MAX_TRAILS     = 8;
    private static final float SATELLITE_SIZE = 0.04f;
    private static final float EARTH_RADIUS   = 1.2f;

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

    private static class DebrisParticle {
        Vector3f position = new Vector3f();
        Vector3f velocity = new Vector3f();
        float    size     = 0.02f;
        float    life     = 5.0f;
        float    colorR   = 0.9f;
        float    colorG   = 0.5f;
        float    colorB   = 0.2f;
    }

    private SatelliteData[]      satellites;
    private List<DebrisParticle> debrisField;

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
    private int     debrisCount    = 0;

    // Kessler state
    private boolean kesslerEventTriggered = false;
    private int     totalCollisions       = 0;
    private float   collisionCooldown     = 0.0f;

    private float[][][] trailPositions;
    private final Random rng = new Random(123);

    // =========================================================================
    // CONSTRUCTOR
    // =========================================================================
    public SatelliteRenderer(PointShader pShader) {
        this.pointShader    = pShader;
        this.texturedShader = new TexturedQuadShader();
        this.debrisField    = new ArrayList<>();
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
        if (year < 1957) {
            activeSatCount = 0;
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
        int   newDebrisCount = Math.min(MAX_DEBRIS, (int)(progress * 1.2f * MAX_DEBRIS));

        if (!kesslerEventTriggered) {
            activeSatCount = newSatCount;
            for (int i = 0; i < MAX_SATELLITES; i++) {
                satellites[i].active = (i < activeSatCount);
            }
        }
        debrisCount = newDebrisCount;

        // Probabilistic Kessler trigger between 2040-2050
        if (year >= 2040 && !kesslerEventTriggered && totalCollisions == 0) {
            float prob = (year - 2040) * 0.15f;
            if (rng.nextFloat() < prob) {
                triggerKesslerEvent();
            }
        }
    }

    private void resetKessler() {
        kesslerEventTriggered = false;
        totalCollisions       = 0;
        debrisField.clear();
        // Re-activate satellites
        for (int i = 0; i < MAX_SATELLITES; i++) {
            satellites[i].active = (i < activeSatCount);
        }
    }

    // =========================================================================
    // KESSLER SYNDROME
    // =========================================================================
    public void triggerKesslerEvent() {
        if (!kesslerEventTriggered) {
            kesslerEventTriggered = true;
            System.out.println("KESSLER SYNDROME ACTIVATED — chain reaction started!");
        }
    }

    public boolean isKesslerActive() { return kesslerEventTriggered; }

    private void updateCollisions(float dt) {
        if (!kesslerEventTriggered) return;

        collisionCooldown -= dt;
        if (collisionCooldown > 0) return;
        collisionCooldown = 0.05f;

        // Update all satellite positions first
        for (int i = 0; i < MAX_SATELLITES; i++) {
            if (satellites[i].active) {
                satellites[i].position = computeSatellitePosition(satellites[i], time);
            }
        }

        // Satellite-satellite collisions
        for (int i = 0; i < MAX_SATELLITES; i++) {
            if (!satellites[i].active) continue;
            for (int j = i + 1; j < MAX_SATELLITES; j++) {
                if (!satellites[j].active) continue;
                if (satellites[i].position.distance(satellites[j].position) < 0.35f) {
                    triggerCollision(i, j);
                }
            }
        }

        // ✅ FIX: iterate over a SNAPSHOT so spawnExplosionDebris()
        // can safely add to debrisField without ConcurrentModificationException
        List<DebrisParticle> snapshot = new ArrayList<>(debrisField);
        List<DebrisParticle> toRemove = new ArrayList<>();

        for (DebrisParticle debris : snapshot) {

            // Keep debris in orbital shell
            float dist = debris.position.length();
            if (dist > EARTH_RADIUS + 0.9f) {
                Vector3f pull = new Vector3f(debris.position)
                    .negate().normalize().mul(0.05f);
                debris.velocity.add(pull);
            }

            // Check debris-satellite collision
            boolean hit = false;
            for (int i = 0; i < MAX_SATELLITES; i++) {
                if (!satellites[i].active) continue;
                if (debris.position.distance(satellites[i].position) < 0.15f) {
                    triggerDebrisCollision(i, debris);
                    toRemove.add(debris);
                    hit = true;
                    break;
                }
            }

            if (!hit) {
                // Update physics
                debris.position.add(
                    debris.velocity.x * dt,
                    debris.velocity.y * dt,
                    debris.velocity.z * dt
                );
                debris.life -= dt;
                debris.size *= 0.999f;
                if (debris.life <= 0) toRemove.add(debris);
            }
        }

        // Safe bulk removal after iteration is complete
        debrisField.removeAll(toRemove);

        activeSatCount = getActiveSatelliteCount();

        if (activeSatCount == 0 && totalCollisions > 0) {
            System.out.println("KESSLER COMPLETE — all " + totalCollisions
                + " satellites destroyed, debris cloud remains");
        }
    }

    private void triggerCollision(int a, int b) {
        satellites[a].active = false;
        satellites[b].active = false;
        totalCollisions++;
        System.out.println("COLLISION: satellites " + a + " and " + b
            + " (" + totalCollisions + " total)");

        Vector3f point = new Vector3f(satellites[a].position)
            .add(satellites[b].position).mul(0.5f);
        spawnExplosionDebris(point, 65 + rng.nextInt(10));
    }

    private void triggerDebrisCollision(int satIdx, DebrisParticle debris) {
        satellites[satIdx].active = false;
        totalCollisions++;
        System.out.println("Debris hit satellite " + satIdx);
        spawnExplosionDebris(satellites[satIdx].position, 45 + rng.nextInt(5));
    }

    private void spawnExplosionDebris(Vector3f origin, int count) {
        for (int i = 0; i < count; i++) {
            DebrisParticle d = new DebrisParticle();
            d.position.set(origin);
            // Tangential orbital velocity so debris keeps orbiting
            float orbitSpeed = 0.3f + rng.nextFloat() * 0.4f;
            d.velocity.set(
                -origin.z * orbitSpeed + (rng.nextFloat() - 0.5f) * 0.1f,
                (rng.nextFloat() - 0.5f) * 0.1f,
                 origin.x * orbitSpeed + (rng.nextFloat() - 0.5f) * 0.1f
            );
            d.size   = 0.015f + rng.nextFloat() * 0.025f;
            d.life   = 80f + rng.nextFloat() * 80f;
            d.colorR = 0.9f;
            d.colorG = 0.5f + rng.nextFloat() * 0.3f;
            d.colorB = 0.2f;
            debrisField.add(d);
        }
    }

    private int getActiveSatelliteCount() {
        int c = 0;
        for (SatelliteData sat : satellites) if (sat.active) c++;
        return c;
    }

    // =========================================================================
    // UPDATE LOOP
    // =========================================================================
    public void update(float dt) {
        if (!enabled) return;
        time += dt;
        updateCollisions(dt);

        // Update trails for first MAX_TRAILS active satellites
        int trailSatCount = 0;
        for (int i = 0; i < MAX_SATELLITES && trailSatCount < MAX_TRAILS; i++) {
            if (!satellites[i].active) continue;
            Vector3f pos = computeSatellitePosition(satellites[i], time);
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
        renderTrails(viewMatrix, projectionMatrix);
        renderActiveSatellites(viewMatrix, projectionMatrix);
        // Background debris — always show (grows after Kessler too)
        renderDebris(viewMatrix, projectionMatrix);
        // Collision debris — only after Kessler
        renderCollisionDebris(viewMatrix, projectionMatrix);
    }

    private void renderActiveSatellites(Matrix4f viewMatrix, Matrix4f projectionMatrix) {
        int count = getActiveSatelliteCount();
        if (count == 0) return; // ✅ no satellites = nothing rendered here

        Vector3f camRight = new Vector3f(viewMatrix.m00(), viewMatrix.m10(), viewMatrix.m20()).normalize();
        Vector3f camUp    = new Vector3f(viewMatrix.m01(), viewMatrix.m11(), viewMatrix.m21()).normalize();

        if (textureLoaded) {
            FloatBuffer buf = memAllocFloat(count * 6 * 5);
            for (int i = 0; i < MAX_SATELLITES; i++) {
                if (!satellites[i].active) continue;
                Vector3f center = computeSatellitePosition(satellites[i], time);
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
            if (!satellites[i].active) continue;
            Vector3f pos = computeSatellitePosition(satellites[i], time);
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
        pointShader.setView(view);
        pointShader.setProjection(proj);
        
        pointShader.setPointSize(5f);
        pointShader.setGlowFactor(0.5f);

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

        glDisable(GL_DEPTH_TEST);
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);

        pointShader.use();
        pointShader.setView(view);
        pointShader.setProjection(proj);
        
        pointShader.setPointSize(2.5f);
        pointShader.setGlowFactor(0.2f);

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

    private void renderCollisionDebris(Matrix4f view, Matrix4f proj) {
        if (debrisField.isEmpty()) return;

        FloatBuffer buf = memAllocFloat(debrisField.size() * 7);
        for (DebrisParticle d : debrisField) {
            Vector3f pos = new Vector3f(d.position).add(earthPosition);
            float brightness = Math.min(1f, d.life / 3f);
            buf.put(pos.x).put(pos.y).put(pos.z)
               .put(d.colorR * brightness)
               .put(d.colorG * brightness)
               .put(d.colorB * brightness)
               .put(brightness * 0.75f);
        }
        buf.flip();

        glDisable(GL_DEPTH_TEST);
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);

        pointShader.use();
        pointShader.setView(view);
        pointShader.setProjection(proj);
        
        pointShader.setPointSize(3.5f);
        pointShader.setGlowFactor(0.45f);

        glBindVertexArray(collisionDebrisVao);
        glBindBuffer(GL_ARRAY_BUFFER, collisionDebrisVbo);
        glBufferSubData(GL_ARRAY_BUFFER, 0, buf);
        memFree(buf);
        glDrawArrays(GL_POINTS, 0, debrisField.size());
        glBindVertexArray(0);

        pointShader.unbind();
        glDisable(GL_BLEND);
        glEnable(GL_DEPTH_TEST);
    }

    private void renderTrails(Matrix4f view, Matrix4f proj) {
        if (activeSatCount < 1) return;
        int trailCount  = Math.min(MAX_TRAILS, activeSatCount);
        int totalPoints = trailCount * TRAIL_POINTS;
        if (totalPoints <= 0) return;

        FloatBuffer buf = memAllocFloat(totalPoints * 7);
        int trailIdx = 0;
        for (int i = 0; i < MAX_SATELLITES && trailIdx < trailCount; i++) {
            if (!satellites[i].active) continue;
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

        glDisable(GL_DEPTH_TEST);
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);

        pointShader.use();
        pointShader.setView(view);
        pointShader.setProjection(proj);
        pointShader.setPointSize(2f);
        pointShader.setGlowFactor(0f);

        glBindVertexArray(trailVao);
        glBindBuffer(GL_ARRAY_BUFFER, trailVbo);
        glBufferSubData(GL_ARRAY_BUFFER, 0, buf);
        memFree(buf);
        glDrawArrays(GL_POINTS, 0, totalPoints);
        glBindVertexArray(0);

        pointShader.unbind();
        glDisable(GL_BLEND);
        glEnable(GL_DEPTH_TEST);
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
        glBufferData(GL_ARRAY_BUFFER, (long) 5000 * 7 * Float.BYTES, GL_DYNAMIC_DRAW);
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
    public int getDebrisCount()                { return debrisCount; }
    public int getTotalCollisions()            { return totalCollisions; }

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