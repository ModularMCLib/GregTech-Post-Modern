// 参数为相机相对世界坐标、图集坐标、线性法线数据和天空光/光照图亮度。
uniform vec4 SunAndStrength;

vec3 unitVector(vec3 v) {
    return v * inversesqrt(max(dot(v, v), 1e-18));
}

vec3 blockRelief(vec3 color, vec3 pos, vec2 uv, vec3 data, vec2 light) {
    // 导数必须在透明度裁剪和非一致分支之前计算。纹理的 V 向下，切线空间的 Y 向上。
    vec3 dx = dFdx(pos), dy = dFdy(pos);
    vec2 du = dFdx(uv), dv = dFdy(uv);
    // 共用半透明排序时，图集里没有写入过的区域直接沿用原色。
    vec2 slope = (data.rg * 255.0 - 128.0) / 127.0;
    float amount = SunAndStrength.w;
    if (amount <= 0.0 || (dot(slope, slope) < 1e-8 && data.b >= 1.0)) return color;

    float det = du.x * dv.y - du.y * dv.x;
    vec3 face = cross(dx, dy);
    if (abs(det) < 1e-16 || dot(face, face) < 1e-18) return color;

    vec3 N = unitVector(face);
    vec3 tangent = (dx * dv.y - dy * du.y) * sign(det);
    tangent -= N * dot(N, tangent);
    if (dot(tangent, tangent) < 1e-18) return color;
    vec3 T = unitVector(tangent);
    vec3 B = -sign(det) * cross(N, T);
    float z = sqrt(max(0.0, 1.0 - dot(slope, slope)));
    vec3 mapped = unitVector(T * slope.x + B * slope.y + N * z);

    vec3 V = unitVector(-pos);
    vec3 indoor = unitVector(vec3(-0.48, 0.82, 0.37) + V * 0.28);
    vec3 L = unitVector(mix(indoor, SunAndStrength.xyz, smoothstep(0.2, 0.9, light.x)));
    float delta = dot(mapped, L) - dot(N, L);
    float diffuse = clamp(1.0 + delta * 0.80 * amount, 0.36, 1.68);
    float ao = mix(1.0, data.b, min(0.56 * amount, 1.0));

    // 只给倒角增加随视角变化的高光，平面不增亮，暗处随光照图衰减。
    vec3 H = unitVector(L + V);
    float specular = pow(max(dot(mapped, H), 0.0), 24.0) * smoothstep(0.0, 0.18, length(slope));
    return color * diffuse * ao + vec3(specular * light.y * min(0.19 * amount, 0.35));
}
