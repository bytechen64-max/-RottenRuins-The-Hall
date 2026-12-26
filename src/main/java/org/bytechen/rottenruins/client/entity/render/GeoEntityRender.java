package org.bytechen.rottenruins.client.entity.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.bytechen.rottenruins.api.render.IAutoRenderableEntity;
import org.bytechen.rottenruins.api.render.IRenderScale;
import org.bytechen.rottenruins.client.entity.model.GeoEntityModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class GeoEntityRender<T extends Entity & IAutoRenderableEntity> extends GeoEntityRenderer<T> {
    public GeoEntityRender(EntityRendererProvider.Context renderManager) {
        super(renderManager, new GeoEntityModel<>());
    }

    @Override
    public void render(T animatable, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();
        try {
            if (animatable instanceof IRenderScale scaleable) {
                Vec3 scale = scaleable.renderScale(partialTick);
                poseStack.scale((float) scale.x, (float) scale.y, (float) scale.z);
            }
            super.render(animatable, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        } finally {
            poseStack.popPose();
        }
    }
}
