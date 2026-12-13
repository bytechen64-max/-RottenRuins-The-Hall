package org.bytechen.rottenruins.client.entity.render.impl;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import org.bytechen.rottenruins.client.rend.SplendidingShaders;
import org.bytechen.rottenruins.client.rend.glint.LateOutlineRenderState;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/** Replays the field using the captured world-to-view matrix and projection. */
public final class VerdictFieldLateRenderQueue {

    private static final List<Entry> ENTRIES = new ArrayList<>();

    private VerdictFieldLateRenderQueue() {}

    /** 入队一个领域；必须在渲染线程、主 pass 那一刻调用，因为要快照当时的投影矩阵与相机矩阵。 */
    public static void enqueue(Matrix4f view, float worldX, float groundY, float worldZ,
                               float radius, float meshRadius, float time, float intensity,
                               float pulsePhase, float life, float ownerPresent) {
        ENTRIES.add(new Entry(WorldEffectMatrices.captureProjection(), new Matrix4f(view),
                worldX, groundY, worldZ, radius, meshRadius,
                time, intensity, pulsePhase, life, ownerPresent));
    }
    /** 回放全部入队的领域；由 {@code CosmicAfterLevelMixin} 在 合成场景后、清除场景深度前 调用。 */
    public static void renderAll() {
        if (ENTRIES.isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            ENTRIES.clear();
            return;
        }

        ShaderInstance shader = SplendidingShaders.verdictFieldShader;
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

    /** 回放一个领域；GL 状态与 renderOne 的立即绘制一致，只是目标 FBO 不同。prepareMainTargetPass 会重置混合。 */
    private static void replay(Entry e, ShaderInstance shader) {
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);       // 贴地圆盘不写深度，避免挡住地面之上的东西
        RenderSystem.disableScissor();
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);

        VerdictFieldRenderer.drawDeferred(shader, e.view(),
                e.worldX(), e.groundY(), e.worldZ(),
                e.radius(), e.meshRadius(),
                e.time(), e.intensity(), e.pulsePhase(), e.life(), e.ownerPresent());
    }

    private record Entry(Matrix4f projection, Matrix4f view,
                         float worldX, float groundY, float worldZ,
                         float radius, float meshRadius,
                         float time, float intensity, float pulsePhase,
                         float life, float ownerPresent) {}
}
