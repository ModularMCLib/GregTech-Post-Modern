uniform vec4 SunAndStrength;
uniform sampler2D NormalAtlas;

// 与 SurfaceProperty.pack4Bit 共用的粗糙度刻度，索引 0 为流体。
const float SURFACE_ROUGHNESS[8] = float[8](0.18, 0.10, 0.16, 0.25, 0.36, 0.48, 0.72, 0.86);

vec3 unitVector(vec3 v) {
    return v * inversesqrt(max(dot(v, v), 1e-18));
}

// 反射向量的世界空间高度决定天空、地平线和地面的占比。粗糙面扩大过渡带。
vec3 reflectedLight(float elevation, float rough, float sky, float day, float warm) {
    float blur = mix(0.08, 0.65, rough);
    float up = smoothstep(-blur, blur, elevation);
    float horizon = exp(-abs(elevation) * mix(5.5, 1.6, rough)) * (1.0 - rough * 0.65);
    vec3 zenith = mix(vec3(0.28, 0.34, 0.42), vec3(0.76, 0.85, 0.96), day);
    vec3 ground = mix(vec3(0.14, 0.15, 0.16), vec3(0.32, 0.31, 0.28), day);
    vec3 rim = mix(vec3(0.26, 0.28, 0.30), vec3(0.42, 0.28, 0.16), warm);
    vec3 outdoors = mix(ground, zenith, up) + rim * (horizon * day);
    vec3 indoors = mix(vec3(0.20, 0.21, 0.23), vec3(0.46, 0.45, 0.42), up);
    return mix(indoors, outdoors, sky);
}

vec4 blockRelief(vec4 original, float tintAlpha, vec3 pos, vec2 uv, vec2 light, float bias, int surface, vec2 size) {
    // 第一平面存放法线和 AO，第二平面的内部布局与 NormalSprite.packSurface 一致。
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
        return original;
    }

    // LabPBR 的 G 从 230 开始代表导体，不能把金属编号作为介质 F0。
    bool paired = specData.a > 0.0;
    bool hasSpecular = !paired && specData.r + specData.g > 0.004;
    float baseRough = SURFACE_ROUGHNESS[surface & 7];
    float metal = (surface & 8) != 0 ? 1.0 : 0.0;
    float dielectricF0 = (surface == 1 ? 13.0 : surface == 3 ? 18.0 : 10.0) / 255.0;
    if (hasSpecular) {
        float alpha = 1.0 - specData.r;
        baseRough = clamp(alpha * alpha, 0.06, 0.96);
        metal = step(229.5 / 255.0, specData.g);
        dielectricF0 = clamp(specData.g, 0.02, 0.25);
    }

    // 同一增益同时用于底色和导体 F0。共享灰度图仅在金属面选用去光照后的法线。
    vec3 color = original.rgb;
    float opacity = original.a;
    bool corrected = metal > 0.0 && (paired || (hasSpecular && specData.b > 0.0));
    if (corrected) {
        float gain = specData.b * 255.0;
        if (paired) {
            normalData.rg = specData.rg;
            gain = specData.a * 255.0 + 79.0;
            if (specData.a > 0.5) {
                gain -= 128.0;
                opacity = clamp(opacity + (specData.b - 128.0 / 255.0) * tintAlpha, 0.0, tintAlpha);
            } else {
                normalData.b = specData.b;
            }
        }
        color *= gain / 128.0;
    }
    float ao = normalData.b;
    float cavity = clamp((1.0 - ao) * 2.4, 0.0, 1.0);
    float rough = mix(baseRough, max(baseRough, 0.62), cavity);
    float specOcc = mix(1.0, 0.25, cavity);
    vec2 slope = (normalData.rg * 255.0 - 128.0) / 127.0;
    // 混合贴图生成时已按像素处理起伏，共享的灰度贴图在此处按方块材料调整。
    float scale = mix(0.65 + 0.55 * baseRough, 0.66 + 0.74 * baseRough, metal);
    if (metal == 0.0 && baseRough <= 0.16) scale = 0.22;
    slope *= (hasSpecular ? 1.0 : scale) * min(amount, 1.5);
    float z = sqrt(max(0.04, 1.0 - dot(slope, slope)));
    vec3 N = unitVector(face);
    vec3 T = unitVector((dx * dv.y - dy * du.y) * sign(det));
    vec3 B = -sign(det) * cross(N, T);
    vec3 mapped = unitVector(T * slope.x + B * slope.y + N * z);
    vec3 specN = unitVector(mix(mapped, N, metal * (1.0 - rough) * 0.28));

    // xy 为朝上的日/月光方向，z 保留太阳的有符号高度，夜晚不能沿用正午的天空。
    float sky = smoothstep(0.05, 0.95, light.x);
    float day = clamp(SunAndStrength.z * 1.4 + 0.35, 0.15, 1.0);
    float warm = (1.0 - smoothstep(0.02, 0.40, abs(SunAndStrength.z))) * sky;
    vec3 V = unitVector(-pos);
    vec3 L = unitVector(mix(vec3(-0.34, 0.80, 0.48), vec3(SunAndStrength.xy, 0.0), sky));
    vec3 H = unitVector(L + V);
    float faceLight = dot(N, L);
    float lit = smoothstep(0.0, 0.18, faceLight);
    float delta = (dot(mapped, L) - faceLight) * lit;
    float modulation = clamp(1.0 + delta * mix(0.82, 0.55, metal), 0.58, 1.38);
    vec3 diffuse = color * modulation * mix(1.0, 0.48 + 0.32 * rough, metal);

    // 顶点颜色已含原版分面明暗。估算导体底色时去掉这层衰减，避免侧面反射再次被压暗。
    float faceShade = dot(N * N, vec3(0.60, N.y < 0.0 ? 0.50 : 1.0, 0.80));
    vec3 conductor = clamp(color * (1.15 / max(light.y * faceShade, 0.12)), 0.0, 1.0);
    vec3 f0 = mix(vec3(dielectricF0), conductor, metal);
    float nv = clamp(dot(specN, V), 0.0, 1.0);
    float vh = clamp(dot(V, H), 0.0, 1.0);
    vec3 grazing = max(vec3(1.0 - rough), f0);
    vec3 envF = f0 + (grazing - f0) * pow(1.0 - nv, 5.0);
    vec3 sunF = f0 + (grazing - f0) * pow(1.0 - vh, 5.0);
    float elevation = reflect(-V, specN).y;
    float response = mix(0.28 * (1.0 - rough * 0.85), 0.95 * (1.0 - rough * 0.52), metal);
    response *= mix(1.0, 0.45 + 0.55 * faceShade, metal);
    vec3 env = reflectedLight(elevation, rough, sky, day, warm) * envF * response;
    // 背光时先衰减抛光面的环境反射，避免高亮处逐像素触及原色上限，重新显出原图的暗斜纹。
    if (corrected) env *= mix(rough, 1.0, lit);

    float nh = clamp(dot(specN, H), 0.0, 1.0);
    float a = max(rough * rough, 0.025);
    float a2 = a * a;
    float d = nh * nh * (a2 - 1.0) + 1.0;
    float ggx = a2 / (3.14159265 * d * d);
    float direct = min(ggx * max(dot(mapped, L), 0.0) * 0.52, 1.45) * lit;
    vec3 sunTint = mix(vec3(1.0, 0.99, 0.96), vec3(1.0, 0.76, 0.52), warm);
    // GGX 峰值限幅后，粗糙金属的宽光斑也容易整片饱和。以工业抛光档为基准衰减定向反射。
    float polished = SURFACE_ROUGHNESS[3];
    float metalResponse = min(1.0, polished * polished / a);
    vec3 specular = env + sunTint * sunF * direct * mix(0.75, 1.05 * metalResponse, metal);
    vec3 result = (diffuse + specular * specOcc * light.y) * ao;

    // 背光面同时受原色和去光照底色约束，避免环境光重新显出手绘亮带。
    result = mix(min(min(original.rgb, color), result), result, lit);
    // 背光面也要保留原来的副色覆盖率，否则底层仍会从变薄的暗色蒙版中透亮。
    opacity = mix(original.a, opacity, lit);
    float peak = max(result.r, max(result.g, result.b));
    float excess = max(0.0, peak - 0.90);
    result *= 1.0 - excess * excess / ((0.10 + excess) * max(peak, 0.01));
    return mix(original, vec4(result, opacity), min(amount, 1.0));
}
