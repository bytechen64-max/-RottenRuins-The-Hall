package org.bytechen.rottenruins.client.entity.render.impl;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import org.bytechen.rottenruins.client.rend.SplendidingShaders;
import org.bytechen.rottenruins.client.rend.glint.LateOutlineRenderState;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/** Replays the beam with the same view-space geometry and normals as the immediate pass. */
public final class VerdictBeamLateRenderQueue {

    private static final List<Entry> ENTRIES = new ArrayList<>();

    private VerdictBeamLateRenderQueue() {}

    /** 入队一道光柱；必须在渲染线程、实体渲染的那一刻调用（要快照当时的矩阵）。 */
    public static void enqueue(Matrix4f pose, Matrix3f normalToView,
                               float baseRadius, float baseLength,
                               float time, float intensity, float scanT,
                               float lifeProgress, float ageSeconds, float backCull) {
        ENTRIES.add(new Entry(WorldEffectMatrices.captureProjection(), new Matrix4f(pose),
                new Matrix3f(normalToView), baseRadius, baseLength, time, intensity, scanT,
                lifeProgress, ageSeconds, backCull));
    }
    /** 回放全部光柱；由 {@code CosmicAfterLevelMixin} 在 合成场景后、清除场景深度前 调用。 */
    public static void renderAll() {
        if (ENTRIES.isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            ENTRIES.clear();
            return;
        }

        ShaderInstance shader = SplendidingShaders.verdictBeamShader;
        if (shader == null) {
            ENTRIES.clear();
            return;
        }

        LateOutlineRenderState.prepareMainTargetPass();

        try (var projection = new WorldEffectMatrices.ProjectionScope()) {
            for (Entry e : ENTRIES) {
                projection.use(e.projection());
                replay(e, shader);
            }
        } finally {
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            LateOutlineRenderState.finishMainTargetPass();
            ENTRIES.clear();
        }
    }

    /**
     * 回放一道光柱。GL 状态与 {@code rendertype_verdict_beam} 及立即绘制路径一致，只换目标 FBO：加法混合
     * SRC_ALPHA/ONE、LEQUAL 深度、写深度、不剔除背面（玩家可能站在柱内）。{@code prepareMainTargetPass()}
     * 会把混合重置为默认，故必须自己再设一遍加法混合，否则光柱会变成半透明遮挡而不是发光。
     */
    private static void replay(Entry e, ShaderInstance shader) {
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.disableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableScissor();
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);

        VerdictBeamRenderer.applyUniforms(shader, e.baseRadius(), e.baseLength(),
                e.time(), e.intensity(), e.scanT(), e.lifeProgress(), e.ageSeconds(),
                e.normalToView(), e.backCull());
        VerdictBeamRenderer.emitGeometry(shader, e.pose(),
                e.baseRadius(), e.baseLength());
    }

    private record Entry(Matrix4f projection, Matrix4f pose, Matrix3f normalToView,
                         float baseRadius, float baseLength,
                         float time, float intensity, float scanT,
                         float lifeProgress, float ageSeconds, float backCull) {}
}
