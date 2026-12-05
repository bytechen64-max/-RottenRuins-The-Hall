#version 150 core

// ═══════════════════════════════════════════════════════════════════════════
//  null · 屏幕黑块（顶点阶段）
//
//  几何是屏幕空间里的一个四边形：[0,1]² 归一化坐标，由 NullScreenCover 在
//  AFTER_LEVEL 用临时正交投影画出来。所以这里只需要 ProjMat * Position ——
//  不读 ModelViewMat，也就不受世界 pass 残留的相机矩阵影响。
// ═══════════════════════════════════════════════════════════════════════════

in vec3 Position;
in vec2 UV0;

uniform mat4 ProjMat;

out vec2 vUV;

void main() {
    gl_Position = ProjMat * vec4(Position.xy, 0.0, 1.0);
    vUV = UV0;
}
