#version 330 core

#import <sodium:include/chunk_material.glsl>
#import <sodium:include/fog.glsl>
#import <gtpm:include/block_relief.glsl>

uniform sampler2D u_BlockTex;
uniform vec4 u_FogColor;
uniform float u_FogStart;
uniform float u_FogEnd;

in vec3 worldPosition;
in vec2 texCoord;
in vec2 lighting;
in vec4 vertexColor;
in float distanceToCamera;
flat in uint material;

out vec4 fragColor;

void main() {
    float bias = _material_use_mips(material) ? 0.0 : -float(MAX_TEXTURE_LOD_BIAS);
    vec4 color = texture(u_BlockTex, texCoord, bias) * vertexColor;
#ifndef USE_FRAGMENT_DISCARD
    // 透明批次保持原有顺序。未标记的面直接走 Sodium 的颜色和雾，不读取法线图集。
    if ((material & 128u) == 0u) {
        fragColor = _linearFog(color, distanceToCamera, u_FogColor, u_FogStart, u_FogEnd);
        return;
    }
#endif
    color = blockRelief(color, vertexColor.a, worldPosition, texCoord, lighting, bias,
                        int((material >> 3u) & 15u), vec2(textureSize(u_BlockTex, 0)));
#ifdef USE_FRAGMENT_DISCARD
    if (color.a < _material_alpha_cutoff(material)) discard;
#endif
    fragColor = _linearFog(color, distanceToCamera, u_FogColor, u_FogStart, u_FogEnd);
}
