uniform vec4 SunAndStrength;
uniform sampler2D NormalAtlas;

// 与 SurfaceProperty.pack4Bit 共用的粗糙度刻度，索引 0 为流体。
const float SURFACE_ROUGHNESS[8] = float[8](0.18, 0.10, 0.16, 0.25, 0.36, 0.48, 0.72, 0.86);

vec3 unitVector(vec3 v) {
    return v * inversesqrt(max(dot(v, v), 1e-18));
}

vec3 blockRelief(vec3 color, vec3 pos, vec2 uv, vec2 light, float bias, int surface, vec2 size) {
    // NormalAtlas 沿短轴拼两块等大区域：前半为标准 LabPBR _n（Nx, Ny, AO, Height），后半为手工 _s（Smoothness, F0/Metal）。
    vec2 pixel = uv * size;
    vec2 ratio = size / vec2(textureSize(NormalAtlas, 0));
    vec4 normalData = texture(NormalAtlas, uv * ratio, bias);
    vec4 specData = texture(NormalAtlas, uv * ratio + (1.0 - ratio), bias);

    vec3 dx = dFdx(pos), dy = dFdy(pos);
    vec2 du = dFdx(pixel), dv = dFdy(pixel);
    float det = du.x * dv.y - du.y * dv.x;
    vec3 face = cross(dx, dy);
    float amount = SunAndStrength.w;
    if (amount <= 0.0 || abs(det) < 1e-16 || dot(face, face) < 1e-18 || all(equal(normalData, vec4(0.0)))) {
        return color;
    }

    // 优先使用手工 _s.png（LabPBR 1.3：R=平滑度, G>=230/255 为金属）；未提供时回退到方块表面属性。
    float rough;
    float metal;
    float f0;
    bool hasManualSpec = (specData.r + specData.g) > 0.004;
    if (hasManualSpec) {
        float smoothness = specData.r;
        rough = clamp((1.0 - smoothness) * (1.0 - smoothness), 0.06, 0.96);
        metal = step(229.5 / 255.0, specData.g);
        f0 = mix(clamp(specData.g, 0.02, 0.25), 0.65, metal);
    } else {
        rough = SURFACE_ROUGHNESS[surface & 7];
        metal = (surface & 8) != 0 ? 1.0 : 0.0;
        float dielectric = surface == 1 ? 13.0 : surface == 3 ? 18.0 : 10.0;
        f0 = mix(dielectric / 255.0, 0.65, metal);
    }

    // 解码标准切线空间法线与 AO，按材质特性调节起伏幅度（玻璃最平，石材/砖起伏更明显）。
    vec2 slope = (normalData.rg * 255.0 - 128.0) / 127.0;
    float reliefScale = mix(0.65 + 0.55 * rough, 0.78, metal);
    if (rough <= 0.16 && metal < 0.5) reliefScale = 0.22;
    slope *= reliefScale * min(amount, 1.5);
    float z = sqrt(max(0.04, 1.0 - clamp(dot(slope, slope), 0.0, 0.96)));

    vec3 N = unitVector(face);
    vec3 T = unitVector((dx * dv.y - dy * du.y) * sign(det));
    vec3 B = -sign(det) * cross(N, T);
    vec3 mapped = unitVector(T * slope.x + B * slope.y + N * z);

    vec3 V = unitVector(-pos);
    float sky = smoothstep(0.05, 0.95, light.x);
    // 给太阳方向加入轻微斜向倾角，避免正午垂直直射时顶面法线无方向差、侧面无高光。
    vec3 sunDir = unitVector(SunAndStrength.xyz + vec3(-0.22, 0.0, 0.28));
    vec3 L = unitVector(mix(vec3(-0.36, 0.78, 0.50), sunDir, sky));
    vec3 H = unitVector(L + V);

    // 漫反射法线扰动 + 局部 AO
    float ao = mix(1.0, normalData.b, min(amount, 1.0) * (1.0 - 0.25 * metal));
    float delta = dot(mapped, L) - dot(N, L);
    float diffuse = clamp(1.0 + delta * amount * mix(0.90, 0.72, metal), 0.52, 1.55);
    vec3 shaded = color * ao * diffuse;

    // 仅在受光面计算定向高光（锐利 GGX 太阳高光 + 金属宽光泽带），背光侧面不叠加白雾。
    float NdotL = max(dot(mapped, L), 0.0);
    float wrapL = clamp((dot(mapped, L) + 0.25) / 1.25, 0.0, 1.0);
    float NdotH = max(dot(mapped, H), 0.0);
    float VdotH = max(dot(V, H), 0.0);
    float fresnel = mix(f0, 1.0, pow(1.0 - VdotH, 5.0));

    float a = max(rough * rough, 0.03);
    float a2 = a * a;
    float denom = NdotH * NdotH * (a2 - 1.0) + 1.0;
    float ggx = a2 / (3.14159265 * denom * denom);
    float specSharp = min(ggx * NdotL * 0.65, 1.35);
    float specBroad = pow(NdotH, mix(5.0, 16.0, 1.0 - rough)) * wrapL * mix(0.08, 0.55, metal);

    // 金属高光严格跟随自身底色，不洗白；非金属高光保持清透中性色。
    vec3 specTint = mix(vec3(1.0), color / max(max(color.r, color.g), max(color.b, 0.08)), metal);
    float shine = min(amount, 1.5) * ao * light.y * (1.0 - rough * 0.72);
    vec3 specular = specTint * fresnel * (specSharp + specBroad) * shine;

    vec3 result = shaded + specular;
    float peak = max(result.r, max(result.g, result.b));
    float excess = max(0.0, peak - 0.92);
    return result * (1.0 - excess * excess / ((0.08 + excess) * max(peak, 0.01)));
}
