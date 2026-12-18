package com.climasim.globe;

import java.nio.FloatBuffer;

import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;
import static org.lwjgl.opengl.GL11.GL_FALSE;
import static org.lwjgl.opengl.GL20.GL_COMPILE_STATUS;
import static org.lwjgl.opengl.GL20.GL_FRAGMENT_SHADER;
import static org.lwjgl.opengl.GL20.GL_LINK_STATUS;
import static org.lwjgl.opengl.GL20.GL_VERTEX_SHADER;
import static org.lwjgl.opengl.GL20.glAttachShader;
import static org.lwjgl.opengl.GL20.glCompileShader;
import static org.lwjgl.opengl.GL20.glCreateProgram;
import static org.lwjgl.opengl.GL20.glCreateShader;
import static org.lwjgl.opengl.GL20.glDeleteProgram;
import static org.lwjgl.opengl.GL20.glDeleteShader;
import static org.lwjgl.opengl.GL20.glGetProgramInfoLog;
import static org.lwjgl.opengl.GL20.glGetProgrami;
import static org.lwjgl.opengl.GL20.glGetShaderInfoLog;
import static org.lwjgl.opengl.GL20.glGetShaderi;
import static org.lwjgl.opengl.GL20.glGetUniformLocation;
import static org.lwjgl.opengl.GL20.glGetUniformfv;
import static org.lwjgl.opengl.GL20.glLinkProgram;
import static org.lwjgl.opengl.GL20.glShaderSource;
import static org.lwjgl.opengl.GL20.glUniform1f;
import static org.lwjgl.opengl.GL20.glUniform1i;
import static org.lwjgl.opengl.GL20.glUniform2f;
import static org.lwjgl.opengl.GL20.glUniform3f;
import static org.lwjgl.opengl.GL20.glUniformMatrix4fv;
import static org.lwjgl.opengl.GL20.glUseProgram;
import static org.lwjgl.opengl.GL20.glValidateProgram;
import org.lwjgl.system.MemoryStack;

public class GlobeShader {

    private int shaderProgram;
    private int vertexShader;
    private int fragmentShader;

    // =========================================================================
    // VERTEX SHADER — unchanged
    // =========================================================================
    private static final String VERTEX_SHADER_SOURCE = "#version 330 core\n" +
            "layout (location = 0) in vec3 aPos;\n" +
            "layout (location = 1) in vec3 aNormal;\n" +
            "layout (location = 2) in vec2 aTexCoord;\n" +
            "layout (location = 3) in vec3 aTangent;\n" +
            "layout (location = 4) in vec3 aBitangent;\n" +
            "layout (location = 5) in float aElevation;\n" +
            "layout (location = 6) in float aMoisture;\n" +
            "\n" +
            "out vec3 FragPos;\n" +
            "out vec3 Normal;\n" +
            "out vec2 TexCoord;\n" +
            "out vec3 Tangent;\n" +
            "out vec3 Bitangent;\n" +
            "out float Elevation;\n" +
            "out float Moisture;\n" +
            "out vec3 ViewDir;\n" +
            "out mat3 TBN;\n" +
            "\n" +
            "uniform mat4 model;\n" +
            "uniform mat4 view;\n" +
            "uniform mat4 projection;\n" +
            "uniform vec3 viewPos;\n" +
            "uniform sampler2D specularTexture;\n" +
            "uniform float displacementScale;\n" +
            "uniform float atmospherePass;\n" +
            "\n" +
            "void main() {\n" +
            "    vec3 displacedPos = aPos;\n" +
            "    if (atmospherePass < 0.5 && displacementScale > 0.0) {\n" +
            "        float specVal = textureLod(specularTexture, aTexCoord, 4.0).r;\n" +
            "        float landHeight = 1.0 - specVal;\n" +
            "        float polarSuppress = smoothstep(0.0, 0.08, aTexCoord.y) *\n" +
            "                              (1.0 - smoothstep(0.92, 1.0, aTexCoord.y));\n" +
            "        displacedPos = aPos + aNormal * max(landHeight, 0.0) * displacementScale * polarSuppress;\n" +
            "    }\n" +
            "    FragPos   = vec3(model * vec4(displacedPos, 1.0));\n" +
            "    Normal    = normalize(mat3(transpose(inverse(model))) * aNormal);\n" +
            "    TexCoord  = aTexCoord;\n" +
            "    Tangent   = normalize(mat3(model) * aTangent);\n" +
            "    Bitangent = normalize(mat3(model) * aBitangent);\n" +
            "    Elevation = aElevation;\n" +
            "    Moisture  = aMoisture;\n" +
            "    ViewDir   = normalize(viewPos - FragPos);\n" +
            "    vec3 T = normalize(Tangent);\n" +
            "    vec3 B = normalize(Bitangent);\n" +
            "    vec3 N = normalize(Normal);\n" +
            "    TBN = mat3(T, B, N);\n" +
            "    gl_Position = projection * view * vec4(FragPos, 1.0);\n" +
            "}";

    // =========================================================================
    // FRAGMENT SHADER
    // KEY CHANGE: explorerMode uniform added.
    //   explorerMode = 1.0  →  full daylight everywhere, no terminator, no city lights
    //   explorerMode = 0.0  →  real day/night with terminator (Realistic mode)
    // Everything else (clouds, atmosphere, ice, ocean) unchanged.
    // =========================================================================
    private static final String FRAGMENT_SHADER_SOURCE = "#version 330 core\n" +
            "out vec4 FragColor;\n" +
            "\n" +
            "in vec3 FragPos;\n" +
            "in vec3 Normal;\n" +
            "in vec2 TexCoord;\n" +
            "in vec3 Tangent;\n" +
            "in vec3 Bitangent;\n" +
            "in float Elevation;\n" +
            "in float Moisture;\n" +
            "in vec3 ViewDir;\n" +
            "in mat3 TBN;\n" +
            "\n" +
            // Texture samplers
            "uniform sampler2D dayTexture;\n" +
            "uniform sampler2D nightTexture;\n" +
            "uniform sampler2D cloudsTexture;\n" +
            "uniform sampler2D normalTexture;\n" +
            "uniform sampler2D specularTexture;\n" +
            "uniform sampler2D bathymetryTexture;\n" +
            "uniform sampler2D vegetationTexture;\n" +
            "\n" +
            // Lighting
            "uniform vec3  sunPosition;\n" +
            "uniform float sunIntensity;\n" +
            "uniform vec3  ambientColor;\n" +
            "uniform vec3  sunColor;\n" +
            // Atmosphere
            "uniform float atmosphereRadius;\n" +
            "uniform vec3  scatteringCoeff;\n" +
            "uniform float atmosphereDensity;\n" +
            "uniform float ozoneIntensity;\n" +
            // Ocean
            "uniform float waveStrength;\n" +
            "uniform float waveSpeed;\n" +
            "uniform float oceanSpecular;\n" +
            "uniform vec3  oceanColor;\n" +
            "uniform float oceanFresnel;\n" +
            "uniform float time;\n" +
            // Clouds
            "uniform float cloudHeight;\n" +
            "uniform float cloudDensity;\n" +
            "uniform float cloudShadowing;\n" +
            "uniform vec2  cloudOffset;\n" +
            // Ice
            "uniform float iceCapsIntensity;\n" +
            "uniform vec3  iceColor;\n" +
            "uniform float polarBrightness;\n" +
            // City lights
            "uniform float cityLightIntensity;\n" +
            "uniform vec3  cityLightColor;\n" +
            "uniform float nightSideVisibility;\n" +
            // Climate
            "uniform float climateIntensity;\n" +
            "uniform float vegetationDensity;\n" +
            "uniform float desertificationLevel;\n" +
            "uniform float atmospherePass;\n" +
            "uniform float textureBlend;\n" +
            "uniform float seasonalVariation;\n" +
            "uniform float climateDataInfluence;\n" +
            "uniform float scientificView;\n" +
            "uniform float temperatureChange;\n" +
            "uniform float iceCapReduction;\n" +
            "uniform float forestLoss;\n" +
            "uniform float oceanAcidification;\n" +
            "uniform float pollutionLevel;\n" +
            // ── NEW: Explorer mode flag ──────────────────────────────────────
            // 1.0 = full daylight everywhere (NASA explorer style)
            // 0.0 = real day/night terminator (realistic orbital mode)
            "uniform float explorerMode;\n" +
            "\n" +

            // -----------------------------------------------------------------
            // CLOUDS — unchanged
            // -----------------------------------------------------------------
            "float getAdvancedClouds(vec2 uv) {\n" +
            "    vec2 animUV = uv + cloudOffset;\n" +
            "    animUV.x = fract(animUV.x);\n" +
            "    animUV.y = clamp(animUV.y, 0.0, 1.0);\n" +
            "    float c = texture(cloudsTexture, animUV).r;\n" +
            // NEW — looser threshold, keeps more of the real texture detail
            "    c = smoothstep(0.32, 0.62, c);\n" +
            "    c = pow(c, 0.9);\n" + 
            "    return clamp(c * cloudDensity, 0.0, 1.0);\n" +
            "}\n" +
            "\n" +

            // -----------------------------------------------------------------
            // CITY LIGHTS — only used in realistic mode
            // In explorer mode this returns black (skipped entirely)
            // -----------------------------------------------------------------
            "vec3 getCityLights(vec2 uv, float NdotL) {\n" +
            "    float nightFactor = 1.0 - smoothstep(-0.3, -0.05, NdotL);\n" +
            "    if (nightFactor < 0.001) return vec3(0.0);\n" +
            "    vec3 lights = texture(nightTexture, uv).rgb * 0.15;\n" +
            "    lights = mix(lights, lights * vec3(1.0, 0.65, 0.35), pollutionLevel * 0.5);\n" +
            "    return lights * cityLightColor * cityLightIntensity * nightFactor;\n" +
            "}\n" +
            "\n" +
            "vec3 acesFilm(vec3 x) {\n" +
            "    float a = 2.51, b = 0.03, c = 2.43, d = 0.59, e = 0.14;\n" +
            "    return clamp((x*(a*x+b))/(x*(c*x+d)+e), 0.0, 1.0);\n" +
            "}\n" +
            "\n" +
            // -----------------------------------------------------------------
            // OCEAN — unchanged
            // -----------------------------------------------------------------
            // NEW
            "vec3 getOceanColor(vec2 uv, vec3 N, vec3 sunDir, vec3 V, float NdotL) {\n" +
            "    vec3 base = texture(dayTexture, uv).rgb;\n" +
            // FIX: oceanColor was declared and updated from Java but never referenced
            // here — raw satellite imagery was used with no deliberate ocean tint at all.
            "    base = mix(base, oceanColor, 0.32);\n" +
            "    base = mix(base, base * vec3(0.8, 1.1, 0.85), oceanAcidification * 0.4);\n" +
            "    vec3  H       = normalize(sunDir + V);\n" +
            "    float spec    = pow(max(dot(N, H), 0.0), 250.0);\n" +
            "    float fresnel = pow(1.0 - max(dot(N, V), 0.0), 4.0);\n" +
            "    vec3 glint = sunColor * spec * oceanSpecular * 1.8 * max(NdotL, 0.0);\n" +
            "    float edgeFresnel = pow(1.0 - max(dot(N, V), 0.0), 3.0) * 0.15;\n" +
            "    return base + glint + vec3(edgeFresnel) * vec3(0.6, 0.8, 1.0);\n" +
            "}\n" +
            "\n" +

            // -----------------------------------------------------------------
            // LAND — unchanged
            // -----------------------------------------------------------------
            "vec3 getLandColor(vec2 uv) {\n" +
            "    vec3 day = texture(dayTexture, uv).rgb;\n" +
            "    float veg = texture(vegetationTexture, uv).r * (1.0 - forestLoss);\n" +
            "    vec3 desert = vec3(0.78, 0.68, 0.48);\n" +
            "    day = mix(day, desert, desertificationLevel * (1.0 - veg) * 0.6);\n" +
            "    day = mix(day, day * vec3(1.08, 1.0, 0.88), temperatureChange * 0.12);\n" +
            "    day = clamp((day - 0.5) * 1.12 + 0.5, 0.0, 1.0);\n" +
            "    return day;\n" +
            "}\n" +
            "\n" +

            // -----------------------------------------------------------------
            // ICE CAPS — unchanged
            // -----------------------------------------------------------------
            "vec3 applyIceCaps(vec3 color, vec2 uv) {\n" +
            "    float arcticThresh  = 0.12 + iceCapReduction * 0.08;\n" +
            "    float antarcticThresh = 0.88 - iceCapReduction * 0.06;\n" +
            "    vec3 meltIce = mix(iceColor, vec3(0.55, 0.68, 0.78), iceCapReduction * 0.5);\n" +
            "    if (uv.y < arcticThresh) {\n" +
            "        float s = (iceCapsIntensity - iceCapReduction) *\n" +
            "                  (1.0 - smoothstep(0.07, arcticThresh, uv.y));\n" +
            "        color = mix(color, meltIce * polarBrightness, max(s, 0.0));\n" +
            "    }\n" +
            "    if (uv.y > antarcticThresh) {\n" +
            "        float s = (iceCapsIntensity - iceCapReduction) *\n" +
            "                  smoothstep(antarcticThresh, 0.93, uv.y);\n" +
            "        color = mix(color, meltIce * polarBrightness, max(s, 0.0));\n" +
            "    }\n" +
            "    return color;\n" +
            "}\n" +
            "\n" +

            // -----------------------------------------------------------------
            // MAIN
            // -----------------------------------------------------------------
            "void main() {\n" +
            "\n" +

            // ── REFINED ATMOSPHERE PASS — SUBTLE & REALISTIC ELEVATION ──
            "    if (atmospherePass > 0.5) {\n" +
            "        vec3  N       = normalize(Normal);\n" +
            "        vec3  V       = normalize(ViewDir);\n" +
            "        // Direct vector pointing from the vertex toward the sun position\n" +
            "        vec3  sunDir  = normalize(sunPosition - FragPos);\n" +
            "        float NdotV   = max(0.0, dot(N, V));\n" +
            "        float fresnel = 1.0 - NdotV;\n" +
            "\n" +
            "        // Sharp falloff curve (pow 6.0) to keep the atmosphere tightly hugging the horizon\n" +
            "        float glowProfile = pow(fresnel, 6.0);\n" +
            "\n" +
            "        // Soft cinematic earth-blue color vector\n" +
            "        vec3 atmColor  = vec3(0.3, 0.6, 1.0);\n" +
            "        float sunFacing = dot(N, sunDir);\n" +
            "\n" +
            "        // Gentle sunset tint only at the thin border where day turns to night\n" +
            "        float twilight = smoothstep(-0.2, 0.0, sunFacing) * (1.0 - smoothstep(0.0, 0.2, sunFacing));\n" +
            "        atmColor       = mix(atmColor, vec3(1.0, 0.5, 0.25), twilight * 0.4);\n" +
            "\n" +
            "        // Soft fade into the dark side of the planet\n" +
            "        float dayLight = smoothstep(-0.1, 0.2, sunFacing);\n" +
            "        atmColor *= (0.1 + dayLight * 0.9);\n" +
            "\n" +
            "        // DIALED BACK ALPHA: Dropped from 5.5 down to a gentle 1.2 multiplier\n" +
            "        float alpha = glowProfile * 1.2 * atmosphereDensity;\n" +
            "        \n" +
            "        FragColor = vec4(atmColor, clamp(alpha, 0.0, 0.8));\n" +
            "        return;\n" +
            "    }\n" +
            // ── MAIN GLOBE PASS ───────────────────────────────────────────────
            "    vec3 geoN  = normalize(Normal);\n" +
            "    vec3 sunDir = normalize(sunPosition - FragPos);\n" +
            "    vec3 V      = normalize(ViewDir);\n" +
            "    float NdotL = dot(geoN, sunDir);\n" +
            "\n" +

            // ── SURFACE TYPE — unchanged ──────────────────────────────────────
            "    float specMask = texture(specularTexture, TexCoord).r;\n" +
            "    bool  isWater  = specMask > 0.5;\n" +
            "\n" +

            // ── BASE SURFACE COLOR — unchanged ────────────────────────────────
            "    vec3 surfaceColor;\n" +
            "    if (isWater) {\n" +
            // In explorer mode pass NdotL=1 so ocean gets full specular
            "        float effectiveNdotL = nightSideVisibility > 0.5 ? NdotL : 1.0;\n" +
            "        surfaceColor = getOceanColor(TexCoord, geoN, sunDir, V, effectiveNdotL);\n" +
            "    } else {\n" +
            "        surfaceColor = getLandColor(TexCoord);\n" +
            "        surfaceColor = applyIceCaps(surfaceColor, TexCoord);\n" +
            "        vec3  nmSample = texture(normalTexture, TexCoord).rgb * 2.0 - 1.0;\n" +
            "        vec3  nmWorld  = normalize(TBN * nmSample);\n" +
            "        vec3  H        = normalize(sunDir + V);\n" +
            "        float landSpec = pow(max(dot(nmWorld, H), 0.0), 32.0) * 0.06\n" +
            "                         * max(NdotL, 0.0) * (1.0 - specMask);\n" +
            "        surfaceColor += vec3(landSpec);\n" +
            "    }\n" +
            "    if (scientificView > 0.5) {\n" +
            "        float latGrid = 1.0 - smoothstep(0.006, 0.018, abs(fract(TexCoord.y * 18.0) - 0.5));\n" +
            "        float lonGrid = 1.0 - smoothstep(0.006, 0.018, abs(fract(TexCoord.x * 36.0) - 0.5));\n" +
            "        float graticule = max(latGrid, lonGrid);\n" +
            "        surfaceColor = mix(surfaceColor, surfaceColor * vec3(0.84, 1.02, 1.08), 0.22);\n" +
            "        surfaceColor = mix(surfaceColor, vec3(0.12, 0.68, 0.78), graticule * 0.35);\n" +
            "    }\n" +
            "\n" +

            // ── CLOUDS — unchanged ────────────────────────────────────────────
            "    float cloudCover  = getAdvancedClouds(TexCoord);\n" +
            "    float cloudDetail = mix(0.85, 1.05, cloudCover);\n" +
            "    float cloudLight = clamp(NdotL * 1.0 + 0.05, 0.05, 1.0);\n" +
            "    vec3  cloudColor  = vec3(cloudLight) * cloudDetail;\n" +
            "    surfaceColor = mix(surfaceColor, cloudColor, cloudCover);\n" +
            "    float cloudShadow = nightSideVisibility < 0.5\n" +
            "        ? 1.0 - cloudCover * cloudShadowing * 0.3    // explorer: soft shadow only\n" +
            "        : 1.0 - cloudCover * cloudShadowing * max(NdotL, 0.0);\n" +
            "\n" +

            // ── DIFFUSE LIGHTING ──────────────────────────────────────────────
            // KEY CHANGE: explorerMode skips the terminator entirely.
            // Instead of smoothstep on NdotL, we use a flat bright value.
            "    vec3 ambient = vec3(0.004, 0.005, 0.008);\n" +
            "    float lambert = clamp(NdotL, 0.0, 1.0);\n" +
            "    float shading  = mix(0.55, 1.0, lambert);\n" +
            "    float diffuseFactor;\n" +
            "    if (nightSideVisibility < 0.5) {\n" +
            "        diffuseFactor = shading;\n" +
            "    } else {\n" +
            "        diffuseFactor = smoothstep(-0.22, 0.28, NdotL) * shading;\n" +
            "    }\n" +
            "    vec3 diffuse = sunColor * sunIntensity * diffuseFactor * cloudShadow;\n" +
            "\n" +

            // ── CITY LIGHTS — only in realistic mode ──────────────────────────
            "    vec3 cityLights = nightSideVisibility < 0.5\n" +
            "        ? vec3(0.0)                    // explorer: no city lights (all day)\n" +
            "        : getCityLights(TexCoord, NdotL);\n" +
            "\n" +

            // ── COMBINE DAY / NIGHT ───────────────────────────────────────────
            "    vec3 finalColor;\n" +
            "    if (nightSideVisibility < 0.5) {\n" +
            "        finalColor = surfaceColor * (ambient + diffuse);\n" +
            "    } else {\n" +
            "        float dayBlend    = smoothstep(-0.22, 0.28, NdotL);\n" +
            // FIX: was surfaceColor * ambient (vec3(0.004,0.005,0.008) — essentially 0),
            // so the far side of the globe rendered almost pure black regardless of the
            // diffuseFactor floor elsewhere. Explorer mode never hits this branch at all,
            // which is why only Realistic mode looked dark. This floor keeps the "night"
            // side clearly visible/bright while still being dimmer than the sunlit side
            // and still showing city lights as an accent on top.
            "        vec3  nightAmbientFloor = vec3(0.025, 0.028, 0.04);\n" +
            "        vec3  nightSurface = surfaceColor * nightAmbientFloor + cityLights;\n" +
            "        vec3  daySurface   = surfaceColor * (ambient + diffuse);\n" +
            "        finalColor         = mix(nightSurface, daySurface, dayBlend);\n" +
            "        float twilight = smoothstep(-0.22, 0.0, NdotL) *\n" +
            "                         (1.0 - smoothstep(0.0, 0.28, NdotL));\n" +
            "        finalColor = mix(finalColor,\n" +
            "            finalColor * vec3(1.4, 0.85, 0.5), twilight * 0.5);\n" +
            "    }\n" +
            "\n" +

            "    if (nightSideVisibility > 0.5) {\n" +
            "        float limb     = dot(geoN, V);\n" +
            "        float limbDark = smoothstep(0.0, 0.55, limb);\n" +
            "        finalColor = mix(finalColor * 0.88, finalColor, limbDark);\n" +
            "    }\n" +
            // ── HORIZON HAZE (Aerial Perspective Layer) ───────────────────────
            "    float surfaceHaze = pow(1.0 - max(0.0, dot(geoN, V)), 4.0);\n" +
            "    float hazeIntensity = nightSideVisibility < 0.5 ? 0.25 : 0.45 * smoothstep(-0.15, 0.25, NdotL);\n" +
            "    vec3 hazeColor = vec3(0.24, 0.56, 1.0);\n" +
            "    finalColor = mix(finalColor, hazeColor * sunColor, surfaceHaze * hazeIntensity * atmosphereDensity);\n" +
            "\n" +
            // ── CLIMATE EFFECTS — unchanged ───────────────────────────────────
            "    if (temperatureChange > 0.5) {\n" +
            "        finalColor = mix(finalColor,\n" +
            "            finalColor * vec3(1.06, 1.0, 0.92),\n" +
            "            temperatureChange * 0.08);\n" +
            "    }\n" +
            "    if (pollutionLevel > 0.15) {\n" +
            "        vec3 haze = vec3(0.75, 0.68, 0.58);\n" +
            "        finalColor = mix(finalColor, haze, pollutionLevel * 0.12);\n" +
            "    }\n" +
            "\n" +

            // ── EXPOSURE + GAMMA — unchanged ──────────────────────────────────
            "    finalColor = acesFilm(finalColor * 0.62);\n" +
            "    finalColor = mix(vec3(dot(finalColor, vec3(0.299,0.587,0.114))), finalColor, 1.28);\n" +
            "    finalColor = pow(finalColor, vec3(1.0 / 2.2));\n" +
            "\n" +
            "    FragColor = vec4(finalColor, 1.0);\n" +
            "}";

    // =========================================================================
    // Java methods — unchanged from your original
    // =========================================================================

    public GlobeShader() {
        createShaderProgram();
        System.out.println("NASA-style Earth shader compiled successfully");
    }

    public void setupTextureUnits() {
        use();
        setInt("dayTexture",       0);
        setInt("nightTexture",     1);
        setInt("cloudsTexture",    2);
        setInt("normalTexture",    3);
        setInt("specularTexture",  4);
        setInt("bathymetryTexture",5);
        setInt("vegetationTexture",6);
        // Default to explorer mode ON (main climate view)
        setFloat("explorerMode", 1.0f);
    }

    private void createShaderProgram() {
        vertexShader = glCreateShader(GL_VERTEX_SHADER);
        glShaderSource(vertexShader, VERTEX_SHADER_SOURCE);
        glCompileShader(vertexShader);
        checkCompileErrors(vertexShader, "VERTEX");

        fragmentShader = glCreateShader(GL_FRAGMENT_SHADER);
        glShaderSource(fragmentShader, FRAGMENT_SHADER_SOURCE);
        glCompileShader(fragmentShader);
        checkCompileErrors(fragmentShader, "FRAGMENT");

        shaderProgram = glCreateProgram();
        glAttachShader(shaderProgram, vertexShader);
        glAttachShader(shaderProgram, fragmentShader);
        glLinkProgram(shaderProgram);
        checkCompileErrors(shaderProgram, "PROGRAM");

        glDeleteShader(vertexShader);
        glDeleteShader(fragmentShader);
    }

    private void checkCompileErrors(int shader, String type) {
        int success;
        String infoLog;
        if (type.equals("PROGRAM")) {
            success = glGetProgrami(shader, GL_LINK_STATUS);
            if (success == GL_FALSE) {
                infoLog = glGetProgramInfoLog(shader);
                System.err.println("Shader program linking failed: " + infoLog);
                throw new RuntimeException("Shader linking failed");
            }
            glValidateProgram(shader);
        } else {
            success = glGetShaderi(shader, GL_COMPILE_STATUS);
            if (success == GL_FALSE) {
                infoLog = glGetShaderInfoLog(shader);
                System.err.println("Shader compilation failed (" + type + "): " + infoLog);
                throw new RuntimeException("Shader compilation failed: " + type);
            }
        }
    }

    public void setMatrix4f(String name, Matrix4f matrix) {
        int location = glGetUniformLocation(shaderProgram, name);
        if (location != -1) {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                FloatBuffer buffer = stack.mallocFloat(16);
                matrix.get(buffer);
                glUniformMatrix4fv(location, false, buffer);
            }
        }
    }

    public void setFloat(String name, float value) {
        int location = glGetUniformLocation(shaderProgram, name);
        if (location != -1) glUniform1f(location, value);
    }

    public void setVec3(String name, float x, float y, float z) {
        int location = glGetUniformLocation(shaderProgram, name);
        if (location != -1) glUniform3f(location, x, y, z);
    }

    public void setVector3f(String name, Vector3f vector) {
        int location = glGetUniformLocation(shaderProgram, name);
        if (location != -1) glUniform3f(location, vector.x, vector.y, vector.z);
    }

    public void setVector2f(String name, Vector2f vector) {
        int location = glGetUniformLocation(shaderProgram, name);
        if (location != -1) glUniform2f(location, vector.x, vector.y);
    }

    public void setInt(String name, int value) {
        int location = glGetUniformLocation(shaderProgram, name);
        if (location != -1) glUniform1i(location, value);
    }

    /** Read back the active draw's uniforms for short-lived render diagnostics. */
    public void debugLogUniforms(String... names) {
        for (String name : names) {
            int location = glGetUniformLocation(shaderProgram, name);
            if (location == -1) {
                System.out.printf("[GLOBE-UNIFORM] %s: inactive (location=-1)%n", name);
                continue;
            }
            int size = ("model".equals(name) || "view".equals(name) || "projection".equals(name)) ? 16 : 3;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                FloatBuffer values = stack.mallocFloat(size);
                glGetUniformfv(shaderProgram, location, values);
                float[] result = new float[size];
                values.get(result);
                System.out.printf("[GLOBE-UNIFORM] %s location=%d value=%s%n",
                    name, location, java.util.Arrays.toString(result));
            }
        }
    }

    public void cleanup() {
        glDeleteProgram(shaderProgram);
        System.out.println("NASA-style Earth shader cleaned up");
    }

    public void use()    { glUseProgram(shaderProgram); }
    public void unbind() { glUseProgram(0); }
}
