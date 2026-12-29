#version 330
#extension GL_ARB_separate_shader_objects : require

// Aqualis motion blur for 26.3: smears the picture along the way the camera turned this frame.
// ColorModulator.xy = blur length and direction (in screen UV), .w = how many samples.

#include <minecraft:dynamictransforms.glsl>

uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

void main() {
    vec2 d = ColorModulator.xy;
    int n = int(ColorModulator.w);
    vec3 sum = vec3(0.0);
    float total = 0.0;
    for (int i = 0; i < 16; i++) {
        if (i >= n) break;
        float t = float(i) / float(n - 1) - 0.5;
        float w = 1.0 - abs(t);
        sum += texture(InSampler, clamp(texCoord + d * t, vec2(0.0), vec2(1.0))).rgb * w;
        total += w;
    }
    fragColor = vec4(sum / total, 1.0);
}
