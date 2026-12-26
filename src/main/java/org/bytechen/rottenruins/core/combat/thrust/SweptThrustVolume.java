package org.bytechen.rottenruins.core.combat.thrust;

import org.bytechen.rottenruins.core.combat.slash.SweptSlashVolume;

/**
 * 直线突刺的命中体积：从 {@code innerReach} 到 {@code reach} 的一段有向长方棱柱，横截面半径 {@code radius}。
 *
 * <p>与扇形挥砍不同，突刺不扫掠，所以用 OBB（有向包围盒）与目标轴对齐碰撞箱做分离轴检测。
 * 坐标同样以起手者眼睛为原点，{@code forward} 与 {@code side} 必须正交归一；{@code planeOffset}
 * 沿两者叉积方向平移整个棱柱（负值压向脚边、正值抬向头部）。</p>
 *
 * <p>纯 Java，不依赖 Minecraft：与 {@link SweptSlashVolume} 共用坐标与盒类型。</p>
 */
public final class SweptThrustVolume {
    private static final double EPSILON = 1.0e-8;
    private static final SweptSlashVolume.Vec[] WORLD_AXES = {
            new SweptSlashVolume.Vec(1, 0, 0),
            new SweptSlashVolume.Vec(0, 1, 0),
            new SweptSlashVolume.Vec(0, 0, 1)};

    private final SweptSlashVolume.Vec center;
    private final SweptSlashVolume.Vec[] axes;
    private final double[] halfExtents;

    public SweptThrustVolume(SweptSlashVolume.Vec forward, SweptSlashVolume.Vec side,
                             double innerReach, double reach, double radius, double planeOffset) {
        if (!Double.isFinite(innerReach + reach + radius + planeOffset) || reach <= 0 || innerReach < 0
                || innerReach >= reach || radius <= 0 || radius > 2 || Math.abs(planeOffset) > reach
                || Math.abs(forward.dot(forward) - 1) > 1.0e-6 || Math.abs(side.dot(side) - 1) > 1.0e-6
                || Math.abs(forward.dot(side)) > 1.0e-6) {
            throw new IllegalArgumentException("Invalid thrust volume");
        }
        SweptSlashVolume.Vec normal = forward.cross(side);
        double length = reach - innerReach;
        this.center = forward.mul((innerReach + reach) * 0.5).add(normal.mul(planeOffset));
        this.axes = new SweptSlashVolume.Vec[]{forward, side, normal};
        this.halfExtents = new double[]{length * 0.5, radius, radius};
    }

    /** {@code box} 的坐标与该体积同源：都相对于起手位置。 */
    public boolean intersects(SweptSlashVolume.Box box) {
        double[] extents = {box.halfSize().x(), box.halfSize().y(), box.halfSize().z()};
        double[] translation = {
                box.center().x() - center.x(),
                box.center().y() - center.y(),
                box.center().z() - center.z()};
        double[][] rotation = new double[3][3];
        double[][] absolute = new double[3][3];
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                rotation[i][j] = WORLD_AXES[i].dot(axes[j]);
                absolute[i][j] = Math.abs(rotation[i][j]) + EPSILON;
            }
        }
        // 世界轴：棱柱在这些轴上的投影半径
        for (int i = 0; i < 3; i++) {
            double prismRadius = halfExtents[0] * absolute[i][0] + halfExtents[1] * absolute[i][1]
                    + halfExtents[2] * absolute[i][2];
            if (Math.abs(translation[i]) > extents[i] + prismRadius) return false;
        }
        // 棱柱自身三轴：碰撞箱在这些轴上的投影半径
        for (int j = 0; j < 3; j++) {
            double boxRadius = extents[0] * absolute[0][j] + extents[1] * absolute[1][j] + extents[2] * absolute[2][j];
            double separation = translation[0] * rotation[0][j] + translation[1] * rotation[1][j]
                    + translation[2] * rotation[2][j];
            if (Math.abs(separation) > boxRadius + halfExtents[j]) return false;
        }
        // 九条叉积轴
        return !crossSeparated(rotation, absolute, translation, extents, 0, 0)
                && !crossSeparated(rotation, absolute, translation, extents, 0, 1)
                && !crossSeparated(rotation, absolute, translation, extents, 0, 2)
                && !crossSeparated(rotation, absolute, translation, extents, 1, 0)
                && !crossSeparated(rotation, absolute, translation, extents, 1, 1)
                && !crossSeparated(rotation, absolute, translation, extents, 1, 2)
                && !crossSeparated(rotation, absolute, translation, extents, 2, 0)
                && !crossSeparated(rotation, absolute, translation, extents, 2, 1)
                && !crossSeparated(rotation, absolute, translation, extents, 2, 2);
    }

    /** 世界轴 {@code i} 与棱柱轴 {@code j} 的叉积轴是否构成分离。 */
    private boolean crossSeparated(double[][] rotation, double[][] absolute, double[] translation,
                                   double[] extents, int i, int j) {
        int i1 = (i + 1) % 3;
        int i2 = (i + 2) % 3;
        int j1 = (j + 1) % 3;
        int j2 = (j + 2) % 3;
        double boxRadius = extents[i1] * absolute[i2][j] + extents[i2] * absolute[i1][j];
        double prismRadius = halfExtents[j1] * absolute[i][j2] + halfExtents[j2] * absolute[i][j1];
        double separation = translation[i2] * rotation[i1][j] - translation[i1] * rotation[i2][j];
        return Math.abs(separation) > boxRadius + prismRadius;
    }
}
