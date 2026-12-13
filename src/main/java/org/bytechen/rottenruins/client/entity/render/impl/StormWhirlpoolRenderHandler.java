package org.bytechen.rottenruins.client.entity.render.impl;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.client.rend.glint.ShaderPackDetector;
import org.bytechen.rottenruins.client.rend.glint.LateOutlineRenderState;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.skills.StormWhirlpoolEntity;
import net.neoforged.fml.common.EventBusSubscriber;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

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
@EventBusSubscriber(modid = HallMod.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public class StormWhirlpoolRenderHandler {

    private record Frame(List<StormWhirlpoolEntity> entities, float partialTick, PoseStack pose,
                         Matrix4f projection) {}

    private static Frame deferred;

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRIPWIRE_BLOCKS || ShaderPackDetector.isShadowPass()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        List<StormWhirlpoolEntity> pools = new ArrayList<>();
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof StormWhirlpoolEntity pool && pool.isAlive()) pools.add(pool);
        }
        if (pools.isEmpty()) return;

        Frame frame = new Frame(pools, event.getPartialTick().getGameTimeDeltaPartialTick(false),
                WorldEffectMatrices.worldToView(event), WorldEffectMatrices.captureProjection());
        if (ShaderPackDetector.isIrisShaderPackActive()) {
            deferred = frame;
        } else {
            draw(frame);
        }
    }

    public static void renderDeferred() {
        Frame frame = deferred;
        deferred = null;
        if (frame == null || Minecraft.getInstance().level == null) return;

        LateOutlineRenderState.prepareMainTargetPass();
        try (var projection = new WorldEffectMatrices.ProjectionScope()) {
            projection.use(frame.projection());
            draw(frame);
        } finally {
            LateOutlineRenderState.finishMainTargetPass();
        }
    }

    private static void draw(Frame frame) {
        for (StormWhirlpoolEntity pool : frame.entities()) {
            StormWhirlpoolRenderer.renderOne(pool, frame.partialTick(), frame.pose());
        }
    }
}
