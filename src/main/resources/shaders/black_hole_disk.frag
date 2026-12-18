#version 330 core
in vec2 vUV;
in vec3 vWorldPos;
in vec3 vNormal;
out vec4 FragColor;

uniform float time;
uniform float diskRotSpeed;
uniform float glowBoost;
uniform float turbAmount;
uniform vec3 diskCenter;
uniform vec3 viewPos;

vec3 blackbody(float t) {
    if (t < 0.25) {
        float k = t / 0.25;
        return vec3(0.65 + k * 0.35, 0.08 + k * 0.22, 0.0);
    }
    if (t < 0.5) {
        float k = (t - 0.25) / 0.25;
        return vec3(1.0, 0.30 + k * 0.40, 0.0 + k * 0.05);
    }
    if (t < 0.75) {
        float k = (t - 0.5) / 0.25;
        return vec3(1.0, 0.70 + k * 0.30, 0.05 + k * 0.55);
    }
    float k = (t - 0.75) / 0.25;
    return vec3(1.0, 1.0 - k * 0.05, 0.6 + k * 0.4);
}

float hash2DScalar(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float valueNoise2D(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash2DScalar(i);
    float b = hash2DScalar(i + vec2(1.0, 0.0));
    float c = hash2DScalar(i + vec2(0.0, 1.0));
    float d = hash2DScalar(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbm(vec2 p) {
    float value = 0.0;
    float amplitude = 0.5;
    mat2 turn = mat2(1.6, -1.2, 1.2, 1.6);
    for (int octave = 0; octave < 4; ++octave) {
        value += amplitude * valueNoise2D(p);
        p = turn * p + vec2(17.1, 9.2);
        amplitude *= 0.5;
    }
    return value;
}

void main() {
    float radial = clamp(vUV.x, 0.0, 1.0);
    float angle = vUV.y * 6.28318530718;
    float spiralPhase = angle - log(max(radial, 0.025)) * 2.4;
    vec2 plasmaUv = vec2(
        radial * 26.0 + cos(spiralPhase) * 2.4,
        radial * 9.0 + sin(spiralPhase) * 2.4);
    float turbulenceNoise = fbm(plasmaUv + vec2(-time * 0.10, time * 0.16));
    float filament = sin(spiralPhase * 11.0 - radial * 38.0 + turbulenceNoise * 5.0 - time * 1.7);
    float concentricBand = sin(radial * 62.0 - time * 1.4 + turbulenceNoise * 3.4);
    float plasma = clamp(0.74 + (turbulenceNoise - 0.5) * 0.8
        + 0.18 * filament + 0.12 * concentricBand, 0.28, 1.5);

    float temperature = pow(clamp(1.0 - radial, 0.0, 1.0), 0.68);
    temperature = clamp(temperature + 0.035 * concentricBand, 0.0, 1.0);
    vec3 baseColor = blackbody(temperature);

    vec3 fromCenter = vWorldPos - diskCenter;
    float distanceFromCenter = max(length(fromCenter), 1.0e-5);
    vec3 radialDir = fromCenter / distanceFromCenter;
    vec3 tangent = normalize(cross(normalize(vNormal), radialDir)) * sign(diskRotSpeed);
    vec3 toCamera = normalize(viewPos - vWorldPos);
    float lineOfSight = clamp(dot(tangent, toCamera), -1.0, 1.0);
    const float orbitalBeta = 0.48;
    float gamma = inversesqrt(1.0 - orbitalBeta * orbitalBeta);
    float doppler = 1.0 / (gamma * (1.0 - orbitalBeta * lineOfSight));
    float beaming = clamp(doppler * doppler, 0.22, 2.1);
    vec3 redshifted = mix(baseColor, vec3(0.48, 0.025, 0.012), smoothstep(0.0, 0.85, -lineOfSight) * 0.78);
    vec3 beamedColor = mix(redshifted, vec3(0.78, 0.90, 1.0), smoothstep(0.08, 0.8, lineOfSight) * 0.72);

    float innerFade = smoothstep(0.0, 0.025, radial);
    float outerFade = 1.0 - smoothstep(0.94, 1.0, radial);
    float edgeFade = innerFade * outerFade;
    float brightness = plasma * beaming;
    vec3 color = beamedColor * brightness * 2.0 * glowBoost;
    float alpha = edgeFade * clamp(0.48 + plasma * 0.28, 0.0, 0.92) * glowBoost;
    FragColor = vec4(color, alpha);
}
