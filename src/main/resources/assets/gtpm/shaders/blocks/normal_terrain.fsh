#version 330 core

#import <sodium:include/chunk_material.glsl>
#import <sodium:include/globals.glsl>
#import <sodium:include/fog.glsl>
#import <gtpm:include/terrain_sampling.glsl>
#import <gtpm:include/block_relief.glsl>

uniform sampler2D u_BlockTex;

in vec3 worldPosition;
in vec2 texCoord;
in vec2 lighting;
in vec4 vertexColor;
in vec2 fogDistance;
in float visibility;
flat in uint material;

out vec4 fragColor;

void main() {
    vec4 color = terrainSample(u_BlockTex, texCoord, u_TexelSize, u_UseRGSS) * vertexColor;
#ifndef USE_FRAGMENT_DISCARD
    // Only the marked faces in a mixed translucent region have a material.
    if ((material & 128u) != 0u)
#endif
    {
        float bias = _material_use_mips(material) ? 0.0 : -16.0;
        color = blockRelief(u_BlockTex, color, vertexColor, worldPosition, texCoord, lighting, bias,
                            int((material >> 3u) & 15u));
    }
    if (color.a < _material_alpha_cutoff(material)) discard;
    fragColor = _linearFog(color, fogDistance, u_FogColor, u_EnvironmentFog, u_RenderFog, visibility);
}
