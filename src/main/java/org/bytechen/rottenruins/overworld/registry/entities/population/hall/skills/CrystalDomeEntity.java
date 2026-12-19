package org.bytechen.rottenruins.overworld.registry.entities.population.hall.skills;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.apostle.HearthstoneEntity;
import org.bytechen.rottenruins.utils.entity.DamageImmunity;
import org.bytechen.rottenruins.api.anomaly.AnomalyType;
import org.bytechen.rottenruins.gameplay.anomaly.AnomalyRuntime;

import javax.annotation.Nullable;
import java.util.UUID;

/** 重晶守护者的玻璃穹顶：展开、旋转、收缩，逐 tick 对敌造成伤害。 */
public class CrystalDomeEntity extends Entity {

    public static final double RADIUS = 7.0D;
    public static final int GROW_TICKS = 35;
    public static final int TOTAL_TICKS = 140;
    public static final int SHRINK_TICKS = 10;

    @Nullable
    private UUID ownerId;

    public CrystalDomeEntity(EntityType<? extends CrystalDomeEntity> type, Level level) {
        super(type, level);
        this.noCulling = true;
    }

    public void setOwner(@Nullable LivingEntity owner) {
        this.ownerId = owner == null ? null : owner.getUUID();
    }

    public double radius() {
        if (tickCount < GROW_TICKS) {
            return RADIUS * Math.min(1.0D, tickCount / (double) GROW_TICKS);
        }
        int remain = TOTAL_TICKS - tickCount;
        if (remain < SHRINK_TICKS) {
            return RADIUS * Math.max(0.0D, remain / (double) SHRINK_TICKS);
        }
        return RADIUS;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            return;
        }
        double radius = radius();
        if (tickCount >= TOTAL_TICKS || radius <= 0.05D) {
            discard();
            return;
        }
        if (ownerId == null) {
            discard();
            return;
        }
        ServerLevel server = (ServerLevel) level();
        LivingEntity owner = server.getServer() == null ? null : server.getServer().getPlayerList().getPlayer(ownerId);
        AABB area = new AABB(getX() - radius, getY() - 0.5D, getZ() - radius,
                getX() + radius, getY() + 4.0D, getZ() + radius);
        for (LivingEntity target : server.getEntitiesOfClass(LivingEntity.class, area)) {
            if (target == owner || !target.isAlive() || DamageImmunity.isImmune(target)) {
                continue;
            }
            if (HearthstoneEntity.isHallFaction(target)) {
                continue;
            }
            if (target.position().distanceToSqr(position()) > radius * radius) {
                continue;
            }
            target.invulnerableTime = 0;
            target.hurt(damageSources().indirectMagic(this, owner), 1.0F + target.getMaxHealth() * 0.01F);
            AnomalyRuntime.services().addProgress(target, AnomalyType.COLD, 1);
        }
        spinParticles(server, radius);
    }

    private void spinParticles(ServerLevel server, double radius) {
        int points = 24;
        double spin = (tickCount % 40) / 40.0D * Math.PI * 2.0D;
        for (int i = 0; i < points; i++) {
            double angle = spin + i * Math.PI * 2.0D / points;
            double x = getX() + Math.cos(angle) * radius;
            double z = getZ() + Math.sin(angle) * radius;
            server.sendParticles(ParticleTypes.END_ROD, x, getY() + 0.4D, z, 1, 0.0D, 0.9D, 0.0D, 0.0D);
        }
    }

    @Override
    public void defineSynchedData() {
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("owner")) {
            ownerId = tag.getUUID("owner");
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        if (ownerId != null) {
            tag.putUUID("owner", ownerId);
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
