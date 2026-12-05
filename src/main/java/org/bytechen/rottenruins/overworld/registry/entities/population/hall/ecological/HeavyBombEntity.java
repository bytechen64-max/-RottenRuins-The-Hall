package org.bytechen.rottenruins.overworld.registry.entities.population.hall.ecological;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.event.impl.HeavyBombDeathEffect;
import org.bytechen.rottenruins.overworld.registry.entities.base.AbstractRottenEntity;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.skills.CollapseCast;
import org.bytechen.rottenruins.api.infection.goal.InfectedTargetGoal;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.object.PlayState;

import java.util.function.Consumer;

/**
 * 重型炸弹飞行生物。
 * <p>
 * 行为和畸骸骷髅类似，但“保持距离”只通过高度实现：
 * 会飞到目标上方一定高度，然后向下投放 heavy_bomb_tnt。
 */
public class HeavyBombEntity extends BaseEcologicalEntity {

    /** 目标上方保持的高度 */
    private static final double HEIGHT_ABOVE_TARGET = 10.0D;
    /** 与地面保持的最小高度（格） */
    private static final double MIN_GROUND_CLEARANCE = 2.0D;
    /** 距离调整速度倍率 */
    private static final double DISTANCE_ADJUST_SPEED = 0.8D;
    private static final double FACING_DEADZONE_SQR = 2.25D;
    private static final double FACING_VELOCITY_EPSILON = 5.0E-3D;
    private static final float TURN_SPEED = 6.0F;

    /**
     * 坍缩：投弹的同一瞬间在目标脚下起一颗星核（外观与 hall 玩家同款 {@code WHITE_NOVA}）。
     * 半径 5、出场 3s、维持 2s（不造成持续伤害，只负责封走位）、12s 冷却、不跟手。
     */
    private final CollapseCast collapse = new CollapseCast(this,
            CollapseCast.settings(5.0F, 60, 40, 10, 240)
                    .burst(1.5F, 0.8F, 0.4F, 30)
                    .follow(false)
                    .chargeSound(false),
            this::canHitWithRangeAttack);

    public HeavyBombEntity(EntityType<? extends BaseEcologicalEntity> entityType, Level level,
                           Consumer<AbstractRottenEntity> consumer) {
        super(entityType, level);
        consumer.accept(this);
        this.moveControl = new SmoothFlyingMoveControl(this);
        this.setNoGravity(true);
        this.setHasWalkAnim(false);
        this.setWalkSpeed(0.4F);
        this.setRunSpeed(0.4F);
        this.setDoHurtTime(40);
        this.setDoHurtDistance(28.0F);
    }

    public static Consumer<AbstractRottenEntity> resources() {
        return entity -> {
            entity.model = ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "geo/hall_heavy_bomb.geo.json");
            entity.texture = ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "textures/entity/hall_heavy_bomb.png");
            entity.animation = ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "animations/hall_heavy_bomb.animation.json");
        };
    }

    @Override
    public void tick() {
        super.tick();
        // 爆体期间只播缩放与 idle，不再飞行/投弹调度；结束时再触发死亡爆炸。
        if (level().isClientSide()) {
            return;
        }
        if (isFakeDying() || isNoAi()) {
            collapse.cancel();
            return;
        }
        tickFlightBehavior();
        collapse.tick();
    }

    @Override
    protected void tickChase() {
        LivingEntity target = getTarget();
        if (target != null && target.isAlive() && !isNoAi()
                && getBoundingBoxDistanceSqrExact(target) <= doHurtDistance * doHurtDistance
                && hasLineOfSight(target) && doHurtCooldown == 0 && doHurtGoal(target)) {
            doHurtCooldown = doHurtTime;
        }
    }

    private void tickFlightBehavior() {
        double groundY = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                getBlockX(), getBlockZ());
        double minY = groundY + MIN_GROUND_CLEARANCE;

        Vec3 desired = position();

        LivingEntity target = getTarget();
        if (target != null && target.isAlive()) {
            // 直接悬停在目标正上方，保证向下投放的炸弹能落在目标附近
            desired = new Vec3(target.getX(), target.getY() + HEIGHT_ABOVE_TARGET, target.getZ());
        }

        if (desired.y < minY) {
            desired = new Vec3(desired.x, minY + 1.0D, desired.z);
        }

        if (desired.distanceToSqr(position()) > 1.0E-4D) {
            getMoveControl().setWantedPosition(desired.x, desired.y, desired.z, DISTANCE_ADJUST_SPEED);
        }
        updateFacing(target != null && target.isAlive() ? target : null);
    }

    private void updateFacing(LivingEntity target) {
        Vec3 horizontal = target == null ? getDeltaMovement()
                : target.position().subtract(position());
        if (horizontal.x * horizontal.x + horizontal.z * horizontal.z <
                (target == null ? FACING_VELOCITY_EPSILON : FACING_DEADZONE_SQR)) return;

        float yaw = (float) (Mth.atan2(horizontal.z, horizontal.x) * (180.0D / Math.PI)) - 90.0F;
        float next = Mth.approachDegrees(getYRot(), yaw, TURN_SPEED);
        setYRot(next);
        yHeadRot = next;
        yBodyRot = next;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 140)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 10)
                .add(Attributes.ARMOR, 8)
                .add(Attributes.FOLLOW_RANGE, 40.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6F);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation navigation = new FlyingPathNavigation(this, level);
        navigation.setCanOpenDoors(false);
        return navigation;
    }

    @Override
    protected void registerGoals() {
        this.targetSelector.addGoal(2, new InfectedTargetGoal.Builder(this)
                .targetOtherInfected(true)   // 王庭 vs 腐化：跨阵营索敌（同阵营仍被 infcore 过滤）
                .range(40.0)
                .mustSee(false)
                // 威胁点数过滤器：玩家威胁 < 5 不主动索敌；非玩家生物照常索敌
                .filter(this)
                .build());
        this.goalSelector.addGoal(5, new RandomFlyGoal());
        super.registerGoals();
    }

    @Override
    protected boolean getAttack(LivingEntity target) {
        if (!level().isClientSide() && target != null && target.isAlive()) {
            // 从自身位置向下投放炸弹，让它自然下落
            HeavyBombTntEntity.spawn(level(), position().add(0, -1.0D, 0), this);
            // 坍缩落在目标脚下（不跟手）：轰炸机的"第二轮"是地面那颗星核，
            // 玩家躲开炸弹之后还得离开落点，否则 3s 后被星核收走。
            collapse.tryCast(new Vec3(target.getX(), target.getY(), target.getZ()));
        }
        return true;
    }

    @Override
    public void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
        // 飞行生物不受到摔落伤害
    }

    // 死亡效果（冲击波 + 黑洞）由 LivingDeathEvent → HeavyBombDeathEffect.trigger 处理。
    // 但爆体（fake death）不走 die()，40% 概率下不会触发 LivingDeathEvent，
    // 所以在爆体结束时补一次 —— trigger 内部有持久化幂等标记，两条路径不会重复。
    @Override
    protected void onBurstEnd() {
        super.onBurstEnd();                 // 基类：肉屑爆发
        HeavyBombDeathEffect.trigger(this); // 爆体路径补上招牌死亡效果
    }


    @Override
    public void travel(Vec3 travelVector) {
        if (isFakeDying()) {
            super.travel(Vec3.ZERO);
            return;
        }
        if (this.isEffectiveAi()) {
            this.moveRelative(0.02F, travelVector);
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.setDeltaMovement(this.getDeltaMovement().scale(0.9D));
        } else {
            super.travel(travelVector);
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        if (!defaultControllersEnabled) return;
        registrar.add(new AnimationController<>(this, "idle_controller", 3, state -> {
            if (isDeadOrDying() || isBurstAnimating()) return PlayState.STOP;
            state.setControllerSpeed(getIdleAnimSpeed());
            return state.setAndContinue(ANIM_IDLE);
        }));
    }

    private class RandomFlyGoal extends Goal {
        private int nextFlightTick;

        @Override
        public boolean canUse() {
            return getTarget() == null && tickCount >= nextFlightTick;
        }

        @Override
        public boolean canContinueToUse() {
            return false;
        }

        @Override
        public void start() {
            nextFlightTick = tickCount + 40 + random.nextInt(20);
            double x = getX() + (random.nextDouble() - 0.5D) * 16.0D;
            double y = getY() + (random.nextDouble() - 0.5D) * 8.0D;
            double z = getZ() + (random.nextDouble() - 0.5D) * 16.0D;
            getMoveControl().setWantedPosition(x, y, z, 0.6D);
        }
    }

    private static class SmoothFlyingMoveControl extends MoveControl {
        private final HeavyBombEntity mob;

        public SmoothFlyingMoveControl(HeavyBombEntity mob) {
            super(mob);
            this.mob = mob;
        }

        @Override
        public void tick() {
            if (operation == Operation.MOVE_TO) {
                double dx = wantedX - mob.getX();
                double dy = wantedY - mob.getY();
                double dz = wantedZ - mob.getZ();
                double distSq = dx * dx + dy * dy + dz * dz;

                if (distSq < 0.25D) {
                    operation = Operation.WAIT;
                    return;
                }

                double dist = Math.sqrt(distSq);
                Vec3 dir = new Vec3(dx / dist, dy / dist, dz / dist);

                if (!canReach(dir, Mth.clamp(Mth.ceil(dist), 1, 16))) {
                    operation = Operation.WAIT;
                    return;
                }

                double maxSpeed = speedModifier * mob.getAttributeValue(Attributes.MOVEMENT_SPEED);
                Vec3 desiredVelocity = dir.scale(Math.min(maxSpeed, dist * 0.12D));
                mob.setDeltaMovement(mob.getDeltaMovement().lerp(desiredVelocity, 0.25D));
            } else {
                Vec3 delta = mob.getDeltaMovement();
                if (delta.lengthSqr() > 1.0E-6D) {
                    mob.setDeltaMovement(delta.scale(0.8D));
                }
            }
        }

        private boolean canReach(Vec3 dir, int steps) {
            AABB aabb = mob.getBoundingBox();
            for (int i = 1; i < steps; ++i) {
                aabb = aabb.move(dir);
                if (!mob.level().noCollision(mob, aabb)) {
                    return false;
                }
            }
            return true;
        }
    }
}
