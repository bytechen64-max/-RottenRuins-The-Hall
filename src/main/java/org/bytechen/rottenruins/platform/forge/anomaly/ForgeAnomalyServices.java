package org.bytechen.rottenruins.platform.forge.anomaly;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.registries.ForgeRegistries;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.api.anomaly.AnomalyType;
import org.bytechen.rottenruins.content.anomaly.HallAnomalyAttacks;
import org.bytechen.rottenruins.core.anomaly.AnomalyState;
import org.bytechen.rottenruins.gameplay.anomaly.AnomalyRuntime;
import org.bytechen.rottenruins.gameplay.anomaly.AnomalyTimer;
import org.bytechen.rottenruins.overworld.registry.CapabilityRegistry;
import org.bytechen.rottenruins.overworld.registry.ModDamageTypes;
import org.bytechen.rottenruins.overworld.registry.capability.anomaly.AnomalyCapability;
import org.bytechen.rottenruins.overworld.registry.capability.threat.ThreatHelper;

public final class ForgeAnomalyServices implements AnomalyRuntime.Services {
    private static AnomalyCapability capability(LivingEntity entity) {
        return entity.getCapability(CapabilityRegistry.ANOMALY_CAP).orElse(null);
    }

    @Override public AnomalyState<AnomalyType> state(LivingEntity entity) {
        AnomalyCapability cap = capability(entity);
        return cap == null ? null : cap.state();
    }

    @Override public boolean addProgress(LivingEntity entity, AnomalyType type, int amount) {
        AnomalyCapability cap = capability(entity);
        return cap != null && cap.addProgress(entity, type, amount);
    }

    @Override public long timer(LivingEntity entity, AnomalyTimer timer) {
        AnomalyCapability cap = capability(entity);
        return cap == null ? 0L : cap.timer(timer);
    }

    @Override public void setTimer(LivingEntity entity, AnomalyTimer timer, long until) {
        AnomalyCapability cap = capability(entity);
        if (cap != null) cap.setTimer(timer, until);
    }

    @Override public boolean isTrueAnomalyDamage(DamageSource source) {
        return source.is(ModDamageTypes.ANOMALY_TRUE);
    }

    @Override public boolean isHallDamage(DamageSource source) {
        return isHallAttacker(source.getDirectEntity()) || isHallAttacker(source.getEntity());
    }

    private static boolean isHallAttacker(Entity entity) {
        if (entity == null) return false;
        if (ThreatHelper.isHallCreature(entity)) return true;
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        return id != null && HallMod.MODID.equals(id.getNamespace())
                && HallAnomalyAttacks.find(id.getNamespace(), id.getPath(), false) != null;
    }

    @Override public void trueDamage(LivingEntity victim, float amount, AnomalyType type) {
        if (victim.level().isClientSide() || !(amount > 0.0F) || !victim.isAlive()) return;
        var holder = victim.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(ModDamageTypes.ANOMALY_TRUE);
        DamageSource source = new DamageSource(holder);
        victim.invulnerableTime = 0;
        victim.hurt(source, amount);
    }

}
