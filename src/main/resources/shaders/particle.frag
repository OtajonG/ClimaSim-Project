#version 330 core

in vec4 particleColor;
out vec4 FragColor;

void main() {
    // Create circular particle shape
    vec2 coord = gl_PointCoord - vec2(0.5);
    float distance = length(coord);
    
    if (distance > 0.5) {
        discard; // Make particle circular
    }
    
    // Smooth edges
    float alpha = 1.0 - smoothstep(0.3, 0.5, distance);
    
    // Add glow effect
    float glow = 1.0 - distance * 2.0;
    
    FragColor = vec4(particleColor.rgb * glow, particleColor.a * alpha);
}