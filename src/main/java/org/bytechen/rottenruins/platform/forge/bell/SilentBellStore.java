package org.bytechen.rottenruins.platform.forge.bell;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import org.bytechen.rottenruins.gameplay.bell.SilentBellState;
import org.bytechen.rottenruins.platform.forge.infection.attachment.PersistentNbt;

/**
 * 缄默之钟状态的存档读写：存在玩家的持久附件 {@link PersistentNbt}（= 1.20.1 的
 * {@code getPersistentData()}）里，跨维度／死亡重登都会跟着走
 * （{@code Attachments.PERSISTENT_NBT} 带 {@code copyOnDeath()}）。
 *
 * <h3>1.21.1 改动</h3>
 * <p>三个调用点（{@code tag()}、{@code reset()}）里的 {@code player.getPersistentData()}
 * 全部换成 {@link PersistentNbt#of(ServerPlayer)}；<b>tag 内的 key 一个没动</b>：
 * {@code "rotten_ruins.silent_bell"} / {@code "Mask"} / {@code "Rings"} / {@code "Pity"} / {@code "Seeded"}。</p>
 */
public final class SilentBellStore {

    private static final String ROOT = "rotten_ruins.silent_bell";
    private static final String KEY_MASK = "Mask";
    private static final String KEY_RINGS = "Rings";
    private static final String KEY_PITY = "Pity";
    private static final String KEY_SEEDED = "Seeded";

    private SilentBellStore() {
    }

    private static CompoundTag tag(ServerPlayer player) {
        CompoundTag persistent = PersistentNbt.of(player);
        if (!persistent.contains(ROOT)) {
            persistent.put(ROOT, new CompoundTag());
        }
        return persistent.getCompound(ROOT);
    }

    public static SilentBellState load(ServerPlayer player) {
        CompoundTag tag = tag(player);
        return new SilentBellState(tag.getInt(KEY_MASK), tag.getInt(KEY_RINGS), tag.getInt(KEY_PITY));
    }

    public static void save(ServerPlayer player, SilentBellState state) {
        CompoundTag tag = tag(player);
        tag.putInt(KEY_MASK, state.mask());
        tag.putInt(KEY_RINGS, state.rings());
        tag.putInt(KEY_PITY, state.pity());
    }

    public static boolean isSeeded(ServerPlayer player) {
        return tag(player).getBoolean(KEY_SEEDED);
    }

    public static void markSeeded(ServerPlayer player) {
        tag(player).putBoolean(KEY_SEEDED, true);
    }

    public static void reset(ServerPlayer player) {
        PersistentNbt.of(player).remove(ROOT);
    }
}
