package org.bytechen.rottenruins.overworld.registry.entities.population.hall.skills;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.api.render.IAutoRenderableEntity;
import org.bytechen.rottenruins.event.impl.StormSurgeHandler;
import org.bytechen.rottenruins.overworld.registry.EntityTypeRegistry;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.UUID;

/**
 * <b>风暴潮</b>的魔鬼鱼本体 —— 一颗"会飞的漩涡种子"。
 *
 * <p>无重力、不做碰撞移动（{@link MoverType#SELF} 直线推进），沿施法者视线飞行
 * {@value #FLY_DISTANCE} 格后炸开成 {@link StormWhirlpoolEntity}。飞行途中每一 tick 由
 * {@link StormSurgeHandler#applyMantaAura} 结算「沿飞行方向击退 + 减速」，
 * 每 {@value #DAMAGE_INTERVAL} tick 结算一次 {@value #DAMAGE} 点伤害（每秒 2 次）。</p>
 *
 * <p>它只是数据载体：数值与判定都在 {@link StormSurgeHandler}，实体本身不做伤害。</p>
 */
public class StormMantaEntity extends Entity implements IAutoRenderableEntity {

    /** 飞行多少格后炸开。 */
    public static final double FLY_DISTANCE = 10.0D;

    /** 每 tick 推进距离（格）。 */
    public static final double SPEED = 0.175D;

    /** 飞行阶段最长存活时间（已按“飞行时间 ×2”放宽）；正常会在 {@link #FLY_DISTANCE} 处提前炸开。 */
    public static final int FLIGHT_TIMEOUT = 400;

    /** 光环半径（格）：击退与减速的判定范围。 */
    public static final double AURA_RADIUS = 1.8D;

    /** 单次伤害（点）。 */
    public static final float DAMAGE = 16.0F;

    /** 两次伤害之间的 tick 数（10 tick = 0.5 秒 = 每秒 2 次）。 */
    public static final int DAMAGE_INTERVAL = 10;

    /** 被击中目标的减速持续 tick。 */
    public static final int SLOW_TICKS = 60;

    private static final ResourceLocation MODEL =
            ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "geo/storm_manta.geo.json");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "textures/entity/storm_manta.png");
    private static final ResourceLocation ANIMATION =
            ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "animations/storm_manta.animation.json");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    /** 扇翅膀的循环动画（`animations/storm_manta.animation.json` 里的 `fly`）。 */
    private static final RawAnimation FLY = RawAnimation.begin().thenLoop("fly");

    @Nullable
    private UUID ownerUUID;
    /** 飞行方向（单位向量），飞行途中不再改向。 */
    private Vec3 direction = Vec3.ZERO;
    private double travelled;
    private int life;
    /** 是否已经把漩涡放出去了；放出后由漩涡负责收掉施法者 buff。 */
    private boolean burst;

    /**
     * 客户端插值缓冲：原版 {@code Entity#lerpTo} 对非 LivingEntity 是「直接设坐标」，
     * 高速飞行时会呈现"一格一格跳"。这里自己存目标点，再在客户端 tick 里逐 tick 逼近。
     */
    private double lerpX;
    private double lerpY;
    private double lerpZ;
    private int lerpSteps;

    public StormMantaEntity(EntityType<? extends StormMantaEntity> type, Level level) {
        super(type, level);
        this.noCulling = true;
        this.setNoGravity(true);
        // 不做方块碰撞：位移由 tick 里自己做射线检测决定何时炸开。
        // 否则 move() 会沿方块边界被逐格推开，飞起来一卡一卡的。
        this.noPhysics = true;
    }

    public static StormMantaEntity spawnSkill(ServerLevel level, LivingEntity owner, Vec3 pos, Vec3 direction) {
        StormMantaEntity manta = new StormMantaEntity(EntityTypeRegistry.STORM_MANTA.get(), level);
        manta.setPos(pos.x, pos.y, pos.z);
        manta.setOwner(owner);
        manta.setDirection(direction);
        level.addFreshEntity(manta);
        StormSurgeHandler.grantCasterBuffs(owner);
        level.sendParticles(ParticleTypes.BUBBLE, pos.x, pos.y, pos.z, 18, 0.5D, 0.4D, 0.5D, 0.08D);
        level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.DOLPHIN_JUMP,
                SoundSource.PLAYERS, 0.9F, 1.35F);
        return manta;
    }

    public void setOwner(LivingEntity owner) {
        this.ownerUUID = owner.getUUID();
    }

    @Nullable
    public LivingEntity owner() {
        if (ownerUUID == null || !(level() instanceof ServerLevel serverLevel)) {
            return null;
        }
        return serverLevel.getEntity(ownerUUID) instanceof LivingEntity living ? living : null;
    }

    public void setDirection(Vec3 direction) {
        Vec3 normalized = direction.normalize();
        this.direction = normalized.lengthSqr() < 1.0E-6D ? new Vec3(0.0D, 0.0D, 1.0D) : normalized;
        this.setDeltaMovement(this.direction.scale(SPEED));
        this.setYRot((float) (Math.toDegrees(Math.atan2(-this.direction.x, this.direction.z))));
        this.setXRot((float) (-Math.toDegrees(Math.asin(this.direction.y))));
        // 出生首帧就把插值起点对齐，避免客户端从 yaw 0 补间到真实朝向（看起来像"先歪一下"）。
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();
    }

    public Vec3 direction() {
        return direction;
    }

    @Override
    public void tick() {
        super.tick();

        if (level().isClientSide()) {
            interpolateClientPosition();
            return;
        }

        if (++life > FLIGHT_TIMEOUT) {
            burst(false);
            return;
        }

        if (!(level() instanceof ServerLevel serverLevel)) {
            return;
        }

        StormSurgeHandler.applyMantaAura(serverLevel, this);

        Vec3 motion = direction.scale(SPEED);
        setDeltaMovement(motion);

        // 平滑推进：直接按向量走，不经过 collide()。撞墙改为提前一步的射线检测，
        // 这样每一 tick 的位移都是等长的，客户端插值出来是连续的。
        Vec3 next = position().add(motion);
        net.minecraft.world.phys.HitResult blockHit = serverLevel.clip(new net.minecraft.world.level.ClipContext(
                position(), next, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, this));
        if (blockHit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
            setPos(blockHit.getLocation().subtract(motion.scale(0.5D)));
            burst(true);
            return;
        }
        setPos(next.x, next.y, next.z);
        travelled += motion.length();

        if (travelled >= FLY_DISTANCE) {
            burst(true);
        }
    }

    /**
     * 客户端位置插值：把服务器发来的目标点分成 {@code lerpSteps} 份逐 tick 逼近，
     * 这样渲染时的 {@code xOld → x} 插值始终是小步位移，看起来是连续飞行。
     */
    private void interpolateClientPosition() {
        if (this.lerpSteps <= 0) {
            return;
        }
        double steps = Math.max(1, --this.lerpSteps);
        double dx = this.lerpX - this.getX();
        double dy = this.lerpY - this.getY();
        double dz = this.lerpZ - this.getZ();
        this.setPos(this.getX() + dx / steps, this.getY() + dy / steps, this.getZ() + dz / steps);
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        if (steps <= 0) {
            super.lerpTo(x, y, z, yRot, xRot, steps);
            this.lerpSteps = 0;
            return;
        }
        this.lerpX = x;
        this.lerpY = y;
        this.lerpZ = z;
        this.lerpSteps = Math.max(1, steps);
        this.setYRot(yRot);
        this.setXRot(xRot);
    }

    /** 炸开成漩涡；{@code spawnWhirlpool} 为 false 时只做静默收尾（超时）。 */
    private void burst(boolean spawnWhirlpool) {
        if (burst) {
            return;
        }
        burst = true;
        if (level() instanceof ServerLevel serverLevel) {
            Vec3 at = position();
            if (spawnWhirlpool) {
                StormWhirlpoolEntity.spawnSkill(serverLevel, at, ownerUUID);
                serverLevel.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.2D, at.z, 60, 1.5D, 0.6D, 1.5D, 0.3D);
                serverLevel.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_SPLASH,
                        SoundSource.PLAYERS, 1.1F, 0.7F);
            } else {
                StormSurgeHandler.revokeCasterBuffs(serverLevel, ownerUUID);
            }
        }
        discard();
    }

    @Override
    public void remove(@NotNull RemovalReason reason) {
        if (!level().isClientSide() && !burst && level() instanceof ServerLevel serverLevel) {
            StormSurgeHandler.revokeCasterBuffs(serverLevel, ownerUUID);
        }
        super.remove(reason);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return true;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    @NotNull
    // 1.21.1: Forge 的实体出生包工具方法 getEntitySpawningPacket 已整体删除。
    // 旧调用等价于原版默认实现 Entity#getAddEntityPacket(ServerEntity)（body 就是 new ClientboundAddEntityPacket(this, entity)），
    // 因此这里不再 override，直接沿用 Entity 的默认实现 —— 发包内容与旧版逐字段一致。
    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag tag) {
        if (tag.hasUUID("Owner")) {
            ownerUUID = tag.getUUID("Owner");
        }
        double dx = tag.getDouble("DirX");
        double dy = tag.getDouble("DirY");
        double dz = tag.getDouble("DirZ");
        Vec3 dir = new Vec3(dx, dy, dz);
        setDirection(dir.lengthSqr() < 1.0E-6D ? new Vec3(0.0D, 0.0D, 1.0D) : dir);
        travelled = tag.getDouble("Travelled");
        life = tag.getInt("Life");
        burst = tag.getBoolean("Burst");
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag tag) {
        if (ownerUUID != null) {
            tag.putUUID("Owner", ownerUUID);
        }
        tag.putDouble("DirX", direction.x);
        tag.putDouble("DirY", direction.y);
        tag.putDouble("DirZ", direction.z);
        tag.putDouble("Travelled", travelled);
        tag.putInt("Life", life);
        tag.putBoolean("Burst", burst);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 2, state -> state.setAndContinue(FLY)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public ResourceLocation model() {
        return MODEL;
    }

    @Override
    public ResourceLocation texture() {
        return TEXTURE;
    }

    @Override
    public ResourceLocation animation() {
        return ANIMATION;
    }

    @Override
    public boolean translucentTexture() {
        return true;
    }
}
