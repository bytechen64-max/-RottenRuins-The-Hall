package org.bytechen.rottenruins.event.impl;

import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.platform.forge.anomaly.AnomalyDamage;

/** 每 20 tick 结算一次损伤常态效果。 */
@Mod.EventBusSubscriber(modid = HallMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AnomalyDamageHandler {

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide() || entity.tickCount % AnomalyDamage.TICK_INTERVAL != 0) {
            return;
        }
        if (!AnomalyDamage.hasAny(entity)) {
            return;
        }
        AnomalyDamage.tick(entity);
    }
}
