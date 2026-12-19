package org.bytechen.rottenruins.gameplay.anomaly;

import java.util.UUID;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import org.bytechen.rottenruins.api.anomaly.AnomalyAttack;
import org.bytechen.rottenruins.api.anomaly.AnomalyDamageSource;
import org.bytechen.rottenruins.api.anomaly.AnomalyType;

public final class AnomalyGunImpact {
    private AnomalyGunImpact() {}

    public static boolean hit(LivingEntity victim, DamageSource base, UUID shooter, AnomalyType type, float damage) {
        if (victim.level().isClientSide() || !victim.isAlive() || damage <= 0.0F) return false;
        DamageSource source = new AnomalyDamageSource(base, shooter,
                new AnomalyAttack(type, 2, 10));
        victim.invulnerableTime = 0;
        return victim.hurt(source, damage);
    }
}
