package org.bytechen.rottenruins.client.entity.render.impl;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.bytechen.rottenruins.client.rend.SplendidingShaders;
import org.bytechen.rottenruins.client.rend.glint.HeldItemOutlineCompat;
import org.joml.Matrix4f;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.ICurioRenderer;

/**
 * 坍缩彩章的佩戴外观：直接运行 Beta3 坍缩使徒的彩虹光环着色器。
 * 彩虹边框、彩色星云与细环全部由片元程序实时生成，不叠贴图或额外星区。
 *
 * <p>Boss 当前使用的是后来改成的黑白灰度着色器；彩章用独立的
 * {@code collapsar_badge_halo} 副本保住旧版外观，双方互不覆盖。</p>
 */
public final class CollapsarBadgeRenderer implements ICurioRenderer {
    // 着色器的六边形实体只占 1×1 面的约 75% 宽、66% 高（离屏量得 48/64、42/64），
    // 再乘玩家模型根节点的 0.9375；4.4 倍后实际可见尺寸约为 3.09×2.71 格，
    // 宽度约为 1.8 格高玩家的 1.7 倍，高度也达到 1.5 倍。
    // 模型空间的 +Y 朝下，0.125 是肩线。
    private static final float HALO_SCALE = 4.40F;
    private static final float SHOULDER_LINE_Y = 0.125F;
    // 1.20 × 0.9375 = 1.125 格是光环平面相对躯干枢轴的距离；减去背部半厚
    // 0.125 × 0.9375，距背部表面约 1.01 格，从侧面能清楚看到一整格的空隙。
    private static final float BACK_OFFSET_Z = 1.20F;
    /** Beta3 的基础自转 0.22 rad/s → 0.63025°/tick。 */
    private static final float SPIN_DEGREES_PER_TICK = 0.63025F;

    // Beta3 满血 Boss 的 uAlpha 较低（0.624），那是贴在巨大躯体后的背景光环；
    // 戴在玩家身上时略提亮，保证在深色胸甲上也能读出彩虹边框与星云。
    private static final float HALO_ALPHA = 0.92F;
    private static final float HALO_CONTENT = 1.10F;
    private static final float HALO_BORDER = 0.085F;

    @Override
    public <T extends LivingEntity, M extends EntityModel<T>> void render(
            ItemStack stack, SlotContext slot, PoseStack pose, RenderLayerParent<T, M> parent,
            MultiBufferSource buffers, int light, float limbSwing, float limbSwingAmount,
            float partialTick, float ageInTicks, float headYaw, float headPitch) {
        if (!(parent.getModel() instanceof HumanoidModel<?> model)) return;
        if (HeldItemOutlineCompat.isOculusShadowPass()) return;

        ShaderInstance shader = SplendidingShaders.collapsarBadgeHaloShader;
        Minecraft minecraft = Minecraft.getInstance();
        if (shader == null || minecraft.level == null) return;

        pose.pushPose();
        try {
            model.body.translateAndRotate(pose);
            pose.translate(0.0, SHOULDER_LINE_Y, BACK_OFFSET_Z);
            pose.mulPose(Axis.ZP.rotationDegrees(ageInTicks * SPIN_DEGREES_PER_TICK));
            pose.scale(HALO_SCALE, HALO_SCALE, 0.32F);

            // 直接把 GL 绘制插进实体回调前，先排空其它 RenderType 的顶点批次。
            if (buffers instanceof MultiBufferSource.BufferSource source) source.endBatch();
            drawRainbowHalo(shader, pose.last().pose(), ageInTicks / 20.0F);
        } finally {
            pose.popPose();
        }
    }

    /**
     * Beta3 原版的加法发光路径。外轮廓、彩虹边框、内部星云与细环都由
     * {@code collapsar_badge_halo} 实时计算，不再经过烘焙贴图损失亮度或形状。
     */
    private static void drawRainbowHalo(ShaderInstance shader, Matrix4f pose, float seconds) {
        setUniform(shader, "uTime", seconds);
        setUniform(shader, "uRot", 0.0F);
        setUniform(shader, "uAlpha", HALO_ALPHA);
        setUniform(shader, "uSize", 1.0F);
        setUniform(shader, "uBorder", HALO_BORDER);
        setUniform(shader, "uContent", HALO_CONTENT);
        setUniform(shader, "uAgitation", 0.0F);

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.setShader(() -> shader);

        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        // 模型根节点的 Y 轴翻转：局部 -Y 才是世界朝上的方向。
        vertex(buffer, pose, -0.5F, 0.5F, 0.0F, 0.0F, 0.0F);
        vertex(buffer, pose, -0.5F, -0.5F, 0.0F, 0.0F, 1.0F);
        vertex(buffer, pose, 0.5F, -0.5F, 0.0F, 1.0F, 1.0F);
        vertex(buffer, pose, 0.5F, 0.5F, 0.0F, 1.0F, 0.0F);
        BufferUploader.drawWithShader(buffer.end());

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
        RenderSystem.defaultBlendFunc();
    }

    private static void vertex(BufferBuilder buffer, Matrix4f pose,
                               float x, float y, float z, float u, float v) {
        buffer.vertex(pose, x, y, z).uv(u, v).endVertex();
    }

    private static void setUniform(ShaderInstance shader, String name, float value) {
        if (shader.getUniform(name) != null) shader.safeGetUniform(name).set(value);
    }
}
