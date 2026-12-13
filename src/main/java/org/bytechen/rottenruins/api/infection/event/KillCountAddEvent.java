package org.bytechen.rottenruins.api.infection.event;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.Event;

/**
 * 击杀计数增加事件。
 * 在实体击杀计数即将增加时触发，可取消以阻止计数增加。
 * 若未取消，可通过 {@link #setAmount(int)} 修改增加量。
 */
// 1.21.1 迁移说明：本事件在 1.20.1 也不可取消（无 @Cancelable、无 setCanceled 调用），故未 implements ICancellableEvent —— 不是迁移遗漏。
// 1.21.1 迁移说明：现存调用点把 post(...) 的返回值当取消判据（KillCountCapability、GlobalDifficultyData、SpellDamageUtil），在不可取消时该分支恒不成立 —— 与 1.20.1 行为一致，属既有死分支，非本次迁移引入。
public class KillCountAddEvent extends Event {

    private final LivingEntity entity;
    private int amount;

    public KillCountAddEvent(LivingEntity entity, int amount) {
        this.entity = entity;
        this.amount = amount;
    }

    public LivingEntity getEntity() {
        return entity;
    }

    public int getAmount() {
        return amount;
    }

    public void setAmount(int amount) {
        this.amount = Math.max(0, amount);
    }
}
