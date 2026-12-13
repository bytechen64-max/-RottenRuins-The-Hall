package org.bytechen.rottenruins.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.bytechen.rottenruins.client.rend.glint.ItemOutlinePipeline;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(GuiGraphics.class)
public abstract class GuiItemOutlineMixin {
    @WrapMethod(method = "renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;IIII)V")
    private void rottenRuins$renderItemOutline(LivingEntity entity, Level level, ItemStack stack,
                                               int x, int y, int seed, int guiOffset, Operation<Void> original) {
        ItemOutlinePipeline.renderGuiItem(() -> original.call(entity, level, stack, x, y, seed, guiOffset));
    }
}
