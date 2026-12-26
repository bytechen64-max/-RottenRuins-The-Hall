package org.bytechen.rottenruins.client.combat.slash.trail.anchors;

import org.bytechen.rottenruins.core.combat.slash.TrailHistory;
import org.bytechen.rottenruins.core.combat.slash.TrailHistory.Point;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.List;

/** One animated blade. Measure motion in the root's frame, leave the swept surface in the world. */
public final class BoneTrail {
    private static final double MAX_GAP = 2.5;
    private static final double MAX_STEP = 6;
    private static final int MAX_SAMPLES = 160;

    private record Frame(double time, Vector3f localGrip, Vector3f localTip, Vector3d grip, Vector3d tip) {}

    private final double minSpeed;
    private final double graceTicks;
    private final TrailHistory history = new TrailHistory();
    private final Vector3d origin = new Vector3d();
    private Frame previous;
    private double activeUntil = Double.NEGATIVE_INFINITY;

    public BoneTrail(double minSpeed, double graceTicks) {
        this.minSpeed = minSpeed;
        this.graceTicks = graceTicks;
    }

    public void sample(double now, Matrix4fc root, Matrix4fc grip, Matrix4fc tip,
                       Vector3d worldGrip, Vector3d worldTip) {
        if (previous != null && Math.abs(now - previous.time) < 1e-5) return;
        Matrix4f inverse = new Matrix4f(root).invert();
        Vector3f localGrip = inverse.transformPosition(grip.getTranslation(new Vector3f()));
        Vector3f localTip = inverse.transformPosition(tip.getTranslation(new Vector3f()));
        if (!localGrip.isFinite() || !localTip.isFinite() || !worldGrip.isFinite() || !worldTip.isFinite()
                || worldGrip.distanceSquared(worldTip) < 1e-8) {
            reset();
            return;
        }

        Frame last = previous;
        Frame current = new Frame(now, localGrip, localTip, worldGrip, worldTip);
        if (last == null || now < last.time || now - last.time > MAX_GAP
                || last.grip.distance(worldGrip) > MAX_STEP || last.tip.distance(worldTip) > MAX_STEP) {
            reset();
            previous = current;
            return;
        }
        previous = current;
        double dt = now - last.time;
        double speed = Math.max(last.localGrip.distance(localGrip), last.localTip.distance(localTip)) / dt;
        boolean continuing = now <= activeUntil;
        if (speed >= minSpeed) activeUntil = now + graceTicks;
        if (now > activeUntil) return;
        if (!continuing) {
            history.clear();
            origin.set(last.grip);
            append(last.time, last.grip, last.tip);
        }
        sweep(last, current, dt);
    }

    private void reset() {
        previous = null;
        activeUntil = Double.NEGATIVE_INFINITY;
        history.clear();
    }

    // Preserve blade length through fast turns. Include interior rows even on the first frame
    // because the ribbon shader fades both ends of the sampled time interval.
    private void sweep(Frame a, Frame b, double dt) {
        double distance = Math.max(a.grip.distance(b.grip), a.tip.distance(b.tip));
        int steps = Math.min(32, Math.max(2, (int) Math.ceil(distance / .09)));
        Vector3d from = new Vector3d(a.tip).sub(a.grip);
        Vector3d to = new Vector3d(b.tip).sub(b.grip);
        double length = from.length(), change = to.length() - length;
        Quaterniond turn = new Quaterniond().rotationTo(from.normalize(), to.normalize());
        for (int i = 1; i < steps; i++) {
            double f = i / (double) steps;
            Vector3d grip = new Vector3d(a.grip).lerp(b.grip, f);
            Vector3d tip = new Vector3d(from).rotate(new Quaterniond().slerp(turn, f))
                    .mul(length + change * f).add(grip);
            append(a.time + dt * f, grip, tip);
        }
        append(b.time, b.grip, b.tip);
    }

    private void append(double time, Vector3d grip, Vector3d tip) {
        history.append(time, List.of(relative(grip), relative(tip)), MAX_STEP, MAX_SAMPLES);
    }

    private Point relative(Vector3d p) {
        return new Point(p.x - origin.x, p.y - origin.y, p.z - origin.z);
    }

    public List<TrailHistory.Sample> samples(double now, double lifetime) {
        history.prune(now, lifetime);
        return history.samples();
    }

    public org.joml.Vector3dc origin() { return origin; }
}
