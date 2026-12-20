package org.bytechen.rottenruins.event.impl;

import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.gameplay.anomaly.AnomalyEngine;
import org.bytechen.rottenruins.gameplay.anomaly.AnomalyRuntime;
import org.bytechen.rottenruins.gameplay.anomaly.AnomalyTimer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = HallMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AnomalyEventHandler {
    private AnomalyEventHandler() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onAnomalyTrigger(AnomalyTriggerEvent event) {
        if (event.isCanceled()) return;
        AnomalyEngine.trigger(event.getEntity(), event.getAnomalyType());
    }

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        AnomalyEngine.tick(event.getEntity());
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onLivingHurt(LivingHurtEvent event) {
        event.setAmount(AnomalyEngine.modifyDamage(event.getEntity(), event.getSource(), event.getAmount()));
    }

    @SubscribeEvent
    public static void onLivingHeal(LivingHealEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide() || !(entity.level() instanceof ServerLevel)) return;
        long now = entity.level().getGameTime();
        if (AnomalyRuntime.services().timer(entity, AnomalyTimer.COLLAPSE_NO_HEAL) > now) {
            event.setCanceled(true);
        }
    }

}
