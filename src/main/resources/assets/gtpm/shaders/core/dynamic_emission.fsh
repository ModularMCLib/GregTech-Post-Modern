#version 150

#moj_import <fog.glsl>

uniform sampler2D Sampler0;
uniform float FogStart;
uniform float FogEnd;

in vec2 uv;
in vec4 tint;
in float distanceToCamera;

out vec4 fragColor;

void main() {
    // 只衰减覆盖率，保留低透明度的发光边缘，避免雾色和环境光成为额外光源。
    vec4 color = texture(Sampler0, uv) * tint;
    color.a *= linear_fog_fade(distanceToCamera, FogStart, FogEnd);
    fragColor = color;
}
