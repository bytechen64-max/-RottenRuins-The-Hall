package org.bytechen.rottenruins.event.impl;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.utils.entity.DirectDamageHooks;
import net.neoforged.fml.common.EventBusSubscriber;

/** 把 {@link LifeStealHandlers} 挂到直接改血入口上（{@code SetHealthDieUnti} 不走伤害事件）。 */
@EventBusSubscriber(modid = HallMod.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class LifeStealSetup {

    private LifeStealSetup() {}

    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        // 1.21.1：FMLCommonSetupEvent 不再提供 enqueueWork（javac 实证 cannot find symbol；它已不是 ParallelDispatchEvent），
        // 直接调用即可；时序仍是"common setup 期间"、仍早于任何伤害结算。
        DirectDamageHooks.add(LifeStealHandlers::onDirectDamage);
    }
}
