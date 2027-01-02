// Block atlases use linear samplers. Snap magnified pixels to the texel center and
// blend four rotated-grid samples into the minified image when RGSS is enabled.
vec4 terrainSample(sampler2D atlas, vec2 uv, vec2 pixel, bool rgss) {
    vec2 dx = dFdx(uv);
    vec2 dy = dFdy(uv);
    vec2 footprint = sqrt(dx * dx + dy * dy);
    vec2 cell = uv / pixel;
    vec2 center = round(cell) - 0.5;
    vec2 local = clamp((cell - center - 0.5) * pixel / max(footprint, vec2(1e-9)) + 0.5, 0.0, 1.0);
    vec4 nearest = textureGrad(atlas, (center + local) * pixel, dx, dy);
    if (!rgss) return nearest;

    float texel = min(pixel.x, pixel.y);
    float amount = smoothstep(texel, 2.0 * texel, max(footprint.x, footprint.y));
    float lod = log2(max(1.0, sqrt(length(dx) * length(dy)) / texel));
    vec2 a = vec2(0.125, 0.375) * pixel;
    vec2 b = vec2(0.375, -0.125) * pixel;
    vec4 filtered = textureLod(atlas, uv - a, lod) + textureLod(atlas, uv + a, lod)
                  + textureLod(atlas, uv - b, lod) + textureLod(atlas, uv + b, lod);
    return mix(nearest, filtered * 0.25, amount);
}
