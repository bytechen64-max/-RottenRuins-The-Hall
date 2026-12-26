package org.bytechen.rottenruins.gameplay.boomerang;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class BoomerangMotion {
    private static final double OUTBOUND_DRAG = 0.965D;
    private static final double OUTBOUND_DROP = 0.018D;

    private BoomerangMotion() {}

    public static Vec3 outbound(Vec3 velocity, float progress, int turnDirection) {
        Vec3 slowed = velocity.scale(OUTBOUND_DRAG);
        if (turnDirection == 0) return slowed;
        float turn = Mth.lerp(progress * progress, 0.5F, 5.5F) * turnDirection;
        return slowed.yRot(-turn * Mth.DEG_TO_RAD).add(0, -OUTBOUND_DROP, 0);
    }

    public static Vec3 returning(Vec3 velocity, Vec3 toOwner, float yaw, float pitch,
                                 double cruiseSpeed, int turnDirection) {
        double distance = toOwner.length();
        double speed = Math.min(distance, Mth.lerp(0.23D, velocity.length(), cruiseSpeed));
        if (turnDirection == 0) return speed == distance ? toOwner : toOwner.scale(speed / distance);

        // Tighten the turn near the owner to keep a fast approach from circling the catch point.
        float near = (float) Mth.clamp(1.0D - distance / (4.0D * cruiseSpeed), 0.0D, 1.0D);
        float yawStep = Mth.lerp(near, 26.0F, 80.0F);
        float pitchStep = Mth.lerp(near, 18.0F, 65.0F);
        float targetYaw = yawOf(toOwner, yaw);
        float targetPitch = pitchOf(toOwner);
        float nextYaw = Mth.approachDegrees(yaw, targetYaw, yawStep);
        float nextPitch = Mth.approach(pitch, targetPitch, pitchStep);
        return Vec3.directionFromRotation(nextPitch, nextYaw).scale(speed);
    }

    public static float yawOf(Vec3 direction, float fallback) {
        if (direction.horizontalDistanceSqr() < 1.0e-6D) return fallback;
        return (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
    }

    public static float pitchOf(Vec3 direction) {
        return (float) -Math.toDegrees(Math.atan2(direction.y, direction.horizontalDistance()));
    }
}
