#version 150

#moj_import <fog.glsl>
#moj_import <gtpm:block_relief.glsl>

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform vec2 CutoffAndBias;
uniform vec4 FogColor;
uniform float FogStart;
uniform float FogEnd;

in vec3 worldPosition;
in vec2 texCoord;
in vec2 lighting;
in vec4 vertexColor;
in float distanceToCamera;
flat in float normalMask;

out vec4 fragColor;

void main() {
    vec4 color = texture(Sampler0, texCoord) * vertexColor * ColorModulator;
    if (normalMask < 0.0) {
        fragColor = linear_fog(color, distanceToCamera, FogStart, FogEnd, FogColor);
        return;
    }
    color = blockRelief(color, vertexColor.a * ColorModulator.a, worldPosition, texCoord, lighting,
                        CutoffAndBias.y, int(round(normalMask * 127.0)), vec2(textureSize(Sampler0, 0)));
    if (color.a < CutoffAndBias.x) discard;
    fragColor = linear_fog(color, distanceToCamera, FogStart, FogEnd, FogColor);
}
