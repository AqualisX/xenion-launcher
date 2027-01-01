#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

// Fenix motion blur, step 1: a small picture smeared along the turn (ColorModulator.xy, in parts of the screen).
void main() {
    vec2 d = ColorModulator.xy;
    vec3 sum = (texture(InSampler, texCoord - d * 0.0714).rgb + texture(InSampler, texCoord + d * 0.0714).rgb) * 0.1625
             + (texture(InSampler, texCoord - d * 0.2143).rgb + texture(InSampler, texCoord + d * 0.2143).rgb) * 0.1375
             + (texture(InSampler, texCoord - d * 0.3571).rgb + texture(InSampler, texCoord + d * 0.3571).rgb) * 0.1125
             + (texture(InSampler, texCoord - d * 0.5).rgb + texture(InSampler, texCoord + d * 0.5).rgb) * 0.0875;
    fragColor = vec4(sum, 1.0);
}
