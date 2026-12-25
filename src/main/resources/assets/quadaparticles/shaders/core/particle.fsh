#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:oit.glsl>
#ifdef SOFT
#include <minecraft:oit_common.glsl>

uniform sampler2D WorldDepth;
#endif

uniform sampler2D Sampler0;

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec2 texCoord0;
layout(location = 3) in vec4 vertexColor;

#ifndef OIT_ALPHA_ONLY
layout(location = 0) out vec4 fragColor;
#endif

void main() {
    vec4 color = texture(Sampler0, texCoord0) * vertexColor * ColorModulator;
    #ifdef SOFT
    float behind = deviceToLinearDepth(texelFetch(WorldDepth, ivec2(gl_FragCoord.xy), 0).r);
    color.a *= clamp((behind - deviceToLinearDepth(gl_FragCoord.z)) / -TextureMat[3].z, 0.0, 1.0);
    #endif
    // 바닐라 기준 0.1 로 자르면 번지는 빛의 가장자리가 끊긴다
    if (color.a < 0.002) {
        discard;
    }
    #ifdef ADD
    // 안개는 빛을 가리기만 한다 - 바닐라처럼 안개 색을 섞으면 그 색이 화면에 더해진다
    float fog = total_fog_value(sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd);
    color.a *= 1.0 - fog * FogColor.a;
    #else
    color = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
    #endif

    #ifdef OIT_ALPHA_ONLY
    executeAlphaOnlyPhase(gl_FragCoord.z, color.a);
    #else
    #ifdef OIT_ACCUMULATE
    color = sampleColorForAccumulation(color);
    #endif
    fragColor = color;
    #endif
}
