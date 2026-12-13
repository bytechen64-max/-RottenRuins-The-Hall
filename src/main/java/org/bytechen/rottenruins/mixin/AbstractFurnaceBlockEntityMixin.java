package org.bytechen.rottenruins.mixin;

import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractFurnaceBlockEntity.class)
public abstract class AbstractFurnaceBlockEntityMixin {
    @Inject(method = "burn", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/NonNullList;get(I)Ljava/lang/Object;", ordinal = 0))
    private static void rottenRuins$corruptedOreYield(RegistryAccess access, RecipeHolder<?> recipe,
                                                      NonNullList<ItemStack> inventory, int maxStackSize,
                                                      AbstractFurnaceBlockEntity furnace,
                                                      CallbackInfoReturnable<Boolean> callback) {
        if (furnace.getLevel() == null || furnace.getLevel().isClientSide() || recipe == null) return;
        if (!"rotten_ruins".equals(recipe.id().getNamespace())) return;
        float failureChance = switch (recipe.id().getPath()) {
            case "corrupted_iron_ingot", "corrupted_copper_ingot", "corrupted_gold_ingot" -> 0.2F;
            case "iron_ingot_from_corrupted", "copper_ingot_from_corrupted", "gold_ingot_from_corrupted",
                 "coal_from_corrupted", "lapis_from_corrupted", "emerald_from_corrupted",
                 "diamond_from_collapse", "redstone_from_compiled" -> 0.4F;
            default -> 0F;
        };
        if (failureChance > 0 && furnace.getLevel().getRandom().nextFloat() < failureChance) {
            inventory.get(0).shrink(1);
            callback.setReturnValue(false);
        }
    }
}
