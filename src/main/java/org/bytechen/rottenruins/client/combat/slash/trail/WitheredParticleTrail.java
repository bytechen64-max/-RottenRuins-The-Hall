package org.bytechen.rottenruins.client.combat.slash.trail;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.bytechen.rottenruins.api.combat.slash.SlashTrail;
import org.bytechen.rottenruins.client.rend.glint.ShaderPackDetector;
import org.bytechen.rottenruins.content.combat.slash.withered.WitheredBladeSlash;
import java.util.List;

/**
 * 凋零之刃的<b>粒子刀光</b>：不画网格刀光，改用凋零／灵魂粒子沿切割弧线逐帧铺出轨迹。
 *
 * <h3>为什么挂在这里</h3>
 * <p>{@link SlashTrailRenderers} 是给了 key 就能自注册的客户端扩展点：武器在自己的
 * {@link SlashTrail} 里填 {@link WitheredBladeSlash#PARTICLE_TRAIL}，通用刀光管线就会按
 * 起手／出刀／收招的进度逐帧回调这里，并把 {@code front/tail/alpha} 一并算好。
 * 内置网格刀光在 {@code TrackedSlashTrails.prepare} 里检测到同 key 已有渲染器就会让位，
 * 所以两套表现不会叠在一起。</p>
 *
 * <h3>几何</h3>
 * <p>与命中体积同源：起点是玩家眼睛位置，弧面张在 {@code forward}（出刀时的视线）与
 * {@code direction}（这一刀的切割方向）构成的平面上，角度范围 {@code ±arcDegrees/2}，
 * 半径从 {@code radius - width} 到 {@code radius}（两者都写在 {@link SlashTrail} 里）。</p>
 *
 * <h3>观感</h3>
 * <p>刀口用蓝色灵魂火＋灵魂粒子拉出一条亮线，身后用幽匿灵魂与少量黑烟把它拖成一道渐隐的弧。
 * 颗粒刻意做<b>薄而稀</b>：刀光长在第一人称正前方，铺得太厚会直接糊住视野，
 * 所以第一人称还会再降一档密度。</p>
 *
 * <p>粒子只是表现：伤害、冷却、命中判定全部仍在服务端，这里不发包也不改状态。</p>
 */
@Mod.EventBusSubscriber(modid = "rotten_ruins", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class WitheredParticleTrail {
    /** 刀口每秒钟的粒子预算，按帧时长归一，高／低帧率观感一致。 */
    /** 刀身（弧面内部）每秒钟的粒子预算。 */
    /** 第一人称再降一档：粒子就长在自己眼睛前面，铺满会挡住准星与怪。 */
    /** 刀口的角度抖动（弧度）：让刃线有厚度，而不是一条像素级的线。 */
    /** 粒子沿切割法线的厚度（格）：越薄越像一道刃，越厚越像一团烟。 */
    /** 刀身覆盖的范围：从当前刀口往回退多少比例的扫掠角。 */
    /** 单帧最多补多少颗，防止卡顿时一次性灌爆粒子表。 */
    /** 超过这个距离（格）的旁观者不再铺粒子，玩家自己永远是 0。 */
    private static final double CULL_DISTANCE_SQR = 48D * 48D;

    private WitheredParticleTrail() {}

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> SlashTrailRenderers.register(WitheredBladeSlash.PARTICLE_TRAIL, WitheredParticleTrail::draw));
    }

    private static void draw(SlashTrailRenderers.Frame frame, PoseStack poses, MultiBufferSource buffers) {
        Minecraft minecraft = Minecraft.getInstance();
        Level level = minecraft.level;
        AbstractClientPlayer player = frame.player();
        if (level == null || ShaderPackDetector.isShadowPass()) return;
        if (minecraft.player != null && player.distanceToSqr(minecraft.player) > CULL_DISTANCE_SQR) return;
        // 收招阶段（alpha 开始衰减）不再补粒子：留下的是上一帧已经发出的烟。
        if (frame.alpha() < 1F) return;
        if (frame.active().vanilla()) {
            drawSampled(minecraft, level, player);
            return;
        }
        float scale = minecraft.player == player && minecraft.options.getCameraType().isFirstPerson()
                ? 0.6F : 1F;

        var visual = frame.active().visual();
        Vec3 forward = visual.forward();
        Vec3 side = visual.direction().subtract(forward.scale(visual.direction().dot(forward)));
        if (side.lengthSqr() < 1.0e-8D) return;
        side = side.normalize();
        Vec3 normal = forward.cross(side).normalize();
        Vec3 origin = player.getEyePosition(frame.partialTick());

        SlashTrail trail = visual.trail();
        double outer = Math.max(1.2D, trail.radius());
        double inner = Math.max(0.8D, outer - trail.width());
        double halfArc = Math.toRadians(visual.arcDegrees()) * 0.5D;
        double frontAngle = -halfArc + 2D * halfArc * frame.front();
        double bodyStart = frontAngle - 2D * halfArc * 0.42D * frame.front();
        RandomSource random = level.random;
        double delta = Math.min(0.1D, Math.max(0.001D, minecraft.getDeltaFrameTime()));

        int edge = budget(130F * scale, delta, random);
        for (int i = 0; i < edge; i++) {
            double angle = frontAngle + (random.nextDouble() * 2D - 1D) * 0.075D;
            double radius = lerp(inner, outer, random.nextDouble());
            spawn(level, edgeParticle(random), point(origin, forward, side, normal, angle, radius, random),
                    tangent(forward, side, angle).scale(0.028D + random.nextDouble() * 0.022D), 0.006D);
        }
        // 刀尖：只在少数帧点一颗更亮的灵魂火，标出"现在砍到哪"，不参与堆密度。
        if (random.nextFloat() < 0.4F) {
            Vec3 tip = point(origin, forward, side, normal, frontAngle, outer, random);
            spawn(level, ParticleTypes.SOUL_FIRE_FLAME, tip,
                    tangent(forward, side, frontAngle).scale(0.05D), 0.008D);
        }
        int body = frontAngle - bodyStart > 1.0e-3D ? budget(45F * scale, delta, random) : 0;
        for (int i = 0; i < body; i++) {
            double angle = lerp(bodyStart, frontAngle, random.nextDouble());
            double radius = lerp(inner, outer, random.nextDouble());
            spawn(level, bodyParticle(random), point(origin, forward, side, normal, angle, radius, random),
                    normal.scale((random.nextDouble() - 0.5D) * 0.02D), 0.003D);
        }
    }

    /**
     * 原版攻击模式：粒子沿原版挥手动画下真实物品锚点的采样历史铺设，
     * 几何形状只来自原版渲染矩阵，不再按 {@code SlashSpec} 的扇形参数推算弧线。
     */
    private static void drawSampled(Minecraft minecraft, Level level, AbstractClientPlayer player) {
        boolean first = minecraft.player == player && minecraft.options.getCameraType().isFirstPerson();
        List<org.bytechen.rottenruins.client.combat.slash.trail.anchors.TrackedSlashTrails.WorldSample> samples =
                org.bytechen.rottenruins.client.combat.slash.trail.anchors.TrackedSlashTrails.worldSamples(player, first);
        if (samples.isEmpty()) return;
        var newest = samples.get(samples.size() - 1);
        List<Vec3> points = newest.points();
        if (points.size() < 2) return;
        List<Vec3> previous = samples.size() > 1 ? samples.get(samples.size() - 2).points() : null;
        Vec3 sweep = Vec3.ZERO;
        if (previous != null && previous.size() == points.size()) {
            sweep = points.get(points.size() - 1).subtract(previous.get(previous.size() - 1));
        }
        Vec3 direction = sweep.lengthSqr() > 1.0e-10D ? sweep.normalize() : Vec3.ZERO;
        float scale = first ? 0.6F : 1F;
        RandomSource random = level.random;
        double delta = Math.min(0.1D, Math.max(0.001D, minecraft.getDeltaFrameTime()));

        int edge = budget(130F * scale, delta, random);
        for (int i = 0; i < edge; i++) {
            Vec3 point = along(points, random).add(
                    (random.nextDouble() - 0.5D) * 0.04D,
                    (random.nextDouble() - 0.5D) * 0.04D,
                    (random.nextDouble() - 0.5D) * 0.04D);
            spawn(level, edgeParticle(random), point, direction.scale(0.028D + random.nextDouble() * 0.022D), 0.006D);
        }
        if (random.nextFloat() < 0.4F) {
            spawn(level, ParticleTypes.SOUL_FIRE_FLAME, points.get(points.size() - 1), direction.scale(0.05D), 0.008D);
        }
        int body = budget(45F * scale, delta, random);
        int oldest = Math.max(0, samples.size() - 4);
        for (int i = 0; i < body; i++) {
            var sample = samples.get(oldest + random.nextInt(samples.size() - oldest));
            if (sample.points().size() < 2) continue;
            Vec3 point = along(sample.points(), random).add(
                    (random.nextDouble() - 0.5D) * 0.05D,
                    (random.nextDouble() - 0.5D) * 0.05D,
                    (random.nextDouble() - 0.5D) * 0.05D);
            spawn(level, bodyParticle(random), point,
                    direction.scale((random.nextDouble() - 0.5D) * 0.01D), 0.003D);
        }
    }

    private static Vec3 along(List<Vec3> points, RandomSource random) {
        int segment = random.nextInt(points.size() - 1);
        return points.get(segment).lerp(points.get(segment + 1), random.nextDouble());
    }

    /** 弧面上的一点：{@code forward·cosθ + side·sinθ}，与命中体积用的是同一套参数化。 */
    private static Vec3 point(Vec3 origin, Vec3 forward, Vec3 side, Vec3 normal, double angle, double radius,
                              RandomSource random) {
        Vec3 direction = forward.scale(Math.cos(angle)).add(side.scale(Math.sin(angle)));
        return origin.add(direction.scale(radius))
                .add(normal.scale((random.nextDouble() * 2D - 1D) * 0.1D))
                .add(0D, (random.nextDouble() * 2D - 1D) * 0.035D, 0D);
    }

    /** 扫掠切线：粒子顺着刃口飞出去的方向。 */
    private static Vec3 tangent(Vec3 forward, Vec3 side, double angle) {
        return forward.scale(-Math.sin(angle)).add(side.scale(Math.cos(angle)));
    }

    private static void spawn(Level level, ParticleOptions particle, Vec3 position, Vec3 velocity, double lift) {
        level.addParticle(particle, position.x, position.y, position.z,
                velocity.x, velocity.y + lift, velocity.z);
    }

    /** 刀口：蓝色灵魂火打底，灵魂粒子勾边，黑烟只留一成做暗角。 */
    private static ParticleOptions edgeParticle(RandomSource random) {
        float roll = random.nextFloat();
        if (roll < 0.6F) return ParticleTypes.SOUL_FIRE_FLAME;
        if (roll < 0.9F) return ParticleTypes.SOUL;
        return ParticleTypes.SMOKE;
    }

    /** 刀身：幽匿灵魂为主（小而半透明，不糊视野），黑烟只占四分之一。 */
    private static ParticleOptions bodyParticle(RandomSource random) {
        return random.nextFloat() < 0.25F ? ParticleTypes.SMOKE : ParticleTypes.SCULK_SOUL;
    }

    /**
     * 按帧时长换算这一帧该发几颗，小数部分用随机取整补齐。
     *
     * <p>低预算时（第一人称、高帧率）如果直接四舍五入会变成 0，刀光会断成一节一节；
     * 随机取整让期望密度稳定在目标值上，也不需要在渲染线程里存状态。</p>
     */
    private static int budget(float perSecond, double delta, RandomSource random) {
        float expected = Math.min(8, Math.max(0F, perSecond * (float) delta));
        int whole = (int) expected;
        return whole + (random.nextFloat() < expected - whole ? 1 : 0);
    }

    private static double lerp(double from, double to, double t) { return from + (to - from) * t; }
}
