#version 150

#moj_import <light.glsl>
#moj_import <fog.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;
in vec4 Normal;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec3 ChunkOffset;
uniform int FogShape;
uniform sampler2D Sampler2;

out vec3 worldPosition;
out vec2 texCoord;
out vec2 lighting;
out vec4 vertexColor;
out float distanceToCamera;
flat out float normalMask;

void main() {
    worldPosition = Position + ChunkOffset;
    gl_Position = ProjMat * ModelViewMat * vec4(worldPosition, 1.0);
    vec4 light = minecraft_sample_lightmap(Sampler2, UV2);
    vertexColor = Color * light;
    lighting = vec2(float(UV2.y) / 240.0, dot(light.rgb, vec3(0.2126, 0.7152, 0.0722)));
    distanceToCamera = fog_distance(worldPosition, FogShape);
    texCoord = UV0;
    // 普通三分量法线的 w 默认为 1，混合透明区段的非目标面显式写入负值。
    normalMask = Normal.w;
}
