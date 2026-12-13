package org.bytechen.rottenruins.overworld.registry.entities.population.hall.ecological;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.overworld.registry.entities.base.AbstractHallProjectile;
import org.bytechen.rottenruins.utils.ModUtils;
import org.jetbrains.annotations.NotNull;

/**
 * 骸莺吐出的<b>酸弹</b>。
 *
 * <h3>伤害规则</h3>
 * <p>基础 {@value #DAMAGE} 点；命中时如果目标是<b>地面单位</b>（站在地上/不处于飞行或
 * 水中），伤害翻倍到 {@code DAMAGE * }{@value #GROUND_MULTIPLIER}。判定刻意只看"脚是否
 * 踩实"，所以跳起来、落水中、正在滑翔的目标都吃不满这一发 —— 这也是玩家躲酸弹的最直接
 * 办法。</p>
 */
public class AcidBoltProjectile extends AbstractHallProjectile {

    /** 基础伤害（点）。 */
    public static final float DAMAGE = 6.0F;

    /** 命中地面单位时的倍率。 */
    public static final float GROUND_MULTIPLIER = 2.0F;

    /** 水平初速（格/tick）。 */
    public static final float SPEED = 1.65F;

    /** 是否已经打中过活体；用来判断"这一发是不是空了"。 */
    private boolean hitLiving;
    /** 是否已经向射手汇报过这一发落空（只报一次）。 */
    private boolean missReported;

    public AcidBoltProjectile(EntityType<? extends ThrowableProjectile> type, Level level) {
        super(type, level);
        setModel(ModUtils.modLoc("geo/acid_bolt.geo.json"));
        setTexture(ModUtils.modLoc("textures/entity/acid_bolt.png"));
        setAnimation(ModUtils.modLoc("animations/acid_bolt.animation.json"));
    }

    /** 由骸莺调用：从自身喙部朝目标吐一发，带一点随机散布。 */
    public static AcidBoltProjectile shoot(ServerLevel level, LivingEntity shooter, LivingEntity target, float velocity) {
        Vec3 aim = new Vec3(target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ());
        return shootAt(level, shooter, aim, 0.06F / Math.max(velocity, 0.5F));
    }

    /** 由骸莺调用：朝一个**指定的点**吐一发（用于预判提前量 / 修正上一发的落点）。 */
    public static AcidBoltProjectile shootAt(ServerLevel level, LivingEntity shooter, Vec3 aim, float spread) {
        AcidBoltProjectile bolt = new AcidBoltProjectile(
                org.bytechen.rottenruins.overworld.registry.EntityTypeRegistry.ACID_BOLT.get(), level);
        Vec3 from = shooter.getEyePosition().add(0.0D, -0.15D, 0.0D);
        bolt.setPos(from.x, from.y, from.z);
        bolt.setOwner(shooter);

        Vec3 direction = aim.subtract(from);
        if (direction.lengthSqr() < 1.0E-6D) {
            direction = shooter.getLookAngle();
        }
        direction = direction.normalize();
        bolt.shoot(direction.x, direction.y, direction.z, SPEED, Math.max(0.0F, spread));
        level.addFreshEntity(bolt);
        level.playSound(null, shooter.blockPosition(), SoundEvents.LLAMA_SPIT, SoundSource.HOSTILE, 1.0F, 0.7F);
        return bolt;
    }

    /** 落空时通知骸莺：让它修正下一发的提前量与站位。 */
    private void reportMiss() {
        if (this.hitLiving || this.missReported) {
            return;
        }
        this.missReported = true;
        if (getOwner() instanceof GraveWarblerEntity warbler) {
            warbler.onBoltMissed(getX(), getY(), getZ());
        }
    }

    @Override
    protected void onHitLivingEntity(@NotNull LivingEntity target) {
        this.hitLiving = true;
        Entity owner = getOwner();
        float damage = DAMAGE * (isGroundedUnit(target) ? GROUND_MULTIPLIER : 1.0F);
        target.hurt(damageSources().indirectMagic(this, owner == null ? this : owner), damage);

        if (level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.ITEM_SLIME,
                    target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(),
                    12, 0.3D, 0.3D, 0.3D, 0.05D);
        }
    }

    /** 是否算"地面单位"：站在地上、不飞行、不在水里。 */
    public static boolean isGroundedUnit(LivingEntity target) {
        if (target.isFallFlying() || target.isInWaterOrBubble() || target.isInLava()) return false;
        if (target instanceof net.minecraft.world.entity.player.Player player && player.getAbilities().flying) return false;
        return target.onGround();
    }

    @Override
    protected void onHit(@NotNull HitResult result) {
        super.onHit(result);
        if (result instanceof BlockHitResult && level() instanceof ServerLevel serverLevel) {
            reportMiss();
            Vec3 pos = result.getLocation();
            serverLevel.sendParticles(ParticleTypes.ITEM_SLIME, pos.x, pos.y, pos.z, 10, 0.2D, 0.2D, 0.2D, 0.04D);
            level().playSound(null, blockPosition(), SoundEvents.SLIME_BLOCK_BREAK, SoundSource.HOSTILE, 0.6F, 1.4F);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        // 酸弹没有需要同步的自定义字段；Entity 里这是抽象方法，必须实现。
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            Vec3 motion = getDeltaMovement();
            level().addParticle(ParticleTypes.ITEM_SLIME,
                    getX() - motion.x * 0.4D, getY() - motion.y * 0.4D, getZ() - motion.z * 0.4D,
                    0.0D, 0.0D, 0.0D);
            return;
        }
        // 飞了 3 秒还没打到东西：按落空处理，让骸莺换角度重来
        if (this.tickCount > 60) {
            reportMiss();
        }
    }
}
