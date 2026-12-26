#version 150 core

in vec3 Position;
in vec4 Color;
in vec2 UV0;
uniform mat4 RiftToClip;

out vec3 localPos;
out vec2 uv;
flat out int material;
flat out float energy;

void main() {
    localPos = Position;
    uv = UV0;
    material = int(Color.r * 255.0 + 0.5);
    energy = Color.g;
    gl_Position = RiftToClip * vec4(Position, 1.0);
}
