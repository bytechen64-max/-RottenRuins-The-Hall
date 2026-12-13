package org.bytechen.rottenruins.api.infection.event;

import net.neoforged.bus.api.ICancellableEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/**
 * Fired when the global difficulty is about to change or has changed.
 * <p>
 * All sub-events share the same event bus
 * ({@link net.neoforged.neoforge.common.NeoForge#EVENT_BUS}).
 * Use {@link #isPre()} / {@link #isPost()} to distinguish.
 *
 * <h3>Pre (cancelable)</h3>
 * Fired before the change. Cancel the event to prevent the difficulty switch.
 *
 * <h3>Post (not cancelable)</h3>
 * Fired after the change has been applied and synced to clients.
 * Use this for difficulty-driven gameplay logic.
 *
 * <h3>Usage</h3>
 * <pre>{@code
 * @SubscribeEvent
 * public static void onDifficultyChange(DifficultyChangeEvent.Post event) {
 *     if (event.getNewDifficulty().equals(DifficultyType.HARD.getId())) {
 *         // enable hard-mode mechanics
 *     }
 * }
 * }</pre>
 *
 * @see DifficultyType
 */
// 1.21.1 迁移说明：现存调用点把 post(...) 的返回值当取消判据（KillCountCapability、GlobalDifficultyData、SpellDamageUtil），在不可取消时该分支恒不成立 —— 与 1.20.1 行为一致，属既有死分支，非本次迁移引入。
public abstract class DifficultyChangeEvent extends Event {

    private final ServerLevel overworld;
    private final ResourceLocation oldDifficulty;
    private final ResourceLocation newDifficulty;

    protected DifficultyChangeEvent(ServerLevel overworld, ResourceLocation oldDifficulty,
                                    ResourceLocation newDifficulty) {
        this.overworld = overworld;
        this.oldDifficulty = oldDifficulty;
        this.newDifficulty = newDifficulty;
    }

    /** The overworld dimension. */
    public ServerLevel getOverworld() { return overworld; }

    /** The difficulty before this change. */
    public ResourceLocation getOldDifficulty() { return oldDifficulty; }

    /** The difficulty after this change (proposed value for Pre, confirmed for Post). */
    public ResourceLocation getNewDifficulty() { return newDifficulty; }

    /** @return true if this is a Pre (cancelable) event */
    public boolean isPre() { return this instanceof Pre; }

    /** @return true if this is a Post (notification) event */
    public boolean isPost() { return this instanceof Post; }

    // ==================== Pre ====================

    /**
     * Fired before the global difficulty changes.
     * Cancel this event to prevent the change.
     */
    public static class Pre extends DifficultyChangeEvent implements ICancellableEvent {
        public Pre(ServerLevel overworld, ResourceLocation oldDifficulty, ResourceLocation newDifficulty) {
            super(overworld, oldDifficulty, newDifficulty);
        }

        // 1.20.1: isCancelable()=true（本意可取消）；21.1 由 implements ICancellableEvent 承接
    }

    // ==================== Post ====================

    /**
     * Fired after the global difficulty has been changed and synced to clients.
     * Not cancelable.
     */
    public static class Post extends DifficultyChangeEvent {
        public Post(ServerLevel overworld, ResourceLocation oldDifficulty, ResourceLocation newDifficulty) {
            super(overworld, oldDifficulty, newDifficulty);
        }

        // 1.20.1: isCancelable()=false（本意不可取消）；21.1 无取消 API，语义一致
    }
}
