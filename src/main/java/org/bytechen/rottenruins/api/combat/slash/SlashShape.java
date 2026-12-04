package org.bytechen.rottenruins.api.combat.slash;

/**
 * 挥砍的命中体积形状。
 *
 * <p>{@link #ARC}：环形扇区沿切割平面法线挤出，用 {@code reach / innerReach / arcDegrees / halfThickness} 描述，
 * 适合横砍、劈砍这类扫掠动作。</p>
 *
 * <p>{@link #THRUST}：从 {@code innerReach} 到 {@code reach} 的细长棱柱，横截面半径取 {@code thrustRadius}，
 * 只沿视线做直线贯穿，适合突刺、长柄点刺这类不扫掠的动作。此形状忽略 {@code arcDegrees} 与 {@code halfThickness}
 * （仍参与合法性校验，便于同一份配置切换形状）。</p>
 */
public enum SlashShape {
    ARC,
    THRUST
}
