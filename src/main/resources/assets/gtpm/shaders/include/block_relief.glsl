#ifdef SURFACE_UBO
layout(std140) uniform SurfaceLighting {
    vec4 SunAndStrength;
};
#else
uniform vec4 SunAndStrength;
#endif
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

// 内部纹素使用 LabPBR 高度，边界纹素见 NormalMap.boundHeight。只在放大区使用第 0 级。
float surfaceDepth(int height) {
    return height >= 192 ? float(255 - height) / 63.0 : float(height & 15) / 15.0;
}

bool leavesTile(int height, ivec2 direction) {
    if (height >= 192) return false;
    int sides = (direction.x < 0 ? 1 : direction.x > 0 ? 2 : 0) |
                (direction.y < 0 ? 4 : direction.y > 0 ? 8 : 0);
    return ((height >> 4) & sides) != 0;
}

int reliefHeight(ivec2 cell) {
    return int(round(texelFetch(NormalAtlas, cell, 0).a * 255.0));
}

// 像素画的高度在每个纹素内恒定，直接走到下一个网格交点。先遇到立面时记录它的朝向。
ivec2 traceRelief(vec2 pixel, vec2 ray, inout int height, inout float depth, out vec2 wall) {
    ivec2 cell = ivec2(floor(pixel));
    vec2 stride = 1.0 / max(abs(ray), vec2(1e-6));
    vec2 edge = mix(fract(pixel), 1.0 - fract(pixel), step(vec2(0.0), ray)) * stride;
    wall = vec2(0.0);
    for (int i = 0; i < 6; i++) {
        float t = min(edge.x, edge.y);
        if (t >= depth) break;
        vec2 axis = edge.x < edge.y ? vec2(1.0, 0.0) : vec2(0.0, 1.0);
        vec2 move = axis * sign(ray);
        // 只封锁越界的轴，允许视线沿分割线继续前进，避免把直条扭成折线。
        if (leavesTile(height, ivec2(move))) {
            edge += axis * 1e6;
            continue;
        }
        cell += ivec2(move);
        height = reliefHeight(cell);
        float nextDepth = surfaceDepth(height);
        if (nextDepth <= t) {
            // 由两级台面的真实高差决定立面，避免视线稍微移动就让铸面微粒变成镜面亮线。
            wall = move * vec2(-1.0, 1.0) * smoothstep(0.12, 0.35, depth - nextDepth);
            depth = t;
            break;
        }
        depth = nextDepth;
        edge += axis * stride;
    }
    return cell;
}

// 从命中点向光源做短距离遮挡查询。跳过重复的纹素，且不允许一步跨过边界。
float reliefShadow(vec2 hit, vec2 ray, int height, float depth) {
    ivec2 cell = ivec2(floor(hit));
    float stepZ = min(depth * 0.32, 0.85 / max(0.001, max(abs(ray.x), abs(ray.y))));
    float shadow = 0.0;
    for (int i = 1; i <= 3; i++) {
        float z = float(i) * stepZ;
        ivec2 nextCell = ivec2(floor(hit + ray * z));
        if (all(equal(nextCell, cell))) continue;
        if (leavesTile(height, ivec2(nextCell.x - cell.x, 0))) nextCell.x = cell.x;
        if (leavesTile(height, ivec2(0, nextCell.y - cell.y))) nextCell.y = cell.y;
        if (all(equal(nextCell, cell))) break;
        cell = nextCell;
        height = reliefHeight(cell);
        shadow = max(shadow, depth - z - surfaceDepth(height));
    }
    return smoothstep(0.02, 0.28, shadow);
}

vec4 blockRelief(sampler2D albedo, vec4 original, vec4 tint, vec3 pos, vec2 uv, vec2 light, float bias, int surface) {
    // 第一平面存放法线和 AO，第二平面的内部布局与 NormalSprite.packSurface 一致。
    vec2 size = vec2(textureSize(albedo, 0));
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

    vec3 N = unitVector(face);
    vec3 T = unitVector((dx * dv.y - dy * du.y) * sign(det));
    vec3 B = -sign(det) * cross(N, T);
    vec3 V = unitVector(-pos);
    float sky = smoothstep(0.05, 0.95, light.x);
    vec3 L = unitVector(mix(vec3(-0.34, 0.80, 0.48), vec3(SunAndStrength.xy, 0.0), sky));
    float faceLight = dot(N, L);
    float lit = smoothstep(0.0, 0.18, faceLight);
    vec3 color = original.rgb;
    float tintAlpha = tint.a;
    vec2 wall = vec2(0.0);
    float shadow = 0.0;
    float footprint = max(dot(du, du), dot(dv, dv));
    int height = int(round(normalData.a * 255.0));
    float depth = surfaceDepth(height);
    // 跳过流体、玻璃、透明孔洞与副色蒙版。玻璃机壳的金属边框仍按逐像素分区处理。
    bool solid = surface > 1 || (surface == 1 && specData.a == 0.0 && specData.g >= 229.5 / 255.0);
    float distanceSquared = dot(pos, pos);
    if (depth > 1.0 / 63.0 && solid && footprint < 1.0 && distanceSquared < 1024.0 &&
        original.a >= tint.a && specData.a < 0.5) {
        // 由当前面的 UV 密度换算真实厚度，不假定贴图分辨率或世界朝向。
        vec3 dpdu = dx * dv.y - dy * du.y;
        vec3 dpdv = dy * du.x - dx * dv.x;
        vec2 density = abs(det) * inversesqrt(max(vec2(dot(dpdu, dpdu), dot(dpdv, dpdv)), vec2(1e-18)));
        // LabPBR 的 63 级落差对应整块厚度的约 5%。近表面留一个高度级的余量，消除量化造成的微小跳动。
        float fade = max(0.0, 1.0 - distanceSquared / 1024.0 - exp2(-24.0 * depth));
        fade *= (1.0 - smoothstep(0.25, 1.0, footprint)) * (1.0 - 1.0 / (63.0 * depth));
        vec2 extent = density * ((0.20 * 63.0 / 255.0) * min(amount, 1.0) * fade);
        vec2 ray = vec2(-dot(V, T), dot(V, B)) * extent / max(0.12, dot(V, N));
        ray *= min(1.0, 4.0 / max(0.001, abs(ray.x) + abs(ray.y)));
        ivec2 cell = traceRelief(pixel, ray, height, depth, wall);
        if (any(notEqual(cell, ivec2(pixel)))) {
            vec4 texel = texelFetch(albedo, cell, 0);
            if (texel.a == 1.0) {
                color = texel.rgb * tint.rgb;
                normalData = texelFetch(NormalAtlas, cell, 0);
                specData = texelFetch(NormalAtlas, cell + textureSize(NormalAtlas, 0) - ivec2(size), 0);
            } else {
                wall = vec2(0.0);
                depth = 0.0;
            }
        }
        if (faceLight > 0.0 && depth > 0.0 && fade > 0.0) {
            vec2 sunRay = vec2(dot(L, T), -dot(L, B)) * extent / max(0.12, faceLight);
            vec2 hit = clamp(pixel + ray * depth, vec2(cell) + 0.001, vec2(cell) + 0.999);
            shadow = reliefShadow(hit, sunRay, height, depth) * lit * fade;
        }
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
    float cavity = max(clamp((1.0 - ao) * 2.4, 0.0, 1.0), min(0.80, length(wall) * 2.5));
    float rough = mix(baseRough, max(baseRough, 0.62), cavity);
    float specOcc = mix(1.0, 0.25, cavity);
    vec2 slope = (normalData.rg * 255.0 - 128.0) / 127.0;
    // 混合贴图生成时已按像素处理起伏，共享的灰度贴图在此处按方块材料调整。
    float scale = mix(0.65 + 0.55 * baseRough, 0.66 + 0.74 * baseRough, metal);
    if (metal == 0.0 && baseRough <= 0.16) scale = 0.22;
    slope *= (hasSpecular ? 1.0 : scale) * min(amount, 1.5);
    float z = sqrt(max(0.04, 1.0 - dot(slope, slope)));
    vec3 mapped = unitVector(T * (slope.x + wall.x) + B * (slope.y + wall.y) + N * z);
    vec3 specN = unitVector(mix(mapped, N, metal * (1.0 - rough) * 0.28));

    // xy 为朝上的日/月光方向，z 保留太阳的有符号高度，夜晚不能沿用正午的天空。
    float day = clamp(SunAndStrength.z * 1.4 + 0.35, 0.15, 1.0);
    float warm = (1.0 - smoothstep(0.02, 0.40, abs(SunAndStrength.z))) * sky;
    vec3 H = unitVector(L + V);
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
    vec3 specular = env + sunTint * sunF * direct * (1.0 - shadow) * mix(0.75, 1.05 * metalResponse, metal);
    vec3 result = (diffuse * (1.0 - 0.38 * shadow) + specular * specOcc * light.y) * ao;

    // 背光面同时受原色和去光照底色约束，避免环境光重新显出手绘亮带。
    result = mix(min(min(original.rgb, color), result), result, lit);
    // 背光面也要保留原来的副色覆盖率，否则底层仍会从变薄的暗色蒙版中透亮。
    opacity = mix(original.a, opacity, lit);
    float peak = max(result.r, max(result.g, result.b));
    float excess = max(0.0, peak - 0.90);
    result *= 1.0 - excess * excess / ((0.10 + excess) * max(peak, 0.01));
    return mix(original, vec4(result, opacity), min(amount, 1.0));
}
