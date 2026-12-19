package org.bytechen.rottenruins.client.rend;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.client.entity.render.impl.ShockwaveRenderer;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

/** 坍缩使徒 skill_4 的环境瞬间黑白屏效（rendertype_collapsar_bw），由 CollapsarHaloRenderer 在 AFTER_LEVEL 调用。 */
public final class CollapsarScreenEffect {

    private CollapsarScreenEffect() {}

    private static long startMillis = Long.MIN_VALUE;
    private static final long DURATION_MS = 1500L;

    public static void trigger() {
        startMillis = System.currentTimeMillis();
    }

    public static float intensity() {
        if (startMillis == Long.MIN_VALUE) return 0f;
        long age = System.currentTimeMillis() - startMillis;
        if (age < 0 || age > DURATION_MS) {
            startMillis = Long.MIN_VALUE;
            return 0f;
        }
        float t = age / 1000f;
        return 1f - Mth.clamp((t - 0.8f) / 0.7f, 0f, 1f);
    }

    public static void render() {
        float i = intensity();
        if (i <= 0.004f) return;

        ShaderInstance sh = SplendidingShaders.collapsarBwShader;
        if (sh == null) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        Matrix4f savedProjection = new Matrix4f(RenderSystem.getProjectionMatrix());
        int prevTexture = GlStateManager._getInteger(GL11.GL_TEXTURE_BINDING_2D);
        try {
            ShockwaveRenderer.copySceneForOverlay();
            int sceneTex = ShockwaveRenderer.sceneTextureForOverlay();
            if (sceneTex <= 0) return;
            RenderSystem.activeTexture(GL13.GL_TEXTURE0);
            RenderSystem.bindTexture(sceneTex);
            sh.setSampler("SceneTexture", sceneTex);
            RenderSystem.setProjectionMatrix(
                    new Matrix4f().setOrtho(0f, 1f, 0f, 1f, -1f, 1f),
                    VertexSorting.DISTANCE_TO_ORIGIN);
            RenderSystem.setShader(() -> sh);
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.disableBlend();

            var uIntensity = sh.getUniform("uIntensity");
            if (uIntensity != null) uIntensity.set(i);
            var uTime = sh.getUniform("uTime");
            if (uTime != null) uTime.set((System.currentTimeMillis() - startMillis) / 1000f);

            Matrix4f identity = new Matrix4f();
            BufferBuilder buffer = Tesselator.getInstance().getBuilder();
            buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            buffer.vertex(identity, 0f, 0f, 0f).color(1f, 1f, 1f, 1f).endVertex();
            buffer.vertex(identity, 0f, 1f, 0f).color(1f, 1f, 1f, 1f).endVertex();
            buffer.vertex(identity, 1f, 1f, 0f).color(1f, 1f, 1f, 1f).endVertex();
            buffer.vertex(identity, 1f, 0f, 0f).color(1f, 1f, 1f, 1f).endVertex();
            BufferUploader.drawWithShader(buffer.end());
        } catch (Throwable t) {
            HallMod.LOGGER.error("[Collapsar] black-white screen effect failed", t);
        } finally {
            GlStateManager._bindTexture(prevTexture);
            RenderSystem.setProjectionMatrix(savedProjection, VertexSorting.DISTANCE_TO_ORIGIN);
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            RenderSystem.defaultBlendFunc();
        }
    }
}
