package org.bytechen.rottenruins.api.infection.event;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.Event;

/**
 * 击杀计数变更事件。
 * 在实体击杀计数已变更后触发（不可取消），
 * 携带变更前后的值，供其他模组响应计数变化。
 */
// 1.21.1 迁移说明：本事件在 1.20.1 也不可取消（无 @Cancelable、无 setCanceled 调用），故未 implements ICancellableEvent —— 不是迁移遗漏。
public class KillCountChangeEvent extends Event {

    private final LivingEntity entity;
    private final int oldCount;
    private final int newCount;

    public KillCountChangeEvent(LivingEntity entity, int oldCount, int newCount) {
        this.entity = entity;
        this.oldCount = oldCount;
        this.newCount = newCount;
    }

    public LivingEntity getEntity() {
        return entity;
    }

    public int getOldCount() {
        return oldCount;
    }

    public int getNewCount() {
        return newCount;
    }
}
