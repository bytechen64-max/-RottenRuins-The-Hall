package org.bytechen.rottenruins.utils.entity;

import javax.annotation.Nullable;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.bytechen.rottenruins.utils.health.runtime.HealthController;
import org.bytechen.rottenruins.utils.health.runtime.HealthValues;

/** Direct skill damage uses verified server health writes and keeps its original damage source. */
public final class DirectHealth {

    private DirectHealth() {}

    /** 读当前血量；实体为空时返回 {@link Float#NaN} 让调用方走兜底。 */
    public static float getHealth(@Nullable LivingEntity entity) {
        return entity == null ? Float.NaN : HealthAccess.read(entity);
    }

    /** 把血量精确置为 {@code value}（不钳制，允许 0 以下）。 */
    public static boolean setHealth(@Nullable LivingEntity entity, float value) {
        if (entity == null) {
            return false;
        }
        return SetHealthDieUnti.applyDirect(entity, null, entity.damageSources().magic(), value).success();
    }

    /** 在现有血量上加减 {@code delta}。 */
    public static boolean addHealth(@Nullable LivingEntity entity, float delta) {
        if (entity == null) {
            return false;
        }
        float current = getHealth(entity);
        if (!Float.isFinite(current)) {
            return false;
        }
        return setHealth(entity, current + delta);
    }

    /** 虚空剑「蹲下左键」的斩杀值：写负数保证判定到 <= 0。 */
    public static boolean setHealthToMinusOne(@Nullable LivingEntity target) {
        return setHealth(target, -1.0F);
    }

    public static boolean setHealthToMinusOne(LivingEntity target, DamageSource source) {
        return SetHealthDieUnti.applyDirect(target, null, source, -1.0F).success();
    }

    /**
     * 技能伤害统一入口：读血量 → 减 → 写回；血量 {@code <= 0} 时走真实死亡流程（有掉落）。
     * <p>创造/旁观玩家直接跳过（否则测试 boss 会被自己的技能打死）。
     */
    public static boolean damage(@Nullable LivingEntity target, float amount, @Nullable DamageSource source) {
        if (!HealthAccess.onServerThread(target) || !Float.isFinite(amount) || amount <= 0.0F || target.isRemoved()) {
            return false;
        }
        if (DamageImmunity.isImmune(target)) {
            return false;
        }
        float before = getHealth(target);
        if (!Float.isFinite(before) || before <= 0.0F) {
            return false;
        }

        LivingEntity attacker = source != null && source.getEntity() instanceof LivingEntity living ? living : null;
        DamageSource cause = source != null ? source : target.damageSources().magic();
        float requested = (float) Math.max(-Float.MAX_VALUE, (double) before - amount);
        HealthController.Outcome result = SetHealthDieUnti.applyDamage(target, attacker, cause, requested, true);
        float applied = HealthValues.damage(result.before(), result.after());
        if (source != null && applied > 0.0F) {
            org.bytechen.rottenruins.gameplay.anomaly.AnomalyEngine.onDamage(target, source, applied);
        }
        return applied > 0.0F;
    }

    /** 按最大生命值的百分比改血。 */
    public static boolean damagePercentOfMax(@Nullable LivingEntity target, float percent,
                                             @Nullable DamageSource source) {
        if (target == null || !Float.isFinite(percent) || percent <= 0.0F) {
            return false;
        }
        float max = target.getMaxHealth();
        if (!Float.isFinite(max) || max <= 0.0F) {
            return false;
        }
        return damage(target, (float) Math.min(Float.MAX_VALUE, (double) max * percent / 100.0), source);
    }

    /** 清掉无敌帧与受击红闪，让紧接着的第二次结算真的落下。 */
    public static void clearHurtGuard(@Nullable LivingEntity target) {
        if (target == null) {
            return;
        }
        target.invulnerableTime = 0;
        target.hurtTime = 0;
    }

    /** Completes death after a separate write has left verified lethal health. */
    public static void finishOff(@Nullable LivingEntity target, @Nullable DamageSource source) {
        if (target == null || target.isRemoved() || target.dead) {
            return;
        }
        float health = HealthAccess.read(target);
        if (!HealthValues.lethal(health)) {
            return;
        }
        HealthAccess.kill(target, source);
    }
}
