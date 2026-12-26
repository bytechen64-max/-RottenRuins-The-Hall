package org.bytechen.rottenruins.mixin;

import org.bytechen.rottenruins.client.cosmic.compat.CosmicItemLateRenderQueue;
import org.bytechen.rottenruins.client.cosmic.compat.CosmicItemShaderCompat;
import org.bytechen.rottenruins.client.mask.compat.MaskLayerLateRenderQueue;
import org.bytechen.rottenruins.client.entity.render.impl.ApostleSlashWarpQueue;
import org.bytechen.rottenruins.client.entity.render.impl.BlackHoleLateRenderQueue;
import org.bytechen.rottenruins.client.entity.render.impl.CollapsarHaloLateRenderQueue;
import org.bytechen.rottenruins.client.entity.render.impl.CrimsonVowLateRenderQueue;
import org.bytechen.rottenruins.client.entity.render.impl.ShockwaveLateRenderQueue;
import org.bytechen.rottenruins.client.entity.render.impl.VerdictBeamLateRenderQueue;
import org.bytechen.rottenruins.client.entity.render.impl.VerdictFieldLateRenderQueue;
import org.bytechen.rottenruins.client.story.StoryTextClient;
import org.bytechen.rottenruins.client.rend.CrimsonRiftEffect;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Injects cosmic deferred replay at two points in {@code GameRenderer.renderLevel()},
 * matching {@code mystery_buding.live.mixin.CosmicAfterLevelMixin} exactly.
 *
 * <h3>Two-phase replay</h3>
 * <ol>
 *   <li><b>Before hand render</b> ({@code renderHand} field read):
 *       Replay world-space cosmic entries.  Main scene depth is written,
 *       first-person hand hasn't rendered yet.</li>
 *   <li><b>TAIL of {@code renderLevel}</b>:
 *       Replay all remaining entries including first-person hands.</li>
 * </ol>
 */
@Mixin(value = GameRenderer.class, priority = 500)
public abstract class CosmicAfterLevelMixin {

    /**
     * Phase 1: replay world-space cosmic entries before the first-person
     * hand renders (IDENTICAL to Live's CosmicAfterLevelMixin).
     */
    @Inject(method = "renderLevel",
            at = @At(value = "FIELD",
                    target = "Lnet/minecraft/client/renderer/GameRenderer;renderHand:Z",
                    ordinal = 0))
    private void live$renderCosmicBeforeHand(float partialTick, long finishTimeNano,
                                              PoseStack poseStack, CallbackInfo ci) {
        if (!CosmicItemShaderCompat.isOculusShaderPackActive())
            org.bytechen.rottenruins.client.combat.slash.trail.anchors.TrackedSlashTrails.renderDeferred();
        if (CosmicItemShaderCompat.isOculusShaderPackActive()) {
            CosmicItemLateRenderQueue.renderNonFirstPerson();
            // mask 效果层与星空层共用这个相位：世界空间的层在手臂之前回放。
            MaskLayerLateRenderQueue.renderNonFirstPerson();
        }
        // Scene depth is still intact here. Vanilla clears it before rendering the hand.
        CrimsonRiftEffect.drawBeforeHand();
    }

    /**
     * Phase 2: replay all remaining cosmic entries (including first-person
     * hands) and deferred shockwaves after the entire renderLevel method
     * completes.  At this point the shader pack has composed the final
     * scene to the main framebuffer, so scene-copy textures capture the
     * correct image.
     */
    @Inject(method = "renderLevel", at = @At("TAIL"))
    private void live$renderCosmicAfterHand(float partialTick, long finishTimeNano,
                                             PoseStack poseStack, CallbackInfo ci) {
        if (CosmicItemShaderCompat.isOculusShaderPackActive()) {
            CosmicItemLateRenderQueue.renderAll();
            MaskLayerLateRenderQueue.renderAll();
        }
        ShockwaveLateRenderQueue.renderAll();
        BlackHoleLateRenderQueue.renderAll();
        ApostleSlashWarpQueue.renderAll();
        if (CosmicItemShaderCompat.isOculusShaderPackActive())
            org.bytechen.rottenruins.client.combat.slash.trail.anchors.TrackedSlashTrails.renderDeferred();
        CollapsarHaloLateRenderQueue.renderAll();
        // 天穹裁决的两个自定义着色器特效（光柱 / 地面光纹）。
        // 它们没有场景拷贝需求，但仍然必须延后到 MAIN_TARGET ——
        // 否则在光影包下会被写进 GBuffer 而被 pack 当材质重新光照。
        VerdictBeamLateRenderQueue.renderAll();
        VerdictFieldLateRenderQueue.renderAll();
        // 绯红誓约「起誓」：蓄力法阵 / 巨型法阵 / 扭曲柱 / 终末光柱。
        CrimsonVowLateRenderQueue.renderAll();
        StoryTextClient.renderDeferred();
        CrimsonRiftEffect.drawFlash();
    }
}
