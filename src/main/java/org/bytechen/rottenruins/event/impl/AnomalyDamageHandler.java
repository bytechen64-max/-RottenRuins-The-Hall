package org.bytechen.rottenruins.event.impl;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.platform.forge.anomaly.AnomalyDamage;

/** 每 20 tick 结算一次损伤常态效果。 */
@EventBusSubscriber(modid = HallMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class AnomalyDamageHandler {

    @SubscribeEvent
    public static void onLivingTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity entity)) return;
        if (entity.level().isClientSide() || entity.tickCount % AnomalyDamage.TICK_INTERVAL != 0) {
            return;
        }
        if (!AnomalyDamage.hasAny(entity)) {
            return;
        }
        AnomalyDamage.tick(entity);
    }
}
