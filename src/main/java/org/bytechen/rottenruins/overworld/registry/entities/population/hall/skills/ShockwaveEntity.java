package org.bytechen.rottenruins.overworld.registry.entities.population.hall.skills;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.bytechen.rottenruins.overworld.registry.EntityTypeRegistry;

public class ShockwaveEntity extends Entity {

    private static final EntityDataAccessor<Float> DATA_SPREAD_SPEED =
            SynchedEntityData.defineId(ShockwaveEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_MAX_RADIUS =
            SynchedEntityData.defineId(ShockwaveEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_LIFETIME =
            SynchedEntityData.defineId(ShockwaveEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_ALPHA =
            SynchedEntityData.defineId(ShockwaveEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_RING_POS =
            SynchedEntityData.defineId(ShockwaveEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_RING_WID =
            SynchedEntityData.defineId(ShockwaveEntity.class, EntityDataSerializers.FLOAT);

    private static final float DEF_SPEED = 3f, DEF_RADIUS = 8f, DEF_ALPHA = 1f;
    /**
     * ringPos / ringWidth 供着色器决定“压缩壳”的厚度：
     * {@code 壳厚 = 波半径 × (0.18 + 0.34 × ringWidth)}，
     * ringWidth = 0.95 时壳厚约为波半径的 50%。
     * 取值偏厚是为了让波前在远处也仍是一整条厚带而不是发丝线；
     * 想更薄/更厚只需调这两个同步参数（配合
     * {@code rendertype_shockwave.fsh} 里的 BAND_BASE / BAND_PER_RING）。
     */
    private static final float DEF_RING_POS = 0.10f, DEF_RING_WID = 0.95f;
    private static final int DEF_LIFE = 60;

    private int age;

    public ShockwaveEntity(EntityType<?> type, Level level) { super(type, level); noCulling = true; }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_SPREAD_SPEED, DEF_SPEED);
        builder.define(DATA_MAX_RADIUS, DEF_RADIUS);
        builder.define(DATA_LIFETIME, DEF_LIFE);
        builder.define(DATA_ALPHA, DEF_ALPHA);
        builder.define(DATA_RING_POS, DEF_RING_POS);
        builder.define(DATA_RING_WID, DEF_RING_WID);
    }

    public float getSpreadSpeed()  { return entityData.get(DATA_SPREAD_SPEED); }
    public float getMaxRadius()    { return entityData.get(DATA_MAX_RADIUS); }
    public int   getLifetime()     { return entityData.get(DATA_LIFETIME); }
    public float getAlpha()        { return entityData.get(DATA_ALPHA); }
    public float getRingPosition() { return entityData.get(DATA_RING_POS); }
    public float getRingWidth()    { return entityData.get(DATA_RING_WID); }
    public int   getAge()          { return age; }
    public float getLifeProgress() { int lt = getLifetime(); return lt <= 0 ? 1f : Math.min(age / (float) lt, 1f); }

    public void setSpreadSpeed(float v)  { entityData.set(DATA_SPREAD_SPEED, v); }
    public void setMaxRadius(float v)    { entityData.set(DATA_MAX_RADIUS, v); }
    public void setLifetime(int v)       { entityData.set(DATA_LIFETIME, v); }
    public void setAlpha(float v)        { entityData.set(DATA_ALPHA, v); }
    public void setRingPosition(float v) { entityData.set(DATA_RING_POS, v); }
    public void setRingWidth(float v)    { entityData.set(DATA_RING_WID, v); }

    @Override public void tick() {
        if (isPassenger() && getVehicle() != null && !getVehicle().isPassengerOfSameVehicle(this)) stopRiding();
        age++;
        float rawR = age / 20f * getSpreadSpeed();
        if (!level().isClientSide() && (age >= getLifetime() || rawR >= getMaxRadius())) discard();
    }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return true; }
    @Override public boolean isPickable()  { return false; }
    @Override public boolean isAttackable(){ return false; }

    @Override public void readAdditionalSaveData(CompoundTag t) {
        age = t.getInt("Age");
        if (t.contains("Speed"))  setSpreadSpeed(t.getFloat("Speed"));
        if (t.contains("Radius")) setMaxRadius(t.getFloat("Radius"));
        if (t.contains("Life"))   setLifetime(t.getInt("Life"));
        if (t.contains("Alpha"))  setAlpha(t.getFloat("Alpha"));
        if (t.contains("RPos"))   setRingPosition(t.getFloat("RPos"));
        if (t.contains("RWid"))   setRingWidth(t.getFloat("RWid"));
    }
    @Override public void addAdditionalSaveData(CompoundTag t) {
        t.putInt("Age", age); t.putFloat("Speed", getSpreadSpeed()); t.putFloat("Radius", getMaxRadius());
        t.putInt("Life", getLifetime()); t.putFloat("Alpha", getAlpha());
        t.putFloat("RPos", getRingPosition()); t.putFloat("RWid", getRingWidth());
    }
    // 1.21.1: Forge 的实体出生包工具方法 getEntitySpawningPacket 已整体删除。
    // 旧调用等价于原版默认实现 Entity#getAddEntityPacket(ServerEntity)（body 就是 new ClientboundAddEntityPacket(this, entity)），
    // 因此这里不再 override，直接沿用 Entity 的默认实现 —— 发包内容与旧版逐字段一致。
    public static ShockwaveEntity spawn(Level level, Vec3 pos,
                                         float speed, float radius, int life, float alpha,
                                         float ringPos, float ringWid) {
        ShockwaveEntity e = new ShockwaveEntity(EntityTypeRegistry.SHOCKWAVE.get(), level);
        e.setPos(pos);
        e.setSpreadSpeed(speed); e.setMaxRadius(radius); e.setLifetime(life);
        e.setAlpha(alpha); e.setRingPosition(ringPos); e.setRingWidth(ringWid);
        level.addFreshEntity(e);
        return e;
    }
    public static ShockwaveEntity spawn(Level level, Vec3 pos, float speed, float radius, int life, float alpha) {
        return spawn(level, pos, speed, radius, life, alpha, DEF_RING_POS, DEF_RING_WID);
    }
}
