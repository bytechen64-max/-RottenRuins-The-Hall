package org.bytechen.rottenruins.utils.entity;

import org.jetbrains.annotations.Nullable;

import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import static net.minecraft.world.entity.LivingEntity.DATA_HEALTH_ID;

/**
 * 改血小工具：写入走 {@link HealthAccess}（直接改原始血量字段），掉血记账进
 * {@link DirectDamageHooks}，血量归零时补一次真实死亡流程。
 */
public final class SetHealthDieUnti {

    private SetHealthDieUnti() {}

    /** 钳到 {@code [0, maxHealth]} 后写入。 */
    public static void setHealth(LivingEntity target, @Nullable LivingEntity source, float count) {
        if (target == null) {
            return;
        }
        float before = HealthAccess.read(target);
        HealthAccess.write(target, Mth.clamp(count, 0.0F, target.getMaxHealth()));
        finish(target, source, before);
    }
    public static void setDataHealth(LivingEntity target, @Nullable LivingEntity source, float count) {
        if (target == null) {
            return;
        }
        float before = HealthAccess.read(target);
        target.getEntityData().set(DATA_HEALTH_ID,count);
        finish(target, source, before);
    }
    /** 不钳制直接写原始血量（可写负值，避免 1.0E-7 这种残血让生物不死）。 */
    public static void setData(LivingEntity target, @Nullable LivingEntity source, float count) {
        if (target == null) {
            return;
        }
        float before = HealthAccess.read(target);
        HealthAccess.write(target, count);
        finish(target, source, before);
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
        if (target == null || amount <= 0.0F) {
            return;
        }
        if (isExempt(target)) {
            return;
        }
        DamageSource hurtSource = damageSource(target, source);
        triggerHurt(target, hurtSource);
        float before = HealthAccess.read(target);
        HealthAccess.write(target, Math.max(0.0F, before - amount));
        finish(target, source, before);
    }

    /** 创造 / 旁观玩家豁免真伤。 */
    private static boolean isExempt(LivingEntity target) {
        return target instanceof Player player && (player.isCreative() || player.isSpectator());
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
        if (target == null || target.isRemoved() || target.dead) {
            return;
        }
        if (HealthAccess.read(target) > 0.0F) {
            return;
        }
        HealthAccess.kill(target, damageSource(target, source));
    }

    private static void finish(LivingEntity target, @Nullable LivingEntity source, float before) {
        report(target, source, before - HealthAccess.read(target));
        target.lastDamageSource = damageSource(target, source);
        dieIfDead(target, source);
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
