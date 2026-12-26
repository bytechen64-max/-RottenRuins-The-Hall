package org.bytechen.rottenruins.client.rend;

/** The mesh and both shaders use the same authored timeline, in seconds. */
record RiftTiming(float seconds, float cut, float fracture, float flash, float opening, float opacity) {
    private static final float CUT_END = 0.56F;
    static final float FRACTURE_START = 0.98F;
    private static final float FLASH_START = 3.45F;
    static final float HOLE_START = 4.85F;
    private static final float FADE_START = 9.37F;
    static final float PREVIEW_END = 10;
    private static final int FLASH_TICKS = 16;
    private static final int OPEN_TICKS = 10;
    private static final int HOLD_TICKS = 34;
    private static final int FADE_TICKS = 35;

    static int skillDuration(int impactDelay) {
        return impactDelay + FLASH_TICKS + OPEN_TICKS + HOLD_TICKS + FADE_TICKS;
    }

    static RiftTiming skill(float ticks, int impactDelay) {
        float cutEnd = impactDelay * 0.6F;
        float fractureStart = impactDelay * 0.7F;
        int holeStart = impactDelay + FLASH_TICKS;
        int openEnd = holeStart + OPEN_TICKS;
        int fadeStart = openEnd + HOLD_TICKS;
        float seconds = CUT_END * progress(ticks, 0, cutEnd)
                + (FRACTURE_START - CUT_END) * progress(ticks, cutEnd, fractureStart)
                + (FLASH_START - FRACTURE_START) * progress(ticks, fractureStart, impactDelay)
                + (HOLE_START - FLASH_START) * progress(ticks, impactDelay, holeStart)
                + (FADE_START - HOLE_START) * progress(ticks, holeStart, fadeStart)
                + (PREVIEW_END - FADE_START) * progress(ticks, fadeStart, skillDuration(impactDelay));
        float fade = progress(ticks, fadeStart, skillDuration(impactDelay));
        return new RiftTiming(seconds, progress(ticks, 0, cutEnd),
                progress(ticks, fractureStart, impactDelay), progress(ticks, impactDelay, holeStart),
                progress(ticks, holeStart, openEnd),
                1 - fade * fade * (3 - 2 * fade));
    }

    static RiftTiming at(float seconds) {
        float fade = progress(seconds, FADE_START, PREVIEW_END);
        return new RiftTiming(seconds, progress(seconds, 0, CUT_END),
                progress(seconds, FRACTURE_START, FLASH_START),
                progress(seconds, FLASH_START, HOLE_START),
                progress(seconds, HOLE_START, HOLE_START + 0.62F),
                1 - fade);
    }

    private static float progress(float value, float from, float to) {
        return Math.max(0, Math.min(1, (value - from) / (to - from)));
    }
}
