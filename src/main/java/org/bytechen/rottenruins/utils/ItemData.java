package org.bytechen.rottenruins.utils;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.NotNull;

/**
 * 1.21.1 {@link ItemStack} 自定义数据的<b>统一收口</b>。
 *
 * <p>1.21 起 {@code ItemStack#getOrCreateTag() / getTag() / setTag()} 已被移除，
 * 自定义数据只剩 {@link DataComponents#CUSTOM_DATA}（{@link CustomData}）这一条通路。
 * 本项目原来把 {@link CompoundTag} 到处传来传去，这里改成：</p>
 *
 * <ul>
 *   <li><b>读</b>：{@code copyTag()} 拿到副本后<b>立刻</b>转成 int / double / boolean 等原语返回，
 *       业务层不再持有 {@link CompoundTag}；</li>
 *   <li><b>写</b>：走 {@link CustomData#update} 只改单个键，不整体覆盖其它自定义数据；</li>
 *   <li><b>搬运</b>：只搬 CUSTOM_DATA，附魔 / 自定义名称等原生组件请用
 *       {@link ItemStack#applyComponents(net.minecraft.core.component.DataComponentMap)}。</li>
 * </ul>
 *
 * <p>语义与 1.20.1 的 NBT 版本逐条对齐（含"键不存在"的缺省值），不改变任何玩法数值。</p>
 */
public final class ItemData {

    private ItemData() {}

    /** 是否带有任何自定义数据。等价旧 {@code stack.hasTag()}。 */
    public static boolean hasAny(@NotNull ItemStack stack) {
        return stack.has(DataComponents.CUSTOM_DATA);
    }

    /** 自定义数据里是否存在该键。 */
    public static boolean contains(@NotNull ItemStack stack, @NotNull String key) {
        return readAll(stack).contains(key);
    }

    public static int getInt(@NotNull ItemStack stack, @NotNull String key, int fallback) {
        CompoundTag tag = readAll(stack);
        return tag.contains(key) ? tag.getInt(key) : fallback;
    }

    public static double getDouble(@NotNull ItemStack stack, @NotNull String key, double fallback) {
        CompoundTag tag = readAll(stack);
        return tag.contains(key) ? tag.getDouble(key) : fallback;
    }

    public static boolean getBoolean(@NotNull ItemStack stack, @NotNull String key, boolean fallback) {
        CompoundTag tag = readAll(stack);
        return tag.contains(key) ? tag.getBoolean(key) : fallback;
    }

    public static void setInt(@NotNull ItemStack stack, @NotNull String key, int value) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(key, value));
    }

    public static void setDouble(@NotNull ItemStack stack, @NotNull String key, double value) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putDouble(key, value));
    }

    public static void setBoolean(@NotNull ItemStack stack, @NotNull String key, boolean value) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(key, value));
    }

    /** 删掉单个键（旧 {@code stack.getTag().remove(key)}）。没有自定义数据时什么也不做。 */
    public static void remove(@NotNull ItemStack stack, @NotNull String key) {
        if (!stack.has(DataComponents.CUSTOM_DATA)) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(key));
    }

    /** 丢掉全部自定义数据（CUSTOM_DATA 组件本身移除）。 */
    public static void clear(@NotNull ItemStack stack) {
        stack.remove(DataComponents.CUSTOM_DATA);
    }

    /**
     * 把 {@code from} 的自定义数据整份搬到 {@code to}（旧 {@code to.setTag(from.getTag().copy())}
     * 的等价物）。<b>不含</b>附魔 / 名称 / 耐久等原生组件。
     */
    public static void copyTag(@NotNull ItemStack from, @NotNull ItemStack to) {
        if (!from.has(DataComponents.CUSTOM_DATA)) return;
        CustomData data = from.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        if (data.isEmpty()) return;
        // 1.21.1：CustomData 是不可变 record，没有 copy()；直接共享同一实例即可（内容不会被改）
        to.set(DataComponents.CUSTOM_DATA, data);
    }

    /**
     * 1.20.1「把整份 NBT 拷到另一件物品」的保真等价物。
     *
     * <p><b>为什么不用 {@code ItemStack#applyComponents(DataComponentMap)}</b>（nf212 源码核验）：
     * 它内部是 {@code PatchedDataComponentMap#setAll(map)} → 逐项 {@code TypedDataComponent#applyTo}，
     * 而 {@code PatchedDataComponentMap#iterator()} 在 patch 非空时先吐 patch，<b>再把 prototype（物品默认组件）
     * 里未被 patch 的那些补上</b>；patch 为空时直接吐 prototype。也就是说 applyComponents 会把源物品的
     * <b>默认组件</b>（TOOL / ATTRIBUTE_MODIFIERS / MAX_DAMAGE / MAX_STACK_SIZE / RARITY …）一并盖到目标上
     * —— 把法杖换成空杖时，空杖会继承法杖的攻击力与挖掘速度，属于玩法漂移。</p>
     *
     * <p>1.20.1 的 NBT 拷贝只搬「显式写在 NBT 里的东西」。这里逐项照搬这 5 类，其余组件保持新物品默认值：
     * 自定义数据（CUSTOM_DATA）、附魔（ENCHANTMENTS）、自定义名称（CUSTOM_NAME）、描述（LORE）、修复成本（REPAIR_COST）。</p>
     */
    public static void copyRetained(@NotNull ItemStack from, @NotNull ItemStack to) {
        copyTag(from, to);
        copyIfPresent(from, to, DataComponents.ENCHANTMENTS);
        copyIfPresent(from, to, DataComponents.CUSTOM_NAME);
        copyIfPresent(from, to, DataComponents.LORE);
        copyIfPresent(from, to, DataComponents.REPAIR_COST);
    }

    private static <T> void copyIfPresent(@NotNull ItemStack from, @NotNull ItemStack to,
                                          @NotNull DataComponentType<T> type) {
        T value = from.get(type);
        if (value != null) to.set(type, value);
    }

    /** 内部：拿自定义数据的副本；业务层不要把它留在变量里。 */
    private static CompoundTag readAll(@NotNull ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }
}
