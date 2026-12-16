#version 430
#extension GL_ARB_separate_shader_objects : enable
#extension GL_ARB_shading_language_420pack : enable

#include <data/shaders/common.glsl>
#include <data/shaders/app2vertex.glsl>

layout(location = 0) out vec3 skyDirection;

void main() {
    App2VertexUnpacked vertex = getApp2VertexUnpacked();
    vec4 world = g_PrimitiveUniform.worldFromObject * vec4(vertex.position, 1.0);
    vec3 eye = getStereoPassId() == 0u ? g_ViewUniform.eyeCenter0.xyz : g_ViewUniform.eyeCenter1.xyz;
    skyDirection = world.xyz - eye;
    gl_Position = getClipFromWorld() * world;
    postprocessPosition(gl_Position);
}
