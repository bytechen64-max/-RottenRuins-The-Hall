#version 150

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;

uniform sampler2D Sampler2;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int FogShape;

out vec2 point;
out vec4 tint;
out float distanceToEye;
flat out vec4 atlas;
flat out vec4 fx;

void main() {
    vec4 view = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * view;
    distanceToEye = FogShape == 0 ? length(view.xyz) : max(length(view.xz), abs(view.y));
    tint = texelFetch(Sampler2, (UV2 & 255) / 16, 0);
    tint.a *= Color.a;

    // Allow a vanilla glyph if another renderer replaced only the vertex hook.
    if (UV0.x < 262144.0) {
        point = UV0;
        fx = vec4(0.0);
        atlas = vec4(0.0);
        tint.rgb *= Color.rgb;
        return;
    }

    vec2 edges = UV0 - vec2(262144.0);
    vec2 lo = floor(edges / 512.0);
    atlas = vec4(lo, mod(edges, 512.0) - lo);
    vec3 bytes = floor(Color.rgb * 255.0 + 0.5);
    fx = vec4(bytes.r, (bytes.g * 256.0 + bytes.b) * (12.0 / 65535.0),
              float((UV2.x >> 8) & 255), float((UV2.y >> 8) & 255) / 127.0);
    int corner = gl_VertexID & 3;
    point = vec2(corner >= 2 ? 1.25 : -0.25, corner == 1 || corner == 2 ? 1.25 : -0.25);
}
