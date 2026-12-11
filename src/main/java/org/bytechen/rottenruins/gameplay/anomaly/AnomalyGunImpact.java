package org.bytechen.rottenruins.gameplay.anomaly;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.ItemStack;
import org.bytechen.rottenruins.api.anomaly.AnomalyAttack;
import org.bytechen.rottenruins.api.anomaly.AnomalyDamageSource;
import org.bytechen.rottenruins.api.anomaly.AnomalyType;

/**
 * 「异常长铳」命中结算 —— 所有异常类型的作用方式集中在这里，物品只负责发射。
 *
 * <p>两种目标分开处理：</p>
 * <ul>
 *   <li><b>玩家</b>：只挂 {@link AnomalyDamageSource}，让既有的 {@code AnomalyEngine} /
 *       {@code AnomalyCapability} 去累计进度、叠满触发、给适应 Buff —— 与王庭怪物的
 *       异常伤害完全同一条链路，不另开一套。</li>
 *   <li><b>非玩家生物</b>：它们没有异常能力，所以在这里给一次即时残留效果，
 *       否则"打僵尸和打玩家手感一样"就体现不出三种弹药的差别。</li>
 * </ul>
 */
public final class AnomalyGunImpact {

    /** 单发累计的异常进度。 */
    public static final int ANOMALY_AMOUNT = 2;
    /** 同一攻击者对同一目标、同一异常类型的进度间隔（tick）。 */
    public static final int ANOMALY_INTERVAL_TICKS = 10;

    private static final int HEAT_BURN_SECONDS = 4;
    private static final int COLD_SLOW_TICKS = 100;
    private static final int COLD_FREEZE_TICKS = 100;
    private static final int ACID_ARMOR_DAMAGE = 20;

    private AnomalyGunImpact() {}

    /**
     * 一发命中：先生成带异常意图的伤害源，再交给游戏结算。
     *
     * @param victim  被打到的生物
     * @param base    投射物自己的伤害源（用于保留击杀归属）
     * @param shooter 射击者 UUID
     * @param type    这一发弹药的异常类型
     * @param damage  基础伤害
     * @return 是否真的造成了伤害
     */
    public static boolean hit(LivingEntity victim, DamageSource base, UUID shooter, AnomalyType type, float damage) {
        if (victim.level().isClientSide() || !victim.isAlive() || damage <= 0.0F) return false;
        DamageSource source = new AnomalyDamageSource(base, shooter,
                new AnomalyAttack(type, ANOMALY_AMOUNT, ANOMALY_INTERVAL_TICKS));
        // 同一 tick 内多发射击不该被无敌帧吃掉：先清零再结算。
        victim.invulnerableTime = 0;
        boolean dealt = victim.hurt(source, damage);
        if (!dealt) return false;
        if (!(victim instanceof Player)) applyResidue(victim, type);
        return true;
    }

    /** 非玩家生物的即时异常残留；玩家走 AnomalyEngine 的持续结算。 */
    private static void applyResidue(LivingEntity victim, AnomalyType type) {
        switch (type) {
            case HEAT -> victim.setSecondsOnFire(HEAT_BURN_SECONDS);
            case COLD -> {
                victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, COLD_SLOW_TICKS, 1));
                victim.setTicksFrozen(Math.min(victim.getTicksRequiredToFreeze(), victim.getTicksFrozen() + COLD_FREEZE_TICKS));
            }
            case ACID -> corrodeArmor(victim);
        }
    }

    /** 酸异常腐蚀一件随机护甲：命中即掉耐久，比纯扣血更符合"酸"的手感。 */
    private static void corrodeArmor(LivingEntity victim) {
        List<EquipmentSlot> slots = Arrays.asList(EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET);
        Collections.shuffle(slots);
        for (EquipmentSlot slot : slots) {
            ItemStack stack = victim.getItemBySlot(slot);
            if (!stack.isEmpty() && stack.isDamageableItem()) {
                stack.hurtAndBreak(ACID_ARMOR_DAMAGE, victim, entity -> {});
                return;
            }
        }
    }
}
