#version 330 core

layout (location = 0) in vec3 position;
layout (location = 1) in vec4 color;
layout (location = 2) in float size;

out vec4 particleColor;

uniform mat4 viewProjection;

void main() {
    gl_Position = viewProjection * vec4(position, 1.0);
    gl_PointSize = size * 100.0; // The shader handles point size directly
    particleColor = color;
}