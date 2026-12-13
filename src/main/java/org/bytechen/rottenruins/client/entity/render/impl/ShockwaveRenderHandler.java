package org.bytechen.rottenruins.client.entity.render.impl;

import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.skills.ShockwaveEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * Renders all active shockwave entities after all other entities
 * have been drawn, so the framebuffer copy captures the complete
 * scene including mobs and items within the distortion area.
 */
@EventBusSubscriber(modid = HallMod.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public class ShockwaveRenderHandler {

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRIPWIRE_BLOCKS) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        PoseStack ps = WorldEffectMatrices.worldToView(event);
        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(false);


        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof ShockwaveEntity sw) {
                ShockwaveRenderer.renderOne(sw, pt, ps);
            }
        }

    }
}
