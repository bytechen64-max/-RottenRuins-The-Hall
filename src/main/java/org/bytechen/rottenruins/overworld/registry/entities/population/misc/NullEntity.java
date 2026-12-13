package org.bytechen.rottenruins.overworld.registry.entities.population.misc;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.bytechen.rottenruins.api.render.IAutoRenderableEntity;
import org.bytechen.rottenruins.utils.ModUtils;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * <b>null</b> —— 一只"什么都不做"的东西。
 *
 * <h3>它是什么</h3>
 * <p>它是一具空壳：不寻路、不追、不攻击、不叫、不掉落、不给经验。它只会站在原地，
 * 把视线慢慢挪向离它最近的玩家。之所以还留着 {@code Monster} 的壳子，只是为了：
 * 走生物的那一整套生命周期（血量、受击、死亡、区块加载），并且能被刷怪蛋 /
 * {@code /summon} 正常生成。</p>
 *
 * <h3>视觉：它本身不该被看见</h3>
 * <p>客户端渲染这一侧有一条专门的通道 —— {@code NullEntityRenderer} 在画完它之后
 * 会通知 {@code NullScreenCover}：屏幕上的这一块被"它"占了。随后
 * {@code RenderLevelStageEvent.Stage.AFTER_LEVEL} 用一个自定义着色器，
 * 把这块屏幕区域涂成一个纯黑的矩形（边缘带一点噪声吃掉的感觉）。</p>
 * <p>换句话说：玩家永远只能看到<b>一块黑色的矩形</b>在那里，而看不到它本身。
 * 矩形的位置与大小由它真实的世界碰撞箱投影而来，所以它会随着距离变大变小、
 * 随着玩家转头在屏幕上滑动 —— 这正是"诡异"的来源。</p>
 *
 * <h3>资源（占位，等美术替换）</h3>
 * <ul>
 *   <li>{@code assets/rotten_ruins/geo/null.geo.json}</li>
 *   <li>{@code assets/rotten_ruins/textures/entity/null.png}</li>
 *   <li>{@code assets/rotten_ruins/animations/null.animation.json}（只有一段 {@code idle}）</li>
 * </ul>
 *
 * <h3>数值</h3>
 * <p>生命 {@value #MAX_HEALTH}、零移动速度、零攻击、不吃击退。打它没有任何收益，
 * 也不会触发本模组的出血 / 爆体表现（它不是血肉生物，也没有实现感染阵营接口）。</p>
 */
public class NullEntity extends Monster implements IAutoRenderableEntity {

    /** 碰撞箱宽（格）。模型按 0.7 格宽做的，这里留一点余量。 */
    public static final float WIDTH = 0.8F;
    /** 碰撞箱高（格）。模型网格实测约 2.4 格。 */
    public static final float HEIGHT = 2.4F;

    /** 生命值：能被打死，但打死没有任何收益。 */
    public static final double MAX_HEALTH = 20.0D;
    /** 眼睛高度（从脚底算）：比模型头部中心略低一点，避免注视点飘在头顶。 */
    private static final float EYE_HEIGHT = 2.15F;

    /** 唯一的循环动画。模型方只要保证 {@code null.animation.json} 里有 {@code idle} 即可。 */
    private static final RawAnimation ANIM_IDLE = RawAnimation.begin().thenLoop("idle");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    private final ResourceLocation model;
    private final ResourceLocation texture;
    private final ResourceLocation animation;

    public NullEntity(EntityType<? extends Monster> entityType, Level level) {
        super(entityType, level);
        this.xpReward = 0;
        // 不自然消失：它要"一直在那里"，玩家回头时还能看见那块黑。
        this.setPersistenceRequired();
        this.model = ModUtils.modLoc("geo/null.geo.json");
        this.texture = ModUtils.modLoc("textures/entity/null.png");
        this.animation = ModUtils.modLoc("animations/null.animation.json");
    }

    /**
     * 属性表。
     *
     * <p>{@code MOVEMENT_SPEED = 0} 是有意的：它连"原地迈步"都不该有。
     * {@code FOLLOW_RANGE} 只需要覆盖玩家能看清它的距离，随便给一个小值 ——
     * 它没有任何索敌目标，这个属性在这里只是占位。</p>
     */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, 0.0D)
                .add(Attributes.ATTACK_DAMAGE, 0.0D)
                .add(Attributes.FOLLOW_RANGE, 16.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    /**
     * 空的同步数据声明。
     *
     * <p>它自己一个同步字段都没有，但这个方法在这里覆写了一次：本工程的 AT 把
     * {@code Entity#defineSynchedData()} 放宽成了 public，而 {@code Mob} 里那份仍是
     * protected —— 直接继承会让 javac 在计算本类的继承成员时报
     * "Mob 中的 defineSynchedData() 无法覆盖 Entity 中的……"（本类实测会编译失败）。
     * 工程的其它生物都是在自己的 defineSynchedData 里覆写成 public 顺手解决了这件事；
     * 这里没有字段要加，也就只留一个空实现。删掉它之前先重新编译验证一遍。</p>
     */
    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
    }

    /**
     * 只留"看"与浮水：一个 LookAtPlayerGoal + 一个 RandomLookAroundGoal。
     *
     * <p>刻意<b>不</b>调用 {@code super.registerGoals()} —— {@link Monster} 的默认目标选择器
     * 会带上近战攻击与游荡，那不是这东西该做的事。没有 targetSelector，
     * 它也就不会主动锁任何人。</p>
     *
     * <p>但 {@link FloatGoal} 要留着：没有它，落水后会直接沉底淹死，
     * "它一直站在那里"的设定在水边就不成立了。</p>
     */
    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 24.0F, 1.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    // ────────────── 静默 ──────────────
    //
    // 注意这三个方法的可见性：本工程的 accesstransformer.cfg 把
    // LivingEntity / Entity 的**全部方法**放宽成了 public（见 META-INF/accesstransformer.cfg），
    // 于是基类里原本 protected 的 getHurtSound / getDeathSound / getSoundVolume
    // 在这里都是 public。覆写成 protected 会让 javac 报"正在尝试分配更低的访问权限"。

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Nullable
    @Override
    public SoundEvent getHurtSound(@NotNull net.minecraft.world.damagesource.DamageSource source) {
        return null;
    }

    @Nullable
    @Override
    public SoundEvent getDeathSound() {
        return null;
    }

    @Override
    public float getSoundVolume() {
        return 0.0F;
    }

    /** 它不该阻止玩家睡觉：一个"什么都不做"的东西凭什么让人失眠。 */
    @Override
    public boolean isPreventingPlayerRest(@NotNull Player player) {
        return false;
    }

    /** 它不该被玩家推着走。 */
    @Override
    public boolean isPushable() {
        return false;
    }

    /** 和平难度下自然消失（和普通怪物一致）。 */
    @Override
    public boolean shouldDespawnInPeaceful() {
        return true;
    }

    /** 站桩的东西不该因为玩家走远就被清掉 —— 不然"回头它还在"这件事就不成立了。 */
    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    protected net.minecraft.world.entity.EntityDimensions getDefaultDimensions(net.minecraft.world.entity.Pose pose) {
        net.minecraft.world.entity.EntityDimensions base = super.getDefaultDimensions(pose);
        // 1.21.1：getEyeHeight(Pose)/getEyeHeight() 都是 final，不能覆写；眼高改由 getDimensions 的
        // EntityDimensions#withEyeHeight 表达。原 getStandingEyeHeight 只覆盖"其余"pose
        // （1.20.1 LivingEntity#getEyeHeight：sleeping 特殊值、swimming/fall_flying 为 height-0.11、
        // 其余走 standing），所以这里必须同样把这三类排除，其余 pose 才套原值，逐值等价。
        // withEyeHeight 只改 eyeHeight 字段、不动 width/height ⇒ 碰撞箱不变。
        return switch (pose) {
            case SLEEPING, SWIMMING, FALL_FLYING -> base;
            default -> base.withEyeHeight(Math.min(EYE_HEIGHT, base.height() - 0.1F));
        };
    }

    /**
     * 剔除盒额外放宽一点：模型的肩 / 手臂比碰撞箱略宽，
     * 只按碰撞箱剔除时会出现"只剩一条边还在屏幕上、整个模型先被剔掉"的跳变。
     */
    @Override
    public @NotNull AABB getBoundingBoxForCulling() {
        return super.getBoundingBoxForCulling().inflate(0.35D);
    }

    // ────────────── GeckoLib ──────────────

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        registrar.add(new AnimationController<>(this, "idle_controller", 4,
                state -> state.setAndContinue(ANIM_IDLE)));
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

    /** 方便外部（刷怪蛋 / 渲染器）拿到类型，避免到处写 {@code EntityTypeRegistry.NULL.get()}。 */
    public static EntityType<NullEntity> type() {
        return org.bytechen.rottenruins.overworld.registry.EntityTypeRegistry.NULL.get();
    }
}
