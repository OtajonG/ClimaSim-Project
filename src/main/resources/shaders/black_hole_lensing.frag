#version 330 core
in vec2 vNdc;
out vec4 FragColor;

uniform vec2 centerNdc;
uniform float shadowRadius;
uniform float viewportAspect;
uniform float diskInnerScale;
uniform float time;
uniform sampler2D sceneColor;

float hash2DScalar(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float valueNoise2D(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash2DScalar(i), hash2DScalar(i + vec2(1.0, 0.0)), f.x),
               mix(hash2DScalar(i + vec2(0.0, 1.0)), hash2DScalar(i + vec2(1.0, 1.0)), f.x), f.y);
}

float fbm(vec2 p) {
    float sum = 0.0;
    float amplitude = 0.5;
    for (int octave = 0; octave < 3; ++octave) {
        sum += amplitude * valueNoise2D(p);
        p = mat2(1.6, -1.2, 1.2, 1.6) * p + vec2(11.7, 5.3);
        amplitude *= 0.5;
    }
    return sum;
}

void main() {
    // Coordinates use viewport NDC and are aspect-corrected around the projected hole.
    vec2 p = (vNdc - centerNdc) * vec2(viewportAspect, 1.0);
    float radius = length(p);
    float safeShadow = max(shadowRadius, 1.0e-6);
    float radialRatio = radius / safeShadow;
    vec2 radialDir = radius > 1.0e-6 ? p / radius : vec2(0.0, 1.0);

    // Distort and mildly magnify the captured sky/scene only in the outer halo.
    vec2 uv = vNdc * 0.5 + 0.5;
    float haloMask = smoothstep(1.55, 1.9, radialRatio)
        * (1.0 - smoothstep(2.9, 3.7, radialRatio));
    float deflection = safeShadow * 0.14 * haloMask / max(radialRatio, 1.0);
    vec2 sourceP = p - radialDir * deflection;
    vec2 sourceNdc = centerNdc + vec2(sourceP.x / viewportAspect, sourceP.y);
    vec3 background = texture(sceneColor, clamp(uv, vec2(0.0), vec2(1.0))).rgb;
    vec3 bentBackground = background;
    if (haloMask > 0.001) {
        bentBackground = texture(sceneColor,
            clamp(sourceNdc * 0.5 + 0.5, vec2(0.0), vec2(1.0))).rgb;
    }
    vec3 color = mix(background, bentBackground, haloMask * 0.82)
        + bentBackground * haloMask * 0.08;

    // A fine photon ring with only a weak, wider corona.
    float ringWidth = max(safeShadow * 0.014, 1.0e-6);
    float ringDelta = (radius - safeShadow * 1.055) / ringWidth;
    float photonCore = exp(-0.5 * ringDelta * ringDelta);
    float coronaDelta = (radius - safeShadow * 1.055) / max(safeShadow * 0.075, 1.0e-6);
    float photonCorona = exp(-0.5 * coronaDelta * coronaDelta) * 0.14;

    // Turbulent plasma arcs sit at the disk inner edge, reaching the equatorial
    // disk at both horizontal endpoints instead of fading out into detached blobs.
    float angle = radius > 1.0e-6 ? atan(p.y, p.x) : 0.0;
    vec2 polar = vec2(cos(angle), sin(angle));
    float plasmaNoise = 0.35;
    if (abs(radialRatio - diskInnerScale) < 0.24) {
        plasmaNoise = fbm(polar * 5.0 + vec2(time * 0.17, -time * 0.11));
    }
    float radialWobble = 0.018 * sin(angle * 9.0 - time * 1.7)
        + 0.010 * sin(angle * 23.0 + time * 2.4)
        + (plasmaNoise - 0.35) * 0.035;
    float archRadius = diskInnerScale + radialWobble;
    float archWidth = max(safeShadow * 0.046, 1.0e-6);
    float archDelta = (radialRatio - archRadius) * safeShadow / archWidth;
    float archCore = exp(-0.5 * archDelta * archDelta);
    float archCorona = exp(-0.5 * archDelta * archDelta / 8.0) * 0.16;
    float verticalFraction = abs(p.y) / max(radius, 1.0e-6);
    float endpointBlend = mix(0.42, 1.0, smoothstep(0.0, 0.8, verticalFraction));
    float filament = 0.72 + 0.28 * sin(angle * 31.0 - time * 2.8 + plasmaNoise * 8.0);
    float lensedArch = (archCore * filament + archCorona) * endpointBlend;

    float approachingSide = clamp(-p.x / max(radius, 1.0e-6), -1.0, 1.0);
    float beaming = clamp(1.0 + 0.75 * approachingSide, 0.25, 1.75);
    vec3 redshifted = vec3(0.62, 0.055, 0.018);
    vec3 warm = vec3(1.0, 0.53, 0.20);
    vec3 blueWhite = vec3(0.78, 0.91, 1.0);
    vec3 plasmaColor = mix(redshifted, warm, smoothstep(-0.25, 0.45, approachingSide));
    plasmaColor = mix(plasmaColor, blueWhite, smoothstep(0.25, 1.0, approachingSide) * 0.72);
    vec3 ringColor = mix(vec3(0.88, 0.35, 0.10), vec3(1.0, 0.88, 0.72),
                         smoothstep(-0.2, 0.9, approachingSide));
    color += ringColor * (photonCore * 0.85 + photonCorona * 0.48);
    color += plasmaColor * lensedArch * beaming * (0.72 + 0.28 * plasmaNoise);
    FragColor = vec4(color, 1.0);
}
