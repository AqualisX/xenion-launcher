#version 330

// Aqualis motion blur: smears the picture along the way the camera turned this frame.
// ColorModulator.xy = blur length and direction (in screen UV), .w = how many samples.

uniform sampler2D InSampler;

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

in vec2 texCoord;

out vec4 fragColor;

void main() {
    vec2 d = ColorModulator.xy;
    int n = int(ColorModulator.w);
    vec3 sum = vec3(0.0);
    float total = 0.0;
    for (int i = 0; i < 16; i++) {
        if (i >= n) break;
        float t = float(i) / float(n - 1) - 0.5;
        float w = 1.0 - abs(t);          // the middle counts most: sharp centre, soft trail
        sum += texture(InSampler, clamp(texCoord + d * t, vec2(0.0), vec2(1.0))).rgb * w;
        total += w;
    }
    fragColor = vec4(sum / total, 1.0);
}
