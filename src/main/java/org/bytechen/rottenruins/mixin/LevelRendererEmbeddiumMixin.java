package org.bytechen.rottenruins.mixin;

import org.bytechen.rottenruins.client.rend.glint.HeldItemOutlineCompat;
import org.bytechen.rottenruins.client.rend.glint.HeldItemOutlineRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = LevelRenderer.class, priority = 1100)
public abstract class LevelRendererEmbeddiumMixin {
    @Inject(method = "renderLevel",
            at = @At(value = "CONSTANT", args = "stringValue=translucent"),
            require = 0)
    private void itemglint$runEmbeddiumOculusSolidCompatPass(net.minecraft.client.DeltaTracker deltaTracker,
                                                              boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer,
                                                              LightTexture lightTexture, Matrix4f frustumMatrix,
                                                              Matrix4f projectionMatrix, CallbackInfo ci) {
        // 1.21.1：renderLevel 的 PoseStack 是方法内局部变量，取不到，用恒等栈兜底。
        PoseStack poseStack = new PoseStack();
        float tickDelta = deltaTracker.getGameTimeDeltaPartialTick(false);
        Minecraft minecraft = Minecraft.getInstance();
        if (HeldItemOutlineCompat.shouldUseEmbeddiumOculusPipeline(minecraft)) {
            HeldItemOutlineRenderer.renderOculusShaderpackCompatPass(
                    minecraft,
                    poseStack,
                    tickDelta,
                    camera,
                    gameRenderer,
                    minecraft.gameRenderer.itemInHandRenderer,
                    lightTexture,
                    projectionMatrix,
                    true
            );
        }
    }

    @Inject(method = "renderLevel", at = @At("RETURN"), require = 0)
    private void itemglint$markEmbeddiumCompatFrameReady(net.minecraft.client.DeltaTracker deltaTracker,
                                                          boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer,
                                                          LightTexture lightTexture, Matrix4f frustumMatrix,
                                                          Matrix4f projectionMatrix, CallbackInfo ci) {
        PoseStack poseStack = new PoseStack();
        float tickDelta = deltaTracker.getGameTimeDeltaPartialTick(false);
        Minecraft minecraft = Minecraft.getInstance();
        if (HeldItemOutlineCompat.shouldUseEmbeddiumOculusPipeline(minecraft)) {
            HeldItemOutlineRenderer.renderOculusShaderpackCompatPass(
                minecraft,
                poseStack,
                tickDelta,
                camera,
                gameRenderer,
                minecraft.gameRenderer.itemInHandRenderer,
                lightTexture,
                projectionMatrix,
                false
            );
        }
    }
}
