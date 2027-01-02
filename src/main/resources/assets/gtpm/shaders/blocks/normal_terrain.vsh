#version 330 core

#import <sodium:include/chunk_vertex.glsl>
#import <sodium:include/globals.glsl>
#import <sodium:include/fog.glsl>

uniform sampler2D u_LightTex;
uniform isamplerBuffer u_SectionTimeInfo;
uniform vec3 u_RegionOffset;
uniform int u_CurrentTime;
uniform uint u_RegionID;

out vec3 worldPosition;
out vec2 texCoord;
out vec2 lighting;
out vec4 vertexColor;
out vec2 fogDistance;
out float visibility;
flat out uint material;

void main() {
    _vert_init();
    uvec3 section = (uvec3(_draw_id) >> uvec3(5, 0, 2)) & uvec3(7, 3, 7);
    worldPosition = _vert_position + (u_RegionOffset + vec3(section) * 16.0);
    gl_Position = u_ProjectionMatrix * u_ModelViewMatrix * vec4(worldPosition, 1.0);
    vec4 light = texture(u_LightTex, _vert_tex_light_coord);
    vertexColor = _vert_color * light;
    lighting = vec2((_vert_tex_light_coord.y * 256.0 - 8.0) / 240.0, dot(light.rgb, vec3(0.2126, 0.7152, 0.0722)));
    texCoord = _vert_tex_diffuse_coord_bias * u_TexCoordShrink + _vert_tex_diffuse_coord;
    fogDistance = getFragDistance(worldPosition);
    int start = texelFetch(u_SectionTimeInfo, int(u_RegionID * 256u + _draw_id)).r;
    visibility = start < 0 ? 1.0 : clamp(float(u_CurrentTime - start) * u_FadePeriodInv, 0.0, 1.0);
    material = _material_params;
}
