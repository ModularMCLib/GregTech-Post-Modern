#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:globals.glsl>
#moj_import <minecraft:chunksection.glsl>
#moj_import <gtpm:terrain_sampling.glsl>
#ifndef EMISSION
#define SURFACE_UBO
#moj_import <gtpm:block_relief.glsl>
#endif

uniform sampler2D Sampler0;

in vec3 worldPosition;
in vec2 texCoord;
in vec2 lighting;
in vec4 vertexColor;
in vec2 fogDistance;
flat in int surface;

out vec4 fragColor;

void main() {
    vec4 color = terrainSample(Sampler0, texCoord, 1.0 / vec2(TextureSize), UseRgss == 1) * vertexColor;
#ifdef EMISSION
    color.a *= ChunkVisibility * (1.0 - total_fog_value(fogDistance.x, fogDistance.y,
            FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd));
    fragColor = color;
#else
    if ((surface & 16) != 0 && SunAndStrength.w > 0.0) {
        color = blockRelief(Sampler0, color, vertexColor, worldPosition, texCoord, lighting, 0.0, surface & 15);
    }
    color.rgb = mix(FogColor.rgb, color.rgb, ChunkVisibility);
#ifdef ALPHA_CUTOUT
    if (color.a < ALPHA_CUTOUT) discard;
#endif
    fragColor = apply_fog(color, fogDistance.x, fogDistance.y, FogEnvironmentalStart, FogEnvironmentalEnd,
            FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
#endif
}
