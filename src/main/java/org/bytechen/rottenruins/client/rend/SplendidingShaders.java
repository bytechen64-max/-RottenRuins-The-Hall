package org.bytechen.rottenruins.client.rend;

import org.bytechen.rottenruins.utils.ModUtils;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.mixin.accessor.AccessorRenderStateShard;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.bytechen.rottenruins.client.rend.glint.OutlineMaskRenderType;
import org.bytechen.rottenruins.client.rend.text.effect.GlyphShaderType;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("removal")
@Mod.EventBusSubscriber(modid = HallMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public class SplendidingShaders {

    // ── shader instances ──
    @Nullable
    public static ShaderInstance glyphFinishShader;
    public static ShaderInstance lightningOutlineShader;
    public static ShaderInstance itemGlintShader;
    public static ShaderInstance shockwaveShader;
    @Nullable public static ShaderInstance blackFlashShader;
    @Nullable public static ShaderInstance crimsonRiftShader;
    @Nullable public static ShaderInstance crimsonRiftFlashShader;

    // ── 物品描边：屏幕空间剪影遮罩 + 环形膨胀（见 ItemOutlinePipeline）──
    // 旧的"放大壳"实现整体移除：纯色 / gradient / warp_fbm 三个独立 outline
    // 着色器、各自的 RenderType、以及光影用的 _sp 变体和延迟回放 RenderType
    // 都不再需要 —— 三条"描边着色器"收敛成一个几何算法 + 一个颜色模式。
    public static ShaderInstance outlineMaskShader;
    public static ShaderInstance outlineRingShader;
    /**
     * 描边光雾的模糊 pass（降采样 + 可分离高斯）。
     *
     * <p>由 {@code ItemOutlinePipeline.buildHaloChain} 调用四次，把剪影遮罩做成 1/2、1/4
     * 两级模糊图，供 {@code outline_ring} 合成时当"雾"用。为 null 时整条模糊链跳过，
     * 硬环照常画（退化成光雾出现之前的行为）。</p>
     */
    @Nullable
    public static ShaderInstance outlineHaloBlurShader;

    /**
     * 物品的<b>体积火焰</b>（fire_2 的最终形态）：世界空间里围绕物品的固定尺寸盒子里
     * ray marching 3D 噪声，带场景深度截断与 Beer 累积。
     */
    @Nullable
    public static ShaderInstance fireVolumeShader;

    /** 火焰的平流 sim pass（1/4 分辨率、RG16F ping-pong）。 */
    @Nullable
    public static ShaderInstance flameSimShader;
    /** 火焰的合成 pass（黑体色带 + Beer 覆盖率 + 全分辨率硬裁）。 */
    @Nullable
    public static ShaderInstance flameCompositeShader;
    /** 电弧的合成 pass（框架效果 "arc"；读它自己的距离代理场 arcEdge）。 */
    @Nullable
    public static ShaderInstance arcCompositeShader;
    /** 裂纹的合成 pass（框架效果 "fracture"）。 */
    @Nullable
    public static ShaderInstance fractureCompositeShader;
    @Nullable
    private static RenderType outlineMaskRenderType;

    // ── GUI overlay shaders ──
    public static ShaderInstance guiHorrorVoronoiShader;
    public static ShaderInstance guiGlowShader;
    /** 难度选择界面的四档「印记」（程序化多边形几何 + 逐 profile 图案）。 */
    public static ShaderInstance difficultySigilShader;
    /** 魔法星图的深空背景（流动星云 + 三层视差星点，纯程序化全屏一次绘制）。 */
    public static ShaderInstance magicStarfieldShader;
    /** 魔法星图槽位之间的连接光带（每段一个四边形，发丝级金线 + 极慢的明暗呼吸）。 */
    public static ShaderInstance magicConstellationShader;
    /** 魔法星图放入法术时沿连接线滚动<b>一次</b>的光点（一次性反馈，不循环）。 */
    public static ShaderInstance magicPulseShader;
    /** 轮盘 HUD：单个花瓣扇区（学校色渐变 / hover / selected / 冷却 / 蓝不足锁定）。 */
    @Nullable
    public static ShaderInstance wheelSliceShader;
    /** 轮盘 HUD：外圈光环（呼吸柔光 / 旋转光束 / 符文环 / hover 锥光）。 */
    @Nullable
    public static ShaderInstance wheelAuraShader;
    /** 轮盘 HUD：中心法力核心（光球 / 法力弧 / 冷却弧 / 蓄力脉冲）。 */
    @Nullable
    public static ShaderInstance wheelCoreShader;
    /**
     * 逐物理像素抗锯齿的 UI 形状（圆/环/扇区/圆角矩形/胶囊/星形）。
     * <p>轮盘与装载界面的所有曲线元素都走它；{@code uScale = GUI scale}。</p>
     */
    @Nullable
    public static ShaderInstance wheelSdfShader;
    /** 坍缩使徒 boss 血条的「血量内容」着色器（纯黑底 + 彩色星尘，mask 红通道定形状）。 */
    public static ShaderInstance collapsarBarShader;
    /** 坍缩使徒的背部六芒星光环（参考 glorb/field 彩虹噪声 + 六芒星 SDF）。 */
    public static ShaderInstance collapsarHaloShader;
    /** 坍缩彩章：Beta3 坍缩使徒的彩虹光环原版，供玩家背部饰品独立使用。 */
    public static ShaderInstance collapsarBadgeHaloShader;
    public static ShaderInstance blackHoleShader;
    /** 天穹裁决的垂直光柱（自主发光体积光束，纯 Local 空间，不需要场景拷贝）。 */
    public static ShaderInstance verdictBeamShader;
    /** 裁决领域的地面光纹（水平圆盘，极坐标六分对称）。 */
    public static ShaderInstance verdictFieldShader;
    /** 绯红誓约背板（程序化几何 + 自发光纹路，挂在玩家背后）。 */
    public static ShaderInstance crimsonBackplateShader;
    /** 风暴潮的涡流（纯程序化：同心水环 + 三条螺旋臂 + 中心涡眼，地面圆盘与竖直薄壁共用）。 */
    public static ShaderInstance stormWhirlpoolShader;

    // ── 绯红誓约 · 起誓（蹲下右键蓄力 → 巨型法阵）的三个世界空间特效 ──
    //
    //  它们在着色器层是**三件独立的事**，所以是三个 ShaderInstance 而不是一个
    //  带四个分支的大着色器：地面图案 / 体积步进 / 屏幕空间折射，各自的
    //  顶点契约（圆盘 vs 包围盒 vs 圆柱）和 GL 状态都不一样。
    /** 法阵地面图案（蓄力法阵 / 巨型法阵 / 终末螺旋光柱，靠 uMode 分支）。 */
    public static ShaderInstance crimsonSigilShader;
    /** 法阵中心那个立方体体积（世界空间光线步进，DF2 距离场）。 */
    public static ShaderInstance crimsonCubeShader;
    /** 法阵上方的方块扭曲（场景拷贝 + 屏幕空间折射，强度随高度衰减）。 */
    public static ShaderInstance crimsonWarpShader;
    /**
     * 终末的 Strand + Muzzle <b>全屏叠层</b>（屏幕空间，按 gl_FragCoord 作画）。
     *
     * <p>⚠️ 它现在<b>没有绘制方</b>，注册与着色器文件都按需求刻意保留。
     * 实机反馈"激光看起来在屏幕上、而且在从左往右扫"，终末因此改成了世界空间的
     * 螺旋光柱（{@code crimsonSigilShader} 的 uMode=3，见
     * {@code CrimsonVowFieldRenderer.drawBeam}），原来调用它的
     * {@code CrimsonVowFinaleOverlay} 已删除。谁要重新启用，自己写一个绘制方即可
     * （{@code rendertype_crimson_strand.fsh} 里的 {@code Strand}/{@code Muzzle}
     * 仍是可用的参考实现）。</p>
     */
    public static ShaderInstance crimsonStrandShader;

    // ── 陨石事件（/meteorevent）的两支 ──
    /**
     * 天空十字星 / 下降拖尾 / 火球（{@code uMode} 0/1/2）。
     *
     * <p>三样东西共用一套时间轴与配色，所以合成一个着色器 —— 与法阵那边
     * "顶点契约不同就拆开"的判断相反：这里三者都是"加法混合 + 世界空间几何"，
     * 差别只在片元里的形状。</p>
     */
    public static ShaderInstance meteorEventShader;
    /**
     * 全屏 3bit 红黑爆炸屏效。
     *
     * <p>它是一整屏四边形 + 程序化图案，用"临时换成像素正交投影"的方式画在
     * 世界 pass 的最后；{@code ProjMat} 由调用方给，顶点着色器不读 ModelViewMat。</p>
     */
    public static ShaderInstance meteorScreenShader;
    /** 陨石下落时的热浪折射（屏幕空间采样场景拷贝）。 */
    public static ShaderInstance meteorHeatShader;
    /** 坍缩使徒 skill_4 的环境黑白屏效。 */

    /**
     * <b>null 的屏幕黑块</b>（{@code rendertype_null_cover}）。
     *
     * <p>不是世界空间几何，而是一块贴在屏幕上的墨：{@code NullScreenCover} 在
     * {@code AFTER_LEVEL} 把投影临时换成 {@code [0,1]²} 正交，逐矩形画一个四边形，
     * 片元只输出纯黑 + 一层被噪声啃过的边缘。为 null 时那块区域就什么都不画
     * （模型照常可见 —— 也就是说着色器没加载成功时，恐怖效果退化成"一只普通的怪"）。</p>
     */
    @Nullable
    public static ShaderInstance nullCoverShader;

    /**
     * tooltip 底板的热力学流动（GUI：一块被从下方加热的板）。
     *
     * <p>它没有对应的 RenderType —— 和血条那条路一样走
     * {@code BufferUploader.drawWithShader} 立即绘制，GL 状态写在
     * {@code client/tooltip/TooltipShaders} 里。为 null 时 tooltip 退回纯色底板。</p>
     */
    public static ShaderInstance tooltipThermalShader;

    /** tooltip 底板的细胞网络（连线 + 脉动亮点，按法术流派上色）。绘制路径同上，为 null 时退回纯色底板。 */
    public static ShaderInstance tooltipNetworkShader;

    // ── render types (lazy) ──
    private static RenderType lightningOutlineRenderType;
    private static RenderType itemGlintRenderType;
    private static RenderType shockwaveRenderType;
    private static RenderType shockwaveLateRenderType;
    private static RenderType verdictBeamRenderType;
    /** 背板的"底"通道：普通 alpha 混合，画被血月盘体挡住的暗部结构。 */
    private static RenderType crimsonBackplateRenderType;
    /** 背板的"发光"通道：加法混合，只画日蚀边 / 符文 / 冠冕 / 心誓波。 */
    private static RenderType crimsonBackplateGlowRenderType;

    /** 描边颜色模式 key（旧名保留：现在只决定颜色怎么算，不再对应独立着色器）。 */
    public static final String KEY_DEFAULT = "default";
    public static final String KEY_GRADIENT = "gradient";
    public static final String KEY_WARP_FBM = "warp_fbm";
    /** 火焰：噪声湍流 + 1/t 过曝 ramp，移植自 shadertoy MdjfRK（见 outline_mask.fsh 的 fireColor）。 */
    public static final String KEY_FIRE = "fire";
    /**
     * 燃烧描边第二版：<b>世界空间体积火焰</b>（{@code fire_volume} 着色器）。
     *
     * <p>以物品为中心、固定尺寸的盒子里 ray marching 3D 噪声，场景深度截断 + Beer 累积；
     * 有视差、范围固定、能被墙遮挡。与 {@link #KEY_FIRE}（2~3px 的屏幕空间火丝）完全不是一回事。
     * 世界批在"深度完整"的捕获点画，一手在 TAIL 画；GUI 不画。</p>
     */
    public static final String KEY_FIRE_2 = "fire_2";

    /**
     * 剪影遮罩 RenderType。它的输出目标是"调用方当前绑定的 FBO"，
     * 因此只能配合 ItemOutlinePipeline 使用。着色器未加载时返回 null。
     */
    @Nullable
    public static RenderType getOutlineMaskRenderType() { return outlineMaskRenderType; }

    // ── registration ──

    @SubscribeEvent
    public static void onRegisterShaders(RegisterShadersEvent event) {
        crimsonRiftShader = null;
        crimsonRiftFlashShader = null;
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    ModUtils.modLoc("crimson_rift"), DefaultVertexFormat.POSITION_COLOR_TEX),
                    shader -> crimsonRiftShader = shader);
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    ModUtils.modLoc("crimson_rift_flash"), DefaultVertexFormat.POSITION_TEX),
                    shader -> crimsonRiftFlashShader = shader);
        } catch (Exception ex) {
            HallMod.LOGGER.error("Failed to load crimson rift shaders", ex);
        }

        blackFlashShader = null;
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    ModUtils.modLoc("black_flash"), DefaultVertexFormat.POSITION_TEX),
                    shader -> blackFlashShader = shader);
        } catch (Exception ex) {
            HallMod.LOGGER.error("Failed to load black flash screen shader", ex);
        }
        // 仅分节符预设使用。重载失败时不能继续持有已释放的程序。
        glyphFinishShader = null;
        GlyphShaderType.clearCache();
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    ModUtils.modLoc("glyph_finish"), DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP),
                    shader -> glyphFinishShader = shader);
        } catch (Exception ex) {
            HallMod.LOGGER.error("[TextFX] 字形着色器加载失败，回退到顶点渐变", ex);
        }

        // lightning outline
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("lightning_outline"),
                            DefaultVertexFormat.POSITION_COLOR_NORMAL),
                    shader -> lightningOutlineShader = shader);
        } catch (Throwable t) {
            // 一律走 LOGGER：printStackTrace() 只写 stderr，不会进 run/logs/latest.log，
            // 于是"着色器没加载成功"会在日志里彻底消失（光环消失那次就是这么查了半天的）。
            // 异常消息里带着色器名，堆栈里带 GLSL 编译器的原始报错。
            HallMod.LOGGER.error("[Shaders] 着色器加载失败", t);
        }

        // GUI glint
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("rendertype_item_glint"),
                            DefaultVertexFormat.NEW_ENTITY),
                    shader -> itemGlintShader = shader);
        } catch (Throwable t) {
            // 一律走 LOGGER：printStackTrace() 只写 stderr，不会进 run/logs/latest.log，
            // 于是"着色器没加载成功"会在日志里彻底消失（光环消失那次就是这么查了半天的）。
            // 异常消息里带着色器名，堆栈里带 GLSL 编译器的原始报错。
            HallMod.LOGGER.error("[Shaders] 着色器加载失败", t);
        }

        // 描边剪影遮罩 —— 把"物品占了哪些像素 + 该用什么颜色描边"写进离屏贴图
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("outline_mask"),
                            DefaultVertexFormat.NEW_ENTITY),
                    shader -> {
                        outlineMaskShader = shader;
                        outlineMaskRenderType = OutlineMaskRenderType.create(() -> outlineMaskShader);
                    });
        } catch (Throwable t) {
            // 一律走 LOGGER：printStackTrace() 只写 stderr，不会进 run/logs/latest.log，
            // 于是"着色器没加载成功"会在日志里彻底消失（光环消失那次就是这么查了半天的）。
            // 异常消息里带着色器名，堆栈里带 GLSL 编译器的原始报错。
            HallMod.LOGGER.error("[Shaders] 着色器加载失败", t);
        }

        // 描边环形合成 —— 全屏把遮罩膨胀成等宽硬边环
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("outline_ring"),
                            DefaultVertexFormat.POSITION_TEX),
                    shader -> outlineRingShader = shader);
        } catch (Throwable t) {
            // 一律走 LOGGER：printStackTrace() 只写 stderr，不会进 run/logs/latest.log，
            // 于是"着色器没加载成功"会在日志里彻底消失（光环消失那次就是这么查了半天的）。
            // 异常消息里带着色器名，堆栈里带 GLSL 编译器的原始报错。
            HallMod.LOGGER.error("[Shaders] 着色器加载失败", t);
        }

        // 描边光雾的模糊 pass —— 把剪影遮罩降采样模糊成两级"雾"
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("outline_halo_blur"),
                            DefaultVertexFormat.POSITION_TEX),
                    shader -> outlineHaloBlurShader = shader);
        } catch (Throwable t) {
            // 加载失败只是"没有光雾"（ItemOutlinePipeline 会跳过整条模糊链），硬环照常。
            HallMod.LOGGER.error("[Shaders] 加载 outline_halo_blur 失败，描边光雾将不可见", t);
        }

        // 体积火焰（fire_2）：世界空间盒子里的 ray marching
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("fire_volume"),
                            DefaultVertexFormat.POSITION_TEX),
                    shader -> fireVolumeShader = shader);
        } catch (Throwable t) {
            // 加载失败 = 没有体积火焰，描边/光雾照常。
            HallMod.LOGGER.error("[Shaders] 加载 fire_volume 失败，体积火焰将不可见", t);
        }

        // 裂纹合成（框架效果 "fracture"：Voronoi 单元边界，纯几何）
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("fracture_composite"),
                            DefaultVertexFormat.POSITION_TEX),
                    shader -> fractureCompositeShader = shader);
        } catch (Throwable t) {
            HallMod.LOGGER.error("[Shaders] 加载 fracture_composite 失败，裂纹效果将不可见", t);
        }

        // 电弧合成（框架效果 "arc" 的合成 pass；它自己的场由 ArcFxEffect.buildEdge 搭好）
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("arc_composite"),
                            DefaultVertexFormat.POSITION_TEX),
                    shader -> arcCompositeShader = shader);
        } catch (Throwable t) {
            HallMod.LOGGER.error("[Shaders] 加载 arc_composite 失败，电弧效果将不可见", t);
        }

        // 火焰：平流 sim + 合成（两个都要，缺一个就没有火）
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("flame_sim"),
                            DefaultVertexFormat.POSITION_TEX),
                    shader -> flameSimShader = shader);
        } catch (Throwable t) {
            HallMod.LOGGER.error("[Shaders] 加载 flame_sim 失败，火焰效果将不可见", t);
        }
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("flame_composite"),
                            DefaultVertexFormat.POSITION_TEX),
                    shader -> flameCompositeShader = shader);
        } catch (Throwable t) {
            HallMod.LOGGER.error("[Shaders] 加载 flame_composite 失败，火焰效果将不可见", t);
        }

        // shockwave — 空气折射/波前透镜（见 rendertype_shockwave.fsh）
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("rendertype_shockwave"),
                            DefaultVertexFormat.POSITION_COLOR_NORMAL),
                    shader -> shockwaveShader = shader);
        } catch (Throwable t) {
            // 一律走 LOGGER：printStackTrace() 只写 stderr，不会进 run/logs/latest.log，
            // 于是"着色器没加载成功"会在日志里彻底消失（光环消失那次就是这么查了半天的）。
            // 异常消息里带着色器名，堆栈里带 GLSL 编译器的原始报错。
            HallMod.LOGGER.error("[Shaders] 着色器加载失败", t);
        }

        // GUI horror voronoi overlay (fullscreen post-process)
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("rendertype_gui_horror_voronoi"),
                            DefaultVertexFormat.POSITION_TEX),
                    shader -> guiHorrorVoronoiShader = shader);
        } catch (Throwable t) {
            // 一律走 LOGGER：printStackTrace() 只写 stderr，不会进 run/logs/latest.log，
            // 于是"着色器没加载成功"会在日志里彻底消失（光环消失那次就是这么查了半天的）。
            // 异常消息里带着色器名，堆栈里带 GLSL 编译器的原始报错。
            HallMod.LOGGER.error("[Shaders] 着色器加载失败", t);
        }

        // GUI icon glow (texture-based edge dilation for difficulty select)
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("rendertype_gui_glow"),
                            DefaultVertexFormat.POSITION_TEX),
                    shader -> guiGlowShader = shader);
        } catch (Throwable t) {
            // 一律走 LOGGER：printStackTrace() 只写 stderr，不会进 run/logs/latest.log，
            // 于是"着色器没加载成功"会在日志里彻底消失（光环消失那次就是这么查了半天的）。
            // 异常消息里带着色器名，堆栈里带 GLSL 编译器的原始报错。
            HallMod.LOGGER.error("[Shaders] 着色器加载失败", t);
        }

        // 难度选择界面的四档印记（程序化顶点几何 + 逐 profile 角度图案）
        // 用 POSITION_TEX_COLOR：Position 是屏幕坐标，UV0 传 (归一化半径, 角度)，
        // Color.rgb 传环带边缘靠近程度、Color.a 传环权重 —— 详见 DifficultySigilMesh。
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("rendertype_difficulty_sigil"),
                            DefaultVertexFormat.POSITION_TEX_COLOR),
                    shader -> difficultySigilShader = shader);
        } catch (Throwable t) {
            HallMod.LOGGER.error("[Shaders] 加载 rendertype_difficulty_sigil 失败，难度印记将退化为旧的发光效果", t);
        }

        // 魔法星图的深空背景（全屏程序化：流动星云 + 视差星点）
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("magic_starfield"),
                            DefaultVertexFormat.POSITION_TEX),
                    shader -> magicStarfieldShader = shader);
        } catch (Throwable t) {
            // 加载失败只是没有流动星空：MagicScreen 会退回静态星点背景。
            HallMod.LOGGER.error("[Shaders] 加载 magic_starfield 失败，"
                    + "魔法星图将退回静态星空", t);
        }

        // 魔法星图槽位之间的连接光带（每段一个四边形，沿线流动）
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("magic_constellation"),
                            DefaultVertexFormat.POSITION_TEX),
                    shader -> magicConstellationShader = shader);
        } catch (Throwable t) {
            // 加载失败只是没有流动光带：MagicScreen 会退回金色星点连线。
            HallMod.LOGGER.error("[Shaders] 加载 magic_constellation 失败，"
                    + "魔法星图的槽位连线将退回星点虚线", t);
        }

        // 魔法星图「放入法术」时沿连接线滚一次的光点（一次性反馈）
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("magic_pulse"),
                            DefaultVertexFormat.POSITION_TEX),
                    shader -> magicPulseShader = shader);
        } catch (Throwable t) {
            // 加载失败只是没有那颗光点：放入/移动本身照常工作。
            HallMod.LOGGER.error("[Shaders] 加载 magic_pulse 失败，"
                    + "魔法星图将没有放入法术时的光点反馈", t);
        }

        // 轮盘 HUD：花瓣扇区 / 外圈光环 / 中心核心 / SDF 平滑形状
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("wheel_slice"),
                            DefaultVertexFormat.POSITION_TEX),
                    shader -> wheelSliceShader = shader);
        } catch (Throwable t) {
            // 退回 CPU 扇形/圆环绘制：轮盘功能不受影响，只是没有发光质感。
            HallMod.LOGGER.error("[Shaders] 加载 wheel_slice 失败，"
                    + "施法轮盘的扇区将退回纯色绘制", t);
        }
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("wheel_aura"),
                            DefaultVertexFormat.POSITION_TEX),
                    shader -> wheelAuraShader = shader);
        } catch (Throwable t) {
            HallMod.LOGGER.error("[Shaders] 加载 wheel_aura 失败，"
                    + "施法轮盘将没有外圈光环", t);
        }
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("wheel_core"),
                            DefaultVertexFormat.POSITION_TEX),
                    shader -> wheelCoreShader = shader);
        } catch (Throwable t) {
            HallMod.LOGGER.error("[Shaders] 加载 wheel_core 失败，"
                    + "施法轮盘中心将退回纯色圆盘", t);
        }
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("sdf_ui"),
                            DefaultVertexFormat.POSITION_TEX),
                    shader -> wheelSdfShader = shader);
        } catch (Throwable t) {
            HallMod.LOGGER.error("[Shaders] 加载 sdf_ui 失败，"
                    + "轮盘/装载界面的圆环与圆角将退回方块绘制", t);
        }

        // black hole (raymarched gravitational lensing, view-space billboard)
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("rendertype_blackhole"),
                            DefaultVertexFormat.POSITION_COLOR_NORMAL),
                    shader -> blackHoleShader = shader);
        } catch (Throwable t) {
            // 一律走 LOGGER：printStackTrace() 只写 stderr，不会进 run/logs/latest.log，
            // 于是"着色器没加载成功"会在日志里彻底消失（光环消失那次就是这么查了半天的）。
            // 异常消息里带着色器名，堆栈里带 GLSL 编译器的原始报错。
            HallMod.LOGGER.error("[Shaders] 着色器加载失败", t);
        }

        // 坍缩使徒 boss 血条内容（GUI：纯黑底 + 彩色星尘，形状由 mask 贴图红通道决定）
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("rendertype_gui_collapsar_bar"),
                            DefaultVertexFormat.POSITION_TEX),
                    shader -> collapsarBarShader = shader);
        } catch (Throwable t) {
            // 一律走 LOGGER：printStackTrace() 只写 stderr，不会进 run/logs/latest.log，
            // 于是"着色器没加载成功"会在日志里彻底消失（光环消失那次就是这么查了半天的）。
            // 异常消息里带着色器名，堆栈里带 GLSL 编译器的原始报错。
            HallMod.LOGGER.error("[Shaders] 着色器加载失败", t);
        }

        // tooltip 底板的热力学流动（GUI：一块被从下方加热的板，无贴图）
        // 加载失败不会让 tooltip 变丑太多：TooltipStyleHook 会退回纯色底板。
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("rendertype_tooltip_thermal"),
                            DefaultVertexFormat.POSITION_TEX),
                    shader -> tooltipThermalShader = shader);
        } catch (Throwable t) {
            HallMod.LOGGER.error("[Shaders] 加载 rendertype_tooltip_thermal 失败，"
                    + "tooltip 底板将退回纯色（见 TooltipStyleHook）", t);
        }

        // tooltip 底板的细胞网络（GUI：连线 + 脉动亮点，无贴图）
        // 与热流一样：加载失败只是没有效果，TooltipStyleHook 会退回纯色底板。
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("rendertype_tooltip_network"),
                            DefaultVertexFormat.POSITION_TEX),
                    shader -> tooltipNetworkShader = shader);
        } catch (Throwable t) {
            HallMod.LOGGER.error("[Shaders] 加载 rendertype_tooltip_network 失败，"
                    + "tooltip 底板将退回纯色（见 TooltipStyleHook）", t);
        }

        // 坍缩使徒背部六芒星光环（世界空间 billboard，程序化生成、无贴图）
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("rendertype_collapsar_halo"),
                            DefaultVertexFormat.POSITION_TEX),
                    shader -> collapsarHaloShader = shader);
        } catch (Throwable t) {
            // 必须走 LOGGER 而不是 printStackTrace()：printStackTrace 只写 stderr，
            // 不会进 run/logs/latest.log —— 上次光环消失就是被这一条坑了半天。
            HallMod.LOGGER.error("[Shaders] 加载 rendertype_collapsar_halo 失败，光环将不可见", t);
        }

        // 坍缩彩章：沿用 Beta3 彩虹光环的原始着色器，与 Boss 当前的黑白版本分开加载。
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("collapsar_badge_halo"),
                            DefaultVertexFormat.POSITION_TEX),
                    shader -> collapsarBadgeHaloShader = shader);
        } catch (Throwable t) {
            HallMod.LOGGER.error("[Shaders] 加载 collapsar_badge_halo 失败，彩章的背部彩虹光环将不可见", t);
        }

        // 天穹裁决的垂直光柱 —— 自主发光体积光束
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("rendertype_verdict_beam"),
                            DefaultVertexFormat.POSITION_COLOR_NORMAL),
                    shader -> verdictBeamShader = shader);
        } catch (Throwable t) {
            // 一律走 LOGGER：printStackTrace() 只写 stderr，不会进 run/logs/latest.log，
            // 于是"着色器没加载成功"会在日志里彻底消失（光环消失那次就是这么查了半天的）。
            HallMod.LOGGER.error("[Shaders] 加载 rendertype_verdict_beam 失败，天穹裁决的光柱将不可见", t);
        }

        // 裁决领域的地面光纹
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("rendertype_verdict_field"),
                            DefaultVertexFormat.POSITION_COLOR_NORMAL),
                    shader -> verdictFieldShader = shader);
        } catch (Throwable t) {
            // 一律走 LOGGER：printStackTrace() 只写 stderr，不会进 run/logs/latest.log，
            // 于是"着色器没加载成功"会在日志里彻底消失（光环消失那次就是这么查了半天的）。
            HallMod.LOGGER.error("[Shaders] 加载 rendertype_verdict_field 失败，裁决领域的地面光纹将不可见", t);
        }

        // 风暴潮的涡流 —— 纯程序化发光水面（POSITION_COLOR_NORMAL，Color 里编极坐标 + 模式位）
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("rendertype_storm_whirlpool"),
                            DefaultVertexFormat.POSITION_COLOR_NORMAL),
                    shader -> stormWhirlpoolShader = shader);
        } catch (Throwable t) {
            HallMod.LOGGER.error("[Shaders] 加载 rendertype_storm_whirlpool 失败，风暴潮的涡流将不可见", t);
        }

        // 绯红誓约背板 —— 程序化几何 + 自发光纹路（POSITION_TEX，逐顶点参数编在 UV0 里）
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("rendertype_crimson_backplate"),
                            DefaultVertexFormat.POSITION_TEX),
                    shader -> crimsonBackplateShader = shader);
        } catch (Throwable t) {
            HallMod.LOGGER.error("[Shaders] 加载 rendertype_crimson_backplate 失败，绯红誓约背板将不可见", t);
        }

        // ── 绯红誓约「起誓」：三个世界空间特效 + 一个全屏叠层 ──
        //
        //  一律包 try/catch 并走 LOGGER：printStackTrace() 只写 stderr，
        //  不会进 run/logs/latest.log —— 着色器编译失败会在日志里彻底消失
        //  （光环消失那次就是这么查了半天的）。每个都单独 try，
        //  一个挂了不会连坐另外三个。
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("rendertype_crimson_sigil"),
                            DefaultVertexFormat.POSITION_COLOR_NORMAL),
                    shader -> crimsonSigilShader = shader);
        } catch (Throwable t) {
            HallMod.LOGGER.error("[Shaders] 加载 rendertype_crimson_sigil 失败，绯红法阵的地面图案将不可见", t);
        }

        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("rendertype_crimson_cube"),
                            DefaultVertexFormat.POSITION_COLOR_NORMAL),
                    shader -> crimsonCubeShader = shader);
        } catch (Throwable t) {
            HallMod.LOGGER.error("[Shaders] 加载 rendertype_crimson_cube 失败，法阵中心的立方体将不可见", t);
        }

        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("rendertype_crimson_warp"),
                            DefaultVertexFormat.POSITION_COLOR_NORMAL),
                    shader -> crimsonWarpShader = shader);
        } catch (Throwable t) {
            HallMod.LOGGER.error("[Shaders] 加载 rendertype_crimson_warp 失败，法阵上方的扭曲将不可见", t);
        }

        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("rendertype_crimson_strand"),
                            DefaultVertexFormat.POSITION_TEX),
                    shader -> crimsonStrandShader = shader);
        } catch (Throwable t) {
            HallMod.LOGGER.error("[Shaders] 加载 rendertype_crimson_strand 失败，终末的降下光幕将不可见", t);
        }

        // ── 陨石事件 ──
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("rendertype_meteor_event"),
                            DefaultVertexFormat.POSITION_COLOR_NORMAL),
                    shader -> meteorEventShader = shader);
        } catch (Throwable t) {
            HallMod.LOGGER.error("[Shaders] 加载 rendertype_meteor_event 失败，陨石事件将不可见", t);
        }

        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("rendertype_meteor_screen"),
                            DefaultVertexFormat.POSITION_COLOR),
                    shader -> meteorScreenShader = shader);
        } catch (Throwable t) {
            HallMod.LOGGER.error("[Shaders] 加载 rendertype_meteor_screen 失败，3bit 红黑屏效将不可见", t);
        }

        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("rendertype_meteor_heat"),
                            DefaultVertexFormat.POSITION_COLOR),
                    shader -> meteorHeatShader = shader);
        } catch (Throwable t) {
            HallMod.LOGGER.error("[Shaders] 加载 rendertype_meteor_heat 失败，陨石热浪折射将不可见", t);
        }

        // ── null 的屏幕黑块 ──
        // 屏幕空间正交四边形（POSITION_TEX），片元输出纯黑 + 噪声边缘；
        // 绘制时机与投影切换见 NullScreenCover。加载失败只是没有黑块，实体本身照常渲染。
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ModUtils.modLoc("rendertype_null_cover"),
                            DefaultVertexFormat.POSITION_TEX),
                    shader -> {
                        nullCoverShader = shader;
                        // 成功也留一行：排查"黑块没出现"时，先看这句在不在。
                        HallMod.LOGGER.info("[Shaders] rendertype_null_cover 已加载（null 的屏幕黑块）");
                    });
        } catch (Throwable t) {
            HallMod.LOGGER.error("[Shaders] 加载 rendertype_null_cover 失败，"
                    + "null 将只显示模型、不会被黑块覆盖", t);
        }

    }

    // ── built-in render types ──

    /**
     * 天穹裁决的垂直光柱 RenderType。
     *
     * <p>与冲击波不同的三点，都是有意的：</p>
     * <ul>
     *   <li><b>加法混合。</b>光柱是自发光体积，不是折射层 —— 它的作用是"把这条线点亮"，
     *       所以混合用 {@code ONE / ONE}，颜色叠到近白即自然泛光。
     *       这也让它<b>不需要</b>冲击波那套场景拷贝（把主帧缓冲 blit 到 copyTex），
     *       因为它不采样屏幕，只采样自己的几何。</li>
     *   <li><b>写深度。</b>渲染器侧设 {@code depthMask(true)}，RenderType 侧的
     *       {@code writeMaskState} 与之对应 —— <b>两处必须同时是"写"</b>。
     *       曾经两处都是 false，症状就是"光柱穿透实体和方块"，读起来像一张
     *       贴在所有物体前面的发光贴纸而不像一根立起来的柱子。
     *       反过来，代价是光柱边缘与它挡住的物体之间是一条硬边（要柔和过渡
     *       得采样深度纹理做 soft-particle，那是另一条管线）。</li>
     *   <li><b>不剔除背面。</b>玩家常常站在光柱内部，关剔除之后内壁也会被画出来，
     *       于是它会读成"一根玻璃管"而不是"一个亮色补丁"。</li>
     * </ul>
     *
     * <p>缓冲给得很大 —— <b>且这里的数字是字节数，不是顶点数</b>：
     * 圆柱 48 段 × 32 环 × 6 顶点 = 9216 顶点，而 {@code POSITION_COLOR_NORMAL}
     * 每个顶点 = 3×4(Pos) + 4(Color) + 3(I) + 1(Pad) + 3×1(Normal) + 1(Pad) = 28 字节，
     * 合计约 258KB。给 65536（≈ 2340 顶点）会在近景直接溢出。
     * 拿 524288 与冲击波同一档 —— 它那边是 32×64×6 顶点，量级一致。</p>
     */
    public static RenderType getVerdictBeamRenderType() {
        if (verdictBeamShader == null) return null;
        if (verdictBeamRenderType == null) {
            verdictBeamRenderType = RenderType.create(HallMod.MODID + ":verdict_beam",
                    DefaultVertexFormat.POSITION_COLOR_NORMAL, VertexFormat.Mode.TRIANGLES, 524288,
                    false, false,
                    RenderType.CompositeState.builder()
                            .setShaderState(new RenderStateShard.ShaderStateShard(() -> verdictBeamShader))
                            .setTransparencyState(AccessorRenderStateShard.splendiding$getTranslucentTransparency())
                            .setDepthTestState(AccessorRenderStateShard.splendiding$getLequalDepthTest())
                            .setCullState(AccessorRenderStateShard.splendiding$getNoCull())
                            // 写深度：与 VerdictBeamRenderer 里的 depthMask(true) 成对。
                            // 两处都必须是"写"，只改一处不会生效、症状还一样。
                            .setWriteMaskState(AccessorRenderStateShard.splendiding$getColorDepthWrite())
                            .createCompositeState(false));
        }
        return verdictBeamRenderType;
    }

    // ── 绯红誓约背板 ────────────────────────────────────────────

    /**
     * 背板的"底"通道：<b>普通 alpha 混合</b> + 写深度 + <b>剔除背面</b>。
     *
     * <p>这一遍只画<b>血月盘体</b>（深绯红暗面 + 月海/血纹 + 蚀刻暗纹），
     * 发光要素全部留给加法遍（由 {@code GlowPass} uniform 区分）。</p>
     *
     * <h3>为什么写深度</h3>
     * <p>它是一块会遮挡的实体装饰：站在墙后该消失，挡在别的实体前面也该挡住。
     * 不写深度的话它会像贴在所有物体前面的一张发光贴纸。</p>
     *
     * <h3>为什么可以剔除背面</h3>
     * <p>背板是永远正对镜头的 billboard，两面里只会看到正面。几何绕序按
     * "扇形逆时针 ⇒ 法线朝 +Z"烘的，开剔除是安全的；留着它是为了少一个
     * "某个角度整个消失"的可能。</p>
     *
     * <h3>缓冲大小：这个数字是字节数，不是顶点数</h3>
     * <p>{@code POSITION_TEX} 每条顶点 = 3×4(Pos) + 2×4(UV) = 20 字节。
     * 本几何 = 48 段 × 3 顶点 = 144 条 = 2.9KB，给 65536（≈ 3276 顶点）
     * 有 20 倍余量。多人同屏时每个玩家一次性写完整份再 flush，
     * 所以余量按"单个玩家的顶点数"算就够。</p>
     */
    public static RenderType getCrimsonBackplateRenderType() {
        if (crimsonBackplateShader == null) return null;
        if (crimsonBackplateRenderType == null) {
            crimsonBackplateRenderType = RenderType.create(HallMod.MODID + ":crimson_backplate",
                    DefaultVertexFormat.POSITION_TEX, VertexFormat.Mode.TRIANGLES, 65536,
                    false, false,
                    RenderType.CompositeState.builder()
                            .setShaderState(new RenderStateShard.ShaderStateShard(() -> crimsonBackplateShader))
                            .setTransparencyState(AccessorRenderStateShard.splendiding$getTranslucentTransparency())
                            .setDepthTestState(AccessorRenderStateShard.splendiding$getLequalDepthTest())
                            .setCullState(AccessorRenderStateShard.splendiding$getCull())
                            .setWriteMaskState(AccessorRenderStateShard.splendiding$getColorDepthWrite())
                            .createCompositeState(false));
        }
        return crimsonBackplateRenderType;
    }

    /**
     * 背板的"亮"通道：<b>加法混合</b> + 不写深度。
     *
     * <p>加法让日蚀边、封印环、符文、冠冕射线与心誓波是"往上加光"而不是
     * "覆盖颜色"，这是它看起来在发亮的原因；不写深度是因为它叠在同一块板面
     * 之上，写深度只会把随后画的半透明几何挡掉。</p>
     *
     * <p>同一个着色器、同一份几何，靠 {@code GlowPass} 区分这一遍：
     * 亮遍只输出自发光，暗盘留给底遍。两遍之间必须 {@code endBatch}，
     * 否则后设的 uniform 会覆盖前一遍（见 {@link #setBackplateUniforms}）。</p>
     */
    public static RenderType getCrimsonBackplateGlowRenderType() {
        if (crimsonBackplateShader == null) return null;
        if (crimsonBackplateGlowRenderType == null) {
            crimsonBackplateGlowRenderType = RenderType.create(HallMod.MODID + ":crimson_backplate_glow",
                    DefaultVertexFormat.POSITION_TEX, VertexFormat.Mode.TRIANGLES, 65536,
                    false, false,
                    RenderType.CompositeState.builder()
                            .setShaderState(new RenderStateShard.ShaderStateShard(() -> crimsonBackplateShader))
                            .setTransparencyState(new RenderStateShard.TransparencyStateShard(
                                    "hall_backplate_additive", () -> {
                                        RenderSystem.enableBlend();
                                        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,
                                                GlStateManager.DestFactor.ONE);
                                    }, () -> {
                                        RenderSystem.disableBlend();
                                        RenderSystem.defaultBlendFunc();
                                    }))
                            .setDepthTestState(AccessorRenderStateShard.splendiding$getLequalDepthTest())
                            .setCullState(AccessorRenderStateShard.splendiding$getNoCull())
                            .setWriteMaskState(AccessorRenderStateShard.splendiding$getColorWrite())
                            .createCompositeState(false));
        }
        return crimsonBackplateGlowRenderType;
    }

    /**
     * 背板每一遍绘制前把 uniform 写好。
     *
     * <p>必须在<b>每一遍</b>之前调用，且两遍之间 {@code endBatch}：uniform 是
     * 全局状态，{@code Uniform.set()} 只是把值记下来，真正上传发生在
     * {@code ShaderInstance.apply()}（也就是 flush）的时候。攒在一起再 flush，
     * 后一遍设的值会覆盖前一遍 —— 症状是"底层也变成了发光层的颜色"。</p>
     *
     * <p><b>{@code GlowPass}</b> 是这一版新增的关键 uniform：片元靠它把两遍
     * 完全分开（0 = 暗部结构，1 = 纯自发光）。没有它时两遍会画同一张图，
     * 加法遍会把暗盘再叠一遍，整块板发灰、图案全糊。</p>
     *
     * @param time   连续时间（tick + partialTick）。片元按 tick 算心跳（20 tick/s），
     *               所以这里传的是 tick 而不是秒 —— 改单位会让心跳慢 20 倍。
     * @param anim   本帧的展开 / 格挡进度
     * @param glow   true = 这一遍是加法"亮"层
     */
    public static void setBackplateUniforms(float time,
                                            org.bytechen.rottenruins.client.rend.backplate.CrimsonVowBackplateRig.Anim anim,
                                            boolean glow) {
        ShaderInstance sh = crimsonBackplateShader;
        if (sh == null) return;

        setUniform(sh, "Time", time);
        setUniform(sh, "Reveal", anim.unfold());
        setUniform(sh, "Block", anim.block());
        setUniform(sh, "GlowPass", glow ? 1.0F : 0.0F);
        // 底遍 1.0；亮遍平时 0.55、格挡拉满时 1.60 —— 加法遍按格挡强度加码，
        // 格挡那一下整块纹章会明显"烧起来"。
        setUniform(sh, "Intensity", glow ? (0.55F + 1.05F * anim.block()) : 1.0F);
        // 三层各自的自转速度（符文带 / 刻度环 / 轨环）
        if (sh.getUniform("Spin") != null) sh.safeGetUniform("Spin").set(0.55F, 1.0F, 2.4F);
        // 色板：深绯红（誓约）+ 雾粉紫（高光）。片元按半径与层级在两者间插值。
        setUniform(sh, "VowColor", 0.66F, 0.055F, 0.20F);
        setUniform(sh, "AccentColor", 0.96F, 0.50F, 1.0F);
    }

    /** 写一个 float uniform（名字不存在时静默跳过 —— 着色器可能把没用到的 uniform 优化掉）。 */
    private static void setUniform(ShaderInstance sh, String name, float value) {
        if (sh.getUniform(name) != null) sh.safeGetUniform(name).set(value);
    }

    /** 写一个 vec3 uniform。 */
    private static void setUniform(ShaderInstance sh, String name, float x, float y, float z) {
        if (sh.getUniform(name) != null) sh.safeGetUniform(name).set(x, y, z);
    }

    public static RenderType getLightningOutlineRenderType() {
        if (lightningOutlineShader == null) return null;
        if (lightningOutlineRenderType == null) {
            lightningOutlineRenderType = makeRenderType("lightning_outline",
                    DefaultVertexFormat.POSITION_COLOR_NORMAL, VertexFormat.Mode.TRIANGLES,
                    () -> lightningOutlineShader, null, true, true);
        }
        return lightningOutlineRenderType;
    }

    public static RenderType getItemGlintRenderType() {
        if (itemGlintShader == null) return null;
        if (itemGlintRenderType == null) {
            itemGlintRenderType = makeRenderType("item_glint",
                    DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS,
                    () -> itemGlintShader, null, true, false);
        }
        return itemGlintRenderType;
    }

    public static RenderType getShockwaveRenderType() {
        if (shockwaveShader == null) return null;
        if (shockwaveRenderType == null) {
            // Large buffer: 32×64×6 = 12288 vertices, ~344KB
            shockwaveRenderType = RenderType.create(HallMod.MODID + ":shockwave",
                    DefaultVertexFormat.POSITION_COLOR_NORMAL, VertexFormat.Mode.TRIANGLES, 524288,
                    false, false,
                    RenderType.CompositeState.builder()
                            .setShaderState(new RenderStateShard.ShaderStateShard(() -> shockwaveShader))
                            .setTransparencyState(AccessorRenderStateShard.splendiding$getTranslucentTransparency())
                            .setDepthTestState(AccessorRenderStateShard.splendiding$getLequalDepthTest())
                            .setCullState(AccessorRenderStateShard.splendiding$getNoCull())
                            .setWriteMaskState(AccessorRenderStateShard.splendiding$getColorWrite())
                            .createCompositeState(false));
        }
        return shockwaveRenderType;
    }

    /**
     * Late-deferred shockwave RenderType for shader-pack compatibility.
     * Same as {@link #getShockwaveRenderType()} but with {@code MAIN_TARGET}
     * output so the shockwave writes directly to the main framebuffer,
     * bypassing the shader pack's GBuffer pipeline.
     *
     * <p>Built once and cached — the previous implementation created a new
     * RenderType (plus its 512KB buffer) on every call.</p>
     */
    public static RenderType getLateShockwaveRenderType() {
        if (shockwaveShader == null) return null;
        if (shockwaveLateRenderType == null) {
            shockwaveLateRenderType = RenderType.create(HallMod.MODID + ":late_shockwave",
                    DefaultVertexFormat.POSITION_COLOR_NORMAL, VertexFormat.Mode.TRIANGLES, 524288,
                    false, false,
                    RenderType.CompositeState.builder()
                            .setShaderState(new RenderStateShard.ShaderStateShard(() -> shockwaveShader))
                            .setTransparencyState(AccessorRenderStateShard.splendiding$getTranslucentTransparency())
                            .setDepthTestState(AccessorRenderStateShard.splendiding$getLequalDepthTest())
                            .setCullState(AccessorRenderStateShard.splendiding$getNoCull())
                            .setWriteMaskState(AccessorRenderStateShard.splendiding$getColorWrite())
                            .setOutputState(AccessorRenderStateShard.splendiding$getMainTarget())
                            .createCompositeState(false));
        }
        return shockwaveLateRenderType;
    }

    // ── helpers ──

    private static RenderType makeRenderType(String name, VertexFormat format,
                                              VertexFormat.Mode mode,
                                              java.util.function.Supplier<ShaderInstance> shader,
                                              @Nullable RenderStateShard.TextureStateShard tex,
                                              boolean depth, boolean depthWrite) {
        return RenderType.create(HallMod.MODID + ":" + name, format, mode, 256, false, false,
                RenderType.CompositeState.builder()
                        .setShaderState(new RenderStateShard.ShaderStateShard(shader))
                        .setTextureState(tex != null ? tex
                                : new RenderStateShard.EmptyTextureStateShard(() -> { }, () -> { }))
                        .setTransparencyState(AccessorRenderStateShard.splendiding$getTranslucentTransparency())
                        .setDepthTestState(depth
                                ? AccessorRenderStateShard.splendiding$getLequalDepthTest()
                                : AccessorRenderStateShard.splendiding$getNoDepthTest())
                        .setCullState(AccessorRenderStateShard.splendiding$getNoCull())
                        .setWriteMaskState(depthWrite
                                ? AccessorRenderStateShard.splendiding$getColorDepthWrite()
                                : AccessorRenderStateShard.splendiding$getColorWrite())
                        .createCompositeState(false));
    }
}
