package org.bytechen.rottenruins.event.impl;

import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.api.anomaly.AnomalyType;
import org.bytechen.rottenruins.platform.forge.anomaly.AnomalyDamage;

/** 损伤与伤害/治疗链的交互：雨中寒冷易伤、火焰灼热易伤、塌缩禁疗。 */
@EventBusSubscriber(modid = HallMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class AnomalyDamageEvents {

    @SubscribeEvent
    public static void onHurt(LivingIncomingDamageEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide()) {
            return;
        }
        float amount = event.getAmount();
        if (AnomalyDamage.get(entity, AnomalyType.COLD) > 0 && entity.isInWaterRainOrBubble()) {
            amount *= 1.5F;
        }
        if (AnomalyDamage.get(entity, AnomalyType.HEAT) > 0
                && (event.getSource().is(DamageTypes.ON_FIRE)
                || event.getSource().is(DamageTypes.IN_FIRE)
                || event.getSource().is(DamageTypes.LAVA))) {
            amount *= 1.3F;
        }
        if (AnomalyDamage.get(entity, AnomalyType.COLLAPSE) > 0) {
            amount *= 2.0F;
        }
        event.setAmount(amount);
    }

    @SubscribeEvent
    public static void onHeal(LivingHealEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide()) {
            return;
        }
        CompoundTag data = entity.getPersistentData();
        if (!data.contains(AnomalyDamage.TAG_ROOT)) {
            return;
        }
        CompoundTag root = data.getCompound(AnomalyDamage.TAG_ROOT);
        long until = root.getLong("collapse_noheal");
        if (until > entity.level().getGameTime()) {
            event.setCanceled(true);
        }
    }
}
