package org.bytechen.rottenruins.client.entity.render.impl;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.bytechen.rottenruins.client.rend.SplendidingShaders;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.skills.StormWhirlpoolEntity;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.opengl.GL11;

/**
 * <b>风暴潮</b>的涡流 —— 完全由着色器程序化绘制，没有模型也没有贴图。
 *
 * <h3>几何约定</h3>
 * <p>顶点喂的是<b>相机相对世界坐标</b>（相机平移由 {@link StormWhirlpoolRenderHandler}
 * 施加，和裁决领域/冲击波同一套约定），所以这里发的就是实体的世界坐标。</p>
 *
 * <p>一个 buffer 里混着两种几何，靠顶点色蓝通道当模式位：</p>
 * <ul>
 *   <li><b>地面圆盘</b>：{@code color = (径向 0..1, 角度 0..1, 0, 1)}，画出同心水环 + 三条螺旋臂；</li>
 *   <li><b>竖直薄壁</b>：{@code color = (环向 0..1, 高度 0..1, 1, 1)}，画出底部浓、顶部散的水柱。</li>
 * </ul>
 *
 * <h3>为什么不放进 EntityRenderer.render</h3>
 * <p>贴地发光面必须在<b>地形和实体之后</b>画，否则前方方块挡不住它（会“穿透”地形）。
 * 所以真正的绘制在 {@link StormWhirlpoolRenderHandler} 的 {@code AFTER_TRIPWIRE_BLOCKS} 阶段，
 * 这里的 {@link #render} 留空，只负责占住实体渲染器的注册位。</p>
 */
@OnlyIn(Dist.CLIENT)
public class StormWhirlpoolRenderer extends EntityRenderer<StormWhirlpoolEntity> {

    /** 圆盘细分：径向环数 / 环向段数。72 段足够让外沿圆滑。 */
    private static final int RINGS = 10;
    private static final int SEGMENTS = 72;

    /** 网格半径相对逻辑半径的余量（外沿亮环画在 0.90 处，留一圈淡出空间）。 */
    private static final double MESH_SCALE = 1.06D;

    /** 圆盘离地高度，避免与方块面共面闪烁。 */
    private static final double GROUND_LIFT = 0.03D;

    /** 水壁半径相对网格半径的收缩（让水壁略在亮环内侧）。 */
    private static final double WALL_RADIUS_SCALE = 0.94D;

    /** 水壁底部/顶部的半径系数：越靠上越向外张开（喇叭形）。 */
    private static final double WALL_FLARE_BOTTOM = 0.78D;
    private static final double WALL_FLARE_TOP = 1.42D;

    /** 水壁在归一化高度 {@code h}（0 = 地面，1 = 顶部）处的半径系数。 */
    private static double wallFlare(double h) {
        double clamped = Math.max(0.0D, Math.min(1.0D, h));
        // 二次曲线：底部收得快、顶部张开更明显。
        return WALL_FLARE_BOTTOM + (WALL_FLARE_TOP - WALL_FLARE_BOTTOM) * clamped * clamped;
    }

    public StormWhirlpoolRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(@NotNull StormWhirlpoolEntity entity, float entityYaw, float partialTick,
                       @NotNull PoseStack poseStack, @NotNull net.minecraft.client.renderer.MultiBufferSource buffers,
                       int packedLight) {
        // 空实现：真正的绘制在 StormWhirlpoolRenderHandler 里（见类注释）。
    }

    @NotNull
    @Override
    public ResourceLocation getTextureLocation(@NotNull StormWhirlpoolEntity entity) {
        // 没有贴图；着色器不采样任何 sampler，这里只是接口要求。
        return EMPTY_TEXTURE;
    }

    /** 涡流整体旋转倍率：着色器里的螺旋 / 条纹都吃同一个 uTime，乘上去就一起变快。 */
    private static final float SPIN_SPEED = 3.0F;

    private static final ResourceLocation EMPTY_TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    /** 展开动画时长（tick）：4 tick = 0.2 秒，一瞬间撑开。 */
    private static final float OPEN_TICKS = 4.0F;

    /**
     * 画一个涡流。调用方必须已经完成「相机平移」和「着色器/GL 状态准备」之外的一切，
     * 本方法内部自己设 uniform 与 GL 状态。
     */
    public static void renderOne(StormWhirlpoolEntity entity, float partialTick, PoseStack poseStack) {
        var shader = SplendidingShaders.stormWhirlpoolShader;
        if (shader == null) return;

        // 寿命进度：客户端 tickCount 也会涨，所以淡入淡出两端都稳。
        float age = entity.tickCount + partialTick;
        float progress = Mth.clamp(age / (float) StormWhirlpoolEntity.LIFETIME, 0.0F, 1.0F);

        // 展开：前 4 tick 从 30% 半径"啪"地撑满，带一点过冲，看起来像一次爆开
        float open = Mth.clamp(age / OPEN_TICKS, 0.0F, 1.0F);
        float ease = 1.0F - (1.0F - open) * (1.0F - open) * (1.0F - open);
        float overshoot = (float) (1.0D + 0.18D * Math.sin(ease * Math.PI)) ;
        float expand = (0.30F + 0.70F * ease) * (open >= 1.0F ? 1.0F : overshoot);

        double cx = entity.getX();
        double cy = entity.getY() + GROUND_LIFT;
        double cz = entity.getZ();
        double meshRadius = StormWhirlpoolEntity.RADIUS * MESH_SCALE * expand;
        double wallRadius = meshRadius * WALL_RADIUS_SCALE;
        double wallTop = cy + StormWhirlpoolEntity.WALL_HEIGHT * expand;

        Matrix4f mat = poseStack.last().pose();
        Tesselator tessellator = Tesselator.getInstance();
        BufferBuilder buffer = tessellator.getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_NORMAL);

        // ── ① 地面圆盘 ──
        for (int ring = 0; ring < RINGS; ring++) {
            float r0 = ring / (float) RINGS;
            float r1 = (ring + 1) / (float) RINGS;
            for (int seg = 0; seg < SEGMENTS; seg++) {
                float a0 = seg / (float) SEGMENTS;
                float a1 = (seg + 1) / (float) SEGMENTS;
                float t0 = a0 * Mth.TWO_PI;
                float t1 = a1 * Mth.TWO_PI;

                discVertex(buffer, mat, cx, cy, cz, meshRadius, r0, t0, a0);
                discVertex(buffer, mat, cx, cy, cz, meshRadius, r1, t0, a0);
                discVertex(buffer, mat, cx, cy, cz, meshRadius, r1, t1, a1);
                discVertex(buffer, mat, cx, cy, cz, meshRadius, r0, t1, a1);
            }
        }

        // ── ② 竖直薄壁（两圈高度就够：底部浓、顶部散） ──
        // 侧壁做成"越靠上半径越大"的喇叭形：底部收在涡盘内缘，顶部向外张开。
        final int wallRings = 2;
        for (int ring = 0; ring < wallRings; ring++) {
            float h0 = ring / (float) wallRings;
            float h1 = (ring + 1) / (float) wallRings;
            double y0 = cy + (wallTop - cy) * h0;
            double y1 = cy + (wallTop - cy) * h1;
            double r0 = wallRadius * wallFlare(h0);
            double r1 = wallRadius * wallFlare(h1);
            for (int seg = 0; seg < SEGMENTS; seg++) {
                float a0 = seg / (float) SEGMENTS;
                float a1 = (seg + 1) / (float) SEGMENTS;
                float t0 = a0 * Mth.TWO_PI;
                float t1 = a1 * Mth.TWO_PI;

                wallVertex(buffer, mat, cx, y0, cz, r0, t0, a0, h0);
                wallVertex(buffer, mat, cx, y1, cz, r1, t0, a0, h1);
                wallVertex(buffer, mat, cx, y1, cz, r1, t1, a1, h1);
                wallVertex(buffer, mat, cx, y0, cz, r0, t1, a1, h0);
            }
        }

        // ── uniform ──
        // 时间走秒：20 tick = 1 秒。SPIN_SPEED 把速度再整体乘上去（用户要求"旋转速度加 3 倍"），
        // 圆盘螺旋与壁面条纹共用同一个 uTime，所以一起变快。
        setFloat(shader, "uTime", age / 20.0F * SPIN_SPEED);
        setFloat(shader, "uIntensity", 1.0F);
        setFloat(shader, "uProgress", progress);
        setVec3(shader, "uDeepColor", 0.043F, 0.149F, 0.243F);
        setVec3(shader, "uMidColor", 0.165F, 0.565F, 0.659F);
        setVec3(shader, "uFoamColor", 0.886F, 0.980F, 1.0F);

        // ── GL 状态：叠加混合 + 只测深度不写深度 ──
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.setShader(() -> shader);

        BufferUploader.drawWithShader(buffer.end());

        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private static void discVertex(BufferBuilder buffer, Matrix4f mat,
                                   double cx, double cy, double cz,
                                   double radius, float rNorm, float theta, float aNorm) {
        float x = (float) (cx + Mth.cos(theta) * radius * rNorm);
        float z = (float) (cz + Mth.sin(theta) * radius * rNorm);
        buffer.vertex(mat, x, (float) cy, z)
                .color(rNorm, aNorm, 0.0F, 1.0F)
                .normal(0.0F, 1.0F, 0.0F)
                .endVertex();
    }

    private static void wallVertex(BufferBuilder buffer, Matrix4f mat,
                                   double cx, double y, double cz,
                                   double radius, float theta, float aNorm, float hNorm) {
        float x = (float) (cx + Mth.cos(theta) * radius);
        float z = (float) (cz + Mth.sin(theta) * radius);
        buffer.vertex(mat, x, (float) y, z)
                .color(aNorm, hNorm, 1.0F, 1.0F)
                .normal(0.0F, 0.0F, 1.0F)
                .endVertex();
    }

    private static void setFloat(net.minecraft.client.renderer.ShaderInstance shader, String name, float value) {
        var uniform = shader.getUniform(name);
        if (uniform != null) uniform.set(value);
    }

    private static void setVec3(net.minecraft.client.renderer.ShaderInstance shader, String name,
                                float x, float y, float z) {
        var uniform = shader.getUniform(name);
        if (uniform != null) uniform.set(x, y, z);
    }
}
