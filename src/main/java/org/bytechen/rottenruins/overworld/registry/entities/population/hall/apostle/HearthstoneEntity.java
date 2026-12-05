package org.bytechen.rottenruins.overworld.registry.entities.population.hall.apostle;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.bytechen.rottenruins.api.anomaly.AnomalyDamageSource;
import org.bytechen.rottenruins.api.infection.IInfectedEntity;
import org.bytechen.rottenruins.api.infection.goal.InfectedTargetGoal;
import org.bytechen.rottenruins.gameplay.infection.difficulty.DifficultyHelper;
import org.bytechen.rottenruins.event.impl.HearthstoneAuraEvents;
import org.bytechen.rottenruins.overworld.difficulty.DifficultyScaleProfile;
import org.bytechen.rottenruins.overworld.registry.EntityTypeRegistry;
import org.bytechen.rottenruins.overworld.registry.entities.base.AbstractRottenEntity;
import org.bytechen.rottenruins.overworld.registry.entities.base.RottenFaction;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.ecological.BaseEcologicalEntity;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.skills.CollapseEntity;
import org.bytechen.rottenruins.utils.entity.DamageImmunity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * <b>王庭炉石</b> —— 王庭阵营支援型 boss：自己几乎不打人，靠治疗 / 减伤 / 强化把一片骸物变成打不死的墙，
 * 并用「王庭坍缩」压住领域里的非骸物。基础数值：生命 103 / 护甲 7 / 攻击力 11（使徒不近战，攻击力只作
 * 技能的换算基准，例如治疗量 = 攻击力 × 难度系数）。本类里「同类 / 骸物」一律指王庭阵营
 * （{@link RottenFaction#isHall}）；强化/削弱按字面倍率实现（削弱 = 敌方输出 × max(0, 1 − 倍率)）。
 * 过载（释放坍缩系有 24% 概率，持续 30 秒）：不能再放坍缩系、减伤光环失效、改为把自己受的伤按人数分给附近骸物。
 */
public class HearthstoneEntity extends BaseEcologicalEntity {

    // 基础数值

    private static final double MAX_HEALTH = 103.0D;
    private static final double ARMOR = 7.0D;
    private static final double ATTACK_DAMAGE = 11.0D;
    private static final double MOVEMENT_SPEED = 0.23D;
    private static final double FOLLOW_RANGE = 48.0D;
    private static final double KNOCKBACK_RESISTANCE = 0.6D;

    // 光环 / 过载 / 绑定

    /** 光环半径（格）：治疗、减伤、强化、削弱共用。 */
    private static final double AURA_RADIUS = 12.0D;

    /** 每次释放坍缩系技能触发过载的概率。 */
    private static final float OVERLOAD_CHANCE = 0.24F;

    /** 过载持续（tick）：30 秒。 */
    private static final int OVERLOAD_TICKS = 30 * 20;

    /** 绑定搜索半径（格）。 */
    private static final double BIND_RADIUS = 32.0D;

    /** 绑定检查间隔（tick）。 */
    private static final int BIND_CHECK_INTERVAL = 40;

    /** 跟随绑定目标时，超过这个距离才开始主动靠近。 */
    private static final double FOLLOW_START_DISTANCE = 6.0D;

    // 冲击（后缩 → 冲锋撞击）

    /**
     * 起手后缩的时长（tick，0.6 秒）。
     * <p>这是<b>玩家唯一的躲避窗口</b>：这段时间里冲锋方向已经锁死并画在地上，
     * 但炉石还没有位移，横向让开 2 格就不会被撞到。</p>
     */
    private static final int IMPACT_WINDUP_TICKS = 12;

    /** 后缩速度（格/tick）：12 tick × 0.25 ≈ 后撤 3 格。 */
    private static final double IMPACT_PULL_SPEED = 0.25D;

    /** 冲锋速度（格/tick）：0.8 ≈ 16 格/秒，比玩家疾跑快得多，但方向不再改写。 */
    private static final double IMPACT_CHARGE_SPEED = 0.8D;

    /** 冲锋最长时长（tick）：0.8 × 20 = 16 格，够不到就自然收招。 */
    private static final int IMPACT_CHARGE_TICKS = 20;

    /** 撞击/撞墙后的硬直（tick，0.8 秒）：这段不动也不放技能，是玩家的反打窗口。 */
    private static final int IMPACT_RECOVER_TICKS = 16;

    /** 冲锋的起手距离下限/上限（格）：太近来不及拉开、太远撞不到。 */
    private static final double IMPACT_MIN_DISTANCE = 4.0D;
    private static final double IMPACT_MAX_DISTANCE = 26.0D;

    /** 撞击伤害 = 攻击力 × 它（走普通攻击伤害源，护甲与盾牌仍然生效）。 */
    private static final float IMPACT_DAMAGE_MULTIPLIER = 1.5F;

    /** 撞击把目标推出去的速度（格/tick）。 */
    private static final double IMPACT_KNOCKBACK = 1.1D;

    // 同步数据（给将来的渲染/UI 用；逻辑判定一律走服务端字段）

    private static final EntityDataAccessor<Integer> DATA_OVERLOAD_UNTIL =
            SynchedEntityData.defineId(HearthstoneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_COLLAPSE_VARIANT =
            SynchedEntityData.defineId(HearthstoneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_COLLAPSE_UNTIL =
            SynchedEntityData.defineId(HearthstoneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_PHANTOM =
            SynchedEntityData.defineId(HearthstoneEntity.class, EntityDataSerializers.BOOLEAN);

    // 技能与坍缩系变体

    /** 技能表。坍缩系全部来自同一个实现，只是参数不同。 */
    public enum Skill {
        HEAL(200),
        AMPLIFY(400),
        WEAKEN(400),
        /** 王庭坍缩：标准领域。 */
        COLLAPSE(360),
        /** 坍缩治疗（难度4）：同领域，但把伤害全部变成治疗。 */
        COLLAPSE_HEAL(400),
        /** 坍缩子弹（难度4）：范围很小、跟着目标走。 */
        COLLAPSE_BULLET(300),
        /** 坍缩奇点（难度4）：范围更大。 */
        COLLAPSE_SINGULARITY(480),
        /** 坍缩崩坏（难度4）：更大更强，但自己持续掉 2% 血。 */
        COLLAPSE_BREAKDOWN(600),
        /** 幻影（难度4）：召唤 2~3 个继承本体数值的分身。 */
        PHANTOM(600),
        /** 冲击：后缩起手 → 沿<b>锁定的方向</b>高速冲锋撞击。方向不在冲程中修正，玩家可以侧让躲开。 */
        IMPACT(300),
        /** 空间移动：无视距离贴到目标身边。 */
        BLINK(200);

        private final int cooldownTicks;

        Skill(int cooldownTicks) {
            this.cooldownTicks = cooldownTicks;
        }

        public int cooldownTicks() {
            return cooldownTicks;
        }

        public boolean isCollapse() {
            return this == COLLAPSE || this == COLLAPSE_HEAL || this == COLLAPSE_BULLET
                    || this == COLLAPSE_SINGULARITY || this == COLLAPSE_BREAKDOWN;
        }
    }

    /** 坍缩领域的参数。所有"坍缩X"变体都是它的一组取值。 */
    private record CollapseSpec(double radius, float damageScale, boolean healOnly,
                                float selfHealthCostPerSecond, int durationTicks,
                                boolean trackTarget, ParticleKind particle) {
    }

    /** 领域表现用的粒子风格（纯客户端表现，判定与它无关）。 */
    private enum ParticleKind {
        STANDARD, HEAL, BULLET, SINGULARITY, SMOKE
    }

    private static final CollapseSpec COLLAPSE_STANDARD =
            new CollapseSpec(8.0D, 1.0F, false, 0.0F, 100, false, ParticleKind.STANDARD);
    private static final CollapseSpec COLLAPSE_HEAL_SPEC =
            new CollapseSpec(8.0D, 1.0F, true, 0.0F, 120, false, ParticleKind.HEAL);
    private static final CollapseSpec COLLAPSE_BULLET_SPEC =
            new CollapseSpec(3.0D, 0.8F, false, 0.0F, 100, true, ParticleKind.BULLET);
    private static final CollapseSpec COLLAPSE_SINGULARITY_SPEC =
            new CollapseSpec(14.0D, 1.2F, false, 0.0F, 140, false, ParticleKind.SINGULARITY);
    private static final CollapseSpec COLLAPSE_BREAKDOWN_SPEC =
            new CollapseSpec(11.0D, 1.6F, false, 0.02F, 160, false, ParticleKind.SMOKE);

    // 难度系数

    /** 一档难度的全部系数（集中在一张表里，调平衡只看这里）。 */
    public enum Scaling {
        EASY(0.10F, 0.20F, 0.80F, 0.5F, 1.0F, 0.70F),
        NORMAL(0.10F, 0.20F, 0.80F, 0.5F, 1.0F, 0.70F),
        HARD(0.25F, 0.30F, 1.00F, 2.0F, 2.5F, 0.90F),
        INCOMPREHENSIBLE(0.40F, 0.40F, 1.30F, 2.0F, 3.0F, 1.10F);

        /** 自身对远程/魔法伤害的减伤比例。 */
        private final float rangedMagicReduction;
        /** ※减伤光环给骸物的减伤比例。 */
        private final float auraReduction;
        /** 治疗量 = 攻击力 × 它。 */
        private final float healOfAttack;
        /** 强化登记的「输出倍率」（按需求方的字面口径）。 */
        private final float amplifyMultiplier;
        /** 削弱的强度：敌方输出 × max(0, 1 − 它)。 */
        private final float weakenAmount;
        /** 幻影继承本体的数值比例。 */
        private final float phantomScale;

        Scaling(float rangedMagicReduction, float auraReduction, float healOfAttack,
                float amplifyMultiplier, float weakenAmount, float phantomScale) {
            this.rangedMagicReduction = rangedMagicReduction;
            this.auraReduction = auraReduction;
            this.healOfAttack = healOfAttack;
            this.amplifyMultiplier = amplifyMultiplier;
            this.weakenAmount = weakenAmount;
            this.phantomScale = phantomScale;
        }

        public float rangedMagicReduction() {
            return rangedMagicReduction;
        }

        public float auraReduction() {
            return auraReduction;
        }

        public float healOfAttack() {
            return healOfAttack;
        }

        public float amplifyMultiplier() {
            return amplifyMultiplier;
        }

        /** 敌方输出的剩余倍率：{@code max(0, 1 − weakenAmount)}。 */
        public float enemyOutgoingMultiplier() {
            return Math.max(0.0F, 1.0F - weakenAmount);
        }

        public float phantomScale() {
            return phantomScale;
        }

        /** 难度4（INCOMPREHENSIBLE）才有全部坍缩变体与幻影。 */
        public boolean hasUltimateSkills() {
            return this == INCOMPREHENSIBLE;
        }

        public static Scaling of(@Nullable DifficultyScaleProfile.Tier tier) {
            if (tier == null) {
                return NORMAL;
            }
            return switch (tier) {
                case EASY -> EASY;
                case NORMAL -> NORMAL;
                case HARD -> HARD;
                case INCOMPREHENSIBLE -> INCOMPREHENSIBLE;
            };
        }
    }

    // 运行时状态（服务端权威）

    private final Map<Skill, Integer> cooldowns = new EnumMap<>(Skill.class);

    /** 过载到什么时候（世界时间）。0 = 没过载。 */
    private long overloadUntil;

    /** 当前领域结束时刻与参数；{@code null} = 没有领域。 */
    private long collapseUntil;
    @Nullable
    private CollapseSpec collapseSpec;
    private double collapseX;
    private double collapseY;
    private double collapseZ;
    private int collapsePulseTicks;

    /** 坍缩体积（正十二面体）的几何实体；同一时间只保留一个。 */
    @Nullable
    private CollapseEntity collapseVolume;
    /** 本次塌缩的实际半径（由碰撞箱算出），伤害判定与粒子范围都用它。 */
    private float collapseRadius = 4.0F;
    /** 体积完全展开的时刻（游戏刻）；在它之前领域还不结算伤害。 */
    private long collapseArmedAt;

    /** 体积从生物体内"长出来"的时长（刻）。 */
    private static final int COLLAPSE_GROW_TICKS = 20;
    /** 每个区块最多存在几个坍缩体积，与客户端的渲染预算保持一致。 */
    private static final int COLLAPSE_VOLUMES_PER_CHUNK = 2;

    /** 绑定目标（另一个王庭炉石）。 */
    @Nullable
    private UUID boundTo;

    private boolean phantom;
    private int bindCheckTicks;

    /**
     * 冲击的四个阶段。方向只在 {@link #startImpact} 里定一次，冲程中绝不重算 ——
     * 这就是"玩家有躲的机会"的结构保证：看见后缩之后往哪边让都是安全的。
     */
    private enum ImpactPhase {
        /** 没在放冲击。 */
        NONE,
        /** 起手：原地后缩 + 画出冲锋线。 */
        WINDUP,
        /** 冲程：沿锁定的 {@link #impactDir} 高速位移，撞到就结算。 */
        CHARGE,
        /** 收招硬直：减速停住，不放技能。 */
        RECOVER
    }

    private ImpactPhase impactPhase = ImpactPhase.NONE;

    /** 锁定的冲锋方向（世界坐标单位向量）。{@link ImpactPhase#NONE} 时无意义。 */
    private Vec3 impactDir = Vec3.ZERO;

    /** 当前阶段的剩余 tick。 */
    private int impactTicks;

    /**
     * 本 tick 开始时的坐标（每 tick 在 {@code super.aiStep()} 之前记录）—— 撞击扫描的体积起点。
     *
     * <p>不用 {@code Entity#xo/yo/zo}：那三个字段只在传送/读档时由 {@code setOldPosAndRot} 写入，
     * {@code move()} 并不维护它们，拿来算"上一 tick 的位置"会得到过时甚至恒等的值。</p>
     */
    private double prevTickX;
    private double prevTickY;
    private double prevTickZ;

    public HearthstoneEntity(@NotNull EntityType<? extends Monster> type, @NotNull Level level) {
        super(type, level);
        this.xpReward = 120;
        // 与城墙同一个直接父类（BaseEcologicalEntity），父类那两行原本由使徒父类设置
        this.setDoHurtDistance(0.0F);
        this.setFakeDeathEnabled(false);
        // 会飞：空中跟随其他王庭生物
        this.moveControl = new FlyingMoveControl(this, 20, true);
        this.setNoGravity(true);
    }

    public HearthstoneEntity(@NotNull EntityType<? extends Monster> type, @NotNull Level level,
                             @NotNull Consumer<AbstractRottenEntity> resources) {
        this(type, level);
        resources.accept(this);
    }

    /** 实体资源（geo / 贴图 / 动画）。模型资源由美术提供，路径按惯例 {@code <名字>.geo.json} 等。 */
    public static Consumer<AbstractRottenEntity> resources() {
        return EntityTypeRegistry.defaultResources("hearthstone");
    }

    public static AttributeSupplier.Builder createAttributes() {
        return AbstractRottenEntity.createBaseAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.ATTACK_DAMAGE, ATTACK_DAMAGE)
                .add(Attributes.MOVEMENT_SPEED, MOVEMENT_SPEED)
                // 飞行必须登记飞行速度，否则 FlyingMoveControl 每 tick 读它时直接抛
                // IllegalArgumentException: Can't find attribute minecraft:generic.flying_speed
                .add(Attributes.FLYING_SPEED, MOVEMENT_SPEED)
                .add(Attributes.FOLLOW_RANGE, FOLLOW_RANGE)
                .add(Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_RESISTANCE);
    }

    /** 飞行单位：空中跟随需要三维寻路，地面寻路会一直卡在"到不了"。 */
    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation navigation = new FlyingPathNavigation(this, level);
        navigation.setCanOpenDoors(false);
        return navigation;
    }

    // 同步数据

    @Override
    public void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_OVERLOAD_UNTIL, 0);
        this.entityData.define(DATA_COLLAPSE_VARIANT, -1);
        this.entityData.define(DATA_COLLAPSE_UNTIL, 0);
        this.entityData.define(DATA_PHANTOM, false);
    }

    public boolean isPhantom() {
        return this.entityData.get(DATA_PHANTOM);
    }

    private void setPhantom(boolean value) {
        this.phantom = value;
        this.entityData.set(DATA_PHANTOM, value);
    }

    /** 客户端可读：过载剩余 tick（0 = 没过载）。供渲染/UI 用。 */
    public int getOverloadRemainingTicks() {
        return Math.max(0, this.entityData.get(DATA_OVERLOAD_UNTIL));
    }

    /** 客户端可读：当前领域变体序号（-1 = 没有领域）。 */
    public int getCollapseVariant() {
        return this.entityData.get(DATA_COLLAPSE_VARIANT);
    }

    // Goals

    @Override
    protected void registerGoals() {
        this.targetSelector.addGoal(2, new InfectedTargetGoal.Builder(this)
                .targetOtherInfected(true)   // 王庭 vs 腐化：跨阵营索敌（同阵营仍被 infcore 过滤）
                .range(FOLLOW_RANGE)
                .mustSee(false)
                .filter(this)
                .build());
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    // 难度

    /** 当前世界的难度系数。每 tick 现算（难度可以被命令中途改，不缓存到字段里）。 */
    @NotNull
    public Scaling scaling() {
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return Scaling.NORMAL;
        }
        return Scaling.of(DifficultyScaleProfile.tierOf(
                DifficultyHelper.getDifficulty(serverLevel)));
    }

    // 主循环

    @Override
    public void aiStep() {
        // 冲击相位必须在 super.aiStep 之前推进：travel 会读 impactPhase 决定本 tick 的位移，
        // 而 travel 就发生在 super.aiStep 里面。晚一步推进，后缩/冲锋会整体慢一拍。
        if (!this.level().isClientSide()) {
            this.prevTickX = this.getX();
            this.prevTickY = this.getY();
            this.prevTickZ = this.getZ();
            tickImpactPhase();
        }
        super.aiStep();
        if (this.level().isClientSide()) {
            return;
        }

        long now = this.level().getGameTime();
        tickCooldowns();
        tickOverloadDisplay(now);
        tickAura();
        tickCollapse(now);
        tickBinding(now);

        if (impactPhase != ImpactPhase.NONE) {
            // 冲程中撞到了就结算；撞墙/killed 由 tickImpactPhase 的计时兜底。
            resolveImpactContact();
        } else if (!isPhantom()) {
            // 幻影只是复制体：不再召唤幻影、不绑定、不共享伤害
            tryCastNextSkill(now);
        }
    }

    /**
     * 冲击三段的位移统一在这里给：后缩 / 冲锋 / 收招减速。
     *
     * <p>写在 {@code travel} 而不是 {@code aiStep} 末尾，是因为只有这里能保证
     * "本 tick 设的 delta 就是本 tick 实际消耗的那一份"：{@code MoveControl} 在 aiStep 里
     * 已经写过 speed/zza，晚一步设置会被下一 tick 的 {@code moveRelative} 再叠一层，
     * 冲锋距离直接翻倍。输入向量同时换成 {@link Vec3#ZERO}，防止寻路在既定方向上补偏移。</p>
     */
    @Override
    public void travel(Vec3 travelVector) {
        if (!this.level().isClientSide()) {
            switch (impactPhase) {
                case WINDUP -> this.setDeltaMovement(impactDir.scale(-IMPACT_PULL_SPEED));
                case CHARGE -> this.setDeltaMovement(impactDir.scale(IMPACT_CHARGE_SPEED));
                case RECOVER -> this.setDeltaMovement(this.getDeltaMovement().scale(0.55D));
                default -> { }
            }
        }
        super.travel(impactPhase == ImpactPhase.NONE ? travelVector : Vec3.ZERO);
    }

    /** 冲击期间不追击：位移已经由 {@link #travel} 接管，再寻路会两股力互相拉扯。 */
    @Override
    protected void tickChase() {
        if (impactPhase != ImpactPhase.NONE) {
            return;
        }
        super.tickChase();
    }

    private void tickCooldowns() {
        for (Map.Entry<Skill, Integer> e : this.cooldowns.entrySet()) {
            if (e.getValue() > 0) {
                e.setValue(e.getValue() - 1);
            }
        }
    }

    private void tickOverloadDisplay(long now) {
        if (overloadUntil > 0 && now >= overloadUntil) {
            overloadUntil = 0;
            this.entityData.set(DATA_OVERLOAD_UNTIL, 0);
        } else if (overloadUntil > now) {
            this.entityData.set(DATA_OVERLOAD_UNTIL, (int) Math.min(Integer.MAX_VALUE, overloadUntil - now));
        }
    }

    /** 是否处于过载（服务端权威；客户端用 {@link #getOverloadRemainingTicks()}）。 */
    public boolean isOverloaded() {
        return !this.level().isClientSide() && this.level().getGameTime() < overloadUntil;
    }

    private boolean isSkillReady(Skill skill, long now) {
        return this.cooldowns.getOrDefault(skill, 0) <= 0;
    }

    private void putOnCooldown(Skill skill) {
        this.cooldowns.put(skill, skill.cooldownTicks());
    }

    // 被动①：远程 / 魔法减伤 + 过载分摊

    /** 受击入口：先按难度吃远程/魔法减伤，再过载时分摊 —— 分摊出去的是<b>已减免</b>的数值。 */
    @Override
    public boolean hurt(@NotNull DamageSource source, float amount) {
        if (!this.level().isClientSide() && amount > 0.0F) {
            if (isRangedOrMagic(source)) {
                amount *= (1.0F - scaling().rangedMagicReduction());
            }
            if (isOverloaded()) {
                amount = shareDamageAmongAllies(source, amount);
            }
        }
        return super.hurt(source, amount);
    }

    /** 远程（投射物）或魔法伤害。 */
    private static boolean isRangedOrMagic(@NotNull DamageSource source) {
        return source.is(DamageTypeTags.IS_PROJECTILE)
                || source.is(DamageTypeTags.WITCH_RESISTANT_TO);
    }

    /** 过载分摊：按人头拆给附近骸物（排除其它炉石与幻影，否则互相分摊会链式放大伤害）；返回自己那份。 */
    private float shareDamageAmongAllies(@NotNull DamageSource source, float amount) {
        List<LivingEntity> allies = new ArrayList<>();
        for (LivingEntity candidate : alliesInRange(AURA_RADIUS)) {
            if (!(candidate instanceof HearthstoneEntity)) {
                allies.add(candidate);
            }
        }
        if (allies.isEmpty()) {
            return amount;
        }
        float share = amount / (allies.size() + 1);
        for (LivingEntity ally : allies) {
            // 用间接魔法来源：不带 owner，避免"谁打的"归因错乱
            ally.hurt(this.damageSources().indirectMagic(this, this), share);
        }
        return share;
    }

    // 被动②：※减伤光环（过载时失效）

    private void tickAura() {
        // 过载 → 光环失效（登记自然过期就够了，这里显式不登记）
        if (isOverloaded()) {
            return;
        }
        float reduction = scaling().auraReduction();
        for (LivingEntity ally : alliesInRange(AURA_RADIUS)) {
            HearthstoneAuraEvents.setIncomingReduction(ally, reduction);
        }
    }

    // 被动③：与同类绑定 —— 同步速度并跟随

    private void tickBinding(long now) {
        if (isPhantom()) {
            return;
        }
        // 冲击期间不跟随：后缩/冲锋的位移不许被"往伙伴那边挪一点"打断。
        if (impactPhase != ImpactPhase.NONE) {
            return;
        }
        if (this.bindCheckTicks > 0) {
            this.bindCheckTicks--;
        } else {
            this.bindCheckTicks = BIND_CHECK_INTERVAL;
            refreshBinding();
        }

        LivingEntity partner = boundPartner();
        if (partner == null) {
            return;
        }
        // 同类之间才同步速度；跟随别的王庭生物时保留自己的移动速度
        if (partner instanceof HearthstoneEntity other) {
            AttributeInstance mine = this.getAttribute(Attributes.MOVEMENT_SPEED);
            AttributeInstance theirs = other.getAttribute(Attributes.MOVEMENT_SPEED);
            if (mine != null && theirs != null && Math.abs(mine.getBaseValue() - theirs.getBaseValue()) > 1.0E-4) {
                mine.setBaseValue(theirs.getBaseValue());
            }
        }
        // 跟随：没有攻击目标时朝绑定目标走（自己会飞，所以贴着对方的水平位置飞过去）
        if (this.getTarget() == null && this.distanceToSqr(partner) > FOLLOW_START_DISTANCE * FOLLOW_START_DISTANCE) {
            this.getNavigation().moveTo(partner, 1.0D);
        }
    }

    /** 每 {@value #BIND_CHECK_INTERVAL} tick 检查一次：绑定目标还在不在，不在就重新找一个。 */
    private void refreshBinding() {
        LivingEntity partner = boundPartner();
        if (partner != null) {
            return;
        }
        this.boundTo = null;

        LivingEntity best = null;
        double bestDistance = BIND_RADIUS * BIND_RADIUS;
        for (LivingEntity other : this.level().getEntitiesOfClass(LivingEntity.class,
                this.getBoundingBox().inflate(BIND_RADIUS), this::isBindTarget)) {
            double d = this.distanceToSqr(other);
            if (d < bestDistance) {
                bestDistance = d;
                best = other;
            }
        }
        if (best != null) {
            this.boundTo = best.getUUID();
        }
    }

    /** 能跟随的对象：活着的王庭生物（含别的炉石，不含幻影状态的同类）。 */
    private boolean isBindTarget(@NotNull LivingEntity other) {
        if (other == this || !other.isAlive()) {
            return false;
        }
        if (other instanceof HearthstoneEntity hearthstone && hearthstone.isPhantom()) {
            return false;
        }
        return other instanceof IInfectedEntity infected
                && RottenFaction.HALL.matches(infected.getInfectionType());
    }

    @Nullable
    private LivingEntity boundPartner() {
        if (this.boundTo == null) {
            return null;
        }
        for (LivingEntity other : this.level().getEntitiesOfClass(LivingEntity.class,
                this.getBoundingBox().inflate(BIND_RADIUS * 2.0D),
                candidate -> candidate.getUUID().equals(this.boundTo) && candidate.isAlive())) {
            return other;
        }
        return null;
    }

    // 技能调度

    private void tryCastNextSkill(long now) {
        if (this.isDeadOrDying() || this.isNoAi()) {
            return;
        }
        LivingEntity target = this.getTarget();
        boolean hasEnemy = target != null && target.isAlive();

        // 优先级：先保命（治疗）→ 强化 → 削弱 → 冲击（有距离窗口就撞）→ 空间移动 → 坍缩系（过载时跳过）→ 幻影
        if (isSkillReady(Skill.HEAL, now) && hasWoundedAlly()) {
            castHeal();
            return;
        }
        if (isSkillReady(Skill.AMPLIFY, now) && hasAlly()) {
            castAmplify(now);
            return;
        }
        if (isSkillReady(Skill.WEAKEN, now) && hasEnemyNearby()) {
            castWeaken(now);
            return;
        }
        if (isSkillReady(Skill.IMPACT, now) && hasEnemy && canStartImpact(target)) {
            startImpact(target);
            return;
        }
        if (isSkillReady(Skill.BLINK, now) && hasEnemy && this.distanceToSqr(target) > 64.0D) {
            castBlink(target);
            return;
        }
        if (!isOverloaded()) {
            if (isSkillReady(Skill.COLLAPSE_BREAKDOWN, now) && hasEnemyNearby()
                    && scaling().hasUltimateSkills()) {
                castCollapse(Skill.COLLAPSE_BREAKDOWN, COLLAPSE_BREAKDOWN_SPEC, now);
                return;
            }
            if (isSkillReady(Skill.COLLAPSE_SINGULARITY, now) && hasEnemyNearby()
                    && scaling().hasUltimateSkills()) {
                castCollapse(Skill.COLLAPSE_SINGULARITY, COLLAPSE_SINGULARITY_SPEC, now);
                return;
            }
            if (isSkillReady(Skill.COLLAPSE_HEAL, now) && scaling().hasUltimateSkills() && hasWoundedAlly()) {
                castCollapse(Skill.COLLAPSE_HEAL, COLLAPSE_HEAL_SPEC, now);
                return;
            }
            if (isSkillReady(Skill.COLLAPSE_BULLET, now) && hasEnemy && scaling().hasUltimateSkills()) {
                castCollapse(Skill.COLLAPSE_BULLET, COLLAPSE_BULLET_SPEC, now);
                return;
            }
            if (isSkillReady(Skill.COLLAPSE, now) && hasEnemyNearby()) {
                castCollapse(Skill.COLLAPSE, COLLAPSE_STANDARD, now);
                return;
            }
        }
        if (isSkillReady(Skill.PHANTOM, now) && scaling().hasUltimateSkills() && hasEnemyNearby()) {
            castPhantoms();
        }
    }

    // 技能实现

    /** 治疗：对范围内骸物恢复「攻击力 × 难度系数」。 */
    private void castHeal() {
        float heal = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) * scaling().healOfAttack();
        int healed = 0;
        for (LivingEntity ally : alliesInRange(AURA_RADIUS)) {
            if (!ally.isAlive() || ally.getHealth() >= ally.getMaxHealth()) {
                continue;
            }
            ally.heal(heal);
            healed++;
        }
        putOnCooldown(Skill.HEAL);
        if (healed > 0) {
            playSoundAt(SoundEvents.SCULK_CATALYST_BLOOM, 0.9F, 1.2F);
            burst(ParticleTypes.SCULK_SOUL, AURA_RADIUS, 18);
        }
    }

    /** 强化：给范围内骸物上 buff，并登记输出倍率。 */
    private void castAmplify(long now) {
        Scaling s = scaling();
        int duration = 200;
        int affected = 0;
        for (LivingEntity ally : alliesInRange(AURA_RADIUS)) {
            ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, duration, 1));
            ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, duration, 0));
            HearthstoneAuraEvents.setOutgoingMultiplier(ally, s.amplifyMultiplier());
            affected++;
        }
        putOnCooldown(Skill.AMPLIFY);
        if (affected > 0) {
            playSoundAt(SoundEvents.SCULK_BLOCK_CHARGE, 0.8F, 1.4F);
        }
    }

    /** 削弱：给范围内非骸物上 debuff，并把输出压到 {@code max(0, 1 − 强度)}。 */
    private void castWeaken(long now) {
        Scaling s = scaling();
        int duration = 200;
        int affected = 0;
        for (LivingEntity enemy : enemiesInRange(AURA_RADIUS)) {
            enemy.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, duration, 2));
            enemy.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, duration, 1));
            HearthstoneAuraEvents.setOutgoingMultiplier(enemy, s.enemyOutgoingMultiplier());
            affected++;
        }
        putOnCooldown(Skill.WEAKEN);
        if (affected > 0) {
            playSoundAt(SoundEvents.SCULK_SHRIEKER_SHRIEK, 0.7F, 0.8F);
        }
    }

    /** 空间移动：无视距离贴到目标身边。 */
    private void castBlink(@NotNull LivingEntity target) {
        Vec3 behind = target.position().subtract(target.getLookAngle().scale(2.0D));
        this.teleportTo(behind.x, target.getY(), behind.z);
        this.getNavigation().stop();
        putOnCooldown(Skill.BLINK);
        playSoundAt(SoundEvents.ENDERMAN_TELEPORT, 1.0F, 0.7F);
    }

    // 冲击（后缩 → 冲锋撞击）

    /** 距离窗口内、看得见目标才起手：隔着墙冲锋只会撞墙给玩家白送一个反打窗口。 */
    private boolean canStartImpact(@Nullable LivingEntity target) {
        if (target == null || !target.isAlive()) {
            return false;
        }
        double distance = this.distanceToSqr(target);
        return distance >= IMPACT_MIN_DISTANCE * IMPACT_MIN_DISTANCE
                && distance <= IMPACT_MAX_DISTANCE * IMPACT_MAX_DISTANCE
                && this.hasLineOfSight(target);
    }

    /**
     * 冲击起手：<b>方向在这一行锁死</b>。
     *
     * <p>之后无论目标怎么跑、玩家怎么绕，冲程都沿这条线走完；加上起手 0.6 秒的原地后缩和
     * 地面上那条瞄准粒子，玩家有足够信息横向让开。这是本技能唯一的设计约束，
     * 不要为了"追得上人"在 {@link #tickImpactPhase()} 里重新算方向。</p>
     */
    private void startImpact(@NotNull LivingEntity target) {
        Vec3 delta = target.getBoundingBox().getCenter().subtract(this.getBoundingBox().getCenter());
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        if (horizontal < 1.0E-4D) {
            // 目标正上方/正下方：水平分量退化，atan2 会给不出朝向，退回自身视线。
            this.impactDir = this.getLookAngle();
        } else {
            // 俯冲角夹到 ±45°：既保住"冲撞"的读法，也保证水平分量恒大于零（锁朝向时 yaw 才有意义）。
            double vertical = Mth.clamp(delta.y, -horizontal, horizontal);
            this.impactDir = new Vec3(delta.x, vertical, delta.z).normalize();
        }
        this.impactPhase = ImpactPhase.WINDUP;
        this.impactTicks = IMPACT_WINDUP_TICKS;
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        // 冷却在起手就记，读档中途退出不会让玩家白吃一发。
        putOnCooldown(Skill.IMPACT);
        playSoundAt(SoundEvents.RAVAGER_ROAR, 0.9F, 0.75F);
    }

    /** 相位推进：后缩 → 冲锋 → 收招。方向字段只读，全程不改写。 */
    private void tickImpactPhase() {
        if (impactPhase == ImpactPhase.NONE) {
            return;
        }
        // 区块被挂起（远离玩家）或已经死亡：直接收招，别把状态卡在半空。
        if (this.isDeadOrDying() || this.isNoAi()) {
            endImpact();
            return;
        }
        if (impactTicks > 0) {
            impactTicks--;
        }
        switch (impactPhase) {
            case WINDUP -> {
                lockImpactHeading();
                if (impactTicks % 2 == 0) {
                    spawnImpactAimParticles();
                }
                if (impactTicks <= 0) {
                    impactPhase = ImpactPhase.CHARGE;
                    impactTicks = IMPACT_CHARGE_TICKS;
                    playSoundAt(SoundEvents.RAVAGER_ATTACK, 1.0F, 0.7F);
                }
            }
            case CHARGE -> {
                lockImpactHeading();
                spawnImpactTrailParticles();
                if (impactTicks <= 0) {
                    enterImpactRecover();
                }
            }
            case RECOVER -> {
                if (impactTicks <= 0) {
                    endImpact();
                }
            }
            default -> { }
        }
    }

    /**
     * 冲程中把身体朝向按在锁定方向上，压制 {@code LookControl} 的转向。
     * <p>坐标约定与 {@code LivingEntity#lookAt} 一致：{@code yaw = atan2(dz, dx) − 90°}。</p>
     */
    private void lockImpactHeading() {
        float yaw = (float) (Mth.atan2(impactDir.z, impactDir.x) * Mth.RAD_TO_DEG) - 90.0F;
        this.setYRot(yaw);
        this.setYHeadRot(yaw);
        this.setYBodyRot(yaw);
    }

    /** 起手时沿锁定方向画一条"冲锋线"：玩家看得见这一下会打哪，才谈得上躲。 */
    private void spawnImpactAimParticles() {
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        Vec3 origin = this.getBoundingBox().getCenter();
        for (int step = 1; step <= 6; step++) {
            Vec3 point = origin.add(impactDir.scale(step * 2.0D));
            serverLevel.sendParticles(ParticleTypes.END_ROD,
                    point.x, point.y, point.z, 1, 0.05D, 0.05D, 0.05D, 0.0D);
        }
    }

    private void spawnImpactTrailParticles() {
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                this.getX(), this.getY() + getBbHeight() * 0.5D, this.getZ(),
                4, 0.3D, 0.3D, 0.3D, 0.01D);
    }

    /**
     * 撞击判定：扫过"上一 tick 位置 → 当前位置"的整段体积，而不是只看当前碰撞箱。
     * <p>冲锋一 tick 走 0.8 格、实体自身 1.6 格宽，只看当前箱子会在两 tick 之间漏掉贴边目标。</p>
     */
    private void resolveImpactContact() {
        if (impactPhase != ImpactPhase.CHARGE) {
            return;
        }
        AABB current = this.getBoundingBox();
        AABB previous = current.move(this.prevTickX - this.getX(), this.prevTickY - this.getY(),
                this.prevTickZ - this.getZ());
        AABB sweep = current.minmax(previous).inflate(0.3D);

        for (LivingEntity victim : this.level().getEntitiesOfClass(LivingEntity.class, sweep, this::isImpactVictim)) {
            hitWithImpact(victim);
            return;
        }
        if (this.horizontalCollision || this.verticalCollision) {
            // 撞墙：不结算伤害，只吃硬直 —— 玩家把冲锋引到墙上是有意义的操作。
            spawnImpactBurst(false);
            enterImpactRecover();
        }
    }

    /** 能撞的目标：不是自己、活着、非旁观、非王庭、不吃技能免疫。 */
    private boolean isImpactVictim(@NotNull LivingEntity candidate) {
        return candidate != this
                && candidate.isAlive()
                && !candidate.isSpectator()
                && !isHallFaction(candidate)
                && !isImmuneToCollapse(candidate);
    }

    private void hitWithImpact(@NotNull LivingEntity victim) {
        float damage = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) * IMPACT_DAMAGE_MULTIPLIER;
        // 走普通攻击伤害源：护甲、盾牌、无敌帧规则照原版走；异常声明仍按炉石的"热"口径。
        victim.hurt(new AnomalyDamageSource(this.damageSources().mobAttack(this), getUUID(),
                org.bytechen.rottenruins.content.anomaly.HallAnomalyAttacks.HEAT_HEAVY), damage);
        victim.knockback(IMPACT_KNOCKBACK, -impactDir.x, -impactDir.z);
        spawnImpactBurst(true);
        enterImpactRecover();
    }

    private void spawnImpactBurst(boolean hitEntity) {
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        serverLevel.sendParticles(ParticleTypes.EXPLOSION_EMITTER,
                this.getX(), this.getY() + getBbHeight() * 0.5D, this.getZ(), 1, 0.0D, 0.0D, 0.0D, 0.0D);
        serverLevel.sendParticles(ParticleTypes.CRIT,
                this.getX(), this.getY() + getBbHeight() * 0.5D, this.getZ(), 16, 0.8D, 0.8D, 0.8D, 0.2D);
        playSoundAt(hitEntity ? SoundEvents.GENERIC_EXPLODE : SoundEvents.STONE_BREAK, hitEntity ? 1.0F : 0.8F, 0.9F);
    }

    private void enterImpactRecover() {
        this.impactPhase = ImpactPhase.RECOVER;
        this.impactTicks = IMPACT_RECOVER_TICKS;
        // 保留一点余速让"撞停"有惯性感，随后在 travel 里按 0.55 逐 tick 衰减。
        this.setDeltaMovement(this.getDeltaMovement().scale(0.25D));
    }

    private void endImpact() {
        this.impactPhase = ImpactPhase.NONE;
        this.impactTicks = 0;
        this.impactDir = Vec3.ZERO;
    }

    /** 幻影：召唤 2~3 个继承本体数值的分身。 */
    private void castPhantoms() {
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        float scale = scaling().phantomScale();
        int count = 2 + this.random.nextInt(2);   // 2~3
        for (int i = 0; i < count; i++) {
            HearthstoneEntity clone = new HearthstoneEntity(
                    EntityTypeRegistry.HEARTHSTONE.get(), serverLevel, resources());
            double angle = this.random.nextDouble() * Math.PI * 2.0D;
            double offset = 2.0D + this.random.nextDouble() * 2.0D;
            clone.moveTo(this.getX() + Math.cos(angle) * offset, this.getY(),
                    this.getZ() + Math.sin(angle) * offset, this.getYRot(), 0.0F);
            clone.setPhantom(true);
            clone.scaleAttributes(scale);
            clone.setTarget(this.getTarget());
            serverLevel.addFreshEntity(clone);
        }
        putOnCooldown(Skill.PHANTOM);
        playSoundAt(SoundEvents.WARDEN_ROAR, 0.6F, 1.3F);
    }

    /** 按比例缩放关键属性（幻影用）。 */
    private void scaleAttributes(float scale) {
        setBaseValueIfPresent(Attributes.MAX_HEALTH, MAX_HEALTH * scale);
        setBaseValueIfPresent(Attributes.ATTACK_DAMAGE, ATTACK_DAMAGE * scale);
        setBaseValueIfPresent(Attributes.ARMOR, ARMOR * scale);
        this.setHealth(this.getMaxHealth());
    }

    private void setBaseValueIfPresent(@NotNull net.minecraft.world.entity.ai.attributes.Attribute attribute,
                                       double value) {
        AttributeInstance instance = this.getAttribute(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    // 王庭坍缩（所有坍缩变体共用一个实现）

    /** 释放一个坍缩领域。四个难度4变体判定完全一样，差异只在 {@link CollapseSpec} 的参数里。 */
    private void castCollapse(@NotNull Skill skill, @NotNull CollapseSpec spec, long now) {
        this.collapseSpec = spec;
        this.collapseUntil = now + spec.durationTicks();
        this.collapsePulseTicks = 0;

        Vec3 center = this.position();
        LivingEntity target = this.getTarget();
        if (spec.trackTarget() && target != null) {
            center = target.position();
        }
        this.collapseX = center.x;
        this.collapseY = center.y;
        this.collapseZ = center.z;
        this.collapseArmedAt = now + COLLAPSE_GROW_TICKS;

        putOnCooldown(skill);

        if (this.level() instanceof ServerLevel serverLevel) {
            spawnCollapseVolume(serverLevel, spec);
            serverLevel.sendParticles(ParticleTypes.SONIC_BOOM,
                    this.collapseX, this.collapseY + 1.0D, this.collapseZ, 1, 0, 0, 0, 0);
        }
        playSoundAt(SoundEvents.WARDEN_SONIC_BOOM, 1.0F, 0.9F);

        // 过载判定：每次释放坍缩系都有概率触发
        if (skill.isCollapse() && !isPhantom() && this.random.nextFloat() < OVERLOAD_CHANCE) {
            triggerOverload(now);
        }
    }

    /**
     * 释放坍缩体积：一个正十二面体，尺寸取自施法者自身的碰撞箱，
     * 在 {@link #COLLAPSE_GROW_TICKS} 刻内从体内平滑长大，展开完成后才开始结算伤害。
     */
    private void spawnCollapseVolume(@NotNull ServerLevel level, @NotNull CollapseSpec spec) {
        discardCollapseVolume();
        if (countVolumesInChunk(level) >= COLLAPSE_VOLUMES_PER_CHUNK) {
            return;
        }
        // 半径按召唤者碰撞箱计算：体型越大 → 塌缩范围越大，
        // 技能本身的 radius 只作为额外增量。
        float radius = CollapseEntity.summonRadiusFor(this, (float) (spec.radius() * 0.4D));
        int maintain = Math.max(20, spec.durationTicks() - COLLAPSE_GROW_TICKS - 12);
        CollapseEntity volume = CollapseEntity.spawn(
                level,
                new Vec3(this.collapseX, this.collapseY + getBbHeight() * 0.5D, this.collapseZ),
                CollapseEntity.CollapseType.DODECAHEDRON,
                COLLAPSE_GROW_TICKS,
                maintain,
                12,
                0x9FD8FF,
                0x9FD8FF,
                radius,
                this,
                null);
        volume.setRadius(radius);
        this.collapseVolume = volume;
        this.collapseRadius = radius;
    }

    /** 同一区块里已有的坍缩体积数量（用于服务端侧的区块预算）。 */
    private int countVolumesInChunk(@NotNull ServerLevel level) {
        int chunkX = this.getBlockX() >> 4;
        int chunkZ = this.getBlockZ() >> 4;
        AABB box = new AABB(chunkX << 4, level.getMinBuildHeight(), chunkZ << 4,
                (chunkX << 4) + 16, level.getMaxBuildHeight(), (chunkZ << 4) + 16);
        return level.getEntitiesOfClass(CollapseEntity.class, box,
                e -> e.isAlive() && e.getCollapseType() == CollapseEntity.CollapseType.DODECAHEDRON).size();
    }

    private void discardCollapseVolume() {
        if (this.collapseVolume != null) {
            this.collapseVolume.discard();
            this.collapseVolume = null;
        }
    }

    private void triggerOverload(long now) {
        this.overloadUntil = now + OVERLOAD_TICKS;
        this.entityData.set(DATA_OVERLOAD_UNTIL, OVERLOAD_TICKS);
        playSoundAt(SoundEvents.SCULK_SHRIEKER_SHRIEK, 1.0F, 0.6F);
    }

    /** 领域每 tick 结算：按 10 tick 一拍造成伤害/治疗，同时维护控制效果。 */
    private void tickCollapse(long now) {
        if (this.collapseSpec == null) {
            return;
        }
        if (now >= this.collapseUntil || this.isDeadOrDying()) {
            this.collapseSpec = null;
            this.entityData.set(DATA_COLLAPSE_VARIANT, -1);
            discardCollapseVolume();
            return;
        }
        CollapseSpec spec = this.collapseSpec;

        // 子弹变体：跟着目标走
        LivingEntity target = this.getTarget();
        if (spec.trackTarget() && target != null && target.isAlive()) {
            this.collapseX = target.getX();
            this.collapseY = target.getY();
            this.collapseZ = target.getZ();
        }

        if (this.collapseVolume != null) {
            if (this.collapseVolume.isRemoved()) {
                this.collapseVolume = null;
            } else {
                // 体积跟着领域中心走（坍缩子弹变体会追着目标移动）
                this.collapseVolume.setPos(this.collapseX, this.collapseY + getBbHeight() * 0.5D, this.collapseZ);
            }
        }

        // 自损（坍缩崩坏）：每秒扣 2% 最大生命，且不能被自己的减伤吃掉
        if (spec.selfHealthCostPerSecond() > 0.0F && now % 20 == 0) {
            float cost = this.getMaxHealth() * spec.selfHealthCostPerSecond();
            this.setHealth(Math.max(1.0F, this.getHealth() - cost));
            if (this.level() instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.DAMAGE_INDICATOR,
                        this.getX(), this.getY() + 1.0D, this.getZ(), 3, 0.3, 0.3, 0.3, 0.01);
            }
        }

        spawnCollapseParticles(spec);

        // 体积还在"长出来"：只做视觉与位移跟随，先不结算伤害
        if (now < this.collapseArmedAt) {
            return;
        }

        if (++this.collapsePulseTicks < 10) {
            return;
        }
        this.collapsePulseTicks = 0;

        Vec3 center = new Vec3(this.collapseX, this.collapseY, this.collapseZ);
        AABB box = new AABB(center, center).inflate(collapseRadius);

        // ① 对骸物：持续回血 + buff
        for (LivingEntity ally : this.level().getEntitiesOfClass(LivingEntity.class, box,
                e -> isHallFaction(e) && e.isAlive())) {
            if (ally.getBoundingBox().distanceToSqr(center) > collapseRadius * collapseRadius) {
                continue;
            }
            ally.heal((float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.4F);
            ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 0));
            ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 0));
        }

        // ② 对非骸物：坍缩治疗变体只治疗、不伤害；其它变体造成真伤/虚空/窒息
        if (spec.healOnly()) {
            return;
        }
        for (LivingEntity enemy : this.level().getEntitiesOfClass(LivingEntity.class, box,
                e -> !isHallFaction(e) && e.isAlive() && !isImmuneToCollapse(e))) {
            if (enemy.getBoundingBox().distanceToSqr(center) > collapseRadius * collapseRadius) {
                continue;
            }
            float damage = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE)
                    * 3.0F * spec.damageScale();
            applyCollapseDamage(enemy, damage);
            // "无法移动、无法攻击"：重度缓慢 + 重度虚弱
            enemy.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 6));
            enemy.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 6));
            enemy.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 40, 4));
        }
    }

    /** 坍缩伤害：真伤 / 虚空 / 窒息轮流，走原版 {@code BYPASSES_ARMOR} 系来源（保留无敌帧与击杀归因）。 */
    private void applyCollapseDamage(@NotNull LivingEntity enemy, float damage) {
        DamageSource source = switch (this.random.nextInt(3)) {
            case 0 -> this.damageSources().magic();
            case 1 -> this.damageSources().indirectMagic(this, this);
            default -> this.damageSources().sonicBoom(this);
        };
        enemy.invulnerableTime = 0;
        enemy.hurt(new org.bytechen.rottenruins.api.anomaly.AnomalyDamageSource(source, getUUID(),
                org.bytechen.rottenruins.content.anomaly.HallAnomalyAttacks.HEAT_HEAVY), damage);
    }

    private void spawnCollapseParticles(@NotNull CollapseSpec spec) {
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        double y = this.collapseY + 0.2D;
        switch (spec.particle()) {
            case HEAL -> serverLevel.sendParticles(ParticleTypes.HEART,
                    this.collapseX, y, this.collapseZ, 4, collapseRadius * 0.4D, 0.4D, collapseRadius * 0.4D, 0.02);
            case BULLET -> serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    this.collapseX, y, this.collapseZ, 6, 0.3D, 0.3D, 0.3D, 0.02);
            case SINGULARITY -> {
                serverLevel.sendParticles(ParticleTypes.PORTAL,
                        this.collapseX, y, this.collapseZ, 12, collapseRadius * 0.5D, 0.6D, collapseRadius * 0.5D, 0.05);
                serverLevel.sendParticles(ParticleTypes.REVERSE_PORTAL,
                        this.collapseX, y, this.collapseZ, 8, collapseRadius * 0.3D, 0.5D, collapseRadius * 0.3D, 0.02);
            }
            case SMOKE -> serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE,
                    this.collapseX, y, this.collapseZ, 10, collapseRadius * 0.6D, 0.8D, collapseRadius * 0.6D, 0.01);
            default -> serverLevel.sendParticles(ParticleTypes.SCULK_SOUL,
                    this.collapseX, y, this.collapseZ, 6, collapseRadius * 0.5D, 0.5D, collapseRadius * 0.5D, 0.02);
        }
    }

    // 工具

    /** 某个生物是不是王庭阵营（"同类 / 骸物"的唯一口径）。 */
    public static boolean isHallFaction(@Nullable Entity entity) {
        // 先按生物基类判一次：有些子类会把 infectionType 覆盖成 null / 别的值，
        // 只看 IInfectedEntity 会让它们被当成敌人（削弱、减速、坍缩就会打到友军身上）。
        if (entity instanceof org.bytechen.rottenruins.overworld.registry.entities.base.AbstractRottenEntity rotten) {
            return rotten.getFaction() == RottenFaction.HALL;
        }
        return entity instanceof IInfectedEntity infected
                && RottenFaction.isHall(infected.getInfectionType());
    }

    /** 坍缩领域不该误伤的单位：创造模式与旁观者（规则集中在 {@link DamageImmunity}）。 */
    public static boolean isImmuneToCollapse(@Nullable Entity entity) {
        return DamageImmunity.isImmune(entity);
    }

    /** 范围内活着的骸物（不含自己）。 */
    @NotNull
    private List<LivingEntity> alliesInRange(double radius) {
        return this.level().getEntitiesOfClass(LivingEntity.class,
                this.getBoundingBox().inflate(radius),
                e -> e != this && e.isAlive() && !e.isSpectator()
                        && isHallFaction(e)
                        && e.getBoundingBox().distanceToSqr(this.getBoundingBox().getCenter())
                        <= radius * radius);
    }

    /** 范围内活着的非骸物（玩家与别的阵营生物）。 */
    @NotNull
    private List<LivingEntity> enemiesInRange(double radius) {
        return this.level().getEntitiesOfClass(LivingEntity.class,
                this.getBoundingBox().inflate(radius),
                e -> e != this && e.isAlive() && !e.isSpectator()
                        && !isHallFaction(e)
                        && e.getBoundingBox().distanceToSqr(this.getBoundingBox().getCenter())
                        <= radius * radius);
    }

    private boolean hasAlly() {
        return !alliesInRange(AURA_RADIUS).isEmpty();
    }

    private boolean hasWoundedAlly() {
        for (LivingEntity ally : alliesInRange(AURA_RADIUS)) {
            if (ally.getHealth() < ally.getMaxHealth()) {
                return true;
            }
        }
        return false;
    }

    private boolean hasEnemyNearby() {
        return !enemiesInRange(AURA_RADIUS).isEmpty();
    }

    private void playSoundAt(@NotNull net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(), sound,
                SoundSource.HOSTILE, volume, pitch);
    }

    private void burst(@NotNull net.minecraft.core.particles.SimpleParticleType particle,
                       double radius, int count) {
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(particle, this.getX(), this.getY() + 1.0D, this.getZ(),
                    count, radius * 0.4D, 0.6D, radius * 0.4D, 0.02);
        }
    }

    // 存档

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("HearthstonePhantom", this.phantom);
        tag.putLong("HearthstoneOverloadUntil", this.overloadUntil);
        if (this.boundTo != null) {
            tag.putUUID("HearthstoneBoundTo", this.boundTo);
        }
        for (Map.Entry<Skill, Integer> e : this.cooldowns.entrySet()) {
            tag.putInt("HearthstoneCd_" + e.getKey().name(), e.getValue());
        }
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setPhantom(tag.getBoolean("HearthstonePhantom"));
        this.overloadUntil = tag.getLong("HearthstoneOverloadUntil");
        this.boundTo = tag.hasUUID("HearthstoneBoundTo") ? tag.getUUID("HearthstoneBoundTo") : null;
        for (Skill skill : Skill.values()) {
            String key = "HearthstoneCd_" + skill.name();
            if (tag.contains(key)) {
                this.cooldowns.put(skill, tag.getInt(key));
            }
        }
    }

    // 动画

    /** 动画控制器交给基类；等美术给出动画文件后在这里补施法动作的 {@code AnimationController}。 */
    @Override
    public void registerControllers(
            software.bernie.geckolib.core.animation.AnimatableManager.ControllerRegistrar registrar) {
        super.registerControllers(registrar);
    }
}
