#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:globals.glsl>
#moj_import <minecraft:chunksection.glsl>
#moj_import <minecraft:projection.glsl>
#moj_import <minecraft:sample_lightmap.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;

uniform sampler2D Sampler2;

out vec3 worldPosition;
out vec2 texCoord;
out vec2 lighting;
out vec4 vertexColor;
out vec2 fogDistance;
flat out int surface;

void main() {
    surface = (UV2.x >> 8) & 63;
#ifdef EMISSION
    // All vertices of a non-emitting face carry the same flag.
    if ((surface & 32) == 0) {
        gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
        return;
    }
    vertexColor = Color * sample_lightmap(Sampler2, ivec2(240));
#else
    ivec2 lightCoords = UV2 & ivec2(255);
    vec4 light = sample_lightmap(Sampler2, lightCoords);
    float shade = (surface & 32) == 0 ? 1.0 : float((UV2.y >> 8) & 255) / 255.0;
    vertexColor = vec4(Color.rgb * shade, Color.a) * light;
    lighting = vec2(float(lightCoords.y) / 240.0, dot(light.rgb, vec3(0.2126, 0.7152, 0.0722)));
#endif
    worldPosition = Position + (ChunkPosition - CameraBlockPos) + CameraOffset;
    gl_Position = ProjMat * ModelViewMat * vec4(worldPosition, 1.0);
    fogDistance = vec2(fog_spherical_distance(worldPosition), fog_cylindrical_distance(worldPosition));
    texCoord = UV0;
}
