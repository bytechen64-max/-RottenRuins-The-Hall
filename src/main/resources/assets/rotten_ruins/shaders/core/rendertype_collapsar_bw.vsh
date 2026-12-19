#version 150 core

in vec3 Position;
in vec4 Color;

uniform mat4 ProjMat;

out vec2 vUV;
out vec4 vColor;

void main() {
    gl_Position = ProjMat * vec4(Position.xy, 0.0, 1.0);
    vUV = Position.xy;
    vColor = Color;
}
