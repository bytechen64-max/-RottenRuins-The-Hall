package org.bytechen.rottenruins.mixin;

import org.bytechen.rottenruins.client.cosmic.compat.CosmicItemLateRenderQueue;
import org.bytechen.rottenruins.client.cosmic.compat.CosmicItemShaderCompat;
import org.bytechen.rottenruins.client.mask.compat.MaskLayerLateRenderQueue;
import org.bytechen.rottenruins.client.entity.render.impl.ApostleSlashWarpQueue;
import org.bytechen.rottenruins.client.entity.render.impl.BlackHoleLateRenderQueue;
import org.bytechen.rottenruins.client.entity.render.impl.CollapsarHaloLateRenderQueue;
import org.bytechen.rottenruins.client.entity.render.impl.CrimsonVowLateRenderQueue;
import org.bytechen.rottenruins.client.entity.render.impl.ShockwaveLateRenderQueue;
import org.bytechen.rottenruins.client.entity.render.impl.MeteorEventRenderHandler;
import org.bytechen.rottenruins.client.entity.render.impl.StormWhirlpoolRenderHandler;
import org.bytechen.rottenruins.client.entity.render.impl.VerdictBeamLateRenderQueue;
import org.bytechen.rottenruins.client.entity.render.impl.VerdictFieldLateRenderQueue;
import org.bytechen.rottenruins.client.story.StoryTextClient;
import org.bytechen.rottenruins.client.combat.slash.trail.anchors.TrackedSlashTrails;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.Minecraft;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replays world effects after the scene is composed, and hand effects after the hand pass. */
@Mixin(value = GameRenderer.class, priority = 500)
public abstract class CosmicAfterLevelMixin {
    @WrapWithCondition(method = "renderLevel",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;clear(IZ)V"))
    private boolean rottenRuins$clearDepthForFirstPersonHand(int mask, boolean onMac) {
        return Minecraft.getInstance().options.getCameraType().isFirstPerson();
    }

    @Inject(method = "renderLevel",
            at = @At(value = "FIELD",
                    target = "Lnet/minecraft/client/renderer/GameRenderer;renderHand:Z"))
    private void live$renderCosmicBeforeHand(DeltaTracker deltaTracker, CallbackInfo ci) {
        if (CosmicItemShaderCompat.isOculusShaderPackActive()) {
            CosmicItemLateRenderQueue.renderNonFirstPerson();
            MaskLayerLateRenderQueue.renderNonFirstPerson();
        }
        ShockwaveLateRenderQueue.renderAll();
        BlackHoleLateRenderQueue.renderAll();
        ApostleSlashWarpQueue.renderAll();
        CollapsarHaloLateRenderQueue.renderAll();
        VerdictBeamLateRenderQueue.renderAll();
        VerdictFieldLateRenderQueue.renderAll();
        CrimsonVowLateRenderQueue.renderAll();
        MeteorEventRenderHandler.renderDeferred();
        StormWhirlpoolRenderHandler.renderDeferred();
    }

    @Inject(method = "renderLevel", at = @At("TAIL"))
    private void live$renderCosmicAfterHand(DeltaTracker deltaTracker, CallbackInfo ci) {
        if (CosmicItemShaderCompat.isOculusShaderPackActive()) {
            CosmicItemLateRenderQueue.renderAll();
            MaskLayerLateRenderQueue.renderAll();
        }
        TrackedSlashTrails.renderDeferred(true, deltaTracker.getGameTimeDeltaPartialTick(false));
        StoryTextClient.renderDeferred();
    }
}
