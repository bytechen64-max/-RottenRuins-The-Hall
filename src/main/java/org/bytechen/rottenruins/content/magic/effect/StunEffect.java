package org.bytechen.rottenruins.content.magic.effect;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.bytechen.rottenruins.event.impl.PersistentItemData;
import org.bytechen.rottenruins.overworld.registry.effect.customEffect.CustomEffectBase;
import org.bytechen.rottenruins.overworld.registry.effect.customEffect.CustomEffectCategory;
import org.bytechen.rottenruins.overworld.registry.effect.customEffect.CustomEffectInstance;
import org.bytechen.rottenruins.overworld.registry.effect.customEffect.CustomEffects;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 眩晕：生物 {@code noai} 不动，玩家锁住视角与位移，效果结束还原。分类用 NEUTRAL，
 * 避免被奥数印记当成随机负面效果抽中。
 *
 * <h3>AI 不能被"吃掉"</h3>
 * <p>生效期间会把 {@link Mob#setNoAi(boolean) noai} 打开，所以必须记住<b>第一次</b>挂上时的
 * 原始状态：</p>
 * <ul>
 *   <li>{@code CustomEffects.addEffect()} 在刷新时长时<b>会再走一遍</b> {@link #onAdded}，
 *       如果每次都重新记录，{@code wasNoAi} 就变成 {@code true}，效果结束后生物永久失去 AI；</li>
 *   <li>眩晕中途存档 / 卸载时 {@link #onRemoved} 不会触发，所以原始状态同时写进实体的
 *       {@code PersistentData}，换维度或重登后由 {@link #onEntityTick} 自愈。</li>
 * </ul>
 */
public final class StunEffect extends CustomEffectBase {

    /** 眩晕锁：位置 / 朝向 / 原始 noai 状态。 */
    private static final Map<UUID, StunLock> LOCKS = new ConcurrentHashMap<>();

    /** 实体持久化数据里的标记键：本模组打开了它的 noai。 */
    private static final String TAG_STUNNED = "rotten_ruins.stun.active";
    /** 原始 noai 状态。 */
    private static final String TAG_WAS_NO_AI = "rotten_ruins.stun.was_no_ai";

    public StunEffect(ResourceLocation id) {
        super(id, CustomEffectCategory.NEUTRAL, 0xE8D44D);
    }

    @Override
    public boolean isVisible() {
        return true;
    }

    @Override
    public void onAdded(LivingEntity entity, CustomEffectInstance instance) {
        if (entity.level().isClientSide) return;
        // 已存在锁时保持原样（刷新时长不应该改写锁定点，更不应该改写 wasNoAi）
        LOCKS.computeIfAbsent(entity.getUUID(), uuid -> new StunLock(
                entity.getX(), entity.getY(), entity.getZ(),
                entity.getYRot(), entity.getXRot(),
                entity instanceof Mob mob && mob.isNoAi()));
        entity.setDeltaMovement(Vec3.ZERO);
        if (entity instanceof Mob mob) {
            // 1.21.1：Entity#getPersistentData() 已移除，统一走 PersistentItemData（Attachments.PERSISTENT_NBT）
            if (!PersistentItemData.has(entity, TAG_STUNNED)) {
                PersistentItemData.update(entity, tag -> {
                    tag.putBoolean(TAG_STUNNED, true);
                    tag.putBoolean(TAG_WAS_NO_AI, mob.isNoAi());
                });
            }
            mob.setNoAi(true);
        }
    }

    @Override
    public void onEntityTick(ServerLevel level, LivingEntity entity, CustomEffectInstance instance) {
        StunLock lock = LOCKS.get(entity.getUUID());
        if (lock == null) {
            // 换维度 / 重登后锁丢了，但持久化标记还在：仍然按锁定处理，别让它动
            lock = restoreLock(entity);
            if (lock == null) {
                return;
            }
        }
        entity.setDeltaMovement(Vec3.ZERO);
        if (entity instanceof ServerPlayer player) {
            if (player.isDeadOrDying() || player.isSpectator() || player.isPassenger()) return;
            player.connection.teleport(lock.x(), lock.y(), lock.z(), lock.yaw(), lock.pitch());
            player.setYRot(lock.yaw());
            player.setXRot(lock.pitch());
            player.setYHeadRot(lock.yaw());
            player.setYBodyRot(lock.yaw());
            return;
        }
        if (entity instanceof Mob mob) {
            // 自愈：标记还在但身上已经没有眩晕效果（比如效果在卸载期间到期），立刻还原 AI
            if (!CustomEffects.hasEffect(entity, this)) {
                unlock(entity, mob);
                return;
            }
            mob.getNavigation().stop();
            mob.setSpeed(0.0F);
        }
        entity.setYRot(lock.yaw());
        entity.setYHeadRot(lock.yaw());
        entity.setYBodyRot(lock.yaw());
        entity.setXRot(lock.pitch());
    }

    @Override
    public void onRemoved(LivingEntity entity, CustomEffectInstance instance) {
        if (entity.level().isClientSide) return;
        LOCKS.remove(entity.getUUID());
        if (entity instanceof Mob mob) {
            unlock(entity, mob);
        }
    }

    public static boolean isStunned(LivingEntity entity) {
        return LOCKS.containsKey(entity.getUUID())
                || PersistentItemData.get(entity).getBoolean(TAG_STUNNED);
    }

    /**
     * 自愈：实体身上带着"被眩晕打开过 noai"的标记，但眩晕效果已经没了（典型场景：眩晕期间
     * 存档 / 卸载，回来时效果已到期）—— 立刻把 AI 还回去。
     */
    public static void healIfStale(Mob mob) {
        if (!PersistentItemData.get(mob).getBoolean(TAG_STUNNED)) {
            return;
        }
        if (CustomEffects.hasEffect(mob,
                org.bytechen.rottenruins.overworld.registry.effect.customEffect.RegisterCustomEffect.STUN)) {
            return;
        }
        unlock(mob, mob);
    }

    /** 把 noai 还原成"被眩晕之前"的值，并清掉持久化标记。 */
    private static void unlock(LivingEntity entity, Mob mob) {
        CompoundTag data = PersistentItemData.get(entity);
        if (data.getBoolean(TAG_STUNNED)) {
            mob.setNoAi(data.getBoolean(TAG_WAS_NO_AI));
            PersistentItemData.update(entity, tag -> {
                tag.remove(TAG_STUNNED);
                tag.remove(TAG_WAS_NO_AI);
            });
            return;
        }
        StunLock lock = LOCKS.remove(entity.getUUID());
        if (lock != null) {
            mob.setNoAi(lock.wasNoAi());
        }
    }

    /** 重登 / 换维度后没有锁，用实体当前位置重建一个（朝向用当前值，未知道具保持原样）。 */
    private static StunLock restoreLock(LivingEntity entity) {
        CompoundTag data = PersistentItemData.get(entity);
        if (!data.getBoolean(TAG_STUNNED)) {
            return null;
        }
        StunLock lock = new StunLock(entity.getX(), entity.getY(), entity.getZ(),
                entity.getYRot(), entity.getXRot(), data.getBoolean(TAG_WAS_NO_AI));
        LOCKS.put(entity.getUUID(), lock);
        return lock;
    }

    private record StunLock(double x, double y, double z, float yaw, float pitch, boolean wasNoAi) {
    }
}
