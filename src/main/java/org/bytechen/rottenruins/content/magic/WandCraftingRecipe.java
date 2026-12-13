package org.bytechen.rottenruins.content.magic;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import org.bytechen.rottenruins.utils.ItemData;
import org.bytechen.rottenruins.overworld.registry.RegisterItem;
import org.bytechen.rottenruins.overworld.registry.WandRecipes;

import java.util.ArrayList;
import java.util.List;

/** NBT preserving wand assembly and plate recharge recipes. */
public class WandCraftingRecipe extends CustomRecipe {
    private record Pair(Item wand, Item plate) { }

    /**
     * 1.21.1：{@code CustomRecipe} 只收 {@code (CraftingBookCategory)}，recipe id 不再进构造器
     * （nf212 CustomRecipe.java:9；{@code SimpleCraftingRecipeSerializer.Factory#create(CraftingBookCategory)}）。
     *
     * <p>随之而来的关键改动：1.21 的 {@code Recipe#getId()} <b>已彻底移除</b>，
     * 而本类原先靠 {@code getId().getPath()} 区分「升级 / 充能」两条路径 ——
     * 现在改为<b>按容器内容判定</b>（见 {@link #result(CraftingInput)}），
     * 只改构造器不改判定会导致编译通过但配方行为全错。</p>
     */
    public WandCraftingRecipe(CraftingBookCategory category) {
        super(category);
    }

    private static List<Pair> pairs() {
        return List.of(
                new Pair(RegisterItem.WAND_FIRE.get(), RegisterItem.FIRE_MANA_PLATE.get()),
                new Pair(RegisterItem.WAND_DEATH.get(), RegisterItem.DEATH_MANA_PLATE.get()),
                new Pair(RegisterItem.WAND_LIGHT.get(), RegisterItem.LIGHT_MANA_PLATE.get()),
                new Pair(RegisterItem.WAND_NATURE.get(), RegisterItem.NATURE_MANA_PLATE.get()),
                new Pair(RegisterItem.WAND_VOID.get(), RegisterItem.VOID_MANA_PLATE.get()),
                new Pair(RegisterItem.WAND_WATER.get(), RegisterItem.WATER_MANA_PLATE.get()),
                new Pair(RegisterItem.WAND_MYSTERIOUS.get(), RegisterItem.MYSTERIOUS_MANA_PLATE.get()));
    }

    private static List<ItemStack> contents(CraftingInput input) {
        List<ItemStack> result = new ArrayList<>();
        for (int i = 0; i < input.size(); i++) {
            if (!input.getItem(i).isEmpty()) result.add(input.getItem(i));
        }
        return result;
    }

    /**
     * 纯内容判定（不再依赖 recipe id）：
     * <ol>
     *   <li>8 件 = 底座 {@code wand} + 7 种充能板各一 → 升级成 {@code wand_common}；</li>
     *   <li>2 件 = {@code wand_common} + 任意充能板 → 充能（+{@link WandItem#PLATE_RECHARGE}）；</li>
     *   <li>2 件 = 底座 {@code wand} + 某色充能板 → 升级成该色法杖；</li>
     *   <li>2 件 = 某色法杖 + 该色充能板 → 充能。</li>
     * </ol>
     * 组合互斥，两个 recipe JSON（升级 / 充能）命中同一份内容时结果一致，因此不会出现选择歧义。
     */
    private ItemStack result(CraftingInput input) {
        List<ItemStack> items = contents(input);

        // ① 原 wand_common：底座 + 全 7 种充能板
        if (items.size() == 8) {
            ItemStack blank = find(items, RegisterItem.WAND.get());
            if (blank.isEmpty()) return ItemStack.EMPTY;
            for (Pair pair : pairs()) if (find(items, pair.plate()).isEmpty()) return ItemStack.EMPTY;
            return upgraded(blank, RegisterItem.WAND_COMMON.get());
        }
        if (items.size() != 2) return ItemStack.EMPTY;

        // ② 原 wand_common_recharge：wand_common + 任意充能板
        ItemStack common = find(items, RegisterItem.WAND_COMMON.get());
        if (!common.isEmpty()) {
            return isAnyPlate(items) ? recharged(common) : ItemStack.EMPTY;
        }

        // ③ ④ 单色：底座+该色板 = 升级；该色法杖+该色板 = 充能
        for (Pair pair : pairs()) {
            if (find(items, pair.plate()).isEmpty()) continue;
            ItemStack base = find(items, RegisterItem.WAND.get());
            if (!base.isEmpty()) return upgraded(base, pair.wand());
            ItemStack colored = find(items, pair.wand());
            if (!colored.isEmpty()) return recharged(colored);
        }
        return ItemStack.EMPTY;
    }

    private static ItemStack find(List<ItemStack> stacks, Item item) {
        for (ItemStack stack : stacks) if (stack.is(item)) return stack;
        return ItemStack.EMPTY;
    }

    private static boolean isAnyPlate(List<ItemStack> stacks) {
        for (Pair pair : pairs()) if (!find(stacks, pair.plate()).isEmpty()) return true;
        return false;
    }

    private static ItemStack upgraded(ItemStack source, Item output) {
        ItemStack result = new ItemStack(output);
        // 1.21：旧「source.hasTag() → 拷整份 NBT」→ 逐项搬显式组件（附魔/名称/LORE/修复成本/CUSTOM_DATA），
        // 不用 applyComponents：它会把源物品的默认 TOOL / ATTRIBUTE_MODIFIERS 也盖到新杖上。魔能随后重置为满。
        ItemData.copyRetained(source, result);
        result.setDamageValue(source.getDamageValue());
        ((WandItem) output).setMana(result, ((WandItem) output).capacity());
        return result;
    }

    private static ItemStack recharged(ItemStack source) {
        WandItem wand = (WandItem) source.getItem();
        if (wand.mana(source) >= wand.capacity()) return ItemStack.EMPTY;
        ItemStack result = source.copy();
        result.setCount(1);
        wand.setMana(result, wand.mana(source) + WandItem.PLATE_RECHARGE);
        return result;
    }

    @Override public boolean matches(CraftingInput input, Level level) {
        return !result(input).isEmpty();
    }

    @Override public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return result(input);
    }

    @Override public boolean canCraftInDimensions(int width, int height) { return width * height >= 2; }

    @Override public RecipeSerializer<?> getSerializer() { return WandRecipes.WAND_CRAFTING.get(); }
}
