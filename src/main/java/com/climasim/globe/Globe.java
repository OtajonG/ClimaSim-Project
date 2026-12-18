package com.climasim.globe;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.Random;

import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;
import static org.lwjgl.opengl.GL11.GL_BACK;
import static org.lwjgl.opengl.GL11.GL_BLEND;
import static org.lwjgl.opengl.GL11.GL_CCW;
import static org.lwjgl.opengl.GL11.GL_CULL_FACE;
import static org.lwjgl.opengl.GL11.GL_DEPTH_TEST;
import static org.lwjgl.opengl.GL11.GL_FLOAT;
import static org.lwjgl.opengl.GL11.GL_LESS;
import static org.lwjgl.opengl.GL11.GL_ONE_MINUS_SRC_ALPHA;
import static org.lwjgl.opengl.GL11.GL_SRC_ALPHA;
import static org.lwjgl.opengl.GL11.GL_TRIANGLES;
import static org.lwjgl.opengl.GL11.GL_UNSIGNED_INT;
import static org.lwjgl.opengl.GL11.glBlendFunc;
import static org.lwjgl.opengl.GL11.glCullFace;
import static org.lwjgl.opengl.GL11.glDepthFunc;
import static org.lwjgl.opengl.GL11.glDepthMask;
import static org.lwjgl.opengl.GL11.glDisable;
import static org.lwjgl.opengl.GL11.glDrawElements;
import static org.lwjgl.opengl.GL11.glEnable;
import static org.lwjgl.opengl.GL11.glFrontFace;
import static org.lwjgl.opengl.GL15.GL_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15.GL_ELEMENT_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15.GL_STATIC_DRAW;
import static org.lwjgl.opengl.GL15.glBindBuffer;
import static org.lwjgl.opengl.GL15.glBufferData;
import static org.lwjgl.opengl.GL15.glDeleteBuffers;
import static org.lwjgl.opengl.GL15.glGenBuffers;
import static org.lwjgl.opengl.GL20.glEnableVertexAttribArray;
import static org.lwjgl.opengl.GL20.glVertexAttribPointer;
import static org.lwjgl.opengl.GL30.glBindVertexArray;
import static org.lwjgl.opengl.GL30.glDeleteVertexArrays;
import static org.lwjgl.opengl.GL30.glGenVertexArrays;
import static org.lwjgl.system.MemoryUtil.memAllocFloat;
import static org.lwjgl.system.MemoryUtil.memAllocInt;
import static org.lwjgl.system.MemoryUtil.memFree;

import com.climasim.data.DataManager;
import com.climasim.data.models.ClimateDataService;
import com.climasim.data.models.DeforestationData;
import com.climasim.data.models.OceanPHData;

/**
 * REALISTIC EARTH GLOBE using real satellite texture images
 * 
 * FIXED VERSION - all shader uniforms restored in render()
 */
public class Globe {

    private static boolean uniformDiagnosticsLogged;

    private int vao, vbo, ebo;
    private int vertexCount, indexCount;
    private GlobeShader shader;
    private GlobeMaterial material;

    // Transform properties
    private Vector3f position = new Vector3f(0.0f, 0.0f, 0.0f);
    private Vector3f rotation = new Vector3f(0.0f, 0.0f, 0.0f);
    private float scale = 1.0f;
    private float temperatureChange   = 0.0f;
    private float forestLoss           = 0.0f;
    private float oceanAcidification   = 0.0f;
    // iceCapReduction intentionally not added yet — see note below

    private boolean explorerMode = true;
    private boolean scientificView;
    private boolean nightSideEnabled;
    // REALISTIC EARTH PARAMETERS
    private static final int ULTRA_SEGMENTS = GeoMath.MESH_RINGS;
    private static final float RADIUS = GeoMath.EARTH_RADIUS;
    // DYNAMIC LIGHTING SYSTEM
    //private Vector3f sunPosition = new Vector3f(3.0f, 2.0f, 3.0f);
    //private Vector3f sunPosition = new Vector3f(500.0f, 200.0f, 100.0f);
    private Vector3f sunPosition = new Vector3f(20.0f, 8.0f, -180.0f);
    private float sunIntensity = 1.05f;
    private Vector3f ambientColor = new Vector3f(0.004f, 0.005f, 0.008f);
    private Vector3f sunColor = new Vector3f(1.0f, 0.97f, 0.88f);

    // ATMOSPHERIC SCATTERING
    private float atmosphereRadius = 1.22f;
    private Vector3f scatteringCoeff = new Vector3f(0.05f, 0.15f, 0.85f);
    private float atmosphereDensity = 0.15f;
    private float ozoneIntensity = 0.15f;
    private float displacementScale = 0.012f;
    
    // OCEAN SIMULATION
    private float waveStrength = 0.05f;
    private float waveSpeed = 2.0f;
    private float oceanSpecular = 4.5f;
    private Vector3f oceanColor = new Vector3f(0.02f, 0.15f, 0.6f);
    private float oceanFresnel = 0.8f;
    private float pollutionLevel = 0.0f;

    // CLOUD DYNAMICS
    private float cloudHeight = 0.05f;
    private float cloudDensity = 0.65f;
    private float cloudSpeed = 0.08f;
    private Vector2f cloudOffset = new Vector2f(0.0f, 0.0f);
    private float cloudShadowing = 0.3f;

    // ICE CAPS AND POLAR REGIONS
    private float iceCapsIntensity = 0.8f;
    private Vector3f iceColor = new Vector3f(0.95f, 0.97f, 1.0f);
    private float polarBrightness = 1.35f;

    // CITY LIGHTS AND NIGHT SIDE
    private float cityLightIntensity = 3.5f;
    private Vector3f cityLightColor = new Vector3f(1.0f, 0.8f, 0.4f);
    private float nightSideVisibility = 0.0f;

    // TEXTURE MIXING PARAMETERS
    private float textureBlend = 1.0f;
    private float seasonalVariation = 0.0f;
    private float climateDataInfluence = 0.3f;

    // SEASONAL AND CLIMATE EFFECTS
    private float tiltAngle = 23.5f;   // single source of truth for axial tilt
    private float climateIntensity = 1.0f;
    private float vegetationDensity = 0.85f;
    private float desertificationLevel = 0.0f;

    // ANIMATION AND DYNAMICS
    private float timeAccumulator = 0.0f;
    private float earthRotationSpeed = 0.5f;
    private boolean rotationPaused;
    private Random random = new Random();

    // VERTEX DATA
    private float[] vertices;
    private int[] indices;

    // MULTI-LAYERED ATMOSPHERE
    private float[] atmosphereVertices;
    private int atmosphereVao, atmosphereVbo;
    private int atmosphereIndexCount;

    public Globe() {
        this(true);
    }

    /** Headless state-only constructor used by render-state regression tests. */
    public Globe(boolean initializeGraphics) {
        if (!initializeGraphics) return;
        System.out.println("Creating TEXTURE-BASED Realistic Earth Globe...");
        System.out.println("Using real satellite imagery for accurate geography");
        System.out.println("Ultra-high detail: " + ULTRA_SEGMENTS + " segments");

        generateTextureBasedSphere();
        generateAtmosphere();
        setupAdvancedRendering();

        shader = new GlobeShader();
        material = new GlobeMaterial();
        shader.setupTextureUnits(); 

        initializeRealisticEarth();

        System.out.println("TEXTURE-BASED EARTH READY!");
        System.out.println("Real satellite textures: ENABLED");
        System.out.println("Day/Night texture blending: ENABLED");
        System.out.println("Cloud texture overlay: ENABLED");
        System.out.println("Normal mapping: ENABLED");
        System.out.println("City lights texture: ENABLED");
    }

    private void initializeRealisticEarth() {
        tiltAngle     = 23.5f;   // was: rotation.z = 23.5f  (dead write — never used by transform)
        rotation.y    = 0.0f;    // explicit clean start
        sunIntensity  = 1.05f;
        atmosphereDensity = 0.12f;
        waveStrength  = 0.0f;
        cloudDensity  = 0.65f;
        textureBlend  = 1.0f;
        System.out.println("NASA-style Earth parameters initialized");
    }

     public void setExplorerMode(boolean explorer) {
        this.explorerMode = explorer;
        this.nightSideEnabled = !explorer;
        this.nightSideVisibility = explorer ? 0.0f : 1.0f;
    }
 
    public boolean isExplorerMode() { return explorerMode; }
    public void setNightSideEnabled(boolean enabled) {
        nightSideEnabled = enabled;
        explorerMode = !enabled;
        nightSideVisibility = enabled ? 1.0f : 0.0f;
    }
    public boolean isNightSideEnabled() { return nightSideEnabled; }
    public void setScientificView(boolean scientific) { scientificView = scientific; }
    public boolean isScientificView() { return scientificView; }

    private void generateTextureBasedSphere() {
        int rings = ULTRA_SEGMENTS;
        int sectors = ULTRA_SEGMENTS * 2;
        vertexCount = (rings + 1) * (sectors + 1);

        vertices = new float[vertexCount * 16];

        int idx = 0;
        for (int r = 0; r <= rings; r++) {
            for (int s = 0; s <= sectors; s++) {
                double phi = java.lang.Math.PI * r / rings;
                double theta = 2.0 * java.lang.Math.PI * s / sectors;

                Vector3f meshPosition = GeoMath.meshVertexPosition(r, s, rings, sectors, RADIUS);
                float x = meshPosition.x / RADIUS;
                float y = meshPosition.y / RADIUS;
                float z = meshPosition.z / RADIUS;

                // We don't need fake mathematical elevation anymore! The shader handles it.
                double longitude = theta - Math.PI;
                double latitude = (Math.PI / 2.0) - phi;
                float elevation = generateTextureElevation(longitude, latitude);
                float moisture  = generateTextureMoisture(longitude, latitude);

                // Force a perfectly smooth base sphere
                float actualRadius = RADIUS;

                vertices[idx++] = x * actualRadius;
                vertices[idx++] = y * actualRadius;
                vertices[idx++] = z * actualRadius;

                Vector3f normal = new Vector3f(x, y, z).normalize();
                vertices[idx++] = normal.x;
                vertices[idx++] = normal.y;
                vertices[idx++] = normal.z;

                float u = (float) s / sectors;
                float v = (float) r / rings;

                // CONFIRMED by TextureAlignmentProbe (run at startup): sampling earth_day.jpg /
                // earth_specular.jpg at u=(lon+180)/360 with NO shift matched real-world
                // land/water at all 5 tested landmarks, on both textures. The texture set is
                // already authored with the antimeridian at u=0 — the same convention used
                // everywhere else (theta above, CityLabelRenderer, ClimateParticleVisualizer).
                // The old +0.5 shift was based on a wrong assumption about the asset and
                // actively broke alignment: every texture-driven layer sharing this aTexCoord
                // (day, night, clouds, normal, specular, bathymetry, vegetation) sampled color
                // from the point 180° of longitude away from where the mesh vertex, city
                // labels, and particles actually are.
                float uFinal = u;
                if (r == 0 || r == rings) {
                    uFinal = 0.5f;  // pole singularity — any fixed U avoids a seam here
                }
                vertices[idx++] = uFinal;
                vertices[idx++] = v;

                // Tangent points toward increasing U/east for the right-handed
                // geographic mapping; V increases southward, so B = T x N.
                float tx = (float) (-java.lang.Math.cos(theta));
                float ty = 0.0f;
                float tz = (float) (java.lang.Math.sin(theta));
                vertices[idx++] = tx;
                vertices[idx++] = ty;
                vertices[idx++] = tz;

                Vector3f tangent = new Vector3f(tx, ty, tz);
                Vector3f bitangent = new Vector3f(tangent).cross(normal);
                vertices[idx++] = bitangent.x;
                vertices[idx++] = bitangent.y;
                vertices[idx++] = bitangent.z;

                vertices[idx++] = elevation;
                vertices[idx++] = moisture;
            }
        }

        indices = new int[rings * sectors * 6];
        int indIdx = 0;
        for (int r = 0; r < rings; r++) {
            for (int s = 0; s < sectors; s++) {
                int current = r * (sectors + 1) + s;
                int next = current + sectors + 1;

                // With U increasing east and V increasing south, these orders
                // produce outward-facing CCW triangles on the +Z hemisphere.
                indices[indIdx++] = current;
                indices[indIdx++] = next;
                indices[indIdx++] = current + 1;

                indices[indIdx++] = current + 1;
                indices[indIdx++] = next;
                indices[indIdx++] = next + 1;
            }
        }

        indexCount = indices.length;
        System.out.println("Sphere mesh generated with " + vertexCount + " vertices for texture mapping");
    }

    private float generateTextureElevation(double longitude, double latitude) {
        float elevation = 0.0f;
        elevation += 0.1f * (float) java.lang.Math.sin(longitude * 4.0) * (float) java.lang.Math.cos(latitude * 3.0);
        elevation += 0.05f * (float) java.lang.Math.sin(longitude * 12.0) * (float) java.lang.Math.sin(latitude * 8.0);
        return elevation * 0.5f;
    }

    private float generateTextureMoisture(double longitude, double latitude) {
        double earthLat = (latitude / java.lang.Math.PI - 0.5) * 180.0;
        float moisture = 0.5f;

        if (java.lang.Math.abs(earthLat) < 20) {
            moisture = 0.8f;
        } else if (java.lang.Math.abs(java.lang.Math.abs(earthLat) - 30) < 15) {
            moisture = 0.2f;
        } else if (java.lang.Math.abs(earthLat) > 60) {
            moisture = 0.3f;
        }

        return moisture;
    }

    private void generateAtmosphere() {
        int rings = 64;
        int sectors = 128;
        int atmVertexCount = (rings + 1) * (sectors + 1);

        atmosphereVertices = new float[atmVertexCount * 8];

        int idx = 0;
        for (int r = 0; r <= rings; r++) {
            for (int s = 0; s <= sectors; s++) {
                Vector3f spherePosition = GeoMath.meshVertexPosition(r, s, rings, sectors, 1.0f);
                float x = spherePosition.x;
                float y = spherePosition.y;
                float z = spherePosition.z;

                atmosphereVertices[idx++] = x * atmosphereRadius;
                atmosphereVertices[idx++] = y * atmosphereRadius;
                atmosphereVertices[idx++] = z * atmosphereRadius;

                atmosphereVertices[idx++] = x;
                atmosphereVertices[idx++] = y;
                atmosphereVertices[idx++] = z;

                atmosphereVertices[idx++] = (float) s / sectors;
                atmosphereVertices[idx++] = (float) r / rings;
            }
        }
    }

    private void setupAdvancedRendering() {
        vao = glGenVertexArrays();
        glBindVertexArray(vao);

        vbo = glGenBuffers();
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
        FloatBuffer vertexBuffer = memAllocFloat(vertices.length);
        vertexBuffer.put(vertices).flip();
        glBufferData(GL_ARRAY_BUFFER, vertexBuffer, GL_STATIC_DRAW);
        memFree(vertexBuffer);

        ebo = glGenBuffers();
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, ebo);
        IntBuffer indexBuffer = memAllocInt(indices.length);
        indexBuffer.put(indices).flip();
        glBufferData(GL_ELEMENT_ARRAY_BUFFER, indexBuffer, GL_STATIC_DRAW);
        memFree(indexBuffer);

        int stride = 16 * Float.BYTES;
        glVertexAttribPointer(0, 3, GL_FLOAT, false, stride, 0);
        glEnableVertexAttribArray(0);
        glVertexAttribPointer(1, 3, GL_FLOAT, false, stride, 3 * Float.BYTES);
        glEnableVertexAttribArray(1);
        glVertexAttribPointer(2, 2, GL_FLOAT, false, stride, 6 * Float.BYTES);
        glEnableVertexAttribArray(2);
        glVertexAttribPointer(3, 3, GL_FLOAT, false, stride, 8 * Float.BYTES);
        glEnableVertexAttribArray(3);
        glVertexAttribPointer(4, 3, GL_FLOAT, false, stride, 11 * Float.BYTES);
        glEnableVertexAttribArray(4);
        glVertexAttribPointer(5, 1, GL_FLOAT, false, stride, 14 * Float.BYTES);
        glEnableVertexAttribArray(5);
        glVertexAttribPointer(6, 1, GL_FLOAT, false, stride, 15 * Float.BYTES);
        glEnableVertexAttribArray(6);

        glBindVertexArray(0);

        atmosphereVao = glGenVertexArrays();
        glBindVertexArray(atmosphereVao);

        atmosphereVbo = glGenBuffers();
        glBindBuffer(GL_ARRAY_BUFFER, atmosphereVbo);
        FloatBuffer atmBuffer = memAllocFloat(atmosphereVertices.length);
        atmBuffer.put(atmosphereVertices).flip();
        glBufferData(GL_ARRAY_BUFFER, atmBuffer, GL_STATIC_DRAW);
        memFree(atmBuffer);

        glVertexAttribPointer(0, 3, GL_FLOAT, false, 8 * Float.BYTES, 0);
        glEnableVertexAttribArray(0);
        glVertexAttribPointer(1, 3, GL_FLOAT, false, 8 * Float.BYTES, 3 * Float.BYTES);
        glEnableVertexAttribArray(1);
        glVertexAttribPointer(2, 2, GL_FLOAT, false, 8 * Float.BYTES, 6 * Float.BYTES);
        glEnableVertexAttribArray(2);

        glBindVertexArray(0);
    }
    public void setCloudVisibility(float visibility) {
        this.cloudDensity = Math.max(0.0f, Math.min(1.0f, visibility));
    }
    // Globe.java — add this new method near getRotationMatrix()

    /** Tilt-only transform (axial tilt, NO spin). Unlike getRotationMatrix(), this
     *  deliberately excludes rotation.y — the sun's position should stay fixed
     *  while the globe's own (fast, cosmetic) spin sweeps the day/night terminator
     *  across the geography underneath it. Using the full rotation matrix here
     *  made the sun visibly orbit the globe at the same rate the globe spins. */
    public Matrix4f getTiltMatrix() {
        return new Matrix4f().rotateZ((float) Math.toRadians(tiltAngle));
    }

    // REPLACE the update() body's rotation comment block with:
    public void update(float deltaTime) {
        timeAccumulator += deltaTime;

        rotation.x = 0.0f;

        // With +Z at longitude 0 and +X at longitude +90, positive JOML Y
        // rotation moves the prime meridian eastward across the front hemisphere.
        if (!rotationPaused) rotation.y += earthRotationSpeed * deltaTime;
        if (rotation.y >= 360.0f) rotation.y -= 360.0f;
        if (rotation.y <    0.0f) rotation.y += 360.0f;

        // animUV = uv + cloudOffset, so a decreasing offset moves cloud features
        // toward increasing U (east), matching rather than opposing globe spin.
        cloudOffset.x -= cloudSpeed * deltaTime * 0.005f;
        cloudOffset.y  = 0.0f;

        // tiltAngle is constant (23.5f set at init). Compute seasonal variation for shaders only.
        seasonalVariation = (float) Math.sin(timeAccumulator * 0.08f);
        waveSpeed = 2.0f + 0.5f * (float) Math.sin(timeAccumulator * 0.4f);
        // Note: seasonalTilt field is deleted. tiltAngle drives the real transform.
    }
    
    public void render(Matrix4f viewMatrix, Matrix4f projectionMatrix, float brightness) {
        render(viewMatrix, projectionMatrix, brightness, getModelMatrix());
    }

    public void render(Matrix4f viewMatrix, Matrix4f projectionMatrix, float brightness,
                       Matrix4f modelSnapshot) {
        // Enable advanced OpenGL features
        glEnable(GL_DEPTH_TEST);
        glDepthMask(true);  // ← CRITICAL: ensure depth writing is ON
        glDepthFunc(GL_LESS);
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
        glEnable(GL_CULL_FACE);
        glFrontFace(GL_CCW);
        glCullFace(GL_BACK);

        shader.use();

        // Extract camera position from view matrix
        Matrix4f invView = new Matrix4f(viewMatrix).invert();
        Vector3f cameraPos = new Vector3f();
        invView.getTranslation(cameraPos);
        shader.setVector3f("viewPos", cameraPos);

        // 1. BUILD the model matrix
        // 1. BUILD the model matrix (single source of truth)
        Matrix4f modelMatrix = new Matrix4f(modelSnapshot);
        // 3. Pass matrices to shader
        shader.setMatrix4f("model", modelMatrix);
        if (Boolean.getBoolean("climasim.debug.matrixTrace")) {
            System.out.printf("[MATRIX-TRACE][frame %d] Earth glUniformMatrix4fv(model) floats=%s%n",
                com.climasim.debug.RotationProbe.currentFrame(), java.util.Arrays.toString(modelMatrix.get(new float[16])));
        }
        com.climasim.debug.RotationProbe.snapshot("earth-upload", modelMatrix, rotation.y);
        shader.setMatrix4f("view", viewMatrix);
        shader.setMatrix4f("projection", projectionMatrix);

        shader.setFloat("explorerMode", explorerMode ? 1.0f : 0.0f);
        shader.setFloat("nightSideVisibility", nightSideVisibility);
        shader.setFloat("scientificView", scientificView ? 1.0f : 0.0f);
        // ===== ALL SHADER UNIFORMS (RESTORED - these were missing!) =====
        
        // Lighting
        shader.setVector3f("sunPosition", sunPosition);
        shader.setFloat("sunIntensity", sunIntensity * brightness);
        shader.setVector3f("ambientColor", ambientColor);
        shader.setVector3f("sunColor", sunColor);
        
        // Atmosphere
        shader.setFloat("atmosphereRadius", atmosphereRadius);
        shader.setVector3f("scatteringCoeff", scatteringCoeff);
        shader.setFloat("atmosphereDensity", atmosphereDensity);
        shader.setFloat("ozoneIntensity", ozoneIntensity);
        
        // Ocean
        shader.setFloat("waveStrength", 0.0f);
        shader.setFloat("waveSpeed", waveSpeed);
        shader.setFloat("oceanSpecular", oceanSpecular);
        shader.setVector3f("oceanColor", oceanColor);
        shader.setFloat("oceanFresnel", oceanFresnel);
        shader.setFloat("time", timeAccumulator);
        
        // Clouds
        shader.setFloat("cloudHeight", cloudHeight);
        shader.setFloat("cloudDensity", cloudDensity);
        shader.setFloat("cloudShadowing", cloudShadowing);
        shader.setVector2f("cloudOffset", cloudOffset);
        
        // Ice caps
        shader.setFloat("iceCapsIntensity", iceCapsIntensity);
        shader.setVector3f("iceColor", iceColor);
        shader.setFloat("polarBrightness", polarBrightness);
        
        // City lights
        shader.setFloat("cityLightIntensity", cityLightIntensity);
        shader.setVector3f("cityLightColor", cityLightColor);
        shader.setFloat("nightSideVisibility", nightSideVisibility);
        
        // Climate effects
        shader.setFloat("climateIntensity", climateIntensity);
        shader.setFloat("vegetationDensity", vegetationDensity);
        shader.setFloat("desertificationLevel", desertificationLevel);
        
        // Texture blending
        shader.setFloat("textureBlend", textureBlend);
        shader.setFloat("seasonalVariation", seasonalVariation);
        shader.setFloat("climateDataInfluence", climateDataInfluence);
        
        // Climate change parameters — now driven by updateForYear()
        shader.setFloat("temperatureChange", temperatureChange);
        shader.setFloat("iceCapReduction", 0.0f); // TODO — see note, no confirmed data source yet
        shader.setFloat("forestLoss", forestLoss);
        shader.setFloat("oceanAcidification", oceanAcidification);
        shader.setFloat("pollutionLevel", pollutionLevel);
        // Displacement scale — tuned for 21K normal map detail
        // 0.012 = ~14km mountain height equivalent on 1.2 radius globe
        // Displacement scale — tuned for 21K normal map detail
        // 0.012 = ~14km mountain height equivalent on 1.2 radius globe
        shader.setFloat("displacementScale", displacementScale);
        // Not rendering atmosphere in this pass
        shader.setFloat("atmospherePass", 0.0f);

        // Bind all Earth textures
        material.bind(shader);

        if (Boolean.getBoolean("climasim.debug.globeUniforms") && !uniformDiagnosticsLogged) {
            shader.debugLogUniforms("model", "view", "projection", "sunPosition");
            uniformDiagnosticsLogged = true;
        }

        // Render main Earth
        glBindVertexArray(vao);
        glDrawElements(GL_TRIANGLES, indexCount, GL_UNSIGNED_INT, 0);
        glBindVertexArray(0);

        shader.unbind();
        glDisable(GL_BLEND);
        glDisable(GL_CULL_FACE);
        
    }
    private Matrix4f buildModelMatrix() {
        return GeoMath.globeModel(position, tiltAngle, rotation.y, scale);
    }
 
    public Matrix4f getModelMatrix() {
        return buildModelMatrix();  // ONE public entry point — no variants
    }

    /**
     * Builds a child object's model matrix from a transform expressed in the
     * globe's local space. Use this for independently rendered labels/markers
     * so they inherit the globe's position, tilt, spin, and scale exactly once.
     */
    public Matrix4f getChildModelMatrix(Matrix4f childLocalMatrix) {
        return getModelMatrix().mul(new Matrix4f(childLocalMatrix));
    }


    public void renderAtmosphere(Matrix4f viewMatrix, Matrix4f projectionMatrix) {
        renderAtmosphere(viewMatrix, projectionMatrix, getModelMatrix());
    }

    public void renderAtmosphere(Matrix4f viewMatrix, Matrix4f projectionMatrix, Matrix4f modelSnapshot) {
        org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_POLYGON_OFFSET_FILL);
        org.lwjgl.opengl.GL11.glPolygonOffset(-1.0f, -1.0f);
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
        glDepthMask(false);
        glEnable(GL_CULL_FACE);
        glCullFace(GL_BACK); // render front faces only — the outside of the shell
 
        shader.use();
 
        // Atmosphere shell: slightly larger than globe
        // 1.012 = thin enough to not look like a ring, big enough to show limb glow
        float atmScale = 1.015f;
 
        Matrix4f modelMatrix = new Matrix4f(modelSnapshot).scale(atmScale);
 
        shader.setMatrix4f("model", modelMatrix);
        shader.setMatrix4f("view", viewMatrix);
        shader.setMatrix4f("projection", projectionMatrix);
 
        Matrix4f invView = new Matrix4f(viewMatrix).invert();
        Vector3f cameraPos = new Vector3f();
        invView.getTranslation(cameraPos);
        shader.setVector3f("viewPos", cameraPos);
        shader.setFloat("explorerMode",      explorerMode ? 1.0f : 0.0f);
        shader.setFloat("nightSideVisibility", nightSideVisibility);
        shader.setFloat("scientificView", scientificView ? 1.0f : 0.0f);
        shader.setFloat("displacementScale", 0.0f);
        shader.setFloat("atmospherePass", 1.0f);
        shader.setVector3f("sunPosition", sunPosition);
        shader.setFloat("sunIntensity", sunIntensity);
        shader.setVector3f("ambientColor", ambientColor);
        shader.setVector3f("sunColor", sunColor);
        shader.setFloat("atmosphereRadius", atmosphereRadius);
        shader.setVector3f("scatteringCoeff", scatteringCoeff);
        shader.setFloat("atmosphereDensity", atmosphereDensity);
        shader.setFloat("ozoneIntensity", ozoneIntensity);
        shader.setFloat("time", timeAccumulator);
        shader.setFloat("pollutionLevel", Math.max(0.0f, desertificationLevel * 0.5f));
 
        material.bind(shader);
 
        glBindVertexArray(vao);  // reuse main globe mesh, just scaled up
        glDrawElements(GL_TRIANGLES, indexCount, GL_UNSIGNED_INT, 0);
        glBindVertexArray(0);
 
        shader.setFloat("atmospherePass", 0.0f);
        shader.unbind();
 
        glDepthMask(true);
        glCullFace(GL_BACK); // restore
        glDisable(GL_BLEND);
        org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_POLYGON_OFFSET_FILL);
    }

    // =========================================================================
    // TEXTURE CONTROL METHODS
    // =========================================================================
    public void setTextureBlend(float blend) {
        this.textureBlend = java.lang.Math.max(0.0f, java.lang.Math.min(1.0f, blend));
    }

    public void enablePureTextureMode() {
        textureBlend = 1.0f;
        climateDataInfluence = 0.0f;
        System.out.println("Pure texture mode enabled - using satellite imagery only");
    }

    public void enableHybridMode() {
        textureBlend = 0.7f;
        climateDataInfluence = 0.3f;
        System.out.println("Hybrid mode enabled - blending textures with climate data");
    }

    public void updateForYear(int year) {
        if (material != null) {
            material.updateForYear(year);
        }

        if (year > 1900) {
            float yearProgress = Math.min(1.0f, Math.max(0.0f, (year - 1900) / 200.0f));

            atmosphereDensity = 0.12f + yearProgress * 0.04f;  // stays thin
            sunIntensity = 1.3f + yearProgress * 0.1f;          // stays bright
            iceCapsIntensity = Math.max(0f, 0.8f - yearProgress * 0.4f);
            desertificationLevel = Math.min(1f, yearProgress * 0.3f);
            pollutionLevel = Math.min(1f, yearProgress * 0.4f);
            vegetationDensity = Math.max(0f, 0.85f - yearProgress * 0.2f);

            Vector3f targetOceanColor = new Vector3f(0.15f, 0.4f, 0.5f);
            oceanColor.lerp(targetOceanColor, yearProgress * 0.3f);
        }
        // Real-data-driven shader climate uniforms.
        // Mirrors the exact normalization ClimateParticleVisualizer.java already
        // uses for the particle layers, so the globe surface and the particle
        // data agree with each other.
        ClimateDataService svc = DataManager.getInstance().getClimateService();
        if (svc != null) {
            Double anomaly = svc.getGlobalAnomalyForYear(year);
            if (anomaly != null) {
                temperatureChange = (float) Math.min(1.0, Math.max(0.0, (anomaly + 0.5) / 4.5));
            }
            DeforestationData def = svc.getDeforestationData();
            if (def != null) {
                double lossPercent = def.getForestLossPercent(Math.min(year, 2025), 1990);
                forestLoss = (float) Math.min(1.0, Math.max(0.0, lossPercent / 30.0));
            }
            OceanPHData ph = svc.getOceanPHData();
            if (ph != null) {
                double pHVal = ph.getPH(year);
                oceanAcidification = (float) Math.min(1.0, Math.max(0.0, (8.18 - pHVal) / 0.3));
            }
        }
    }

    public void applyIssueVisualization(String issue, float intensity) {
        if (material != null) {
            material.applyIssueVisualization(issue, intensity);
        }

        switch (issue.toLowerCase()) {
            case "global_warming":
                atmosphereDensity += intensity * 0.2f;
                sunIntensity += intensity * 0.5f;
                Vector3f warmerIceColor = new Vector3f(0.7f, 0.8f, 0.9f);
                iceColor.lerp(warmerIceColor, intensity * 0.5f);
                break;

            case "ocean_acidification":
                Vector3f acidOceanColor = new Vector3f(0.3f, 0.2f, 0.4f);
                oceanColor.lerp(acidOceanColor, intensity * 0.4f);
                oceanSpecular *= (1.0f - intensity * 0.3f);
                break;

            case "deforestation":
                vegetationDensity *= (1.0f - intensity * 0.6f);
                desertificationLevel += intensity * 0.5f;
                break;

            case "ice_melting":
                iceCapsIntensity *= (1.0f - intensity * 0.8f);
                break;

            case "pollution":
                atmosphereDensity += intensity * 0.3f;
                scatteringCoeff.mul(1.0f + intensity * 0.5f);
                Vector3f pollutedCityColor = new Vector3f(0.8f, 0.6f, 0.4f);
                cityLightColor.lerp(pollutedCityColor, intensity * 0.4f);
                break;
        }
    }

    public void cleanup() {
        glDeleteVertexArrays(vao);
        glDeleteBuffers(vbo);
        glDeleteBuffers(ebo);
        glDeleteVertexArrays(atmosphereVao);
        glDeleteBuffers(atmosphereVbo);

        if (shader != null) shader.cleanup();
        if (material != null) material.cleanup();

        System.out.println("Texture-based Earth cleaned up");
    }

    // =========================================================================
    // GETTERS / SETTERS
    // =========================================================================
    public float getTextureBlend() { return textureBlend; }
    public float getSeasonalVariation() { return seasonalVariation; }
    public float getClimateDataInfluence() { return climateDataInfluence; }
    public void setClimateDataInfluence(float influence) { this.climateDataInfluence = influence; }
    public Vector3f getSunPosition() { return sunPosition; }
    public void setSunPosition(Vector3f pos) { this.sunPosition.set(pos); }
    public float getSunIntensity() { return sunIntensity; }
    public void setSunIntensity(float intensity) { this.sunIntensity = intensity; }
    public float getAtmosphereDensity() { return atmosphereDensity; }
    public void setAtmosphereDensity(float density) { this.atmosphereDensity = density; }
    public float getOceanSpecular() { return oceanSpecular; }
    public void setOceanSpecular(float specular) { this.oceanSpecular = specular; }
    public float getCloudDensity() { return cloudDensity; }
    public void setCloudDensity(float density) { this.cloudDensity = density; }
    public float getCityLightIntensity() { return cityLightIntensity; }
    public void setCityLightIntensity(float intensity) { this.cityLightIntensity = intensity; }
    public float getEarthRotationSpeed() { return earthRotationSpeed; }
    public void setEarthRotationSpeed(float speed) { this.earthRotationSpeed = speed; }
    public void setRotationPaused(boolean paused) { this.rotationPaused = paused; }
    public boolean isRotationPaused() { return rotationPaused; }
    public Vector3f getPosition() { return position; }
    public void setPosition(Vector3f position) { this.position.set(position); }
    public Vector3f getRotation() { return rotation; }
    public void setRotation(Vector3f rotation) { this.rotation.set(rotation); }
    public float getScale() { return scale; }
    public void setScale(float scale) { this.scale = scale; }
    public float getRotationY() { return rotation.y; }
    public float getTilt() { return tiltAngle; }

}
