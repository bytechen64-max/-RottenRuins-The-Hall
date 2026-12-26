package org.bytechen.rottenruins.event.impl;

import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.api.anomaly.AnomalyDamageSource;
import org.bytechen.rottenruins.gameplay.anomaly.AnomalyArc;
import org.bytechen.rottenruins.overworld.registry.ModDamageTypes;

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
        boolean anomaly = event.getSource() instanceof AnomalyDamageSource
                || event.getSource().is(ModDamageTypes.ANOMALY_TRUE);
        float reduced = anomaly
                ? AnomalyArc.absorbAnomaly(event.getEntity(), amount)
                : AnomalyArc.reduceNormal(event.getEntity(), amount);
        if (reduced != amount) {
            event.setAmount(reduced);
        }
        if (reduced <= 0.0F) {
            event.setAmount(0.0F);
            event.setCanceled(true);
        }
    }
}
