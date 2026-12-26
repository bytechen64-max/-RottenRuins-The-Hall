#version 150 core

uniform sampler2D SceneTexture;
uniform float Seconds;
uniform vec4 Stages; // downward stroke, fracture, opening, fade
uniform vec3 LocalEye;
uniform float White;
in vec3 localPos;
in vec2 uv;
flat in int material;
flat in float energy;
out vec4 fragColor;

const vec3 RED = vec3(1.0, 0.026, 0.048);
const vec3 HOT = vec3(1.0, 0.86, 0.77);
const int GLASS = 0, BLADE = 1, FLOOR = 2, CORE = 3, RING = 4, SHARD = 5, ARC = 6;

float hash(vec2 p) {
    vec3 q = fract(p.xyx * vec3(0.1031, 0.1030, 0.0973));
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

// Linear interpolation leaves sharp, connected elbows in the discharge.
float zig(float x, float seed) {
    vec2 k = vec2(floor(x), seed);
    return mix(hash(k), hash(k + vec2(1, 0)), fract(x)) - 0.5;
}

float pulse(float x, float width) {
    return exp2(-abs(x) / width);
}

vec3 light(float d, float w, float px) {
    float core = 1.0 - smoothstep(w, w + px, abs(d));
    return HOT * core + RED * (0.96 * pulse(d, w * 2.5) + 0.46 * pulse(d, w * 11.0));
}

// Warp the cells along the direction of the cut. Each returns one rigid piece of the scene.
vec3 glass(vec2 sceneUV, vec2 p, vec2 aspect, float growth, float opening, float px) {
    float side = sign(p.x);
    float x = abs(p.x);
    vec2 q = vec2(p.x, p.y - x * (1.27 - 0.86 * opening)) * vec2(5.6, 7.6);
    q.x += side * (0.8 - 1.8 * opening);
    q.y *= 1.0 + 0.8 * exp2(-x * 8.0);
    vec2 cell = floor(q);
    vec2 local = fract(q);
    float first = 10.0, second = 10.0;
    vec2 id = cell;
    for (int j = -1; j <= 1; ++j) {
        for (int i = -1; i <= 1; ++i) {
            vec2 g = vec2(i, j);
            vec2 site = vec2(hash(cell + g), hash(cell + g + 43.2));
            vec2 v = g + 0.09 + 0.82 * site - local;
            float d = dot(v, v);
            if (d < first) {
                second = first;
                first = d;
                id = cell + g;
            } else {
                second = min(second, d);
            }
        }
    }
    float seed = hash(id + 8.7);
    float tilt = hash(id - 4.0) - 0.5;
    float seam = (second - first) * 0.062;
    float gap = (0.0008 + opening * (0.002 + seed * 0.008)) * (0.4 + seed);
    float edge = seam - gap;
    float depth = (0.24 + seed) * (0.032 + 0.09 * growth + 0.18 * opening);
    vec2 shift = vec2(side * depth, tilt * depth) / aspect
               * min(0.68, 3.5 / max(1.0, length(LocalEye - localPos)));
    vec2 sampleUV = sceneUV - shift;
    vec2 fringe = shift * 0.036;
    vec3 pane = vec3(texture(SceneTexture, sampleUV + fringe).r,
                     texture(SceneTexture, sampleUV).g, texture(SceneTexture, sampleUV - fringe).b);
    float shine = pulse(p.y - x * 0.86 - fract(Seconds * 0.63 + seed) * 1.6 + 0.35, 0.046);
    pane *= vec3(1.08, 0.65, 0.63) * (0.5 + seed);
    pane += RED * (0.1 + seed * 0.23) + vec3(1.0, 0.63, 0.56) * (shine * 0.36 + seed * seed * growth * 0.38);
    pane = mix(vec3(0.065, 0.001, 0.009), pane, smoothstep(-px, px, edge));
    pane += light(edge, 0.00065 + 0.00075 * opening, px) * (0.2 + seed * 0.79);
    pane += RED * pulse(edge - 0.006, 0.002) * 0.28;
    return pane;
}

void main() {
    float fracture = Stages.y;
    float opening = smoothstep(0.0, 1.0, Stages.z);
    float impact = pulse(fracture - 0.11, 0.055) + pulse(Stages.z - 0.38, 0.19);
    float alpha = energy * Stages.w;
    float across = abs(uv.x * 2.0 - 1.0);
    float aa = min(0.24, fwidth(uv.x) * 1.6);
    vec3 col;

    if (material == GLASS) {
        vec2 p = localPos.xy / 10.0;
        float px = clamp(length(fwidth(p)), 0.0004, 0.012);
        float growth = smoothstep(0.0, 1.0, fracture);
        float edge = (0.018 + 0.21 * p.y) * smoothstep(0.0, 0.18, fracture)
                   + (growth + opening) * (0.13 + 0.28 * p.y);
        edge *= 1.0 + 0.44 * zig(p.y * 17.0, sign(p.x));
        alpha *= (1.0 - smoothstep(edge * 0.76, edge + px, abs(p.x))) * smoothstep(0.0, 0.08, fracture);
        alpha *= 1.0 - smoothstep(0.76, 1.0, uv.x);
        alpha *= smoothstep(0.0, 0.055, p.y) * (1.0 - smoothstep(0.72, 0.82, p.y));
        if (alpha < 0.01) discard;
        vec2 res = vec2(textureSize(SceneTexture, 0));
        vec2 sceneUV = gl_FragCoord.xy / res;
        col = glass(sceneUV, p, vec2(res.x / res.y, 1.0), growth, opening, px);
        col += RED * (0.14 + 0.62 * impact) + HOT * impact * 0.34;
        col += opening * light(uv.x, 0.005, max(aa, 0.002));
    } else if (material == BLADE) {
        // UV.y runs from the foot to the tip. Nothing below the moving head is lit.
        float travel = Stages.x * (0.74 + 0.26 * Stages.x);
        float behind = uv.y - (1.0 - travel);
        if (behind < 0.0) discard;
        float moving = 1.0 - smoothstep(0.93, 1.0, Stages.x);
        float head = pulse(behind, 0.038) * moving;
        float tail = pulse(behind, 0.135) * moving;
        float width = 0.020 + head * 0.19 + tail * 0.055;
        float core = 1.0 - smoothstep(width, width + aa + 0.009, across);
        float glow = pulse(across, 0.092 + 0.20 * tail);
        float glint = head * pulse(across, 0.56);
        col = HOT * (core + glint) + RED * (0.74 + glow + tail);
        alpha *= min(1.0, max(core, glow) + glint) * (1.0 - smoothstep(0.80, 1.0, across));
    } else if (material == FLOOR) {
        if (White > 0.5) {
            float seams = pulse(across, 0.022) + 0.22 * pulse(abs(across - 0.38 * uv.y), 0.034);
            float grain = hash(floor(localPos.xz * 7.0));
            col = vec3(0.28 + seams * (0.55 + 0.4 * grain));
            alpha *= 0.47 * seams * (1.0 - smoothstep(0.82, 1.0, uv.y));
        } else {
            float trench = 0.042 + opening * 0.16;
            float d = abs(across - trench);
            float rim = pulse(d, 0.058 + aa);
            col = RED * (rim + 0.26) + HOT * pulse(d, 0.020 + aa);
            if (across < trench) col *= 0.14 + 0.86 * rim;
            alpha *= (1.0 - smoothstep(0.0, 0.68, across - trench)) * (1.0 - smoothstep(0.85, 1.0, uv.y));
        }
    } else if (material == CORE) {
        vec3 n = normalize(localPos - vec3(0.0, 3.2, -0.7));
        float rim = 1.0 - abs(dot(n, normalize(LocalEye - localPos)));
        col = vec3(0.024, 0.001, 0.009) + RED * (0.92 * pow(rim, 2.7) + 0.09 * impact)
              + HOT * pow(rim, 12.0);
    } else if (material == SHARD) {
        float edge = min(min(uv.x, uv.y), 1.0 - uv.x - uv.y);
        vec3 normal = normalize(cross(dFdx(localPos), dFdy(localPos)));
        float glint = pow(abs(dot(normal, normalize(LocalEye - localPos))), 10.0);
        col = vec3(0.16, 0.012, 0.022) + RED * uv.y * 0.56 + HOT * glint;
        col += light(edge, 0.022, min(0.15, fwidth(edge)));
    } else {
        float width = material == ARC ? 0.09 : 0.17 * energy;
        float hot = 1.0 - smoothstep(width, width + aa + 0.05, across);
        col = RED * (1.0 + hot * 0.6) + HOT * hot;
        alpha *= max(hot, pulse(across, 0.265)) * (1.0 - smoothstep(0.7, 1.0, across));
    }

    if (alpha < 0.01) discard;
    col = mix(col, vec3(max(col.r, max(col.g, col.b))), White);
    fragColor = vec4(col, alpha);
}
