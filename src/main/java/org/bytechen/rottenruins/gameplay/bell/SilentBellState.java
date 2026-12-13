package org.bytechen.rottenruins.gameplay.bell;

import org.jetbrains.annotations.Nullable;

import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

/**
 * 缄默之钟的玩家状态：8 个词条哪些已激活、钟响过几次、连续多少次没抽到新词条（保底计数）。
 *
 * <p>纯数据 + 纯规则，不碰 NBT／网络；持久化由 platform 层的
 * {@code SilentBellStore} 负责，同步由 {@code SilentBellSyncPacket} 负责。</p>
 */
public final class SilentBellState {

    /** 达到这个连续失败次数后，下一次必定激活。 */
    public static final int PITY_THRESHOLD = 5;

    /** 8 条词条的激活掩码（bit i 对应 {@link SilentBellEntry#index()}）。 */
    private int mask;

    /** 已经钟响过几次。 */
    private int rings;

    /** 连续多少次钟响没有激活新词条（保底用）。 */
    private int pity;

    public SilentBellState() {
    }

    public SilentBellState(int mask, int rings, int pity) {
        this.mask = mask & 0xFF;
        this.rings = Math.max(0, rings);
        this.pity = Math.max(0, pity);
    }

    public int mask() {
        return mask;
    }

    public int rings() {
        return rings;
    }

    public int pity() {
        return pity;
    }

    public boolean isActive(int index) {
        return (mask & (1 << index)) != 0;
    }

    public boolean isActive(@Nullable SilentBellEntry entry) {
        return entry != null && isActive(entry.index());
    }

    /** 已激活数量（也就是 HUD 上选择 {@code 0.png~8.png} 的依据）。 */
    public int activatedCount() {
        return Integer.bitCount(mask);
    }

    public boolean allActivated() {
        return activatedCount() >= SilentBellEntry.count();
    }

    public void activate(int index) {
        mask |= 1 << index;
    }

    public void clear() {
        mask = 0;
        rings = 0;
        pity = 0;
    }

    public List<SilentBellEntry> inactiveEntries() {
        List<SilentBellEntry> result = new ArrayList<>(SilentBellEntry.count());
        for (SilentBellEntry entry : SilentBellEntry.values()) {
            if (!isActive(entry.index())) {
                result.add(entry);
            }
        }
        return result;
    }

    /**
     * 一次钟响：先在 8 条词条里随机指一个，若它已经激活就是"空响"；连续空响到保底阈值后，
     * 下一次强制从未激活池里挑。
     *
     * <p>规则来自用户 update.txt：</p>
     * <ul>
     *   <li>第 7 行：每次钟响随机激活 1 个字符；</li>
     *   <li>第 5 行：5 次未选中未激活词条，则下次必定激活；</li>
     *   <li>第 9~18 行：难度与响数决定"最多已激活数"，到达上限后不再增加。</li>
     * </ul>
     *
     * @param random 随机源
     * @param tier   难度档（0=EASY, 1=NORMAL, 2=HARD, 3=INCOMPREHENSIBLE）
     * @return 本次被激活的词条；null 表示这次没有激活（已达上限／全已激活／空响）
     */
    @Nullable
    public SilentBellEntry ring(RandomSource random, int tier) {
        this.rings++;
        List<SilentBellEntry> inactive = inactiveEntries();
        if (inactive.isEmpty() || activatedCount() >= capFor(tier, this.rings)) {
            this.pity++;
            return null;
        }

        SilentBellEntry picked;
        if (this.pity >= PITY_THRESHOLD) {
            // 保底：只在未激活池里挑，保证这次一定有收获。
            picked = inactive.get(random.nextInt(inactive.size()));
        } else {
            picked = SilentBellEntry.byIndex(random.nextInt(SilentBellEntry.count()));
            if (picked == null || isActive(picked.index())) {
                this.pity++;
                return null;
            }
        }

        activate(picked.index());
        this.pity = 0;
        return picked;
    }

    /**
     * 难度 + 响数对应的"最多已激活词条数"。
     *
     * <pre>
     * 难度 1~2：1~2 响 → 1；3~4 响 → 3；5~6 响 → 5；7~8 响 → 8
     * 难度 3~4：1~2 响 → 2；3~4 响 → 4；5~6 响 → 7；7~8 响 → 8
     * </pre>
     *
     * <p>update.txt 给的是区间（例如 3~4 响"最多 2~3 个"），这里统一取区间上限。</p>
     */
    public static int capFor(int tier, int rings) {
        boolean hard = tier >= 2;
        int stage = Math.min(4, (Math.max(1, rings) + 1) / 2);
        if (hard) {
            return switch (stage) {
                case 1 -> 2;
                case 2 -> 4;
                case 3 -> 7;
                default -> 8;
            };
        }
        return switch (stage) {
            case 1 -> 1;
            case 2 -> 3;
            case 3 -> 5;
            default -> 8;
        };
    }

    /** 难度 4 开局直接激活 {@code count} 个随机词条。 */
    public void seedInitial(RandomSource random, int count) {
        List<SilentBellEntry> inactive = inactiveEntries();
        for (int i = 0; i < count && !inactive.isEmpty(); i++) {
            SilentBellEntry picked = inactive.remove(random.nextInt(inactive.size()));
            activate(picked.index());
        }
    }
}
