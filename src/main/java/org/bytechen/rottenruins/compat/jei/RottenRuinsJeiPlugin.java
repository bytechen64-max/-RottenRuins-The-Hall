package org.bytechen.rottenruins.compat.jei;

// TODO(待 jar 就绪后验证)：本机 libs/ 里还没有 jei-1.21.1-neoforge-api 的 jar，本文件的 JEI 19
// 形状按 docs/port/06-third-party.md 6.1（Spore_1.21.1_neoforge-master 19.25.0.323 抄来）改的，
// 只有「1.21.1 原版侧」的调用（RecipeHolder / getResultItem / getAllRecipesFor）是逐条对 nf212 核过的。
// jar 到位后重点复核两处：IRecipeCatalystRegistration#addRecipeCatalyst 首参是否要求 ItemStackLike、
// IRecipeTransferRegistration#addRecipeTransferHandler(handler, RecipeType) 的重载是否还在。

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.overworld.crafting.CraftIngredient;
import org.bytechen.rottenruins.overworld.crafting.PotentialCraftingRecipe;
import org.bytechen.rottenruins.overworld.registry.PotentialCraftingRecipes;
import org.bytechen.rottenruins.overworld.registry.RegisterBlock;
import org.bytechen.rottenruins.utils.ModUtils;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * JEI 集成：把奥秘仪台的配方按环形布局展示，并把工作方块挂成配方来源。
 *
 * <p>配方列表从服务端配方管理器读，重载／数据包改动后会跟着刷新。</p>
 *
 * <p><b>1.21.1 迁移</b>：{@code RecipeManager#getAllRecipesFor} 现返回
 * {@code List<RecipeHolder<T>>}（nf212 已核），且 {@code Recipe#getId()} 被删除 ——
 * 配方 id 只能从 {@code RecipeHolder#id()} 取。JEI 侧仍按 {@code List<T>} 接收自定义视图对象，
 * 所以这里把 holder 拆成 {@code holder.id()} + {@code holder.value()} 再装进视图。</p>
 */
@JeiPlugin
public final class RottenRuinsJeiPlugin implements IModPlugin {

    public static final RecipeType<PotentialCraftingJeiRecipe> POTENTIAL_CRAFTING =
            RecipeType.create(HallMod.MODID, "potential_crafting", PotentialCraftingJeiRecipe.class);

    @Override
    @NotNull
    public ResourceLocation getPluginUid() {
        return ModUtils.modLoc("jei_plugin");
    }

    @Override
    public void registerCategories(@NotNull IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new PotentialCraftingJeiCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(@NotNull IRecipeRegistration registration) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        List<PotentialCraftingJeiRecipe> recipes = new ArrayList<>();
        // 1.21.1：PotentialCraftingRecipe 已改为 implements Recipe<RecipeInput>（registry 的泛型改造），
        // getAllRecipesFor 直接返回 List<RecipeHolder<T>>，不再需要任何原始类型 cast。
        for (RecipeHolder<PotentialCraftingRecipe> holder
                : server.getRecipeManager().getAllRecipesFor(PotentialCraftingRecipes.TYPE.get())) {
            PotentialCraftingRecipe recipe = holder.value();
            List<List<ItemStack>> inputs = new ArrayList<>();
            for (CraftIngredient ingredient : recipe.ingredients()) {
                ItemStack display = ingredient.display();
                if (!display.isEmpty()) {
                    inputs.add(List.of(display));
                }
            }
            ItemStack output = recipe.getResultItem(server.registryAccess()).copy();
            if (!output.isEmpty()) {
                recipes.add(new PotentialCraftingJeiRecipe(holder.id(), inputs, output, recipe.timeTicks()));
            }
        }
        registration.addRecipes(POTENTIAL_CRAFTING, recipes);
    }

    @Override
    public void registerRecipeTransferHandlers(@NotNull IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(new PotentialCraftingTransferHandler(), POTENTIAL_CRAFTING);
    }

    @Override
    public void registerRecipeCatalysts(@NotNull IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(RegisterBlock.POTENTIAL_CRAFTING_TABLE.get()), POTENTIAL_CRAFTING);
    }
}