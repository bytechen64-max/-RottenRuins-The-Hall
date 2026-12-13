package org.bytechen.rottenruins.client.entity.render.impl;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.client.rend.MeteorScreenEffect;
import org.bytechen.rottenruins.client.rend.ScreenShake;
import org.bytechen.rottenruins.client.rend.glint.ShaderPackDetector;
import org.bytechen.rottenruins.client.rend.glint.LateOutlineRenderState;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.skills.MeteorEventEntity;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * 陨石事件的绘制入口（{@code AFTER_TRIPWIRE_BLOCKS}）。
 *
 * <p>为什么不在 {@code EntityRenderer#render} 里画：十字星在 150 格高空、
 * 拖尾几十格长，都远超实体自己的包围盒；而且实体渲染阶段地形还没写完深度，
 * 高空的东西会"穿透"山体。挪到地形之后，遮挡关系才成立。</p>
 *
 * <p>"刚砸中"那一帧在这里抓：{@link MeteorEventEntity#consumeClientImpact()}
 * 是一次性的，读到就触发屏幕抖动与 3bit 屏效 —— 不需要额外的网络包。</p>
 */
@EventBusSubscriber(modid = HallMod.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public class MeteorEventRenderHandler {
    private record Frame(List<MeteorEventEntity> entities, float partialTick, Matrix4f view,
                         float[] basis, Vec3 camera, Matrix4f projection) {}

    private static Frame deferred;

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRIPWIRE_BLOCKS) return;
        if (ShaderPackDetector.isShadowPass()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        List<MeteorEventEntity> list = null;
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof MeteorEventEntity meteor) {
                if (list == null) list = new ArrayList<>(1);
                list.add(meteor);
            }
        }
        if (list == null) return;

        PoseStack ps = WorldEffectMatrices.worldToView(event);
        Vec3 camera = event.getCamera().getPosition();
        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(false);

        Matrix4f view = new Matrix4f(ps.last().pose());
        float[] basis = new float[9];
        CrimsonVowRenderSupport.viewBasis(ps.last(), basis);

        for (MeteorEventEntity meteor : list) {
            if (meteor.consumeClientImpact()) {
                ScreenShake.impact(1.0f);
                MeteorScreenEffect.trigger(meteor.getSeed() % 977, meteor.position());
            }
        }

        Frame frame = new Frame(list, pt, view, basis, camera, WorldEffectMatrices.captureProjection());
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
        for (MeteorEventEntity meteor : frame.entities()) {
            MeteorEventRenderer.draw(meteor, frame.partialTick(), frame.view(), frame.basis(), frame.camera());
        }
    }
}
