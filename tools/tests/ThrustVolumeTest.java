import org.bytechen.rottenruins.core.combat.slash.SweptSlashVolume;
import org.bytechen.rottenruins.core.combat.thrust.SweptThrustVolume;

/**
 * 直线突刺体积的纯 JDK 回归用例：不启动 Minecraft，直接 {@code javac} + {@code java} 运行。
 *
 * <pre>
 * javac -d build/thrust-test ^
 *   src/main/java/org/bytechen/rottenruins/core/combat/slash/SweptSlashVolume.java ^
 *   src/main/java/org/bytechen/rottenruins/core/combat/thrust/SweptThrustVolume.java ^
 *   tools/tests/ThrustVolumeTest.java
 * java -cp build/thrust-test ThrustVolumeTest
 * </pre>
 */
public final class ThrustVolumeTest {
    private static final SweptSlashVolume.Vec FORWARD = new SweptSlashVolume.Vec(0, 0, 1);
    private static final SweptSlashVolume.Vec SIDE = new SweptSlashVolume.Vec(1, 0, 0);
    private static int checks;

    public static void main(String[] args) {
        // 匕首参数：reach 2.9、无内半径、横截面半径 0.38
        SweptThrustVolume thrust = new SweptThrustVolume(FORWARD, SIDE, 0, 2.9, 0.38, 0);
        expect(thrust, box(0, 0, 2.0, 0.4, 0.9, 0.4), true, "正前方 2 格的目标");
        expect(thrust, box(0, 0, 2.9, 0.4, 0.9, 0.4), true, "刚好在尖端上的目标");
        expect(thrust, box(0, 0, 4.0, 0.4, 0.9, 0.4), false, "超出 reach 的目标");
        expect(thrust, box(1.5, 0, 2.0, 0.4, 0.9, 0.4), false, "侧向 1.5 格的目标");
        expect(thrust, box(0.6, 0, 2.0, 0.3, 0.9, 0.3), true, "边缘擦到的目标");
        expect(thrust, box(0, 0, -1.5, 0.4, 0.9, 0.4), false, "背后的目标");

        // 内半径：长柄武器“贴身打不到”
        SweptThrustVolume inner = new SweptThrustVolume(FORWARD, SIDE, 1.5, 2.9, 0.38, 0);
        expect(inner, box(0, 0, 0.5, 0.4, 0.9, 0.4), false, "内半径内的贴身目标");
        expect(inner, box(0, 0, 2.2, 0.4, 0.9, 0.4), true, "内半径之外的目标");

        // 切割平面偏移：整体抬高一格后，脚下的小目标应当被排除
        SweptThrustVolume lifted = new SweptThrustVolume(FORWARD, SIDE, 0, 2.9, 0.38, 1.0);
        expect(lifted, box(0, 0, 2.0, 0.2, 0.2, 0.2), false, "抬高一格后脚边目标被排除");
        expect(lifted, box(0, 1.0, 2.0, 0.2, 0.2, 0.2), true, "抬高一格后同一高度的目标仍命中");

        // 大碰撞箱：中心在范围外、但碰撞箱探进棱柱仍应命中（与扇形同一约定）
        expect(thrust, box(0, 0, 3.1, 1.6, 2.5, 1.6), true, "大碰撞箱边缘进入棱柱");

        System.out.println("Thrust volume checks passed: " + checks);
    }

    private static SweptSlashVolume.Box box(double x, double y, double z, double hx, double hy, double hz) {
        return new SweptSlashVolume.Box(new SweptSlashVolume.Vec(x, y, z), new SweptSlashVolume.Vec(hx, hy, hz));
    }

    private static void expect(SweptThrustVolume volume, SweptSlashVolume.Box box, boolean intersects, String label) {
        checks++;
        boolean actual = volume.intersects(box);
        if (actual != intersects) {
            throw new AssertionError(label + ": expected " + intersects + " but was " + actual);
        }
    }
}
