package org.bytechen.rottenruins.client.rend;

import org.bytechen.rottenruins.core.combat.CollapsarRiftStrike;

/** Standalone regression for the skill's compressed timeline and the command's preview. */
public final class RiftTimingTest {
    public static void main(String[] args) {
        int impactDelay = 5;
        check(RiftTiming.skill(0, impactDelay).cut() == 0, "cut starts at cast");
        check(RiftTiming.skill(3, impactDelay).cut() == 1, "cut ends before impact");
        check(RiftTiming.skill(4, impactDelay).fracture() > 0, "fracture begins before impact");
        check(RiftTiming.skill(4.9F, impactDelay).flash() == 0, "flash cannot lead the hit");
        check(RiftTiming.skill(5.5F, impactDelay).flash() > 0, "flash starts on the impact beat");
        check(RiftTiming.skill(20.5F, impactDelay).flash() < 1, "black flash stays active for sixteen ticks");
        check(RiftTiming.skill(21, impactDelay).flash() == 1, "flash ends sixteen ticks after impact");
        check(RiftTiming.skill(22, impactDelay).opening() > 0, "rift opens after flash");
        check(RiftTiming.skill(31, impactDelay).opening() == 1, "rift reaches full size");
        check(RiftTiming.skill(48, impactDelay).opening() == 1
                && RiftTiming.skill(48, impactDelay).opacity() == 1, "fully open during the hold");
        check(RiftTiming.skill(65, impactDelay).opacity() == 1, "full opacity until the fade");
        int end = RiftTiming.skillDuration(impactDelay);
        float last = 1;
        for (float age = 65.25F; age <= end; age += .25F) {
            float opacity = RiftTiming.skill(age, impactDelay).opacity();
            check(opacity <= last, "opacity fades monotonically");
            last = opacity;
        }
        check(RiftTiming.skill(82.5F, impactDelay).opacity() == 0.5F, "half opacity midway through fade");
        check(end == 100 && last == 0, "rift ends fully transparent");
        check(RiftTiming.at(0.56F).cut() == 1, "preview cut duration");
        check(RiftTiming.at(4.85F).flash() == 1, "preview flash duration");
        check(RiftTiming.at(9.37F).opacity() == 1 && RiftTiming.at(10).opacity() == 0, "preview fade");
        check(CollapsarRiftStrike.contains(-6, 9) && CollapsarRiftStrike.contains(6, -9),
                "strike reaches both opposite corners of the 12 by 18 area");
        check(!CollapsarRiftStrike.contains(6.01, 0) && !CollapsarRiftStrike.contains(0, -9.01),
                "strike stops outside the hit area");
        System.out.println("RiftTimingTest passed");
    }

    private static void check(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }
}
