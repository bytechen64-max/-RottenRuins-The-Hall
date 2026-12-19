package org.bytechen.rottenruins.utils.entity;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import org.bytechen.rottenruins.utils.ModUtils;
import org.bytechen.rottenruins.utils.health.HealthEngine;
import org.bytechen.rottenruins.utils.health.runtime.HealthController;
import org.bytechen.rottenruins.utils.health.runtime.HealthValues;
import org.bytechen.rottenruins.utils.health.runtime.AccessStrength;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

/** Server-side health storage and death settlement for direct attacks. */
public final class HealthAccess {

    private static final ThreadLocal<Set<LivingEntity>> DEATHS = new ThreadLocal<>();

    private HealthAccess() {}

    public static boolean onServerThread(@Nullable LivingEntity entity) {
        return entity != null && entity.level() instanceof ServerLevel level && level.getServer().isSameThread();
    }

    /** 读血量：游戏自己认的那个值（负血也会如实返回）。 */
    public static float read(@Nullable LivingEntity entity) {
        if (entity == null) {
            return Float.NaN;
        }
        ensureInstalled();
        return HealthController.INSTANCE.readHealth(entity);
    }

    /** 引擎是否可用（只用于自检与日志）。 */
    public static boolean isResolved() {
        ensureInstalled();
        return HealthEngine.isInstalled();
    }

    /**
     * 把血量写成 {@code value}（不钳制，可写负值）。
     *
     * @return 回读值与目标值一致时为 {@code true}
     */
    public static boolean write(@Nullable LivingEntity entity, float value) {
        return writeResult(entity, value).success();
    }

    public static HealthController.Outcome writeResult(@Nullable LivingEntity entity, float value) {
        if (!onServerThread(entity) || entity.isRemoved() || entity.dead || !Float.isFinite(value)) {
            return new HealthController.Outcome(false, "INVALID", Float.NaN, Float.NaN, value);
        }
        ensureInstalled();
        float before = read(entity);
        try {
            HealthController.Outcome outcome = HealthController.INSTANCE.setHealth(entity, value);
            if (!outcome.success()) {
                ModUtils.LOGGER.debug("[HealthAccess] {}: {} -> {} (target {})",
                        outcome.strategy(), outcome.before(), outcome.after(), value);
            }
            return outcome;
        } catch (RuntimeException | LinkageError failure) {
            ModUtils.LOGGER.warn("[HealthAccess] Engine failed, trying setHealth", failure);
            if (!HealthValues.reached(before, value, read(entity)) && !entity.isRemoved() && !entity.dead) {
                try {
                    entity.setHealth(value);
                } catch (RuntimeException | LinkageError setterFailure) {
                    ModUtils.LOGGER.debug("[HealthAccess] setHealth failed", setterFailure);
                }
            }
            float after = read(entity);
            return new HealthController.Outcome(HealthValues.reached(before, value, after),
                    "SET_HEALTH_EXCEPTION_FALLBACK", before, after, value);
        }
    }

    /** This route preserves an entity's normal setter and reports what that setter accepted. */
    public static HealthController.Outcome writeUsingSetter(LivingEntity entity, float value) {
        if (!onServerThread(entity) || entity.isRemoved() || entity.dead || !Float.isFinite(value)) {
            return new HealthController.Outcome(false, "INVALID", Float.NaN, Float.NaN, value);
        }
        float before = read(entity);
        float target = HealthEngine.fireModification(entity, before, value);
        try {
            HealthEngine.runWithSetterEventGuard(entity, () -> entity.setHealth(target));
        } catch (RuntimeException | LinkageError failure) {
            ModUtils.LOGGER.debug("[HealthAccess] Entity setter failed", failure);
        }
        float after = read(entity);
        if (Float.isFinite(after) && after != before) HealthController.INSTANCE.forget(entity);
        return new HealthController.Outcome(HealthValues.reached(before, target, after),
                "SETTER_ONLY", before, after, target);
    }

    /** Starts the regular death path for an entity whose observed health is lethal. */
    public static boolean kill(@Nullable LivingEntity target, @Nullable DamageSource source) {
        if (!onServerThread(target) || target.isRemoved() || target.dead || !HealthValues.lethal(read(target))) {
            return false;
        }
        Set<LivingEntity> active = DEATHS.get();
        if (active == null) {
            active = Collections.newSetFromMap(new IdentityHashMap<>());
            DEATHS.set(active);
        }
        if (!active.add(target)) return false;
        try {
            DamageSource cause = source != null ? source : target.damageSources().genericKill();
            HealthController.INSTANCE.trackLethalRetry(target, cause);
            try {
                target.die(cause);
            } catch (RuntimeException | LinkageError failure) {
                ModUtils.LOGGER.error("[HealthAccess] die() failed, trying kill()", failure);
                if (!deathStarted(target) && !target.isRemoved()) {
                    try {
                        target.kill();
                    } catch (RuntimeException | LinkageError lastFailure) {
                        ModUtils.LOGGER.debug("[HealthAccess] kill() failed", lastFailure);
                    }
                }
            }
            boolean died = deathStarted(target);
            if (died || read(target) > 0.0F) HealthController.INSTANCE.forget(target);
            return died;
        } finally {
            active.remove(target);
            if (active.isEmpty()) DEATHS.remove();
        }
    }

    public static boolean deathStarted(LivingEntity target) {
        return target.dead || target.getRemovalReason() == net.minecraft.world.entity.Entity.RemovalReason.KILLED;
    }

    /** 调试用：引擎当前强度与初始化状态。 */
    public static String describe() {
        ensureInstalled();
        AccessStrength strength = HealthController.INSTANCE.strength();
        return (HealthEngine.isInstalled() ? "ready" : "uninstalled") + "@" + strength;
    }

    /** 调试用：某个实体类的分析结果与候选写入方案。 */
    public static String describe(@Nullable Class<?> type) {
        if (type == null) {
            return "unresolved";
        }
        ensureInstalled();
        try {
            return HealthController.INSTANCE.describe(type);
        } catch (Throwable failure) {
            return "describe failed: " + failure;
        }
    }

    /** 兜底：万一 common setup 没跑到（比如只在数据生成里用到），第一次调用时补装一次。 */
    private static void ensureInstalled() {
        if (!HealthEngine.isInstalled()) {
            HealthEngine.install();
        }
    }
}
