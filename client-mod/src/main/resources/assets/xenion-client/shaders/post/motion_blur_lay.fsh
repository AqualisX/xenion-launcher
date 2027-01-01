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

// Fenix motion blur, step 2: the smeared picture over the sharp one (ColorModulator.z = how much of it).
void main() {
    fragColor = vec4(texture(InSampler, texCoord).rgb, ColorModulator.z);
}
