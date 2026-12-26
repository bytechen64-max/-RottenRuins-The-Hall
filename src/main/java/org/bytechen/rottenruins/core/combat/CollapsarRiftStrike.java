package org.bytechen.rottenruins.core.combat;

/** Shared bounds for the strike and the flash seen from inside its area. */
public final class CollapsarRiftStrike {
    public static final double HALF_WIDTH = 6;
    public static final double HALF_LENGTH = 9;
    public static final double HEIGHT = 8;

    private CollapsarRiftStrike() {}

    public static boolean contains(double lateral, double forward) {
        return Math.abs(lateral) <= HALF_WIDTH && Math.abs(forward) <= HALF_LENGTH;
    }
}
