#version 150

in vec2 texCoord;
uniform vec2 ImpactUV;
uniform vec2 ScreenSize;
uniform float Time;
uniform float uIntensity;
out vec4 fragColor;

float hash(float n) {
    return fract(sin(n * 127.1 + 31.7) * 43758.5453);
}

float noise(float x) {
    float i = floor(x);
    float u = fract(x);
    return mix(hash(i), hash(i + 1.0), u * u * (3.0 - 2.0 * u));
}

// Distance from the edge of a broad, tapered brush mark, in half-screen heights.
float brushEdge(float angle, float radius, float axis, float width, float tip) {
    return abs(angle - axis) * radius - width * (radius - tip);
}

// Each angular lane carries its own elongated flecks. Their tips travel away from the hit.
float streaks(float angle, float radius, float t, float density, float seed, float aa) {
    float lane = angle * density;
    float id = floor(lane) + seed;
    float offset = 0.28 + 0.44 * hash(id);
    float speed = 11.0 + 7.0 * hash(id + 13.0);
    float along = fract(hash(id + 41.0) + (speed * t - radius) / 4.8);
    float lengthFraction = 0.24 + 0.42 * hash(id + 73.0);
    float taper = smoothstep(0.0, 0.06, along) * (1.0 - smoothstep(0.08, lengthFraction, along));
    float width = (0.06 + 0.19 * hash(id + 97.0)) * taper;
    float distanceToLine = (abs(fract(lane) - offset) - width) * radius / density;
    return (1.0 - smoothstep(-aa, aa, distanceToLine)) * smoothstep(0.0, 0.15, taper);
}

void main() {
    vec2 aspect = vec2(ScreenSize.x / max(ScreenSize.y, 1.0), 1.0);
    vec2 p = (texCoord - ImpactUV) * aspect * 2.0;
    float radius = length(p);
    float angle = atan(p.y, max(abs(p.x), 0.0001));
    float side = step(0.0, p.x);
    float t = clamp(Time, 0.0, 1.0);
    float aa = 1.35 / max(ScreenSize.y, 1.0);
    float travel = radius - 13.0 * t;
    float bearing = angle + 5.0 * side;
    float fibers = noise(bearing * 390.0) - 0.5;
    float drag = noise(bearing * 28.0 + travel * 0.74) - 0.5;

    // Leave a white gap between the upper blade and the heavier lower sweep.
    float upperAxis = -0.263 + 0.019 * sin(17.0 * t + side);
    float lowerAxis = mix(0.584, 0.695, side) + 0.035 * sin(13.0 * t + 2.0 * side);
    float tip = 0.095 + 0.055 * drag + 0.045 * fibers;
    float upper = brushEdge(angle, radius, upperAxis, 0.098, tip);
    float lower = brushEdge(angle, radius, lowerAxis, mix(0.32, 0.19, side), tip * 1.35);
    float edge = min(upper, lower);
    float fray = (0.014 * fibers + 0.012 * drag) * radius;
    float ink = 1.0 - smoothstep(-aa, aa, edge + fray);

    // Fine black strands extend the silhouette. White scratches split the solid ink.
    float fringe = 1.0 - smoothstep(0.015, 0.17, abs(edge));
    float strands = streaks(angle, radius, t, 98.0, 57.0 * side, aa);
    float shards = streaks(angle, radius, t, 22.0, 153.0 + 83.0 * side, aa);
    float splinters = max(strands * fringe, shards * (1.0 - smoothstep(0.04, 0.23, edge)));
    ink = max(ink, splinters);
    float slash = abs(angle - upperAxis - 0.061) * radius;
    float cut = 1.0 - smoothstep(0.002, 0.002 + aa, slash);
    float scratches = streaks(angle, radius, t, 135.0, 279.0 + 39.0 * side, aa);
    ink *= 1.0 - max(cut, scratches * fringe) * smoothstep(0.18, 0.75, radius);

    // Launch the marks at staggered speeds along their axes, with no circular wavefront.
    float extent = length(max(ImpactUV, 1.0 - ImpactUV) * aspect * 2.0);
    float reach = extent * (0.12 + t * (19.0 + 13.0 * noise(bearing * 14.0)));
    ink *= (1.0 - smoothstep(reach, reach + 0.085, radius)) * smoothstep(0.035, 0.095, radius);
    float black = smoothstep(0.36, 0.64, ink);
    fragColor = vec4(vec3(1.0 - black), uIntensity);
}
