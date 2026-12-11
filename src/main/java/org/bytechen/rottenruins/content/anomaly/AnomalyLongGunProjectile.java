package org.bytechen.rottenruins.content.anomaly;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import org.bytechen.rottenruins.api.anomaly.AnomalyType;
import org.bytechen.rottenruins.api.render.IAutoRenderableProjectile;
import org.bytechen.rottenruins.gameplay.anomaly.AnomalyGunImpact;
import org.bytechen.rottenruins.utils.ModUtils;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.UUID;

/**
 * 「异常长铳」发射的异常弹丸。
 *
 * <p>异常类型随弹丸同步（{@link SynchedEntityData} 存一个 byte），命中时把类型交给
 * {@link AnomalyGunImpact} 结算：玩家走异常进度链路，生物吃即时残留效果。
 * 弹丸本身不做重力，枪口速度 2.6 格/tick，40 tick 后自行消失。</p>
 */
public class AnomalyLongGunProjectile extends ThrowableProjectile implements IAutoRenderableProjectile {

    private static final EntityDataAccessor<Byte> AMMO =
            SynchedEntityData.defineId(AnomalyLongGunProjectile.class, EntityDataSerializers.BYTE);
    /** 发射时的玩家朝向（yaw/pitch），只用于渲染时把模型对准飞行方向。 */
    private static final EntityDataAccessor<Float> AIM_YAW =
            SynchedEntityData.defineId(AnomalyLongGunProjectile.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> AIM_PITCH =
            SynchedEntityData.defineId(AnomalyLongGunProjectile.class, EntityDataSerializers.FLOAT);

    private static final ResourceLocation MODEL = ModUtils.modLoc("geo/anomaly_long_gun_projectile.geo.json");
    private static final ResourceLocation TEXTURE = ModUtils.modLoc("textures/entity/anomaly_long_gun_projectile.png");
    private static final ResourceLocation ANIMATION = ModUtils.modLoc("animations/anomaly_long_gun_projectile.animation.json");

    private static final float DAMAGE = 6.0F;
    private static final int MAX_LIFE_TICKS = 40;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public AnomalyLongGunProjectile(EntityType<? extends ThrowableProjectile> type, Level level) {
        super(type, level);
        this.noCulling = true;
        // 枪打出去的是"弹"而不是"抛物线石子"：关掉重力，玩家看到的就是准星方向。
        this.setNoGravity(true);
    }

    public void setAmmo(AnomalyType type) {
        entityData.set(AMMO, (byte) type.ordinal());
    }

    public AnomalyType ammo() {
        AnomalyType[] types = AnomalyType.values();
        return types[Math.floorMod(entityData.get(AMMO), types.length)];
    }

    /** 记录发射方向（玩家视角的 yaw/pitch）。渲染器据此把模型对准飞行方向。 */
    public void setAim(float yaw, float pitch) {
        entityData.set(AIM_YAW, yaw);
        entityData.set(AIM_PITCH, pitch);
    }

    public float aimYaw() {
        return entityData.get(AIM_YAW);
    }

    public float aimPitch() {
        return entityData.get(AIM_PITCH);
    }

    @Override
    public void defineSynchedData() {
        entityData.define(AMMO, (byte) 0);
        entityData.define(AIM_YAW, 0.0F);
        entityData.define(AIM_PITCH, 0.0F);
    }

    @Override
    public void tick() {
        super.tick();
        if (tickCount > MAX_LIFE_TICKS) {
            discard();
            return;
        }
        if (!level().isClientSide()) {
            // 速度一旦归零（撞过方块、被别的逻辑拦住），立刻结束这一发，不留"插在地上"的假实体。
            if (tickCount > 1 && getDeltaMovement().lengthSqr() < 1.0E-6D) {
                discard();
                return;
            }
        } else {
            spawnTrail();
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        if (level().isClientSide()) return;
        if (result.getEntity() instanceof LivingEntity target) {
            AnomalyType type = ammo();
            UUID shooter = getOwner() != null ? getOwner().getUUID() : getUUID();
            LivingEntity owner = getOwner() instanceof LivingEntity living ? living : null;
            AnomalyGunImpact.hit(target, damageSources().mobProjectile(this, owner), shooter, type, DAMAGE);
            burst(type, target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D));
        }
        discard();
    }

    /**
     * 撞到方块就地结束。
     *
     * <p>刻意<b>不调用</b>父类的 {@code onHitBlock}：它会把速度改小再把实体贴到方块表面，
     * 弹丸会像"插在地上"停留一小会儿；这里只放命中粒子然后丢弃。</p>
     */
    @Override
    public void onHit(HitResult result) {
        if (result instanceof BlockHitResult blockHit) {
            if (!level().isClientSide()) burst(ammo(), blockHit.getLocation());
            discard();
            return;
        }
        super.onHit(result);
    }

    private void spawnTrail() {
        Vec3 motion = getDeltaMovement();
        level().addParticle(trailParticle(ammo()),
                getX() - motion.x * 0.5D, getY() - motion.y * 0.5D, getZ() - motion.z * 0.5D,
                -motion.x * 0.1D, -motion.y * 0.1D, -motion.z * 0.1D);
    }

    private void burst(AnomalyType type, Vec3 position) {
        if (!(level() instanceof ServerLevel server)) return;
        server.sendParticles(trailParticle(type), position.x, position.y, position.z,
                12, 0.2D, 0.2D, 0.2D, 0.06D);
    }

    private static ParticleOptions trailParticle(AnomalyType type) {
        return switch (type) {
            case HEAT -> ParticleTypes.FLAME;
            case COLD -> ParticleTypes.SNOWFLAKE;
            case ACID -> ParticleTypes.WITCH;
            // 坍缩弹暂无专属粒子，先用烟尘占位
            case COLLAPSE -> ParticleTypes.ASH;
        };
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("Ammo", entityData.get(AMMO));
        tag.putFloat("AimYaw", aimYaw());
        tag.putFloat("AimPitch", aimPitch());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(AMMO, tag.getByte("Ammo"));
        setAim(tag.getFloat("AimYaw"), tag.getFloat("AimPitch"));
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "flight_controller", 0, state -> {
            state.setAndContinue(RawAnimation.begin().thenLoop("unknow"));
            return PlayState.CONTINUE;
        }));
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
}
