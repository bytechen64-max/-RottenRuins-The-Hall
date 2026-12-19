package org.bytechen.rottenruins.platform.forge.badge;

import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.utils.health.HealthEngine;

/** 把彩章的固定减伤接到 HealthEngine 的血量修改事件上。 */
@Mod.EventBusSubscriber(modid = HallMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class CollapsarBadgePassiveSetup {
    private CollapsarBadgePassiveSetup() {}

    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() ->
                HealthEngine.addModificationListener(CollapsarBadgePassive::onHealthModification));
    }
}
