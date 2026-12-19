#version 150 core

uniform sampler2D SceneTexture;
uniform float uIntensity;
uniform float uTime;

in vec2 vUV;
in vec4 vColor;

out vec4 fragColor;

void main() {
    vec3 col = texture(SceneTexture, vUV).rgb;
    float lum = dot(col, vec3(0.299, 0.587, 0.114));
    float l = clamp((lum - 0.5) * 1.15 + 0.5, 0.0, 1.0);
    vec3 bw = vec3(l);
    fragColor = vec4(mix(col, bw, clamp(uIntensity, 0.0, 1.0)), 1.0);
}
