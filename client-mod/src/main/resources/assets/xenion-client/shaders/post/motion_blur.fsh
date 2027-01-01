#version 330

uniform sampler2D InSampler;

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

in vec2 texCoord;

out vec4 fragColor;

// Fenix motion blur, step 1: a small picture smeared along the turn (ColorModulator.xy, in parts of the screen).
void main() {
    vec2 d = ColorModulator.xy;
    vec3 sum = (texture(InSampler, texCoord - d * 0.0714).rgb + texture(InSampler, texCoord + d * 0.0714).rgb) * 0.1625
             + (texture(InSampler, texCoord - d * 0.2143).rgb + texture(InSampler, texCoord + d * 0.2143).rgb) * 0.1375
             + (texture(InSampler, texCoord - d * 0.3571).rgb + texture(InSampler, texCoord + d * 0.3571).rgb) * 0.1125
             + (texture(InSampler, texCoord - d * 0.5).rgb + texture(InSampler, texCoord + d * 0.5).rgb) * 0.0875;
    fragColor = vec4(sum, 1.0);
}
