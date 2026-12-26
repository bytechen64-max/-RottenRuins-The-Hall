package org.bytechen.rottenruins.content.item;

import net.minecraft.world.item.ItemStack;
import org.bytechen.rottenruins.api.boomerang.BoomerangConsumption;
import org.bytechen.rottenruins.overworld.registry.items.BoomerangItem;

public final class AnomalyMetalBoomerangItem extends BoomerangItem {
    private final float damage;
    private final int cooldownTicks;

    public AnomalyMetalBoomerangItem(float damage, int cooldownTicks) {
        super(new Properties().stacksTo(1));
        this.damage = damage;
        this.cooldownTicks = cooldownTicks;
    }

    @Override
    public float throwDamage(ItemStack stack) {
        return damage;
    }

    @Override
    public int cooldownTicks(ItemStack stack) {
        return cooldownTicks;
    }

    @Override
    public BoomerangConsumption consumptionMode(ItemStack stack) {
        return BoomerangConsumption.NONE;
    }
}
