#version 150
in vec4 vertexColor;
in vec2 texCoord;
uniform vec4 ColorModulator;
uniform float TrailTime;
uniform vec4 TrailShape; // core width, fill, glow, turbulence
uniform vec4 TrailStyle; // brightness, flow speed, tail exponent, current cut progress
out vec4 fragColor;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1,311.7))) * 43758.5453);
}

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f*f*(3.0-2.0*f);
    return mix(mix(hash(i),hash(i+vec2(1,0)),f.x),
               mix(hash(i+vec2(0,1)),hash(i+vec2(1,1)),f.x),f.y);
}

float stroke(float d, float width) {
    float x = d / max(width,0.001);
    return exp(-x*x);
}

void main() {
    float u = clamp(texCoord.x,0.0,1.0);
    float v = clamp(texCoord.y,0.0,1.0);
    float clock = TrailTime * TrailStyle.y;
    float taper = smoothstep(0.0,0.46,u) * (1.0-smoothstep(0.83,1.02,u));
    float width = TrailShape.x * (0.38+0.62*taper);
    float rim = 0.897 + 0.016*sin(5.4*u) - 0.042*(1.0-u)*(1.0-u);
    float d = rim-v;
    float core = stroke(d,width*0.67);
    float bevel = stroke(d-width,width*1.2);
    float halo = stroke(d,width*2.25+0.025) * TrailShape.z;
    float hairline = stroke(d+0.053+0.024*sin(9.0*u),0.007)
                   * smoothstep(0.23,0.68,0.5+0.5*sin(u*26.0-clock*3.0));

    // Parallel sheets split away from the blade. Only the inner wake erodes.
    float flow = noise(vec2(u*8.0-clock*0.85,v*5.0+clock*0.48));
    float grain = noise(vec2(u*31.0+d*12.0-clock*1.6,d*11.0));
    float depth = d / (0.23 + 0.77*taper);
    float cut = 0.39 + 0.10*sin(u*15.0+clock*1.7)
              + TrailShape.w * (flow-0.5+0.42*(grain-0.5));
    float body = smoothstep(-0.01,0.035,d) * (1.0-smoothstep(0.07,max(0.12,cut+0.28),depth));
    float vein = 0.18 + 0.068*sin(9.0*u-clock*2.1) + TrailShape.w*0.12*(flow-0.5);
    float echo = stroke(depth-vein,0.019) * (0.38+0.62*flow)
               + stroke(depth-0.37-0.11*cos(12.0*u+clock),0.011) * smoothstep(0.23,0.68,grain);
    float lines = pow(0.5+0.5*sin(depth*72.0+u*17.0+flow*5.0-clock*3.0),10.0);
    float wake = body * TrailShape.y * (0.41 + 0.56*flow + 0.55*lines);
    float shards = smoothstep(0.67,0.85,grain) * stroke(depth-cut,0.108) * TrailShape.w;

    // The glint follows the live blade, independently of the wall-clock noise.
    float front = TrailStyle.w > 0.0 ? TrailStyle.w : 1.0;
    float shine = stroke(u-front*0.88,0.055);
    float flash = shine*stroke(d,0.17) + 0.60*stroke(u-front*0.88,0.007)*stroke(d,0.24);
    float envelope = pow(smoothstep(0.0,0.29,u),TrailStyle.z)*(1.0-smoothstep(0.97,1.0,u));
    float energy = core + 0.65*bevel + halo + wake + 0.55*echo + 0.47*hairline
                 + shards + 0.42*flash*TrailShape.z;
    float alpha = clamp(energy*envelope,0.0,1.0)*vertexColor.a;
    if (alpha < 0.003) discard;

    vec3 hue = vertexColor.rgb;
    vec3 shadow = hue*hue*hue*0.63;
    vec3 face = mix(shadow,hue*hue,clamp(0.36+flow*0.34+bevel*0.49+lines*0.16,0.0,1.0));
    vec3 palette = mix(face,hue,clamp(0.84*echo+0.61*hairline+shards,0.0,1.0));
    palette = mix(palette,vec3(1.0),clamp(0.91*core+0.78*flash,0.0,1.0));
    fragColor = vec4(palette*TrailStyle.x,alpha)*ColorModulator;
}
