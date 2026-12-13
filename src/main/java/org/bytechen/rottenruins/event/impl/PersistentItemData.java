package org.bytechen.rottenruins.event.impl;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.component.DataComponents;
import org.bytechen.rottenruins.platform.forge.infection.attachment.Attachments;

import java.util.function.Consumer;

/**
 * 「持久数据」三件套封装：把 1.20.1 Forge 的 {@code getPersistentData()} 一次性收敛成一个入口，
 * 避免在 16 个文件里各写一遍 {@code DataComponents.CUSTOM_DATA + CustomData}。
 *
 * <h3>两条路线（1.21.1 的事实）</h3>
 * <ol>
 *   <li><b>ItemStack</b>：{@code ItemStack} 不实现 {@code IAttachmentHolder}（它只
 *       {@code implements DataComponentHolder, MutableDataComponentHolder, IItemStackExtension}），
 *       所以物品上的数据只能走 {@link DataComponents#CUSTOM_DATA} + {@link CustomData}。
 *       这就是 1.20.1 {@code stack.getOrCreateTag()} / {@code stack.getTag()} 的等价物。</li>
 *   <li><b>Entity / Level / BlockEntity</b>：它们 {@code extends AttachmentHolder}，
 *       所以实体上的持久数据走附件 {@link Attachments#PERSISTENT_NBT}
 *       （{@code copyOnDeath()} —— 对齐 1.20.1 {@code Player.PERSISTED_NBT_TAG} 跨死亡保留的语义）。
 *       {@code Entity#getPersistentData()} 在 21.1 已不存在。</li>
 * </ol>
 *
 * <h3>读写语义（重要）</h3>
 * <ul>
 *   <li>{@link #get(ItemStack)} / {@link #get(Entity)} 返回的是<b>副本</b> —— 改了它不会写回。
 *       这是刻意的：{@code CustomData#copyTag()} 本来就是防御性拷贝，而 1.20.1 的
 *       {@code getPersistentData()} 返回活引用、改完还得靠 {@code markUpdated}。
 *       能"改了就算"的写法只有 {@link #update(ItemStack, Consumer)} / {@link #update(Entity, Consumer)}。</li>
 *   <li>{@link #remove(ItemStack, String)} 在 tag 空了之后会顺手 {@code DataComponents.CUSTOM_DATA}，
 *       不留空组件（等价 1.20.1 的 {@code tag.isEmpty() → setTag(null)} 习惯）。</li>
 *   <li>实体侧 {@link #update(Entity, Consumer)} 会 {@code syncData} —— 1.21 的附件没有脏标记，
 *       想让客户端看到就必须显式推一次（对应 1.20.1 的 {@code PacketSyncCapability}）。</li>
 * </ul>
 */
public final class PersistentItemData {

    private PersistentItemData() {
    }

    // ────────────────────────── ItemStack 侧（DataComponents.CUSTOM_DATA） ──────────────────────────

    /** 读副本（没有自定义数据就是空 tag）。 */
    public static CompoundTag get(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    /** 整体覆盖写入；空 tag 直接清掉组件。 */
    public static void set(ItemStack stack, CompoundTag tag) {
        if (tag == null || tag.isEmpty()) {
            clear(stack);
        } else {
            CustomData.set(DataComponents.CUSTOM_DATA, stack, tag);
        }
    }

    /** 改一处并写回（1.20.1 {@code stack.getOrCreateTag().putX(...)} 的等价写法）。 */
    public static void update(ItemStack stack, Consumer<CompoundTag> op) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, op);
    }

    public static boolean has(ItemStack stack) {
        return stack.has(DataComponents.CUSTOM_DATA);
    }

    public static void remove(ItemStack stack, String key) {
        CompoundTag tag = get(stack);
        if (!tag.contains(key)) {
            return;
        }
        tag.remove(key);
        set(stack, tag);
    }

    /** 清理：整个自定义数据组件摘掉。 */
    public static void clear(ItemStack stack) {
        stack.remove(DataComponents.CUSTOM_DATA);
    }

    // ────────────────────────── Entity 侧（Attachments.PERSISTENT_NBT） ──────────────────────────

    /** 读副本（附件缺省即空 tag，`getData` 永不返回 null）。 */
    public static CompoundTag get(Entity entity) {
        return entity.getData(Attachments.PERSISTENT_NBT).copy();
    }

    /** 整体覆盖写入 + 推一次同步。 */
    public static void set(Entity entity, CompoundTag tag) {
        CompoundTag next = tag == null ? new CompoundTag() : tag.copy();
        entity.setData(Attachments.PERSISTENT_NBT, next);
        entity.syncData(Attachments.PERSISTENT_NBT);
    }

    /** 改一处并写回 + 推一次同步。 */
    public static void update(Entity entity, Consumer<CompoundTag> op) {
        CompoundTag next = get(entity);
        op.accept(next);
        set(entity, next);
    }

    public static boolean has(Entity entity, String key) {
        return entity.getData(Attachments.PERSISTENT_NBT).contains(key);
    }

    public static void remove(Entity entity, String key) {
        CompoundTag tag = get(entity);
        if (!tag.contains(key)) {
            return;
        }
        tag.remove(key);
        set(entity, tag);
    }

    public static void clear(Entity entity) {
        entity.setData(Attachments.PERSISTENT_NBT, new CompoundTag());
        entity.syncData(Attachments.PERSISTENT_NBT);
    }
}
