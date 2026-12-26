package org.bytechen.rottenruins.platform.forge.client;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.client.entity.render.impl.CourtCrystalRingRenderer;

@Mod.EventBusSubscriber(modid = HallMod.MODID, value = Dist.CLIENT)
public final class CrystalRingClientHandler {
    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            CourtCrystalRingRenderer.render(event.getPoseStack(), event.getCamera(), event.getPartialTick());
        }
    }
}
