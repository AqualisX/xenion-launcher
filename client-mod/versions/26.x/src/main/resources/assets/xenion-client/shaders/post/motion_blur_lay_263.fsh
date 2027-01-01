#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

// Fenix motion blur, step 2: the smeared picture over the sharp one (ColorModulator.z = how much of it).
void main() {
    fragColor = vec4(texture(InSampler, texCoord).rgb, ColorModulator.z);
}
