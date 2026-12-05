package org.bytechen.rottenruins.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.bytechen.rottenruins.client.rend.slash.ItemSlashAnimation;
import org.bytechen.rottenruins.client.rend.slash.ThirdPersonSlashAnimation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
public abstract class ItemSlashThirdPersonMixin {
    @Shadow @Final private ItemInHandRenderer itemInHandRenderer;

    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void rottenruins$renderSlashWeapon(LivingEntity entity, ItemStack stack, ItemDisplayContext context,
                                              HumanoidArm arm, PoseStack poses, MultiBufferSource buffers,
                                              int light, CallbackInfo ci) {
        ArmedModel model = ((ItemInHandLayer<?, ?>) (Object) this).getParentModel();
        var weapon = ThirdPersonSlashAnimation.weaponFor(model, entity, stack, context, arm, poses.last().pose());
        if (weapon == null) return;

        poses.pushPose();
        try {
            ItemSlashAnimation.apply(poses, entity, stack, context, weapon);
            itemInHandRenderer.renderItem(entity, stack, context, arm == HumanoidArm.LEFT, poses, buffers, light);
        } finally {
            poses.popPose();
        }
        ci.cancel();
    }
}
