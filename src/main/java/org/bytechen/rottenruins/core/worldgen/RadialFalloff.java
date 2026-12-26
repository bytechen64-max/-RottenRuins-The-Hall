package org.bytechen.rottenruins.core.worldgen;

/**
 * 世界中心的径向大陆分布：内圈陆地加密、外圈单调收敛到常量海洋。
 * <p>
 * 血肉庭园原本让大陆噪声在整个世界里均匀分布——任意远处都有同样比例的陆地和浮岛，
 * 玩家走多远都不会感到「离开中心」。这里把大陆值按到世界原点 (0,0) 的水平半径做一次重映射：
 * <ul>
 *   <li>半径 {@code <= INNER_RADIUS}：整片抬高 {@link #CENTER_BOOST}，陆地成片、浮岛密集；</li>
 *   <li>{@code INNER_RADIUS ~ OUTER_RADIUS}：向 {@link #OCEAN_VALUE} 平滑过渡，陆地比例单调下降；</li>
 *   <li>{@code >= OUTER_RADIUS}：不同半径上的大陆值被压成同一个常量，噪声方差归零——
 *       地貌不再是「偶尔露头的岛」，而是连续外海。</li>
 * </ul>
 * 半径是各向同性的圆环，边界不是硬切：{@code OUTER_RADIUS} 之外仍保留海盆起伏，
 * 只是不再有陆地。由于同一个重映射后的值同时驱动群系气候与地形密度，
 * 群系、海岸线与浮岛强度会一起向外衰减，不会各自漂移。
 * <p>
 * 纯 Java：不含游戏类型、随机源或世界对象，坐标由调用方传入。
 */
public final class RadialFalloff {

    /** 内圈半径：此范围内给出满额中心加成。 */
    public static final double INNER_RADIUS = 1500.0D;

    /** 外圈半径：此半径之外大陆值被完全压成海洋常量。 */
    public static final double OUTER_RADIUS = 5600.0D;

    /** 中心加成：内圈大陆值整体抬高，陆地更密。 */
    public static final double CENTER_BOOST = 0.22D;

    /** 外圈常量：足够深的外海，保证几乎全是海洋。 */
    public static final double OCEAN_VALUE = -0.55D;

    private RadialFalloff() {}

    /** 0 = 世界中心（满额加成），1 = 外圈及以外（完全海洋）。 */
    public static double blend(double x, double z) {
        double radius = Math.hypot(x, z);
        return smooth((radius - INNER_RADIUS) / (OUTER_RADIUS - INNER_RADIUS));
    }

    /** 把原始大陆噪声重映射为径向衰减后的大陆值。 */
    public static double continent(double continent, double x, double z) {
        double t = blend(x, z);
        return mix(continent + CENTER_BOOST * (1.0D - t), OCEAN_VALUE, t);
    }

    private static double smooth(double t) {
        t = Math.max(0.0D, Math.min(1.0D, t));
        return t * t * (3.0D - 2.0D * t);
    }

    private static double mix(double a, double b, double t) {
        return a + (b - a) * t;
    }
}
