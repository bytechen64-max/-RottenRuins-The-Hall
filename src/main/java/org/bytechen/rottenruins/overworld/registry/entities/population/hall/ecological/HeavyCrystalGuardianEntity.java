package org.bytechen.rottenruins.overworld.registry.entities.population.hall.ecological;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.bytechen.rottenruins.overworld.difficulty.HallDifficultyAttributes;
import org.bytechen.rottenruins.overworld.registry.EntityTypeRegistry;
import org.bytechen.rottenruins.overworld.registry.effect.customEffect.RegisterCustomEffect;
import org.bytechen.rottenruins.overworld.registry.effect.customEffect.CustomEffects;
import org.bytechen.rottenruins.overworld.registry.entities.base.AbstractRottenEntity;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.apostle.HearthstoneEntity;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.skills.CollapseEntity;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.skills.CrystalDomeEntity;
import org.bytechen.rottenruins.utils.entity.DamageImmunity;
import org.bytechen.rottenruins.api.anomaly.AnomalyType;
import org.bytechen.rottenruins.platform.forge.anomaly.AnomalyDamage;

import java.util.List;
import java.util.function.Consumer;

/** 重晶守护者：重击、横扫、召唤、玻璃穹顶、塌缩。 */
public class HeavyCrystalGuardianEntity extends BaseEcologicalEntity {

    private enum Action { NONE, COMMON, SLASH, SUMMON, DOME, COLLAPSE, SKILL_3 }

    public static final int COMMON_HIT_TICK = 20;
    public static final int COMMON_TICKS = 39;
    public static final int SLASH_HIT_TICK = 25;
    public static final int SLASH_TICKS = 36;
    public static final int SUMMON_HIT_TICK = 15;
    public static final int SUMMON_TICKS = 41;
    public static final int DOME_HIT_TICK = 35;
    public static final int DOME_TICKS = 141;
    public static final int COLLAPSE_TICKS = 60;
    public static final int COMMON_COOLDOWN = 60;
    public static final int SLASH_COOLDOWN = 90;
    public static final int SUMMON_COOLDOWN = 700;
    public static final int DOME_COOLDOWN = 400;
    public static final int COLLAPSE_COOLDOWN = 600;
    public static final int SKILL_3_HIT_TICK = 70;
    public static final int SKILL_3_TICKS = 80;
    public static final int SKILL_3_COOLDOWN = 800;
    public static final float SKILL_3_DAMAGE = 80.0F;
    public static final int BLAST_DELAY = 10;
    public static final float BLAST_DAMAGE = 10.0F;
    private int skill3Cooldown;
    private static final byte SKILL_3_IMPACT_EVENT = 65;
    private int blastTick = -1;
    public static final float COMMON_DAMAGE = 30.0F;
    public static final float SLASH_DAMAGE = 20.0F;

    private Action action = Action.NONE;
    private int actionTick;
    private int commonCooldown;
    private int slashCooldown;
    private int summonCooldown;
    private int domeCooldown;
    private int collapseCooldown;
    private boolean hitDone;

    public HeavyCrystalGuardianEntity(EntityType<? extends BaseEcologicalEntity> type, Level level,
                                      Consumer<AbstractRottenEntity> resources) {
        super(type, level);
        resources.accept(this);
        setHasWalkAnim(true);
        setWalkSpeed(0.28F);
        setRunSpeed(0.32F);
        setDoHurtDistance(4.0F);
        this.xpReward = 60;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 400.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.28D)
                .add(Attributes.ATTACK_DAMAGE, 20.0D)
                .add(Attributes.ARMOR, 16.0D)
                .add(Attributes.ARMOR_TOUGHNESS, 8.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.FOLLOW_RANGE, 40.0D);
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new HurtByTargetGoal(this) { @Override public void start() { super.start(); net.minecraft.world.entity.LivingEntity t = this.mob.getTarget(); if (t instanceof org.bytechen.rottenruins.api.infection.IInfectedEntity) this.mob.setTarget(null); } });
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
                target -> !(target instanceof org.bytechen.rottenruins.api.infection.IInfectedEntity)));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, net.minecraft.world.entity.Mob.class, 10, true, false,
                target -> !(target instanceof org.bytechen.rottenruins.api.infection.IInfectedEntity)));
        goalSelector.addGoal(0, new net.minecraft.world.entity.ai.goal.FloatGoal(this));
        goalSelector.addGoal(1, new net.minecraft.world.entity.ai.goal.MeleeAttackGoal(this, 1.0D, true));
        goalSelector.addGoal(4, new net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal(this, 1.0D));
        goalSelector.addGoal(5, new net.minecraft.world.entity.ai.goal.LookAtPlayerGoal(this, Player.class, 12.0F));
        goalSelector.addGoal(6, new net.minecraft.world.entity.ai.goal.RandomLookAroundGoal(this));
    }

    public boolean isLocked() {
        return action != Action.NONE;
    }

    @Override
    public void tick() {
        super.tick();
        freezeDuringAction();
        if (level().isClientSide()) {
            return;
        }
        if (commonCooldown > 0) commonCooldown--;
        if (slashCooldown > 0) slashCooldown--;
        if (summonCooldown > 0) summonCooldown--;
        if (domeCooldown > 0) domeCooldown--;
        if (collapseCooldown > 0) collapseCooldown--;
        if (skill3Cooldown > 0) skill3Cooldown--;

        if (action != Action.NONE) {
            tickAction();
            return;
        }
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) {
            return;
        }
        double distance = distanceToSqr(target);
        if (distance <= 9.0D && commonCooldown == 0) {
            start(Action.COMMON);
        } else if (distance <= 25.0D && slashCooldown == 0) {
            start(Action.SLASH);
        } else if (distance <= 64.0D && domeCooldown == 0) {
            start(Action.DOME);
        } else if (distance <= 49.0D && skill3Cooldown == 0) {
            start(Action.SKILL_3);
        } else if (distance <= 100.0D && summonCooldown == 0) {
            start(Action.SUMMON);
        } else if (distance <= 144.0D && collapseCooldown == 0) {
            start(Action.COLLAPSE);
        } else {
            getNavigation().moveTo(target, 1.0D);
        }
    }

    private void start(Action next) {
        action = next;
        actionTick = 0;
        hitDone = false;
        getNavigation().stop();
        switch (next) {
            case COMMON -> triggerAnim("attack_controller", "attack_common");
            case SLASH -> triggerAnim("attack_controller", "attack_slash");
            case SUMMON -> triggerAnim("attack_controller", "skill_1");
            case DOME -> triggerAnim("attack_controller", "skill_2");
            case SKILL_3 -> triggerAnim("attack_controller", "skill_3");
            default -> {
            }
        }
    }

    private void tickAction() {
        actionTick++;

        Vec3 motion = getDeltaMovement();
        setDeltaMovement(0.0D, motion.y, 0.0D);
        hurtMarked = true;
        if (!hitDone) {
            onHitFrame();
        }
        if (action == Action.SKILL_3 && actionTick == blastTick) {
            dealAreaExplosion(10.0D, 2.0D, BLAST_DAMAGE);
            blastTick = -1;
        }
        if (actionTick >= actionLength()) {
            action = Action.NONE;
            actionTick = 0;
        }
    }

    private int actionLength() {
        return switch (action) {
            case COMMON -> COMMON_TICKS;
            case SLASH -> SLASH_TICKS;
            case SUMMON -> SUMMON_TICKS;
            case DOME -> DOME_TICKS;
            case SKILL_3 -> SKILL_3_TICKS;
            default -> COLLAPSE_TICKS;
        };
    }

    private void onHitFrame() {
        switch (action) {
            case COMMON -> {
                if (actionTick >= COMMON_HIT_TICK) {
                    hitDone = true;
                    commonCooldown = COMMON_COOLDOWN;
                    dealArea(4.0D, 2.0D, COMMON_DAMAGE);
                    level().playSound(null, blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1.0F, 0.7F);
                }
            }
            case SLASH -> {
                if (actionTick >= SLASH_HIT_TICK) {
                    hitDone = true;
                    slashCooldown = SLASH_COOLDOWN;
                    dealArea(6.0D, 3.0D, SLASH_DAMAGE);
                    level().playSound(null, blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.2F, 0.6F);
                }
            }
            case SUMMON -> {
                if (actionTick >= SUMMON_HIT_TICK) {
                    hitDone = true;
                    summonCooldown = SUMMON_COOLDOWN;
                    doSummon();
                }
            }
            case DOME -> {
                if (actionTick >= DOME_HIT_TICK) {
                    hitDone = true;
                    domeCooldown = DOME_COOLDOWN;
                    doDome();
                }
            }
            case SKILL_3 -> {
                if (actionTick >= SKILL_3_HIT_TICK) {
                    hitDone = true;
                    skill3Cooldown = SKILL_3_COOLDOWN;
                    dealAreaIgnite(10.0D, 2.0D, SKILL_3_DAMAGE);
                    level().broadcastEntityEvent(this, SKILL_3_IMPACT_EVENT);
                    blastTick = actionTick + BLAST_DELAY;
                }
            }
            case COLLAPSE -> {
                if (actionTick >= COLLAPSE_TICKS / 2) {
                    hitDone = true;
                    collapseCooldown = COLLAPSE_COOLDOWN;
                    doCollapse();
                }
            }
            default -> {
            }
        }
    }

    @Override
    public void handleEntityEvent(byte event) {
        if (event == SKILL_3_IMPACT_EVENT && level().isClientSide()) {
            org.bytechen.rottenruins.client.rend.GuardianShakeTrigger.onSkill3(this);
        } else {
            super.handleEntityEvent(event);
        }
    }

    private void dealAreaIgnite(double forward, double halfHeight, float damage) {
        Vec3 look = getLookAngle();
        Vec3 center = position().add(look.x * forward * 0.5D, 0.0D, look.z * forward * 0.5D);
        AABB area = new AABB(center.x - forward * 0.5D, getY() - 0.2D, center.z - forward * 0.5D,
                center.x + forward * 0.5D, getY() + halfHeight, center.z + forward * 0.5D);
        for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, area, e -> !(e instanceof org.bytechen.rottenruins.api.infection.IInfectedEntity))) {
            victim.igniteForSeconds(8);
            victim.hurt(damageSources().mobAttack(this), damage);
        }
        if (level() instanceof net.minecraft.server.level.ServerLevel server) {
            server.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT,
                    center.x, center.y + 0.4D, center.z, 180, forward * 0.5D, 0.5D, forward * 0.5D, 0.18D);
            server.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION,
                    center.x, center.y + 0.3D, center.z, 24, forward * 0.35D, 0.15D, forward * 0.35D, 0.0D);
        }
        level().playSound(null, blockPosition(), net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE.value(),
                net.minecraft.sounds.SoundSource.HOSTILE, 1.4F, 0.55F);
    }

    private void dealArea(double forward, double halfHeight, float damage) {
        Vec3 look = getLookAngle();
        Vec3 center = position().add(look.x * forward * 0.5D, 0.0D, look.z * forward * 0.5D);
        AABB area = new AABB(center.x - forward * 0.5D, getY() - 0.2D, center.z - forward * 0.5D,
                center.x + forward * 0.5D, getY() + halfHeight, center.z + forward * 0.5D);
        float amount = HallDifficultyAttributes.effectiveAttackDamage(this, damage);
        for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, area)) {
            if (!victim.isAlive() || victim == this || DamageImmunity.isImmune(victim)) {
                continue;
            }
            if (HearthstoneEntity.isHallFaction(victim)) {
                continue;
            }
            victim.invulnerableTime = 0;
            victim.hurt(damageSources().mobAttack(this), amount);
            AnomalyDamage.add(victim, AnomalyType.COLLAPSE, 2);
        }
    }

    private void doSummon() {
        if (!(level() instanceof ServerLevel server)) {
            return;
        }
        List<EntityType<?>> pool = List.of(EntityTypeRegistry.GRAVE_WARBLER.get(),
                EntityTypeRegistry.HEAVY_BOMB.get(), EntityTypeRegistry.WINDING_COLUMN.get());
        for (int i = 0; i < 3; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double radius = 2.5D + random.nextDouble() * 2.0D;
            Vec3 pos = position().add(Math.cos(angle) * radius, 0.0D, Math.sin(angle) * radius);
            EntityType<?> type = pool.get(i % pool.size());
            var entity = type.create(server);
            if (entity == null) {
                continue;
            }
            entity.moveTo(pos.x, pos.y, pos.z, random.nextFloat() * 360.0F, 0.0F);
            server.addFreshEntity(entity);
            server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pos.x, pos.y + 0.8D, pos.z, 20, 0.4D, 0.8D, 0.4D, 0.02D);
        }
        for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class,
                new AABB(position(), position()).inflate(5.0D))) {
            if (victim == this || !victim.isAlive() || HearthstoneEntity.isHallFaction(victim) || DamageImmunity.isImmune(victim)) {
                continue;
            }
            CustomEffects.addEffect(victim, RegisterCustomEffect.STUN, 100, 0);
            victim.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 100, 2));
        }
        level().playSound(null, blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 1.2F, 0.8F);
    }

    private void doDome() {
        if (!(level() instanceof ServerLevel server)) {
            return;
        }
        CrystalDomeEntity dome = EntityTypeRegistry.CRYSTAL_DOME.get().create(server);
        if (dome == null) {
            return;
        }
        dome.moveTo(getX(), getY(), getZ(), 0.0F, 0.0F);
        dome.setOwner(this);
        server.addFreshEntity(dome);
        level().playSound(null, blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.4F, 0.6F);
    }

    private void doCollapse() {
        if (!(level() instanceof ServerLevel server)) {
            return;
        }
        float radius = CollapseEntity.summonRadiusFor(this, 1.2F);
        Vec3 center = position().add(0.0D, getBbHeight() * 0.5D, 0.0D);
        CollapseEntity entity = CollapseEntity.spawn(server, center, CollapseEntity.CollapseType.DODECAHEDRON,
                20, 60, 12, 0x9FD8FF, 0x9FD8FF, radius, this, null);
        if (entity != null) {
            entity.setRadius(radius);
        }
        level().playSound(null, blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 1.0F, 0.6F);
    }



    private void freezeDuringAction() {
        if (this.action == Action.NONE) {
            return;
        }
        this.getNavigation().stop();
        var motion = this.getDeltaMovement();
        this.setDeltaMovement(0.0D, motion.y, 0.0D);
        this.hurtMarked = true;
    }

    /** ??????????????/???? idle ? walk? */
    @Override
    public void registerControllers(
            software.bernie.geckolib.animation.AnimatableManager.ControllerRegistrar registrar) {
        registrar.add(new software.bernie.geckolib.animation.AnimationController<>(this, "movement_controller", 4,
                state -> {
                    boolean moving = this.getDeltaMovement().horizontalDistanceSqr() > 1.0E-4D
                            || !this.getNavigation().isDone();
                    state.setControllerSpeed(moving ? 1.0F : 0.7F);
                    return state.setAndContinue(software.bernie.geckolib.animation.RawAnimation.begin()
                            .thenLoop(moving ? "walk" : "idle"));
                }));
        registrar.add(new software.bernie.geckolib.animation.AnimationController<>(this, "attack_controller", 2,
                state -> software.bernie.geckolib.animation.PlayState.STOP)
                .triggerableAnim("attack_common",
                        software.bernie.geckolib.animation.RawAnimation.begin().thenPlay("attack_common"))
                .triggerableAnim("attack_slash",
                        software.bernie.geckolib.animation.RawAnimation.begin().thenPlay("attack_slash"))
                .triggerableAnim("skill_1",
                        software.bernie.geckolib.animation.RawAnimation.begin().thenPlay("skill_1"))
                .triggerableAnim("skill_3",
                        software.bernie.geckolib.animation.RawAnimation.begin().thenPlay("skill_3"))
                .triggerableAnim("skill_2",
                        software.bernie.geckolib.animation.RawAnimation.begin().thenPlay("skill_2")));
    }

    private void overrideControllers() {
    }
    @Override
    public boolean canAttack(net.minecraft.world.entity.LivingEntity target) {
        return !(target instanceof org.bytechen.rottenruins.api.infection.IInfectedEntity) && super.canAttack(target);
    }

    private void dealAreaExplosion(double forward, double halfHeight, float damage) {
        net.minecraft.world.phys.Vec3 forwardDir = new net.minecraft.world.phys.Vec3(getLookAngle().x, 0.0D, getLookAngle().z).normalize();
        if (forwardDir.lengthSqr() < 1.0E-4D) {
            forwardDir = new net.minecraft.world.phys.Vec3(0.0D, 0.0D, 1.0D);
        }
        net.minecraft.world.phys.Vec3 center = position().add(forwardDir.scale(forward * 0.5D));
        net.minecraft.world.phys.AABB area = new net.minecraft.world.phys.AABB(
                center.x - forward * 0.5D, center.y - halfHeight, center.z - forward * 0.5D,
                center.x + forward * 0.5D, center.y + halfHeight, center.z + forward * 0.5D);
        for (net.minecraft.world.entity.LivingEntity victim : level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, area)) {
            if (victim == this || victim instanceof org.bytechen.rottenruins.api.infection.IInfectedEntity) {
                continue;
            }
            victim.invulnerableTime = 0;
            victim.hurt(damageSources().mobAttack(this), damage);
        }
        if (level() instanceof net.minecraft.server.level.ServerLevel server) {
            server.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION_EMITTER,
                    center.x, center.y, center.z, 3, forward * 0.3D, 0.4D, forward * 0.3D, 0.0D);
            server.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION,
                    center.x, center.y + 0.3D, center.z, 24, forward * 0.35D, 0.2D, forward * 0.35D, 0.02D);
            server.playSound(null, blockPosition(), net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE.value(),
                    net.minecraft.sounds.SoundSource.HOSTILE, 1.6F, 0.7F);
        }
    }

}
