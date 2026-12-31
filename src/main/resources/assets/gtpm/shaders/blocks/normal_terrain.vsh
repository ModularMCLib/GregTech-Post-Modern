#version 330 core

#import <sodium:include/chunk_vertex.glsl>
#import <sodium:include/chunk_matrices.glsl>
#import <sodium:include/fog.glsl>

uniform sampler2D u_LightTex;
uniform vec3 u_RegionOffset;
uniform vec2 u_TexCoordShrink;
uniform int u_FogShape;

out vec3 worldPosition;
out vec2 texCoord;
out vec2 lighting;
out vec4 vertexColor;
out float distanceToCamera;
flat out uint material;

void main() {
    _vert_init();
    // 区段号由 Sodium 的 LocalSectionIndex 打包。保留压缩坐标、纹理收缩和光照图采样。
    uvec3 section = (uvec3(_draw_id) >> uvec3(5, 0, 2)) & uvec3(7, 3, 7);
    worldPosition = _vert_position + (u_RegionOffset + vec3(section) * 16.0);
    gl_Position = u_ProjectionMatrix * u_ModelViewMatrix * vec4(worldPosition, 1.0);
    vec4 light = texture(u_LightTex, _vert_tex_light_coord);
    vertexColor = _vert_color * light;
    lighting = vec2((_vert_tex_light_coord.y * 256.0 - 8.0) / 240.0, dot(light.rgb, vec3(0.2126, 0.7152, 0.0722)));
    texCoord = _vert_tex_diffuse_coord_bias * u_TexCoordShrink + _vert_tex_diffuse_coord;
    distanceToCamera = getFragDistance(u_FogShape, worldPosition);
    material = _material_params;
}
