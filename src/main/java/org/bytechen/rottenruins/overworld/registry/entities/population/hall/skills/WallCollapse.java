package org.bytechen.rottenruins.overworld.registry.entities.population.hall.skills;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.bytechen.rottenruins.api.infection.IInfectedEntity;
import org.bytechen.rottenruins.overworld.difficulty.HallDifficultyAttributes;
import org.jetbrains.annotations.Nullable;

/**
 * 王庭城墙的塌缩技能：在目标脚下（或指定锚点）展开 WHITE_NOVA 星核，出场 20 tick、
 * 持续 120 tick，展开后每 10 tick 对范围内非王庭、非创造/旁观生物造成一次伤害并附加缓慢。
 * 塌缩期间本体站桩，范围内敌人被按在原地；冷却 600 tick。
 */
public final class WallCollapse {
    /** 与目标保持的触发距离（格）。 */
    public static final double TRIGGER_RANGE = 6.0D;
    private static final int GROW_TICKS = 20;
    private static final int DURATION_TICKS = 120;
    private static final int COOLDOWN_TICKS = 600;
    private static final int VOLUMES_PER_CHUNK = 2;
    private static final int PULSE_INTERVAL = 10;
    private static final float BASE_DAMAGE = 12.0F;

    private final LivingEntity caster;
    private int cooldown;
    private int collapseTicks;
    private int collapsePulse;
    private float radius = 1.6F;
    @Nullable private Vec3 center;
    @Nullable private CollapseEntity volume;

    public WallCollapse(LivingEntity caster) {
        this.caster = caster;
    }

    public boolean isCasting() {
        return collapseTicks > 0;
    }

    public boolean isReady() {
        return cooldown <= 0 && !isCasting();
    }

    /** 以施法者当前目标脚下为中心起手；没有存活目标时退化为本体脚下。 */
    public boolean tryCast() {
        LivingEntity target = caster instanceof Mob mob ? mob.getTarget() : null;
        Vec3 anchor = target != null && target.isAlive() ? target.position() : caster.position();
        return tryCast(anchor);
    }

    /** 在指定锚点起手（例如重弹在目标脚下），锚点固定不跟随本体。 */
    public boolean tryCast(Vec3 anchor) {
        if (!isReady() || caster.isRemoved() || !caster.isAlive()) {
            return false;
        }
        if (!(caster.level() instanceof ServerLevel server)) {
            return false;
        }
        this.cooldown = COOLDOWN_TICKS;
        if (countVolumes(server, anchor) >= VOLUMES_PER_CHUNK) {
            return true;
        }
        this.center = anchor;
        this.radius = CollapseEntity.summonRadiusFor(caster, 1.2F);
        CollapseEntity spawned = CollapseEntity.spawn(server, anchor,
                CollapseEntity.CollapseType.WHITE_NOVA, GROW_TICKS,
                Math.max(20, DURATION_TICKS - GROW_TICKS - 12), 12,
                0xFFFFFF, 0xFFFFFF, radius, caster, null);
        spawned.setRadius(radius);
        this.volume = spawned;
        this.collapseTicks = DURATION_TICKS;
        this.collapsePulse = 0;
        caster.playSound(SoundEvents.WARDEN_SONIC_BOOM, 1.2F, 0.7F);
        return true;
    }

    /** 每 tick 推进（服务端）。 */
    public void tick() {
        if (cooldown > 0) {
            cooldown--;
        }
        if (collapseTicks > 0) {
            collapseTicks--;
            holdSelf();
            if (volume != null) {
                if (volume.isRemoved()) {
                    volume = null;
                    collapseTicks = 0;
                } else {
                    holdVictims();
                    if (collapseTicks <= DURATION_TICKS - GROW_TICKS
                            && ++collapsePulse >= PULSE_INTERVAL) {
                        collapsePulse = 0;
                        pulseDamage();
                    }
                }
            }
            if (collapseTicks == 0) {
                discardVolume();
            }
        }
    }

    /** 中断（假死等）：收掉领域。 */
    public void cancel() {
        collapseTicks = 0;
        collapsePulse = 0;
        center = null;
        discardVolume();
    }

    private void holdSelf() {
        if (caster instanceof Mob mob) {
            mob.getNavigation().stop();
        }
        Vec3 motion = caster.getDeltaMovement();
        caster.setDeltaMovement(0.0D, motion.y, 0.0D);
        caster.hurtMarked = true;
    }

    private void holdVictims() {
        Vec3 anchor = center;
        if (anchor == null) {
            return;
        }
        Vec3 point = anchor.add(0.0D, 0.05D, 0.0D);
        AABB box = new AABB(point, point).inflate(radius + 0.5D);
        double radiusSqr = (double) radius * radius;
        for (LivingEntity victim : caster.level().getEntitiesOfClass(LivingEntity.class, box, this::isVictim)) {
            if (victim.getBoundingBox().distanceToSqr(point) > radiusSqr) {
                continue;
            }
            victim.setDeltaMovement(Vec3.ZERO);
            victim.fallDistance = 0.0F;
            if (victim instanceof Mob mob) {
                mob.getNavigation().stop();
                mob.getMoveControl().setWantedPosition(victim.getX(), victim.getY(), victim.getZ(), 0.0D);
            }
        }
    }

    private void pulseDamage() {
        Vec3 anchor = center;
        if (anchor == null || !(caster.level() instanceof ServerLevel server)) {
            return;
        }
        AABB box = new AABB(anchor, anchor).inflate(radius);
        float damage = HallDifficultyAttributes.effectiveAttackDamage(caster, BASE_DAMAGE);
        double radiusSqr = (double) radius * radius;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, box, this::isVictim)) {
            if (victim.getBoundingBox().distanceToSqr(anchor) > radiusSqr) {
                continue;
            }
            victim.invulnerableTime = 0;
            victim.hurt(caster.damageSources().indirectMagic(caster, caster), damage);
            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2));
        }
        server.sendParticles(ParticleTypes.SONIC_BOOM, anchor.x, anchor.y + 0.4D, anchor.z, 1, 0, 0, 0, 0);
    }

    private boolean isVictim(LivingEntity entity) {
        if (!entity.isAlive() || entity == caster) {
            return false;
        }
        if (entity instanceof IInfectedEntity) {
            return false;
        }
        if (entity instanceof Player player) {
            return !player.isCreative() && !player.isSpectator();
        }
        return true;
    }

    private int countVolumes(ServerLevel server, Vec3 anchor) {
        ChunkPos chunk = new ChunkPos(BlockPos.containing(anchor));
        AABB box = new AABB(chunk.getMinBlockX(), caster.level().getMinBuildHeight(), chunk.getMinBlockZ(),
                chunk.getMaxBlockX() + 1, caster.level().getMaxBuildHeight(), chunk.getMaxBlockZ() + 1);
        int count = 0;
        for (CollapseEntity volume : server.getEntitiesOfClass(CollapseEntity.class, box)) {
            if (volume.getCollapseType() == CollapseEntity.CollapseType.WHITE_NOVA) {
                count++;
            }
        }
        return count;
    }

    private void discardVolume() {
        if (volume != null) {
            volume.discard();
            volume = null;
        }
    }
}
