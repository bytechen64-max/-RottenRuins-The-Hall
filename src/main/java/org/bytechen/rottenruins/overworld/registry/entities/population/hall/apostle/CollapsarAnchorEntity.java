package org.bytechen.rottenruins.overworld.registry.entities.population.hall.apostle;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import org.bytechen.rottenruins.api.render.IAutoRenderableEntity;
import org.bytechen.rottenruins.api.render.IRenderScale;
import org.bytechen.rottenruins.utils.entity.DamageImmunity;
import org.bytechen.rottenruins.utils.ModUtils;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * 萨米使徒的船锚（skill_2 的投掷物）。
 *
 * <p>飞行期间播 {@code a3}（旋转）；落地后炸一次（24 点），**留在原地不销毁**并改播 {@code a1}，
 * 等本体空闲时由本体瞬移过来、再删掉它并接 {@code skill_2end}。10 秒内没落地就自己消失。</p>
 */
public class CollapsarAnchorEntity extends Entity implements IAutoRenderableEntity, IRenderScale {
    private static final double SPEED = 1.35D;
    private static final double BLAST_RADIUS = 3.0D;
    private static final float BLAST_DAMAGE = 24.0F;
    private static final int FLIGHT_LIFETIME = 200;
    /** 落地后最多留这么久（tick）：本体一直没空过来就自己消失，免得锚点永远躺在地上。 */
    private static final int LANDED_LIFETIME = 200;
    private static final double GIANT_SCALE = 10.0D;
    private static final double GIANT_RADIUS = BLAST_RADIUS * GIANT_SCALE;
    private static final float GIANT_DAMAGE = 50.0F;
    private static final int GIANT_FALL_TICKS = 5;
    private static final double GIANT_HEIGHT = 24.0D;
    private static final int GIANT_LANDED_LIFETIME = 20;
    private static final EntityDataAccessor<Boolean> DATA_GIANT =
            SynchedEntityData.defineId(CollapsarAnchorEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Long> DATA_GIANT_TARGET_Y =
            SynchedEntityData.defineId(CollapsarAnchorEntity.class, EntityDataSerializers.LONG);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final long flightEndsAt;

    @Nullable
    private UUID ownerId;
    private boolean landed;
    private int landedTicks;

    public CollapsarAnchorEntity(EntityType<? extends CollapsarAnchorEntity> type, Level level) {
        super(type, level);
        this.flightEndsAt = level.getGameTime() + FLIGHT_LIFETIME;
        this.noCulling = true;
    }

    @Nullable
    public static CollapsarAnchorEntity launch(ServerLevel level, LivingEntity owner, Vec3 from, Vec3 toward) {
        CollapsarAnchorEntity anchor = new CollapsarAnchorEntity(
                org.bytechen.rottenruins.overworld.registry.EntityTypeRegistry.COLLAPSAR_ANCHOR.get(), level);
        anchor.ownerId = owner.getUUID();
        anchor.moveTo(from.x, from.y, from.z, owner.getYRot(), 0.0F);
        Vec3 dir = toward.subtract(from);
        if (dir.lengthSqr() > 1.0E-4D) {
            dir = dir.normalize();
        }
        anchor.setDeltaMovement(dir.x * SPEED, dir.y * SPEED, dir.z * SPEED);
        if (!level.addFreshEntity(anchor)) return null;
        anchor.triggerAnim("anchor_controller", "a3");
        return anchor;
    }

    /** skill_5：上空汇聚的 10 倍船锚，砸下后不传送本体。 */
    public static CollapsarAnchorEntity summonGiant(ServerLevel level, LivingEntity owner, Vec3 target) {
        CollapsarAnchorEntity anchor = new CollapsarAnchorEntity(
                org.bytechen.rottenruins.overworld.registry.EntityTypeRegistry.COLLAPSAR_ANCHOR.get(), level);
        anchor.ownerId = owner.getUUID();
        anchor.entityData.set(DATA_GIANT, true);
        anchor.entityData.set(DATA_GIANT_TARGET_Y, Double.doubleToLongBits(target.y));
        anchor.moveTo(target.x, target.y + GIANT_HEIGHT, target.z, owner.getYRot(), 0.0F);
        level.addFreshEntity(anchor);
        anchor.triggerAnim("anchor_controller", "a1");
        return anchor;
    }

    public boolean isGiant() {
        return this.entityData.get(DATA_GIANT);
    }

    /** 是否已经落地：本体据此决定要不要瞬移过来收招。 */
    public boolean hasLanded() {
        return this.landed;
    }

    boolean isFlightExpired() {
        return !this.landed && this.level().getGameTime() >= this.flightEndsAt;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel server)) {
            if (this.isGiant()) {
                this.setPos(this.getX(), this.giantY(0.0D), this.getZ());
            }
            return;
        }
        if (this.isGiant()) {
            this.tickGiant();
            return;
        }
        if (this.landed) {
            if (++this.landedTicks > LANDED_LIFETIME) {
                this.discard();
            }
            return;
        }
        if (isFlightExpired()) {
            this.discard();
            return;
        }
        Vec3 motion = this.getDeltaMovement();
        Vec3 next = this.position().add(motion);
        BlockPos nextBlock = BlockPos.containing(next);
        if (!server.isPositionEntityTicking(nextBlock)) {
            this.discard();
            return;
        }
        if (server.getBlockState(nextBlock).isSolid()) {
            this.land();
            return;
        }
        this.setPos(next.x, next.y, next.z);
        if (this.onGround()) {
            this.land();
        }
    }

    private void tickGiant() {
        if (this.landed) {
            this.landedTicks++;
            if (this.level() instanceof ServerLevel server && this.landedTicks % 2 == 0) {
                server.sendParticles(ParticleTypes.PORTAL, this.getX(), this.getY() + 2.0D, this.getZ(),
                        20, 2.0D, 2.5D, 2.0D, 0.25D);
            }
            if (this.landedTicks >= GIANT_LANDED_LIFETIME) {
                this.dissolveGiant();
                this.discard();
            }
            return;
        }
        double t = Math.min(this.tickCount, GIANT_FALL_TICKS);
        this.setPos(this.getX(), this.giantY(0.0D), this.getZ());
        if (this.level() instanceof ServerLevel server) {
            double radius = 1.0D + 3.0D * (1.0D - (double) t / GIANT_FALL_TICKS);
            server.sendParticles(ParticleTypes.REVERSE_PORTAL, this.getX(), this.getY() + 4.0D, this.getZ(),
                    20, radius, radius, radius, 0.2D);
            server.sendParticles(ParticleTypes.PORTAL, this.getX(), this.getY() + 4.0D, this.getZ(),
                    14, radius * 0.7D, radius * 0.7D, radius * 0.7D, 0.25D);
        }
        if (this.tickCount >= GIANT_FALL_TICKS) {
            this.land();
        }
    }

    private double giantY(double partialTick) {
        double targetY = Double.longBitsToDouble(this.entityData.get(DATA_GIANT_TARGET_Y));
        double t = Math.min(this.tickCount + partialTick, GIANT_FALL_TICKS);
        return Mth.lerp(t / GIANT_FALL_TICKS, targetY + GIANT_HEIGHT, targetY);
    }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int lerpSteps, boolean teleport) {
        if (this.isGiant()) return;
        super.lerpTo(x, y, z, yaw, pitch, lerpSteps, teleport);
    }

    private void dissolveGiant() {
        if (!(this.level() instanceof ServerLevel server)) return;
        server.sendParticles(ParticleTypes.REVERSE_PORTAL, this.getX(), this.getY() + 2.0D, this.getZ(),
                120, 2.0D, 2.5D, 2.0D, 0.35D);
        server.sendParticles(ParticleTypes.PORTAL, this.getX(), this.getY() + 2.0D, this.getZ(),
                80, 1.8D, 2.2D, 1.8D, 0.5D);
        server.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 2.0D, this.getZ(),
                24, 1.5D, 2.0D, 1.5D, 0.05D);
        server.playSound(null, this.blockPosition(), SoundEvents.ENDERMAN_TELEPORT,
                SoundSource.HOSTILE, 1.0F, 0.7F);
    }

    private void land() {
        this.landed = true;
        this.setDeltaMovement(Vec3.ZERO);
        if (!(this.level() instanceof ServerLevel server)) {
            return;
        }
        boolean giant = this.isGiant();
        AABB box = new AABB(this.position(), this.position()).inflate(giant ? GIANT_RADIUS : BLAST_RADIUS);
        LivingEntity owner = this.owner();
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && !DamageImmunity.isImmune(e) && e != owner)) {
            victim.invulnerableTime = 0;
            victim.hurt(this.damageSources().indirectMagic(this, owner), giant ? GIANT_DAMAGE : BLAST_DAMAGE);
        }
        if (giant) {
            for (int i = 0; i < 8; i++) {
                server.sendParticles(ParticleTypes.EXPLOSION_EMITTER,
                        this.getX() + (i % 3 - 1) * 12.0D, this.getY() + 2.0D,
                        this.getZ() + (i / 3 - 1) * 12.0D, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
            server.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY() + 1.0D, this.getZ(),
                    48, 12.0D, 0.8D, 12.0D, 0.0D);
            server.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 1.0D, this.getZ(),
                    64, 14.0D, 1.0D, 14.0D, 0.05D);
            server.playSound(null, this.blockPosition(), SoundEvents.GENERIC_EXPLODE,
                    SoundSource.HOSTILE, 4.0F, 0.4F);
        } else {
            server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, this.getX(), this.getY() + 0.4D, this.getZ(), 1, 0.0D, 0.0D, 0.0D, 0.0D);
            server.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY() + 0.4D, this.getZ(), 18, 0.9D, 0.5D, 0.9D, 0.0D);
            server.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 0.6D, this.getZ(), 24, 1.1D, 0.6D, 1.1D, 0.02D);
            server.playSound(null, this.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 2.0F, 0.5F);
        }
        // 不再把本体拉过来：本体要等自己那一招收完、空闲下来才瞬移（见 CollapsarEntity 的锚点追击逻辑）
        this.triggerAnim("anchor_controller", "a1");
    }

    @Nullable
    private LivingEntity owner() {
        if (this.ownerId == null || this.level().getServer() == null) {
            return null;
        }
        for (var level : this.level().getServer().getAllLevels()) {
            if (level.getEntity(this.ownerId) instanceof LivingEntity living) {
                return living;
            }
        }
        return null;
    }

    @Override
    public void defineSynchedData() {
        this.entityData.define(DATA_GIANT, false);
        this.entityData.define(DATA_GIANT_TARGET_Y, 0L);
    }

    @Override
    public Vec3 renderScale(float partialTick) {
        if (!this.isGiant()) return new Vec3(1.0D, 1.0D, 1.0D);
        float progress = Mth.clamp((this.tickCount + partialTick) / (float) GIANT_FALL_TICKS, 0.0F, 1.0F);
        double scale = Mth.lerp(progress, 0.4D, GIANT_SCALE);
        return new Vec3(scale, scale, scale);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag nbt) {
    }

    @Override
    public void addAdditionalSaveData(CompoundTag nbt) {
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<CollapsarAnchorEntity> anchor =
                new AnimationController<>(this, "anchor_controller", 2, state -> PlayState.STOP);
        anchor.triggerableAnim("a3", RawAnimation.begin().thenPlay("a3"));
        anchor.triggerableAnim("a1", RawAnimation.begin().thenPlay("a1"));
        controllers.add(anchor);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    @Override
    public ResourceLocation model() {
        return ModUtils.modLoc("geo/collapsar_anchor.geo.json");
    }

    @Override
    public ResourceLocation texture() {
        return ModUtils.modLoc("textures/entity/collapsar_anchor.png");
    }

    @Override
    public ResourceLocation animation() {
        return ModUtils.modLoc("animations/collapsar_anchor.animation.json");
    }
}
