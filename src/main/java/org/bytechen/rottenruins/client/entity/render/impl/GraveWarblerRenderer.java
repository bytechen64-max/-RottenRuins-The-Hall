package org.bytechen.rottenruins.client.entity.render.impl;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import org.bytechen.rottenruins.client.entity.render.GeoBaseRender;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.ecological.GraveWarblerEntity;
import org.jetbrains.annotations.NotNull;

/**
 * 骸莺渲染器。
 *
 * <p>模型（玩家自己在 Blockbench 里做的）只带一段 {@code idle} 动画，没有翻滚动画。
 * 与其逼模型方补一段 {@code roll}，不如在这里把"空中翻滚"做成渲染层的整体旋转：
 * 实体本身只负责位移与无敌判定，旋转完全由 {@link GraveWarblerEntity#rollProgress(float)}
 * 驱动 —— 这样翻滚的时长/缓动都跟逻辑同源，也不会和动画系统抢骨骼。</p>
 */
public class GraveWarblerRenderer extends GeoBaseRender<GraveWarblerEntity> {

    /** 翻滚时绕身体中心旋转，而不是绕脚底。 */
    private static final float ROLL_PIVOT_HEIGHT = 0.55F;

    public GraveWarblerRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager);
    }

    @Override
    public void render(@NotNull GraveWarblerEntity entity, float entityYaw, float partialTick,
                       @NotNull PoseStack poseStack, @NotNull MultiBufferSource bufferSource, int packedLight) {
        float progress = entity.rollProgress(partialTick);
        if (progress <= 0.0F) {
            super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
            return;
        }
        poseStack.pushPose();
        try {
            poseStack.translate(0.0F, ROLL_PIVOT_HEIGHT, 0.0F);
            poseStack.mulPose(Axis.ZP.rotationDegrees(360.0F * progress));
            poseStack.translate(0.0F, -ROLL_PIVOT_HEIGHT, 0.0F);
            super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        } finally {
            poseStack.popPose();
        }
    }
}
