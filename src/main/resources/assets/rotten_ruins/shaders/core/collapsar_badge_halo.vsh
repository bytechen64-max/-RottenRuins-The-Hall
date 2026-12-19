#version 150 core

// 坍缩彩章的旧版同款彩虹光环：标准世界空间顶点变换，自转由 Curios 渲染姿态提供。
in vec3 Position;
in vec2 UV0;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec2 texCoord;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    texCoord = UV0;
}
