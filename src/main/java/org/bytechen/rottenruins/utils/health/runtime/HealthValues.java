package org.bytechen.rottenruins.utils.health.runtime;

/** Verification shared by synchronous writes and deferred observations. */
public final class HealthValues {
    private HealthValues() {}

    public static boolean reached(float before, float requested, float observed) {
        if (!Float.isFinite(requested) || !Float.isFinite(observed)) {
            return false;
        }
        if (observed == requested) {
            return true;
        }
        if (observed == before || requested == 0.0F || observed == 0.0F || (requested < 0.0F) != (observed < 0.0F)) {
            return false;
        }
        double distance = Math.abs((double) before - requested);
        double rounding = Math.min(0.01, Math.ulp(requested) * 8.0);
        return Math.abs((double) observed - requested) <= Math.min(rounding, distance * 0.25);
    }

    public static boolean lethal(float health) {
        return Float.isFinite(health) && health <= 0.0F;
    }

    /** The remainder of a damage request, measured from the health that was actually written. */
    public static float remainingDamage(float before, float requested, float current) {
        if (!Float.isFinite(before) || !Float.isFinite(requested) || !Float.isFinite(current)
                || before <= 0.0F || requested >= before || current <= 0.0F || current <= requested) {
            return 0.0F;
        }
        return damage(Math.min(before, current), requested);
    }

    public static float damage(float before, float after) {
        if (!Float.isFinite(before) || !Float.isFinite(after)) {
            return 0.0F;
        }
        return (float) Math.min(Float.MAX_VALUE, Math.max(0.0, (double) before - after));
    }
}
