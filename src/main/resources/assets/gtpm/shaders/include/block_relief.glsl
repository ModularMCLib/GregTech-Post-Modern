uniform vec4 SunAndStrength;
uniform sampler2D NormalAtlas;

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
    } else if (surface == 0) {
        // 流体表面：光滑非金属。
        rough = 0.18;
        metal = 0.0;
        f0 = 0.04;
    } else {
        rough = clamp(float((surface & 7) - 1) / 6.0, 0.08, 0.95);
        metal = (surface & 8) != 0 ? 1.0 : 0.0;
        f0 = mix(rough <= 0.30 ? 0.06 : 0.04, 0.65, metal);
    }

    // 解码标准切线空间法线与 AO，按材质特性调节起伏幅度（玻璃最平，石材/砖起伏更明显）。
    vec2 slope = (normalData.rg * 255.0 - 128.0) / 127.0;
    float reliefScale = mix(0.35 + 0.50 * rough, 0.55, metal);
    if (rough <= 0.16 && metal < 0.5) reliefScale = 0.15;
    slope *= reliefScale * min(amount, 1.5);
    float z = sqrt(max(0.04, 1.0 - clamp(dot(slope, slope), 0.0, 0.96)));

    vec3 N = unitVector(face);
    vec3 T = unitVector((dx * dv.y - dy * du.y) * sign(det));
    vec3 B = -sign(det) * cross(N, T);
    vec3 mapped = unitVector(T * slope.x + B * slope.y + N * z);

    vec3 V = unitVector(-pos);
    float sky = smoothstep(0.05, 0.95, light.x);
    vec3 L = unitVector(mix(vec3(-0.36, 0.78, 0.50), SunAndStrength.xyz, sky));
    vec3 H = unitVector(L + V);

    // 漫反射法线扰动 + 温和局部 AO，保持原版色彩与明度不发灰。
    float ao = mix(1.0, normalData.b, min(amount, 1.0) * (1.0 - 0.30 * metal));
    float delta = dot(mapped, L) - dot(N, L);
    float diffuse = clamp(1.0 + delta * amount * mix(0.55, 0.40, metal), 0.65, 1.35);
    vec3 shaded = color * ao * diffuse;

    // 仅使用面向主光的定向 GGX 高光，不向背光面/掠射侧面叠加无方向白雾。
    float NdotL = max(dot(mapped, L), 0.0);
    float NdotH = max(dot(mapped, H), 0.0);
    float VdotH = max(dot(V, H), 0.0);
    float fresnel = mix(f0, 1.0, pow(1.0 - VdotH, 5.0));

    float a = max(rough * rough, 0.04);
    float a2 = a * a;
    float denom = NdotH * NdotH * (a2 - 1.0) + 1.0;
    float ggx = a2 / (3.14159265 * denom * denom);
    float specDirect = min(ggx * NdotL * 0.22, 0.95);

    // 金属高光跟随自身底色，避免彩色金属发白；非金属高光为自然中性光。
    vec3 specTint = mix(vec3(1.0), color / max(max(color.r, color.g), max(color.b, 0.08)), metal);
    float shine = min(amount, 1.5) * ao * light.y * (1.0 - rough * 0.65);
    vec3 specular = specTint * fresnel * specDirect * shine;

    // 仅在迎光面保留极其克制的金属光泽增强，绝不压暗侧面或刷白。
    vec3 result = shaded + specular;
    float peak = max(result.r, max(result.g, result.b));
    float excess = max(0.0, peak - 0.92);
    return result * (1.0 - excess * excess / ((0.08 + excess) * max(peak, 0.01)));
}
