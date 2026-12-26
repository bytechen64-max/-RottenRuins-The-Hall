#version 150 core

uniform vec4 SeamPixels; // projected foot.xy and foot-to-tip vector.zw, in framebuffer pixels
uniform vec2 Resolution;
uniform float Progress;
uniform float White;
out vec4 fragColor;

float hash(float x) {
    vec3 q = fract(vec3(x) * vec3(0.1031, 0.1030, 0.0973));
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

float zig(float x) {
    return mix(hash(floor(x)), hash(floor(x) + 1.0), fract(x)) - 0.5;
}

void main() {
    // Work in screen-height units so the brush follows the projected seam even with camera roll.
    vec2 scale = Resolution / Resolution.y;
    float pixels = length(SeamPixels.zw);
    if (pixels < 1.0) discard;
    vec2 axis = SeamPixels.zw / pixels;
    float span = pixels / Resolution.y;
    vec2 p = (gl_FragCoord.xy - SeamPixels.xy) / Resolution.y;
    float along = dot(p, axis);
    float lateral = dot(p, vec2(axis.y, -axis.x));
    float x = abs(lateral);
    float px = 1.0 / Resolution.y;

    // First expose the white cut on black. Then the two edges split and throw ink outwards.
    float rise = smoothstep(0.0, 0.24, Progress);
    float grow = smoothstep(0.14, 0.96, Progress);
    float extension = rise * length(scale);
    float tip = max(-along, along - span) - extension;
    float height = clamp(along / max(0.45, min(span, 1.1)), 0.0, 1.4);
    float reach = max(1.0, scale.x);
    float grain = (along - 0.54 * x) * 15.0 + sign(lateral) * 71.0;
    float seed = floor(Progress * 18.0) * 4.2;
    float brush = zig(grain + seed) + 0.40 * zig(grain * 4.5 + seed)
                + 0.16 * zig(grain * 26.0 + seed);
    float split = grow * (0.062 + 0.31 * height + 0.095 * brush);
    float stroke = 0.003 + grow * (0.024 + 0.18 * height) * (1.0 + brush);
    float tooth = grow * reach * max(0.0, brush + 0.12);
    float d = max(tip, max(split - stroke - x, x - split - stroke - tooth));
    float wire = abs(x - split - stroke - tooth * 1.38);
    float splinter = grow * smoothstep(0.10, 0.38, brush) * exp2(-wire / (0.003 + px));
    float core = 1.0 - smoothstep(-px, px, d);
    vec3 red = vec3(1.0, 0.012, 0.03);
    vec3 col = vec3(0.008, 0.0, 0.003) + red * (0.48 * exp2(-abs(d) / 0.05)
             + 0.93 * exp2(-abs(d) / 0.010) + 0.18 * grow * exp2(-x / 0.41));
    col += vec3(1.0, 0.78, 0.72) * (core + splinter);
    col = mix(col, vec3(max(col.r, max(col.g, col.b))), White);
    float fadeStart = mix(0.94, 0.70, White);
    float opacity = smoothstep(0.0, 0.055, Progress) * (1.0 - smoothstep(fadeStart, 1.0, Progress));
    fragColor = vec4(col, opacity);
}
