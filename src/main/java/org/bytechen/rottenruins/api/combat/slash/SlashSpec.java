package org.bytechen.rottenruins.api.combat.slash;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import java.util.List;
import java.util.Objects;

/**
 * Immutable per-swing snapshot. Obtain one through builder(), optionally per pose/player.
 *
 * <p>命中体积按 {@link SlashShape} 分成扫掠扇形与直线突刺两种；{@code impacts} 描述一次挥砍里的多个结算窗口，
 * {@code planeOffset} 把整个体积沿切割平面法线平移，{@code launch} 给命中的目标一个竖直初速，
 * {@code element/elementCharge} 声明命中附着。</p>
 */
public record SlashSpec(double reach, double innerReach, double arcDegrees, double halfThickness,
                        int cooldownTicks, int animationTicks, List<SlashImpact> impacts, int comboResetTicks,
                        float damageMultiplier, float knockback, float launch, int maxTargets, int durabilityCost,
                        boolean hitAllies, boolean requireLineOfSight, List<SlashPose> poses,
                        SlashShape shape, double thrustRadius, double planeOffset,
                        SlashElement element, int elementCharge,
                        SoundEvent swingSound, SoundEvent hitSound, float volume, float pitch, SlashTrail trail) {
    private static final int MAX_IMPACTS = 8;

    public SlashSpec {
        poses = List.copyOf(poses);
        impacts = List.copyOf(impacts);
        Objects.requireNonNull(trail);
        Objects.requireNonNull(shape);
        Objects.requireNonNull(element);
        SlashElement effectiveElement = elementCharge > 0 ? element : SlashElement.NONE;
        if (!Double.isFinite(reach + innerReach + arcDegrees + halfThickness) || reach <= 0 || reach > 32
                || innerReach < 0 || innerReach >= reach || arcDegrees <= 0 || arcDegrees > 360
                || halfThickness <= 0 || halfThickness > 16 || cooldownTicks < 1 || cooldownTicks > 12000
                || animationTicks < 2 || animationTicks > 200 || comboResetTicks < 1 || comboResetTicks > 12000
                || !Float.isFinite(damageMultiplier + knockback + launch + volume + pitch) || damageMultiplier < 0
                || knockback < 0 || knockback > 10 || launch < 0 || launch > 4
                || volume < 0 || volume > 16 || pitch <= 0 || pitch > 4
                || maxTargets < 1 || maxTargets > 128 || durabilityCost < 0 || durabilityCost > 100
                || !Double.isFinite(thrustRadius + planeOffset) || thrustRadius <= 0 || thrustRadius > 2
                || Math.abs(planeOffset) > reach || elementCharge < 0 || elementCharge > 10
                || poses.isEmpty() || poses.size() > 32) throw new IllegalArgumentException("Invalid slash specification");
        if (impacts.isEmpty() || impacts.size() > MAX_IMPACTS) throw new IllegalArgumentException("Invalid slash impact count");
        float previous = 0;
        for (SlashImpact impact : impacts) {
            Objects.requireNonNull(impact);
            if (impact.progress() <= previous) throw new IllegalArgumentException("Slash impacts must advance in progress");
            previous = impact.progress();
        }
        // elementCharge 在没有要素时无意义，统一收敛成 NONE + 0，避免回调里再判断一次。
        if (effectiveElement == SlashElement.NONE && elementCharge != 0) {
            throw new IllegalArgumentException("Element charge requires an element");
        }
    }

    public static Builder builder() { return new Builder(); }

    /** 第一段命中时刻，供只需要单一时间点的旧调用方使用。 */
    public float impactProgress() { return impacts.get(0).progress(); }

    /**
     * 是否在本段命中前清一次目标无敌帧。第一段沿用原版规则（目标刚受伤就不吃这一刀），
     * 后续段与目标 20 tick 无敌窗口冲突，必须清掉才连得上。
     */
    public boolean clearsInvulnerability(int impactIndex) { return impactIndex > 0; }

    public static final class Builder {
        private double reach = 3, inner = 0, angle = 116, thickness = 0.9;
        private int cooldown = 12, animation = 10, reset = 30, targets = 16, durability = 1;
        private float damage = 1, knockback = 0.3F, launch = 0, volume = 0.8F, pitch = 1;
        private int elementCharge = 0;
        private SlashElement element = SlashElement.NONE;
        private SlashShape shape = SlashShape.ARC;
        private double thrustRadius = 0.5, planeOffset = 0;
        private List<SlashImpact> impacts = List.of(SlashImpact.of(0.47F));
        private boolean allies, sight = true;
        private List<SlashPose> poses = List.of(SlashPose.values());
        private SoundEvent swing = SoundEvents.PLAYER_ATTACK_SWEEP, hit = SoundEvents.PLAYER_ATTACK_STRONG;
        private SlashTrail trail = SlashTrail.DISABLED;
        public Builder range(double reach, double inner, double angle, double halfThickness) {
            this.reach = reach; this.inner = inner; this.angle = angle; this.thickness = halfThickness; return this;
        }
        /** 单段命中窗口：沿用原来的“一个时间点”写法。 */
        public Builder timing(int cooldown, int animation, float impactProgress) {
            this.cooldown = cooldown; this.animation = animation;
            this.impacts = List.of(SlashImpact.of(impactProgress)); return this;
        }
        /** 多段命中窗口；传入空列表等价于沿用 {@link #timing} 的单段。 */
        public Builder impacts(SlashImpact... value) {
            if (value != null && value.length > 0) this.impacts = List.of(value);
            return this;
        }
        public Builder combo(int resetTicks, SlashPose... poses) { reset = resetTicks; this.poses = List.of(poses); return this; }
        public Builder damage(float multiplier, float knockback, int maxTargets, int durabilityCost) {
            damage = multiplier; this.knockback = knockback; targets = maxTargets; durability = durabilityCost; return this;
        }
        /** 竖直发力：命中后目标的 y 速度至少提升到该值，用于挑空。 */
        public Builder launch(float value) { launch = value; return this; }
        public Builder targeting(boolean allies, boolean lineOfSight) { this.allies = allies; sight = lineOfSight; return this; }
        /** 切割平面法线方向的体积平移；负值把体积压向脚边（下劈），正值抬向头部（上挑）。 */
        public Builder planeOffset(double value) { planeOffset = value; return this; }
        /** 直线突刺体积：横截面半径（格）。只影响 {@link SlashShape#THRUST}。 */
        public Builder thrust(double radius) { shape = SlashShape.THRUST; thrustRadius = radius; return this; }
        public Builder shape(SlashShape value) { shape = Objects.requireNonNull(value); return this; }
        public Builder element(SlashElement value, int charge) { element = value; elementCharge = charge; return this; }
        public Builder sounds(SoundEvent swing, SoundEvent hit, float volume, float pitch) { this.swing = swing; this.hit = hit; this.volume = volume; this.pitch = pitch; return this; }
        public Builder trail(SlashTrail trail) { this.trail = trail; return this; }
        public SlashSpec build() { return new SlashSpec(reach, inner, angle, thickness, cooldown, animation, impacts,
                reset, damage, knockback, launch, targets, durability, allies, sight, poses, shape, thrustRadius,
                planeOffset, element, elementCharge, swing, hit, volume, pitch, trail); }
    }
}
