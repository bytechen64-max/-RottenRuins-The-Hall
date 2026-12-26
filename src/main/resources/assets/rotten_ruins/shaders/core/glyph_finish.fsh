#version 150

uniform sampler2D Sampler0;
uniform int Intensity;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;

in vec2 point;
in vec4 tint;
in float distanceToEye;
flat in vec4 atlas; // texel origin, size
flat in vec4 fx;    // preset, seconds, local ordinal, amplitude
out vec4 fragColor;

const float TAU = 6.2831853;

float sat(float x) { return clamp(x, 0.0, 1.0); }
float wave(float t) { return 0.5 + 0.5 * sin(TAU * t); }
float band(float d, float r) { return 1.0 - smoothstep(0.0, r, abs(d)); }

float hash(vec2 p) {
    vec3 a = fract(p.xyx * vec3(0.1031, 0.1030, 0.0973));
    a += dot(a, a.yzx + 33.33);
    return fract((a.x + a.y) * a.z);
}

// Match each scrolling lattice to the 12-second packed clock.
float noise(vec2 p, vec2 period) {
    vec2 i = floor(p), f = fract(p);
    vec2 a = mod(i,period), b = mod(i + 1.0,period);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(a), hash(vec2(b.x,a.y)), f.x),
               mix(hash(vec2(a.x,b.y)), hash(b), f.x), f.y);
}

float star(vec2 d, float r) {
    vec2 q = abs(d) / r;
    return max(band(length(q), 0.48), max(band(q.x, 0.17) * band(q.y, 1.6),
                                           band(q.y, 0.17) * band(q.x, 1.6)));
}

// Discard samples outside this glyph, even for the glow and displaced cuts.
float ink(vec2 p) {
    if (any(lessThan(p, vec2(0))) || any(greaterThanEqual(p, vec2(1)))) return 0.0;
    vec4 texel = texelFetch(Sampler0, ivec2(atlas.xy + floor(p * atlas.zw)), 0);
    return Intensity == 1 ? texel.r : texel.a;
}

vec4 shade() {
    int mode = int(fx.x);
    float t = fx.y, i = fx.z, amp = fx.w;
    float seed = hash(vec2(i, 2.0));
    // Fade wide accents as the projected glyph falls below 30 physical pixels.
    float footprint = max(length(dFdx(point)), length(dFdy(point)));
    float small = smoothstep(0.032, 0.070, footprint);
    float stroke = 1.0 - 0.48 * small;
    vec2 p = point;
    float x = p.x + i, y = p.y;
    float beat = 0.0;
    float water = 0.48 + 0.14 * sin(TAU * (x * 0.43 - t * 0.75))
                       + 0.05 * sin(TAU * (x * 1.3 + t));
    if (mode == 6) {
        // Cut only narrow rows. A solid centre survives the interference.
        float tick = floor(t * 9.0);
        float tear = hash(vec2(floor(i / 3.0), tick));
        float cut = band(y - fract(tear * 7.0), 0.115);
        beat = smoothstep(0.46, 0.78, tear) * cut;
        p.x += (tear > 0.72 ? 0.135 : -0.105) * beat * amp * stroke;
    } else if (mode == 5) {
        p.x += 0.026 * amp * stroke * sin(19.0 * y + TAU * t) * smoothstep(water, water + 0.12, y);
    }

    float mask = ink(p);
    vec2 d = max(vec2(0.045), 0.66 / max(atlas.zw, vec2(6.0)));
    float l = ink(p - vec2(d.x, 0)), r = ink(p + vec2(d.x, 0));
    float u = ink(p - vec2(0, d.y)), b = ink(p + vec2(0, d.y));
    float nearInk = max(max(l, r), max(u, b));
    vec2 e = max(d * 1.6, vec2(0.097));
    float farInk = 0.25 * (ink(p + e) + ink(p - e) +
                           ink(p + vec2(e.x, -e.y)) + ink(p + vec2(-e.x, e.y)));
    float halo = 0.13 * (l + r + u + b) + 0.31 * farInk;
    vec3 fill, glow;
    vec3 accent = vec3(1.0);
    float spark = 0.0;
    float rim = 0.0;

    if (mode == 1) {
        // Hammered gold, a dark reflection line and two travelling specular bands.
        float h = y + 0.045 * sin(x * 3.2 + t * TAU / 3.0);
        float sweep = fract((x + y * 0.36) / 8.0 - t / 3.0 + 0.5) - 0.5;
        float shine = band(sweep, 0.093) + 0.56 * band(sweep + 0.124, 0.022);
        fill = mix(vec3(1.0,0.97,0.67), vec3(1.0,0.61,0.12), smoothstep(0.08,0.45,h));
        fill = mix(fill, vec3(0.58,0.21,0.035), smoothstep(0.44,0.52,h));
        fill = mix(fill, vec3(1.0,0.83,0.31), smoothstep(0.51,0.85,h));
        fill += vec3(0.34,0.28,0.18) * (1.0 - u) + shine * vec3(0.75,0.8,0.82);
        glow = vec3(1.0,0.48,0.025);
        halo *= 0.62 + 1.35 * shine;
        spark = star(p - vec2(0.69,0.03),0.18) * band(sweep, 0.12);
        accent = vec3(1.0,1.0,0.82);
    } else if (mode == 2) {
        // Two speeds of rising convection pull the silhouette into tongues of flame.
        float n = 0.68 * noise(vec2(x*4.2, y*2.1 + t*3.0),vec2(2048,36))
                + 0.32 * noise(vec2(x*8.5, y*3.9 + t*5.0),vec2(4096,60));
        float heat = sat(0.28 + y*0.62 + (n-0.42)*0.95);
        fill = mix(vec3(0.93,0.075,0.015),vec3(1.0,0.61,0.02),smoothstep(0.15,0.73,heat));
        fill = mix(fill,vec3(1.0,1.0,0.68),smoothstep(0.68,1.0,heat));
        float flame = ink(p + vec2((n-0.5)*0.16,0.075+0.17*n));
        glow = mix(vec3(1.0,0.032,0.003),vec3(1.0,0.46,0.01),n*n);
        halo = halo * 1.14 + flame * smoothstep(0.28,0.79,n) * 0.92;
        float life = fract(t*1.5 + seed);
        spark = band(length(p - vec2(0.2 + seed*0.66 + 0.07*sin(8.0*life),0.22-life*0.42)),0.06) * (1.0-life);
        accent = vec3(1.0,0.85,0.19);
    } else if (mode == 3) {
        // Facets refract at opposite slopes. Light runs along their seams.
        vec2 facets = fract(vec2(2.0*x + 1.1*y, 2.6*y - 1.25*x));
        float cut = facets.x - facets.y;
        float frost = wave(x*0.15 + t/3.0 + y*0.12);
        float flash = band(cut,0.095) + band(facets.y - 0.5,0.05);
        fill = mix(vec3(0.12,0.38,0.94), vec3(0.62,0.98,1.0),
                   sat((1.0-y)*0.66 + 0.38*step(0.0,cut) + 0.24*frost));
        fill += (flash * (0.38 + frost) + (1.0-u)*0.27) * vec3(0.94,1.0,1.0);
        glow = vec3(0.10,0.65,1.0);
        halo *= 0.55 + 0.75*frost;
        float icicle = abs(p.x - (0.22 + seed*0.56)) + (y - 0.88)*0.29;
        spark = band(icicle,0.105) * smoothstep(0.81,0.92,y) * frost;
        accent = vec3(0.75,1.0,1.0);
    } else if (mode == 4) {
        // A moving dark disc cuts through a molten corona.
        float q = fract(i / 6.0 - t / 4.0 + 0.5) - 0.5;
        float transit = band(q,0.205);
        vec2 sun = p - vec2(0.5,0.49);
        sun.x *= clamp(atlas.z/atlas.w,0.75,1.2);
        float dist = length(sun);
        float limb = band(dist - 0.545,0.082) * transit;
        float eclipse = (1.0 - smoothstep(0.40,0.58,dist))*transit;
        float flare = wave(atan(sun.y,sun.x + 0.00001)*1.91 - t*1.5 + dist*1.5);
        fill = mix(vec3(1.0,0.20,0.12),vec3(1.0,0.65,0.27),wave(x*0.17-t*0.5+y*0.56));
        fill = mix(fill,vec3(0.53,0.16,0.52),eclipse);
        fill += vec3(1.0,0.58,0.18) * (limb + 0.32*(1.0-b));
        glow = mix(vec3(1.0,0.02,0.13),vec3(1.0,0.47,0.04),limb);
        halo = 0.85*halo + nearInk*(0.22+0.34*eclipse);
        rim = limb*(0.64 + 0.34*flare);
        float angle = TAU * (t*0.5+i*0.21);
        spark = star(sun-0.54*vec2(cos(angle),sin(angle)),0.15)*transit;
        accent = vec3(1.0,0.68,0.22);
    } else if (mode == 5) {
        float depth = y - water;
        float foam = band(depth,0.066);
        float caustic = band(sin(x*6.5+y*5.0-t*TAU)+cos(y*13.0+x*3.7+t*TAU/2.0),0.36);
        fill = mix(vec3(0.52,1.0,1.0),vec3(0.025,0.83,0.69),smoothstep(-0.25,0.05,depth));
        fill = mix(fill,vec3(0.06,0.32,0.83),smoothstep(0.08,0.6,depth));
        fill += vec3(0.62,1.0,0.92)*(foam + caustic*0.52);
        glow = vec3(0.015,0.96,0.88);
        halo *= 0.8 + 0.75*foam;
        rim = band(depth,0.034) * 0.53 * stroke;
        accent = vec3(0.76,1.0,1.0);
    } else if (mode == 6) {
        float shift = (0.050 + beat*0.088) * amp * (1.0 - 0.28*small);
        float cyan = ink(p + vec2(shift,0)), magenta = ink(p - vec2(shift,0));
        glow = vec3(magenta,cyan,max(cyan,magenta*0.65));
        halo = max(cyan,magenta) * 0.91;
        fill = mix(vec3(0.94,1.0,1.0),vec3(0.86,0.57,1.0),sat(y));
        fill *= 0.78 + 0.22*wave(y*7.0-t*2.0);
        rim = beat * 0.7;
        accent = vec3(0.36,1.0,1.0);
    } else if (mode == 7) {
        float n = noise(vec2(x*4.0,y*4.5-t*1.5),vec2(2048,18));
        float vein = band(n - 0.51,0.12);
        fill = mix(vec3(0.06,0.60,0.23),vec3(0.82,1.0,0.055),sat(n*1.5-y*0.38));
        fill += vec3(0.55,0.58,0.16) * vein;
        float life = fract(seed+t*0.5);
        float dropX = 0.22+0.56*seed;
        float dropY = 0.82 + life*life*0.42;
        float tail = band(p.x-dropX,0.052) * smoothstep(0.72,0.87,y) * step(y,dropY);
        float bead = band(length(p-vec2(dropX,dropY)),0.084);
        glow = vec3(0.45,1.0,0.008);
        halo *= 0.66+0.58*vein;
        spark = max(tail*0.78,bead) * (1.0-smoothstep(0.88,1.0,life));
        accent = vec3(0.86,1.0,0.07);
    } else {
        float mist = noise(vec2(x*1.7 - t*0.5, y*2.3 + t*0.25),vec2(6,3));
        float stream = wave(x*0.3 - t/3.0 + y*0.6 + mist*0.8);
        fill = mix(vec3(0.37,0.39,1.0),vec3(1.0,0.48,0.94),stream);
        fill = mix(fill,vec3(0.55,1.0,1.0),smoothstep(0.52,0.82,mist));
        glow = mix(vec3(0.40,0.14,1.0),vec3(0.91,0.21,1.0),stream);
        halo *= 1.17;
        float orbit = y - 0.5 - 0.51*sin(TAU*(x/4.0 - t/3.0));
        rim = band(orbit,0.037) * 0.66 * stroke;
        float sx = 0.24+seed*0.52;
        float sy = 0.5 + 0.51*sin(TAU*((i+sx)/4.0 - t/3.0));
        spark = star(p-vec2(sx,sy),0.16) * (0.4+0.6*wave(seed+t));
        fill += 0.74 * band(mist-0.49,0.045);
        accent = vec3(1.0,0.94,1.0);
    }

    float border = 1.0 - smoothstep(0.66,0.75,max(abs(point.x-0.5),abs(point.y-0.5)));
    // Keep the solid centre legible behind orbit and scan lines.
    float detail = sat(max(rim * (1.0 - 0.46*mask),spark)*amp)*border;
    fill = mix(fill, max(fill,vec3(0.50,0.43,0.30)), small*0.53);
    float haze = sat(halo*amp)*border*(1.0-0.42*small);
    // Composite translucent glow behind ink, then place highlights on top.
    float a = mask + (1.0-mask)*haze;
    vec3 rgb = fill*mask + glow*haze*(1.0-mask);
    rgb = mix(rgb,accent,detail);
    a = mix(a,1.0,detail);
    return vec4(rgb/max(0.001,a),a);
}

void main() {
    vec4 color;
    if (fx.x < 0.5) {
        color = texture(Sampler0,point);
        if (Intensity == 1) color = color.rrrr;
    } else {
        color = shade();
    }
    color *= tint * ColorModulator;
    if (color.a < 0.055) discard;
    float fog = smoothstep(FogStart,max(FogEnd,FogStart+0.001),distanceToEye);
    fragColor = vec4(mix(color.rgb,FogColor.rgb,fog*FogColor.a),color.a);
}
