package org.bytechen.rottenruins.client.rend.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.client.rend.SplendidingShaders;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import net.neoforged.fml.common.EventBusSubscriber;
import com.mojang.blaze3d.vertex.BufferUploader;

@OnlyIn(Dist.CLIENT)
@EventBusSubscriber(modid = HallMod.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public final class GuiShaderRenderer {

    private GuiShaderRenderer() {}

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        {
            GuiShaderManager.getInstance().tick();
        }
    }

    @SubscribeEvent
    public static void onWorldUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            GuiShaderManager.getInstance().clearAll();
        }
    }

    @SubscribeEvent
    public static void onRenderGuiLayerPost(RenderGuiLayerEvent.Post event) {
        // Only render once per frame — use HOTBAR layer (drawn last before chat)
        if (!VanillaGuiLayers.HOTBAR.equals(event.getName())) return;
        if (!GuiShaderManager.getInstance().hasActiveEffects()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        renderAll(mc);
    }

    private static void renderAll(Minecraft mc) {
        float time = (float) (System.currentTimeMillis() % 1_000_000L) / 1000f;
        float w = (float) mc.getWindow().getGuiScaledWidth();
        float h = (float) mc.getWindow().getGuiScaledHeight();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);

        for (GuiShaderEffect effect : GuiShaderManager.getInstance().getActiveEffects()) {
            ShaderInstance shader = getShader(effect.getEffectType());
            if (shader == null) continue;

            float intensity = effect.getIntensity();
            if (intensity <= 0.005f) continue;

            renderEffect(shader, w, h, time, intensity);
        }

        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }

    private static void renderEffect(ShaderInstance shader,
                                      float w, float h, float time, float intensity) {
        setUniformSafe(shader, "ScreenSize", w, h);
        setUniformSafe(shader, "Time", time);
        setUniformSafe(shader, "uIntensity", intensity);

        RenderSystem.setShader(() -> shader);

        Matrix4f pose = new Matrix4f();
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buf.addVertex(pose,  0,  0, 0).setUv(0, 0);
        buf.addVertex(pose,  0,  h, 0).setUv(0, 1);
        buf.addVertex(pose,  w,  h, 0).setUv(1, 1);
        buf.addVertex(pose,  w,  0, 0).setUv(1, 0);
        BufferUploader.drawWithShader(buf.build());
    }

    @Nullable
    static ShaderInstance getShader(String effectType) {
        return switch (effectType) {
            case org.bytechen.rottenruins.api.render.GuiEffectTypes.TYPE_HORROR_VORONOI -> SplendidingShaders.guiHorrorVoronoiShader;
            default -> null;
        };
    }

    private static void setUniformSafe(ShaderInstance shader, String name, float v) {
        if (shader.getUniform(name) != null) {
            shader.safeGetUniform(name).set(v);
        }
    }

    private static void setUniformSafe(ShaderInstance shader, String name, float v0, float v1) {
        if (shader.getUniform(name) != null) {
            shader.safeGetUniform(name).set(v0, v1);
        }
    }
}
