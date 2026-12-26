package org.bytechen.rottenruins.overworld.registry.entities.population.hall.apostle;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.api.anomaly.AnomalyType;
import org.bytechen.rottenruins.api.infection.IInfectedEntity;
import org.bytechen.rottenruins.api.infection.goal.InfectedTargetGoal;
import org.bytechen.rottenruins.api.render.IRenderScale;
import org.bytechen.rottenruins.core.combat.CollapsarRiftStrike;
import org.bytechen.rottenruins.gameplay.anomaly.AnomalyArc;
import org.bytechen.rottenruins.gameplay.anomaly.AnomalyRuntime;
import org.bytechen.rottenruins.network.NetworkHelper;
import org.bytechen.rottenruins.network.s2c.EffectSyncPacket;
import org.bytechen.rottenruins.overworld.difficulty.DifficultyScaleProfile;
import org.bytechen.rottenruins.overworld.difficulty.HallDifficultyEventHandler;
import org.bytechen.rottenruins.overworld.registry.entities.base.AbstractRottenEntity;
import org.bytechen.rottenruins.overworld.registry.entities.base.RottenFaction;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.skills.BlackHoleEntity;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.skills.ShockwaveEntity;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.skills.SwordAuraEntity;
import org.bytechen.rottenruins.utils.entity.DamageImmunity;
import org.bytechen.rottenruins.utils.entity.SetHealthDeath;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animatable.model.CoreGeoModel;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.core.state.BoneSnapshot;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 坍缩使徒（萨米使徒 / Collapsar）—— 地面近战型 boss。
 *
 * <p>数值与行为全部按桌面 {@code update.txt} 实现：</p>
 * <ul>
 *   <li>333 血档：初始 300 血 / 护甲 5 / 攻击 20，移速比玩家步行快 0.02；</li>
 *   <li>两阶段：一阶段血量清空后升空 5 格、2.25s–5s 回满、无敌且不可移动，7s 后落地进入二阶段（护甲 8、伤害 +20%）；</li>
 *   <li>异常弧：出生 2 层、启动后 +2 层，护盾 = 层数 × 最大生命 40%，只有损伤伤害能削盾；</li>
 *   <li>45 秒启动：启动后伤害按难度 +10%/系数，回血 +20%，攻击附加损伤；</li>
 *   <li>三套普攻 + 三套技能，技能 1/2 各 45 秒一次，普攻间隔 0.8 秒；</li>
 *   <li>距离过远时用「收窄拉长 → 消失 → 闪现 → 展开」的瞬移回到目标附近。</li>
 * </ul>
 *
 * <p>伤害走自定义管线（限伤 1/8 上限 → {@code LivingHurtEvent} → {@code setHealth} → {@code die}），
 * 与 {@link AbstractRottenEntity} 的假死/爆体系统接线保持原样。</p>
 */
public class CollapsarEntity extends BaseApostleEntity implements IRenderScale {

    // ==================== 基础数值 ====================
    private static final double MAX_HEALTH = 300.0D;
    private static final double ARMOR = 5.0D;
    private static final double ARMOR_PHASE_TWO = 8.0D;
    /** 位移速度（格/tick）：玩家步行 0.10 + 0.02。必须与构造函数里的 {@code setWalkSpeed()} 一致。 */
    private static final double MOVEMENT_SPEED = 0.12D;
    private static final double KNOCKBACK_RESISTANCE = 1.0D;
    private static final double FOLLOW_RANGE = 64.0D;
    private static final double ATTACK_DAMAGE = 20.0D;

    /** 转向速度（度/tick）。 */
    private static final float TURN_SPEED = 16.0F;
    private static final float FAST_TURN_SPEED = 24.0F;
    /** 转向死区（格）：水平距离小于这个值就保持当前朝向，不重新求解 */
    private static final double FACING_DEADZONE = 0.75D;
    /**
     * 寻路时朝向相对"移动方向"允许的最大偏角（度）。
     *
     * <p>{@code MoveControl} 每 tick 用 {@code rotlerp(getYRot(), 路径朝向, 90°)} 转头，再沿 {@code yRot} 前进。
     * 我们若把 {@code yRot} 拧到偏离路径 90° 以上，它只能转 90°，人就被顶成横着走——表现就是
     * "离目标五六格时横向漂移、不靠近"。夹在 75° 以内，位移永远沿路径，观感上仍然盯着目标。</p>
     */
    private static final float FACE_PATH_LIMIT = 75.0F;
    /** 本体横向半径（碰撞箱 2.4 宽）：update.txt 里"前方 N×M"是从身体前后缘量起的，判定框要加上它。 */
    private static final double BODY_RADIUS = 1.2D;
    private static final double ADVANCING_SLASH_LENGTH = 4.5D;
    private static final double MELEE_REACH = BODY_RADIUS + ADVANCING_SLASH_LENGTH - 0.2D;
    private static final int SKILL_FOUR_RIFT_TICK = 30;
    private static final int SKILL_FOUR_IMPACT_TICK = 35;

    // ==================== 节奏 ====================
    private static final int ACTION_RECOVER_TICKS = 8;
    private static final int SKILL_RECOVER_TICKS = 12;
    /** 技能 1（黑洞）/ 技能 2（船锚）冷却：约 45 秒 */
    private static final int SKILL_ONE_COOLDOWN = 900;
    private static final int SKILL_TWO_COOLDOWN = 900;
    /** 技能 3（斩击）冷却：12 秒 —— 其他时间靠它和普攻填 */
    private static final int SKILL_THREE_COOLDOWN = 240;
    private static final int SKILL_FOUR_COOLDOWN = 300;
    private static final int SKILL_FIVE_COOLDOWN = 400;
    private static final int COOLDOWN_HOLE = 0;
    private static final int COOLDOWN_ANCHOR = 1;
    private static final int COOLDOWN_SLASH = 2;
    private static final int COOLDOWN_FOUR = 3;
    private static final int COOLDOWN_FIVE = 4;
    /** 出生后的"启动"倒计时：45 秒，期间只普攻、不放技能 */
    private static final int ACTIVATION_TICKS = 900;

    // ==================== 阶段转换 ====================
    private static final int PHASE_TOTAL_TICKS = 140;      // phase_c 动画 7s
    private static final int PHASE_RISE_TICKS = 45;        // 2.25s 升空
    private static final int PHASE_REGEN_END_TICKS = 100;  // 2.25s → 5s 回血
    private static final double PHASE_RISE_HEIGHT = 5.0D;

    // ==================== 死亡力场（二阶段阵亡） ====================
    private static final int DEATH_FIELD_DELAY = 80;       // 倒地 4 秒
    private static final int DEATH_FIELD_DURATION = 600;   // 力场 30 秒
    private static final int DEATH_FIELD_INTERVAL = 20;    // 每秒结算一次
    private static final double DEATH_FIELD_RADIUS = 15.0D;
    /** 力场每次结算按目标最大生命的 10% 改血 */
    private static final float DEATH_FIELD_RATIO = 0.10F;

    // ==================== 瞬移 ====================
    // 消散要快：6 tick（0.3 秒）缩没，空档 4 tick，再 6 tick 在落点聚回来
    private static final int WARP_OUT_TICKS = 6;
    private static final int WARP_HOLD_TICKS = 4;
    private static final int WARP_IN_TICKS = 6;
    /** 离开之后原地残留的粒子云持续 tick 数（1.5 秒），玩家能看出"她从这儿消失的" */
    private static final int WARP_TRAIL_TICKS = 30;
    private static final int WARP_TOTAL_TICKS = WARP_OUT_TICKS + WARP_HOLD_TICKS + WARP_IN_TICKS;
    /** 瞬移冷却（tick）：5 秒 —— update.txt 要求"距离过远会多次瞬移"，太长的冷却追不上跑掉的玩家 */
    private static final int WARP_COOLDOWN = 100;
    /** 拉开这么远（格）就瞬移贴身 */
    private static final double WARP_TRIGGER_DISTANCE = 12.0D;
    private static final double WARP_ARRIVE_MIN = 6.0D;
    private static final double WARP_ARRIVE_MAX = 10.0D;
    /** 出招结束后"甩开距离"的瞬移概率：打完就后撤，别一直贴脸 */
    private static final float WARP_AWAY_CHANCE = 0.25F;
    /** 后撤落点：离目标 8–12 格 */
    private static final double WARP_AWAY_MIN = 8.0D;
    private static final double WARP_AWAY_MAX = 12.0D;

    /** 竖直弧形引力透镜：半径、出现在身前的距离、存活 tick 数（锚攻击起手 / 落锚时各来一道）。 */
    private static final float GRAVITY_LENS_RADIUS = 2.8F;
    private static final double GRAVITY_LENS_FORWARD = 2.4D;
    private static final int GRAVITY_LENS_TICKS = 16;

    // ==================== 异常弧 ====================
    private static final int ARCS_AT_BIRTH = 2;
    private static final int ARCS_ON_ACTIVATE = 2;

    // ==================== 黑洞技能 ====================
    private static final int HOLE_WINDUP_TICKS = 5 * 20;
    private static final int HOLE_RELEASE_TICKS = 20;
    private static final int HOLE_TICKS = 100;
    private static final double HOLE_HEIGHT = 3.0D;
    /** 仅用于萨米使徒施放的黑洞盘面和透镜。 */
    private static final float HOLE_VISUAL_RADIUS = 0.6F;
    /** 技能黑洞：引力半径（格）——原先 24 格会把半个屏幕的人往天上拽，收敛到 3 格。 */
    private static final float HOLE_GRAVITY_RADIUS = 3.0F;
    /** 技能黑洞：碾血半径（格），必须小于引力半径。 */
    private static final float HOLE_KILL_RADIUS = 2.0F;

    /** 同步给客户端的瞬移剩余 tick：渲染层靠它做「收窄拉长」的形变。 */
    private static final EntityDataAccessor<Integer> DATA_WARP_TICKS =
            SynchedEntityData.defineId(CollapsarEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> DATA_ACTION =
            SynchedEntityData.defineId(CollapsarEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Long> DATA_ACTION_START =
            SynchedEntityData.defineId(CollapsarEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Boolean> DATA_IN_COMBAT =
            SynchedEntityData.defineId(CollapsarEntity.class, EntityDataSerializers.BOOLEAN);

    private static final int ANIMATION_BLEND_TICKS = 6;
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");

    private enum Action {
        NONE,
        ATTACK_A("attack_a", 50, ACTION_RECOVER_TICKS),
        ATTACK_C("attack_c", 45, ACTION_RECOVER_TICKS),
        ATTACK_T("attack_t", 40, ACTION_RECOVER_TICKS),
        ATTACK_S("attack_s", 70, ACTION_RECOVER_TICKS),
        ATTACK_P("attack_p", 55, ACTION_RECOVER_TICKS),
        THROW_ANCHOR("skill_2", 55, SKILL_RECOVER_TICKS),
        LAND_ANCHOR("skill_2end", 55, SKILL_RECOVER_TICKS),
        SLASH("skill_3", 70, SKILL_RECOVER_TICKS),
        SKILL_4("skill_4", 40, SKILL_RECOVER_TICKS),
        SKILL_5("skill_5", 70, SKILL_RECOVER_TICKS),
        BLACK_HOLE("skill_1", HOLE_WINDUP_TICKS + HOLE_RELEASE_TICKS, SKILL_RECOVER_TICKS),
        PHASE("phase_c", PHASE_TOTAL_TICKS, 0);

        private static final Action[] VALUES = values();
        private final RawAnimation animation;
        private final int duration;
        private final int recovery;

        Action() {
            this.animation = null;
            this.duration = 0;
            this.recovery = 0;
        }

        Action(String animation, int duration, int recovery) {
            this.animation = RawAnimation.begin().thenPlay(animation);
            this.duration = duration;
            this.recovery = recovery;
        }
    }

    private static final List<Action> CLOSE_ATTACKS =
            List.of(Action.ATTACK_A, Action.ATTACK_C, Action.ATTACK_T, Action.ATTACK_S, Action.ATTACK_P);
    private static final List<Action> ADVANCING_ATTACKS = List.of(Action.ATTACK_S, Action.ATTACK_P);

    // ==================== 状态 ====================
    private int phase = 1;
    private int phaseTicks;
    private int attackCount;
    private int actionTicks;
    private Action action = Action.NONE;
    private Action lastMelee = Action.NONE;
    private boolean lastActionWasSkill;
    private Vec3 skillFourOrigin;
    private int actionCooldown;
    /** 出招瞬间锁定的朝向：动作期间 yRot / yBodyRot / yHeadRot 全部钉在这个值上。 */
    private float actionYaw;
    /** 我们自己维护的朝向基准（见 updateFacing）：不被 MoveControl 的寻路朝向污染。 */
    private float facingYaw;
    private final int[] skillCooldowns = new int[5];
    private int activationTicks = ACTIVATION_TICKS;
    private boolean arcsGranted;

    private int holeTicks;
    private Vec3 holePos;

    private int deathFieldTicks;
    private boolean deathFieldUsed;
    private java.util.UUID lastKiller;

    private int warpTicks;
    private int warpCooldown;
    private Vec3 warpDestination;
    /** 瞬移起点：本体缩没之后，这里还会继续撒一会儿粒子 */
    private Vec3 warpTrailPos;
    private int warpTrailTicks;

    /** 还在演出的引力透镜（每道各自倒计时，锚攻击可以叠两道）。 */
    private final List<GravityLens> gravityLenses = new ArrayList<>();

    private CollapsarAnchorEntity anchorLink;

    /** 原版 boss 血条（客户端拿到的是 {@code LerpingBossEvent}）。 */
    private final ServerBossEvent bossEvent = new ServerBossEvent(
            this.getDisplayName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);

    private float healc = 0;

    public CollapsarEntity(EntityType<? extends Monster> entityType, Level level,
                           Consumer<AbstractRottenEntity> consumer) {
        super(entityType, level);
        consumer.accept(this);
        this.moveControl = new net.minecraft.world.entity.ai.control.MoveControl(this);
        this.setNoGravity(false);
        this.setFakeDeathEnabled(false);
        this.setPersistenceRequired();
        this.setHasWalkAnim(true);
        this.setWalkSpeed((float) MOVEMENT_SPEED);
        this.setRunSpeed((float) MOVEMENT_SPEED);
        this.setWalkAnimSpeed(1.2F);
        this.setRunAnimSpeed(1.2F);
        this.setDoHurtTime(20);
        // 她有自己的转阶段与死亡力场演出：基类的"假死爆体"会在二阶段吃掉致死一击（30 tick 无敌 + 不死），
        // 结果就是玩家只看到变红/爆体、死亡力场从来没起来过。
        this.setFakeDeathEnabled(false);
        this.facingYaw = this.getYRot();
    }

    /** 资源绑定：geo / png / animation 三个文件名都是 collapsar。 */
    public static Consumer<AbstractRottenEntity> resources() {
        return entity -> {
            entity.model = ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "geo/collapsar.geo.json");
            entity.texture = ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "textures/entity/collapsar.png");
            entity.animation = ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "animations/collapsar.animation.json");
        };
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.MOVEMENT_SPEED, MOVEMENT_SPEED)
                .add(Attributes.ATTACK_DAMAGE, ATTACK_DAMAGE)   // 技能伤害不走这里，仅用于占位
                .add(Attributes.FOLLOW_RANGE, FOLLOW_RANGE)
                .add(Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_RESISTANCE);
    }

    @Override
    public void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_WARP_TICKS, 0);
        this.entityData.define(DATA_ACTION, (byte) Action.NONE.ordinal());
        this.entityData.define(DATA_ACTION_START, 0L);
        this.entityData.define(DATA_IN_COMBAT, false);
    }

    public boolean isInCombat() {
        return this.entityData.get(DATA_IN_COMBAT);
    }

    @Override
    protected void registerGoals() {
        this.targetSelector.addGoal(1, new net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(
                this, Player.class, true));
        // 走位：只把距离钉在攻击距离上（太远靠过去、贴脸退半步）。不用 MoveTowardsTargetGoal ——
        // 它其实是"走到目标周围 16 格内的随机点"，落点常落在玩家脚下。
        this.goalSelector.addGoal(2, new KeepAttackDistanceGoal(this, 1.0D));
        this.targetSelector.addGoal(3, new InfectedTargetGoal.Builder(this)
                .targetOtherInfected(true)
                .range(FOLLOW_RANGE)
                .mustSee(false)
                .filter(this)
                .build());
        // 刻意不加 FaceTargetGoal / RandomLookAroundGoal：
        //   · FaceTargetGoal 写的是 yHeadRot / yBodyRot / xRot，而 GeckoLib 只认实体 yRot，加了就是两个人在抢写；
        //   · RandomLookAroundGoal 会让人站着不动时左右乱看 —— 就是"快速摆头"的来源。
        // tickFacing 在原版移动逻辑之后统一身体和头部朝向。
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        registrar.add(new CollapsarAnimationController(this));
    }

    @Override
    public double getBoneResetTime() {
        return ANIMATION_BLEND_TICKS;
    }

    private Action syncedAction() {
        return Action.VALUES[this.entityData.get(DATA_ACTION)];
    }

    private void syncAction(Action action) {
        if (action != Action.NONE) {
            this.entityData.set(DATA_ACTION_START, this.level().getGameTime());
        }
        this.entityData.set(DATA_ACTION, (byte) action.ordinal());
    }

    /** 同一控制器混合走路、待机与出招；出招帧跟随服务端的战斗时钟。 */
    private static final class CollapsarAnimationController extends AnimationController<CollapsarEntity> {
        private Action action = Action.NONE;
        private long actionStart;
        private double actionTime;

        private CollapsarAnimationController(CollapsarEntity entity) {
            super(entity, "collapsar_controller", ANIMATION_BLEND_TICKS,
                    state -> ((CollapsarAnimationController) state.getController()).selectAnimation(state));
        }

        @Override
        public void process(CoreGeoModel<CollapsarEntity> model, AnimationState<CollapsarEntity> state,
                            Map<String, CoreGeoBone> bones, Map<String, BoneSnapshot> snapshots,
                            double seekTime, boolean crashWhenCantFindBone) {
            long start = this.animatable.entityData.get(DATA_ACTION_START);
            Action current = this.animatable.syncedAction();
            this.actionTime = Math.max(0.0D,
                    (this.animatable.level().getGameTime() - start) + state.getPartialTick());
            if (current != this.action || (current != Action.NONE && this.actionStart != start)) {
                this.action = current;
                this.actionStart = start;
                if (current != Action.NONE) {
                    this.forceAnimationReset();
                }
            }
            super.process(model, state, bones, snapshots, seekTime, crashWhenCantFindBone);
        }

        private PlayState selectAnimation(AnimationState<CollapsarEntity> state) {
            if (this.action != Action.NONE) {
                // 已过去的过渡时间不再补播。晚进入追踪范围时直接对到当前动作帧。
                if (!state.isCurrentAnimation(this.action.animation) || this.needsAnimationReload) {
                    int remaining = Math.max(0, (int) Math.ceil(ANIMATION_BLEND_TICKS - this.actionTime));
                    this.transitionLength(remaining);
                    state.setControllerSpeed(1.0F);
                }
                return state.setAndContinue(this.action.animation);
            }
            if (this.animatable.isDeadOrDying()) {
                return PlayState.STOP;
            }
            boolean moving = this.animatable.entityData.get(DATA_WARP_TICKS) == 0 && this.animatable.isActuallyMoving;
            this.transitionLength(ANIMATION_BLEND_TICKS);
            state.setControllerSpeed(moving ? this.animatable.getWalkAnimSpeed() : this.animatable.getIdleAnimSpeed());
            return state.setAndContinue(moving ? WALK : IDLE);
        }

        @Override
        protected double adjustTick(double tick) {
            double localTime = super.adjustTick(tick);
            if (this.action != Action.NONE && this.animationState == State.RUNNING) {
                // Combat spends its first ticks on the blend, then follows the server's hit frames.
                double frame = this.action == Action.PHASE ? this.actionTime : this.actionTime - ANIMATION_BLEND_TICKS;
                return Math.min(Math.max(0, frame), this.action.duration - 0.001D);
            }
            return localTime;
        }
    }

    // ==================== 受击与伤害管线 ====================

    /**
     * 自定义受击结算：血量在同步数据里，而原版 {@code actuallyHurt} 扣的是 {@code LivingEntity.health} 字段，
     * 混着用会"挨了打但血条不掉"或"血条空了却不死"。限伤夹在最后、护甲 / 抗性不参与；
     * {@code LivingHurtEvent} / {@code LivingDamageEvent} <b>必须</b>照常投递，否则友伤规则与外模组伤害数字会静默失效。
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.isFakeDying()) return false;
        if (this.level().isClientSide() || amount <= 0.0F || this.isRemoved()) return false;
        if (this.isInvulnerableTo(source)) return false;
        // 转阶段与死亡力场期间无敌：前者是演出，后者是"倒地但还没死"
        if (this.phaseTicks > 0 || this.deathFieldTicks > 0) return false;

        float limited = Math.min(amount, getMaxHealth() / 8);

        if (this.fakeDeathEnabled && this.getHealth() - limited <= 0.0F && this.tryFakeDeath()) {
            return false;
        }

        LivingHurtEvent hurtEvent = new LivingHurtEvent(this, source, limited);
        if (MinecraftForge.EVENT_BUS.post(hurtEvent)) return false;   // 可被取消（友伤规则走这条）
        limited = Math.min(hurtEvent.getAmount(), getMaxHealth() / 8);

        if (this.invulnerableTime > 10 && !source.is(DamageTypeTags.BYPASSES_COOLDOWN)) {
            if (limited <= this.lastHurt) return false;
            float delta = limited - this.lastHurt;
            this.lastHurt = limited;
            applyCustomDamage(delta, source);
            return true;
        }

        this.lastHurt = limited;
        this.invulnerableTime = 0;
        applyCustomDamage(limited, source);
        this.invulnerableTime = 20;
        return true;
    }

    @Override
    public Collection getActiveEffects() {
        Map m = new HashMap<>();
        for (MobEffect effect : activeEffects.keySet())
            if (effect.isBeneficial()) {
                m.put(effect, activeEffects.get(effect));
            }
        return m.values();
    }

    public Map<MobEffect, MobEffectInstance> getActiveEffectsMap() {
        Map m = new HashMap<>();
        for (MobEffect effect : activeEffects.keySet())
            if (effect.isBeneficial()) {
                m.put(effect, activeEffects.get(effect));
            }
        return m;
    }

    @Override
    public void setHealth(float count) {
        if (count > getHealth()) super.setHealth(count);
        if (count < getHealth()) {
            float target = Math.max(0.0F, count);
            float da = getHealth() - target;
            // 受击回血：本次伤害的 20% + 最大生命的 0.1%
            healc = da * 0.2F + getMaxHealth() * 0.001F;
            if (this.invulnerableTime > 10) return;
            super.setHealth(target);
        }
    }

    private void applyCustomDamage(float damage, DamageSource source) {
        LivingDamageEvent damageEvent = new LivingDamageEvent(this, source, damage);
        MinecraftForge.EVENT_BUS.post(damageEvent);
        float finalDamage = Math.min(damageEvent.getAmount(), getMaxHealth() / 8);

        this.setHealth(this.getHealth() - finalDamage);

        // 受击表现（原版 hurt 里做的三件事）
        this.hurtDuration = 10;
        this.hurtTime = this.hurtDuration;
        this.hurtMarked = true;
        this.level().broadcastEntityEvent(this, (byte) 2);
        this.getCombatTracker().recordDamage(source, finalDamage);

        // 受击溅血（基类钩子）：本类完整接管了 hurt、不经过 AbstractRottenEntity#hurt，所以这里显式补一次。
        this.onHurtBlood(source, finalDamage);

        if (source.getEntity() instanceof LivingEntity attacker) {
            this.setLastHurtByMob(attacker);
            if (attacker instanceof Player player) {
                this.setLastHurtByPlayer(player);
            }
        }

        if (this.getHealth() <= 0.0F) {
            if (this.phase == 1) {
                // 一阶段血量清空 = 进入转阶段演出，不能真的死（update.txt 第 3 条）
                super.setHealth(1.0F);
                this.healc = 0.0F;
                startPhaseTransition();
            } else {
                super.setHealth(0.0F);
                this.healc = 0.0F;
                this.die(source);
            }
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag nbt) {
        super.addAdditionalSaveData(nbt);
        nbt.putInt("HallPhase", this.phase);
        nbt.putInt("HallActivationTicks", this.activationTicks);
        nbt.putInt("HallAttackCount", this.attackCount);
        nbt.putBoolean("HallDeathFieldUsed", this.deathFieldUsed);
        nbt.putBoolean("HallArcsGranted", this.arcsGranted);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag nbt) {
        super.readAdditionalSaveData(nbt);
        this.phase = Math.max(1, nbt.getInt("HallPhase"));
        this.activationTicks = nbt.contains("HallActivationTicks", Tag.TAG_ANY_NUMERIC)
                ? Mth.clamp(nbt.getInt("HallActivationTicks"), 0, ACTIVATION_TICKS) : ACTIVATION_TICKS;
        this.attackCount = nbt.getInt("HallAttackCount");
        this.deathFieldUsed = nbt.getBoolean("HallDeathFieldUsed");
        this.arcsGranted = nbt.getBoolean("HallArcsGranted");
        // 演出不落盘：读盘时中断，避免重载后卡在转阶段/力场里
        this.phaseTicks = 0;
        this.deathFieldTicks = 0;
        this.cancelWarp();
        this.clearAction();
        this.anchorLink = null;
        this.facingYaw = this.getYRot();
    }

    // ==================== tick 主循环 ====================

    @Override
    public void tick() {
        // 必须在 super.tick() 之前：原版 baseTick 会检查 isDeadOrDying() 并直接走 tickDeath()
        if (this.deathFieldTicks > 0) {
            this.setHealth(1.0F);
        }
        // 转阶段同理：任何绕过 hurt 的掉血（/kill、别的模组的百分比扣血）都不能让她在演出里"死掉"
        if (this.phaseTicks > 0 && this.getHealth() <= 0.0F) {
            this.setHealth(1.0F);
        }

        super.tick();
        if (this.level().isClientSide()) return;

        if (!this.arcsGranted) {
            this.arcsGranted = true;
            AnomalyArc.grant(this, ARCS_AT_BIRTH);
        }
        tickBossEvent();
        if (this.phaseTicks <= 0 && this.isNoGravity()) {
            this.setNoGravity(false);
        }
        tickPhase();
        tickPassives();
        tickAnchorLink();
        tickWarp();
        tickGravityLenses();
        tickFacing();
        tickActions();
        tickHole();
        tickSkillCooldowns();
        LivingEntity target = this.getTarget();
        this.entityData.set(DATA_IN_COMBAT, this.isAlive() && (this.phaseTicks > 0
                || this.deathFieldTicks > 0 || (!this.isNoAi() && target != null && target.isAlive())));
        if (healc != 0 && isAlive()) {
            heal(healc);
            healc = 0;
        }
        if (getHealth() > 0) {
            deathTime = 0;
        }
    }

    /**
     * 朝向的唯一写入者。
     *
     * <p>连斩在前摇和两次出刀之间可以追踪目标。裂空斩落点确定后锁定朝向。
     * 走位时由 MoveControl 决定位移方向，这里在 {@code super.tick()} 之后更新视角。</p>
     */
    private void tickFacing() {
        if (!this.isAlive() || this.isNoAi()) return;
        LivingEntity target = this.getTarget();
        if (this.deathFieldTicks > 0 || this.phaseTicks > 0 || this.warpTicks > 0) {
            applyFacing(this.facingYaw);
            return;
        }
        if (this.actionTicks > 0) {
            int elapsed = this.action.duration - this.actionTicks;
            boolean fastTurn = this.action == Action.ATTACK_S || this.action == Action.ATTACK_P;
            boolean turnWindow = switch (this.action) {
                case ATTACK_A -> elapsed >= 15 && elapsed <= 30;
                case ATTACK_S, ATTACK_P -> true;
                case SLASH -> elapsed < 25 || (elapsed >= 31 && elapsed < 46);
                case SKILL_4 -> elapsed < SKILL_FOUR_RIFT_TICK;
                default -> false;
            };
            boolean canTurn = target != null && target.isAlive() && turnWindow;
            if (canTurn) {
                updateFacing(target, fastTurn ? FAST_TURN_SPEED : TURN_SPEED);
                this.actionYaw = this.facingYaw;
            } else {
                applyFacing(this.actionYaw);
            }
            return;
        }
        if (target == null || !target.isAlive() || this.isNoAi()) return;
        updateFacing(target);
        if (this.actionTicks > 0) {
            this.actionYaw = this.facingYaw;
        }
    }

    private void applyFacing(float yaw) {
        this.facingYaw = yaw;
        this.setYRot(yaw);
        this.setYBodyRot(yaw);
        this.setYHeadRot(yaw);
    }

    /**
     * 慢速转向，限死 {@link #TURN_SPEED} 度/tick 且用 wrapDegrees 走最短弧。
     * 水平距离小于 {@link #FACING_DEADZONE} 格不转（防止贴脸时在目标两侧来回抖）。
     */
    private void updateFacing(LivingEntity target) {
        updateFacing(target, TURN_SPEED);
    }

    private void updateFacing(LivingEntity target, float turnSpeed) {
        Float desiredYaw = null;

        if (target != null && target.isAlive()) {
            double dx = target.getX() - this.getX();
            double dz = target.getZ() - this.getZ();
            if (dx * dx + dz * dz >= FACING_DEADZONE * FACING_DEADZONE) {
                desiredYaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
            }
        } else {
            Vec3 velocity = this.getDeltaMovement();
            if (velocity.horizontalDistanceSqr() >= 1.0E-3D) {
                desiredYaw = (float) (Mth.atan2(velocity.z, velocity.x) * (180.0 / Math.PI)) - 90.0F;
            }
        }

        if (desiredYaw == null) {
            applyFacing(this.facingYaw);
            return;
        }

        // 寻路中：把"看哪儿"夹在移动方向的 FACE_PATH_LIMIT 以内，别和 MoveControl 抢 yRot。
        net.minecraft.world.level.pathfinder.Path path = this.getNavigation().getPath();
        if (path != null && !path.isDone()) {
            net.minecraft.core.BlockPos node = path.getNextNodePos();
            double nx = node.getX() + 0.5D - this.getX();
            double nz = node.getZ() + 0.5D - this.getZ();
            if (nx * nx + nz * nz > 1.0E-4D) {
                float pathYaw = (float) (Mth.atan2(nz, nx) * (180.0 / Math.PI)) - 90.0F;
                float diff = Mth.wrapDegrees(desiredYaw - pathYaw);
                if (Math.abs(diff) > FACE_PATH_LIMIT) {
                    desiredYaw = pathYaw + Math.signum(diff) * FACE_PATH_LIMIT;
                }
            }
        }

        // 用自己维护的 facingYaw 做基准：MoveControl 每个 tick 都会先把 yRot 写向寻路点，
        // 若以 getYRot() 为基准，每 tick 从"路径朝向"出发只能走 4°，永远追不上目标。
        float current = this.facingYaw;
        float step = Mth.clamp(Mth.wrapDegrees(desiredYaw - current), -turnSpeed, turnSpeed);
        applyFacing(Mth.wrapDegrees(current + step));
    }

    // ==================== 瞬移 ====================

    private void tickWarp() {
        // 起点残留的粒子云：即使她本体已经缩没了、传送走了，这片粒子还留在原地一会儿
        tickWarpTrail();
        if (this.warpTicks > 0) {
            this.warpTicks--;
            this.getNavigation().stop();
            this.setDeltaMovement(0.0D, this.getDeltaMovement().y, 0.0D);
            this.hurtMarked = true;
            int elapsed = WARP_TOTAL_TICKS - this.warpTicks;
            // 起手瞬间就在原地炸一团粒子 + 记下痕迹位置
            if (elapsed == 1) {
                this.warpTrailPos = this.position();
                this.warpTrailTicks = WARP_TRAIL_TICKS;
                warpBurst(this.warpTrailPos, 1.0F);
            }
            if (elapsed == WARP_OUT_TICKS + WARP_HOLD_TICKS && this.warpDestination != null) {
                // 已经缩没了，这时候挪位置才看不出"平移"
                this.teleportTo(this.warpDestination.x, this.warpDestination.y, this.warpDestination.z);
                warpBurst(this.position(), 0.8F);   // 落点再炸一小团，用来看清她从哪冒出来
            }
            if (elapsed > WARP_OUT_TICKS + WARP_HOLD_TICKS && elapsed < WARP_TOTAL_TICKS
                    && this.level() instanceof ServerLevel server) {
                float spread = 0.2F + 0.5F * (elapsed - WARP_OUT_TICKS - WARP_HOLD_TICKS) / WARP_IN_TICKS;
                server.sendParticles(ParticleTypes.WHITE_ASH, this.getX(), this.getY() + 1.0D, this.getZ(),
                        6, spread, spread * 1.6F, spread, 0.02D);
                server.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 1.0D, this.getZ(),
                        2, spread * 0.6F, spread, spread * 0.6F, 0.01D);
            }
            if (this.warpTicks == 0) {
                this.warpDestination = null;
            }
            this.entityData.set(DATA_WARP_TICKS, this.warpTicks);
            return;
        }
        if (this.warpCooldown > 0) this.warpCooldown--;
        tryStartWarp();
    }

    /** 起点残留粒子：每 tick 撒一小把，速度近乎为零，看起来就是"一片慢慢散开的颗粒"。 */
    private void tickWarpTrail() {
        if (this.warpTrailTicks <= 0 || this.warpTrailPos == null) return;
        this.warpTrailTicks--;
        if (!(this.level() instanceof ServerLevel server)) return;
        Vec3 p = this.warpTrailPos;
        server.sendParticles(ParticleTypes.WHITE_ASH, p.x, p.y + 1.1D, p.z, 6, 0.7D, 1.3D, 0.7D, 0.02D);
        if (this.warpTrailTicks % 4 == 0) {
            server.sendParticles(ParticleTypes.END_ROD, p.x, p.y + 1.3D, p.z, 3, 0.5D, 1.0D, 0.5D, 0.01D);
        }
    }

    /** 起手/落点的爆散粒子 + 音效。 */
    private void warpBurst(Vec3 pos, float volume) {
        if (!(this.level() instanceof ServerLevel server)) return;
        server.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y + 1.2D, pos.z,
                25, 0.7D, 1.3D, 0.7D, 0.06D);
        server.sendParticles(ParticleTypes.WHITE_ASH, pos.x, pos.y + 1.2D, pos.z,
                40, 0.9D, 1.4D, 0.9D, 0.04D);
        server.sendParticles(ParticleTypes.CLOUD, pos.x, pos.y + 1.0D, pos.z,
                10, 0.6D, 0.9D, 0.6D, 0.05D);
        server.playSound(null, pos.x, pos.y, pos.z, SoundEvents.ENDERMAN_TELEPORT,
                SoundSource.HOSTILE, volume, 0.6F);
    }

    private void tryStartWarp() {
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive() || this.isNoAi()) return;
        if (this.tickCount < 100 || this.warpCooldown > 0) return;
        if (this.actionTicks > 0 || this.phaseTicks > 0 || this.deathFieldTicks > 0 || hasPendingAnchor()) return;
        if (this.distanceToSqr(target) <= WARP_TRIGGER_DISTANCE * WARP_TRIGGER_DISTANCE) return;

        Vec3 destination = this.findWarpSpot(target, WARP_ARRIVE_MIN, WARP_ARRIVE_MAX);
        if (destination == null) return;
        beginWarp(destination);
    }

    /** 出招结束后的"闪身拉开距离"：落点比追击时的更远（8–12 格），打完就重新拉出技能射程。 */
    private void startWarpAway() {
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive() || this.isNoAi()) return;
        if (this.phaseTicks > 0 || this.deathFieldTicks > 0 || this.warpTicks > 0) return;
        Vec3 destination = this.findWarpSpot(target, WARP_AWAY_MIN, WARP_AWAY_MAX);
        if (destination == null) return;
        beginWarp(destination);
    }

    private void beginWarp(Vec3 destination) {
        if (destination == null) return;
        this.warpDestination = destination;
        this.warpTicks = WARP_TOTAL_TICKS;
        this.warpCooldown = WARP_COOLDOWN;
        this.setDeltaMovement(Vec3.ZERO);
        this.entityData.set(DATA_WARP_TICKS, this.warpTicks);
    }

    private void cancelWarp() {
        this.warpTicks = 0;
        this.warpDestination = null;
        this.entityData.set(DATA_WARP_TICKS, 0);
    }

    /** 在目标周围 {@code min–max} 格找一个不贴脸、不悬空、不卡墙的落点。 */
    private Vec3 findWarpSpot(LivingEntity target, double min, double max) {
        for (int attempt = 0; attempt < 16; attempt++) {
            double angle = this.random.nextDouble() * Math.PI * 2.0D;
            double distance = min + this.random.nextDouble() * (max - min);
            double x = target.getX() + Math.cos(angle) * distance;
            double z = target.getZ() + Math.sin(angle) * distance;
            BlockPos column = BlockPos.containing(x, target.getY(), z);
            BlockPos top = this.level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            if (Math.abs(top.getY() - target.getY()) > 12) continue;
            Vec3 candidate = new Vec3(top.getX() + 0.5D, top.getY(), top.getZ() + 0.5D);
            AABB box = this.getBoundingBox().move(candidate.subtract(this.position()));
            if (!this.level().noCollision(this, box)) continue;
            if (candidate.distanceToSqr(target.position()) < 4.0D) continue;
            return candidate;
        }
        return null;
    }

    @Override
    public Vec3 renderScale(float partialTick) {
        int warp = this.entityData.get(DATA_WARP_TICKS);
        if (warp <= 0) return new Vec3(1.0D, 1.0D, 1.0D);

        float elapsed = WARP_TOTAL_TICKS - warp + partialTick;
        float k;
        if (elapsed < WARP_OUT_TICKS) {
            k = Mth.clamp(elapsed / WARP_OUT_TICKS, 0.0F, 1.0F);
        } else if (elapsed < WARP_OUT_TICKS + WARP_HOLD_TICKS) {
            k = 1.0F;
        } else {
            k = 1.0F - Mth.clamp((elapsed - WARP_OUT_TICKS - WARP_HOLD_TICKS) / WARP_IN_TICKS, 0.0F, 1.0F);
        }
        // 快速消散：整体缩到 2% 并略微压扁，配合原地残留的粒子云，观感就是"化成一团颗粒散掉"
        float shrink = Mth.lerp(k, 1.0F, 0.02F);
        float squash = Mth.lerp(k, 1.0F, 0.55F);
        return new Vec3(shrink, shrink * squash, shrink);
    }

    private float warpElapsed(float partialTick) {
        int warp = this.entityData.get(DATA_WARP_TICKS);
        return warp <= 0 ? Float.MAX_VALUE : WARP_TOTAL_TICKS - warp + partialTick;
    }

    /** 瞬移时的周边空间扭曲球半径（首尾两段收缩/展开）。 */
    public float warpDistortionRadius(float partialTick) {
        float elapsed = warpElapsed(partialTick);
        if (elapsed >= WARP_TOTAL_TICKS) return 0.0F;
        if (elapsed < WARP_OUT_TICKS) return Mth.lerp(elapsed / WARP_OUT_TICKS, 2.4F, 0.35F);
        if (elapsed < WARP_OUT_TICKS + WARP_HOLD_TICKS) return 0.0F;
        return Mth.lerp(Mth.clamp((elapsed - WARP_OUT_TICKS - WARP_HOLD_TICKS) / WARP_IN_TICKS, 0.0F, 1.0F),
                0.35F, 2.4F);
    }

    /** 瞬移扭曲强度：消散/重聚阶段最强，空档期为 0。 */
    public float warpDistortionAlpha(float partialTick) {
        float elapsed = warpElapsed(partialTick);
        if (elapsed >= WARP_TOTAL_TICKS) return 0.0F;
        if (elapsed < WARP_OUT_TICKS) return 1.0F - elapsed / WARP_OUT_TICKS;
        if (elapsed < WARP_OUT_TICKS + WARP_HOLD_TICKS) return 0.0F;
        return 1.0F - Mth.clamp((elapsed - WARP_OUT_TICKS - WARP_HOLD_TICKS) / WARP_IN_TICKS, 0.0F, 1.0F);
    }

    /** 瞬移扭曲动画进度（0..1）。 */
    public float warpDistortionProgress(float partialTick) {
        float elapsed = warpElapsed(partialTick);
        return elapsed >= WARP_TOTAL_TICKS ? 0.0F : Mth.clamp(elapsed / WARP_TOTAL_TICKS, 0.0F, 1.0F);
    }

    // ==================== 阶段转换 ====================

    private void tickPhase() {
        if (this.phaseTicks > 0) {
            tickPhaseTransition();
            return;
        }
        if (this.phase == 1 && this.getHealth() <= 1.0F) {
            startPhaseTransition();
        }
    }

    private void startPhaseTransition() {
        this.phaseTicks = PHASE_TOTAL_TICKS;
        this.setHealth(1.0F);
        this.setNoGravity(true);
        this.setDeltaMovement(Vec3.ZERO);
        this.getNavigation().stop();
        clearAction();
        cancelWarp();
        this.anchorLink = null;
        this.deathFieldTicks = 0;
        this.clearHole();
        syncAction(Action.PHASE);
        ApostleSounds.blackHoleShockwave(this.level(), this.position());
    }

    /**
     * 7 秒转阶段演出：0–2.25s 升空 5 格，2.25–5s 在空中回满血，5–7s 落回地面，结束时切二阶段。
     * 全程无敌、不可移动（{@link #hurt} 与各 tick 分支都会提前返回）。
     */
    private void tickPhaseTransition() {
        this.phaseTicks--;
        this.getNavigation().stop();
        this.setDeltaMovement(0.0D, this.getDeltaMovement().y, 0.0D);
        this.hurtMarked = true;

        int elapsed = PHASE_TOTAL_TICKS - this.phaseTicks;
        if (elapsed <= PHASE_RISE_TICKS) {
            this.setDeltaMovement(0.0D, PHASE_RISE_HEIGHT / PHASE_RISE_TICKS, 0.0D);
            this.hurtMarked = true;
        } else if (elapsed <= PHASE_REGEN_END_TICKS) {
            this.setNoGravity(true);
            float max = this.getMaxHealth();
            float step = max / (PHASE_REGEN_END_TICKS - PHASE_RISE_TICKS);
            this.setHealth(Math.min(max, this.getHealth() + step));
        } else {
            this.setNoGravity(false);
            if (this.onGround()) {
                this.setDeltaMovement(0.0D, 0.0D, 0.0D);
            } else {
                this.setDeltaMovement(0.0D, -PHASE_RISE_HEIGHT / (PHASE_TOTAL_TICKS - PHASE_REGEN_END_TICKS), 0.0D);
                this.hurtMarked = true;
            }
        }

        if (this.phaseTicks == 0) {
            finishPhaseTransition();
        }
    }

    private void finishPhaseTransition() {
        this.phase = 2;
        syncAction(Action.NONE);
        this.setNoGravity(false);
        this.setDeltaMovement(Vec3.ZERO);
        this.setHealth(this.getMaxHealth());
        var armor = this.getAttribute(Attributes.ARMOR);
        if (armor != null) {
            armor.setBaseValue(ARMOR_PHASE_TWO);
        }
        // update.txt 第 6 条：二阶段时如果还没启动，直接启动
        if (this.activationTicks > 0) activate();
    }

    // ==================== 被动 ====================

    private void tickPassives() {
        if (this.activationTicks > 0) {
            this.activationTicks--;
            if (this.activationTicks == 0 || this.phase == 2) {
                activate();
            }
        }
        if (this.tickCount % 60 == 0 && this.deathFieldTicks <= 0 && this.phaseTicks <= 0
                && this.getHealth() > 0.0F && this.isAlive()) {
            float max = this.getMaxHealth();
            // 自然回血：每 3 秒回复 0.1% 最大生命值
            float regen = max * 0.001F;
            if (this.getHealth() < max * 0.4F) {
                regen *= 1.2F;
            }
            if (this.activationTicks <= 0) {
                regen *= 1.2F;
            }
            this.setHealth(Math.min(max, this.getHealth() + regen));
        }
    }

    /** 「启动」：45 秒后常态期结束，伤害/回血/损伤全部拉起来。 */
    private void activate() {
        this.activationTicks = 0;
        AnomalyArc.grant(this, ARCS_ON_ACTIVATE);
        ApostleSounds.finisherStormPulse(this.level(), this.position(), 1.0F);
    }

    private float hitScale() {
        float scale = 1.0F + (this.attackCount / 5) * 0.05F;
        if (this.phase == 2) {
            scale *= 1.2F;
        }
        if (this.activationTicks <= 0) {
            int tier = DifficultyScaleProfile.tierOf(HallDifficultyEventHandler.getCurrentDifficulty()).ordinal();
            scale *= 1.0F + 0.1F * (tier + 1);
        }
        return scale;
    }

    // ==================== 动作调度 ====================

    private void tickActions() {
        if (this.deathFieldTicks > 0) {
            tickDeathField();
            return;
        }
        if (!this.isAlive() || this.phaseTicks > 0) return;
        if (this.actionCooldown > 0) {
            this.actionCooldown--;
        }
        if (this.warpTicks > 0) return;
        if (this.actionTicks > 0) {
            tickActionFrame();
        }
        if (this.actionTicks > 0 || this.warpTicks > 0 || this.isNoAi()) return;
        if (tryAnchorLink() || this.actionCooldown > 0) return;

        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive()) return;

        double distance = this.distanceToSqr(target);
        if (distance > 30.0D * 30.0D) return;   // 太远：交给瞬移，不在原地空放技能

        boolean inMelee = distance <= MELEE_REACH * MELEE_REACH;
        // Alternate melee with specials in reach. A flying anchor does not block melee,
        // and landing gets first pick as soon as the current action finishes.
        if (this.activationTicks <= 0 && !hasPendingAnchor() && (!inMelee || !this.lastActionWasSkill)
                && tryStartSkill(distance, inMelee)) return;
        if (inMelee) {
            List<Action> attacks = distance <= 9.0D ? CLOSE_ATTACKS : ADVANCING_ATTACKS;
            int previous = attacks.indexOf(this.lastMelee);
            int pick = this.random.nextInt(attacks.size() - (previous >= 0 ? 1 : 0));
            if (previous >= 0 && pick >= previous) pick++;
            this.lastMelee = attacks.get(pick);
            startAction(this.lastMelee);
        }
    }

    private boolean tryStartSkill(double distance, boolean inMelee) {
        if (this.skillCooldowns[COOLDOWN_SLASH] <= 0 && inMelee) {
            this.skillCooldowns[COOLDOWN_SLASH] = SKILL_THREE_COOLDOWN;
            startAction(Action.SLASH);
            return true;
        }
        double riftReach = BODY_RADIUS + CollapsarRiftStrike.HALF_LENGTH * 2;
        if (this.skillCooldowns[COOLDOWN_FOUR] <= 0 && distance <= riftReach * riftReach) {
            startSkillFour();
            return true;
        }
        if (this.skillCooldowns[COOLDOWN_HOLE] <= 0 && distance < 20.0D * 20.0D) {
            this.skillCooldowns[COOLDOWN_HOLE] = SKILL_ONE_COOLDOWN;
            startAction(Action.BLACK_HOLE);
            return true;
        }
        if (this.skillCooldowns[COOLDOWN_ANCHOR] <= 0 && distance < 20.0D * 20.0D) {
            this.skillCooldowns[COOLDOWN_ANCHOR] = SKILL_TWO_COOLDOWN;
            startAction(Action.THROW_ANCHOR);
            return true;
        }
        if (this.skillCooldowns[COOLDOWN_FIVE] <= 0) {
            this.skillCooldowns[COOLDOWN_FIVE] = SKILL_FIVE_COOLDOWN;
            startAction(Action.SKILL_5);
            return true;
        }
        return false;
    }

    private void tickAnchorLink() {
        if (this.anchorLink == null) return;
        // 锚可能因所在区块停止模拟而不再 tick，Boss 仍须按世界时间结束等待。
        if (this.anchorLink.isAlive() && this.anchorLink.isFlightExpired()) {
            this.anchorLink.discard();
        }
        if (!this.anchorLink.isAlive()) {
            this.anchorLink = null;
        }
    }

    private boolean hasPendingAnchor() {
        return this.anchorLink != null && this.anchorLink.isAlive();
    }

    /** 投锚动画播完后，落地的船锚直接接落锚技。 */
    private boolean tryAnchorLink() {
        if (!hasPendingAnchor() || !this.anchorLink.hasLanded()) return false;

        Vec3 pos = this.anchorLink.position();
        this.teleportTo(pos.x, pos.y + 0.2D, pos.z);
        this.anchorLink.discard();
        this.anchorLink = null;
        this.getNavigation().stop();
        updateFacing(this.getTarget());
        startAction(Action.LAND_ANCHOR);
        return true;
    }

    /** Command entry point for testing the full animation, effect and hit. */
    public boolean tryStartSkillFourForTest() {
        if (this.level().isClientSide() || !this.isAlive() || this.phaseTicks > 0 || this.deathFieldTicks > 0
                || this.warpTicks > 0 || this.action == Action.SKILL_4) return false;
        applyFacing(this.getYRot());
        startSkillFour();
        return true;
    }

    private void startSkillFour() {
        this.skillCooldowns[COOLDOWN_FOUR] = SKILL_FOUR_COOLDOWN;
        startAction(Action.SKILL_4);
    }

    private void startAction(Action action) {
        this.action = action;
        this.lastActionWasSkill = !CLOSE_ATTACKS.contains(action);
        this.skillFourOrigin = null;
        this.actionYaw = this.facingYaw;
        this.actionTicks = ANIMATION_BLEND_TICKS + action.duration;
        this.actionCooldown = this.actionTicks + action.recovery;
        this.getNavigation().stop();
        this.setDeltaMovement(0.0D, this.getDeltaMovement().y, 0.0D);
        this.setSpeed(0.0F);
        syncAction(action);
        if (action == Action.BLACK_HOLE) {
            ApostleSounds.blackHoleCastStart(this.level(), blackHoleCenter());
        }
    }

    private void clearAction() {
        this.action = Action.NONE;
        this.actionTicks = 0;
        this.actionCooldown = 0;
        this.lastActionWasSkill = false;
        this.skillFourOrigin = null;
        syncAction(Action.NONE);
    }

    private void sendSkillFourRift(ServerLevel server) {
        Vec3 forward = Vec3.directionFromRotation(0, this.actionYaw);
        Vec3 center = this.position().add(forward.scale(BODY_RADIUS + CollapsarRiftStrike.HALF_LENGTH));
        var floor = server.clip(new ClipContext(center.add(0, 3, 0), center.add(0, -6, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Vec3 origin = floor.getType() == HitResult.Type.BLOCK ? floor.getLocation() : center;
        this.skillFourOrigin = origin;

        CompoundTag data = new CompoundTag();
        data.putDouble("x", origin.x);
        data.putDouble("y", origin.y);
        data.putDouble("z", origin.z);
        data.putFloat("yaw", this.actionYaw);
        data.putLong("startTick", server.getGameTime());
        data.putInt("impactDelay", SKILL_FOUR_IMPACT_TICK - SKILL_FOUR_RIFT_TICK);
        data.putString("dimension", server.dimension().location().toString());
        NetworkHelper.sendToNear(server, this.getX(), this.getY(), this.getZ(), 64.0D,
                new EffectSyncPacket(EffectSyncPacket.COLLAPSAR_RIFT, this.getUUID(), data));
    }

    private void hitSkillFourRift() {
        Vec3 center = this.skillFourOrigin;
        if (center == null) return;
        Vec3 forward = Vec3.directionFromRotation(0, this.actionYaw);
        double reach = Math.hypot(CollapsarRiftStrike.HALF_WIDTH, CollapsarRiftStrike.HALF_LENGTH);
        AABB bounds = new AABB(center.x - reach, center.y - 1, center.z - reach,
                center.x + reach, center.y + CollapsarRiftStrike.HEIGHT, center.z + reach);
        this.attackCount++;
        ApostleSounds.blackFlash(this.level(), center);
        for (LivingEntity victim : this.level().getEntitiesOfClass(LivingEntity.class, bounds,
                e -> e.isAlive() && !isHallInfected(e) && !DamageImmunity.isImmune(e))) {
            Vec3 relative = victim.position().subtract(center);
            double lateral = relative.x * forward.z - relative.z * forward.x;
            if (CollapsarRiftStrike.contains(lateral, relative.dot(forward))) {
                applyHit(victim, 40.0F, true);
            }
        }
    }

    /**
     * 动作帧：每个动作的时间轴都按 {@code update.txt} 的秒数换算成 tick。
     *
     * <p>{@code actionTicks} 包含开头的过渡时间。过渡结束后，动画第 0.75 秒的命中仍是
     * {@code elapsed == 15}。</p>
     */
    private void tickActionFrame() {
        if (this.level().getGameTime() == this.entityData.get(DATA_ACTION_START)) return;
        this.actionTicks--;
        int elapsed = this.action.duration - this.actionTicks;
        this.getNavigation().stop();
        this.setDeltaMovement(0.0D, this.getDeltaMovement().y, 0.0D);
        this.hurtMarked = true;

        switch (this.action) {
            case ATTACK_A -> {                // attack_a：0.75s 18 伤害 + 突进 0.4 格，1.5s 30 伤害
                if (elapsed == 15) {
                    // 血量生物摩擦 0.91，一次给速会被拖成约 11 倍位移：0.04 → 约 0.45 格
                    this.setDeltaMovement(this.getLookAngle().scale(0.04D));
                    this.hurtMarked = true;
                    hitFront(3.0D, 1.0D, 18.0F);
                } else if (elapsed == 30) {
                    hitFront(3.0D, 1.0D, 30.0F);
                }
            }
            case ATTACK_C -> {                // attack_c：1.25s 前方 4×3，21 伤害
                if (elapsed == 25) {
                    hitFront(4.0D, 1.5D, 21.0F);
                }
            }
            case ATTACK_T -> {                // attack_t：1.5s 前方 2×2，36 伤害
                if (elapsed == 30) {
                    hitFront(2.0D, 1.0D, 36.0F);
                }
            }
            case THROW_ANCHOR -> {            // skill_2：2s 投出船锚
                if (elapsed == 40) {
                    LivingEntity target = this.getTarget();
                    Vec3 toward = target != null ? target.position() : this.position().add(this.getLookAngle().scale(6.0D));
                    this.anchorLink = CollapsarAnchorEntity.launch((ServerLevel) this.level(), this,
                            this.position().add(0.0D, 1.6D, 0.0D), toward);
                    // 锚脱手的瞬间，身前立起一道竖直弧形引力透镜
                    spawnGravityLens();
                    // 投锚带半步前踏（约 0.4 格）：不然锚飞出去了人还钉在原地，看着像脱手不是出手
                    this.setDeltaMovement(this.getLookAngle().scale(0.035D));
                    this.hurtMarked = true;
                    ApostleSounds.slashCastStart(this.level(), this.position());
                }
            }
            case LAND_ANCHOR -> {             // skill_2end：0.5s / 2s / 2.25s 三段
                if (elapsed == 10) {
                    hitFront(2.0D, 1.0D, 20.0F);
                    spawnGravityLens();
                    // 落锚第一段砸下去时前扑半步（约 0.35 格），配合气浪读得出"砸"
                    this.setDeltaMovement(this.getLookAngle().scale(0.03D));
                    this.hurtMarked = true;
                } else if (elapsed == 40) {
                    hitAround(3.0D, 15.0F);
                } else if (elapsed == 45) {
                    blastAround(4.0D, 32.0F);
                    // 爆炸把自己往后掀开一点（约 0.3 格），避免贴脸放完就卡在玩家身上
                    this.setDeltaMovement(this.getLookAngle().scale(-0.025D));
                    this.hurtMarked = true;
                }
            }
            case SLASH -> {                   // skill_3：1.5s 27+15 爆炸，2.5s 18+位移 0.6 格，2.75s 斩击 12
                if (elapsed == 30) {
                    hitFrontWL(2.0D, ADVANCING_SLASH_LENGTH, 27.0F, true, false);
                    blastAround(2.0D, 15.0F);
                } else if (elapsed == 50) {
                    this.setDeltaMovement(this.getLookAngle().scale(0.055D));
                    this.hurtMarked = true;
                    hitFrontWL(2.0D, ADVANCING_SLASH_LENGTH, 18.0F, true, false);
                } else if (elapsed == 55) {
                    slashFront(2.0D, ADVANCING_SLASH_LENGTH, 12.0F);
                }
            }
            case BLACK_HOLE -> {
                if (elapsed < HOLE_WINDUP_TICKS) {
                    tickBlackHoleWindup(elapsed);
                } else if (elapsed == HOLE_WINDUP_TICKS) {
                    spawnBlackHole();
                    // 开洞时后撤半步（约 0.3 格）：黑洞压下来的反作用力，别让她站在洞里
                    this.setDeltaMovement(this.getLookAngle().scale(-0.025D));
                    this.hurtMarked = true;
                }
            }
            case ATTACK_S -> {                // 前两刀前踏覆盖中距离，后两刀收近
                if (elapsed == 15) {
                    stepForward();
                    hitFrontWL(4.0D, ADVANCING_SLASH_LENGTH, 25.0F, true, false);
                } else if (elapsed == 20) {
                    stepForward();
                    hitFrontWL(4.0D, ADVANCING_SLASH_LENGTH, 25.0F, true, false);
                } else if (elapsed == 35) {
                    stepForward();
                    hitFrontWL(2.0D, 4.0D, 28.0F, true, false);
                } else if (elapsed == 45) {
                    stepForward();
                    hitFrontWL(3.0D, 3.0D, 30.0F, true, false);
                }
            }
            case ATTACK_P -> {                // 前两刀前踏，最后一刀原地击飞
                if (elapsed == 20) {
                    stepForward();
                    hitFrontWL(3.0D, ADVANCING_SLASH_LENGTH, 29.0F, true, false);
                } else if (elapsed == 25) {
                    stepForward();
                    hitFrontWL(3.0D, ADVANCING_SLASH_LENGTH, 29.0F, true, false);
                } else if (elapsed == 35) {
                    hitFrontWL(2.0D, 4.0D, 24.0F, true, true);
                }
            }
            case SKILL_4 -> {
                if (elapsed == SKILL_FOUR_RIFT_TICK) {
                    if (this.level() instanceof ServerLevel server) {
                        sendSkillFourRift(server);
                    }
                } else if (elapsed == SKILL_FOUR_IMPACT_TICK) {
                    hitSkillFourRift();
                }
            }
            case SKILL_5 -> {                 // skill_5：2.25s 上空汇聚 10 倍船锚，2.5s 砸下
                if (elapsed == 45) {
                    LivingEntity target = this.getTarget();
                    Vec3 targetPos = target != null && target.isAlive()
                            ? target.position() : this.position().add(this.getLookAngle().scale(6.0D));
                    CollapsarAnchorEntity.summonGiant((ServerLevel) this.level(), this, targetPos);
                    ApostleSounds.slashCastStart(this.level(), this.position());
                }
            }
            default -> {
            }
        }

        if (this.actionTicks == 0) {
            this.action = Action.NONE;
            this.skillFourOrigin = null;
            syncAction(Action.NONE);
            LivingEntity target = this.getTarget();
            // Keep chaining while the target is in melee reach. At range the boss can still reposition.
            if (!hasPendingAnchor() && target != null && this.distanceToSqr(target) > MELEE_REACH * MELEE_REACH
                    && this.warpCooldown <= 0 && this.random.nextFloat() < WARP_AWAY_CHANCE) {
                startWarpAway();
            }
        }
    }

    // ==================== 死亡力场（二阶段阵亡演出） ====================

    /**
     * 二阶段阵亡：先倒地 4 秒（无敌、不可移动），随后展开 15 格力场 30 秒。
     * 力场期间把她打死的生物一旦死亡就立刻复活；否则力场撑满 30 秒后真正死亡。
     */
    @Override
    public void die(DamageSource source) {
        if (this.level().isClientSide()) {
            // 客户端收到的是原版的最终死亡事件，阶段切换由服务端决定。
            super.setHealth(0.0F);
            super.die(source);
            return;
        }
        // 力场演出期间不接受任何"直接死亡"（/kill、SetHealthDeath 之类绕过 hurt 的路径）
        if (this.deathFieldTicks > 0) {
            this.setHealth(1.0F);
            return;
        }
        // 一阶段不存在"真死"：血量见底一律走转阶段演出（update.txt 第 3 条）。
        // 少了这一条，任何绕过 hurt 的必杀（/kill、SetHealthDeath、别的模组）都会让她直接死掉。
        if (this.phase == 1) {
            this.setHealth(1.0F);
            if (this.phaseTicks <= 0) {
                startPhaseTransition();
            }
            return;
        }
        if (this.phase == 2 && !this.deathFieldUsed) {
            this.deathFieldUsed = true;
            this.deathFieldTicks = DEATH_FIELD_DELAY + DEATH_FIELD_DURATION;
            this.lastKiller = source.getEntity() instanceof LivingEntity killer ? killer.getUUID() : null;
            this.setHealth(1.0F);
            this.setDeltaMovement(Vec3.ZERO);
            this.getNavigation().stop();
            clearAction();
            cancelWarp();
            this.anchorLink = null;
            syncAction(Action.PHASE);
            ApostleSounds.finisherStart(this.level(), this.position());
            return;
        }
        super.die(source);
    }

    @Override
    public boolean isDeadOrDying() {
        return this.deathFieldTicks <= 0 && super.isDeadOrDying();
    }

    private void tickDeathField() {
        this.deathFieldTicks--;
        this.setHealth(1.0F);
        this.getNavigation().stop();
        this.setDeltaMovement(0.0D, this.getDeltaMovement().y, 0.0D);
        this.hurtMarked = true;

        int elapsed = DEATH_FIELD_DELAY + DEATH_FIELD_DURATION - this.deathFieldTicks;
        if (elapsed <= DEATH_FIELD_DELAY) {
            return;      // 倒地阶段
        }

        int fieldTick = elapsed - DEATH_FIELD_DELAY;
        // 第一 tick 就炸一次（倒地结束立刻见血），之后每 DEATH_FIELD_INTERVAL tick 一次
        if (fieldTick == 1 || fieldTick % DEATH_FIELD_INTERVAL == 0) {
            deathFieldPulse();
        }
        if (this.lastKiller != null && this.level() instanceof ServerLevel server) {
            Entity killer = server.getEntity(this.lastKiller);
            if (killer == null || !killer.isAlive()) {
                reviveFromDeathField();
                return;
            }
        }
        if (this.deathFieldTicks <= 0) {
            this.deathFieldTicks = 0;
            syncAction(Action.NONE);
            super.setHealth(0.0F);
            this.healc = 0.0F;
            super.die(this.skillDamageSource());
        }
    }

    private void deathFieldPulse() {
        AABB box = new AABB(this.getX() - DEATH_FIELD_RADIUS, this.getY() - 4.0D, this.getZ() - DEATH_FIELD_RADIUS,
                this.getX() + DEATH_FIELD_RADIUS, this.getY() + 6.0D, this.getZ() + DEATH_FIELD_RADIUS);
        for (LivingEntity victim : this.level().getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && !isHallInfected(e) && !DamageImmunity.isImmune(e))) {
            if (victim.distanceToSqr(this) > DEATH_FIELD_RADIUS * DEATH_FIELD_RADIUS) {
                continue;     // AABB 是方的，按半径再筛一遍
            }
            float damage = victim.getMaxHealth() * DEATH_FIELD_RATIO;
            // 双层结算：hurt() 走护甲、保护附魔、抗性与受击反馈（红屏/音效，能看见"被打到了"），
            // 再用 SetHealthDeath 补一刀不会被减伤吃掉的百分比真伤；只走 setHealth 时目标毫无反馈。
            victim.invulnerableTime = 0;
            victim.hurt(this.skillDamageSource(), damage);
            if (victim.isAlive()) {
                SetHealthDeath.apply(victim, damage * 0.5F, this.skillDamageSource());
            }
        }
        if (this.level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.PORTAL, this.getX(), this.getY() + 0.5D, this.getZ(),
                    80, DEATH_FIELD_RADIUS * 0.5D, 1.5D, DEATH_FIELD_RADIUS * 0.5D, 0.6D);
            server.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY() + 1.0D, this.getZ(),
                    6, 2.5D, 0.5D, 2.5D, 0.0D);
            ShockwaveEntity.spawn(server, this.position(), 60.0F, (float) DEATH_FIELD_RADIUS, 12, 1.0F);
            ApostleSounds.finisherStormPulse(server, this.position(),
                    1.0F - this.deathFieldTicks / (float) DEATH_FIELD_DURATION);
        }
    }

    private void reviveFromDeathField() {
        this.deathFieldTicks = 0;
        syncAction(Action.NONE);
        this.lastKiller = null;
        this.setHealth(this.getMaxHealth());
        AnomalyArc.grant(this, ARCS_ON_ACTIVATE);
        ApostleSounds.finisherEnd(this.level(), this.position());
    }

    // ==================== 伤害判定 ====================

    private void hitFront(double forward, double width, float damage) {
        // "前方 3×2" = 从身体前缘往前的 3 格：中心要加上本体半径，否则 2.4 宽的模型永远够不着
        Vec3 look = this.getLookAngle().scale(BODY_RADIUS + forward * 0.5D);
        Vec3 center = this.position().add(look);
        AABB box = new AABB(center.x - width, center.y - 1.0D, center.z - width,
                center.x + width, center.y + 3.0D, center.z + width);
        hurtVictims(box, damage, true);
        ApostleSounds.slashHit(this.level(), center, this.attackCount);
    }

    /** 前向矩形判定：width×length（宽×长），从身体前缘沿朝向往前。 */
    private void hitFrontWL(double width, double length, float damage, boolean percentHealth, boolean knockUp) {
        Vec3 dir = Vec3.directionFromRotation(0.0F, this.getYRot());
        Vec3 right = new Vec3(dir.z, 0.0D, -dir.x);
        double reach = BODY_RADIUS + length + width;
        AABB bound = new AABB(this.getX() - reach, this.getY() - 1.0D, this.getZ() - reach,
                this.getX() + reach, this.getY() + 3.0D, this.getZ() + reach);
        List<LivingEntity> victims = new ArrayList<>();
        for (LivingEntity victim : this.level().getEntitiesOfClass(LivingEntity.class, bound,
                e -> e.isAlive() && !isHallInfected(e) && !DamageImmunity.isImmune(e))) {
            Vec3 rel = victim.position().subtract(this.position());
            double forward = rel.x * dir.x + rel.z * dir.z;
            double lateral = Math.abs(rel.x * right.x + rel.z * right.z);
            if (forward < BODY_RADIUS - 0.3D || forward > BODY_RADIUS + length) continue;
            if (lateral > width * 0.5D) continue;
            victims.add(victim);
        }
        this.attackCount++;
        Vec3 center = this.position().add(dir.scale(BODY_RADIUS + length * 0.5D));
        ApostleSounds.slashHit(this.level(), center, this.attackCount);
        for (LivingEntity victim : victims) {
            applyHit(victim, damage, percentHealth);
            if (knockUp) {
                victim.knockback(0.6D, this.getX() - victim.getX(), this.getZ() - victim.getZ());
                victim.setDeltaMovement(victim.getDeltaMovement().x,
                        Math.max(victim.getDeltaMovement().y, 0.55D), victim.getDeltaMovement().z);
                victim.hurtMarked = true;
            }
        }
    }

    private void hitAround(double radius, float damage) {
        AABB box = new AABB(this.getX() - radius, this.getY() - 2.0D, this.getZ() - radius,
                this.getX() + radius, this.getY() + 3.0D, this.getZ() + radius);
        hurtVictims(box, damage, false);
    }

    private void blastAround(double radius, float damage) {
        AABB box = new AABB(this.getX() - radius, this.getY() - 2.0D, this.getZ() - radius,
                this.getX() + radius, this.getY() + 3.0D, this.getZ() + radius);
        hurtVictims(box, damage, false);
        explosionVisual(this.position().add(0.0D, 0.5D, 0.0D), (float) radius);
    }

    private void slashFront(double width, double length, float damage) {
        Vec3 direction = Vec3.directionFromRotation(0, this.getYRot());
        Vec3 center = this.position().add(direction.scale(BODY_RADIUS + length * 0.5D));
        hitFrontWL(width, length, damage, true, false);
        if (this.level() instanceof ServerLevel server) {
            SwordAuraEntity.spawnApostleSlash(server, center, 1.0F, 12.0F, 1.0F, 14, 1.6F);
        }
    }

    private void hurtVictims(AABB box, float baseDamage, boolean percentHealth) {
        // 每 5 次攻击自身伤害 +5%（update.txt 第 2 条）：一次判定算一次攻击
        this.attackCount++;
        for (LivingEntity victim : this.level().getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && !isHallInfected(e) && !DamageImmunity.isImmune(e))) {
            applyHit(victim, baseDamage, percentHealth);
        }
    }

    private void applyHit(LivingEntity victim, float baseDamage, boolean percentHealth) {
        if (percentHealth) {
            slashHealthDamage(victim, victim.getMaxHealth() * 0.05F * hitScale());
        }
        victim.invulnerableTime = 0;
        victim.hurt(this.damageSources().mobAttack(this), baseDamage * hitScale());
        AnomalyRuntime.services().addProgress(victim, AnomalyType.COLLAPSE, 1);
        if (insideHole(victim)) {
            victim.invulnerableTime = 0;
            victim.hurt(this.skillDamageSource(), baseDamage * hitScale());
        }
    }

    private void stepForward() {
        Vec3 look = this.getLookAngle();
        double h = Math.sqrt(look.x * look.x + look.z * look.z);
        if (h > 1.0E-4D) {
            this.move(MoverType.SELF, new Vec3(look.x / h * 0.6D, 0.0D, look.z / h * 0.6D));
        }
        this.hurtMarked = true;
    }

    // ==================== 引力透镜 ====================

    /** 在身前立一道竖直弧形引力透镜，{@link #GRAVITY_LENS_TICKS} tick 后散尽。 */
    private void spawnGravityLens() {
        if (!(this.level() instanceof ServerLevel server)) return;
        Vec3 forward = Vec3.directionFromRotation(0.0F, this.getYRot());
        Vec3 center = this.position()
                .add(forward.scale(GRAVITY_LENS_FORWARD))
                .add(0.0D, 0.9D, 0.0D);
        this.gravityLenses.add(new GravityLens(center, this.getYRot()));
        server.playSound(null, BlockPos.containing(center), SoundEvents.CONDUIT_ACTIVATE,
                SoundSource.HOSTILE, 0.6F, 0.7F);
    }

    private void tickGravityLenses() {
        for (int i = this.gravityLenses.size() - 1; i >= 0; i--) {
            GravityLens lens = this.gravityLenses.get(i);
            emitGravityLens(lens);
            if (--lens.ticks <= 0) {
                this.gravityLenses.remove(i);
            }
        }
    }

    /**
     * 沿 200° 的竖直圆弧撒粒子：外圈 {@code PORTAL}、内圈 {@code REVERSE_PORTAL}、偶发 {@code END_ROD}。
     *
     * <p>没有 shader 可用的近似做法——每 tick 让两层弧各自微微外扩，看上去就是空间被压弯了一圈。</p>
     */
    private void emitGravityLens(GravityLens lens) {
        if (!(this.level() instanceof ServerLevel server)) return;
        float life = (float) lens.ticks / (float) GRAVITY_LENS_TICKS;
        float radius = GRAVITY_LENS_RADIUS * (1.0F + 0.12F * (1.0F - life));
        Vec3 forward = Vec3.directionFromRotation(0.0F, lens.yaw);
        Vec3 right = new Vec3(forward.z, 0.0D, -forward.x);
        Vec3 up = new Vec3(0.0D, 1.0D, 0.0D);
        int steps = 20;
        for (int i = 0; i <= steps; i++) {
            double angle = Math.toRadians(-100.0D + 200.0D * (double) i / (double) steps);
            double sx = Math.sin(angle) * radius;
            double sy = (Math.cos(angle) - 0.4D) * radius * 0.8D;
            Vec3 point = lens.center.add(right.scale(sx)).add(up.scale(sy));
            server.sendParticles(ParticleTypes.PORTAL, point.x, point.y, point.z,
                    1, 0.0D, 0.0D, 0.0D, 0.0D);
            if (i % 2 == 0) {
                Vec3 inner = lens.center.add(right.scale(sx * 0.78D)).add(up.scale(sy * 0.78D));
                server.sendParticles(ParticleTypes.REVERSE_PORTAL, inner.x, inner.y, inner.z,
                        1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
            if (i % 5 == 0) {
                server.sendParticles(ParticleTypes.END_ROD, point.x, point.y, point.z,
                        1, 0.01D, 0.01D, 0.01D, 0.0D);
            }
        }
    }

    /** 一道还在演出的透镜：起点、朝向、剩余 tick。 */
    private static final class GravityLens {
        private final Vec3 center;
        private final float yaw;
        private int ticks = GRAVITY_LENS_TICKS;

        private GravityLens(Vec3 center, float yaw) {
            this.center = center;
            this.yaw = yaw;
        }
    }

    private boolean insideHole(LivingEntity victim) {
        return this.holeTicks > 0 && this.holePos != null
                && this.holePos.distanceToSqr(victim.position()) <= HOLE_GRAVITY_RADIUS * HOLE_GRAVITY_RADIUS;
    }

    private void explosionVisual(Vec3 center, float radius) {
        if (!(this.level() instanceof ServerLevel server)) return;
        server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y + 0.4D, center.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        server.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y + 0.5D, center.z, 18, 0.9D, 0.5D, 0.9D, 0.0D);
        server.sendParticles(ParticleTypes.LARGE_SMOKE, center.x, center.y + 0.5D, center.z, 24, 1.1D, 0.6D, 1.1D, 0.02D);
        server.playSound(null, BlockPos.containing(center), net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE,
                net.minecraft.sounds.SoundSource.HOSTILE, 2.0F, 0.5F);
    }

    // ==================== 黑洞 ====================

    private Vec3 blackHoleCenter() {
        return this.position().add(0.0D, HOLE_HEIGHT, 0.0D);
    }

    private void tickBlackHoleWindup(int elapsed) {
        if (elapsed % 4 != 0 || !(this.level() instanceof ServerLevel server)) return;
        Vec3 center = blackHoleCenter();
        float progress = elapsed / (float) HOLE_WINDUP_TICKS;
        double radius = Mth.lerp(progress, 1.35D, 0.2D);
        double angle = elapsed * 0.27D;
        double dx = Math.cos(angle) * radius;
        double dz = Math.sin(angle) * radius;
        double dy = Math.sin(angle * 0.5D) * radius * 0.35D;
        server.sendParticles(ParticleTypes.REVERSE_PORTAL, center.x + dx, center.y + dy, center.z + dz,
                2, 0.05D, 0.05D, 0.05D, 0.02D);
        server.sendParticles(ParticleTypes.REVERSE_PORTAL, center.x - dx, center.y - dy, center.z - dz,
                2, 0.05D, 0.05D, 0.05D, 0.02D);
        if (elapsed % 20 == 0) {
            ApostleSounds.blackHoleCharge(server, center, progress);
        }
    }

    private void spawnBlackHole() {
        if (!(this.level() instanceof ServerLevel server)) return;
        this.holePos = blackHoleCenter();
        this.holeTicks = HOLE_TICKS;
        // 引力半径 3 格、碾血 2 格。尾杀（死亡力场）走的是另一套震波/脉冲，不在这里生成黑洞，范围保持原样
        BlackHoleEntity.spawnSkill(server, this.holePos, HOLE_TICKS,
                        HOLE_VISUAL_RADIUS, HOLE_GRAVITY_RADIUS, HOLE_KILL_RADIUS, 3.0F, HOLE_TICKS)
                .setAnomalyAttacker(getUUID());
        ApostleSounds.blackHoleOpen(server, this.holePos);
    }

    private void tickHole() {
        if (this.holeTicks <= 0 || this.holePos == null) {
            return;
        }
        if (this.holeTicks % 20 == 0) {
            ApostleSounds.blackHoleHum(this.level(), this.holePos, this.holeTicks);
        }
        this.holeTicks--;
        if (this.holeTicks % 10 == 0 && this.level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.PORTAL,
                    this.holePos.x, this.holePos.y + 0.25D, this.holePos.z, 12, 0.25D, 0.25D, 0.25D, 0.05D);
        }
    }

    /** 清掉头顶那个"洞"的状态（转阶段 / 死亡力场 / 移除时用）。 */
    private void clearHole() {
        this.holeTicks = 0;
        this.holePos = null;
    }

    private void tickSkillCooldowns() {
        for (int i = 0; i < this.skillCooldowns.length; i++) {
            if (this.skillCooldowns[i] > 0) this.skillCooldowns[i]--;
        }
    }

    // ==================== 工具 ====================

    private static boolean isHallInfected(LivingEntity entity) {
        if (!(entity instanceof IInfectedEntity infected)) return false;
        return RottenFaction.HALL.matches(infected.getInfectionType());
    }

    private void slashHealthDamage(LivingEntity victim, float amount) {
        if (amount <= 0.0F || DamageImmunity.isImmune(victim)) {
            return;
        }
        SetHealthDeath.apply(victim, amount, skillDamageSource());
    }

    private DamageSource skillDamageSource() {
        return this.damageSources().indirectMagic(this, this);
    }

    private void tickBossEvent() {
        float max = this.getMaxHealth();
        float progress = max <= 0.0F ? 0.0F : Mth.clamp(this.getHealth() / max, 0.0F, 1.0F);
        if (progress != this.bossEvent.getProgress()) {
            this.bossEvent.setProgress(progress);
        }
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
    }

    @Override
    public float getMaxHealth() {
        return (float) this.getAttributeValue(Attributes.MAX_HEALTH) > 300
                ? (float) this.getAttributeValue(Attributes.MAX_HEALTH) : 300;
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        GroundPathNavigation navigation = new GroundPathNavigation(this, level);
        navigation.setCanOpenDoors(false);
        return navigation;
    }

    /** 追击和走位使用同一档步速。 */
    @Override
    public boolean isWalking() {
        return true;
    }

    @Override
    public void checkFallDamage(double y, boolean onGround, net.minecraft.world.level.block.state.BlockState state,
                                BlockPos pos) {
        // 不吃摔落伤害：它会从半空出生，转阶段时还会先升空 5 格再落回地面。
    }

    @Override
    public void remove(RemovalReason removalReason) {
        // 只在真死之后允许移除（活着时吞掉所有 remove 调用）。
        if (this.getHealth() <= 0.0F) {
            super.remove(removalReason);
        }
    }

    /**
     * 走位：把距离钉在攻击距离上 —— 远了靠过去，贴脸了就退半步，进了环带就站着出招。
     *
     * <p>替代 {@code MoveTowardsTargetGoal}：那个 goal 的语义其实是"目标在 within 格内时，走到目标周围 16 格内
     * 的一个随机点"（1.20.1 用 {@code DefaultRandomPos.getPosTowards(mob, 16, 7, target, PI/2)} 取点），
     * 落点随机、经常就在玩家脚下，于是这个 2.4 格宽的重装 boss 反而一直往人脸上挤。</p>
     */
    private static final class KeepAttackDistanceGoal extends net.minecraft.world.entity.ai.goal.Goal {
        /** 站位半径（格，中心到中心）：保持在两格。 */
        private static final double KEEP = 2.0D;
        /** 超过此距离时径直靠近目标，进入近距离后才横向走位。 */
        private static final double APPROACH = 3.6D;
        /** 追击上限（格）：再远就不管了，交给索敌自己丢目标 */
        private static final double CHASE_SQR = 48.0D * 48.0D;
        /** 横向换向时的移动距离（格），绕锚点左右各偏一半 */
        private static final double STRAFE_STEP = 0.5D;

        private final CollapsarEntity mob;
        private final double speed;
        private int recalcTicks;
        private int strafeDir;
        private int strafeFlipTicks;
        private double anchorAngle;
        private boolean hasAnchor;

        KeepAttackDistanceGoal(CollapsarEntity mob, double speed) {
            this.mob = mob;
            this.speed = speed;
            this.setFlags(java.util.EnumSet.of(net.minecraft.world.entity.ai.goal.Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.mob.getTarget();
            if (target == null || !target.isAlive() || this.mob.actionTicks > 0
                    || this.mob.deathFieldTicks > 0 || this.mob.phaseTicks > 0 || this.mob.warpTicks > 0) {
                return false;
            }
            return this.mob.distanceToSqr(target) < CHASE_SQR;
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity target = this.mob.getTarget();
            if (target == null || !target.isAlive() || this.mob.actionTicks > 0
                    || this.mob.deathFieldTicks > 0 || this.mob.phaseTicks > 0 || this.mob.warpTicks > 0) {
                return false;
            }
            return this.mob.distanceToSqr(target) < CHASE_SQR;
        }

        @Override
        public void start() {
            this.recalcTicks = 0;
            this.strafeDir = this.mob.getRandom().nextBoolean() ? 1 : -1;
            this.strafeFlipTicks = 10 + this.mob.getRandom().nextInt(15);
            this.hasAnchor = false;
        }

        @Override
        public void stop() {
            this.mob.getNavigation().stop();
        }

        @Override
        public void tick() {
            LivingEntity target = this.mob.getTarget();
            if (target == null) return;
            if (this.recalcTicks > 0) {
                this.recalcTicks--;
                return;
            }
            this.recalcTicks = 4;
            if (--this.strafeFlipTicks <= 0) {
                this.strafeDir = -this.strafeDir;
                this.strafeFlipTicks = 10 + this.mob.getRandom().nextInt(15);
            }
            Vec3 ring = this.ringPoint(target);
            var navigation = this.mob.getNavigation();
            if (!navigation.moveTo(ring.x, ring.y, ring.z, this.speed)
                    && this.mob.distanceToSqr(target) > APPROACH * APPROACH) {
                navigation.moveTo(target, this.speed);
            }
        }

        /**
         * 落点：绕着目标左右平移，远时逼近、近时后撤。
         */
        private Vec3 ringPoint(LivingEntity target) {
            Vec3 pos = this.mob.position();
            Vec3 center = target.position();
            double dx = pos.x - center.x;
            double dz = pos.z - center.z;
            double len = Math.sqrt(dx * dx + dz * dz);
            double angle;
            if (len < 1.0E-3D) {
                angle = this.mob.getRandom().nextDouble() * Math.PI * 2.0D;
            } else {
                angle = Math.atan2(dz, dx);
            }
            if (len > APPROACH) {
                // Aim along the direct approach, far enough ahead to reach a different path node.
                this.anchorAngle = angle;
                this.hasAnchor = true;
            } else {
                if (!this.hasAnchor) {
                    this.anchorAngle = angle;
                    this.hasAnchor = true;
                }
                angle = this.anchorAngle + this.strafeDir * (STRAFE_STEP * 0.5D / KEEP);
            }
            return new Vec3(center.x + Math.cos(angle) * KEEP, center.y, center.z + Math.sin(angle) * KEEP);
        }
    }
}
