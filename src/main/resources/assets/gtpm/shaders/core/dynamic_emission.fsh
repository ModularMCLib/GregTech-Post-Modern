#version 330

#moj_import <minecraft:fog.glsl>

#ifdef TEXTURED
uniform sampler2D Sampler0;
in vec2 uv;
#endif
in vec4 tint;
in vec2 fogDistance;

out vec4 fragColor;

void main() {
    vec4 color = tint;
#ifdef TEXTURED
    color *= texture(Sampler0, uv);
#endif
    color.a *= 1.0 - total_fog_value(fogDistance.x, fogDistance.y,
            FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd);
    fragColor = color;
}
