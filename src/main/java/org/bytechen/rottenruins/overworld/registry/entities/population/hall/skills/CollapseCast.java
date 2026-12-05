package org.bytechen.rottenruins.overworld.registry.entities.population.hall.skills;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.bytechen.rottenruins.api.anomaly.AnomalyDamageSource;
import org.bytechen.rottenruins.content.anomaly.HallAnomalyAttacks;
import org.bytechen.rottenruins.overworld.difficulty.HallDifficultyAttributes;
import org.bytechen.rottenruins.utils.entity.SetHealthDieUnti;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

/**
 * 坍缩技能的通用施放器：冷却 → 起手（可跟随本体）→ 爆发 → 维持期持续真伤 → 收尾。
 *
 * <p><b>外观唯一</b>：所有生物都用 {@link CollapseEntity.CollapseType#WHITE_NOVA}
 * （末地烛汇聚 → 白色填充二十面体 + 白色粗边 → 膨胀淡出）。差异只由 {@link Settings} 里的数值与
 * {@link #follow()} 的开关决定 —— 想换观感请改渲染器，不要给单个生物分叉造型。</p>
 *
 * <p>典型接线（实体侧三行）：
 * <pre>{@code
 * private final CollapseCast collapse = new CollapseCast(this,
 *         CollapseCast.settings(6.0F, 80, 80, 20, 300).burst(45.0F, 1.6F, 0.35F, 40).tick(2.0F),
 *         this::canHitWithRangeAttack);
 * // serverTick()：collapse.tick()；条件满足时 collapse.tryCast() / tryCast(锚点)
 * // tick() 的 super.tick() 之后：collapse.follow()
 * }</pre>
 *
 * <p>伤害口径：爆发走 {@link AnomalyDamageSource}（护甲/抗性不参与）并清无敌帧；
 * 维持期每 tick 走 {@link SetHealthDieUnti#damage}（真伤 + 创造豁免 + 连续受击）。
 * 两者的目标过滤都由构造时传入的 {@link Predicate} 决定（一般直接传实体自己的范围攻击过滤）。</p>
 *
 * <p>状态全在服务端：客户端不需要同步任何东西，体积本身由 {@link CollapseEntity} 的同步字段驱动。</p>
 */
public final class CollapseCast {

    /** 全部可调数值。造完不再改（半径会喂给实体，运行中改会视觉跳变）。 */
    public static final class Settings {
        private final float radius;
        private final int spawnTicks;
        private final int maintainTicks;
        private final int endTicks;
        private final int cooldownTicks;

        private float burstMultiplier;
        private float burstKnockback;
        private float burstKnockbackUp;
        private int burstSlowTicks;
        private float tickDamage;
        private boolean followCaster = true;
        private boolean chargeSound = true;

        private Settings(float radius, int spawnTicks, int maintainTicks, int endTicks, int cooldownTicks) {
            this.radius = Math.max(0.5F, radius);
            this.spawnTicks = Math.max(1, spawnTicks);
            this.maintainTicks = Math.max(0, maintainTicks);
            this.endTicks = Math.max(1, endTicks);
            this.cooldownTicks = Math.max(0, cooldownTicks);
        }

        /**
         * 爆发那一 tick：伤害倍率 / 水平击退 / 抬升 / 缓慢时长（tick）。
         * <p>倍率乘在 {@code HallDifficultyAttributes.effectiveAttackDamage} 上（与近战同一口径），
         * 填 0 表示爆发不造成伤害、只有控制与视觉。</p>
         */
        public Settings burst(float damageMultiplier, float knockback, float knockbackUp, int slowTicks) {
            this.burstMultiplier = Math.max(0.0F, damageMultiplier);
            this.burstKnockback = Math.max(0.0F, knockback);
            this.burstKnockbackUp = Math.max(0.0F, knockbackUp);
            this.burstSlowTicks = Math.max(0, slowTicks);
            return this;
        }

        /** 维持期每 tick 的真伤（走 {@link SetHealthDieUnti#damage}）。填 0 表示维持段不造成伤害。 */
        public Settings tick(float damage) {
            this.tickDamage = Math.max(0.0F, damage);
            return this;
        }

        /** 起手期间体积是否跟着本体走（默认 true）。 */
        public Settings follow(boolean follow) {
            this.followCaster = follow;
            return this;
        }

        /** 起手是否播蓄力音（小体型单位建议关掉，免得一片同时起手时糊成噪音）。 */
        public Settings chargeSound(boolean play) {
            this.chargeSound = play;
            return this;
        }
    }

    public static Settings settings(float radius, int spawnTicks, int maintainTicks, int endTicks, int cooldownTicks) {
        return new Settings(radius, spawnTicks, maintainTicks, endTicks, cooldownTicks);
    }

    private final LivingEntity caster;
    private final Settings settings;
    private final Predicate<LivingEntity> filter;

    private int cooldown;
    private int burstTimer;
    private int maintainTimer;
    @Nullable
    private Vec3 center;
    @Nullable
    private CollapseEntity volume;

    /**
     * @param caster 召唤者（伤害归因与跟随都以它为准）
     * @param filter 目标过滤（创造 / 旁观 / 同阵营由调用方决定，一般传 {@code this::canHitWithRangeAttack}）
     */
    public CollapseCast(LivingEntity caster, Settings settings, Predicate<LivingEntity> filter) {
        this.caster = caster;
        this.settings = settings;
        this.filter = filter;
    }

    public boolean isCasting() {
        return burstTimer > 0 || maintainTimer > 0;
    }

    public boolean isReady() {
        return cooldown <= 0 && !isCasting();
    }

    /** 在自己脚下起手。返回 false 表示冷却中 / 正在施放 / 当前端不是服务端。 */
    public boolean tryCast() {
        return tryCast(caster.position());
    }

    /** 在指定锚点起手（末影人用瞬移起点、骷髅用命中点）。 */
    public boolean tryCast(Vec3 anchor) {
        if (cooldown > 0 || isCasting() || caster.isRemoved() || !caster.isAlive()) {
            return false;
        }
        if (!(caster.level() instanceof ServerLevel level)) {
            return false;
        }
        this.center = anchor;
        this.burstTimer = settings.spawnTicks;
        this.cooldown = settings.cooldownTicks;

        discardVolume();
        if (settings.chargeSound) {
            level.playSound(null, anchor.x, anchor.y, anchor.z,
                    SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.HOSTILE, 1.2F, 0.7F);
        }
        CollapseEntity spawned = CollapseEntity.spawn(level, anchor,
                CollapseEntity.CollapseType.WHITE_NOVA,
                settings.spawnTicks, settings.maintainTicks, settings.endTicks,
                0xFFFFFF, 0xFFFFFF, settings.radius, caster, null);
        // spawn 的 callbackRadius 参数不影响几何：几何满径必须显式写进去。
        spawned.setRadius(settings.radius);
        this.volume = spawned;
        return true;
    }

    /** 每 tick 推进（服务端）。召唤者死亡/移除时自动收尾。 */
    public void tick() {
        if (cooldown > 0) {
            cooldown--;
        }
        if (caster.isRemoved() || !caster.isAlive()) {
            cancel();
            return;
        }
        if (burstTimer > 0 && --burstTimer == 0) {
            burst();
        }
        if (maintainTimer > 0) {
            maintainTick();
        }
    }

    /**
     * 起手期间让体积跟着本体走。
     * <p>必须在实体 {@code tick()} 的 {@code super.tick()} <b>之后</b>调用：位移在那一层结算，
     * 提前刷位置会让体积永远落后一 tick（客户端的平滑由渲染侧的 partialTick 插值补）。</p>
     */
    public void follow() {
        if (!settings.followCaster || burstTimer <= 0) {
            return;
        }
        this.center = caster.position();
        if (volume == null) {
            return;
        }
        if (volume.isRemoved()) {
            volume = null;
            return;
        }
        volume.setPos(caster.getX(), caster.getY(), caster.getZ());
    }

    /** 中断：假死 / 死亡 / 换阶段时调用，体积一起收掉。 */
    public void cancel() {
        burstTimer = 0;
        maintainTimer = 0;
        center = null;
        discardVolume();
    }

    // ── internal ─────────────────────────────────────────────

    private void burst() {
        Vec3 anchor = center;
        if (anchor == null) {
            return;
        }
        if (settings.burstMultiplier > 0.0F && caster.level() instanceof ServerLevel level) {
            float damage = HallDifficultyAttributes.effectiveAttackDamage(caster, 10.0F)
                    * settings.burstMultiplier;
            DamageSource source = new AnomalyDamageSource(
                    caster.damageSources().indirectMagic(caster, caster),
                    caster.getUUID(), HallAnomalyAttacks.COLD_HEAVY);
            for (LivingEntity victim : targets(level, anchor)) {
                victim.invulnerableTime = 0;
                victim.hurt(source, damage);
                if (settings.burstSlowTicks > 0) {
                    victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                            settings.burstSlowTicks, 1));
                }
                if (settings.burstKnockback > 0.0F || settings.burstKnockbackUp > 0.0F) {
                    push(victim, anchor);
                }
            }
        }
        // 维持段只在有持续伤害时需要中心；没有持续伤害就到此为止
        this.maintainTimer = settings.tickDamage > 0.0F ? settings.maintainTicks : 0;
        if (maintainTimer <= 0) {
            this.center = null;
        }
    }

    private void maintainTick() {
        Vec3 anchor = center;
        if (--maintainTimer <= 0) {
            maintainTimer = 0;
            center = null;
        }
        if (anchor == null || settings.tickDamage <= 0.0F) {
            return;
        }
        if (!(caster.level() instanceof ServerLevel level)) {
            return;
        }
        for (LivingEntity victim : targets(level, anchor)) {
            SetHealthDieUnti.damage(victim, caster, settings.tickDamage);
        }
    }

    /** 中心 {@code radius} 格内的合法目标（距离按碰撞箱最近点算，大体型不会被"中心在外"漏掉）。 */
    private java.util.List<LivingEntity> targets(ServerLevel level, Vec3 anchor) {
        AABB box = new AABB(anchor, anchor).inflate(settings.radius);
        double radiusSqr = (double) settings.radius * settings.radius;
        java.util.List<LivingEntity> found = level.getEntitiesOfClass(LivingEntity.class, box, filter);
        found.removeIf(victim -> victim.getBoundingBox().distanceToSqr(anchor) > radiusSqr);
        return found;
    }

    /** 冲击波推人：从中心向外的水平方向 + 一点抬升（目标压在中心上时退回 +Z）。 */
    private void push(LivingEntity victim, Vec3 anchor) {
        double dx = victim.getX() - anchor.x;
        double dz = victim.getZ() - anchor.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        if (horizontal < 1.0E-4D) {
            dx = 0.0D;
            dz = 1.0D;
        } else {
            dx /= horizontal;
            dz /= horizontal;
        }
        victim.knockback(settings.burstKnockback, dx, dz);
        victim.push(0.0D, settings.burstKnockbackUp, 0.0D);
    }

    private void discardVolume() {
        if (volume != null) {
            volume.discard();
            volume = null;
        }
    }
}
