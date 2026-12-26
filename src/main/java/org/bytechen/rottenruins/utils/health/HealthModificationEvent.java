package org.bytechen.rottenruins.utils.health;

import net.minecraft.world.entity.LivingEntity;

/**
 * 血量修改事件：在 HealthEngine 真正写入之前派发，监听器可修改目标血量参数。
 *
 * <p>{@link #getBefore()} 是当前读数，{@link #getTarget()} 是将要传给
 * {@code setHealth} 的参数。监听器只在 {@link #isDecrease()} 时介入，就能统一处理
 * {@code SetHealthDieUnti}、{@code DirectHealth}、{@code HealthAccess.writeUsingSetter}
 * 等不经过原版受伤事件的改血路径。</p>
 */
public final class HealthModificationEvent {
    private final LivingEntity entity;
    private final float before;
    private float target;

    public HealthModificationEvent(LivingEntity entity, float before, float target) {
        this.entity = entity;
        this.before = before;
        this.target = target;
    }

    public LivingEntity getEntity() {
        return entity;
    }

    public float getBefore() {
        return before;
    }

    /** 将传给 {@code setHealth} 的新血量参数。 */
    public float getTarget() {
        return target;
    }

    public void setTarget(float target) {
        if (Float.isFinite(target)) this.target = target;
    }

    /** 本次修改是否在降低血量。 */
    public boolean isDecrease() {
        return Float.isFinite(target) && target < before;
    }

    /** 拟扣除的血量；不是减血时为 0。 */
    public float getDecrease() {
        return isDecrease() ? before - target : 0.0F;
    }

    /**
     * 把本次扣血减少指定数值：提高 setHealth 的目标血量，最高只到修改前的读数。
     * 不足以扣满时直接回到当前血量，而不会反向治疗。
     */
    public void reduceDecrease(float amount) {
        if (!Float.isFinite(amount) || amount <= 0.0F || !isDecrease()) return;
        target = Math.min(before, target + amount);
    }
}
