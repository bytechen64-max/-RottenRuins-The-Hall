package org.bytechen.rottenruins.client.rend;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.client.rend.glint.ShaderPackDetector;
import org.bytechen.rottenruins.overworld.registry.entities.population.misc.NullEntity;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * <b>null 的屏幕黑块</b> —— 只要屏幕上出现了 {@link NullEntity} 的渲染像素，
 * 就在这些像素的外接矩形上盖一块纯黑矩形。
 *
 * <h3>遮罩范围来自"实际渲染出来的模型顶点"，而不是碰撞箱</h3>
 * <p>碰撞箱是直立的 0.8×2.4；实体倒地 / 播放骨骼动画时，模型会倒下去、伸出去，
 * 用碰撞箱投影出来的矩形就会盖不住倒下的那部分。</p>
 * <p>这里在渲染器绘制每一个 GeckoLib cube 的时候，把该 cube 的顶点用<b>当时的
 * PoseStack（包含实体 yaw、倒地旋转、骨骼动画、cube 自身的 pivot/rotation）</b>
 * 变换到视空间，再乘投影矩阵，累计所有顶点的屏幕包围盒。也就是说：
 * 矩形来自这一帧真正被提交给 GPU 的模型几何，模型怎么倒，矩形就怎么跟着变。</p>
 *
 * <h3>可见性</h3>
 * <ol>
 *   <li>渲染器只在 {@code EntityRenderDispatcher} 判定"本帧要画这个实体"之后才会执行，
 *       视锥剔除由原版完成。</li>
 *   <li>{@code AFTER_LEVEL} 里对模型顶点的世界包围盒做 3×3×3 = 27 条方块射线采样；
 *       全部被挡住就不画 —— 用方块把生物完全挡死时不会出现黑块。</li>
 *   <li>玻璃 / 树叶 / 冰这类 {@code canOcclude() == false} 的方块会被射线穿过去，
 *       因为隔着它们确实还看得见。</li>
 * </ol>
 *
 * <h3>为什么画在 {@code AFTER_LEVEL}</h3>
 * <p>这个阶段是整帧世界渲染的最后一步（手 / HUD 还在它之后），
 * 所以黑块会盖住实体、名牌、影子与命中框，但<b>不会</b>盖住玩家的手和界面。
 * 绘制时把投影矩阵临时换成 {@code [0,1]²} 的正交投影，
 * 四边形直接给归一化屏幕坐标，和帧缓冲分辨率 / GUI 缩放都无关。</p>
 */
@EventBusSubscriber(modid = HallMod.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public final class NullScreenCover {

    private NullScreenCover() {}

    /**
     * 临时关掉整套屏幕黑块、直接看模型用的开关。
     *
     * <p>改模型 / 贴图的时候总得看得见它长什么样：把这里改成 {@code false}
     * 重新编译即可，其它逻辑全部原样保留。</p>
     */
    private static final boolean COVER_ENABLED = true;

    /** 矩形四周额外外扩的像素数：把抗锯齿产生的半透明边缘也盖干净。 */
    private static final float PADDING_PIXELS = 2.0F;

    /** 一条遮挡采样射线最多穿透几层透明方块（玻璃 / 树叶 / 冰）。 */
    private static final int MAX_TRANSPARENT_HITS = 4;
    /** 兜底扫描半径（格）：渲染器没登记时，在这个范围内找附近的 null 本体。 */
    private static final double SCAN_RADIUS = 96.0D;
    /** 遮挡采样：3×3×3 网格（取 0.25 / 0.5 / 0.75 的内插位置，不贴边）。 */
    private static final int OCCLUSION_GRID = 3;

    /** 本帧登记、等待绘制的实体。用 id 去重：同帧被画两次时只留一份。 */
    private static final Map<Integer, Pending> PENDING = new LinkedHashMap<>();

    /**
     * 当前正在采集的实体（渲染器 begin/end 之间的临时状态）。
     * 只会在渲染线程上读写，不存在并发问题。
     */
    private static Capture CAPTURE;

    // ── 一次性诊断日志 ──
    private static boolean loggedHandler;
    private static boolean loggedRecord;
    private static boolean loggedDraw;
    private static boolean loggedDiagFail;
    private static boolean loggedDiagOk;

    // ══════════════════════════════════════════════════════════════
    // 采集：渲染器每画一个 cube，就把它真正的顶点投到屏幕上
    // ══════════════════════════════════════════════════════════════

    /** 渲染器开始画这个实体前调用。 */
    public static void beginCapture(NullEntity entity) {
        CAPTURE = null;
        if (!COVER_ENABLED) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.gameRenderer == null) return;
        // 光影的 shadow pass 也会调实体渲染器，但那个相机 / 帧缓冲不是玩家看到的画面。
        if (ShaderPackDetector.isShadowPass()) return;
        // 隐身药水 / 旁观者看不见它时，GeckoLib 根本不产出像素（除非发光描边）。
        if (entity.isInvisibleTo(mc.player) && !mc.shouldEntityAppearGlowing(entity)) return;
        CAPTURE = new Capture(
                new Matrix4f(RenderSystem.getProjectionMatrix()),
                new Matrix3f().rotation(mc.gameRenderer.getMainCamera().rotation()),
                mc.gameRenderer.getMainCamera().getPosition());
    }

    /**
     * 渲染器画完一个 GeckoLib cube 后调用。
     *
     * <p>{@code pose} 是<b>这个 cube 最终被渲染时</b>的 PoseStack 矩阵
     * （已经包含实体位移/yaw、倒地旋转、骨骼变换与 cube 自身的 pivot/rotation），
     * 所以这里变换出来的就是 GPU 真正收到的顶点位置。</p>
     */
    public static void accumulateCube(Matrix4f pose, GeoCube cube) {
        Capture capture = CAPTURE;
        if (capture == null || cube == null) return;
        GeoQuad[] quads = cube.quads();
        if (quads == null) return;
        for (GeoQuad quad : quads) {
            if (quad == null) continue;
            for (GeoVertex vertex : quad.vertices()) {
                Vector3f position = vertex.position();
                Vector4f view = pose.transform(new Vector4f(position.x(), position.y(), position.z(), 1.0F));
                capture.addVertex(view.x, view.y, view.z);
            }
        }
    }

    /** 渲染器画完这个实体后调用：把采集到的屏幕包围盒登记到本帧。 */
    public static void endCapture(NullEntity entity) {
        Capture capture = CAPTURE;
        CAPTURE = null;
        if (capture == null || !capture.hasVertex()) return;

        Minecraft mc = Minecraft.getInstance();
        int frameWidth = Math.max(1, mc.getMainRenderTarget().width);
        int frameHeight = Math.max(1, mc.getMainRenderTarget().height);
        float[] rect = capture.toScreenRect(frameWidth, frameHeight);
        if (rect == null) return;

        AABB worldBox = capture.toWorldBox();
        PENDING.put(entity.getId(), new Pending(worldBox, true, rect));
        if (!loggedRecord) {
            loggedRecord = true;
            HallMod.LOGGER.info("[Null] 渲染器首次登记黑块: id={}, rect=[{}, {}], worldBox={}",
                    entity.getId(), Arrays.toString(rect), worldBox);
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        // 一帧开始时清空：AFTER_SKY 在实体渲染之前，永远不会留下上一帧的残影。
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            PENDING.clear();
            return;
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        if (!loggedHandler) {
            loggedHandler = true;
            HallMod.LOGGER.info("[Null] 屏效处理器已到达 AFTER_LEVEL（等待实体渲染器登记）");
        }

        Minecraft mc = Minecraft.getInstance();
        // 兜底扫描：渲染器登记是首选信号，但它依赖 GeckoLib 真的把模型画出来。
        // 如果模型/渲染器这一侧出了问题，至少在玩家附近的 null 本体还在时，
        // 黑块也要出现（这种登记没有顶点数据，矩形退回碰撞箱投影）。
        if (mc.level != null && mc.player != null) {
            AABB search = mc.player.getBoundingBox().inflate(SCAN_RADIUS);
            for (NullEntity entity : mc.level.getEntitiesOfClass(NullEntity.class, search)) {
                if (PENDING.containsKey(entity.getId())) continue;
                if (entity.isInvisibleTo(mc.player) && !mc.shouldEntityAppearGlowing(entity)) continue;
                PENDING.put(entity.getId(),
                        new Pending(entity.getBoundingBox().inflate(0.05D), false, null));
            }
        }

        if (PENDING.isEmpty()) return;
        // 光影的 shadow pass：不画，也不消费登记（主视图那一遍还要用）。
        if (ShaderPackDetector.isShadowPass()) return;

        Level level = mc.level;
        Camera camera = mc.gameRenderer.getMainCamera();
        if (level == null || camera == null) {
            PENDING.clear();
            return;
        }
        Frustum frustum = event.getFrustum();
        int pendingCount = PENDING.size();

        List<Rect> rects = new ArrayList<>(PENDING.size());
        try {
            Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix());
            Vec3 eye = camera.getPosition();
            int frameWidth = Math.max(1, mc.getMainRenderTarget().width);
            int frameHeight = Math.max(1, mc.getMainRenderTarget().height);

            for (Pending pending : PENDING.values()) {
                AABB box = pending.box();
                // 视锥复核只对"扫描兜底"的登记做：渲染器登记本身已经过
                // EntityRenderDispatcher 的视锥剔除。
                boolean frustumOk = frustum == null || frustum.isVisible(box);
                if (!pending.fromRenderer() && !frustumOk) {
                    logDiagOnce(pending, frustumOk, false, -1.0F, null, eye);
                    continue;
                }
                // 墙后的不画：3×3×3 个采样点全被方块挡住 = 屏幕上没有它的像素。
                boolean occlusionOk = isAnySampleVisible(level, eye, box);
                double distance = eye.distanceTo(box.getCenter());
                if (!occlusionOk) {
                    logDiagOnce(pending, frustumOk, false, (float) distance, null, eye);
                    continue;
                }
                float[] rect = pending.rect();
                if (rect == null) {
                    // 扫描兜底没有顶点数据：退回碰撞箱投影。
                    rect = projectViewCorners(buildViewCorners(box, camera), projection, frameWidth, frameHeight);
                }
                if (rect == null) {
                    logDiagOnce(pending, frustumOk, occlusionOk, (float) distance, null, eye);
                    continue;
                }
                logDiagOnce(pending, frustumOk, occlusionOk, (float) distance, rect, eye);
                rects.add(new Rect(rect[0], rect[1], rect[2], rect[3]));
            }
        } finally {
            // 无论投影成功与否，这一帧的登记都必须消费掉，避免失败时越积越多。
            PENDING.clear();
        }

        if (!loggedDraw) {
            loggedDraw = true;
            HallMod.LOGGER.info("[Null] 黑块绘制: 登记={}, 通过投影/遮挡={}, 着色器={}",
                    pendingCount, rects.size(),
                    SplendidingShaders.nullCoverShader != null ? "custom" : "fallback(vanilla)");
        }
        if (rects.isEmpty()) return;
        drawBlackRects(rects);
    }

    private static void logDiagOnce(Pending pending, boolean frustumOk, boolean occlusionOk,
                                    float distance, float[] rect, Vec3 eye) {
        // 成功/失败各记一次：第一帧可能是"刚好没看它"，只记失败会误导。
        boolean ok = rect != null;
        if (ok ? loggedDiagOk : loggedDiagFail) return;
        if (ok) {
            loggedDiagOk = true;
        } else {
            loggedDiagFail = true;
        }
        HallMod.LOGGER.info("[Null] 诊断({}): box={}, fromRenderer={}, frustum={}, occlusion={}, dist={}, eye={}, rect={}",
                ok ? "成功" : "失败", pending.box(), pending.fromRenderer(), frustumOk, occlusionOk, distance, eye,
                rect == null ? "null" : Arrays.toString(rect));
    }

    // ══════════════════════════════════════════════════════════════
    // 采集器：屏幕包围盒 + 模型的世界包围盒（给遮挡用）
    // ══════════════════════════════════════════════════════════════

    private static final class Capture {

        private final Matrix4f projection;
        private final Matrix3f inverseViewRotation;
        private final Vec3 eye;

        private float minU = Float.MAX_VALUE;
        private float minV = Float.MAX_VALUE;
        private float maxU = -Float.MAX_VALUE;
        private float maxV = -Float.MAX_VALUE;

        private double minX = Double.MAX_VALUE;
        private double minY = Double.MAX_VALUE;
        private double minZ = Double.MAX_VALUE;
        private double maxX = -Double.MAX_VALUE;
        private double maxY = -Double.MAX_VALUE;
        private double maxZ = -Double.MAX_VALUE;

        private boolean has;

        private Capture(Matrix4f projection, Matrix3f inverseViewRotation, Vec3 eye) {
            this.projection = projection;
            this.inverseViewRotation = inverseViewRotation;
            this.eye = eye;
        }

        private boolean hasVertex() {
            return this.has;
        }

        private void addVertex(float x, float y, float z) {
            if (!Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(z)) return;

            // 视空间 → 屏幕（与 GPU 完全同一套投影；含相机 bob/震动）。
            Vector4f clip = this.projection.transform(new Vector4f(x, y, z, 1.0F));
            if (!Float.isFinite(clip.x) || !Float.isFinite(clip.y)
                    || !Float.isFinite(clip.z) || !Float.isFinite(clip.w)) {
                return;
            }
            if (clip.w <= 1.0E-5F) return; // 顶点在相机后面/近平面内，不参与包围盒
            float u = (clip.x / clip.w) * 0.5F + 0.5F;
            float v = (clip.y / clip.w) * 0.5F + 0.5F;
            if (!Float.isFinite(u) || !Float.isFinite(v)) return;

            this.minU = Math.min(this.minU, u);
            this.minV = Math.min(this.minV, v);
            this.maxU = Math.max(this.maxU, u);
            this.maxV = Math.max(this.maxV, v);

            // 视空间 → 世界，用于遮挡采样（模型倒下后世界包围盒也是倒下的）。
            Vector3f world = this.inverseViewRotation.transform(new Vector3f(x, y, z));
            world.add((float) this.eye.x, (float) this.eye.y, (float) this.eye.z);
            if (Float.isFinite(world.x) && Float.isFinite(world.y) && Float.isFinite(world.z)) {
                this.minX = Math.min(this.minX, world.x);
                this.minY = Math.min(this.minY, world.y);
                this.minZ = Math.min(this.minZ, world.z);
                this.maxX = Math.max(this.maxX, world.x);
                this.maxY = Math.max(this.maxY, world.y);
                this.maxZ = Math.max(this.maxZ, world.z);
            }

            this.has = true;
        }

        private float[] toScreenRect(int frameWidth, int frameHeight) {
            if (!this.has) return null;
            float padU = PADDING_PIXELS / (float) frameWidth;
            float padV = PADDING_PIXELS / (float) frameHeight;
            float u0 = Mth.clamp(this.minU - padU, 0.0F, 1.0F);
            float u1 = Mth.clamp(this.maxU + padU, 0.0F, 1.0F);
            float v0 = Mth.clamp(this.minV - padV, 0.0F, 1.0F);
            float v1 = Mth.clamp(this.maxV + padV, 0.0F, 1.0F);
            if (!Float.isFinite(u0) || !Float.isFinite(u1) || !Float.isFinite(v0) || !Float.isFinite(v1)) {
                return null;
            }
            if (u1 - u0 < 1.0E-4F || v1 - v0 < 1.0E-4F) return null;
            return new float[]{u0, v0, u1, v1};
        }

        private AABB toWorldBox() {
            if (!this.has) return new AABB(0, 0, 0, 0, 0, 0);
            double pad = 0.02D;
            return new AABB(this.minX - pad, this.minY - pad, this.minZ - pad,
                    this.maxX + pad, this.maxY + pad, this.maxZ + pad);
        }
    }

    // ══════════════════════════════════════════════════════════════
    // 扫描兜底用的碰撞箱投影
    // ══════════════════════════════════════════════════════════════

    /** 用相机四元数把世界包围盒转成视空间 8 个角点（仅用于扫描兜底）。 */
    private static Vector3f[] buildViewCorners(AABB box, Camera camera) {
        Vec3 eye = camera.getPosition();
        Quaternionf inverseRotation = camera.rotation().conjugate(new Quaternionf());
        Vector3f[] corners = new Vector3f[8];
        for (int corner = 0; corner < 8; corner++) {
            double x = (corner & 1) == 0 ? box.minX : box.maxX;
            double y = (corner & 2) == 0 ? box.minY : box.maxY;
            double z = (corner & 4) == 0 ? box.minZ : box.maxZ;
            Vector3f view = new Vector3f((float) (x - eye.x), (float) (y - eye.y), (float) (z - eye.z));
            inverseRotation.transform(view);
            corners[corner] = view;
        }
        return corners;
    }

    /**
     * 把视空间 8 个角点投影成归一化屏幕矩形（左下原点，v 向上）。
     * 用于扫描兜底：没有渲染时捕获的顶点，只能退回碰撞箱。
     */
    private static float[] projectViewCorners(Vector3f[] corners, Matrix4f projection,
                                              int frameWidth, int frameHeight) {
        float minU = Float.MAX_VALUE;
        float minV = Float.MAX_VALUE;
        float maxU = -Float.MAX_VALUE;
        float maxV = -Float.MAX_VALUE;
        boolean any = false;

        for (Vector3f corner : corners) {
            if (!Float.isFinite(corner.x) || !Float.isFinite(corner.y) || !Float.isFinite(corner.z)) continue;
            Vector4f clip = projection.transform(new Vector4f(corner.x, corner.y, corner.z, 1.0F));
            if (!Float.isFinite(clip.x) || !Float.isFinite(clip.y)
                    || !Float.isFinite(clip.z) || !Float.isFinite(clip.w)) {
                continue;
            }
            if (clip.w <= 1.0E-5F) continue;
            float u = (clip.x / clip.w) * 0.5F + 0.5F;
            float v = (clip.y / clip.w) * 0.5F + 0.5F;
            if (!Float.isFinite(u) || !Float.isFinite(v)) continue;
            minU = Math.min(minU, u);
            minV = Math.min(minV, v);
            maxU = Math.max(maxU, u);
            maxV = Math.max(maxV, v);
            any = true;
        }

        if (!any) return null;
        float padU = PADDING_PIXELS / (float) frameWidth;
        float padV = PADDING_PIXELS / (float) frameHeight;
        float u0 = Mth.clamp(minU - padU, 0.0F, 1.0F);
        float u1 = Mth.clamp(maxU + padU, 0.0F, 1.0F);
        float v0 = Mth.clamp(minV - padV, 0.0F, 1.0F);
        float v1 = Mth.clamp(maxV + padV, 0.0F, 1.0F);
        if (!Float.isFinite(u0) || !Float.isFinite(u1) || !Float.isFinite(v0) || !Float.isFinite(v1)) {
            return null;
        }
        if (u1 - u0 < 1.0E-4F || v1 - v0 < 1.0E-4F) return null;
        return new float[]{u0, v0, u1, v1};
    }

    // ══════════════════════════════════════════════════════════════
    // 遮挡
    // ══════════════════════════════════════════════════════════════

    /**
     * 遮挡采样：包围盒内 3×3×3 共 27 个点，每个点打一条到方块的射线。
     * 任意一条通到采样点，就认为"屏幕上确实有它的像素"；全部被挡住就不画。
     *
     * <p>采样盒对渲染器登记的是<b>模型顶点的世界包围盒</b>（倒地后也是倒下的），
     * 所以"用方块把倒地的模型完全挡住"同样会正确地不画。</p>
     *
     * <p>玻璃 / 树叶 / 冰这类 {@code canOcclude() == false} 的方块不算遮挡。</p>
     */
    private static boolean isAnySampleVisible(Level level, Vec3 eye, AABB box) {
        double step = 1.0D / (OCCLUSION_GRID + 1.0D);
        for (int ix = 0; ix < OCCLUSION_GRID; ix++) {
            double x = box.minX + (box.maxX - box.minX) * (step * (ix + 1));
            for (int iy = 0; iy < OCCLUSION_GRID; iy++) {
                double y = box.minY + (box.maxY - box.minY) * (step * (iy + 1));
                for (int iz = 0; iz < OCCLUSION_GRID; iz++) {
                    double z = box.minZ + (box.maxZ - box.minZ) * (step * (iz + 1));
                    if (isSampleVisibleThroughTransparent(level, eye, new Vec3(x, y, z))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** 单条采样射线：遇到能遮挡的方块就判"看不见"，遇到透明方块就穿到它背面继续。 */
    private static boolean isSampleVisibleThroughTransparent(Level level, Vec3 eye, Vec3 sample) {
        Vec3 direction = sample.subtract(eye);
        double length = direction.length();
        if (length < 1.0E-4D) {
            return true; // 采样点就在眼睛上
        }
        Vec3 unit = direction.scale(1.0D / length);

        Vec3 from = eye;
        for (int pass = 0; pass < MAX_TRANSPARENT_HITS; pass++) {
            BlockHitResult hit = level.clip(new ClipContext(
                    from, sample, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
            if (hit.getType() == HitResult.Type.MISS) {
                return true;
            }
            BlockState state = level.getBlockState(hit.getBlockPos());
            if (state.canOcclude()) {
                return false;
            }
            // 透明方块：用射线与它碰撞箱的"出射点"把起点挪到方块背面。
            // 不能只挪 0.05 —— 那样遇到玻璃墙时下一次还是打在同一块玻璃上，白跑一趟。
            var shape = state.getCollisionShape(level, hit.getBlockPos());
            AABB blockBox = shape.isEmpty()
                    ? new AABB(hit.getBlockPos())
                    : shape.bounds().move(hit.getBlockPos());
            double exit = rayExitDistance(from, unit, blockBox);
            if (Double.isNaN(exit)) {
                return false;
            }
            from = from.add(unit.scale(exit + 0.01D));
            if (from.distanceTo(sample) < 0.05D) {
                return true;
            }
        }
        // 透明方块叠了太多层：按"看不见"处理，避免逐帧无限打射线。
        return false;
    }

    /**
     * 射线离开一个轴对齐盒子的距离（沿 {@code unit} 方向）：slab 法。
     *
     * @return 出射距离；射线根本不与盒子相交时返回 {@link Double#NaN}
     */
    private static double rayExitDistance(Vec3 origin, Vec3 unit, AABB box) {
        double enter = 0.0D;
        double exit = Double.MAX_VALUE;
        double[] o = {origin.x, origin.y, origin.z};
        double[] d = {unit.x, unit.y, unit.z};
        double[] lo = {box.minX, box.minY, box.minZ};
        double[] hi = {box.maxX, box.maxY, box.maxZ};
        for (int axis = 0; axis < 3; axis++) {
            if (Math.abs(d[axis]) < 1.0E-8D) {
                if (o[axis] < lo[axis] || o[axis] > hi[axis]) {
                    return Double.NaN;
                }
                continue;
            }
            double t1 = (lo[axis] - o[axis]) / d[axis];
            double t2 = (hi[axis] - o[axis]) / d[axis];
            if (t1 > t2) {
                double swap = t1;
                t1 = t2;
                t2 = swap;
            }
            enter = Math.max(enter, t1);
            exit = Math.min(exit, t2);
            if (enter > exit) {
                return Double.NaN;
            }
        }
        return exit;
    }

    // ══════════════════════════════════════════════════════════════
    // 绘制（纯黑）
    // ══════════════════════════════════════════════════════════════

    /**
     * 逐个矩形画一个纯黑四边形。
     *
     * <p>关深度测试是有意的：这块矩形在概念上是盖在屏幕上的墨，不是世界里的物体。
     * 深度/混合等 GL 状态都在这里显式设置；1.20.1 的 {@code ShaderInstance}
     * 不解析 JSON 里的 {@code depthtest}/{@code depthwrite} 键。</p>
     */
    private static void drawBlackRects(List<Rect> rects) {
        ShaderInstance customShader = SplendidingShaders.nullCoverShader;
        boolean fallback = customShader == null;
        ShaderInstance shader = fallback ? GameRenderer.getPositionColorShader() : customShader;
        if (shader == null) return;
        final ShaderInstance drawShader = shader;

        Matrix4f savedProjection = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting savedSorting = RenderSystem.getVertexSorting();
        try {
            // 归一化屏幕空间正交：四边形直接给 [0,1]²，与分辨率、GUI 缩放都无关。
            RenderSystem.setProjectionMatrix(
                    new Matrix4f().setOrtho(0.0F, 1.0F, 0.0F, 1.0F, -1.0F, 1.0F),
                    VertexSorting.DISTANCE_TO_ORIGIN);
            RenderSystem.setShader(() -> drawShader);
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();

            Matrix4f identity = new Matrix4f();
            for (Rect rect : rects) {
                if (!isFinite(rect)) continue;
                BufferBuilder buffer;
                if (fallback) {
                    // 退路：原版 position_color，纯黑。
                    buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
                    buffer.addVertex(identity, rect.u0(), rect.v0(), 0.0F).setColor(0, 0, 0, 255);
                    buffer.addVertex(identity, rect.u0(), rect.v1(), 0.0F).setColor(0, 0, 0, 255);
                    buffer.addVertex(identity, rect.u1(), rect.v1(), 0.0F).setColor(0, 0, 0, 255);
                    buffer.addVertex(identity, rect.u1(), rect.v0(), 0.0F).setColor(0, 0, 0, 255);
                } else {
                    // 自定义着色器：纯黑、不采样、不需要任何 uniform（ProjMat 由管线自动写入）。
                    buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
                    buffer.addVertex(identity, rect.u0(), rect.v0(), 0.0F).setUv(0.0F, 0.0F);
                    buffer.addVertex(identity, rect.u0(), rect.v1(), 0.0F).setUv(0.0F, 1.0F);
                    buffer.addVertex(identity, rect.u1(), rect.v1(), 0.0F).setUv(1.0F, 1.0F);
                    buffer.addVertex(identity, rect.u1(), rect.v0(), 0.0F).setUv(1.0F, 0.0F);
                }
                BufferUploader.drawWithShader(buffer.build());
            }
        } catch (Throwable t) {
            HallMod.LOGGER.error("[Null] 屏幕黑块绘制失败", t);
        } finally {
            RenderSystem.setProjectionMatrix(savedProjection, savedSorting);
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            RenderSystem.defaultBlendFunc();
        }
    }

    /** 矩形是否可安全写进顶点缓冲：四个分量都有限且落在 [0,1] 内。 */
    private static boolean isFinite(Rect rect) {
        return Float.isFinite(rect.u0()) && Float.isFinite(rect.v0())
                && Float.isFinite(rect.u1()) && Float.isFinite(rect.v1())
                && rect.u0() >= 0.0F && rect.v0() >= 0.0F
                && rect.u1() <= 1.0F && rect.v1() <= 1.0F
                && rect.u1() > rect.u0() && rect.v1() > rect.v0();
    }

    // ══════════════════════════════════════════════════════════════
    // 数据
    // ══════════════════════════════════════════════════════════════

    /** 本帧登记的一项：遮挡用的世界包围盒 + 已经算好的屏幕矩形（扫描兜底时为空）。 */
    private record Pending(AABB box, boolean fromRenderer, float[] rect) {
    }

    /** 归一化屏幕矩形。 */
    private record Rect(float u0, float v0, float u1, float v1) {
    }
}
