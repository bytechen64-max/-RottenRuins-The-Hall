package org.bytechen.rottenruins.utils.health.runtime;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.bytechen.rottenruins.utils.health.analysis.HealthAnalyzer;
import org.bytechen.rottenruins.utils.health.analysis.Names;
import org.bytechen.rottenruins.utils.health.analysis.WritePlan;

public final class HealthRewriteTest {
    private static final Names NAMES = new Names();
    private static final PlanApplier APPLIER = new PlanApplier(NAMES);
    private static final ClassByteSource SOURCE = new ClassByteSource(HealthRewriteTest.class.getClassLoader());

    public static void main(String[] args) {
        check(!HealthValues.reached(0.005F, 0.0F, 0.005F), "positive residue is not zero");
        check(!HealthValues.reached(20.0F, -1.0F, 0.0F), "exact negative and lethal zero differ");
        check(!HealthValues.reached(20.0F, Float.MIN_VALUE, 0.0F), "tiny positive health is not zero");
        check(!HealthValues.lethal(Float.NaN) && !HealthValues.lethal(Float.NEGATIVE_INFINITY), "finite death");
        check(HealthValues.damage(20.0F, 16.0F) == 4.0F && HealthValues.damage(20.0F, 22.0F) == 0.0F,
                "verified damage");
        check(HealthValues.damage(Float.MAX_VALUE, -Float.MAX_VALUE) == Float.MAX_VALUE, "finite damage");
        check(HealthValues.remainingDamage(120, 102, 120) == 18, "rejected write uses the original damage");
        check(HealthValues.remainingDamage(120, 102, 114) == 12, "fallback spends only the remainder");
        check(HealthValues.remainingDamage(120, 102, 125) == 18, "external healing cannot increase the fallback");
        check(HealthValues.remainingDamage(1, -1, 0) == 0, "lethal direct write has no native remainder");
        check(HealthValues.remainingDamage(120, 102, Float.NaN) == 0, "unreadable health cannot budget a hit");
        check(RevertWatch.step(new RevertWatch.State(5, 20, 1, 1), 22).action() == RevertWatch.Action.FORGET,
                "health outside the original interval is a new state");
        RevertWatch.State retry = new RevertWatch.State(0, 20, 1, 1);
        check(RevertWatch.step(retry, 20).action() == RevertWatch.Action.REWRITE, "reset retry");
        check(RevertWatch.step(retry, 0.005F).action() == RevertWatch.Action.HOLD_EXPIRED,
                "positive residue still needs a write");
        check(RevertWatch.step(retry, 20).action() == RevertWatch.Action.GIVE_UP, "bounded retry");

        char[] encoded = {'A'};
        char[] original = {'A'};
        var codec = new EncodedValueWriter.Codec(encoded, value -> {
            original[0] = value[0];
            return true;
        }, "test");
        check(!EncodedValueWriter.write(codec, () -> original[0] == 'A' ? 20.0F : 0.002F, 0.0, null)
                && original[0] == 'A', "failed encoded probes do not keep a positive residue");
        check(EncodedValueWriter.write(codec, () -> original[0] == 'A' ? 20.0F : 0.0, 0.0, null)
                && original[0] != 'A', "verified encoded zero is kept");

        ArrayHealth array = new ArrayHealth();
        List<WritePlan> arrays = plans(ArrayHealth.class);
        check(write(array, arrays, 8, array::getHealth) && array.health[1] == 8, "active array slot");
        array.phase = 0;
        check(write(array, arrays, 6, array::getHealth) && array.health[0] == 6 && array.health[1] == 8,
                "resolves the array slot again after a phase change");
        check(write(array, arrays, 0, array::getHealth) && array.getHealth() == 0, "clamped array health");

        AtomicHealth atomic = new AtomicHealth();
        check(write(atomic, plans(AtomicHealth.class), 7, atomic::getHealth) && atomic.health.get() == 7,
                "atomic storage");

        SplitHealth split = new SplitHealth();
        List<WritePlan> splitPlans = plans(SplitHealth.class);
        check(write(split, splitPlans, 10, split::getHealth) && split.baseHealth == 10
                && split.alternateHealth == 30, "delegate branch and rollback of the inactive branch");
        split.secondPhase = true;
        check(write(split, splitPlans, 9, split::getHealth) && split.alternateHealth == 9 && split.baseHealth == 10,
                "independent phase health");

        MapHealth mapped = new MapHealth();
        WritePlan mapPlan = plans(MapHealth.class).get(0);
        MapHealth.MIRRORED.put(mapped, 20F);
        try (WriteJournal trial = new WriteJournal()) {
            check(APPLIER.apply(mapPlan, mapped, 8, AccessStrength.REFLECTION, 20, true, trial) == 1,
                    "primary and mirror written");
            check(mapped.getHealth() == 8 && MapHealth.MIRRORED.get(mapped) == 8, "transient writes");
            check(trial.rollback(), "rollback succeeded");
        }
        check(!MapHealth.PRIMARY.containsKey(mapped) && MapHealth.MIRRORED.get(mapped) == 20,
                "restores absence and exact mirror value");
        System.out.println("Health rewrite checks passed");
    }

    private static List<WritePlan> plans(Class<?> type) {
        HealthAnalyzer.Result result = HealthAnalyzer.analyze(SOURCE.findLive(type), SOURCE, NAMES);
        check(result != null && !result.plans.isEmpty(), type.getSimpleName() + " has plans");
        return result.plans;
    }

    private static boolean write(Object target, List<WritePlan> plans, float desired,
                                 java.util.function.DoubleSupplier read) {
        float before = (float) read.getAsDouble();
        for (WritePlan plan : plans) {
            try (WriteJournal trial = new WriteJournal()) {
                if (APPLIER.apply(plan, target, desired, AccessStrength.REFLECTION, before, false, trial) >= 0
                        && HealthValues.reached(before, desired, (float) read.getAsDouble())) {
                    trial.commit();
                    return true;
                }
                check(trial.rollback(), "failed candidate restored");
            }
        }
        return false;
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }

    public static final class ArrayHealth {
        private final float[] health = {20, 12};
        private int phase = 1;

        public float getHealth() {
            return Math.max(0, health[phase]);
        }
    }

    public static final class AtomicHealth {
        private final AtomicInteger health = new AtomicInteger(20);

        public float getHealth() {
            return health.get();
        }
    }

    public static class BaseHealth {
        float baseHealth = 20;

        public float getHealth() {
            return baseHealth;
        }
    }

    public static final class SplitHealth extends BaseHealth {
        private float alternateHealth = 30;
        private boolean secondPhase;

        @Override
        public float getHealth() {
            return secondPhase ? alternateHealth : super.getHealth();
        }
    }

    public static final class MapHealth {
        private static final Map<MapHealth, Float> PRIMARY = new HashMap<>();
        private static final Map<MapHealth, Float> MIRRORED = new HashMap<>();

        public float getHealth() {
            return PRIMARY.getOrDefault(this, 20F);
        }
    }
}
