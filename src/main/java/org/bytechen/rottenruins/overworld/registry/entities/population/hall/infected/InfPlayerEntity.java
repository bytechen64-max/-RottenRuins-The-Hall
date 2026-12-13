package org.bytechen.rottenruins.overworld.registry.entities.population.hall.infected;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.bytechen.rottenruins.network.NetworkHelper;
import org.bytechen.rottenruins.overworld.difficulty.HallDifficultyAttributes;
import org.bytechen.rottenruins.overworld.registry.entities.ai.ChaseLockGoal;
import org.bytechen.rottenruins.overworld.registry.entities.ai.FaceTargetGoal;
import org.bytechen.rottenruins.overworld.registry.entities.base.AbstractRottenEntity;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.skills.CollapseEntity;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.skills.SwordAuraEntity;
import org.bytechen.rottenruins.utils.TickUtils;
import org.bytechen.rottenruins.utils.combat.RangeAttackCallback;
import org.bytechen.rottenruins.utils.combat.RangeAttackUtils;
import org.bytechen.rottenruins.utils.entity.EntityBreakUtils;
import org.bytechen.rottenruins.utils.entity.EntityParticleUtils;
import org.bytechen.rottenruins.utils.entity.SetHealthDieUnti;
import org.bytechen.rottenruins.api.infection.goal.InfectedTargetGoal;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.animation.PlayState;

import java.util.UUID;
import java.util.function.Consumer;

public class InfPlayerEntity extends BaseInfectedEntity implements RangeAttackCallback {


    private static final EntityDataAccessor<Integer> MADNESS_COOLDOWN =
            SynchedEntityData.defineId(InfPlayerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LEAP_COOLDOWN =
            SynchedEntityData.defineId(InfPlayerEntity.class, EntityDataSerializers.INT);
    /** 起手朝向同步到客户端；NaN 表示当前没有需要锁定朝向的攻击。 */
    private static final EntityDataAccessor<Float> ATTACK_FACING_YAW =
            SynchedEntityData.defineId(InfPlayerEntity.class, EntityDataSerializers.FLOAT);

    /** 大跳：冷却 15s（300 tick）、触发半径 8 格、垂直初速度 0.7、水平速度系数 0.18。 */
    private static final int LEAP_COOLDOWN_MAX = 300;
    private static final float LEAP_RANGE = 8.0f;
    private static final float LEAP_UPWARD = 0.7f;
    private static final float LEAP_H_SPEED = 0.18f;

    // 坍缩（白色星核）—— 独立于近战/剑气：不占攻击动画，也不吃 doHurtCooldown

    /** 坍缩冷却 15s：和大跳同档，玩家在近身战里稳定能见到。 */
    private static final int COLLAPSE_COOLDOWN_MAX = 300;
    /** 起手距离：改成原地蓄力后，必须等目标进到爆炸圈边缘附近才开，否则远处开读条等于白放。 */
    private static final float COLLAPSE_TRIGGER_RANGE = 9.0F;
    /** 坍缩满径（格）：与特效里那颗白色二十面体、以及伤害球半径同源。 */
    private static final float COLLAPSE_RADIUS = 6.0F;
    /** 出场 4s（80 tick）：前 3s 末地烛在 8 格内向心汇聚，最后 1s 是过渡段（白核高频脉动）。 */
    private static final int COLLAPSE_SPAWN_TICKS = 80;
    /** 持续 4s：白色填充二十面体保持，范围内每 tick 结算一次真伤。 */
    private static final int COLLAPSE_MAINTAIN_TICKS = 80;
    /** 结束 1s。 */
    private static final int COLLAPSE_END_TICKS = 20;
    /** 爆发伤害倍率（乘 effectiveAttackDamage）。 */
    private static final float COLLAPSE_DAMAGE_MULT = 3.0F;
    /** 维持阶段每 tick 的范围真伤（点）。 */
    private static final float COLLAPSE_MAINTAIN_DAMAGE = 2.0F;
    /** 爆发冲击波的击退：水平强度 / 抬升。 */
    private static final float COLLAPSE_KNOCKBACK = 1.6F;
    private static final float COLLAPSE_KNOCKBACK_UP = 0.35F;

    private int getMadnessCooldown()  { return entityData.get(MADNESS_COOLDOWN); }
    private void setMadnessCooldown(int v) { entityData.set(MADNESS_COOLDOWN, v); }
    private int getLeapCooldown()     { return entityData.get(LEAP_COOLDOWN); }
    private void setLeapCooldown(int v) { entityData.set(LEAP_COOLDOWN, v); }

    public InfPlayerEntity(EntityType<? extends BaseInfectedEntity> entityType, Level level, Consumer<AbstractRottenEntity> consumer) {
        super(entityType, level);
        consumer.accept(this);
        this.setHasWalkAnim(true);
        this.setWalkSpeed(0.32f);
        this.setRunSpeed(0.5F);
        this.setDoHurtTime(20);

        // 爆体数值全走基类默认（40% 概率、1.5 秒、10 次/秒脉冲、最大 1.4 倍）；它没有 die 动画，爆体只缩放不播死亡动画。
        this.setBurstRenderMode(BurstRenderMode.SCALE_ONLY);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 100)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, 15)
                .add(Attributes.ARMOR, 25)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE,0.8f);
    }

    @Override
    protected void registerGoals() {
        // 追击占位只占 MOVE：位移与出手由 AbstractRottenEntity#tickChase 负责，原版 MeleeAttackGoal 的出手在这里被写死为 false（空转）。
        this.goalSelector.addGoal(1, new ChaseLockGoal(this));

        this.targetSelector.addGoal(2, new InfectedTargetGoal.Builder(this)
                .targetOtherInfected(true)   // 王庭 vs 腐化：跨阵营索敌（同阵营仍被 infcore 过滤）
                .range(40.0)
                .mustSee(false)
                .filter(this)
                .build());
        this.goalSelector.addGoal(5, new RandomStrollGoal(this, 1.0D));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        this.goalSelector.addGoal(2, new FaceTargetGoal(this,40));
        super.registerGoals();
    }


    /** 剑气：5% 触发概率（百分比）、缩小速度倍率 2.0、伤害倍率 5.0、缩放倍率 1.5。 */
    private static final int SWORD_AURA_CHANCE = 5;
    private static final float SWORD_AURA_SHRINK = 2.0f;
    private static final float SWORD_AURA_DAMAGE_MULT = 5.0f;
    private static final float SWORD_AURA_SCALE = 1.5f;

    /** GUI horror shader：总时长 100 tick（~5s）、淡入 10、淡出 30。 */
    private static final int HORROR_SHADER_DURATION = 100;
    private static final int HORROR_SHADER_FADE_IN = 10;
    private static final int HORROR_SHADER_FADE_OUT = 30;

    // 命中时机不是 0.58*20 tick：GeckoLib 4 的 AnimationController 第三个构造参数是 transitionLength，
    // triggerAnim 后的头 ATTACK_TRANSITION_TICKS 个 tick 只做骨骼混合、动画时钟被钉在 0，过渡结束才开始播。
    // 所以从 triggerAnim 起算的真实延迟 = transition + 动画内命中点；hall_player.animation.json 三个招式共用这套时序。
    /** 攻击动画平滑切换 tick（0.15s）：给 movement_controller 留出混合时间。 */
    private static final int ATTACK_TRANSITION_TICKS = 3;
    /** 动画真正开始播放后到命中的时间（秒），对应 attack 动画内的命中点。 */
    private static final float ATTACK_HIT_SECONDS = 0.58F;
    private static final int ATTACK_HIT_TICK_IN_ANIM = Math.round(ATTACK_HIT_SECONDS * 20.0F);
    /** 从 triggerAnim 到结算伤害的真实延迟 = transition 补偿 + 动画内命中点 = 15 tick（0.75s）。 */
    private static final int ATTACK_HIT_DELAY_TICKS = ATTACK_TRANSITION_TICKS + ATTACK_HIT_TICK_IN_ANIM;
    /** 攻击动画长度（秒），与 hall_player.animation.json 的 animation_length 保持一致。 */
    private static final float ATTACK_ANIM_LENGTH_SECONDS = 1.2083F;
    /** 动画长度换算成 tick：向上取整，宁可多等一 tick 也别提前打断。 */
    private static final int ATTACK_ANIM_TICKS = (int) Math.ceil(ATTACK_ANIM_LENGTH_SECONDS * 20.0F);
    /** 一次攻击的总 tick = 3 + 25 = 28，用于「上一刀没播完不许重触发」。 */
    private static final int ATTACK_TOTAL_TICKS = ATTACK_TRANSITION_TICKS + ATTACK_ANIM_TICKS;

    private static final RawAnimation ANIM_ATTACK       = RawAnimation.begin().thenPlay("attack");
    private static final RawAnimation ANIM_ATTACK_LEFT  = RawAnimation.begin().thenPlay("attack_left");
    private static final RawAnimation ANIM_ATTACK_RIGHT = RawAnimation.begin().thenPlay("attack_right");

    /** 三种招式（双手 / 左手 / 右手），每次出手随机三选一；{@code animationName} 同时是 triggerableAnim 的注册名。 */
    private enum AttackVariant {
        BOTH("attack"),
        LEFT("attack_left"),
        RIGHT("attack_right");

        private final String animationName;

        AttackVariant(String animationName) {
            this.animationName = animationName;
        }
    }

    // 命中瞬间不是只打 pendingAttackTarget 一个，而是以起手锁定的方向为轴扫一个扇形：
    // 三个招式本来都是横扫 / 单臂挥砍，只打一个目标会出现「手臂从旁边怪身上扫过、它却一点血没掉」。
    /** 双手横扫扇形全角 140°，单手挥击 90°（单臂覆盖更窄）。 */
    private static final float AOE_ANGLE_BOTH = 140.0F;
    private static final float AOE_ANGLE_SINGLE = 90.0F;
    /** 单手招式的扇形中心相对目标方向的偏移（度）：+ = 角色左手侧，- = 右手侧；不偏移会让一半扇面落在身体另一侧。 */
    private static final float AOE_SINGLE_SIDE_OFFSET = 30.0F;
    /** 扇形垂直容差（格）：用碰撞箱区间而不是目标中心，坡上 / 台阶上的目标才不会被漏掉。 */
    private static final float AOE_VERTICAL_RANGE = 2.0F;
    /** 扇形半径在基类触发距离之上的额外放宽（0.75s 前摇的位移容差）；不放大出手触发距离。 */
    private static final float AOE_RADIUS_EXTRA = 1.0F;

    /** 命中倒计时：归零时结算一次伤害。仅服务端使用，不同步、不进 NBT。 */
    private int attackHitTimer;
    /** 动画总时长倒计时：>0 表示上一刀还在播，期间不允许重新触发。仅服务端使用。 */
    private int attackAnimTimer;
    /** 触发动画时锁定的目标：命中结算用它，否则前摇里目标一换人，动画朝旧目标挥、伤害却打到新目标。 */
    @Nullable
    private LivingEntity pendingAttackTarget;
    /** 起手时与 {@link #pendingAttackTarget} 同时锁定的扇形轴（水平单位向量），前摇里转身也不会让扇面跟着转。仅服务端使用。 */
    @Nullable
    private Vec3 pendingAttackDirection;
    /** 起手时锁定的扇形全角（度），与 {@link #pendingAttackDirection} 配套。仅服务端使用、不同步。 */
    private float pendingAttackAngleDegrees;

    /** 坍缩冷却剩余 tick。仅服务端使用，不同步。 */
    private int collapseCooldown;
    /** 爆发倒计时：>0 表示正在起手，减到 0 那一刻结算伤害。仅服务端使用。 */
    private int collapseBurstTimer;
    /** 维持阶段的剩余 tick：>0 时每 tick 对范围内生物结算一次真伤。仅服务端使用。 */
    private int collapseMaintainTicks;
    /** 起手时锁定的坍缩中心（目标脚下）。仅服务端使用。 */
    @Nullable
    private Vec3 collapseCenter;
    /** 正在播放的坍缩体积（假死/死亡/重放时提前收掉）。仅服务端使用。 */
    @Nullable
    private CollapseEntity collapseVolume;


    @Override
    protected boolean getAttack(LivingEntity target) {
        // 必须走 effectiveAttackDamage（含属性修饰符），不能用 getAttributeBaseValue
        float baseDamage = HallDifficultyAttributes.effectiveAttackDamage(this, 15.0F);

        if (this.getRandom().nextInt(100) < SWORD_AURA_CHANCE) {
            target.hurt(new org.bytechen.rottenruins.api.anomaly.AnomalyDamageSource(
                    this.damageSources().mobAttack(this), getUUID(),
                    org.bytechen.rottenruins.content.anomaly.HallAnomalyAttacks.HEAT_HEAVY), baseDamage * SWORD_AURA_DAMAGE_MULT);
            SwordAuraEntity.spawn(level(), target.getBoundingBox().getCenter(),
                    SWORD_AURA_SCALE, 40, SWORD_AURA_SHRINK);
        } else {
            target.hurt(this.damageSources().mobAttack(this), baseDamage);
        }

        if (target instanceof ServerPlayer player && !level().isClientSide()) {
            NetworkHelper.sendGuiShaderToPlayer(player,
                    org.bytechen.rottenruins.api.render.GuiEffectTypes.TYPE_HORROR_VORONOI,
                    UUID.randomUUID(),
                    HORROR_SHADER_DURATION,
                    HORROR_SHADER_FADE_IN,
                    HORROR_SHADER_FADE_OUT);
        }

        return true;
    }

    /** 扇形准入判定：候选目标是<b>快照</b>，前一个目标被剑气顺手打死时不该再结算第二下。 */
    @Override
    public boolean beforeHit(RangeAttackUtils.Options options, LivingEntity target) {
        return target.isAlive();
    }

    /**
     * 单个目标被扫中之后的<b>唯一伤害出口</b>：统一走 {@link #getAttack}，好让剑气、倍伤、GUI horror shader 全部复用。
     * <p>几何与过滤由工具类做，{@code damage(0.0F)} 是有意的 —— 若这里再给正数，同一目标会吃到两次伤害。</p>
     */
    @Override
    public void afterHit(RangeAttackUtils.Options options, LivingEntity target, boolean hurtSuccess) {
        // hurtSuccess 恒为 false（工具类的 hurt 没跑），能走到这里就说明几何 + 过滤 + beforeHit 都过了。
        if (target.isAlive()) {
            getAttack(target);
        }
    }

    /**
     * 出手入口：由 {@link AbstractRottenEntity#tickChase()} 在贴身且视线通时调用。<b>只触发动画 + 起倒计时 + 锁定扇形方向，
     * 不立刻造成伤害</b>；伤害在 {@link #tickAttack()} 里 triggerAnim 之后 {@link #ATTACK_HIT_DELAY_TICKS} tick 结算。
     * 扇形轴在起手这一 tick 就定下来（不读 {@code getYRot()}：FaceTargetGoal 是渐进转向，起手瞬间 yRot 还没对准）。
     */
    @Override
    protected boolean doHurtGoal(LivingEntity target) {
        if (isFakeDying() || isDeadOrDying()) return false;
        // 上一刀动画还没播完：既不重触发（会多结算一份伤害），也不返回 true（会让基类白吃一次出手窗口）。
        if (attackAnimTimer > 0) return false;

        AttackVariant[] variants = AttackVariant.values();
        AttackVariant variant = variants[this.getRandom().nextInt(variants.length)];

        Vec3 aim = horizontalDirectionTo(target);
        // 身体朝向取未偏移的目标方向，左右手的扇面偏移只影响命中几何。
        this.entityData.set(ATTACK_FACING_YAW,
                (float) (Mth.atan2(aim.z, aim.x) * (180.0D / Math.PI)) - 90.0F);
        applyAttackFacing();
        pendingAttackTarget = target;
        switch (variant) {
            case BOTH -> {
                pendingAttackDirection = aim;
                pendingAttackAngleDegrees = AOE_ANGLE_BOTH;
            }
            case LEFT -> {
                pendingAttackDirection = rotateY(aim, AOE_SINGLE_SIDE_OFFSET);
                pendingAttackAngleDegrees = AOE_ANGLE_SINGLE;
            }
            case RIGHT -> {
                pendingAttackDirection = rotateY(aim, -AOE_SINGLE_SIDE_OFFSET);
                pendingAttackAngleDegrees = AOE_ANGLE_SINGLE;
            }
        }

        attackHitTimer = ATTACK_HIT_DELAY_TICKS;
        attackAnimTimer = ATTACK_TOTAL_TICKS;
        triggerAnim("attack_controller", variant.animationName);
        return true;
    }

    /** 把水平向量绕 Y 轴旋转 {@code degrees} 度（正角 = 朝角色左侧）。参数是度，必须经 {@link Math#toRadians(double)} 换算。 */
    private static Vec3 rotateY(Vec3 direction, float degrees) {
        double radians = Math.toRadians(degrees);
        double cos = Math.cos(radians);
        double sin = Math.sin(radians);
        double x = direction.x * cos + direction.z * sin;
        double z = -direction.x * sin + direction.z * cos;
        return new Vec3(x, 0.0D, z);
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        if(target!=this.getTarget())
        {
            setMadnessCooldown(100);
        }

        super.setTarget(target);
    }

    @Override
    public void tick() {
        if(this.level().isClientSide())
        {
            clientTick();
        }
        else
        {
            serverTick();
        }
        setMadnessCooldown(getMadnessCooldown() - 1);
        setLeapCooldown(getLeapCooldown() - 1);
        super.tick();
        // AI、寻路和原版身体转向都在 super.tick 中运行；最后覆盖，双方保持同一刀的起手朝向。
        if (!isFakeDying() && !isDeadOrDying()) applyAttackFacing();
        // 坍缩蓄力期间让领域跟着本体走：位移在 super.tick 里结算，必须在它之后刷新
        if (!this.level().isClientSide() && collapseBurstTimer > 0) {
            followCollapse();
        }
    }

    private void applyAttackFacing() {
        float yaw = this.entityData.get(ATTACK_FACING_YAW);
        if (Float.isNaN(yaw)) return;
        // 保持角度连续，避免跨过 ±180° 时插值绕远路。
        this.setYRot(this.yRotO + Mth.wrapDegrees(yaw - this.yRotO));
        this.setYHeadRot(this.yHeadRotO + Mth.wrapDegrees(yaw - this.yHeadRotO));
        this.yBodyRot = this.yBodyRotO + Mth.wrapDegrees(yaw - this.yBodyRotO);
    }

    public void clientTick()
    {
        if(TickUtils.tickCountTimer(this.tickCount,10)&&getMadnessCooldown()>0)
        {
            EntityParticleUtils.spawnParticles(this, ParticleTypes.END_ROD,0.2
                    ,0.2 , 1.0f);
        }
    }

    public void serverTick()
    {
        // 攻击倒计时必须在 super.tick()（基类 tickChase → doHurtGoal 的触发点）之前推进，
        // 这样命中恰好落在 triggerAnim + ATTACK_HIT_DELAY_TICKS tick，不会被基类先后顺序多拖一 tick。
        tickAttack();
        // 坍缩与近战互不阻塞：先推进它自己的时间轴（起手 → 爆发），再走后面的常规 AI。
        tickCollapseSkill();
        // 爆体（假死）期间只播缩放：tickAttack 已在假死分支清掉残留出手状态，这里直接停手。
        if (isFakeDying()) return;
        if (TickUtils.tickCountTimer(tickCount, 20)) {
            EntityBreakUtils.breakBlocksInRange(this, 1, 2f, false);
        }
        LivingEntity target = getTarget();
        if (target != null && getLeapCooldown() <= 0 && this.onGround()
                && this.distanceToSqr(target) <= LEAP_RANGE * LEAP_RANGE) {
            performLeap(target);
        }

        if (TickUtils.tickCountTimer(tickCount, 40) && target != null) {
            setMadnessCooldown(100);
        }
    }

    /**
     * 推进攻击倒计时，是这套「动画 + 延迟命中」的唯一伤害出口：doHurtGoal 在 tick T 置满计时器，
     * 之后每 tick 减一，正好到 tick T+15 减到 0 并做扇形扫击（双手 140°；左右手各 90° 且扇面中心偏 30°；
     * 半径 = 触发距离 + {@link #AOE_RADIUS_EXTRA}），被扫到的每个目标各走一次 {@link #getAttack}。
     */
    private void tickAttack() {
        // 假死（爆体）/ 真死亡：残留状态必须清干净，否则复活或重进世界后旧的锁存可能在很远的地方炸出一刀。
        if (isFakeDying() || isDeadOrDying()) {
            attackHitTimer = 0;
            attackAnimTimer = 0;
            pendingAttackTarget = null;
            pendingAttackDirection = null;
            this.entityData.set(ATTACK_FACING_YAW, Float.NaN);
            return;
        }

        if (attackHitTimer > 0) {
            attackHitTimer--;
            if (attackHitTimer == 0) {
                // 命中瞬间：朝起手锁定的方向扫击，距离 / 角度全交给 RangeAttackUtils 的扇面判定（半径 = doHurtDistance + 1）。
                performAoeAttack();
                pendingAttackTarget = null;
                pendingAttackDirection = null;
            }
        }

        if (attackAnimTimer > 0) {
            attackAnimTimer--;
            if (attackAnimTimer == 0) {
                pendingAttackTarget = null;
                this.entityData.set(ATTACK_FACING_YAW, Float.NaN);
            }
        }
    }

    /** 在起手锁定的方向上扫一次扇形（服务端）。{@code damage} 传 0 是有意的：伤害全部由 {@link #afterHit} 逐目标结算，否则同一目标吃两倍。 */
    private void performAoeAttack() {
        if (pendingAttackDirection == null) return;

        float radius = Math.max(2.0F, getDoHurtDistance() + AOE_RADIUS_EXTRA);
        RangeAttackUtils.perform(this, RangeAttackUtils.sector()
                .origin(this.getBoundingBox().getCenter())
                .direction(pendingAttackDirection)
                .radius(radius)
                .angleDegrees(pendingAttackAngleDegrees)
                .verticalRange(AOE_VERTICAL_RANGE)
                .damage(0.0F)
                .filter(this::canHitByAoeAttack)
                .callback(this));
    }

    /**
     * 扇形过滤：主目标只要求存活 —— 0.75s 前摇里玩家可能脱离视线或威胁点数掉回阈值以下，
     * 那会出现「动画都挥到脸上了却一点伤害没有」；其余目标一律走基类的通用判定。
     */
    private boolean canHitByAoeAttack(LivingEntity target) {
        if (target == pendingAttackTarget) {
            return target.isAlive();
        }
        return canHitWithRangeAttack(target);
    }

    /** 大跳至目标位置或目标后方 */
    private void performLeap(LivingEntity target) {
        Vec3 dest;
        if (this.getRandom().nextBoolean()) {
            dest = target.position();
        } else {
            Vec3 look = target.getLookAngle().scale(-2.5);
            dest = target.position().add(look.x, 0, look.z);
        }

        Vec3 diff = dest.subtract(this.position());
        double hDist = Math.sqrt(diff.x * diff.x + diff.z * diff.z);
        double hSpeed = Math.min(hDist * LEAP_H_SPEED, 2.0);
        Vec3 vel = new Vec3(diff.x * LEAP_H_SPEED, LEAP_UPWARD, diff.z * LEAP_H_SPEED);
        this.setDeltaMovement(vel);
        this.hurtMarked = true; // 通知客户端

        this.getLookControl().setLookAt(target, 30, 30);
        this.yBodyRot = this.getYRot();

        setLeapCooldown(LEAP_COOLDOWN_MAX);

        if (level() instanceof ServerLevel serverLevel) {
            for (int i = 0; i < 20; i++) {
                serverLevel.sendParticles(ParticleTypes.END_ROD,
                        getX() + (random.nextDouble() - 0.5) * 0.6,
                        getY() + 0.1,
                        getZ() + (random.nextDouble() - 0.5) * 0.6,
                        1, 0, 0.05, 0, 0.02);
            }
        }
    }


    // ── 坍缩技能（白色星核） ─────────────────────────────────────────────

    /**
     * 坍缩时间轴：冷却 → 蓄力（3s，末地烛在 8 格内向心汇聚）→ 爆发（结算一次 6 格球形真伤，
     * 白色星核长出）→ 体积自己走完「持续 2s / 结束 1s」。
     * <p><b>蓄力期间照常行动</b>：坍缩中心钉在<b>本体脚下</b>并每 tick 跟着走（见 {@link #followCollapse()}），
     * 所以它是一个边跑边读条的移动式领域。玩家要躲的是"它脚下那 6 格"，而不是某个固定坐标。
     * 整条轴与近战/剑气/大跳互不阻塞 —— 只共用冷却字段，不占 {@code doHurtCooldown}。</p>
     */
    private void tickCollapseSkill() {
        if (collapseCooldown > 0) collapseCooldown--;

        if (collapseBurstTimer > 0 && --collapseBurstTimer == 0) {
            burstCollapse();
        }

        // 维持阶段：星核在爆发点常驻，范围内每 tick 2 点真伤
        if (collapseMaintainTicks > 0) {
            tickMaintainDamage();
        }

        // 假死（爆体）/ 真死亡 / AI 关闭：残留状态清干净，否则复活或重进世界后会在很远的地方隔空炸一发。
        if (isFakeDying() || isDeadOrDying() || isNoAi()) {
            collapseBurstTimer = 0;
            collapseMaintainTicks = 0;
            collapseCenter = null;
            discardCollapseVolume();
            return;
        }

        // 蓄力中不重新起手；位移与结算的跟手由 tick() 末尾的 followCollapse 负责。
        if (collapseBurstTimer > 0) return;

        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) return;
        if (collapseCooldown > 0) return;
        if (this.distanceToSqr(target) > COLLAPSE_TRIGGER_RANGE * COLLAPSE_TRIGGER_RANGE) return;
        castCollapse();
    }

    /** 起手：坍缩中心锁在<b>本体脚下</b>，之后每 tick 跟随本体（见 {@link #followCollapse()}），3s 后爆发。 */
    private void castCollapse() {
        Vec3 center = this.position();
        collapseCenter = center;
        collapseBurstTimer = COLLAPSE_SPAWN_TICKS;
        collapseCooldown = COLLAPSE_COOLDOWN_MAX;

        playSound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.2F, 0.7F);

        if (!(level() instanceof ServerLevel serverLevel)) return;
        discardCollapseVolume();
        // spawn 的第 9 个参数是「回调半径」；几何满径必须显式 setRadius，
        // 不写就退回实体默认 4 格（指令那侧也有同样的坑，见 CollapseCommand）。
        CollapseEntity volume = CollapseEntity.spawn(serverLevel, center,
                CollapseEntity.CollapseType.WHITE_NOVA,
                COLLAPSE_SPAWN_TICKS, COLLAPSE_MAINTAIN_TICKS, COLLAPSE_END_TICKS,
                0xFFFFFF, 0xFFFFFF, COLLAPSE_RADIUS, this, null);
        volume.setRadius(COLLAPSE_RADIUS);
        collapseVolume = volume;
    }

    /**
     * 蓄力期间让坍缩体积跟着本体走：把爆发中心刷成当前脚下位置，并把体积实体挪过去。
     * <p>必须在 {@code super.tick()} <b>之后</b>调用 —— 位移在那一层里结算，
     * 提前刷位置会让体积永远落后本体一 tick。客户端的平滑由渲染侧的 partialTick 插值补上。</p>
     */
    private void followCollapse() {
        this.collapseCenter = this.position();
        if (collapseVolume == null) return;
        if (collapseVolume.isRemoved()) {
            collapseVolume = null;
            return;
        }
        collapseVolume.setPos(this.getX(), this.getY(), this.getZ());
    }

    /**
     * 爆发结算：中心 {@link #COLLAPSE_RADIUS} 格内的非王庭单位吃一次异常伤害
     * （{@code AnomalyDamageSource} + {@code COLD_HEAVY}，护甲/抗性/无敌帧都不参与），并附带减速。
     * <p>过滤口径与近战扇形完全一致（{@link #canHitWithRangeAttack}）：创造 / 旁观 / 同阵营都不吃。</p>
     */
    private void burstCollapse() {
        Vec3 center = collapseCenter;
        if (center == null || !(level() instanceof ServerLevel serverLevel)) {
            collapseCenter = null;
            return;
        }

        float damage = HallDifficultyAttributes.effectiveAttackDamage(this, 15.0F) * COLLAPSE_DAMAGE_MULT;
        DamageSource source = new org.bytechen.rottenruins.api.anomaly.AnomalyDamageSource(
                this.damageSources().indirectMagic(this, this), getUUID(),
                org.bytechen.rottenruins.content.anomaly.HallAnomalyAttacks.COLD_HEAVY);

        AABB box = new AABB(center, center).inflate(COLLAPSE_RADIUS);
        double radiusSqr = (double) COLLAPSE_RADIUS * COLLAPSE_RADIUS;
        for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, box, this::canHitWithRangeAttack)) {
            if (victim.getBoundingBox().distanceToSqr(center) > radiusSqr) continue;
            victim.invulnerableTime = 0;
            victim.hurt(source, damage);
            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
            // 冲击波：先伤害后击退（与 RangeAttackUtils 的顺序一致，免得击退改 deltaMovement 影响命中）
            applyShockwavePush(victim, center);
        }

        // 爆发音效（collapse_burst）由 CollapseEntity 在同一个阶段切换 tick 于坍缩中心广播。
        // 原来这里的 WARDEN_SONIC_BOOM 已去掉：两声叠在一起会把爆炸 crunch 糊掉。
        serverLevel.sendParticles(ParticleTypes.END_ROD,
                center.x, center.y + 0.6D, center.z,
                40, COLLAPSE_RADIUS * 0.4D, 0.8D, COLLAPSE_RADIUS * 0.4D, 0.06D);

        // 开启维持阶段的持续伤害窗口：中心留在爆发点（星核不再跟随本体）
        collapseMaintainTicks = COLLAPSE_MAINTAIN_TICKS;
    }

    /**
     * 维持阶段的持续伤害：范围内每 tick {@link #COLLAPSE_MAINTAIN_DAMAGE} 点，
     * <b>护甲、抗性药水、伤害吸收、无敌帧全部不参与</b> —— 直接改血。
     * <p>走 {@link SetHealthDieUnti#damage}：该方法自带创造/旁观豁免 + 0 伤害受击表现，
     * 掉血会进直接伤害记账（吸血等效果能吃到），血量归零时补一次原版死亡流程，
     * 所以掉落、死亡事件、Boss 血条都照常走。</p>
     */
    private void tickMaintainDamage() {
        Vec3 center = collapseCenter;
        if (--collapseMaintainTicks <= 0) {
            collapseMaintainTicks = 0;
            collapseCenter = null;
        }
        if (center == null) return;

        AABB box = new AABB(center, center).inflate(COLLAPSE_RADIUS);
        double radiusSqr = (double) COLLAPSE_RADIUS * COLLAPSE_RADIUS;
        for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, box, this::canHitWithRangeAttack)) {
            if (victim.getBoundingBox().distanceToSqr(center) > radiusSqr) continue;
            SetHealthDieUnti.damage(victim, this, COLLAPSE_MAINTAIN_DAMAGE);
        }
    }

    /**
     * 冲击波推人：从坍缩中心向外的水平方向 + 一点抬升。
     * <p>{@code knockback} 会自己按"攻击者→受害者"算方向，这里要的是"中心→受害者"，
     * 所以直接给归一化方向；目标正好压在中心上时退回 +Z，避免零向量。</p>
     */
    private static void applyShockwavePush(LivingEntity victim, Vec3 center) {
        double dx = victim.getX() - center.x;
        double dz = victim.getZ() - center.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        if (horizontal < 1.0E-4D) {
            dx = 0.0D;
            dz = 1.0D;
        } else {
            dx /= horizontal;
            dz /= horizontal;
        }
        victim.knockback(COLLAPSE_KNOCKBACK, dx, dz);
        victim.push(0.0D, COLLAPSE_KNOCKBACK_UP, 0.0D);
    }

    private void discardCollapseVolume() {
        if (collapseVolume != null) {
            collapseVolume.discard();
            collapseVolume = null;
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return super.hurt(source, amount);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MADNESS_COOLDOWN, 0);
        builder.define(LEAP_COOLDOWN, 0);
        builder.define(ATTACK_FACING_YAW, Float.NaN);
    }

    protected static final RawAnimation ANIM_IDLE_MADNESS  = RawAnimation.begin().thenPlay("idle_madness");


    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        if (!defaultControllersEnabled) return;
        registrar.add(new AnimationController<>(this, "movement_controller", 3, state -> {
            if (isDeadOrDying() || isBurstAnimating()) return PlayState.STOP;
            if (!isActuallyMoving) { state.setControllerSpeed(getIdleAnimSpeed()); return this.entityData.get(MADNESS_COOLDOWN) > 0 ? state.setAndContinue(ANIM_IDLE_MADNESS) : state.setAndContinue(ANIM_IDLE); }
            if (hasWalkAnimation()) {
                if (isWalking()) { state.setControllerSpeed(getWalkAnimSpeed()); return state.setAndContinue(ANIM_WALK); }
                else { state.setControllerSpeed(getRunAnimSpeed()); return state.setAndContinue(ANIM_RUN); }
            }
            state.setControllerSpeed(getWalkAnimSpeed());
            return state.setAndContinue(ANIM_WALK);
        }));
        // 攻击控制器：stateHandler 恒返回 STOP，动画全由 triggerAnim 驱动。放在 movement 之后、die 之前 ——
        // GeckoLib 按注册顺序应用控制器、后者覆盖前者骨骼，攻击必须压在移动之上，否则走路会把手臂拽回去。
        AnimationController<AbstractRottenEntity> attackController =
                new AnimationController<>(this, "attack_controller", ATTACK_TRANSITION_TICKS, state -> PlayState.STOP);
        attackController.triggerableAnim("attack", ANIM_ATTACK);
        attackController.triggerableAnim("attack_left", ANIM_ATTACK_LEFT);
        attackController.triggerableAnim("attack_right", ANIM_ATTACK_RIGHT);
        registrar.add(attackController);

        AnimationController<AbstractRottenEntity> dieController =
                new AnimationController<>(this, "die_controller", 3, state ->
                        isBurstAnimating() ? state.setAndContinue(ANIM_DIE) : PlayState.STOP);
        dieController.setAnimationSpeed(getDieAnimSpeed());
        registrar.add(dieController.triggerableAnim("die_trigger", ANIM_DIE));
    }


}
