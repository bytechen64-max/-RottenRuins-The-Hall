#version 150 core

// ────────────────────────────────────────────────────────────
//  风暴潮 · 涡流（片元阶段，全程序化，不采样贴图）
//
//  两层几何共用这一个着色器：
//    ① 地面圆盘  —— 同心水环 + 三条螺旋臂 + 中心涡眼
//    ② 竖直薄壁  —— 环向拉长的水柱条纹，底亮顶淡
//
//  所有 alpha 都在这里算，Java 只给强度/寿命/配色。这样"大部分透明、
//  外圈明显、内圈几乎看不见"的观感可以直接按半径曲线调，不用改模型。
// ────────────────────────────────────────────────────────────

uniform float uTime;        // 秒，持续累加（决定旋转与流动）
uniform float uIntensity;   // 0..1 总强度（Java 侧已含淡入淡出）
uniform float uProgress;    // 0..1 生命周期进度
uniform vec3  uDeepColor;   // 涡底深水色
uniform vec3  uMidColor;    // 中圈水体色
uniform vec3  uFoamColor;   // 泡沫/高光色

in vec4 vertexColor;
in vec3 vAux;

out vec4 fragColor;

#define PI 3.14159265

// 以 r 为中心的环形高斯带，width 越大越胖
float ringBand(float r, float center, float width) {
    float d = (r - center) / max(width, 1e-4);
    return exp(-d * d);
}

void main() {
    float I = max(uIntensity, 0.0);
    if (I <= 0.003) discard;

    float mode = vertexColor.b;

    if (mode < 0.5) {
        // ── ① 地面圆盘 ──
        float r = clamp(vertexColor.r, 0.0, 1.2);
        float a = vertexColor.g * PI * 2.0;

        // 三条螺旋臂：角度 + 半径 + 时间 一起推进，看起来是"往里卷"
        float swirl = a * 3.0 - r * 8.0 + uTime * 4.6;
        float arm   = 0.5 + 0.5 * sin(swirl);
        float arm2  = 0.5 + 0.5 * sin(swirl * 1.7 + 1.9);

        // 圆盘外缘柔和收边（1.0 是逻辑半径，网格给到 1.06 留一点余量）
        float body = (1.0 - smoothstep(0.94, 1.04, r));

        float rim   = ringBand(r, 0.90, 0.075);                     // 外沿亮环
        float foam1 = ringBand(r, 0.64, 0.055) * (0.30 + 0.70 * arm);
        float foam2 = ringBand(r, 0.38, 0.050) * (0.25 + 0.75 * arm2);
        float water = (1.0 - smoothstep(0.58, 0.96, r)) * (0.30 + 0.55 * arm);

        // 涡眼：中心压暗 + 大比例抽掉 alpha，读起来是"往下吸的洞"
        float hole = (1.0 - smoothstep(0.04, 0.34, r));

        float alpha = (rim * 0.95 + foam1 * 0.60 + foam2 * 0.42 + water * 0.20) * body;
        alpha *= (1.0 - 0.80 * hole);

        vec3 col = mix(uMidColor, uFoamColor,
                       clamp(rim * 1.15 + foam1 * 0.85 + foam2 * 0.55, 0.0, 1.0));
        col = mix(uDeepColor, col, smoothstep(0.03, 0.55, r));
        // 螺旋臂尖端再补一层高光
        col += uFoamColor * pow(arm, 9.0) * smoothstep(0.10, 0.85, r) * 0.30;

        float fade = smoothstep(0.0, 0.10, uProgress)
                   * (1.0 - smoothstep(0.86, 1.0, uProgress));

        fragColor = vec4(col * (0.85 + 0.55 * I), clamp(alpha * I * fade, 0.0, 1.0));
    } else {
        // ── ② 竖直薄壁 ──
        float u = vertexColor.r;   // 环向 0..1
        float h = clamp(vertexColor.g, 0.0, 1.0);   // 0 = 贴地

        float streak  = 0.5 + 0.5 * sin(u * PI * 2.0 * 12.0 + uTime * 6.4 + h * 9.0);
        float streak2 = 0.5 + 0.5 * sin(u * PI * 2.0 * 7.0 - uTime * 4.2 + h * 4.6);

        // 底部浓、顶部几乎散掉
        float dens  = mix(0.55, 0.03, smoothstep(0.0, 1.0, h));
        float alpha = dens * (0.45 + 0.55 * streak * streak2)
                    * (1.0 - smoothstep(0.55, 1.0, h));

        vec3 col = mix(uFoamColor, uMidColor, smoothstep(0.0, 0.70, h));

        float fade = smoothstep(0.0, 0.12, uProgress)
                   * (1.0 - smoothstep(0.82, 1.0, uProgress));

        fragColor = vec4(col * (0.90 + 0.45 * I), clamp(alpha * I * fade, 0.0, 1.0));
    }
}
