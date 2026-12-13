package org.bytechen.rottenruins.overworld.registry;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import org.bytechen.rottenruins.HallMod;

/**
 * 法杖附魔（1.21.1 数据驱动）。
 *
 * <h3>为什么没有 DeferredRegister</h3>
 * <p>1.21 起 {@code Registries.ENCHANTMENT} 是 <b>data-pack registry</b>：
 * {@code RegistryDataLoader.WORLDGEN_REGISTRIES} 里登记了
 * {@code new RegistryDataLoader.RegistryData<>(Registries.ENCHANTMENT, Enchantment.DIRECT_CODEC)}，
 * 条目只由 {@code data/<ns>/enchantment/<name>.json} 填充。
 * 因此用 DeferredRegister 注册附魔 <b>能编译、但运行期查不到</b>（少见的"静默失效"坑）。
 * 本类只持有 {@link ResourceKey}，实际对象由数据包提供，运行时按 key 从注册表解析。</p>
 *
 * <h3>手感数值（JSON 在 data/rotten_ruins/enchantment/mana_efficiency.json）</h3>
 * <ul>
 *   <li>{@code Rarity.UNCOMMON} → {@code weight = 5}（原版权重表 COMMON 10 / UNCOMMON 5 / RARE 2 / VERY_RARE 1）。</li>
 *   <li>{@code getMinCost(level) = 8 + 10 * (level - 1)} → {@code min_cost = {base: 8, per_level_above_first: 10}}；
 *       因为 {@code Cost#calculate(level) = base + perLevelAboveFirst * (level - 1)}，逐字等价。</li>
 *   <li>{@code getMaxCost(level) = getMinCost(level) + 25} → {@code max_cost = {base: 33, per_level_above_first: 10}}
 *       （8 + 25 = 33），每级同样 +10，与旧式 {@code minCost + 25} 逐级对齐。</li>
 *   <li>{@code canEnchant(StaffBase)} → {@code supported_items: "#rotten_ruins:enchantable/wand"}。</li>
 * </ul>
 */
public final class WandEnchantments {

    /** 法杖可附魔物品标签；datagen/资源侧把它指向全部 9 把法杖。 */
    public static final ResourceLocation ENCHANTABLE_WAND =
            ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "enchantable/wand");

    /** 节能附魔的注册表键（数据包条目 id）。 */
    public static final ResourceKey<Enchantment> EFFICIENCY = ResourceKey.create(
            Registries.ENCHANTMENT,
            ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "mana_efficiency"));

    /**
     * 从任意支持注册表查询的上下文（{@code Level}／{@code RegistryAccess}／{@code HolderLookup.Provider}）
     * 解析出 {@code Holder<Enchantment>}。
     *
     * <p>用法：{@code EnchantmentHelper.getItemEnchantmentLevel(WandEnchantments.efficiency(level), staff)}</p>
     */
    public static Holder<Enchantment> efficiency(Level level) {
        return efficiency(level.registryAccess());
    }

    /** @see #efficiency(Level) */
    public static Holder<Enchantment> efficiency(HolderLookup.Provider registries) {
        return registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(EFFICIENCY);
    }

    private WandEnchantments() {
    }
}