#version 430
#extension GL_ARB_separate_shader_objects : enable
#extension GL_ARB_shading_language_420pack : enable

#include <data/shaders/common.glsl>

// Matches the attribute order in createAmbientBackdrop.
layout(std140, set = 3, binding = 0) uniform MaterialUniform {
    vec4 centers[8]; // Unit direction, inverse squared chord scale
    vec4 colors[8];  // Display-space tint at the peak
    vec4 glowBrightness;
} sky;
layout(location = 0) in vec3 skyDirection;
layout(location = 0) out vec4 outColor;

void main() {
    vec3 ray = normalize(skyDirection);
    vec3 rgb = vec3(0.0);
    for (int i = 0; i < 8; ++i) {
        // One minus the cosine is proportional to squared chord distance.
        float d = max(0.0, 1.0 - dot(ray, sky.centers[i].xyz));
        float k = max(0.0, 1.0 - d * sky.centers[i].w);
        rgb += sky.colors[i].rgb * (k * k * k);
    }

    // Round only once, after mixing. Screen-space interleaved gradient noise
    // preserves fractional code values in the fade and leaves black exactly black.
    float noise = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    vec3 displayRGB = floor(clamp(rgb * sky.glowBrightness.x, 0.0, 1.0) * 255.0 + noise) / 255.0;
    outColor = vec4(srgb_to_linear(displayRGB), 1.0);
}
