package org.bytechen.rottenruins.gameplay.combat.slash;

import net.minecraft.server.level.ServerPlayer;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 弹反奖励账本：格挡方在“完美窗口”内挡下攻击后，下一刀挥砍获得一次伤害加成。
 *
 * <p>奖励按玩家 UUID 记账、在起手时消费一次（这一整刀的所有结算窗口都吃加成），过期自动失效。
 * 只保存数值与到期 tick，不持有玩家或世界对象；登出与停服由平台入口清理。</p>
 */
public final class SlashParry {
    private static final float MIN_MULTIPLIER = 1.0F;
    private static final float MAX_MULTIPLIER = 4.0F;
    private record Bonus(float multiplier, long expiresAt) {}
    private static final Map<UUID, Bonus> BONUS = new HashMap<>();

    private SlashParry() {}

    /** 授予一次弹反加成；{@code ticks} 为有效时长。倍率超出合理区间时收敛而不是静默丢奖励。 */
    public static void grant(ServerPlayer player, float multiplier, int ticks) {
        if (player == null || !Float.isFinite(multiplier) || ticks <= 0) return;
        float clamped = Math.min(MAX_MULTIPLIER, Math.max(MIN_MULTIPLIER, multiplier));
        if (clamped <= MIN_MULTIPLIER) return;
        long now = player.server.getTickCount();
        Bonus previous = BONUS.get(player.getUUID());
        // 叠弹反只延长不叠倍率：否则连续完美格挡会滚成离谱数值。
        float value = previous != null && previous.expiresAt() >= now
                ? Math.max(previous.multiplier(), clamped) : clamped;
        BONUS.put(player.getUUID(), new Bonus(value, now + ticks));
    }

    /** 起手时消费：返回本刀倍率，没有有效奖励时返回 1。 */
    public static float consume(ServerPlayer player) {
        if (player == null) return MIN_MULTIPLIER;
        Bonus bonus = BONUS.remove(player.getUUID());
        if (bonus == null || bonus.expiresAt() < player.server.getTickCount()) return MIN_MULTIPLIER;
        return bonus.multiplier();
    }

    /** 只读查询：给 HUD／调试用，不移除奖励。 */
    public static float peek(ServerPlayer player) {
        if (player == null) return MIN_MULTIPLIER;
        Bonus bonus = BONUS.get(player.getUUID());
        if (bonus == null || bonus.expiresAt() < player.server.getTickCount()) return MIN_MULTIPLIER;
        return bonus.multiplier();
    }

    /**
     * 原版单体攻击路径的弹反奖励：只对“直接来源就是玩家”的伤害生效（排除箭矢、火焰等间接来源），
     * 首个命中消费一次。挥砍在起手时已消费，因此这条路径不会与挥砍叠加。
     */
    public static float consumeForDirectAttack(net.minecraft.world.damagesource.DamageSource source) {
        if (source == null || source.getDirectEntity() != source.getEntity()) return MIN_MULTIPLIER;
        return source.getEntity() instanceof ServerPlayer player ? consume(player) : MIN_MULTIPLIER;
    }

    public static void clear(ServerPlayer player) {
        if (player != null) BONUS.remove(player.getUUID());
    }

    public static void clearAll() { BONUS.clear(); }
}
