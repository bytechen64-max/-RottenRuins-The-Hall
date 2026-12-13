package org.bytechen.rottenruins.event.impl;

import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.overworld.registry.RegisterEffect;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = HallMod.MODID)
public final class ApoptosisHealingHandler {
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHeal(LivingHealEvent event) {
        // 21.1：hasEffect 收 Holder<MobEffect>，RegisterEffect.APOPTOSIS 本身就是 DeferredHolder（= Holder），
        // 这里**不能** .get()（.get() 会剥成裸 MobEffect，反而编不过）。
        if (event.getEntity().hasEffect(RegisterEffect.APOPTOSIS)) {
            event.setAmount(event.getAmount() * 0.5F);
        }
    }
}
