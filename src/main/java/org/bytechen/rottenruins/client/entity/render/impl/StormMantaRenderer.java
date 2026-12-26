package org.bytechen.rottenruins.client.entity.render.impl;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.bytechen.rottenruins.client.entity.render.GeoEntityRender;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.skills.StormMantaEntity;
import software.bernie.geckolib.core.object.Color;

/**
 * 放逐舱的渲染器：把模型缩小、翻正朝向，再补一圈发光描边。
 *
 * <ul>
 *   <li>模型是以 {@code -Z} 为正面导出的；GeckoLib 对非生物实体固定只转 180°、不跟随 {@code getYRot()}，
 *       所以这里自己补 {@code -yaw}，让舱头始终指向前进方向。</li>
 *   <li>模型原始宽度约 3 格，整体缩到 {@value #MODEL_SCALE} 倍（相对最初版本的 2/3）。</li>
 *   <li>描边：同一帧里再画一遍放大 {@value #OUTLINE_EXPAND} 倍的模型，换成
 *       {@link RenderType#eyes} 的加色混合 + 淡青光，读起来是一圈青色描边。</li>
 * </ul>
 */
public class StormMantaRenderer extends GeoEntityRender<StormMantaEntity> {

    /** 整体缩放：原模型约 2.95 格宽，缩到 0.62 后约 1.83 格。 */
    private static final float MODEL_SCALE = 0.4134F;
    /** 描边壳的放大倍数。 */
    private static final float OUTLINE_EXPAND = 1.05F;
    /** 描边颜色：淡青（放逐舱的"能量边"）。 */
    private static final Color OUTLINE_COLOR = Color.ofRGBA(0.42F, 0.86F, 1.0F, 0.55F);

    private boolean outlinePass;

    public StormMantaRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(StormMantaEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();
        // GeckoLib 对非 LivingEntity 的实体固定只转 180°（GeoEntityRenderer#applyRotations 里
        // rotationYaw 传的是 lerpBodyRot，非生物恒为 0），不会跟随 getYRot()。
        // 所以这里自己补 -yaw：总旋转 = 180 - yaw，正好把模型的 -Z 正面转到 look(yaw) 方向。
        poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-entityYaw));
        poseStack.scale(MODEL_SCALE, MODEL_SCALE, MODEL_SCALE);

        // 第一遍：放大一点的青色描边壳。
        outlinePass = true;
        poseStack.pushPose();
        poseStack.scale(OUTLINE_EXPAND, OUTLINE_EXPAND, OUTLINE_EXPAND);
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        poseStack.popPose();

        // 第二遍：本体。
        outlinePass = false;
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);

        poseStack.popPose();
    }

    @Override
    public RenderType getRenderType(StormMantaEntity animatable, ResourceLocation texture,
                                    MultiBufferSource bufferSource, float partialTick) {
        // eyes = 加色混合、不写深度、双面，正好当描边壳用。
        return outlinePass ? RenderType.eyes(texture)
                : super.getRenderType(animatable, texture, bufferSource, partialTick);
    }

    @Override
    public Color getRenderColor(StormMantaEntity animatable, float partialTick, int packedLight) {
        return outlinePass ? OUTLINE_COLOR : super.getRenderColor(animatable, partialTick, packedLight);
    }
}
