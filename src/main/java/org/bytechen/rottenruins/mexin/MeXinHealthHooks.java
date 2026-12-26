package org.bytechen.rottenruins.mexin;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import org.bytechen.rottenruins.utils.health.runtime.HealthController;

/** Observes writes to a watched entity. All actual writes stay in the server health engine. */
public final class MeXinHealthHooks {
    private MeXinHealthHooks() {}

    @MeXin(clazz = LivingEntity.class, method = "setHealth", srg = "m_21153_", desc = "(F)V",
            type = MeXinType.MIX_BEFORE_RETURN, includextend = true)
    public static void afterSetHealth(LivingEntity entity, float requested) {
        if (observes(entity)) HealthController.INSTANCE.observeSetter(entity, requested);
    }

    @MeXin(clazz = LivingEntity.class, method = "heal", srg = "m_5634_", desc = "(F)V", includextend = true)
    public static void beforeHeal(LivingEntity entity, float amount) {
        if (amount > 0.0F && observes(entity)) HealthController.INSTANCE.observeHealStart(entity);
    }

    @MeXin(clazz = LivingEntity.class, method = "heal", srg = "m_5634_", desc = "(F)V",
            type = MeXinType.MIX_BEFORE_RETURN, includextend = true)
    public static void afterHeal(LivingEntity entity, float amount) {
        if (amount > 0.0F && observes(entity)) HealthController.INSTANCE.observeHealEnd(entity);
    }

    @MeXin(clazz = SynchedEntityData.class, method = "set", srg = "m_276349_",
            desc = "(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;Z)V",
            type = MeXinType.MIX_BEFORE_RETURN)
    public static void afterDataSet(SynchedEntityData data, EntityDataAccessor<?> accessor, Object value, boolean force) {
        if (HealthController.INSTANCE.isObserving() && value instanceof Float health
                && accessor == LivingEntity.DATA_HEALTH_ID) {
            HealthController.INSTANCE.observeDataWrite(data, health);
        }
    }

    @MeXin(clazz = LivingEntity.class, method = "hurt", srg = "m_6469_",
            desc = "(Lnet/minecraft/world/damagesource/DamageSource;F)Z", includextend = true)
    public static void beforeHurt(LivingEntity entity, DamageSource source, float amount) {
        if (amount > 0.0F && observes(entity)) HealthController.INSTANCE.observeHurtStart(entity);
    }

    @MeXin(clazz = LivingEntity.class, method = "hurt", srg = "m_6469_",
            desc = "(Lnet/minecraft/world/damagesource/DamageSource;F)Z",
            type = MeXinType.MIX_BEFORE_RETURN, includextend = true)
    public static void afterHurt(LivingEntity entity, DamageSource source, float amount) {
        if (amount > 0.0F && observes(entity)) HealthController.INSTANCE.observeHurtEnd(entity);
    }

    @MeXin(clazz = LivingEntity.class, method = "die", srg = "m_6667_",
            desc = "(Lnet/minecraft/world/damagesource/DamageSource;)V",
            type = MeXinType.MIX_BEFORE_RETURN, includextend = true)
    public static void afterDeath(LivingEntity entity, DamageSource source) {
        if ((entity.dead || entity.isRemoved()) && observes(entity)) HealthController.INSTANCE.forget(entity);
    }
    private static boolean observes(LivingEntity entity) {
        return HealthController.INSTANCE.isObserving() && entity.level() instanceof ServerLevel level
                && level.getServer().isSameThread();
    }
}
