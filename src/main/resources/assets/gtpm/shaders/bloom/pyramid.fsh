#version 150

uniform sampler2D InputImage;
uniform sampler2D OtherImage;
uniform sampler2D WorldDepth;
uniform vec2 OutputSize;
uniform int Pass;
uniform float Weight;
uniform vec4 Thresholds;
uniform ivec4 Flags;
uniform vec2 Gain;
out vec4 fragColor;

float luminance(vec3 c) {
    return dot(c, vec3(0.2126, 0.7152, 0.0722));
}

vec3 decode(vec3 c) {
    return mix(c / 12.92, pow((c + 0.055) / 1.055, vec3(2.4)), greaterThan(c, vec3(0.04045)));
}

vec3 encode(vec3 c) {
    return mix(12.92 * c, 1.055 * pow(c, vec3(1.0 / 2.4)) - 0.055, greaterThan(c, vec3(0.0031308)));
}

vec3 bright(vec3 c, float threshold) {
    float y = luminance(c);
    if (y <= 0.0) return vec3(0.0);
    float k = Thresholds.z;
    float soft = clamp(y - threshold + k, 0.0, 2.0 * k);
    soft = soft * soft / max(4.0 * k, 1e-6);
    return c * (max(soft, y - threshold) / y);
}

vec3 extract(vec2 uv) {
    vec3 scene = decode(texture(InputImage, uv).rgb);
    vec3 visible = vec3(0.0);
    if (Flags.x != 0 && (Flags.z != 0 || texture(WorldDepth, uv).r < 1.0)) {
        visible = bright(scene, Thresholds.x);
    }
    if (Flags.y == 0) return visible;
    // 光源本体已画入场景。用透明合成后的颜色限制光晕，使染色玻璃影响透出的颜色。
    // 两种来源重合时只保留较强的贡献，避免对同一亮部重复增亮。
    vec4 tag = texture(OtherImage, uv);
    // 发光缓冲在 sRGB 下按透明度混合，先还原颜色，再在线性空间计算覆盖率。
    vec3 source = decode(tag.rgb / max(tag.a, 1.0 / 255.0)) * tag.a;
    // 显式标记的面未必自带满亮。只用场景色调制部分能量，避免暗处把独立发光完全截掉。
    vec3 emission = mix(source, min(scene, source), 0.65);
    return max(visible, bright(emission, Thresholds.y) * Thresholds.w);
}

vec3 tap(vec2 uv, vec2 stepSize, float x, float y) {
    return texture(InputImage, uv + vec2(x, y) * stepSize).rgb;
}

vec3 karis(vec2 uv, vec2 d) {
    vec3 sum = vec3(0.0);
    float weights = 0.0;
    for (int y = -1; y <= 1; y += 2) {
        for (int x = -1; x <= 1; x += 2) {
            vec3 c = texture(InputImage, uv + vec2(x, y) * 0.5 * d).rgb;
            float w = 1.0 / (1.0 + luminance(c));
            sum += c * w;
            weights += w;
        }
    }
    return sum / weights;
}

vec3 downsample(vec2 uv, vec2 d) {
    vec3 corners = tap(uv,d,-2,-2) + tap(uv,d,2,-2) + tap(uv,d,-2,2) + tap(uv,d,2,2);
    vec3 sides = tap(uv,d,0,-2) + tap(uv,d,0,2) + tap(uv,d,-2,0) + tap(uv,d,2,0);
    vec3 inner = tap(uv,d,-1,-1) + tap(uv,d,1,-1) + tap(uv,d,-1,1) + tap(uv,d,1,1);
    return corners / 32.0 + sides / 16.0 + (inner + texture(InputImage, uv).rgb) / 8.0;
}

vec3 tent(vec2 uv, vec2 d) {
    vec3 corners = tap(uv,d,-1,-1) + tap(uv,d,1,-1) + tap(uv,d,-1,1) + tap(uv,d,1,1);
    vec3 sides = tap(uv,d,0,-1) + tap(uv,d,0,1) + tap(uv,d,-1,0) + tap(uv,d,1,0);
    return corners / 16.0 + sides / 8.0 + texture(InputImage, uv).rgb / 4.0;
}

void main() {
    vec2 uv = gl_FragCoord.xy / OutputSize;
    vec2 d = 1.0 / vec2(textureSize(InputImage, 0));
    vec3 result;
    if (Pass == 0) {
        result = extract(uv);
    } else if (Pass == 1) {
        result = karis(uv, d);
    } else if (Pass == 2) {
        result = downsample(uv, d);
    } else if (Pass == 3) {
        result = mix(tent(uv, d), texture(OtherImage, uv).rgb, Weight);
    } else {
        vec4 scene = texture(OtherImage, uv);
        vec3 base = decode(scene.rgb);
        vec3 halo = tent(uv, d) * Gain.x * (1.0 - Gain.y * luminance(base));
        if (Flags.w != 0) {
            // 弱光晕保持近似线性。接近白色时最多填补约一半余量，保留线圈等亮纹理的细节。
            vec3 room = max(1.0 - base, vec3(0.0));
            halo = halo * room / max(room + halo * (1.0 + base), vec3(1e-6));
        }
        fragColor = vec4(encode(base + halo), scene.a);
        return;
    }
    fragColor = vec4(result, 1.0);
}
