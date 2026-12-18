#version 330 core
layout(location = 0) in vec2 aNdc;
out vec2 vNdc;

void main() {
    vNdc = aNdc;
    gl_Position = vec4(aNdc, 0.0, 1.0);
}
