package org.bytechen.rottenruins.gameplay.combat.slash;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.projectile.WitherSkull;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 凋零之刃的「挥砍计数 + 蓝色凋零头颅」账本。
 *
 * <p>计数器按玩家 UUID 记账，只存整数，不持有玩家／世界／服务器对象；
 * 登出与停服由平台事件转发 {@link #clear} / {@link #clearAll} 释放。
 * 放在玩法层的理由：它需要主世界、服务端与实体生成，但不认识任何具体物品类，
 * 间隔由调用方传入。</p>
 */
public final class WitheredBladeVolley {
    private static final Map<UUID, Integer> SWINGS = new HashMap<>();
    private static final double SPAWN_FORWARD = 0.9D;
    private static final double SPAWN_DROP = 0.2D;

    private WitheredBladeVolley() {}

    /**
     * 记一次挥砍。
     *
     * @return {@code true} 表示这一刀刚好攒满 {@code interval} 刀，该甩头颅了
     */
    public static boolean registerSwing(ServerPlayer player, int interval) {
        if (interval <= 0) return false;
        int count = SWINGS.getOrDefault(player.getUUID(), 0) + 1;
        if (count < interval) {
            SWINGS.put(player.getUUID(), count);
            return false;
        }
        SWINGS.put(player.getUUID(), 0);
        return true;
    }

    /**
     * 朝玩家面向方向甩出一颗蓝色凋零头颅；命中判定、伤害与凋零一律交给原版实体。
     *
     * @param power 每 tick 的加速度。原版构造器把它归一化死在 0.1，而蓝色头颅的惯性只有
     *              {@code 0.73}，稳态速度 ≈ {@code power × 2.7} 格/tick（0.1 → 约 0.27），
     *              所以想要更快只能自己覆写三轴；具体数值由调用方决定。
     */
    public static void launch(ServerPlayer player, double power) {
        if (!(player.level() instanceof ServerLevel level)) return;
        Vec3 look = player.getViewVector(1.0F).normalize();
        // 1.21.1：WitherSkull 的 5 参构造已删除，改为 (Level, LivingEntity owner, Vec3 movement)，
        // 三轴 power 由构造器按 movement 归一写入（xPower/yPower/zPower 字段不再公开可写）。
        double perTick = Math.max(0.05D, power);
        WitherSkull skull = new WitherSkull(level, player, look.scale(perTick));
        skull.setPos(player.getX() + look.x * SPAWN_FORWARD,
                player.getEyeY() - SPAWN_DROP,
                player.getZ() + look.z * SPAWN_FORWARD);
        // dangerous = 原版渲染器取 wither_invulnerable 贴图，也就是那颗蓝色头颅。
        skull.setDangerous(true);
        // 原版从 0 起步再慢慢加到稳态；给一点初速，出手那一帧就有冲刺感。
        skull.setDeltaMovement(look.scale(perTick * 1.2D));
        level.addFreshEntity(skull);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 0.9F, 0.7F);
    }

    public static void clear(ServerPlayer player) { SWINGS.remove(player.getUUID()); }

    public static void clearAll() { SWINGS.clear(); }
}
