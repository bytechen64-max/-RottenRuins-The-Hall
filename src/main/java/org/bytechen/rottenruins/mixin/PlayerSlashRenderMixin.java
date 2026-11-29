package org.bytechen.rottenruins.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.bytechen.rottenruins.client.rend.slash.ThirdPersonSlashAnimation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public abstract class PlayerSlashRenderMixin {
    @Shadow protected EntityModel<?> model;

    @Inject(method = "render", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V"))
    private void rottenruins$poseSlashArm(LivingEntity entity, float yaw, float partialTick, PoseStack poses,
                                        MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (entity instanceof AbstractClientPlayer player && model instanceof PlayerModel<?> playerModel) {
            ThirdPersonSlashAnimation.poseArm(playerModel, player, poses.last().pose());
        }
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void rottenruins$finishSlashArm(LivingEntity entity, float yaw, float partialTick, PoseStack poses,
                                          MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (model instanceof PlayerModel<?> playerModel) {
            ThirdPersonSlashAnimation.finish(playerModel);
        }
    }
}
