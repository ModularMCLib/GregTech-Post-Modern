#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>
#moj_import <minecraft:fog.glsl>

in vec3 Position;
in vec4 Color;
#ifdef TEXTURED
in vec2 UV0;
out vec2 uv;
#endif
out vec4 tint;
out vec2 fogDistance;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
#ifdef TEXTURED
    uv = UV0;
#endif
    tint = Color;
    fogDistance = vec2(fog_spherical_distance(Position), fog_cylindrical_distance(Position));
}
