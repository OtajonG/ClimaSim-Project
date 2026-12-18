#version 330 core
in vec3 vWorldPos;
in vec3 vNormal;
out vec4 FragColor;

uniform vec3 viewPos;
uniform float time;

void main() {
    vec3 viewDir = normalize(viewPos - vWorldPos);
    float grazing = 1.0 - abs(dot(viewDir, normalize(vNormal)));
    vec3 rimGlow = vec3(0.55, 0.65, 1.0) * pow(clamp(grazing, 0.0, 1.0), 5.0) * 0.6;
    FragColor = vec4(rimGlow, 1.0);
}
