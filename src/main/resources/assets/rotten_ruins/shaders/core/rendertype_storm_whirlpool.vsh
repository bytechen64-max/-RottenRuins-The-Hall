#version 150 core

// ────────────────────────────────────────────────────────────
//  风暴潮 · 涡流（顶点阶段）
//
//  顶点喂的是**相机相对世界坐标**（Java 侧已经把 -camera 平移进
//  PoseStack），所以这里只乘 ProjMat，不碰 ModelViewMat。
//
//  属性复用约定（与 rendertype_verdict_field 一致）：
//    Color.r = 极坐标 u（圆盘：径向 0..1；水壁：环向 0..1）
//    Color.g = 极坐标 v（圆盘：角度 0..1；水壁：高度 0..1）
//    Color.b = 模式位（0 = 地面圆盘，1 = 竖直水壁）
//  片元阶段靠 Color.b 分支，一个 buffer 里两种几何混着发都行。
// ────────────────────────────────────────────────────────────

in vec3 Position;
in vec4 Color;
in vec3 Normal;

uniform mat4 ProjMat;

out vec4 vertexColor;
out vec3 vAux;

void main() {
    gl_Position = ProjMat * vec4(Position, 1.0);
    vertexColor = Color;
    vAux        = Normal;
}
