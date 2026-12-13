package org.bytechen.rottenruins.client.entity.render.impl;

import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.skills.BlackHoleEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * 在所有实体绘制后渲染黑洞 billboard，确保场景拷贝捕获完整场景
 * （与 {@link ShockwaveRenderHandler} 相同的注入时机）。
 */
@EventBusSubscriber(modid = HallMod.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public class BlackHoleRenderHandler {

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRIPWIRE_BLOCKS) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        PoseStack ps = WorldEffectMatrices.worldToView(event);
        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(false);


        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof BlackHoleEntity bh) {
                BlackHoleRenderer.renderOne(bh, pt, ps);
            }
        }

    }
}
