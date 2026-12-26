package org.bytechen.rottenruins.client.rend.gui;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.api.render.GuiEffectTypes;
import org.bytechen.rottenruins.client.rend.CrimsonRiftEffect;
import org.bytechen.rottenruins.client.rend.SplendidingShaders;
import org.bytechen.rottenruins.client.rend.glint.ShaderPackDetector;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector4f;

@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = HallMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class GuiShaderRenderer {

    private GuiShaderRenderer() {}

    @SubscribeEvent
    public static void registerPreview(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("rrsrift")
                .executes(ctx -> previewRift(0))
                .then(Commands.argument("right", DoubleArgumentType.doubleArg(-10, 10))
                        .executes(ctx -> previewRift(DoubleArgumentType.getDouble(ctx, "right"))))
                .then(Commands.literal("stop").executes(ctx -> {
                    CrimsonRiftEffect.stopPreview();
                    return 1;
                })));
    }

    private static int previewRift(double right) {
        var player = Minecraft.getInstance().player;
        if (player == null) return 0;
        if (SplendidingShaders.crimsonRiftShader == null || SplendidingShaders.crimsonRiftFlashShader == null) {
            player.displayClientMessage(Component.literal("裂空着色器未加载，请检查日志中的 crimson_rift。"), false);
            return 0;
        }
        CrimsonRiftEffect.play(player, right);
        return 1;
    }

    @SubscribeEvent
    public static void renderRift(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRIPWIRE_BLOCKS) {
            CrimsonRiftEffect.capture(event.getCamera().getPosition(), event.getPoseStack().last().pose(),
                    event.getProjectionMatrix(), event.getPartialTick());
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            GuiShaderManager.getInstance().tick();
        }
    }

    @SubscribeEvent
    public static void onWorldUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            GuiShaderManager.getInstance().clearAll();
            CrimsonRiftEffect.stop();
        }
    }

    @SubscribeEvent
    public static void projectOrigins(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES
                || !GuiShaderManager.getInstance().hasActiveEffects() || ShaderPackDetector.isShadowPass()) return;

        // The HUD pass already uses an orthographic projection. Capture the world view here.
        for (GuiShaderEffect effect : GuiShaderManager.getInstance().getActiveEffects()) {
            if (effect.worldOrigin == null) continue;
            Vec3 delta = effect.worldOrigin.subtract(event.getCamera().getPosition());
            Vector4f clip = new Vector4f((float) delta.x, (float) delta.y, (float) delta.z, 1);
            event.getPoseStack().last().pose().transform(clip);
            event.getProjectionMatrix().transform(clip);
            // Clamp off-screen hits along the bearing, including throws returning behind the camera.
            float scale = Math.max(clip.w, Math.max(Math.abs(clip.x), Math.abs(clip.y)));
            effect.screenOrigin = scale > 1.0e-5F
                    ? new Vec2(0.5F + 0.5F * clip.x / scale, 0.5F - 0.5F * clip.y / scale)
                    : new Vec2(0.5F, 1.0F);
        }
    }

    @SubscribeEvent
    public static void onRenderGuiOverlay(RenderGuiOverlayEvent event) {
        if (!VanillaGuiOverlay.HOTBAR.id().equals(event.getOverlay().id())) return;
        if (!GuiShaderManager.getInstance().hasActiveEffects()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        renderAll(mc, event instanceof RenderGuiOverlayEvent.Pre, event.getPartialTick());
    }

    private static void renderAll(Minecraft mc, boolean beforeHotbar, float partialTick) {
        float time = (float) (System.currentTimeMillis() % 1_000_000L) / 1000f;
        float w = (float) mc.getWindow().getGuiScaledWidth();
        float h = (float) mc.getWindow().getGuiScaledHeight();

        for (GuiShaderEffect effect : GuiShaderManager.getInstance().getActiveEffects()) {
            boolean flash = GuiEffectTypes.TYPE_BLACK_FLASH.equals(effect.getEffectType());
            if (flash != beforeHotbar) continue;
            ShaderInstance shader = getShader(effect.getEffectType());
            if (shader == null) continue;
            if (flash) {
                if (effect.screenOrigin == null) continue;
                setUniformSafe(shader, "ImpactUV", effect.screenOrigin.x, effect.screenOrigin.y);
            }

            float intensity = flash ? effect.getIntensity(partialTick) : effect.getIntensity();
            if (intensity <= 0.005f) continue;

            float shaderTime = flash ? effect.progressSinceFirstFrame(partialTick) : time;
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            try {
                renderEffect(shader, w, h, shaderTime, intensity);
            } finally {
                RenderSystem.depthMask(true);
                RenderSystem.enableDepthTest();
                RenderSystem.disableBlend();
            }
        }
    }

    private static void renderEffect(ShaderInstance shader,
                                      float w, float h, float time, float intensity) {
        setUniformSafe(shader, "ScreenSize", w, h);
        setUniformSafe(shader, "Time", time);
        setUniformSafe(shader, "uIntensity", intensity);

        RenderSystem.setShader(() -> shader);

        Matrix4f pose = new Matrix4f();
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buf.vertex(pose,  0,  0, 0).uv(0, 0).endVertex();
        buf.vertex(pose,  0,  h, 0).uv(0, 1).endVertex();
        buf.vertex(pose,  w,  h, 0).uv(1, 1).endVertex();
        buf.vertex(pose,  w,  0, 0).uv(1, 0).endVertex();
        BufferUploader.drawWithShader(buf.end());
    }

    @Nullable
    static ShaderInstance getShader(String effectType) {
        return switch (effectType) {
            case GuiEffectTypes.TYPE_BLACK_FLASH -> SplendidingShaders.blackFlashShader;
            case GuiEffectTypes.TYPE_HORROR_VORONOI -> SplendidingShaders.guiHorrorVoronoiShader;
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
