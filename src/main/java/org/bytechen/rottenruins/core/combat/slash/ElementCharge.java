package org.bytechen.rottenruins.core.combat.slash;

/**
 * 单个受击者身上的要素附着状态：每种要素一条独立进度与衰减时钟。
 *
 * <p>规则与异常体系保持一致：满 {@link #THRESHOLD} 点触发一次爆发并清零；连续
 * {@link #RAMP_DOWN_START} tick 没有再增加时首次减 1，之后每 {@link #DECAY_INTERVAL} tick 再减 1。
 * 纯 Java，不依赖 Minecraft，也不保存实体引用。</p>
 */
public final class ElementCharge {
    public static final int KIND_COUNT = 3;
    public static final int THRESHOLD = 10;
    public static final int RAMP_DOWN_START = 60;
    public static final int DECAY_INTERVAL = 20;

    private final int[] progress = new int[KIND_COUNT];
    private final int[] idle = new int[KIND_COUNT];

    public int progress(int kind) {
        check(kind);
        return progress[kind];
    }

    /** 增加附着；达到阈值时清零并返回 true（本 tick 触发爆发）。 */
    public boolean add(int kind, int amount) {
        check(kind);
        if (amount <= 0) return false;
        idle[kind] = 0;
        progress[kind] = Math.min(THRESHOLD, progress[kind] + amount);
        if (progress[kind] < THRESHOLD) return false;
        progress[kind] = 0;
        return true;
    }

    /** 每 tick 衰减一次，只对还有进度的种类推进时钟。 */
    public void tick() {
        for (int kind = 0; kind < KIND_COUNT; kind++) {
            if (progress[kind] <= 0) {
                idle[kind] = 0;
                continue;
            }
            idle[kind]++;
            if (idle[kind] >= RAMP_DOWN_START && (idle[kind] - RAMP_DOWN_START) % DECAY_INTERVAL == 0) {
                progress[kind]--;
                if (progress[kind] <= 0) idle[kind] = 0;
            }
        }
    }

    public boolean isEmpty() {
        for (int value : progress) if (value > 0) return false;
        return true;
    }

    private static void check(int kind) {
        if (kind < 0 || kind >= KIND_COUNT) throw new IllegalArgumentException("Unknown element kind " + kind);
    }
}
