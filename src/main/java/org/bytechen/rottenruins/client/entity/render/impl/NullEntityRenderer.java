package org.bytechen.rottenruins.client.entity.render.impl;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import org.bytechen.rottenruins.client.entity.render.GeoBaseRender;
import org.bytechen.rottenruins.client.rend.NullScreenCover;
import org.bytechen.rottenruins.overworld.registry.entities.population.misc.NullEntity;
import org.jetbrains.annotations.NotNull;
import software.bernie.geckolib.cache.object.GeoCube;

/**
 * <b>null</b> 的渲染器 —— 它做两件事：照常画模型，同时把<b>实际画出来的模型顶点</b>
 * 交给 {@link NullScreenCover} 计算屏幕遮罩。
 *
 * <h3>为什么遮罩要看模型顶点</h3>
 * <p>碰撞箱是直立的；实体倒地/播放骨骼动画时模型会倒下去、伸出去，
 * 用碰撞箱投影的矩形盖不住。这里在每个 GeckoLib cube 画完之后，用当时的
 * {@code PoseStack}（包含 yaw、倒地旋转、骨骼动画、cube 自己的 pivot/rotation）
 * 把顶点变换到视空间，交给屏效累计屏幕包围盒。模型怎么动，遮罩就怎么跟。</p>
 */
public class NullEntityRenderer extends GeoBaseRender<NullEntity> {

    public NullEntityRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager);
        // 影子由 EntityRenderDispatcher 按渲染器的 shadowRadius 画，不在 render() 里；
        // 置 0 之后它连"在地上投一块暗影"都不会有。
        this.shadowRadius = 0.0F;
        this.shadowStrength = 0.0F;
    }

    @Override
    public void render(@NotNull NullEntity entity, float entityYaw, float partialTick,
                       @NotNull PoseStack poseStack, @NotNull MultiBufferSource bufferSource, int packedLight) {
        // 开始采集这个实体这一帧真正渲染出来的顶点（视锥/阴影 pass 等检查在 beginCapture 里）。
        NullScreenCover.beginCapture(entity);
        try {
            super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        } finally {
            // 把采集到的屏幕包围盒登记到 AFTER_LEVEL 的绘制队列。
            NullScreenCover.endCapture(entity);
        }
    }

    /**
     * GeckoLib 每画一个 cube 调一次。这里在模型画完之后把该 cube 的顶点位置投影到屏幕，
     * 累计出这一帧模型的屏幕包围盒 —— 倒地后的模型也会被完整覆盖。
     */
    @Override
    public void renderCube(@NotNull PoseStack poseStack, @NotNull GeoCube cube, @NotNull VertexConsumer buffer,
                           int packedLight, int packedOverlay,
                           float red, float green, float blue, float alpha) {
        super.renderCube(poseStack, cube, buffer, packedLight, packedOverlay, red, green, blue, alpha);
        NullScreenCover.accumulateCube(poseStack.last().pose(), cube);
    }

    /**
     * 黑块下面不该再飘一行名牌。
     *
     * <p>父类（GeckoLib 的 {@code GeoEntityRenderer}）把这个方法放宽成了 public，
     * 所以这里也必须 public —— 写成 protected 会因"降低访问权限"编译失败。</p>
     */
    @Override
    public boolean shouldShowName(@NotNull NullEntity entity) {
        return false;
    }
}
