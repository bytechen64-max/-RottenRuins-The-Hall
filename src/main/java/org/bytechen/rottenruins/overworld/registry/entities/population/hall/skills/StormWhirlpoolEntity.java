package org.bytechen.rottenruins.overworld.registry.entities.population.hall.skills;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.bytechen.rottenruins.event.impl.StormSurgeHandler;
import org.bytechen.rottenruins.overworld.registry.EntityTypeRegistry;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * <b>风暴潮</b>落地后的水漩涡 —— 占地 3×3 格、贴地的一层水盘。
 *
 * <p>生存 {@value #LIFETIME} tick（20 秒）。期间每 tick 由
 * {@link StormSurgeHandler#applyWhirlpool} 把范围内的生物往切线方向甩、并持续减速；
 * 每 {@value #DAMAGE_INTERVAL} tick 结算一次 {@value #DAMAGE} 点伤害。
 * 施法者的「攻击距离 / 攻击速度翻倍」由它在生成时接管，消失时收掉。</p>
 *
 * <h3>为什么不是模型</h3>
 * <p>这个实体<b>没有任何几何资源</b>：可见部分完全由
 * {@code rendertype_storm_whirlpool} 着色器按极坐标程序化画出来
 * （见 {@code StormWhirlpoolRenderer#renderOne}）。所以这里不实现
 * {@code IAutoRenderableEntity}，也不持有 geckolib 缓存 —— 换皮/改观感只动
 * 着色器，不需要重新导出模型。</p>
 */
public class StormWhirlpoolEntity extends Entity {

    /** 生存时间：20 秒。 */
    public static final int LIFETIME = 400;

    /** 作用半径（格）：3×3 的漩涡，外沿比碰撞箱略大一点。 */
    public static final double RADIUS = 5.2D;

    /** 水壁高度（格）：约半径的一半，太高会挡视线。 */
    public static final double WALL_HEIGHT = 2.40D;

    /** 单次伤害（点）。 */
    public static final float DAMAGE = 16.0F;

    /** 两次伤害之间的 tick 数。 */
    public static final int DAMAGE_INTERVAL = 10;

    /** 减速持续 tick。 */
    public static final int SLOW_TICKS = 60;

    @Nullable
    private UUID ownerUUID;
    private int life;

    public StormWhirlpoolEntity(EntityType<? extends StormWhirlpoolEntity> type, Level level) {
        super(type, level);
        this.noCulling = true;
        this.setNoGravity(true);
    }

    public static StormWhirlpoolEntity spawnSkill(ServerLevel level, Vec3 pos, @Nullable UUID ownerUUID) {
        StormWhirlpoolEntity pool = new StormWhirlpoolEntity(EntityTypeRegistry.STORM_WHIRLPOOL.get(), level);
        // 漩涡是一层贴地的水盘：从爆点往下找地面，找不到（空中炸开）就留在原高度往下偏一点。
        Vec3 from = pos.add(0.0D, 0.5D, 0.0D);
        Vec3 to = pos.add(0.0D, -6.0D, 0.0D);
        BlockHitResult hit = level.clip(new ClipContext(from, to,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, pool));
        double y = hit.getType() == HitResult.Type.MISS ? pos.y - 0.55D : hit.getLocation().y + 0.06D;
        pool.setPos(pos.x, y, pos.z);
        pool.ownerUUID = ownerUUID;
        level.addFreshEntity(pool);
        level.sendParticles(ParticleTypes.SPLASH, pos.x, pos.y, pos.z, 40, 1.4D, 0.3D, 1.4D, 0.2D);
        return pool;
    }

    @Nullable
    public UUID ownerUUID() {
        return ownerUUID;
    }

    @Override
    public void tick() {
        super.tick();

        if (level().isClientSide()) {
            return;
        }

        if (++life > LIFETIME) {
            discard();
            return;
        }

        if (level() instanceof ServerLevel serverLevel) {
            StormSurgeHandler.applyWhirlpool(serverLevel, this);
        }
    }

    @Override
    public void remove(@NotNull RemovalReason reason) {
        if (!level().isClientSide() && level() instanceof ServerLevel serverLevel) {
            StormSurgeHandler.revokeCasterBuffs(serverLevel, ownerUUID);
        }
        super.remove(reason);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 16384.0D;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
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
        life = tag.getInt("Life");
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag tag) {
        if (ownerUUID != null) {
            tag.putUUID("Owner", ownerUUID);
        }
        tag.putInt("Life", life);
    }
}
