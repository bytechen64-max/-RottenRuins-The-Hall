package org.bytechen.rottenruins.overworld.registry;

import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.content.magic.WandCraftingRecipe;

public final class WandRecipes {
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(BuiltInRegistries.RECIPE_SERIALIZER, HallMod.MODID);
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<WandCraftingRecipe>> WAND_CRAFTING =
            SERIALIZERS.register("wand_crafting", () -> new SimpleCraftingRecipeSerializer<>(WandCraftingRecipe::new));

    private WandRecipes() { }
}
