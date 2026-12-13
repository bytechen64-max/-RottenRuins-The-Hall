package org.bytechen.rottenruins.overworld.registry.entities.entityData;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.LivingEntity;

public class DamageHandle {
    public final static EntityDataAccessor<Integer> HOTDANMAGE =
            SynchedEntityData.defineId(LivingEntity.class, EntityDataSerializers.INT);

    public static void defineDamageFirst(LivingEntity entity) {

    }
}
