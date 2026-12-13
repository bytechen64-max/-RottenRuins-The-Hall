package org.bytechen.rottenruins.utils.entity;

import javax.annotation.Nullable;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * 用原版 setHealth 写血，并在血量归零时补一次死亡结算。
 */
public final class SetHealthDeath {
    private SetHealthDeath() {
    }

    public static void apply(LivingEntity target, float amount, @Nullable DamageSource source) {
        if (target == null || amount <= 0.0F || target.isRemoved()) {
            return;
        }
        float value = Math.max(0.0F, target.getHealth() - amount);
        target.setHealth(value);
        if (value > 0.0F) {
            return;
        }
        if (target.dead) {
            return;
        }
        DamageSource death = source == null ? target.damageSources().generic() : source;
        target.setLastHurtByMob(null);
        target.getCombatTracker().recordDamage(death, amount);
        target.die(death);
    }
}
