package org.bytechen.rottenruins.platform.forge.bell;

import org.jetbrains.annotations.Nullable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.bytechen.rottenruins.gameplay.bell.SilentBellEntry;
import org.bytechen.rottenruins.gameplay.bell.SilentBellState;
import org.bytechen.rottenruins.network.NetworkHelper;
import org.bytechen.rottenruins.network.s2c.SilentBellDrawPayload;
import org.bytechen.rottenruins.network.s2c.SilentBellSyncPayload;
import org.bytechen.rottenruins.overworld.difficulty.DifficultyScaleProfile;
import org.bytechen.rottenruins.overworld.difficulty.HallDifficultyEventHandler;


/**
 * 缄默之钟的服务端逻辑：钟响一次 → 掷词条 → 存盘 → 通知客户端播抽取动画。
 */
public final class SilentBellService {

    /** 难度 4（INCOMPREHENSIBLE）开局直接激活 2 个词条。 */
    private static final int INCOMPREHENSIBLE_SEED = 2;

    private SilentBellService() {
    }

    /** 当前难度档：0=EASY, 1=NORMAL, 2=HARD, 3=INCOMPREHENSIBLE。 */
    public static int currentTier() {
        return DifficultyScaleProfile.tierOf(HallDifficultyEventHandler.getCurrentDifficulty()).ordinal();
    }

    /** 玩家首次进入（或换难度到 4）时补开局词条；返回是否改动过。 */
    public static boolean ensureSeeded(ServerPlayer player) {
        int tier = currentTier();
        if (tier < DifficultyScaleProfile.Tier.INCOMPREHENSIBLE.ordinal()) {
            return false;
        }
        if (SilentBellStore.isSeeded(player)) {
            return false;
        }
        SilentBellState state = SilentBellStore.load(player);
        state.seedInitial(player.getRandom(), INCOMPREHENSIBLE_SEED);
        SilentBellStore.save(player, state);
        SilentBellStore.markSeeded(player);
        sync(player, state);
        return true;
    }

    /**
     * 钟响一次。
     *
     * @return 本次新激活的词条；null 表示空响（上限／已满／随机指到了已激活的）
     */
    @Nullable
    public static SilentBellEntry ring(ServerPlayer player) {
        int tier = currentTier();
        SilentBellState state = SilentBellStore.load(player);
        SilentBellEntry picked = state.ring(player.getRandom(), tier);
        SilentBellStore.save(player, state);

        // 钟声本体：让周围的人也听得见；玩家自己的耳机里还会有客户端的旋转音效。
        // 选中时更低沉、空响时更高，凭音高就能听出结果。
        if (player.level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(null, player.blockPosition(), SoundEvents.BELL_BLOCK,
                    SoundSource.PLAYERS, 1.2F, picked == null ? 1.35F : 0.72F);
        }

        NetworkHelper.sendToPlayer(player, new SilentBellSyncPayload(
                state.mask(), state.rings(), state.pity(),
                picked == null ? -1 : picked.index()));
        if (picked != null) {
            // 抽取动画所有人都能看到：除本人外逐个广播（本人的动画由上面的包启动）。
            NetworkHelper.sendToPlayer(player, new SilentBellDrawPayload(
                    picked.index(), state.mask(), SilentBellDrawPayload.DEFAULT_SPIN_TICKS, true));
            broadcastExcept(player, new SilentBellDrawPayload(
                    picked.index(), state.mask(), SilentBellDrawPayload.DEFAULT_SPIN_TICKS, false));
        } else {
            // 空响：不转盘、也不广播同步包 —— 同步包会把别人的掩码覆盖成"这个人的"。
            // 空响的钟声由下面这行服务器的 playSound 让附近玩家听见。
        }
        return picked;
    }

    /** 把包发给"除了 src 之外的所有在线玩家"（`ALL` 会把发起者也包含进去，动画会重播一次）。 */
    private static void broadcastExcept(ServerPlayer src, net.minecraft.network.protocol.common.custom.CustomPacketPayload msg) {
        if (src.getServer() == null) {
            return;
        }
        for (ServerPlayer other : src.getServer().getPlayerList().getPlayers()) {
            if (other != src) {
                NetworkHelper.sendToPlayer(other, msg);
            }
        }
    }

    public static void reset(ServerPlayer player) {
        SilentBellStore.reset(player);
        SilentBellState state = new SilentBellState();
        SilentBellStore.save(player, state);
        sync(player, state);
    }

    /** 把当前状态整体推给客户端（登录／换维度时用）。 */
    public static void sync(ServerPlayer player) {
        sync(player, SilentBellStore.load(player));
    }

    private static void sync(ServerPlayer player, SilentBellState state) {
        NetworkHelper.sendToPlayer(player, new SilentBellSyncPayload(
                state.mask(), state.rings(), state.pity(), -1));
    }
}
