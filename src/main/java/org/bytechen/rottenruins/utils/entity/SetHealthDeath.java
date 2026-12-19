package org.bytechen.rottenruins.utils.entity;

import javax.annotation.Nullable;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.bytechen.rottenruins.utils.health.runtime.HealthValues;

/**
 * 用原版 setHealth 写血，并在血量归零时补一次死亡结算。
 */
public final class SetHealthDeath {
    private SetHealthDeath() {
    }

    public static void apply(LivingEntity target, float amount, @Nullable DamageSource source) {
        if (!HealthAccess.onServerThread(target) || !Float.isFinite(amount) || amount <= 0.0F || target.isRemoved()
                || target.dead) {
            return;
        }
        float before = HealthAccess.read(target);
        if (!Float.isFinite(before) || before <= 0.0F) {
            return;
        }
        float after = HealthAccess.writeUsingSetter(target, Math.max(0.0F, before - amount)).after();
        if (!HealthValues.lethal(after) || target.dead || target.isRemoved()) {
            return;
        }
        DamageSource death = source == null ? target.damageSources().generic() : source;
        target.setLastHurtByMob(null);
        target.getCombatTracker().recordDamage(death, HealthValues.damage(before, after));
        HealthAccess.kill(target, death);
    }
}
