package org.bytechen.rottenruins.overworld.registry;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.overworld.crafting.PotentialCraftingRecipe;
import org.bytechen.rottenruins.overworld.crafting.PotentialCraftingRecipeSerializer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.bytechen.rottenruins.utils.ModUtils;

/**
 * 势能合成台配方的注册与查找。
 *
 * <p>配方 JSON 放在 {@code data/<命名空间>/recipes/} 下，用
 * {@code "type": "rotten_ruins:potential_crafting"} 选中本类型。</p>
 */
public final class PotentialCraftingRecipes {

    public static final String PATH = "potential_crafting";

    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES =
            DeferredRegister.create(Registries.RECIPE_TYPE, HallMod.MODID);

    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(BuiltInRegistries.RECIPE_SERIALIZER, HallMod.MODID);

    public static final DeferredHolder<RecipeType<?>, RecipeType<PotentialCraftingRecipe>> TYPE =
            RECIPE_TYPES.register(PATH, () -> RecipeType.simple(modLoc()));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<PotentialCraftingRecipe>> SERIALIZER =
            SERIALIZERS.register(PATH, PotentialCraftingRecipeSerializer::new);

    private PotentialCraftingRecipes() {
    }

    @NotNull
    public static ResourceLocation modLoc() {
        return ModUtils.modLoc(PATH);
    }

    /**
     * 找第一条匹配的配方（注册顺序优先）；服务端调用。
     *
     * <p>1.21.1 起 {@code RecipeManager#getAllRecipesFor} 返回 {@code List<RecipeHolder<T>>}，
     * 且 {@code Recipe<I extends RecipeInput>} 的入参必须是 {@link RecipeInput} 而不是 {@code Container}。
     * 这里保留 {@code Container} 形参（方块实体 / 菜单 / gametest 都在用），
     * 内部用 {@link #wrap(Container)} 适配一次，**调用点无需改动**。</p>
     */
    @Nullable
    public static PotentialCraftingRecipe findMatch(@NotNull Level level, @NotNull Container container) {
        RecipeInput input = wrap(container);
        for (RecipeHolder<PotentialCraftingRecipe> holder : level.getRecipeManager().getAllRecipesFor(TYPE.get())) {
            PotentialCraftingRecipe recipe = holder.value();
            if (recipe.matches(input, level)) {
                return recipe;
            }
        }
        return null;
    }

    /**
     * 把 {@code Container} 适配成 {@link RecipeInput}。
     *
     * <p>只做形状适配、不做拷贝：{@code getItem} 直接转调，{@code size()} 取
     * {@code Container#getContainerSize()}，与 1.21.1 前的语义一一对应。</p>
     */
    @NotNull
    private static RecipeInput wrap(@NotNull Container container) {
        return new RecipeInput() {
            @Override
            public ItemStack getItem(int slot) {
                return container.getItem(slot);
            }

            @Override
            public int size() {
                return container.getContainerSize();
            }
        };
    }

    @Nullable
    public static PotentialCraftingRecipe byId(@NotNull Level level, @Nullable ResourceLocation id) {
        if (id == null) {
            return null;
        }
        // 1.21.1：byKey 返回 Optional<RecipeHolder<?>>，需先取 holder.value() 再判类型。
        return level.getRecipeManager().byKey(id)
                .map(RecipeHolder::value)
                .filter(recipe -> recipe instanceof PotentialCraftingRecipe)
                .map(recipe -> (PotentialCraftingRecipe) recipe)
                .orElse(null);
    }

    @NotNull
    public static RegistryAccess registries() {
        return RegistryAccess.EMPTY;
    }
}
