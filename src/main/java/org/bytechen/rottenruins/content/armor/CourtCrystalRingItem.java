package org.bytechen.rottenruins.content.armor;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

public final class CourtCrystalRingItem extends Item implements ICurioItem {
    public static final String MOB_MARKER = "rotten_ruins:court_crystal_ring";

    public CourtCrystalRingItem() {
        super(new Properties().stacksTo(1));
    }

    @Override
    public boolean canEquipFromUse(SlotContext context, ItemStack stack) {
        return true;
    }

    // Only the world mesh is drawn. No Curios item renderer or vanilla head model.
    public static boolean visibleOn(LivingEntity wearer) {
        if (wearer.getPersistentData().getBoolean(MOB_MARKER)) return true;
        return CuriosApi.getCuriosInventory(wearer).resolve()
                .flatMap(handler -> handler.getStacksHandler("head"))
                .map(head -> {
                    for (int i = 0; i < head.getStacks().getSlots(); i++) {
                        ItemStack cosmetic = head.getCosmeticStacks().getStackInSlot(i);
                        if (!cosmetic.isEmpty()) {
                            if (cosmetic.getItem() instanceof CourtCrystalRingItem) return true;
                        } else if (head.getRenders().get(i)
                                && head.getStacks().getStackInSlot(i).getItem() instanceof CourtCrystalRingItem) {
                            return true;
                        }
                    }
                    return false;
                }).orElse(false);
    }
}
