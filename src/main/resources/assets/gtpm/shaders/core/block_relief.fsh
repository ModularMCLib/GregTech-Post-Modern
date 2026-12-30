#version 150

#moj_import <fog.glsl>
#moj_import <gtpm:block_relief.glsl>

uniform sampler2D Sampler0;
uniform sampler2D NormalAtlas;
uniform vec4 ColorModulator;
uniform float AlphaCutoff;
uniform vec4 FogColor;
uniform float FogStart;
uniform float FogEnd;

in vec3 worldPosition;
in vec2 texCoord;
in vec2 lighting;
in vec4 vertexColor;
in float distanceToCamera;

out vec4 fragColor;

void main() {
    vec4 color = texture(Sampler0, texCoord) * vertexColor * ColorModulator;
    vec3 data = texture(NormalAtlas, texCoord, AlphaCutoff == 0.1 ? -16.0 : 0.0).rgb;
    color.rgb = blockRelief(color.rgb, worldPosition, texCoord, data, lighting);
    if (color.a < AlphaCutoff) discard;
    fragColor = linear_fog(color, distanceToCamera, FogStart, FogEnd, FogColor);
}
