import org.bytechen.rottenruins.client.combat.slash.trail.anchors.BoneTrail;
import org.bytechen.rottenruins.client.combat.slash.trail.anchors.TrailRibbonGeometry;
import org.joml.Matrix4f;
import org.joml.Vector3d;

/** Standalone JOML regression checks for the two animated blade pivots. */
public final class BoneTrailTest {
    private static void pose(BoneTrail trail, double time, float angle, float rootYaw, double worldX) {
        Matrix4f root = new Matrix4f().translation(rootYaw, .75F, 0).rotateY(rootYaw);
        Matrix4f grip = new Matrix4f(root).translate(.5F, 1, 0).rotateZ(angle);
        Matrix4f tip = new Matrix4f(grip).translate(1.5F, 0, 0);
        trail.sample(time, root, grip, tip, world(grip, worldX), world(tip, worldX));
    }

    private static Vector3d world(Matrix4f bone, double x) {
        return new Vector3d(x + bone.m30(), 64 + bone.m31(), bone.m32());
    }

    private static void check(boolean passed, String message) {
        if (!passed) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        for (int frames : new int[]{1, 3, 12}) {
            BoneTrail trail = new BoneTrail(.35, 2.5);
            for (int i = 0; i <= frames; i++) {
                float t = i / (float) frames;
                pose(trail, t, .1F * t, t, 20_000_000 + t);
            }
            check(trail.samples(1, 5).isEmpty(), "root motion and slow blade");
            for (int i = 1; i <= frames; i++) {
                float t = i / (float) frames;
                pose(trail, 1 + t, .1F + t, 1, 20_000_001);
            }
            var samples = trail.samples(2, 5);
            check(samples.size() >= 3 && samples.get(0).time() == 1, "speed independent of frame rate");
            for (var row : samples) {
                check(Math.abs(row.points().get(0).distance(row.points().get(1)) - 1.5) < 1e-5,
                        "length preserved during sweep");
            }
            var sections = TrailRibbonGeometry.sections(samples);
            var last = sections.get(sections.size() - 1);
            var ends = samples.get(samples.size() - 1).points();
            check(last.get(0).equals(ends.get(0)) && last.get(last.size() - 1).equals(ends.get(1)),
                    "grip and tip stay on the ribbon edges");
            pose(trail, 2, -1, 0, 0);
            check(trail.samples(2, 5).equals(samples), "duplicate render ignored");
            pose(trail, 3, 1.11F, 1, 20_000_001);
            pose(trail, 4, 1.13F, 1, 20_000_001);
            pose(trail, 4.5, 1.55F, 1, 20_000_001);
            check(trail.samples(4.5, 5).get(0).time() == 1, "brief slowdown does not split swing");
            pose(trail, 6, 1.55F, 1, 20_000_001);
            pose(trail, 7.5, 1.55F, 1, 20_000_001);
            var fading = trail.samples(7.5, 5);
            check(fading.get(fading.size() - 1).time() == 6, "grace expires without extending the tail");
            pose(trail, 8, 2, 1, 20_000_001);
            check(trail.samples(8, 5).get(0).time() == 7.5, "next swing starts separately");
            pose(trail, 8.5, 3, 1, 20_000_030);
            check(trail.samples(8.5, 5).isEmpty(), "teleport");
            pose(trail, 9, 1, 1, 20_000_030);
            pose(trail, 12, 2, 1, 20_000_030);
            check(trail.samples(12, 5).isEmpty(), "off-screen gap");
        }
        System.out.println("BoneTrailTest passed");
    }
}
