package org.bytechen.rottenruins.event.impl;

import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.gameplay.anomaly.AnomalyEngine;
import org.bytechen.rottenruins.platform.forge.anomaly.ForgeAnomalyServices;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.common.EventBusSubscriber;

/** Forge forwards events; anomaly rules and effect orchestration live in gameplay. */
@EventBusSubscriber(modid = HallMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class AnomalyEventHandler {
    private AnomalyEventHandler() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onAnomalyTrigger(AnomalyTriggerEvent event) {
        AnomalyEngine.trigger(event.getEntity(), event.getAnomalyType());
    }

    @SubscribeEvent
    public static void onLivingTick(EntityTickEvent.Post event) {
        // EntityTickEvent.Post#getEntity() 返回 Entity；AnomalyEngine.tick 要 LivingEntity。
        if (event.getEntity() instanceof net.minecraft.world.entity.LivingEntity living) AnomalyEngine.tick(living);
    }

    @SubscribeEvent
    public static void onLivingHurt(LivingIncomingDamageEvent event) {
        event.setAmount(AnomalyEngine.modifyDamage(event.getEntity(), event.getSource(), event.getAmount()));
    }

    // Capture first, settle after vanilla damage and every event listener have finished.
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onLivingDamage(LivingDamageEvent.Pre event) {
        ForgeAnomalyServices.enqueue(event);
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        ForgeAnomalyServices.flush(event.getEntity());
    }
}
