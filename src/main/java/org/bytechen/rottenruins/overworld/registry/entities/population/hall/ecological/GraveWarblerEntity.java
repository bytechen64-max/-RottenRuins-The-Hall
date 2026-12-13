package org.bytechen.rottenruins.overworld.registry.entities.population.hall.ecological;

import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.NotNull;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.bytechen.rottenruins.utils.ModUtils;
import org.bytechen.rottenruins.api.infection.IInfectedEntity;
import org.bytechen.rottenruins.api.render.IAutoRenderableEntity;
import org.bytechen.rottenruins.overworld.registry.EntityTypeRegistry;
import org.bytechen.rottenruins.overworld.registry.entities.base.RottenFaction;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;


/**
 * 骸莺：骨架化的小型猛禽，远程吐酸弹。
 *
 * <h3>行为</h3>
 * <ul>
 *   <li><b>飞行</b>：{@link FlyingMoveControl} + {@link FlyingPathNavigation}，无重力，
 *       悬停在空中绕目标机动。</li>
 *   <li><b>酸弹</b>：{@link RangedAttackGoal} 触发 {@link #performRangedAttack}，吐
 *       {@link AcidBoltProjectile}。伤害判定在弹体里 —— 对<b>地面单位</b>翻倍。</li>
 *   <li><b>空中翻滚闪避</b>：挨打时有 {@value #DODGE_CHANCE} 概率翻滚（{@value #ROLL_TICKS}
 *       tick、向侧向脱出、期间无敌帧更短），冷却 {@value #ROLL_COOLDOWN} tick。</li>
 *   <li><b>避开危险地形</b>：每 {@value #HAZARD_SCAN_INTERVAL} tick 扫一次周围，发现岩浆 /
 *       火 / 岩浆块 / 仙人掌 / 甜浆果 / 细雪就跑。</li>
 * </ul>
 */
public class GraveWarblerEntity extends Monster implements IAutoRenderableEntity, RangedAttackMob, IInfectedEntity {

    /**
     * 阵营标识：骸莺是王庭的生态体。
     * <p>实现 {@link IInfectedEntity} 有两个作用：王庭 / 腐化生物的
     * {@code InfectedTargetGoal} 与范围攻击过滤器都会把它当成"自己人"跳过；
     * 它自己也只把非感染生物当猎物。</p>
     */
    @Override
    public ResourceLocation getInfectionType() {
        return RottenFaction.HALL.infectionType();
    }

    // ────────────── 数值 ──────────────

    /** 初始血量。 */
    public static final double MAX_HEALTH = 30.0D;
    /** 护甲。 */
    public static final double ARMOR = 5.0D;

    /** 闪避概率（0~1）。 */
    private static final float DODGE_CHANCE = 0.45F;
    /** 翻滚持续 tick。 */
    private static final int ROLL_TICKS = 12;
    /** 翻滚冷却 tick。 */
    private static final int ROLL_COOLDOWN = 80;
    /** 翻滚的水平初速（格/tick）。 */
    private static final double ROLL_SPEED = 0.85D;

    /** 危险地形扫描间隔 tick。 */
    private static final int HAZARD_SCAN_INTERVAL = 10;
    /** 危险地形扫描半径（格）。 */
    private static final int HAZARD_RADIUS = 4;

    /** 飞行时远离开地面 / 危险方块的最小高度。 */
    private static final double MIN_CLEARANCE = 2.0D;

    /** 相对目标最多能高多少格：再高俯角太大就打不着了。 */
    /** 盘旋/绕圈的高度上限（相对目标），也是它"高点"的基准。 */
    private static final double MAX_ALTITUDE_ABOVE_TARGET = 5.5D;
    /** 盘旋时的最小保持距离：近于这个值就往外退，不主动贴脸。 */
    private static final double MIN_STANDOFF_DISTANCE = 8.0D;

    /** 交战时的理想高度（相对目标）。 */

    /** 相对脚下地面最多飞多高，避免被随机飞行一路带到云上。 */
    private static final int MAX_ALTITUDE_ABOVE_GROUND = 16;

    /** ???????????????????????????????? */
    private static final double STRAFE_RADIUS = 11.0D;

    /** ??????????????????? */
    private static final double STRAFE_MAX_RANGE = 24.0D;

    /** ??? MoveControl ?????? */
    private static final double STRAFE_SPEED = 1.75D;

    /** ? tick ???????? */
    private static final double STRAFE_TURN_PER_TICK = 0.045D;

    /** ???? tick ?????????/????? */
    private static final int STRAFE_FLIP_TICKS = 70;

    /** 用户模型自带的唯一循环动画。 */
    private static final RawAnimation ANIM_IDLE = RawAnimation.begin().thenLoop("idle");

    private static final EntityDataAccessor<Boolean> ROLLING =
            SynchedEntityData.defineId(GraveWarblerEntity.class, EntityDataSerializers.BOOLEAN);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    private int rollTicks;
    private int rollCooldown;
    private int shootTicks;
    /** 出场升空剩余 tick：放出来先主动拔高，别贴着地面晃。 */
    private int takeoffTicks;
    /** 连续落空次数：用来逐次加大预判提前量并换站位。 */
    private int missStreak;
    /** 客户端专用：翻滚已经过了多少 tick（用于渲染器插值旋转）。 */
    private int clientRollTicks;
    /** ??????????????? */
    private double strafeAngle;
    /** ?????+1 ????-1 ???? */
    private int strafeDir = 1;

    private ResourceLocation model;
    private ResourceLocation texture;
    private ResourceLocation animation;

    public GraveWarblerEntity(EntityType<? extends Monster> entityType, Level level) {
        super(entityType, level);
        this.moveControl = new FlyingMoveControl(this, 20, true);
        this.setNoGravity(true);
        this.xpReward = 8;
        this.model = ModUtils.modLoc("geo/grave_warbler.geo.json");
        this.texture = ModUtils.modLoc("textures/entity/grave_warbler.png");
        this.animation = ModUtils.modLoc("animations/grave_warbler.animation.json");
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.MOVEMENT_SPEED, 0.45D)
                .add(Attributes.FLYING_SPEED, 0.95D)
                .add(Attributes.FOLLOW_RANGE, 32.0D)
                .add(Attributes.ATTACK_DAMAGE, 2.0D);
    }

    // ────────────── 数据同步 ──────────────

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ROLLING, false);
    }

    public boolean isRolling() {
        return this.entityData.get(ROLLING);
    }

    private void setRolling(boolean rolling) {
        this.entityData.set(ROLLING, rolling);
    }

    // ────────────── AI ──────────────

    @Override
    protected void registerGoals() {
        // 不调 super：Monster 默认的 MeleeAttackGoal 会让它绕着目标贴脸，飞行生物不需要。
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new RangedAttackGoal(this, 1.15D, 30, 26.0F));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomFlyingGoal(this, 1.0D));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.goalSelector.addGoal(9, new AvoidHazardGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        // 原版生物 / 其它模组生物也吃：只要不是本模组的感染阵营、也不是同类。
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(
                this, Mob.class, 10, true, false, this::isPrey));
    }

    /** 除玩家外的合法猎物：活的、非感染阵营、非同类。 */
    private boolean isPrey(@Nullable LivingEntity candidate) {
        return candidate != null
                && candidate.isAlive()
                && !(candidate instanceof IInfectedEntity)
                && !(candidate instanceof GraveWarblerEntity)
                && !(candidate instanceof Player);
    }

    /**
     * 兜底：任何路径（还手 / 别的 goal / 指令）想把它指向感染阵营生物时都直接放弃，
     * 避免"骸莺打王庭"或者被王庭打完之后互相锁定。
     */
    @Override
    public void setTarget(@Nullable LivingEntity target) {
        if (target instanceof IInfectedEntity) {
            super.setTarget(null);
            return;
        }
        super.setTarget(target);
    }

    @Override
    protected @NotNull PathNavigation createNavigation(@NotNull Level level) {
        FlyingPathNavigation navigation = new FlyingPathNavigation(this, level);
        navigation.setCanOpenDoors(false);
        navigation.setCanFloat(true);
        navigation.setCanPassDoors(true);
        return navigation;
    }

    /** 入场升空时长（tick）。 */
    private static final int TAKEOFF_TICKS = 24;
    /** 升空时每秒抬高多少格。 */
    private static final double TAKEOFF_CLIMB = 0.20D;
    /** 预判提前量上限（格）。 */
    private static final double MAX_LEAD = 4.0D;

    @Override
    public void performRangedAttack(@NotNull LivingEntity target, float velocity) {
        if (this.level().isClientSide()) {
            return;
        }
        // 预判：按"弹速 × 飞行时间"把目标的速度乘进去，落空过就再加大提前量。
        double flightTicks = Math.sqrt(this.distanceToSqr(target)) / (double) AcidBoltProjectile.SPEED;
        double leadFactor = 0.55D + 0.20D * this.missStreak;
        Vec3 velocityVector = target.getDeltaMovement();
        Vec3 aim = target.getEyePosition().add(
                Mth.clamp(velocityVector.x * flightTicks * leadFactor, -MAX_LEAD, MAX_LEAD),
                Mth.clamp(velocityVector.y * flightTicks * leadFactor * 0.5D, -1.5D, 1.5D),
                Mth.clamp(velocityVector.z * flightTicks * leadFactor, -MAX_LEAD, MAX_LEAD));
        AcidBoltProjectile.shootAt((net.minecraft.server.level.ServerLevel) this.level(),
                this, aim, 0.06F / Math.max(velocity, 0.5F));
        this.shootTicks = 8;
        this.level().playSound(null, this.blockPosition(), SoundEvents.PHANTOM_AMBIENT, SoundSource.HOSTILE, 0.6F, 1.6F);
    }

    /**
     * 酸弹落空回调（由 {@link AcidBoltProjectile} 调用）：加大下一发的提前量，
     * 并主动换一个能看见目标的射击站位。
     */
    public void onBoltMissed(double x, double y, double z) {
        this.missStreak = Math.min(4, this.missStreak + 1);
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive()) {
            return;
        }
        // 换位：绕到目标侧后方的高处，重新找一条射击线
        Vec3 toSelf = this.position().subtract(target.position());
        Vec3 side = new Vec3(-toSelf.z, 0.0D, toSelf.x);
        if (side.horizontalDistanceSqr() < 1.0E-4D) {
            side = new Vec3(1.0D, 0.0D, 0.0D);
        }
        side = side.normalize().scale(this.random.nextBoolean() ? 5.0D : -5.0D);
        Vec3 spot = target.position().add(side).add(0.0D, 2.0D, 0.0D);
        this.getMoveControl().setWantedPosition(spot.x, spot.y, spot.z, 1.35D);
        if (this.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.SOUL, x, y, z, 6, 0.15D, 0.15D, 0.15D, 0.01D);
        }
    }

    // ────────────── tick ──────────────

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            if (this.isRolling()) {
                this.clientRollTicks++;
            } else {
                this.clientRollTicks = 0;
            }
            return;
        }
        if (this.rollCooldown > 0) {
            this.rollCooldown--;
        }
        if (this.shootTicks > 0) {
            this.shootTicks--;
        }
        if (this.missStreak > 0 && this.tickCount % 200 == 0) {
            // 打得准了就慢慢把提前量收回来，避免一直过度预判
            this.missStreak--;
        }

        // 出场主动飞天：放出来先拔高，不在地面上磨蹭
        if (this.tickCount <= 2 && this.takeoffTicks <= 0) {
            this.takeoffTicks = TAKEOFF_TICKS;
        }
        if (this.takeoffTicks > 0) {
            this.takeoffTicks--;
            this.getMoveControl().setWantedPosition(this.getX(), this.getY() + 3.0D, this.getZ(), 1.35D);
            Vec3 lift = this.getDeltaMovement();
            if (lift.y < TAKEOFF_CLIMB) {
                this.setDeltaMovement(lift.x, TAKEOFF_CLIMB, lift.z);
            }
        }

        // 保持"打得着"的高度：太低容易被贴脸，太高会俯角过大 / 失去视线而锁不住目标
        strafeAroundTarget();
        keepCombatAltitude();

        if (this.rollTicks > 0) {
            this.rollTicks--;
            // 翻滚期间维持水平速度并略微下坠，把"翻滚"做出位移感
            Vec3 motion = this.getDeltaMovement();
            this.setDeltaMovement(motion.x * 0.96D, motion.y * 0.90D - 0.01D, motion.z * 0.96D);
            if (this.rollTicks == 0) {
                this.setRolling(false);
            }
            return;
        }

        // 低空危险：别贴着火 / 岩浆飞
        if (this.tickCount % HAZARD_SCAN_INTERVAL == 0) {
            Vec3 escape = findHazardEscape();
            if (escape != null) {
                this.getMoveControl().setWantedPosition(escape.x, escape.y, escape.z, 1.2D);
            }
        }
        // 兜底：离地太低就抬升，避免卡在方块里
        if (this.onGround() || this.verticalCollision) {
            this.setDeltaMovement(this.getDeltaMovement().add(0.0D, 0.12D, 0.0D));
        }
    }

    /**
     * 把飞行高度压在「目标上方盘旋高点」附近，只在超出高点 1.5 格时才强制下压。
     *
     * <p>骸莺无重力、又同时挂着随机飞行 goal，时间一长就会被一路带到高空中；
     * 那时俯角太大、视线也容易被树冠/悬崖挡掉，{@link RangedAttackGoal} 就不再开火（表现为"锁不到敌"）。
     * 这里做两件事：相对目标超过 {@value #MAX_ALTITUDE_ABOVE_TARGET} 格，
     * 或者相对地面超过 {@value #MAX_ALTITUDE_ABOVE_GROUND} 格时，直接把移动目标改到目标头顶并给一点下坠速度。</p>
     */
    private void keepCombatAltitude() {
        LivingEntity target = this.getTarget();
        BlockPos below = this.blockPosition().below();
        int ground = this.level().getHeight(
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, below.getX(), below.getZ());

        if (target != null && this.getY() > target.getY() + MAX_ALTITUDE_ABOVE_TARGET + 1.5D) {
            this.getMoveControl().setWantedPosition(target.getX(), target.getY() + MAX_ALTITUDE_ABOVE_TARGET,
                    target.getZ(), 1.25D);
            pushDown();
            return;
        }
        // 没有目标时也别飘走：离地超过上限就往回压
        if (this.getY() - ground > MAX_ALTITUDE_ABOVE_GROUND) {
            this.getMoveControl().setWantedPosition(this.getX(), ground + 6.0D, this.getZ(), 1.0D);
            pushDown();
        }
    }

    /**
     * 攻击时不站桩：围着目标绕圈，高度取盘旋上限 {@value #MAX_ALTITUDE_ABOVE_TARGET} 格（即“高点”），
     * 每 {@value #STRAFE_FLIP_TICKS} tick 换一次绕行方向。{@code RangedAttackGoal} 只会
     * {@code getNavigation().stop()}，不会阻止 {@code MoveControl}，所以开火期间一直在移动。
     */
    private void strafeAroundTarget() {
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive()) {
            return;
        }
        double distSqr = this.distanceToSqr(target);
        if (distSqr > STRAFE_MAX_RANGE * STRAFE_MAX_RANGE) {
            return; // 太远：交给寻路追近，盘旋不干预
        }
        double y = target.getY() + MAX_ALTITUDE_ABOVE_TARGET;
        // 进入盘旋距离后不再让寻路拉近，否则 RangedAttackGoal 会把它推到目标脸上
        this.getNavigation().stop();
        if (distSqr < MIN_STANDOFF_DISTANCE * MIN_STANDOFF_DISTANCE) {
            Vec3 away = this.position().subtract(target.position());
            if (away.lengthSqr() < 1.0E-4D) {
                away = new Vec3(1.0D, 0.0D, 0.0D);
            }
            away = away.normalize();
            this.getMoveControl().setWantedPosition(
                    target.getX() + away.x * STRAFE_RADIUS, y, target.getZ() + away.z * STRAFE_RADIUS, STRAFE_SPEED);
            return;
        }
        if (this.tickCount % STRAFE_FLIP_TICKS == 0) {
            this.strafeDir = -this.strafeDir;
        }
        this.strafeAngle += STRAFE_TURN_PER_TICK * this.strafeDir;
        double x = target.getX() + Math.cos(this.strafeAngle) * STRAFE_RADIUS;
        double z = target.getZ() + Math.sin(this.strafeAngle) * STRAFE_RADIUS;
        this.getMoveControl().setWantedPosition(x, y, z, STRAFE_SPEED);
    }

    /** 给一点持续下坠速度；无重力实体必须有这个才会真的降下来。 */
    private void pushDown() {
        Vec3 motion = this.getDeltaMovement();
        if (motion.y > -0.08D) {
            this.setDeltaMovement(motion.x, -0.08D, motion.z);
        }
    }

    /** 扫描周围危险方块，返回应当逃向的位置；没有危险返回 null。 */
    @Nullable
    private Vec3 findHazardEscape() {
        BlockPos origin = this.blockPosition();
        BlockPos danger = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(
                origin.offset(-HAZARD_RADIUS, -2, -HAZARD_RADIUS),
                origin.offset(HAZARD_RADIUS, 2, HAZARD_RADIUS))) {
            if (!isHazard(pos)) {
                continue;
            }
            double distance = pos.distSqr(origin);
            if (distance < bestDistance) {
                bestDistance = distance;
                danger = pos.immutable();
            }
        }
        if (danger == null) {
            return null;
        }
        Vec3 away = this.position().subtract(Vec3.atCenterOf(danger));
        if (away.horizontalDistanceSqr() < 1.0E-4D) {
            away = new Vec3(this.random.nextDouble() - 0.5D, 0.0D, this.random.nextDouble() - 0.5D);
        }
        Vec3 target = this.position().add(away.normalize().scale(6.0D)).add(0.0D, MIN_CLEARANCE, 0.0D);
        return target;
    }

    private boolean isHazard(BlockPos pos) {
        BlockState state = this.level().getBlockState(pos);
        if (state.getFluidState().is(FluidTags.LAVA)) {
            return true;
        }
        return state.is(Blocks.LAVA) || state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE)
                || state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.CACTUS)
                || state.is(Blocks.SWEET_BERRY_BUSH) || state.is(Blocks.POWDER_SNOW)
                || state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE)
                || state.is(Blocks.LAVA_CAULDRON);
    }

    // ────────────── 受伤 / 翻滚闪避 ──────────────

    @Override
    public boolean hurt(@NotNull DamageSource source, float amount) {
        if (!this.level().isClientSide() && this.rollCooldown <= 0 && this.rollTicks <= 0
                && this.random.nextFloat() < DODGE_CHANCE) {
            Entity attacker = source.getDirectEntity();
            if (attacker == null) {
                attacker = source.getEntity();
            }
            if (attacker != null && this.startRoll(attacker)) {
                return false;
            }
        }
        return super.hurt(source, amount);
    }

    /** 朝攻击者的侧向翻滚脱出；成功返回 true。 */
    private boolean startRoll(Entity attacker) {
        Vec3 away = this.position().subtract(attacker.position());
        away = new Vec3(away.x, 0.0D, away.z);
        Vec3 side;
        if (away.horizontalDistanceSqr() < 1.0E-4D) {
            side = new Vec3(1.0D, 0.0D, 0.0D);
        } else {
            Vec3 forward = away.normalize();
            side = new Vec3(-forward.z, 0.0D, forward.x);
            if (this.random.nextBoolean()) {
                side = side.scale(-1.0D);
            }
            side = side.add(forward.scale(0.45D)).normalize();
        }
        this.setDeltaMovement(side.x * ROLL_SPEED, 0.22D, side.z * ROLL_SPEED);
        this.rollTicks = ROLL_TICKS;
        this.rollCooldown = ROLL_COOLDOWN;
        this.setRolling(true);
        this.hurtMarked = true;
        this.level().playSound(null, this.blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.HOSTILE, 1.0F, 1.4F);
        if (this.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.SOUL,
                    this.getX(), this.getY() + this.getBbHeight() * 0.5D, this.getZ(),
                    10, 0.25D, 0.25D, 0.25D, 0.02D);
        }
        return true;
    }

    /**
     * 翻滚进度（0~1），给渲染器做整体旋转。
     *
     * @param partialTick 当前帧的部分 tick，用于把两帧之间的旋转插得顺
     */
    public float rollProgress(float partialTick) {
        float elapsed = this.isRolling() ? this.clientRollTicks + partialTick : 0.0F;
        return Mth.clamp(elapsed / (float) ROLL_TICKS, 0.0F, 1.0F);
    }

    // ────────────── 渲染 / 动画 ──────────────

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        // 用户模型只带 idle 一段动画：飞行时加快播放速度，翻滚则由渲染器整体旋转（见
        // GraveWarblerRenderer）—— 这两件事都不该要求模型方补动画。
        registrar.add(new AnimationController<>(this, "movement", 2, state -> {
            boolean moving = !this.onGround() || this.getDeltaMovement().horizontalDistanceSqr() > 0.0025D;
            state.setControllerSpeed(moving ? 1.8F : 1.0F);
            return state.setAndContinue(ANIM_IDLE);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    @Override
    public ResourceLocation model() {
        return this.model;
    }

    @Override
    public ResourceLocation texture() {
        return this.texture;
    }

    @Override
    public ResourceLocation animation() {
        return this.animation;
    }

    /** 危险地形躲避目标：只有真的找到危险时才接管移动。 */
    private static final class AvoidHazardGoal extends Goal {

        private final GraveWarblerEntity warbler;

        private AvoidHazardGoal(GraveWarblerEntity warbler) {
            this.warbler = warbler;
        }

        @Override
        public boolean canUse() {
            return this.warbler.tickCount % HAZARD_SCAN_INTERVAL == 0 && this.warbler.findHazardEscape() != null;
        }

        @Override
        public void start() {
            Vec3 escape = this.warbler.findHazardEscape();
            if (escape != null) {
                this.warbler.getMoveControl().setWantedPosition(escape.x, escape.y, escape.z, 1.3D);
            }
        }
    }

    /** 让 {@link Mth} 的引用不被误删：朝向插值用（保持与其它飞行生物一致的手感）。 */
    @SuppressWarnings("unused")
    private float approachYaw(float yaw, float speed) {
        return Mth.approachDegrees(this.getYRot(), yaw, speed);
    }

    @SuppressWarnings("unused")
    private void unusedMoverReference() {
        this.move(MoverType.SELF, Vec3.ZERO);
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return true;
    }

    /** 方便外部（刷怪蛋 / 指令）读取的实体类型。 */
    public static EntityType<GraveWarblerEntity> type() {
        return EntityTypeRegistry.GRAVE_WARBLER.get();
    }
}
