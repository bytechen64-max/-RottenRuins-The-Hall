package org.bytechen.rottenruins.utils.entity;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.bytechen.rottenruins.utils.health.HealthEngine;
import org.bytechen.rottenruins.utils.health.runtime.HealthController;
import org.bytechen.rottenruins.utils.health.runtime.HealthValues;

import static net.minecraft.world.entity.LivingEntity.DATA_HEALTH_ID;

/**
 * 改血小工具：写入走 {@link HealthAccess}（直接改原始血量字段），掉血记账进
 * {@link DirectDamageHooks}，血量归零时补一次真实死亡流程。
 */
public final class SetHealthDieUnti {

    private static final ThreadLocal<Set<LivingEntity>> NATIVE_DAMAGE = new ThreadLocal<>();

    private SetHealthDieUnti() {}

    /** 钳到 {@code [0, maxHealth]} 后写入。 */
    public static void setHealth(LivingEntity target, @Nullable LivingEntity source, float count) {
        if (!canWrite(target, count)) {
            return;
        }
        applyDirect(target, source, damageSource(target, source), Mth.clamp(count, 0.0F, target.getMaxHealth()));
    }
    public static void setDataHealth(LivingEntity target, @Nullable LivingEntity source, float count) {
        if (!canWrite(target, count)) {
            return;
        }
        float before = HealthAccess.read(target);
        count = HealthEngine.fireModification(target, before, count);
        target.entityData.set(DATA_HEALTH_ID, count);
        finish(target, source, damageSource(target, source), before, HealthAccess.read(target), true);
    }
    /** 不钳制直接写原始血量（可写负值，避免 1.0E-7 这种残血让生物不死）。 */
    public static void setData(LivingEntity target, @Nullable LivingEntity source, float count) {
        if (!canWrite(target, count)) {
            return;
        }
        applyDirect(target, source, damageSource(target, source), count);
    }

    public static HealthController.Outcome applyDirect(LivingEntity target, @Nullable LivingEntity attacker,
                                                        DamageSource source, float value) {
        if (!canWrite(target, value)) {
            return new HealthController.Outcome(false, "INVALID", Float.NaN, Float.NaN, value);
        }
        HealthController.Outcome result = HealthAccess.writeResult(target, value);
        finish(target, attacker, source, result.before(), result.after(), true);
        return result;
    }

    /**
     * Applies damage via direct storage, with one native hit for any unaccepted remainder.
     * Exact health setters and explicit executions continue to choose their own fallback.
     */
    public static HealthController.Outcome applyDamage(LivingEntity target, @Nullable LivingEntity attacker,
                                                        DamageSource source, float value, boolean allowNativeFallback) {
        if (!canWrite(target, value) || isNativeFallback(target)) {
            return new HealthController.Outcome(false, "INVALID", Float.NaN, Float.NaN, value);
        }
        HealthController.Outcome result = HealthAccess.writeResult(target, value);
        boolean usedNativeDamage = false;
        if (!result.success() && allowNativeFallback && !"ROLLBACK_FAILED".equals(result.strategy())
                && !target.isRemoved() && !HealthAccess.deathStarted(target)) {
            float amount = HealthValues.remainingDamage(result.before(), value, result.after());
            if (amount > 0.0F) {
                float after = tryNativeDamage(target, source, amount);
                if (Float.isFinite(after) && after != result.after()) {
                    usedNativeDamage = true;
                    result = new HealthController.Outcome(HealthValues.reached(result.before(), value, after),
                            "NATIVE_HURT after " + result.strategy(), result.before(), after, value);
                }
            }
        }
        finish(target, attacker, source, result.before(), result.after(), !usedNativeDamage);
        return result;
    }

    /** Native-event accounting is deferred to the same verified settlement as the direct portion. */
    public static boolean isNativeFallback(LivingEntity target) {
        Set<LivingEntity> targets = NATIVE_DAMAGE.get();
        return targets != null && targets.contains(target);
    }

    private static float tryNativeDamage(LivingEntity target, DamageSource source, float amount) {
        Set<LivingEntity> targets = NATIVE_DAMAGE.get();
        if (targets == null) {
            targets = Collections.newSetFromMap(new IdentityHashMap<>());
            NATIVE_DAMAGE.set(targets);
        }
        targets.add(target);
        try {
            target.hurt(source, amount);
        } catch (RuntimeException | LinkageError failure) {
            org.bytechen.rottenruins.utils.ModUtils.LOGGER.debug("[HealthAccess] Native damage fallback failed", failure);
        } finally {
            targets.remove(target);
            if (targets.isEmpty()) NATIVE_DAMAGE.remove();
        }
        return HealthAccess.read(target);
    }

    private static boolean canWrite(@Nullable LivingEntity target, float value) {
        return HealthAccess.onServerThread(target) && !target.isRemoved()
                && !target.dead && Float.isFinite(value);
    }

    /**
     * 真伤 + 受击表现：创造 / 旁观豁免，直接改血（护甲、抗性药水、伤害吸收、无敌帧都不参与），
     * 并每次调用都补一次 0 伤害 {@code hurt} 让受击红闪 / 受击音效 / 受击标记照常触发。
     *
     * <p>与 {@link #setHealth} 的区别只有两点：<b>先做创造/旁观豁免</b>，以及<b>打完血补一次受击表现</b>。
     * 受击表现<b>每 tick 都触发</b>（先清目标的无敌帧与残留受击计时），所以逐 tick 的真伤读起来是连续的，
     * 不会被原版的 10 tick 无敌帧吃掉一半；0 伤害被原版整段吞掉时手动补 {@code hurtTime}。</p>
     *
     * @param amount 要扣的血量（点，正数）
     */
    public static void damage(LivingEntity target, @Nullable LivingEntity source, float amount) {
        if (!canWrite(target, amount) || amount <= 0.0F || DamageImmunity.isImmune(target)) {
            return;
        }
        DamageSource hurtSource = damageSource(target, source);
        triggerHurt(target, hurtSource);
        float before = HealthAccess.read(target);
        if (Float.isFinite(before) && before > 0.0F) {
            applyDamage(target, source, hurtSource, Math.max(0.0F, before - amount), true);
        }
    }

    /**
     * 0 伤害 hurt 只为受击表现：<b>每次都清无敌帧</b>，所以逐 tick 调用也能连续触发，
     * 不会被目标的 10 tick 无敌帧挡掉。
     */
    private static void triggerHurt(LivingEntity target, DamageSource source) {
        target.invulnerableTime = 0;
        if (!target.hurt(source, 0.0F)) {
            // 原版会把 0 伤害整段吞掉：手动补红闪与客户端同步
            target.hurtTime = 10;
            target.hurtDuration = 10;
            target.hurtMarked = true;
        }
    }

    /** 血量已归零就补一次真实死亡：掉落表、死亡事件、Boss 血条都要靠 {@code die()} 才会走。 */
    public static void dieIfDead(LivingEntity target, @Nullable LivingEntity source) {
        if (!HealthAccess.onServerThread(target) || target.isRemoved() || target.dead) {
            return;
        }
        if (!HealthValues.lethal(HealthAccess.read(target))) {
            return;
        }
        HealthAccess.kill(target, damageSource(target, source));
    }

    private static void finish(LivingEntity target, @Nullable LivingEntity attacker,
                               DamageSource source, float before, float after, boolean settleDeath) {
        float accepted = HealthValues.damage(before, after);
        if (accepted > 0.0F || HealthValues.lethal(after)) {
            target.lastDamageSource = source;
            if (settleDeath && attacker != null && HealthValues.lethal(after) && !HealthAccess.deathStarted(target)) {
                target.setLastHurtByMob(attacker);
                if (attacker instanceof Player player) target.setLastHurtByPlayer(player);
            }
        }
        report(target, attacker, accepted);
        if (settleDeath && HealthValues.lethal(after)) {
            HealthAccess.kill(target, source);
        }
    }

    private static DamageSource damageSource(LivingEntity target, @Nullable LivingEntity source) {
        return source == null ? target.damageSources().magic() : target.damageSources().mobAttack(source);
    }

    /** 只把「掉血」报到 {@link DirectDamageHooks}，回血与无变化都忽略。 */
    private static void report(LivingEntity target, @Nullable LivingEntity source, float delta) {
        if (delta > 0.0F) {
            DirectDamageHooks.fire(target, source, delta);
        }
    }
}
