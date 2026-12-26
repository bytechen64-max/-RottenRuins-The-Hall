package org.bytechen.rottenruins.client.entity.render.impl;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.skills.StormWhirlpoolEntity;

/**
 * 风暴潮涡流的绘制入口。
 *
 * <h3>为什么在 {@code AFTER_TRIPWIRE_BLOCKS}</h3>
 * <p>涡流是贴地的发光面：如果放进 {@code EntityRenderer.render} 里画，它会在方块与实体
 * <b>之前</b>写进深度缓冲，于是前方的地形和生物完全挡不住它，表现是"水面穿透地面"。
 * 挪到这个阶段之后，地形与实体都已经写好深度，涡流开 {@code LEQUAL}、关深度写入，
 * 于是被挡住的地方自然不画，同时它自己也不会剪掉之后画的玩家手。</p>
 *
 * <h3>相机平移只能有一次</h3>
 * <p>顶点着色器算的是 {@code ProjMat * Position}，不含相机变换，所以顶点必须是
 * <b>相机相对坐标</b>。平移在这里施加一次，{@link StormWhirlpoolRenderer#renderOne}
 * 里发的是实体的世界坐标 —— 两边必须成对，任何一边再加一次平移都会把涡流推到两倍距离之外。</p>
 */
@Mod.EventBusSubscriber(modid = HallMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class StormWhirlpoolRenderHandler {

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRIPWIRE_BLOCKS) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        PoseStack poseStack = event.getPoseStack();
        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
        float partialTick = event.getPartialTick();

        poseStack.pushPose();
        poseStack.translate(-camera.x, -camera.y, -camera.z);

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof StormWhirlpoolEntity pool && pool.isAlive()) {
                StormWhirlpoolRenderer.renderOne(pool, partialTick, poseStack);
            }
        }

        poseStack.popPose();
    }
}
