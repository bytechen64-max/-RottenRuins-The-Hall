package org.bytechen.rottenruins.event.impl;

import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.gameplay.anomaly.AnomalyArc;

@Mod.EventBusSubscriber(modid = HallMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AnomalyArcHandler {
    private AnomalyArcHandler() {
    }

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        float amount = event.getAmount();
        if (amount <= 0.0F) {
            return;
        }
        float reduced = AnomalyArc.reduceNormal(event.getEntity(), amount);
        if (reduced != amount) {
            event.setAmount(reduced);
        }
    }
}
