package org.bytechen.rottenruins.mixin;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import org.bytechen.rottenruins.overworld.registry.RegisterItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/** 腐质矿烧制：产物槽里即将放入成品时掷骰子，失败就不放。 */
@Mixin(AbstractFurnaceBlockEntity.class)
public abstract class AbstractFurnaceBlockEntityMixin {

    private static final Map<Item, Float> ROTTEN_RUINS_FAIL_CHANCE = Map.ofEntries(
            Map.entry(RegisterItem.CORRUPTED_IRON_INGOT.get(), 0.20F),
            Map.entry(RegisterItem.CORRUPTED_COPPER_INGOT.get(), 0.20F),
            Map.entry(RegisterItem.CORRUPTED_GOLD_INGOT.get(), 0.20F),
            Map.entry(Items.IRON_INGOT, 0.40F),
            Map.entry(Items.COPPER_INGOT, 0.40F),
            Map.entry(Items.GOLD_INGOT, 0.40F),
            Map.entry(Items.COAL, 0.40F),
            Map.entry(Items.LAPIS_LAZULI, 0.40F),
            Map.entry(Items.EMERALD, 0.40F),
            Map.entry(Items.DIAMOND, 0.40F),
            Map.entry(Items.REDSTONE, 0.40F));

    @Inject(method = "setItem", at = @At("HEAD"), cancellable = true)
    private void rottenruins$rollCorruptedOutput(int slot, ItemStack stack, CallbackInfo ci) {
        if (slot != 2 || stack.isEmpty()) {
            return;
        }
        Float chance = ROTTEN_RUINS_FAIL_CHANCE.get(stack.getItem());
        if (chance == null) {
            return;
        }
        AbstractFurnaceBlockEntity self = (AbstractFurnaceBlockEntity) (Object) this;
        if (self.getLevel() != null && self.getLevel().random.nextFloat() < chance) {
            ci.cancel();
        }
    }
}
